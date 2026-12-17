import { Router } from 'express';
import { timingSafeEqual, randomUUID } from 'node:crypto';
import { config } from '../config.js';
import { amaInventory } from '../ama-inventory.js';
import { handleAlexaDirective } from '../alexa.js';
import { amazonStatus, startAmazonLogin, getAmazonRemote } from '../amazon-auth.js';
import { getAmazonInventory, refreshAmazonInventory } from '../amazon-inventory.js';
import { getAmazonGroups, refreshAmazonGroups } from '../amazon-groups.js';
import { influxStatus, checkInfluxHealth, testInfluxWrite, recordTelemetry } from '../influx.js';
import { getParentRegistration, saveParentRegistration, getCachedSnapshot, saveSnapshot, appendConsoleActivity, getConsoleActivity, getIntegrationHealth, saveIntegrationTest } from '../console-data-store.js';
import { refreshHubitatInventory, getCachedHubitatInventory } from '../hubitat-inventory.js';
import { getInventoryRelationships, saveInventoryRelationships } from '../inventory-relationship-store.js';
import { consoleSettingsStore } from '../console-settings-store.js';
import { normalizeCapabilityKeys, getCapabilityRegistry } from '../capabilities/index.js';
import { processHubitatStateUpdate } from '../contact-sensor-reporting.js';
import { getSecurityInventory } from '../security-inventory.js';
import { parentOperationsStore } from '../parent-operations-store.js';
import { alexaEventGateway } from '../alexa-event-gateway.js';
import { log } from '../logger.js';
const router = Router();
const serviceStartedAt = new Date(Date.now() - process.uptime() * 1000).toISOString();
let lastHubitatHeartbeatReceivedAt = null;
let lastHubitatEventReceivedAt = null;
let hubitatEventCount = 0;
let hubitatHeartbeatCount = 0;
let alexaCallbackCount = 0;
let alexaCallbackSuccessCount = 0;
let alexaLastCallbackReceivedAt = null;
let alexaLastCallbackSuccessAt = null;
let alexaLastDirective = null;

function requireApiKey(req, res, next) {
  const supplied = req.get('authorization') || '';
  const expected = `Bearer ${config.apiKey}`;
  const a = Buffer.from(supplied); const b = Buffer.from(expected);
  if (!config.apiKey || a.length !== b.length || !timingSafeEqual(a, b)) {
    if (req.path === '/v1/alexa/directive' || req.path === '/v1/console/status' || req.path === '/v1/console/snapshot') {
      log('warn', 'Protected AMA request rejected at API-key gate', { method: req.method, path: req.path, hasAuthorizationHeader: Boolean(supplied), configuredApiKey: Boolean(config.apiKey), remoteAddress: req.ip });
    }
    return res.status(401).json({ error: 'unauthorized' });
  }
  next();
}

function publicAmaDevice(device) {
  if (!device || typeof device !== 'object') return device;
  const { commandUrl, ...safe } = device;
  return safe;
}

async function notifyParentRegistryChanged() {
  const registration = await getParentRegistration();
  if (!registration?.registryRefreshUrl) return { ok: false, reason: 'parent_registry_refresh_not_registered' };
  try {
    const response = await fetch(registration.registryRefreshUrl, { method: 'POST', headers: { Accept: 'application/json', 'Content-Type': 'application/json' },
      body: JSON.stringify({ source: 'ama-nas-endpoint-registry' }), signal: AbortSignal.timeout(8000) });
    if (!response.ok) throw new Error(`Parent registry refresh returned HTTP ${response.status}`);
    return { ok: true };
  } catch (error) { return { ok: false, reason: String(error?.message || error).slice(0, 300) }; }
}

router.get('/health', (_req, res) => res.json({
  service: 'alexa-manager-advanced', version: config.appVersion, status: 'ok', timestamp: new Date().toISOString()
}));

// Development Connections & Security inventory. Values are intentionally
// visible to the authenticated local Console; this route is API-key protected.
router.get('/v1/console/security-inventory', requireApiKey, async (req, res, next) => {
  try {
    const inventory = await getSecurityInventory(req.query || {});
    res.json(inventory);
  } catch (error) { next(error); }
});

// AMA Console is a local client of the NAS application service. The NAS owns
// the registered Hubitat integration, cached snapshot, operation history,
// and response composition. The browser never calls Hubitat or Amazon directly.
// Parent operational records are NAS-owned. The Hubitat Parent keeps only
// live execution state and forwards durable management/voice/exposure records.
router.get('/v1/parent/operations', requireApiKey, async (_req, res, next) => {
  try { res.json(await parentOperationsStore.get()); } catch (error) { next(error); }
});
router.get('/v1/parent/operations/status', requireApiKey, async (_req, res, next) => {
  try { res.json(await parentOperationsStore.getStatus()); } catch (error) { next(error); }
});
router.post('/v1/parent/operations/import', requireApiKey, async (req, res, next) => {
  try { res.json(await parentOperationsStore.importLegacy(req.body || {})); } catch (error) { next(error); }
});
router.put('/v1/parent/operations/management/:deviceId', requireApiKey, async (req, res, next) => {
  try { res.json({ record: await parentOperationsStore.saveManagementRecord(req.params.deviceId, req.body || {}) }); } catch (error) { next(error); }
});
router.post('/v1/parent/operations/voice-tests', requireApiKey, async (req, res, next) => {
  try { res.status(201).json({ record: await parentOperationsStore.addVoiceTest(req.body || {}) }); } catch (error) { next(error); }
});
router.post('/v1/parent/operations/monitoring-events', requireApiKey, async (req, res, next) => {
  try {
    const event = await parentOperationsStore.addMonitoringEvent(req.body?.name, req.body?.payload || {});
    recordTelemetry('parent_monitoring_event', { event_name: event.name, payload: JSON.stringify(event.payload).slice(0, 4000) }, { origin: 'hubitat_parent' });
    res.status(202).json({ accepted: true, event });
  } catch (error) { next(error); }
});
router.post('/v1/parent/operations/exposure-events', requireApiKey, async (req, res, next) => {
  try { res.status(201).json({ event: await parentOperationsStore.addExposureEvent(req.body?.name, req.body?.payload || {}) }); } catch (error) { next(error); }
});

router.post('/v1/console/parent/register', requireApiKey, async (req, res) => {
  try {
    const result = await saveParentRegistration(req.body || {});
    await appendConsoleActivity({ type: 'parent_registered', parentVersion: result.parentVersion });
    recordTelemetry('console_parent_registered', { parent_version: result.parentVersion });
    res.status(200).json(result);
  } catch (error) {
    res.status(400).json({ error: 'invalid_parent_registration', message: String(error.message || error) });
  }
});


