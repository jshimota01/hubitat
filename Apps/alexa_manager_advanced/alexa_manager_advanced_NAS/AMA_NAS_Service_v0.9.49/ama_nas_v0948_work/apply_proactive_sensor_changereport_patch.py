#!/usr/bin/env python3
"""
AMA proactive sensor ChangeReport patch.
Targets exactly four existing source/test files; refuses partial or repeated application.
Does not change package versions, deployment files, .env, data/, or Amazon auth state.
Run from /volume1/docker/alexa-manager-advanced:
    python3 apply_proactive_sensor_changereport_patch.py
"""
from pathlib import Path
import shutil
import sys
from datetime import datetime

ROOT = Path.cwd()
TARGETS = [
    Path("src/capabilities/index.js"),
    Path("src/alexa-event-gateway.js"),
    Path("src/contact-sensor-reporting.js"),
    Path("test/contact-sensor-events.test.js"),
]
missing = [str(p) for p in TARGETS if not (ROOT / p).is_file()]
if missing:
    sys.exit("ABORT: required files not found: " + ", ".join(missing))

cap_path, gateway_path, reporting_path, test_path = [ROOT / p for p in TARGETS]
cap = cap_path.read_text()
gateway = gateway_path.read_text()
reporting = reporting_path.read_text()
tests = test_path.read_text()

old_cap = """    if (key === 'contactSensor') {
      declared.properties = { ...declared.properties, proactivelyReported: eventGatewayAuthorized === true };
    }"""
new_cap = """    if (['contactSensor', 'humiditySensor', 'temperatureSensor', 'motionSensor'].includes(key)) {
      declared.properties = { ...declared.properties, proactivelyReported: eventGatewayAuthorized === true };
    }"""
if old_cap not in cap:
    sys.exit("ABORT: expected Contact-only discovery gate not found (or already patched).")
if cap.count(old_cap) != 1:
    sys.exit("ABORT: discovery gate anchor is not unique.")
cap_new = cap.replace(old_cap, new_cap, 1)

start = "  async sendContactChangeReport(device, changedProperty, { cause = 'PHYSICAL_INTERACTION', granteeToken = null } = {}) {"
end = "  async sendInitialContactState(device, granteeToken = null) {"
i, j = gateway.find(start), gateway.find(end)
if i < 0 or j < 0 or j <= i:
    sys.exit("ABORT: expected Contact ChangeReport method block not found (or already patched).")
new_methods = """  async sendChangeReport(device, changedProperty, { cause = 'PHYSICAL_INTERACTION', granteeToken = null } = {}) {
    if (!device?.endpointId || !changedProperty?.namespace || !changedProperty?.name) {
      return { ok: false, status: null, message: 'ChangeReport is missing endpoint or property data.' };
    }
    const safeCause = validCauses.has(cause) ? cause : 'PHYSICAL_INTERACTION';
    const properties = getReportProperties(device);
    const changedKey = `${changedProperty.namespace}.${changedProperty.name}`;
    const changed = properties.find(item => `${item.namespace}.${item.name}` === changedKey);
    if (!changed || changed.value == null) {
      return { ok: false, status: null, message: 'Sensor state is not available for ChangeReport.' };
    }
    const context = properties.filter(item => `${item.namespace}.${item.name}` !== changedKey);
    const event = {
      event: {
        header: { namespace: 'Alexa', name: 'ChangeReport', messageId: randomUUID(), payloadVersion: '3' },
        endpoint: { endpointId: device.endpointId },
        payload: { change: { cause: { type: safeCause }, properties: [changed] } }
      },
      context: { properties: context }
    };
    const result = await postEvent(event, granteeToken);
    if (result.ok) log('info', `Alexa ChangeReport accepted for ${device.endpointId} (${changedKey}).`);
    else log('warn', `Alexa ChangeReport failed for ${device.endpointId} (${changedKey}): ${result.message}`);
    return result;
  },

  // Compatibility wrapper preserves the existing Contact Sensor call contract.
  async sendContactChangeReport(device, changedProperty, options = {}) {
    return this.sendChangeReport(device, changedProperty, options);
  },

"""
gateway_new = gateway[:i] + new_methods + gateway[j:]

