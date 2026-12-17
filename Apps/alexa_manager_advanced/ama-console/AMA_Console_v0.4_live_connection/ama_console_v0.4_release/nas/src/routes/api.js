import { Router } from 'express';
import { timingSafeEqual } from 'node:crypto';
import { readFile, writeFile, rename, mkdir } from 'node:fs/promises';
import { dirname } from 'node:path';
import { config } from '../config.js';
import { deviceStore } from '../device-store.js';
import { handleAlexaDirective } from '../alexa.js';
import { amazonStatus, getAmazonInventory, refreshAmazonInventory, startAmazonLogin } from '../amazon.js';
import { influxStatus, checkInfluxHealth, testInfluxWrite, recordTelemetry } from '../influx.js';
const router = Router();
const consoleOrigins = new Set(['http://myama', 'https://myama', 'http://myama.e-wiz.world', 'https://myama.e-wiz.world']);
router.use((req, res, next) => {
  const origin = req.get('origin');
  if (origin && consoleOrigins.has(origin)) {
    res.set('Access-Control-Allow-Origin', origin);
    res.set('Vary', 'Origin');
    res.set('Access-Control-Allow-Headers', 'Authorization, Content-Type');
    res.set('Access-Control-Allow-Methods', 'GET, POST, OPTIONS');
  }
  if (req.method === 'OPTIONS') return res.status(204).end();
  next();
});