// Complete device discovery is NAS-owned. The NAS calls Hubitat's local
// devicesList and capability endpoints directly; the Parent is not an inventory crawler.
async function serveDirectHubitatInventory(res) {
  const refreshedAt = new Date().toISOString();
  try {
    const inventory = await refreshHubitatInventory();
    await appendConsoleActivity({ type: 'direct_hubitat_inventory_refreshed', deviceCount: inventory.deviceCount, retrievedAt: inventory.retrievedAt });
    recordTelemetry('direct_hubitat_inventory_refreshed', { device_count: inventory.deviceCount });
    return res.json({ ...inventory, stale: false, lastError: null });
  } catch (error) {
    const message = String(error?.message || error).slice(0, 400);
    const cached = await getCachedHubitatInventory();
    if (cached) return res.status(200).json({ ...cached, stale: true, lastError: message, refreshAttemptedAt: refreshedAt });
    return res.status(502).json({ error: 'hubitat_inventory_unavailable', message });
  }
}
router.get('/v1/hubitat/inventory', requireApiKey, async (_req, res) => {
  const cached = await getCachedHubitatInventory();
  return cached ? res.json({ ...cached, stale: false, cached: true }) : res.status(404).json({ error: 'hubitat_inventory_not_cached', message: 'No Hubitat inventory has been cached yet. Use the explicit refresh operation.' });
});
router.post('/v1/hubitat/inventory/refresh', requireApiKey, async (_req, res) => serveDirectHubitatInventory(res));

// Fast, cache-only Console status. This endpoint never calls Hubitat, Amazon,
// InfluxDB, or any remote service. It is safe for background status hydration.
router.get('/v1/console/status', requireApiKey, async (_req, res) => {
  const startedAt = Date.now();
  log('debug', 'Control Center cache-status request received');
  try {
    const [cached, integrationHealth, activity, registeredAmaDevices] = await Promise.all([
      getCachedSnapshot(), getIntegrationHealth(), getConsoleActivity(), amaInventory.list()
    ]);
    const snapshot = cached && typeof cached === 'object' ? { ...cached } : {};
    const enabled = registeredAmaDevices.filter(device => device.enabled !== false);
    const discovered = enabled.filter(device => Boolean(device.lastAlexaDiscoveryAt));
    const latestDiscovery = discovered.map(device => device.lastAlexaDiscoveryAt).sort().at(-1) || null;
    snapshot.generatedAt = new Date().toISOString();
    snapshot.nas = {
      ...(snapshot.nas || {}), service: 'alexa-manager-advanced', version: config.appVersion,
      status: 'ok', checkedAt: new Date().toISOString(), parentRegistered: Boolean(await getParentRegistration()),
      alexaDevices: { registeredCount: enabled.length, discoveredCount: discovered.length, lastDiscoveryAt: latestDiscovery }
    };
    snapshot.amazon = amazonStatus();
    snapshot.integrationTests = integrationHealth;
    snapshot.monitoring = {
      ...(snapshot.monitoring || {}),
      lastVerifiedAt: integrationHealth.influx?.lastVerifiedAt || null,
      lastVerifiedStatus: integrationHealth.influx?.lastVerifiedStatus || null,
      lastSuccessfulWriteAt: integrationHealth.influx?.lastSuccessfulWriteAt || null
    };
    snapshot.alexaCallback = {
      count: alexaCallbackCount, successCount: alexaCallbackSuccessCount,
      lastReceivedAt: alexaLastCallbackReceivedAt, lastSuccessAt: alexaLastCallbackSuccessAt,
      lastDirective: alexaLastDirective
    };
    snapshot.activity = activity;
    snapshot.connection = { status: cached ? 'cached' : 'partial', source: 'nas-cache', cachedAt: cached?.generatedAt || null };
    log('debug', 'Control Center cache-status response composed', { durationMs: Date.now() - startedAt, cachedSnapshotAvailable: Boolean(cached), connectionStatus: snapshot.connection.status, parentRegistered: snapshot.nas.parentRegistered, registeredDevices: snapshot.nas.alexaDevices.registeredCount, discoveredDevices: snapshot.nas.alexaDevices.discoveredCount, callbackCount: snapshot.alexaCallback.count });
    res.json(snapshot);
  } catch (error) {
    log('error', 'Control Center cache-status request failed', { durationMs: Date.now() - startedAt, message: String(error?.message || error).slice(0, 400) });
    res.status(503).json({ error: 'console_status_unavailable', message: String(error?.message || error) });
  }
});

// Trigger the Parent-owned voice discovery sequence. The browser calls only
// this API-key-protected NAS route; the NAS uses its stored Parent callback URL.
router.post('/v1/console/alexa-discovery', requireApiKey, async (_req, res) => {
  const registration = await getParentRegistration();
  if (!registration?.discoveryUrl) {
    return res.status(503).json({ error: 'parent_discovery_callback_not_registered', message: 'Save or reinitialize the current Hubitat AMA Parent app so its discovery callback is registered.' });
  }
  try {
    const response = await fetch(registration.discoveryUrl, {
      method: 'POST', headers: { Accept: 'application/json', 'Content-Type': 'application/json' },
      body: JSON.stringify({ source: 'ama-console-health' }), signal: AbortSignal.timeout(10000)
    });
    const text = await response.text();
    let result = {};
    try { result = text ? JSON.parse(text) : {}; } catch { result = { message: text.slice(0, 500) }; }
    await appendConsoleActivity({ type: 'parent_alexa_discovery_requested', accepted: response.status === 202, parentStatus: response.status, deviceName: result.device || null, phase: result.phase || null });
    recordTelemetry('parent_alexa_discovery_requested', { accepted: response.status === 202, parent_status: response.status });
    return res.status(response.status).json(result);
  } catch (error) {
    await appendConsoleActivity({ type: 'parent_alexa_discovery_proxy_failed', message: String(error?.message || error).slice(0, 300) });
    return res.status(502).json({ error: 'parent_discovery_unreachable', message: String(error?.message || error).slice(0, 300) });
  }
});