old_reporting = """export async function processHubitatStateUpdate(endpointId, body = {}) {
  const { _event = {}, ...state } = body && typeof body === 'object' ? body : {};
  const metadata = {
    timeOfSample: _event.timeOfSample,
    source: _event.source || 'hubitat_device_event',
    cause: _event.cause || 'PHYSICAL_INTERACTION'
  };
  const result = await amaInventory.updateStateDetailed(endpointId, state, metadata);
  if (!result) return null;

  const reportableChange = result.changedProperties.find(item =>
    (item.namespace === 'Alexa.ContactSensor' && item.name === 'detectionState') ||
    (item.namespace === 'Alexa.EndpointHealth' && item.name === 'connectivity')
  );
  let changeReport = { ok: false, skipped: true, message: 'No Contact Sensor state or health transition occurred.' };
  if (reportableChange && metadata.source === 'hubitat_device_event') {
    const cause = reportableChange.namespace === 'Alexa.EndpointHealth' ? 'PERIODIC_POLL' : metadata.cause;
    changeReport = await alexaEventGateway.sendContactChangeReport(result.device, reportableChange, { cause });
  }
  return { ...result, changeReport };
}
"""
new_reporting = """export async function processHubitatStateUpdate(endpointId, body = {}) {
  const { _event = {}, ...state } = body && typeof body === 'object' ? body : {};
  const metadata = {
    timeOfSample: _event.timeOfSample,
    source: _event.source || 'hubitat_device_event',
    cause: _event.cause || 'PHYSICAL_INTERACTION'
  };
  const result = await amaInventory.updateStateDetailed(endpointId, state, metadata);
  if (!result) return null;

  const reportableProperties = new Set([
    'Alexa.ContactSensor.detectionState',
    'Alexa.HumiditySensor.relativeHumidity',
    'Alexa.TemperatureSensor.temperature',
    'Alexa.MotionSensor.detectionState',
    'Alexa.EndpointHealth.connectivity'
  ]);
  const reportableChange = result.changedProperties.find(item =>
    reportableProperties.has(`${item.namespace}.${item.name}`)
  );
  let changeReport = { ok: false, skipped: true, message: 'No reportable sensor or health transition occurred.' };
  if (reportableChange && metadata.source === 'hubitat_device_event') {
    const cause = reportableChange.namespace === 'Alexa.EndpointHealth' ? 'PERIODIC_POLL' : metadata.cause;
    changeReport = await alexaEventGateway.sendChangeReport(result.device, reportableChange, { cause });
  }
  return { ...result, changeReport };
}
"""
if old_reporting not in reporting:
    sys.exit("ABORT: expected state-update reporting module not found (or already patched).")
reporting_new = reporting.replace(old_reporting, new_reporting, 1)

test_anchor = "test('Alexa Event Gateway retries 429 and 503 responses twice before accepting the ChangeReport', async () => {"
if test_anchor not in tests:
    sys.exit("ABORT: test insertion anchor not found.")
if "proactive ChangeReports cover Humidity, Temperature, and Motion" in tests:
    sys.exit("ABORT: new sensor ChangeReport tests already appear to be present.")