async function readParentRegistration() {
  try { return JSON.parse(await readFile(config.consoleParentFile, 'utf8')); }
  catch (error) { if (error.code === 'ENOENT') return null; throw error; }
}
async function saveParentRegistration(value) {
  await mkdir(dirname(config.consoleParentFile), { recursive: true });
  const temp = `${config.consoleParentFile}.tmp`;
  await writeFile(temp, JSON.stringify(value, null, 2), { mode: 0o600 });
  await rename(temp, config.consoleParentFile);
}
async function callParent(url, method = 'GET') {
  if (!url || !/^https?:\/\//i.test(url)) throw new Error('Hubitat Parent endpoint is not registered.');
  const response = await fetch(url, { method, headers: { Accept: 'application/json' }, signal: AbortSignal.timeout(12000) });
  const text = await response.text();
  let data; try { data = text ? JSON.parse(text) : {}; } catch { data = { raw: text.slice(0, 1000) }; }
  if (!response.ok) { const error = new Error(`Hubitat Parent returned HTTP ${response.status}`); error.status = response.status; error.details = data; throw error; }
  return data;
}
const serviceStartedAt = new Date(Date.now() - process.uptime() * 1000).toISOString();
let lastHubitatHeartbeatReceivedAt = null;
let lastHubitatEventReceivedAt = null;
let hubitatEventCount = 0;
let hubitatHeartbeatCount = 0;

function requireApiKey(req, res, next) {
  const supplied = req.get('authorization') || '';
  const expected = `Bearer ${config.apiKey}`;
  const a = Buffer.from(supplied); const b = Buffer.from(expected);
  if (!config.apiKey || a.length !== b.length || !timingSafeEqual(a, b)) return res.status(401).json({ error: 'unauthorized' });
  next();
}

router.get('/health', (_req, res) => res.json({
  service: 'alexa-manager-advanced', version: config.appVersion, status: 'ok', timestamp: new Date().toISOString()
}));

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
      directiveInterfaces: ['Alexa.Discovery', 'Alexa.PowerController', 'Alexa.ReportState'],
      backend: 'mixed', deviceCount: (await deviceStore.list()).length,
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

// Private Console bridge. Parent registers its own authenticated Hubitat URLs;
// the browser never needs the Hubitat access token.
router.post('/v1/console/parent/register', requireApiKey, async (req, res, next) => {
  try {
    const snapshotUrl = String(req.body?.snapshotUrl || '');
    const scanUrl = String(req.body?.scanUrl || '');
    if (!/^https?:\/\//i.test(snapshotUrl) || !/^https?:\/\//i.test(scanUrl)) {
      return res.status(400).json({ error: 'invalid_parent_registration' });
    }
    const registration = {
      snapshotUrl, scanUrl,
      registeredAt: req.body?.registeredAt || new Date().toISOString(),
      parentVersion: String(req.body?.parentVersion || 'unknown')
    };
    await saveParentRegistration(registration);
    res.status(200).json({ registered: true, parentVersion: registration.parentVersion, registeredAt: registration.registeredAt });
  } catch (error) { next(error); }
});
router.get('/v1/console/snapshot', requireApiKey, async (_req, res) => {
  try {
    const registration = await readParentRegistration();
    if (!registration) return res.status(503).json({ error: 'hubitat_parent_not_registered', message: 'Update or reinitialize the AMA Parent app to register its Console endpoints.' });
    const [hubitat, nasStatus, amazon, amazonInventory, monitoring, telemetry] = await Promise.all([
      callParent(registration.snapshotUrl),
      Promise.resolve({ service: 'alexa-manager-advanced', version: config.appVersion, status: 'ok' }),
      Promise.resolve(amazonStatus()),
      Promise.resolve(getAmazonInventory()),
      checkInfluxHealth().catch(error => ({ status: 'error', message: String(error?.message || error) })),
      Promise.resolve(influxStatus())
    ]);
    res.json({ generatedAt: new Date().toISOString(), hubitat, nas: nasStatus, amazon, amazonInventory, monitoring, telemetry });
  } catch (error) {
    res.status(error.status || 502).json({ error: 'console_snapshot_failed', message: String(error.message || error), details: error.details || undefined });
  }
});
router.post('/v1/console/scan', requireApiKey, async (_req, res) => {
  try {
    const registration = await readParentRegistration();
    if (!registration) return res.status(503).json({ error: 'hubitat_parent_not_registered' });
    res.status(202).json(await callParent(registration.scanUrl, 'POST'));
  } catch (error) {
    res.status(error.status || 502).json({ error: 'console_scan_failed', message: String(error.message || error) });
  }
});

router.post('/v1/devices', requireApiKey, async (req, res, next) => {
  try {
    const device = await deviceStore.create(req.body || {});
    res.status(201).json(device);
  } catch (error) {
    if (error instanceof TypeError || error instanceof RangeError || error.message === 'endpointId already exists') return res.status(400).json({ error: 'invalid_device', message: error.message });
    next(error);
  }
});

router.get('/v1/devices', requireApiKey, async (_req, res, next) => {
  try { res.json({ devices: await deviceStore.list() }); } catch (error) { next(error); }
});

// Hubitat app registration and state synchronization (LAN-only integration).
router.put('/v1/devices/:endpointId', requireApiKey, async (req, res, next) => {
  try {
    if (req.params.endpointId !== req.body?.endpointId) return res.status(400).json({ error: 'endpoint_mismatch' });
    const device = await deviceStore.registerHubitat(req.body || {});
    recordTelemetry('hubitat_device_registered', { endpoint_id: device.endpointId, backend: device.backend });
    res.status(200).json(device);
  } catch (error) {
    if (error instanceof TypeError || error instanceof RangeError) return res.status(400).json({ error: 'invalid_device', message: error.message });
    next(error);
  }
});
router.put('/v1/devices/:endpointId/state', requireApiKey, async (req, res, next) => {
  try {
    const device = await deviceStore.updatePower(req.params.endpointId, req.body?.powerState);
    if (device) recordTelemetry('hubitat_device_state_updated', { endpoint_id: device.endpointId, power_state: device.powerState });
    return device ? res.json({ endpointId: device.endpointId, powerState: device.powerState, updatedAt: device.updatedAt }) : res.status(404).json({ error: 'not_found' });
  } catch (error) {
    if (error instanceof TypeError) return res.status(400).json({ error: 'invalid_state' });
    next(error);
  }
});

router.delete('/v1/devices/:endpointId', requireApiKey, async (req, res, next) => {
  try {
    const removed = await deviceStore.remove(req.params.endpointId);
    return removed ? res.status(204).end() : res.status(404).json({ error: 'not_found' });
  } catch (error) { next(error); }
});

// Lambda relay entry point. The API key authenticates the relay; the Alexa bearer token authenticates the linked user.
router.post('/v1/alexa/directive', requireApiKey, async (req, res, next) => {
  try {
    const result = await handleAlexaDirective(req.body);
    const directive = req.body?.directive;
    recordTelemetry('alexa_directive', {
      namespace: directive?.header?.namespace || 'unknown',
      directive_name: directive?.header?.name || 'unknown',
      response_name: result?.event?.header?.name || 'unknown',
      error_type: result?.event?.payload?.type || 'none'
    });
    res.json(result);
  } catch (error) { next(error); }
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
  const result = await testInfluxWrite();
  res.status(result.success ? 200 : 502).json(result);
});
export default router;