router.get('/v1/console/snapshot', requireApiKey, async (_req, res) => {
  const startedAt = Date.now();
  const registration = await getParentRegistration();
  if (!registration?.snapshotUrl) {
    log('warn', 'Control Center live snapshot unavailable: Parent snapshot URL is not registered', { parentRegistrationPresent: Boolean(registration) });
    return res.status(503).json({ error: 'parent_not_registered', message: 'The Hubitat AMA Parent has not registered its local Console endpoint with the NAS.' });
  }
  log('debug', 'Control Center live snapshot request received', { parentVersion: registration.parentVersion });
  try {
    const response = await fetch(registration.snapshotUrl, {
      method: 'GET', headers: { Accept: 'application/json' }, signal: AbortSignal.timeout(12000)
    });
    if (!response.ok) throw new Error(`Hubitat Parent snapshot returned HTTP ${response.status}`);
    const parentSnapshot = await response.json();
    const [monitoring, activity, registeredAmaDevices, integrationHealth, hubitatInventory, amazonInventory, parentOperations, relationships] = await Promise.all([
      checkInfluxHealth(), getConsoleActivity(), amaInventory.list(), getIntegrationHealth(),
      getCachedHubitatInventory(), Promise.resolve(getAmazonInventory()), parentOperationsStore.get(), getInventoryRelationships()
    ]);
    // Preserve the Console's established snapshot shape while sourcing durable
    // records and inventory from their NAS-owned stores, not Parent state.
    const candidateMetadata = parentOperations.candidateMetadata || {};
    parentSnapshot.deviceInventory = Object.fromEntries(Object.entries(hubitatInventory?.devices || {}).map(([id, device]) => [id, { ...device, ...(candidateMetadata[id] || {}) }]));
    parentSnapshot.inventoryStatus = {
      deviceCount: hubitatInventory?.deviceCount || 0,
      presentCount: hubitatInventory?.deviceCount || 0,
      unverifiedCount: 0,
      lastScan: hubitatInventory?.retrievedAt || null,
      lastResult: hubitatInventory ? `NAS inventory contains ${hubitatInventory.deviceCount} Hubitat devices.` : 'Hubitat inventory has not been refreshed.',
      inventoryOwner: 'AMA_NAS'
    };
    parentSnapshot.managementRecords = parentOperations.managementRecords || {};
    parentSnapshot.voiceTestLibrary = (parentOperations.voiceTests || []).slice(-50);
    parentSnapshot.exposureStatus = { installed: true, eventCount: (parentOperations.exposureEvents || []).length,
      lastEventAt: (parentOperations.exposureEvents || []).at(-1)?.at || null };
    const amazonByEntity = new Map();
    for (const endpoint of (amazonInventory.devices || [])) {
      for (const identity of [endpoint.entityId, endpoint.applianceId].filter(Boolean).map(String)) amazonByEntity.set(identity, endpoint);
    }
    const amazonByDevice = {};
    for (const relationship of relationships) {
      const deviceId = relationship.hubitatDeviceId == null ? null : String(relationship.hubitatDeviceId);
      const entityId = relationship.amazonEntityId == null ? null : String(relationship.amazonEntityId);
      if (!deviceId || !entityId) continue;
      const matched = amazonByEntity.get(entityId);
      if (matched) (amazonByDevice[deviceId] ||= []).push(matched);
    }
    const amazonAgeMinutes = amazonInventory.retrievedAt ? Math.max(0, (Date.now() - Date.parse(amazonInventory.retrievedAt)) / 60000) : -1;
    parentSnapshot.amazonInventory = { retrievedAt: amazonInventory.retrievedAt, endpointCount: amazonInventory.count, endpoints: amazonInventory.devices, byDevice: amazonByDevice };
    parentSnapshot.amazonInventoryStatus = { available: amazonInventory.retrievedAt != null, fresh: amazonAgeMinutes >= 0 && amazonAgeMinutes <= 120,
      stale: amazonAgeMinutes > 120, endpointCount: amazonInventory.count || 0, retrievedAt: amazonInventory.retrievedAt, ageMinutes: amazonAgeMinutes };
    const endpointByDevice = {};
    for (const endpoint of registeredAmaDevices) {
      const id = endpoint.hubitatDeviceId == null ? null : String(endpoint.hubitatDeviceId);
      if (!id) continue;
      endpointByDevice[id] = { endpointId: endpoint.endpointId, friendlyName: endpoint.friendlyName, enabled: endpoint.enabled !== false,
        lastAlexaDiscoveryAt: endpoint.lastAlexaDiscoveryAt || null, discoveryResponseCount: endpoint.alexaDiscoveryResponseCount || 0 };
    }
    parentSnapshot.amaSkillEndpointRegistry = { retrievedAt: new Date().toISOString(), endpointCount: registeredAmaDevices.length, byDevice: endpointByDevice };
    parentSnapshot.amaSkillEndpointRegistryStatus = { available: true, fresh: true, endpointCount: registeredAmaDevices.length, retrievedAt: new Date().toISOString() };
    parentSnapshot.amazonReconciliation = { relationshipAuthority: 'AMA_NAS', identityJoinStatus: 'EXPLICIT_RELATIONSHIPS_ONLY',
      amaEndpointCount: registeredAmaDevices.filter(device => device.enabled !== false && device.backend === 'hubitat').length, relationshipCount: relationships.length };
    // The NAS registry is authoritative for AMA endpoints, including standalone
    // simulated/test endpoints that have no Hubitat candidate record. Count only
    // enabled endpoints that Alexa has actually received in a Discover response.
    const discoveredAmaDevices = registeredAmaDevices.filter(device => device.enabled !== false && Boolean(device.lastAlexaDiscoveryAt));
    const latestAlexaDiscoveryAt = discoveredAmaDevices
      .map(device => device.lastAlexaDiscoveryAt)
      .sort()
      .at(-1) || null;
    const snapshot = {
      generatedAt: new Date().toISOString(),
      hubitat: parentSnapshot,
      directHubitatInventory: hubitatInventory ? { ...hubitatInventory, stale: false, lastError: null } : null,
      nas: { service: 'alexa-manager-advanced', version: config.appVersion, status: 'ok', checkedAt: new Date().toISOString(), parentRegistered: true, parentVersion: registration.parentVersion,
        alexaDevices: { registeredCount: registeredAmaDevices.filter(device => device.enabled !== false).length, discoveredCount: discoveredAmaDevices.length, lastDiscoveryAt: latestAlexaDiscoveryAt } },
      amazon: amazonStatus(),
      monitoring: { ...monitoring, healthStatus: monitoring.healthStatus || 'UNKNOWN', lastVerifiedAt: integrationHealth.influx?.lastVerifiedAt || null, lastVerifiedStatus: integrationHealth.influx?.lastVerifiedStatus || null, lastSuccessfulWriteAt: integrationHealth.influx?.lastSuccessfulWriteAt || null },
      integrationTests: integrationHealth,
      alexaCallback: { count: alexaCallbackCount, successCount: alexaCallbackSuccessCount, lastReceivedAt: alexaLastCallbackReceivedAt, lastSuccessAt: alexaLastCallbackSuccessAt, lastDirective: alexaLastDirective },
      activity,
      connection: { status: 'live', source: 'nas', parentRetrievedAt: parentSnapshot.generatedAt || null }
    };
    await saveSnapshot(snapshot);
    await appendConsoleActivity({ type: 'console_snapshot_refreshed', parentVersion: registration.parentVersion });
    log('debug', 'Control Center live snapshot completed', { durationMs: Date.now() - startedAt, parentVersion: registration.parentVersion, registeredDevices: snapshot.nas.alexaDevices.registeredCount, discoveredDevices: snapshot.nas.alexaDevices.discoveredCount, callbackCount: snapshot.alexaCallback.count });
    res.json(snapshot);
  } catch (error) {
    log('error', 'Control Center live snapshot failed; checking cached fallback', { durationMs: Date.now() - startedAt, parentVersion: registration.parentVersion, message: String(error?.message || error).slice(0, 400) });
    const cached = await getCachedSnapshot();
    if (cached) {
      cached.connection = { status: 'stale', source: 'nas-cache', error: String(error.message || error), lastSuccessfulRefresh: cached.generatedAt || null };
      cached.nas = { ...(cached.nas || {}), status: 'degraded', version: config.appVersion, lastError: String(error.message || error) };
      const persistedHealth = await getIntegrationHealth();
      cached.integrationTests = persistedHealth;
      cached.monitoring = { ...(cached.monitoring || {}), lastVerifiedAt: persistedHealth.influx?.lastVerifiedAt || null, lastVerifiedStatus: persistedHealth.influx?.lastVerifiedStatus || null, lastSuccessfulWriteAt: persistedHealth.influx?.lastSuccessfulWriteAt || null };
      return res.status(200).json(cached);
    }
    res.status(503).json({ error: 'parent_snapshot_unavailable', message: String(error.message || error), cachedSnapshotAvailable: false });
  }
});