new_tests = r"""
test('proactive ChangeReports cover Humidity, Temperature, and Motion with Alexa-native properties', async () => {
  mockFetch();
  await handleAlexaDirective({
    directive: {
      header: header('Alexa.Authorization', 'AcceptGrant'),
      payload: {
        grant: { type: 'OAuth2.AuthorizationCode', code: 'sensor-change-report-code' },
        grantee: { type: 'BearerToken', token: linkedToken }
      }
    }
  });

  const cases = [
    {
      endpointId: 'hubitat-humidity-change',
      hubitatDeviceId: '281',
      friendlyName: 'Humidity Sensor',
      capability: 'humiditySensor',
      initial: { relativeHumidity: 42 },
      changed: { relativeHumidity: 47 },
      namespace: 'Alexa.HumiditySensor',
      property: 'relativeHumidity',
      expectedValue: 47
    },
    {
      endpointId: 'hubitat-temperature-change',
      hubitatDeviceId: '282',
      friendlyName: 'Temperature Sensor',
      capability: 'temperatureSensor',
      initial: { temperature: { value: 20, scale: 'CELSIUS' } },
      changed: { temperature: { value: 21.5, scale: 'CELSIUS' } },
      namespace: 'Alexa.TemperatureSensor',
      property: 'temperature',
      expectedValue: { value: 21.5, scale: 'CELSIUS' }
    },
    {
      endpointId: 'hubitat-motion-change',
      hubitatDeviceId: '283',
      friendlyName: 'Motion Sensor',
      capability: 'motionSensor',
      initial: { motionSensor: { detectionState: 'NOT_DETECTED' } },
      changed: { motionSensor: { detectionState: 'DETECTED' } },
      namespace: 'Alexa.MotionSensor',
      property: 'detectionState',
      expectedValue: 'DETECTED'
    }
  ];

  for (const item of cases) {
    await amaInventory.registerHubitat({
      endpointId: item.endpointId,
      hubitatDeviceId: item.hubitatDeviceId,
      friendlyName: item.friendlyName,
      capabilities: [item.capability],
      commandUrl: 'http://hubitat.local/command'
    });
    await processHubitatStateUpdate(item.endpointId, {
      ...item.initial,
      _event: { source: 'hubitat_initial_state', timeOfSample: '2026-12-01T10:00:00.000Z' }
    });
    const sampleAt = '2026-12-01T10:01:02.345Z';
    const result = await processHubitatStateUpdate(item.endpointId, {
      ...item.changed,
      _event: { source: 'hubitat_device_event', timeOfSample: sampleAt, cause: 'PHYSICAL_INTERACTION' }
    });
    assert.equal(result.changedProperties.length, 1, `${item.capability} should produce one changed Alexa property`);
    assert.equal(result.changeReport.ok, true, `${item.capability} ChangeReport should be accepted`);

    const report = [...eventFetches].reverse().find(entry =>
      entry.body.event.endpoint?.endpointId === item.endpointId &&
      entry.body.event.header.name === 'ChangeReport'
    );
    assert.ok(report, `${item.capability} ChangeReport should be sent`);
    assert.deepEqual(report.body.event.payload.change.properties, [{
      namespace: item.namespace,
      name: item.property,
      value: item.expectedValue,
      timeOfSample: sampleAt,
      uncertaintyInMilliseconds: 0
    }]);
    assert.equal(report.body.event.payload.change.cause.type, 'PHYSICAL_INTERACTION');
  }
});

test('proactive discovery is enabled for all four sensor capabilities only when Event Gateway authorization is ready', async () => {
  mockFetch();
  await handleAlexaDirective({
    directive: {
      header: header('Alexa.Authorization', 'AcceptGrant'),
      payload: {
        grant: { type: 'OAuth2.AuthorizationCode', code: 'sensor-discovery-code' },
        grantee: { type: 'BearerToken', token: linkedToken }
      }
    }
  });

  const cases = [
    ['contactSensor', 'Alexa.ContactSensor'],
    ['humiditySensor', 'Alexa.HumiditySensor'],
    ['temperatureSensor', 'Alexa.TemperatureSensor'],
    ['motionSensor', 'Alexa.MotionSensor']
  ];
  for (const [capability, interfaceName] of cases) {
    const endpointId = `hubitat-discovery-${capability}`;
    await amaInventory.registerHubitat({
      endpointId,
      hubitatDeviceId: `29${cases.findIndex(row => row[0] === capability)}`,
      friendlyName: capability,
      capabilities: [capability],
      commandUrl: 'http://hubitat.local/command'
    });
    const discovery = await handleAlexaDirective({
      directive: {
        header: header('Alexa.Discovery', 'Discover'),
        payload: { scope: { type: 'BearerToken', token: linkedToken } }
      }
    });
    const endpoint = discovery.event.payload.endpoints.find(row => row.endpointId === endpointId);
    const sensor = endpoint.capabilities.find(row => row.interface === interfaceName);
    assert.equal(sensor.properties.retrievable, true);
    assert.equal(sensor.properties.proactivelyReported, true, `${interfaceName} should be proactive when authorized`);
  }
});

"""
tests_new = tests.replace(test_anchor, new_tests + test_anchor, 1)

# All replacements are validated in memory before any file is changed.
stamp = datetime.now().strftime("%Y%m%d-%H%M%S")
backup_dir = Path("/tmp") / f"ama-proactive-sensor-backup-{stamp}"
backup_dir.mkdir()
for path in TARGETS:
    shutil.copy2(ROOT / path, backup_dir / path.name)

try:
    cap_path.write_text(cap_new)
    gateway_path.write_text(gateway_new)
    reporting_path.write_text(reporting_new)
    test_path.write_text(tests_new)
except Exception:
    for path in TARGETS:
        backup = backup_dir / path.name
        if backup.exists():
            shutil.copy2(backup, ROOT / path)
    raise

print("PATCH APPLIED.")
print(f"Backups: {backup_dir}")
print("Changed files:")
for path in TARGETS:
    print(f"  {path}")
print("No version, package, deployment, .env, data/, or auth-state files were changed.")
print("Next: run the read-only syntax check and focused tests before any deployment.")
