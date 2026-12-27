import { Router } from 'express';
import { timingSafeEqual, randomUUID } from 'node:crypto';
import { config } from '../config.js';
import { amaInventory } from '../ama-inventory.js';
import { handleAlexaDirective } from '../alexa.js';
import { amazonStatus, startAmazonLogin, getAmazonRemote } from '../amazon-auth.js';
import { getAmazonInventory, refreshAmazonInventory } from '../amazon-inventory.js';
import { getAmazonGroups, refreshAmazonGroups } from '../amazon-groups.js';
import { refreshAmazonVoiceHistory } from '../amazon-voice-history.js';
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
import { sendParentLog } from '../parent-log-bridge.js';
import { getVoiceActivityHistory } from '../voice-activity.js';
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

async function recordExposureAttemptFailure({ endpointId, hubitatDeviceId, friendlyName, stage, errorCode, httpStatus, message, returnedToAvailable }) {
  const event = {
    type: 'ama_exposure_attempt_failed', status: 'failed', endpointId: endpointId || `hubitat-${hubitatDeviceId}`,
    hubitatDeviceId: String(hubitatDeviceId || ''), friendlyName: String(friendlyName || `Hubitat device ${hubitatDeviceId || 'unknown'}`).slice(0, 128),
    stage: String(stage || 'unknown'), errorCode: errorCode || null, httpStatus: Number.isFinite(Number(httpStatus)) ? Number(httpStatus) : null,
    message: String(message || 'Exposure attempt failed').slice(0, 500), returnedToAvailable: returnedToAvailable === true
  };
  await appendConsoleActivity(event);
  recordTelemetry('ama_exposure_attempt_failed', {
    endpoint_id: event.endpointId, hubitat_device_id: event.hubitatDeviceId, stage: event.stage,
    error_code: event.errorCode, http_status: event.httpStatus, returned_to_available: event.returnedToAvailable
  });
  const statusText = event.httpStatus ? `HTTP ${event.httpStatus}` : (event.errorCode || 'operation failure');
  await sendParentLog(`Device failed to be connected to Alexa — ${event.friendlyName} (Hubitat ${event.hubitatDeviceId}); stage=${event.stage}; ${statusText}; ${event.message}${event.returnedToAvailable ? '; returned to Available for retry' : ''}.`, 'warn');
  return event;
}

async function retainFailedExposureEndpoint({ endpointId, hubitatDeviceId, friendlyName, stage, errorCode, httpStatus, message, priorRecord = null, refreshParent = stage === 'alexa_add_or_update_report' }) {
  const existing = await amaInventory.get(endpointId);
  if (!existing) return { retained: false, reason: 'endpoint_record_missing' };
  // A failed first exposure remains in the NAS registry, disabled and visibly
  // marked. A previously live endpoint keeps its prior enablement while the
  // failed reconfiguration is recorded separately.
  const keepEnabled = priorRecord?.lastAlexaDiscoveryAt ? priorRecord.enabled !== false : false;
  const failure = {
    status: 'failed', stage: String(stage || 'unknown'), errorCode: errorCode || null,
    httpStatus: Number.isFinite(Number(httpStatus)) ? Number(httpStatus) : null,
    message: String(message || 'Exposure attempt failed').slice(0, 500),
    hubitatDeviceId: String(hubitatDeviceId || ''), friendlyName: String(friendlyName || '').slice(0, 128)
  };
  await amaInventory.recordExposureFailure(endpointId, failure, keepEnabled);
  const parentRefresh = refreshParent ? await notifyParentRegistryChanged() : null;
  return { retained: true, enabled: keepEnabled, parentRefresh };
}