router.post('/v1/console/test/hubitat', requireApiKey, async (_req, res) => {
  const testedAt = new Date().toISOString();
  try {
    const registration = await getParentRegistration();
    if (!registration?.snapshotUrl) throw new Error('The Hubitat AMA Parent has not registered its snapshot endpoint with the NAS.');
    const response = await fetch(registration.snapshotUrl, {
      method: 'GET', headers: { Accept: 'application/json' }, signal: AbortSignal.timeout(12000)
    });
    if (!response.ok) throw new Error(`Hubitat Parent snapshot returned HTTP ${response.status}`);
    const parentSnapshot = await response.json();
    const success = Boolean(parentSnapshot?.parent?.version);
    const result = { lastTestAt: testedAt, lastTestStatus: success ? 'SUCCESS' : 'FAILED', lastTestMessage: success ? 'Hubitat Parent snapshot retrieved.' : 'Parent snapshot did not include a recognized Parent version.' };
    await saveIntegrationTest('hubitat', result);
    await appendConsoleActivity({ type: 'hubitat_connection_test', status: result.lastTestStatus, parentVersion: parentSnapshot?.parent?.version || null });
    recordTelemetry('hubitat_connection_test', { status: result.lastTestStatus, parent_version: parentSnapshot?.parent?.version || 'unknown' });
    return res.status(success ? 200 : 502).json({ success, testedAt, parentVersion: parentSnapshot?.parent?.version || null, message: result.lastTestMessage });
  } catch (error) {
    const message = String(error?.message || error).slice(0, 400);
    await saveIntegrationTest('hubitat', { lastTestAt: testedAt, lastTestStatus: 'FAILED', lastTestMessage: message });
    await appendConsoleActivity({ type: 'hubitat_connection_test', status: 'FAILED', error: message });
    return res.status(502).json({ success: false, testedAt, message });
  }
});

router.post('/v1/console/scan', requireApiKey, async (_req, res) => {
  const requestedAt = new Date().toISOString();
  try {
    const inventory = await refreshHubitatInventory();
    await appendConsoleActivity({ type: 'hubitat_inventory_scan', status: 'completed', requestedAt, deviceCount: inventory.deviceCount, retrievedAt: inventory.retrievedAt, source: 'nas_direct_hubitat_api' });
    recordTelemetry('console_inventory_scan_completed', { status: 'completed', device_count: inventory.deviceCount });
    return res.status(200).json({ accepted: true, requestedAt, completedAt: new Date().toISOString(), deviceCount: inventory.deviceCount, source: 'nas_direct_hubitat_api' });
  } catch (error) {
    const message = String(error?.message || error).slice(0, 400);
    await appendConsoleActivity({ type: 'hubitat_inventory_scan', status: 'failed', requestedAt, error: message });
    return res.status(502).json({ error: 'hubitat_inventory_refresh_failed', message });
  }
});

router.get('/v1/console/activity', requireApiKey, async (_req, res) => {
  res.json({ events: await getConsoleActivity() });
});

// Capability implementation truth is derived from the NAS adapter registry;
// human test milestones are persisted alongside shared Console settings.
router.get('/v1/capabilities/registry', requireApiKey, async (_req, res, next) => {
  try {
    const document = await consoleSettingsStore.get();
    res.json({ capabilities: getCapabilityRegistry(), milestones: document.settings?.['amaConsole.alexaCapabilityMilestones.v1'] || {}, updatedAt: document.updatedAt || null });
  } catch (error) { next(error); }
});

// Shared Console configuration is authoritative on the NAS and persisted in ./data.
router.get('/v1/console/settings', requireApiKey, async (_req, res, next) => {
  try { res.json(await consoleSettingsStore.get()); } catch (error) { next(error); }
});
router.patch('/v1/console/settings', requireApiKey, async (req, res, next) => {
  try {
    const body = req.body || {};
    if (!body.settings || typeof body.settings !== 'object' || Array.isArray(body.settings)) return res.status(400).json({ error: 'settings_object_required' });
    const document = await consoleSettingsStore.patch(body.settings);
    await appendConsoleActivity({ type: 'console_settings_updated', settingKeys: Object.keys(body.settings) });
    res.json({ saved: true, updatedAt: document.updatedAt, settings: document.settings });
  } catch (error) {
    res.status(400).json({ error: 'invalid_console_settings', message: String(error.message || error) });
  }
});

// Explicit cross-inventory relationships. IDs are supplied from source inventories;
// mutable names and identifier text patterns are never used to infer associations.
router.get('/v1/inventory/relationships', requireApiKey, async (_req, res, next) => {
  try { res.json({ relationships: await getInventoryRelationships() }); } catch (error) { next(error); }
});
router.post('/v1/inventory/relationships', requireApiKey, async (req, res, next) => {
  try {
    const body = req.body || {};
    const hubitatDeviceId = typeof body.hubitatDeviceId === 'string' && body.hubitatDeviceId.trim() ? body.hubitatDeviceId.trim() : null;
    const amazonEntityId = typeof body.amazonEntityId === 'string' && body.amazonEntityId.trim() ? body.amazonEntityId.trim() : null;
    const amaEndpointId = typeof body.amaEndpointId === 'string' && body.amaEndpointId.trim() ? body.amaEndpointId.trim() : null;
    if ([hubitatDeviceId, amazonEntityId, amaEndpointId].filter(Boolean).length < 2) return res.status(400).json({ error: 'insufficient_relationship_ids', message: 'At least two explicit inventory identifiers are required.' });
    const existing = await getInventoryRelationships();
    const same = existing.find(r => r.hubitatDeviceId === hubitatDeviceId && r.amazonEntityId === amazonEntityId && r.amaEndpointId === amaEndpointId);
    if (same) return res.status(200).json({ relationship: same, unchanged: true });
    const conflict = existing.find(r => (hubitatDeviceId && r.hubitatDeviceId === hubitatDeviceId) || (amazonEntityId && r.amazonEntityId === amazonEntityId) || (amaEndpointId && r.amaEndpointId === amaEndpointId));
    if (conflict) return res.status(409).json({ error: 'relationship_conflict', message: 'One or more selected source identifiers already belong to another relationship. Remove that relationship first.', conflictingRelationshipId: conflict.relationshipId });
    const now = new Date().toISOString();
    const relationship = { relationshipId: `rel-${randomUUID()}`, hubitatDeviceId, amazonEntityId, amaEndpointId, createdAt: now, updatedAt: now };
    await saveInventoryRelationships([...existing, relationship]);
    await appendConsoleActivity({ type: 'inventory_relationship_created', relationshipId: relationship.relationshipId });
    res.status(201).json({ relationship });
  } catch (error) { next(error); }
});
router.delete('/v1/inventory/relationships/:relationshipId', requireApiKey, async (req, res, next) => {
  try {
    const existing = await getInventoryRelationships();
    const updated = existing.filter(r => r.relationshipId !== req.params.relationshipId);
    if (updated.length === existing.length) return res.status(404).json({ error: 'relationship_not_found' });
    await saveInventoryRelationships(updated);
    await appendConsoleActivity({ type: 'inventory_relationship_removed', relationshipId: req.params.relationshipId });
    res.json({ success: true, relationshipId: req.params.relationshipId });
  } catch (error) { next(error); }
});

// Amazon household inventory is read-only. These routes never change Alexa exposure.
router.get('/v1/amazon/status', requireApiKey, (_req, res) => {
  res.json(amazonStatus());
});
router.post('/v1/amazon/login/start', requireApiKey, async (_req, res, next) => {
  try { res.json(await startAmazonLogin()); } catch (error) { next(error); }
});
router.get('/v1/amazon/inventory', requireApiKey, (_req, res) => {
  res.json(getAmazonInventory());
});
// GET reads the persistent NAS cache only. Amazon is contacted only by the explicit refresh route.
router.get('/v1/amazon/groups', requireApiKey, (_req, res) => res.json(getAmazonGroups()));
router.post('/v1/amazon/groups/refresh', requireApiKey, async (_req, res, next) => {
  try { const result = await refreshAmazonGroups(); recordTelemetry('amazon_groups_refreshed', { group_count: result.count, retrieved_at: result.retrievedAt }); res.json(result); }
  catch (error) { next(error); }
});
router.post('/v1/amazon/inventory/refresh', requireApiKey, async (_req, res, next) => {
  try {
    const result = await refreshAmazonInventory();
    recordTelemetry('amazon_inventory_refreshed', { device_count: result.count, retrieved_at: result.retrievedAt });
    res.json(result);
  }
  catch (error) { res.status(409).json({ error: 'amazon_inventory_unavailable', message: String(error?.message || error) }); }
});

router.get('/v1/status', requireApiKey, async (_req, res, next) => {
  try {
    res.json({
      service: 'alexa-manager-advanced', version: config.appVersion,
      phase: 'hubitat-lan-integration', amazonSkill: 'not-configured',
      directiveInterfaces: ['Alexa.Discovery', 'Alexa.PowerController', 'Alexa.RangeController', 'Alexa.ReportState'],
      backend: 'mixed', deviceCount: (await amaInventory.list()).length,
      hubitatBackend: 'lan-push-and-command-callback',
      telemetry: influxStatus(),
      amazon: amazonStatus()
    });
  } catch (error) { next(error); }
});

// Authenticated health snapshot consumed by the Hubitat Parent for the single
// AMA System Monitor child device. InfluxDB reachability is checked on demand.
router.get('/v1/monitoring/status', requireApiKey, async (_req, res) => {
  const influx = await checkInfluxHealth();
  res.json({
    service: 'alexa-manager-advanced',
    version: config.appVersion,
    status: 'ok',
    environment: config.nodeEnv,
    startedAt: serviceStartedAt,
    uptimeSeconds: Math.floor(process.uptime()),
    checkedAt: new Date().toISOString(),
    hubitat: {
      lastHeartbeatReceivedAt: lastHubitatHeartbeatReceivedAt,
      lastEventReceivedAt: lastHubitatEventReceivedAt,
      eventCount: hubitatEventCount,
      heartbeatCount: hubitatHeartbeatCount,
      lastHeartbeatWrittenAt: influx.lastHubitatHeartbeatWriteAt
    },
    influx,
    amazon: amazonStatus()
  });
});

router.post('/v1/devices', requireApiKey, async (req, res, next) => {
  try {
    const device = await amaInventory.create(req.body || {});
    res.status(201).json(publicAmaDevice(device));
  } catch (error) {
    if (error instanceof TypeError || error instanceof RangeError || error.message === 'endpointId already exists') return res.status(400).json({ error: 'invalid_device', message: error.message });
    next(error);
  }
});

router.get('/v1/devices', requireApiKey, async (_req, res, next) => {
  try { res.json({ devices: (await amaInventory.list()).map(publicAmaDevice) }); } catch (error) { next(error); }
});

// Register a prepared Hubitat device for AMA exposure. The Parent callback URL
// is read from the NAS-side Parent registration and is never sent back to the
// browser or included in the public device registry response.
router.post('/v1/console/exposure', requireApiKey, async (req, res, next) => {
  try {
    const body = req.body || {};
    const hubitatDeviceId = String(body.hubitatDeviceId || '').trim();
    if (!/^[A-Za-z0-9_-]{1,64}$/.test(hubitatDeviceId)) return res.status(400).json({ error: 'invalid_hubitat_device_id' });
    const registration = await getParentRegistration();
    if (!registration?.snapshotUrl || !registration?.commandUrl || !registration?.registryRefreshUrl) {
      return res.status(503).json({ error: 'parent_registration_incomplete', message: 'The Hubitat Parent snapshot, command, and registry-refresh callbacks are not registered with the NAS.' });
    }
    const parentResponse = await fetch(registration.snapshotUrl, { headers: { Accept: 'application/json' }, signal: AbortSignal.timeout(12000) });
    if (!parentResponse.ok) return res.status(503).json({ error: 'parent_unavailable', message: `Hubitat Parent snapshot returned HTTP ${parentResponse.status}.` });
    const parentSnapshot = await parentResponse.json();
    if (!parentSnapshot || typeof parentSnapshot !== 'object') return res.status(503).json({ error: 'parent_snapshot_invalid' });

    const inventory = await refreshHubitatInventory();
    const source = inventory.devices?.[hubitatDeviceId];
    if (!source) return res.status(404).json({ error: 'hubitat_device_not_found' });
    const capabilities = normalizeCapabilityKeys(body.capabilities);
    if (!capabilities.length) return res.status(400).json({ error: 'no_supported_alexa_capabilities', message: 'Select at least one supported Alexa capability before exposure.' });
    const friendlyName = String(body.friendlyName || source.hubitatLabel || source.hubitatName || `Hubitat device ${hubitatDeviceId}`).trim().slice(0, 128);
    const endpointId = `hubitat-${hubitatDeviceId}`;
    const device = await amaInventory.registerHubitat({ endpointId, hubitatDeviceId, friendlyName, capabilities,
      commandUrl: registration.commandUrl,
      modelName: String(source.driverType || 'Hubitat Device').slice(0, 128),
      buttonCount: source.currentValues?.numberOfButtons, currentValues: source.currentValues,
      description: 'Hubitat device exposed by Alexa Manager Advanced', enabled: true });
    const parentRefresh = await notifyParentRegistryChanged();
    if (!parentRefresh.ok) {
      await amaInventory.setEnabled(endpointId, false);
      return res.status(503).json({ error: 'parent_registry_refresh_failed', message: 'Endpoint was registered but disabled because the Parent did not confirm its registry refresh.', parentRefresh });
    }
    const verifyResponse = await fetch(registration.snapshotUrl, { headers: { Accept: 'application/json' }, signal: AbortSignal.timeout(12000) });
    const verifiedSnapshot = verifyResponse.ok ? await verifyResponse.json() : null;
    const authorizedIds = new Set((Array.isArray(verifiedSnapshot?.authorizedHubitatDeviceIds) ? verifiedSnapshot.authorizedHubitatDeviceIds : []).map(String));
    if (!authorizedIds.has(hubitatDeviceId)) {
      await amaInventory.setEnabled(endpointId, false);
      return res.status(409).json({ error: 'dynamic_parent_grant_unverified', message: 'The Parent did not verify its dynamic device grant. The endpoint has been disabled and is not available to Alexa.' });
    }
    const alexaUpdate = await alexaEventGateway.sendAddOrUpdateReport(device);
    if (!alexaUpdate.ok) {
      await appendConsoleActivity({ type: 'ama_endpoint_registered_alexa_update_pending', endpointId, hubitatDeviceId, message: alexaUpdate.message });
      return res.status(502).json({ error: 'alexa_add_or_update_report_failed', registered: true, endpointId, parentAuthorizationVerified: true, alexaUpdate, message: 'AMA registration and Parent authorization succeeded, but Alexa did not accept the targeted AddOrUpdateReport. The endpoint remains registered; retry the exposure operation after correcting Alexa Event Gateway authorization.' });
    }
    await appendConsoleActivity({ type: 'ama_endpoint_exposed', endpointId, hubitatDeviceId, capabilities, friendlyName, integration: 'parent_adapter', alexaUpdateAccepted: true });
    recordTelemetry('ama_endpoint_exposed', { endpoint_id: endpointId, hubitat_device_id: hubitatDeviceId, capabilities, alexa_update_accepted: true });
    return res.status(201).json({ device: publicAmaDevice(device), integration: 'parent_adapter', parentAuthorizationVerified: true, alexaUpdateAccepted: true, alexaUpdate });
  } catch (error) {
    if (error instanceof TypeError || error instanceof RangeError) return res.status(400).json({ error: 'invalid_exposure_request', message: error.message });
    next(error);
  }
});