async function removeFailedProvisionalEndpoint(endpointId, priorRecord = null) {
  // Do not delete an endpoint that Alexa has previously discovered. A failed
  // reconfiguration of a previously live endpoint is not a first-exposure failure.
  if (!endpointId || priorRecord?.lastAlexaDiscoveryAt) return { removed: false, reason: 'previously_discovered_endpoint_preserved' };
  const current = await amaInventory.get(endpointId);
  if (!current || current.enabled !== false) return { removed: false, reason: 'endpoint_not_disabled' };
  await amaInventory.remove(endpointId);
  let relationshipsRemoved = 0;
  try {
    const relationships = await getInventoryRelationships();
    const retained = relationships.filter(item => item.amaEndpointId !== endpointId);
    relationshipsRemoved = relationships.length - retained.length;
    if (relationshipsRemoved) await saveInventoryRelationships(retained);
  } catch (error) {
    log('warn', 'Could not remove relationships for failed provisional AMA endpoint', { endpointId, message: String(error?.message || error) });
  }
  return { removed: true, relationshipsRemoved };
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
  await sendParentLog('Hubitat inventory refresh started (direct NAS-to-Hubitat request).', 'info');
  try {
    const inventory = await refreshHubitatInventory();
    await appendConsoleActivity({ type: 'direct_hubitat_inventory_refreshed', deviceCount: inventory.deviceCount, retrievedAt: inventory.retrievedAt });
    await sendParentLog(`Hubitat inventory refresh completed — ${inventory.deviceCount} devices; retrievedAt=${inventory.retrievedAt}.`, 'info');
    recordTelemetry('direct_hubitat_inventory_refreshed', { device_count: inventory.deviceCount });
    return res.json({ ...inventory, stale: false, lastError: null });
  } catch (error) {
    const message = String(error?.message || error).slice(0, 400);
    await sendParentLog(`Hubitat inventory refresh failed — ${message}`, 'warn');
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

// Rebuild the Parent's dynamic Hubitat device grants and event subscriptions
// from the NAS-owned enabled endpoint registry. This does not alter approvals,
// endpoint enablement, capability selections, or Alexa exposure.
router.post('/v1/console/maintenance/parent-access/rebuild', requireApiKey, async (req, res, next) => {
  const requestedAt = new Date().toISOString();
  try {
    const registration = await getParentRegistration();
    if (!registration?.registryRefreshUrl || !registration?.snapshotUrl) {
      return res.status(503).json({
        error: 'parent_maintenance_callbacks_not_registered',
        message: 'The Hubitat Parent registry-refresh and snapshot callbacks must both be registered.'
      });
    }

    const beforeResponse = await fetch(registration.snapshotUrl, {
      headers: { Accept: 'application/json' }, signal: AbortSignal.timeout(12000)
    });
    if (!beforeResponse.ok) {
      return res.status(503).json({ error: 'parent_snapshot_unavailable', message: `Parent snapshot returned HTTP ${beforeResponse.status}.` });
    }
    const before = await beforeResponse.json();
    const beforeRefreshedAt = before?.amaDeviceSubscriptions?.refreshedAt || null;

    const parentResponse = await fetch(registration.registryRefreshUrl, {
      method: 'POST',
      headers: { Accept: 'application/json', 'Content-Type': 'application/json' },
      body: JSON.stringify({ source: 'ama-monitoring-maintenance', requestedAt }),
      signal: AbortSignal.timeout(10000)
    });
    const parentResponseText = await parentResponse.text();
    let parentResponseBody = {};
    try { parentResponseBody = parentResponseText ? JSON.parse(parentResponseText) : {}; }
    catch { parentResponseBody = { message: parentResponseText.slice(0, 300) }; }
    if (!parentResponse.ok) {
      throw new Error(`Parent registry refresh returned HTTP ${parentResponse.status}: ${parentResponseBody.message || parentResponseBody.error || 'No detail supplied'}`);
    }

    // Hubitat's callback acknowledges the request before its asynchronous NAS
    // registry fetch completes. Poll the Parent snapshot for a changed refresh
    // timestamp instead of treating HTTP 202 as proof that rebuilding finished.
    let after = null;
    let snapshotError = null;
    const deadline = Date.now() + 15000;
    while (Date.now() < deadline) {
      await new Promise(resolve => setTimeout(resolve, 500));
      try {
        const response = await fetch(registration.snapshotUrl, {
          headers: { Accept: 'application/json' }, signal: AbortSignal.timeout(8000)
        });
        if (!response.ok) throw new Error(`Parent snapshot returned HTTP ${response.status}`);
        const candidate = await response.json();
        const candidateRefreshAt = candidate?.amaDeviceSubscriptions?.refreshedAt || null;
        if (candidateRefreshAt && candidateRefreshAt !== beforeRefreshedAt) {
          after = candidate;
          break;
        }
      } catch (error) { snapshotError = String(error?.message || error).slice(0, 300); }
    }

    if (!after) {
      const message = snapshotError || 'Parent accepted the refresh request, but its subscription refresh timestamp did not advance within 15 seconds.';
      await appendConsoleActivity({ type: 'parent_device_access_maintenance', status: 'verification_timeout', requestedAt, message });
      await sendParentLog(`Parent device-access maintenance verification timed out: ${message}`, 'warn');
      return res.status(504).json({ verified: false, parentRefresh: { ok: true, status: parentResponse.status, response: parentResponseBody }, message });
    }

    const endpoints = (await amaInventory.list()).filter(device =>
      device?.backend === 'hubitat' && device.enabled !== false && device.hubitatDeviceId != null
    );
    const authorizedIds = new Set((Array.isArray(after.authorizedHubitatDeviceIds) ? after.authorizedHubitatDeviceIds : []).map(String));
    const active = after?.amaDeviceSubscriptions?.active && typeof after.amaDeviceSubscriptions.active === 'object'
      ? after.amaDeviceSubscriptions.active : {};
    const missingAuthorization = endpoints
      .filter(device => !authorizedIds.has(String(device.hubitatDeviceId)))
      .map(device => ({
        endpointId: device.endpointId,
        hubitatDeviceId: String(device.hubitatDeviceId),
        friendlyName: device.friendlyName || `Hubitat device ${device.hubitatDeviceId}`
      }));
    const summary = {
      enabledHubitatEndpointCount: endpoints.length,
      authorizedDeviceCount: authorizedIds.size,
      activeSubscriptionCount: Object.keys(active).length,
      skippedEndpointCount: Number(after?.amaDeviceSubscriptions?.skippedEndpointCount || 0),
      missingAuthorizationCount: missingAuthorization.length,
      missingAuthorization
    };
    const verified = true;
    await appendConsoleActivity({
      type: 'parent_device_access_maintenance',
      status: missingAuthorization.length ? 'completed_with_missing_authorizations' : 'completed',
      requestedAt,
      completedAt: new Date().toISOString(),
      parentVersion: after?.parent?.version || null,
      summary
    });
    recordTelemetry('parent_device_access_maintenance', {
      verified,
      enabled_hubitat_endpoint_count: summary.enabledHubitatEndpointCount,
      authorized_device_count: summary.authorizedDeviceCount,
      active_subscription_count: summary.activeSubscriptionCount,
      skipped_endpoint_count: summary.skippedEndpointCount,
      missing_authorization_count: summary.missingAuthorizationCount
    });
    const level = missingAuthorization.length ? 'warn' : 'info';
    await sendParentLog(
      `Parent device-access maintenance ${missingAuthorization.length ? 'completed with missing authorizations' : 'completed'}: ${summary.authorizedDeviceCount} authorized device(s), ${summary.activeSubscriptionCount} active subscription endpoint(s), ${summary.missingAuthorizationCount} enabled endpoint(s) without authorization.`,
      level
    );
    return res.json({
      verified,
      requestedAt,
      completedAt: new Date().toISOString(),
      parentRefresh: { ok: true, status: parentResponse.status, response: parentResponseBody },
      parentVersion: after?.parent?.version || null,
      subscriptionRefreshAt: after?.amaDeviceSubscriptions?.refreshedAt || null,
      summary
    });
  } catch (error) {
    const message = String(error?.message || error).slice(0, 500);
    await appendConsoleActivity({ type: 'parent_device_access_maintenance', status: 'failed', requestedAt, message });
    await sendParentLog(`Parent device-access maintenance failed: ${message}`, 'error');
    return res.status(502).json({ error: 'parent_device_access_maintenance_failed', message });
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
router.get('/v1/amazon/voice-activity/history', requireApiKey, async (req, res, next) => {
  try { res.json(await getVoiceActivityHistory({ limit: req.query.limit || 100 })); }
  catch (error) { next(error); }
});
// Explicit diagnostic retrieval only: does not persist records or affect command processing.
router.post('/v1/amazon/voice-history/refresh', requireApiKey, async (_req, res) => {
  try {
    const result = await refreshAmazonVoiceHistory();
    log('info', 'Amazon voice history retrieved', { count: result.count, durationMs: result.durationMs, responseKeys: result.responseKeys });
    res.json(result);
  } catch (error) {
    log('warn', 'Amazon voice history retrieval failed', { message: String(error?.message || error).slice(0, 400) });
    res.status(409).json({ error: 'amazon_voice_history_unavailable', message: String(error?.message || error) });
  }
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
    const priorRecord = await amaInventory.get(endpointId);
    const device = await amaInventory.registerHubitat({ endpointId, hubitatDeviceId, friendlyName, capabilities,
      commandUrl: registration.commandUrl,
      modelName: String(source.driverType || 'Hubitat Device').slice(0, 128),
      buttonCount: source.currentValues?.numberOfButtons, currentValues: source.currentValues,
      description: 'Hubitat device exposed by Alexa Manager Advanced', enabled: true });
    const parentRefresh = await notifyParentRegistryChanged();
    if (!parentRefresh.ok) {
      const message = 'Parent did not confirm its endpoint registry refresh.';
      const retained = await retainFailedExposureEndpoint({ endpointId, hubitatDeviceId, friendlyName, stage: 'parent_registry_refresh', errorCode: 'parent_registry_refresh_failed', httpStatus: 503, message, priorRecord });
      await recordExposureAttemptFailure({ endpointId, hubitatDeviceId, friendlyName, stage: 'parent_registry_refresh', errorCode: 'parent_registry_refresh_failed', httpStatus: 503, message, returnedToAvailable: false });
      return res.status(503).json({ error: 'parent_registry_refresh_failed', parentRefresh, retainedFailure: retained });
    }
    const verifyResponse = await fetch(registration.snapshotUrl, { headers: { Accept: 'application/json' }, signal: AbortSignal.timeout(12000) });
    const verifiedSnapshot = verifyResponse.ok ? await verifyResponse.json() : null;
    const authorizedIds = new Set((Array.isArray(verifiedSnapshot?.authorizedHubitatDeviceIds) ? verifiedSnapshot.authorizedHubitatDeviceIds : []).map(String));
    if (!authorizedIds.has(hubitatDeviceId)) {
      const message = 'Parent did not verify the dynamic Hubitat device grant.';
      const retained = await retainFailedExposureEndpoint({ endpointId, hubitatDeviceId, friendlyName, stage: 'parent_authorization_verification', errorCode: 'dynamic_parent_grant_unverified', httpStatus: 409, message, priorRecord });
      await recordExposureAttemptFailure({ endpointId, hubitatDeviceId, friendlyName, stage: 'parent_authorization_verification', errorCode: 'dynamic_parent_grant_unverified', httpStatus: 409, message, returnedToAvailable: false });
      return res.status(409).json({ error: 'dynamic_parent_grant_unverified', retainedFailure: retained });
    }
    const alexaUpdate = await alexaEventGateway.sendAddOrUpdateReport(device);
    if (!alexaUpdate.ok) {
      const retained = await retainFailedExposureEndpoint({ endpointId, hubitatDeviceId, friendlyName, stage: 'alexa_add_or_update_report', errorCode: alexaUpdate.error || 'alexa_add_or_update_report_failed', httpStatus: alexaUpdate.status, message: alexaUpdate.message, priorRecord });
      await recordExposureAttemptFailure({ endpointId, hubitatDeviceId, friendlyName, stage: 'alexa_add_or_update_report', errorCode: alexaUpdate.error || 'alexa_add_or_update_report_failed',
        httpStatus: alexaUpdate.status, message: alexaUpdate.message, returnedToAvailable: false });
      return res.status(502).json({ error: 'alexa_add_or_update_report_failed', endpointId, alexaUpdate, retainedFailure: retained, returnedToAvailable: false });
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
router.post('/v1/console/exposure/retry/:hubitatDeviceId', requireApiKey, async (req, res, next) => {
  try {
    const id = String(req.params.hubitatDeviceId || '').trim();
    if (!/^[A-Za-z0-9_-]{1,64}$/.test(id)) return res.status(400).json({ error: 'invalid_hubitat_device_id' });
    const endpointId = `hubitat-${id}`;
    const endpoint = await amaInventory.get(endpointId);
    if (!endpoint?.exposureFailure || endpoint.exposureFailure.status !== 'failed') return res.status(409).json({ error: 'no_retained_exposure_failure', message: 'No retained first-exposure failure exists for this device.' });
    if (endpoint.lastAlexaDiscoveryAt) return res.status(409).json({ error: 'previously_discovered_endpoint', message: 'A previously discovered endpoint cannot be cleared through the failed-first-exposure retry action.' });
    await amaInventory.remove(endpointId);
    let relationshipsRemoved = 0;
    try {
      const relationships = await getInventoryRelationships();
      const retained = relationships.filter(item => item.amaEndpointId !== endpointId);
      relationshipsRemoved = relationships.length - retained.length;
      if (relationshipsRemoved) await saveInventoryRelationships(retained);
    } catch (error) { log('warn', 'Could not remove relationships while clearing retained exposure failure for explicit retry', { endpointId, message: String(error?.message || error) }); }
    const parentRefresh = await notifyParentRegistryChanged();
    await appendConsoleActivity({ type: 'ama_exposure_failure_cleared_for_retry', status: 'retry_authorized', endpointId, hubitatDeviceId: id, friendlyName: endpoint.friendlyName, previousFailure: endpoint.exposureFailure, relationshipsRemoved });
    return res.json({ ok: true, endpointId, hubitatDeviceId: id, relationshipsRemoved, parentRefresh, message: 'Retained failure cleared by explicit user request. Device may be approved and exposed again.' });
  } catch (error) { next(error); }
});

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
        const priorRecord = await amaInventory.get(endpointId);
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
        results.push({ hubitatDeviceId: id, endpointId, ok: true, device: publicAmaDevice(device), priorRecord: priorRecord ? { lastAlexaDiscoveryAt: priorRecord.lastAlexaDiscoveryAt || null, enabled: priorRecord.enabled !== false } : null, friendlyName });
      } catch (error) {
        results.push({ hubitatDeviceId: entry.id, friendlyName: entry.friendlyName, endpointId: `hubitat-${entry.id}`, ok: false, stage: 'endpoint_registration', message: String(error?.message || error).slice(0, 300), failureRecorded: false });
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
        result.ok = false;
        result.disabled = !result.priorRecord?.lastAlexaDiscoveryAt;
        result.stage = 'parent_authorization_verification';
        result.errorCode = parentVerification.reason || 'dynamic_parent_grant_unverified';
        result.message = 'Parent did not verify the dynamic Hubitat device grant after registry refresh.';
        const retained = await retainFailedExposureEndpoint({ endpointId: result.endpointId, hubitatDeviceId: result.hubitatDeviceId, friendlyName: result.friendlyName, stage: result.stage, errorCode: result.errorCode, httpStatus: 409, message: result.message, priorRecord: result.priorRecord, refreshParent: false });
        result.returnedToAvailable = false;
        result.failureRecordRetained = retained.retained;
        await recordExposureAttemptFailure({ endpointId: result.endpointId, hubitatDeviceId: result.hubitatDeviceId, friendlyName: result.friendlyName,
          stage: result.stage, errorCode: result.errorCode, httpStatus: 409, message: result.message, returnedToAvailable: false });
        result.failureRecorded = true;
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
          result.message = `Alexa did not accept AddOrUpdateReport: ${alexaUpdate.message}`;
          result.stage = 'alexa_add_or_update_report';
          result.errorCode = alexaUpdate.error || 'alexa_add_or_update_report_failed';
          const retained = await retainFailedExposureEndpoint({ endpointId: result.endpointId, hubitatDeviceId: result.hubitatDeviceId, friendlyName: result.friendlyName, stage: result.stage, errorCode: result.errorCode, httpStatus: alexaUpdate.status, message: result.message, priorRecord: result.priorRecord, refreshParent: false });
          result.returnedToAvailable = false;
          result.failureRecordRetained = retained.retained;
          await recordExposureAttemptFailure({ endpointId: result.endpointId, hubitatDeviceId: result.hubitatDeviceId, friendlyName: result.friendlyName,
            stage: result.stage, errorCode: result.errorCode, httpStatus: alexaUpdate.status, message: result.message, returnedToAvailable: false });
          result.failureRecorded = true;
        } else {
          await appendConsoleActivity({ type: 'ama_endpoint_exposed', endpointId: result.endpointId, hubitatDeviceId: result.hubitatDeviceId, capabilities: result.requestedCapabilities, advertisedInterfaces: result.advertisedInterfaces, alexaUpdateAccepted: true });
          recordTelemetry('ama_endpoint_exposed', { endpoint_id: result.endpointId, hubitat_device_id: result.hubitatDeviceId, capabilities: result.requestedCapabilities, advertised_interfaces: result.advertisedInterfaces, alexa_update_accepted: true });
        }
      }
    }
    const needsParentUnsubscribeRefresh = results.some(item => !item.ok && item.stage === 'alexa_add_or_update_report' && item.failureRecordRetained === true);
    const cleanupParentRefresh = needsParentUnsubscribeRefresh ? await notifyParentRegistryChanged() : null;
    const requeuedCount = 0;
    for (const result of results.filter(item => !item.ok && item.failureRecorded !== true)) {
      result.stage = result.stage || 'endpoint_registration';
      result.errorCode = 'endpoint_registration_failed';
      result.returnedToAvailable = false;
      await recordExposureAttemptFailure({ endpointId: result.endpointId, hubitatDeviceId: result.hubitatDeviceId, friendlyName: result.friendlyName,
        stage: result.stage, errorCode: result.errorCode, message: result.message || 'Endpoint registration failed.', returnedToAvailable: false });
    }
    results.forEach(result => { delete result.priorRecord; delete result.failureRecorded; });
    return res.status(results.some(x => x.ok) ? 201 : 409).json({
      submitted: submitted.length, succeeded: results.filter(x => x.ok).length,
      failed: results.filter(x => !x.ok).length, devices: results, parentRefresh, parentVerification, cleanupParentRefresh,
      failedDevicesRetained: results.filter(x => !x.ok && x.failureRecordRetained === true).length, returnedToAvailable: 0,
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

// Requeue legacy disabled first-exposure records created by the former HTTP 409
// authorization failure. Dry-run is the default; apply=true removes only disabled
// Hubitat endpoints that have never been observed by Alexa.
router.post('/v1/console/exposure/requeue-disabled', requireApiKey, async (req, res, next) => {
  try {
    const records = (await amaInventory.list()).filter(device =>
      device?.backend === 'hubitat' && device.enabled === false && !device.lastAlexaDiscoveryAt && device.hubitatDeviceId != null
    );
    const candidates = records.map(device => ({ endpointId: device.endpointId, hubitatDeviceId: String(device.hubitatDeviceId), friendlyName: device.friendlyName || `Hubitat device ${device.hubitatDeviceId}` }));
    if (req.body?.apply !== true) return res.json({ dryRun: true, candidateCount: candidates.length, candidates });

    const results = [];
    for (const device of records) {
      try {
        const removed = await amaInventory.remove(device.endpointId);
        let relationshipsRemoved = 0;
        const relationships = await getInventoryRelationships();
        const retained = relationships.filter(item => item.amaEndpointId !== device.endpointId);
        relationshipsRemoved = relationships.length - retained.length;
        if (relationshipsRemoved) await saveInventoryRelationships(retained);
        const result = { endpointId: device.endpointId, hubitatDeviceId: String(device.hubitatDeviceId), friendlyName: device.friendlyName, removed, relationshipsRemoved };
        results.push(result);
        await appendConsoleActivity({ type: 'ama_endpoint_requeued', status: 'returned_to_available', ...result, reason: 'Legacy disabled first-exposure registration cleared; eligible for a new Discovery/Exposure attempt.' });
      } catch (error) {
        results.push({ endpointId: device.endpointId, hubitatDeviceId: String(device.hubitatDeviceId), removed: false, error: String(error?.message || error).slice(0, 300) });
      }
    }
    const parentRegistryRefresh = await notifyParentRegistryChanged();
    const removedCount = results.filter(item => item.removed).length;
    await appendConsoleActivity({ type: 'ama_disabled_endpoints_requeued', status: 'completed', candidateCount: candidates.length, removedCount, parentRegistryRefreshAccepted: parentRegistryRefresh.ok });
    if (removedCount) await sendParentLog(`Requeued ${removedCount} previously disabled first-exposure device(s). Their failed registrations were cleared; devices are available for another Discovery/Exposure attempt.`, 'info');
    return res.json({ dryRun: false, candidateCount: candidates.length, removedCount, results, parentRegistryRefresh });
  } catch (error) { next(error); }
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