// Stage 4B: register the explicitly approved Exposure Batch. Hubitat inventory
// is validated directly against the NAS-owned devicesList cache; no Parent-side
// candidate selector or authorization list participates in approval.
router.post('/v1/console/exposure/batch', requireApiKey, async (req, res, next) => {
  try {
    const submitted = Array.isArray(req.body?.devices) ? req.body.devices : [];
    if (!submitted.length) return res.status(400).json({ error: 'empty_exposure_batch', message: 'No approved devices were submitted.' });
    if (submitted.length > 100) return res.status(400).json({ error: 'exposure_batch_too_large', message: 'A batch may contain at most 100 devices.' });

    // Stage 4B must use the same Parent-owned device-I/O boundary as the
    // single-device exposure route. The Parent's hidden Hubitat selector is a
    // platform permission grant; it is not a Console approval policy.
    const registration = await getParentRegistration();
    if (!registration?.snapshotUrl || !registration?.commandUrl || !registration?.registryRefreshUrl) {
      return res.status(503).json({ error: 'parent_registration_incomplete', message: 'The Hubitat Parent snapshot, command, and registry-refresh callbacks are not registered with the NAS.' });
    }
    const parentResponse = await fetch(registration.snapshotUrl, {
      headers: { Accept: 'application/json' }, signal: AbortSignal.timeout(12000)
    });
    if (!parentResponse.ok) throw new Error(`Hubitat Parent snapshot returned HTTP ${parentResponse.status}`);
    const parentSnapshot = await parentResponse.json();
    if (!parentSnapshot || typeof parentSnapshot !== 'object') {
      return res.status(503).json({ error: 'parent_snapshot_invalid', message: 'The Hubitat Parent did not return a valid authorization snapshot.' });
    }

    const inventory = await refreshHubitatInventory();
    const known = inventory.devices || {};
    const seen = new Set();
    const validated = submitted.map((item) => {
      const id = String(item?.hubitatDeviceId || '').trim();
      if (!/^[A-Za-z0-9_-]{1,64}$/.test(id)) throw new TypeError(`Invalid Hubitat device ID: ${id}`);
      if (seen.has(id)) throw new TypeError(`Duplicate Hubitat device ID in batch: ${id}`);
      seen.add(id);
      if (!known[id]) throw new TypeError(`Hubitat device ${id} is not present in the current NAS inventory.`);
      if (item?.approval?.approved !== true) throw new TypeError(`Hubitat device ${id} was not explicitly approved in Step 4A.`);
      // Parent dynamic grant is created when the new endpoint is registered
      // and its registry is refreshed below; do not require prior manual selection.
      const capabilities = normalizeCapabilityKeys(item.capabilities);
      if (!capabilities.length) throw new TypeError(`Hubitat device ${id} has no supported Alexa capabilities.`);
      const friendlyName = String(item.friendlyName || item.identity?.alexaDeviceName || '').trim();
      if (!friendlyName || friendlyName.length > 128) throw new TypeError(`Hubitat device ${id} has an invalid Alexa device name.`);
      const source = known[id];
      return { item, id, capabilities, friendlyName, source };
    });

    const results = [];
    for (const entry of validated) {
      try {
        const { item, id, capabilities, friendlyName, source } = entry;
        const endpointId = `hubitat-${id}`;
        const device = await amaInventory.registerHubitat({
          endpointId, hubitatDeviceId: id, friendlyName, capabilities,
          commandUrl: registration.commandUrl,
          modelName: String(source.driverType || item.hubitat?.driverType || 'Hubitat Device').slice(0, 128),
          buttonCount: source.currentValues?.numberOfButtons ?? item.hubitat?.currentValues?.numberOfButtons,
          currentValues: source.currentValues || item.hubitat?.currentValues,
          description: `Hubitat device exposed by AMA; ${String(item.classification || 'Unclassified')} / ${String(item.primaryDeviceType || 'Unassigned')}`.slice(0, 256),
          enabled: true,
          exposureConfiguration: {
            classification: item.classification || '', primaryDeviceType: item.primaryDeviceType || '',
            hubitat: item.hubitat || { name: source.hubitatName, label: source.hubitatLabel, driverType: source.driverType },
            identity: item.identity || {}, room: item.room || {}, alexaGroup: item.alexaGroup || {},
            preparation: item.preparation || {}, approval: item.approval || {}, submittedAt: req.body?.submittedAt || new Date().toISOString()
          }
        });
        // Registration is provisional. Do not record a successful Exposure
        // until Parent authorization is verified and Alexa accepts the
        // targeted AddOrUpdateReport below.
        results.push({ hubitatDeviceId: id, endpointId, ok: true, device: publicAmaDevice(device) });
      } catch (error) {
        results.push({ hubitatDeviceId: entry.id, ok: false, message: String(error?.message || error).slice(0, 300) });
      }
    }
    const parentRefresh = await notifyParentRegistryChanged();
    let authorizedAfterRefresh = new Set();
    let parentVerification = { ok: false, reason: 'parent_registry_refresh_not_confirmed' };
    if (parentRefresh.ok) {
      try {
        const verifyResponse = await fetch(registration.snapshotUrl, { headers: { Accept: 'application/json' }, signal: AbortSignal.timeout(12000) });
        if (verifyResponse.ok) {
          const verifiedSnapshot = await verifyResponse.json();
          authorizedAfterRefresh = new Set((Array.isArray(verifiedSnapshot.authorizedHubitatDeviceIds) ? verifiedSnapshot.authorizedHubitatDeviceIds : []).map(String));
          parentVerification = { ok: true, authorizedDeviceCount: authorizedAfterRefresh.size };
        } else parentVerification = { ok: false, reason: `parent_snapshot_http_${verifyResponse.status}` };
      } catch (error) { parentVerification = { ok: false, reason: String(error?.message || error).slice(0, 240) }; }
    }
    for (const result of results) {
      if (!result.ok) continue;
      if (!parentVerification.ok || !authorizedAfterRefresh.has(String(result.hubitatDeviceId))) {
        await amaInventory.setEnabled(result.endpointId, false);
        result.ok = false;
        result.disabled = true;
        result.message = 'Parent did not verify the dynamic Hubitat device grant after registry refresh. Endpoint was disabled and is not available to Alexa.';
      } else {
        result.parentAuthorizationVerified = true;
        const registeredDevice = await amaInventory.get(result.endpointId);
        const alexaUpdate = await alexaEventGateway.sendAddOrUpdateReport(registeredDevice);
        result.registered = true;
        result.requestedCapabilities = [...(registeredDevice.capabilities || [])];
        result.advertisedInterfaces = [...(alexaUpdate.advertisedInterfaces || [])];
        result.alexaUpdateAccepted = alexaUpdate.ok === true;
        result.alexaUpdate = alexaUpdate;
        if (!alexaUpdate.ok) {
          result.ok = false;
          result.message = `AMA registration and Parent authorization succeeded, but Alexa did not accept AddOrUpdateReport: ${alexaUpdate.message}`;
          await appendConsoleActivity({ type: 'ama_endpoint_registered_alexa_update_pending', endpointId: result.endpointId, hubitatDeviceId: result.hubitatDeviceId, message: alexaUpdate.message });
        } else {
          await appendConsoleActivity({ type: 'ama_endpoint_exposed', endpointId: result.endpointId, hubitatDeviceId: result.hubitatDeviceId, capabilities: result.requestedCapabilities, advertisedInterfaces: result.advertisedInterfaces, alexaUpdateAccepted: true });
          recordTelemetry('ama_endpoint_exposed', { endpoint_id: result.endpointId, hubitat_device_id: result.hubitatDeviceId, capabilities: result.requestedCapabilities, advertised_interfaces: result.advertisedInterfaces, alexa_update_accepted: true });
        }
      }
    }
    return res.status(results.some(x => x.ok) ? 201 : 409).json({
      submitted: submitted.length, succeeded: results.filter(x => x.ok).length,
      failed: results.filter(x => !x.ok).length, devices: results, parentRefresh, parentVerification,
      integration: 'parent_adapter', completionCriterion: 'parent_authorization_and_alexa_add_or_update_report_accepted'
    });
  } catch (error) {
    if (error instanceof TypeError || error instanceof RangeError) return res.status(400).json({ error: 'invalid_exposure_batch', message: error.message });
    next(error);
  }
});

// Compatibility endpoint for authenticated direct registration. The Parent
// callback always comes from the NAS-held Parent registration, never the client.
router.put('/v1/devices/:endpointId', requireApiKey, async (req, res, next) => {
  try {
    if (req.params.endpointId !== req.body?.endpointId) return res.status(400).json({ error: 'endpoint_mismatch' });
    const device = await amaInventory.registerHubitat(req.body || {});
    recordTelemetry('hubitat_device_registered', { endpoint_id: device.endpointId, backend: device.backend });
    res.status(200).json({ device: publicAmaDevice(device), integration: 'nas_direct_hubitat' });
  } catch (error) {
    if (error instanceof TypeError || error instanceof RangeError) return res.status(400).json({ error: 'invalid_device', message: error.message });
    next(error);
  }
});
router.post('/v1/devices/:endpointId/button-event', requireApiKey, async (req, res, next) => {
  try {
    const device = await amaInventory.get(req.params.endpointId);
    if (!device || !device.enabled) return res.status(404).json({ error: 'not_found' });
    const capability = String(req.body?.capability || '');
    if (!Array.isArray(device.capabilities) || !device.capabilities.includes(capability)) return res.status(400).json({ error: 'button_capability_not_enabled' });
    const buttonNumber = Number(req.body?.buttonNumber);
    const result = await alexaEventGateway.sendSimpleButtonEvent(device, capability, buttonNumber, req.body?.timestamp);
    if (result.ok) recordTelemetry('hubitat_button_event_forwarded', { endpoint_id: device.endpointId, capability, button_number: buttonNumber, event_id: result.eventId });
    return res.status(result.ok ? 202 : 409).json({ endpointId: device.endpointId, capability, buttonNumber, ...result });
  } catch (error) { next(error); }
});

router.put('/v1/devices/:endpointId/state', requireApiKey, async (req, res, next) => {
  try {
    const body = req.body && typeof req.body === 'object' ? req.body : {};
    const result = await processHubitatStateUpdate(req.params.endpointId, body);
    if (result?.device) recordTelemetry('hubitat_device_state_updated', { endpoint_id: result.device.endpointId, changed_properties: result.changedProperties.map(item => `${item.namespace}.${item.name}`) });
    const device = result?.device;
    return device ? res.json({ endpointId: device.endpointId, state: Object.fromEntries(['powerState', 'brightness', 'colorTemperatureInKelvin', 'contactSensor', 'motionSensor', 'temperature', 'relativeHumidity', 'connectivity'].filter(key => device[key] !== undefined).map(key => [key, device[key]])), updatedAt: device.updatedAt, changedProperties: result.changedProperties, changeReport: result.changeReport }) : res.status(404).json({ error: 'not_found' });
  } catch (error) {
    if (error instanceof TypeError) return res.status(400).json({ error: 'invalid_state', message: error.message });
    next(error);
  }
});

router.get('/v1/alexa/events/status', requireApiKey, async (_req, res) => {
  res.json(await alexaEventGateway.status());
});

router.delete('/v1/devices/:endpointId', requireApiKey, async (req, res, next) => {
  try {
    const endpointId = req.params.endpointId;
    const existing = await amaInventory.get(endpointId);
    if (!existing) return res.status(404).json({ error: 'not_found' });

    // DeleteReport is best-effort: the Alexa skill may already have been removed,
    // but that must not prevent an operator from clearing the NAS-owned AMA registry.
    let alexaDelete;
    try { alexaDelete = await alexaEventGateway.sendDeleteReport(endpointId); }
    catch (error) { alexaDelete = { ok: false, message: String(error?.message || error).slice(0, 300) }; }

    const removed = await amaInventory.remove(endpointId);
    if (!removed) return res.status(404).json({ error: 'not_found' });

    // Remove only explicit relationships that reference this AMA endpoint.
    let relationshipsRemoved = 0;
    let relationshipCleanup = { ok: true };
    try {
      const relationships = await getInventoryRelationships();
      const retainedRelationships = relationships.filter(item => item.amaEndpointId !== endpointId);
      relationshipsRemoved = relationships.length - retainedRelationships.length;
      if (relationshipsRemoved) await saveInventoryRelationships(retainedRelationships);
    } catch (error) {
      relationshipCleanup = { ok: false, message: String(error?.message || error).slice(0, 300) };
    }

    // Refresh Parent's active endpoint subscriptions after the NAS registry changes.
    const parentRegistryRefresh = await notifyParentRegistryChanged();
    await appendConsoleActivity({ type: 'ama_endpoint_removed', endpointId, alexaDeleteAccepted: Boolean(alexaDelete?.ok),
      parentRegistryRefreshAccepted: Boolean(parentRegistryRefresh?.ok), relationshipsRemoved, relationshipCleanupAccepted: relationshipCleanup.ok });
    return res.status(200).json({ removed: true, endpointId, alexaDeleteAccepted: Boolean(alexaDelete?.ok),
      alexaDelete, parentRegistryRefresh, relationshipsRemoved, relationshipCleanup,
      message: alexaDelete?.ok ? 'AMA endpoint removed; Alexa accepted DeleteReport.' : 'AMA endpoint removed locally. Alexa DeleteReport was not accepted; no retry is required for the NAS registry.' });
  } catch (error) { next(error); }
});

// Lambda relay entry point. The API key authenticates the relay; the Alexa bearer token authenticates the linked user.
router.post('/v1/alexa/directive', requireApiKey, async (req, res, next) => {
  const startedAt = Date.now();
  const directive = req.body?.directive;
  const requestHeader = directive?.header || {};
  const directiveName = `${requestHeader.namespace || 'unknown'}.${requestHeader.name || 'unknown'}`;
  log('info', 'Alexa directive accepted by NAS API-key gate', { directive: directiveName, payloadVersion: requestHeader.payloadVersion || null, messageIdPresent: Boolean(requestHeader.messageId), correlationTokenPresent: Boolean(requestHeader.correlationToken), contentLength: Number(req.get('content-length') || 0), hasBearerToken: Boolean(directive?.payload?.scope?.token || directive?.endpoint?.scope?.token || directive?.payload?.grantee?.token) });
  try {
    const result = await handleAlexaDirective(req.body);
    const callbackAt = new Date().toISOString();
    alexaCallbackCount += 1;
    alexaLastCallbackReceivedAt = callbackAt;
    alexaLastDirective = `${directive?.header?.namespace || 'unknown'}.${directive?.header?.name || 'unknown'}`;
    const callbackSucceeded = result?.event?.header?.name !== 'ErrorResponse';
    if (callbackSucceeded) { alexaCallbackSuccessCount += 1; alexaLastCallbackSuccessAt = callbackAt; }
    const responseName = result?.event?.header?.name || 'unknown';
    const endpointCount = Array.isArray(result?.event?.payload?.endpoints) ? result.event.payload.endpoints.length : null;
    const errorType = result?.event?.payload?.type || 'none';
    recordTelemetry('alexa_directive', {
      namespace: directive?.header?.namespace || 'unknown',
      directive_name: directive?.header?.name || 'unknown',
      response_name: responseName,
      error_type: errorType
    });
    log(responseName === 'ErrorResponse' ? 'warn' : 'info', 'Alexa directive handled by NAS', { directive: directiveName, response: responseName, errorType, endpointCount, durationMs: Date.now() - startedAt, callbackCount: alexaCallbackCount, callbackSuccessCount: alexaCallbackSuccessCount });
    res.json(result);
  } catch (error) {
    log('error', 'Alexa directive handler threw an exception', { directive: directiveName, durationMs: Date.now() - startedAt, message: String(error?.message || error).slice(0, 500), name: error?.name || 'Error' });
    next(error);
  }
});


// Hubitat-to-NAS telemetry intake. The Hubitat Parent authenticates this request;
// the NAS owns normalization and the InfluxDB schema.
router.post('/v1/telemetry/hubitat-event', requireApiKey, (req, res) => {
  try {
    const event = req.body || {};
    const eventName = String(event.event || event.eventName || 'hubitat_event').slice(0, 64);
    const receivedPayload = event.payload && typeof event.payload === 'object' && !Array.isArray(event.payload)
      ? event.payload : {};
    const payload = receivedPayload.payload && typeof receivedPayload.payload === 'object' && !Array.isArray(receivedPayload.payload)
      ? receivedPayload.payload : receivedPayload;
    const endpointId = payload.endpointId || payload.endpoint_id || event.endpointId || event.endpoint_id;
    const hubitatDeviceId = payload.hubitatDeviceId || payload.hubitat_device_id ||
      (typeof endpointId === 'string' && endpointId.startsWith('hubitat-') ? endpointId.slice(8) : undefined);
    const deviceName = payload.deviceName || payload.device_name;
    const attribute = payload.attribute || payload.name;
    const value = payload.value;
    const powerState = payload.powerState || payload.power_state ||
      (attribute === 'switch' && value != null ? String(value).toUpperCase() : undefined);
    const eventTimestamp = receivedPayload.eventTimestamp || payload.timestamp || payload.eventTimestamp || event.timestamp;

    const receivedAt = new Date().toISOString();
    if (eventName.toLowerCase() === 'hubitat.heartbeat' || eventName.toLowerCase() === 'hubitat_heartbeat') {
      lastHubitatHeartbeatReceivedAt = receivedAt;
      hubitatHeartbeatCount += 1;
      recordTelemetry('hubitat_heartbeat', {
        hubitat_version: payload.hubitatVersion == null ? undefined : String(payload.hubitatVersion),
        monitoring_version: payload.monitoringVersion == null ? undefined : String(payload.monitoringVersion),
        heartbeat_timestamp: eventTimestamp == null ? undefined : String(eventTimestamp),
        received_at: receivedAt
      }, { origin: 'hubitat' });
    } else {
      lastHubitatEventReceivedAt = receivedAt;
      hubitatEventCount += 1;
      recordTelemetry('hubitat_event', {
        hubitat_device_id: hubitatDeviceId == null ? undefined : String(hubitatDeviceId),
        device_name: deviceName == null ? undefined : String(deviceName),
        attribute: attribute == null ? undefined : String(attribute),
        value: value == null ? undefined : String(value),
        power_state: powerState == null ? undefined : String(powerState).toUpperCase(),
        event_name: eventName,
        event_timestamp: eventTimestamp == null ? undefined : String(eventTimestamp),
        payload: JSON.stringify(event).slice(0, 4000)
      }, {
        endpoint_id: endpointId == null ? undefined : String(endpointId),
        origin: 'hubitat'
      });
    }
    res.status(202).json({ accepted: true, event: eventName, endpointId: endpointId || null, receivedAt });
  } catch (error) {
    res.status(400).json({ error: 'invalid_telemetry_event', message: error.message });
  }
});

// NAS-to-InfluxDB telemetry controls. Test writes are independent of continuous reporting.
router.get('/v1/telemetry/status', requireApiKey, (_req, res) => {
  res.json(influxStatus());
});
router.post('/v1/telemetry/test', requireApiKey, async (_req, res) => {
  const verifiedAt = new Date().toISOString();
  const result = await testInfluxWrite();
  const prior = (await getIntegrationHealth()).influx || {};
  const verification = {
    lastVerifiedAt: verifiedAt,
    lastVerifiedStatus: result.success ? 'SUCCESS' : 'FAILED',
    ...(result.success ? { lastSuccessfulWriteAt: result.timestamp || verifiedAt } : (prior.lastSuccessfulWriteAt ? { lastSuccessfulWriteAt: prior.lastSuccessfulWriteAt } : {})),
    lastVerificationError: result.success ? null : String(result.error || 'InfluxDB test write failed').slice(0, 400)
  };
  await saveIntegrationTest('influx', verification);
  await appendConsoleActivity({ type: 'influx_write_test', status: verification.lastVerifiedStatus, verifiedAt, error: verification.lastVerificationError });
  res.status(result.success ? 200 : 502).json({ ...result, verifiedAt, lastVerifiedStatus: verification.lastVerifiedStatus });
});
export default router;
