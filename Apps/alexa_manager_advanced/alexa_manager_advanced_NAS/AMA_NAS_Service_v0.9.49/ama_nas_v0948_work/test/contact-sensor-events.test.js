import test, { after } from 'node:test';
import assert from 'node:assert/strict';
import { mkdtemp, readFile, rm } from 'node:fs/promises';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { createHash, randomBytes } from 'node:crypto';

const testDir = await mkdtemp(join(tmpdir(), 'ama-contact-events-'));
process.env.DATA_DIR = testDir;
process.env.ALEXA_EVENT_CLIENT_ID = 'test-alexa-event-client';
process.env.ALEXA_EVENT_CLIENT_SECRET = 'test-alexa-event-secret';
process.env.ALEXA_EVENT_GATEWAY_URL = 'https://api.amazonalexa.com/v3/events';

const { oauthStore } = await import('../src/oauth-store.js');
const { amaInventory } = await import('../src/ama-inventory.js');
const { handleAlexaDirective } = await import('../src/alexa.js');
const { alexaEventGateway } = await import('../src/alexa-event-gateway.js');
const { processHubitatStateUpdate } = await import('../src/contact-sensor-reporting.js');
const { getReportProperties } = await import('../src/capabilities/index.js');
const { config } = await import('../src/config.js');

const verifier = randomBytes(32).toString('base64url');
const challenge = createHash('sha256').update(verifier).digest('base64url');
const code = await oauthStore.createCode({ clientId: 'test-client', redirectUri: 'https://test.example/cb', codeChallenge: challenge, scope: 'alexa::all' });
const linkGrant = await oauthStore.redeemCode({ code, clientId: 'test-client', redirectUri: 'https://test.example/cb', verifier });
const linkedToken = (await oauthStore.issueTokens(linkGrant.scope, 'test-client')).access_token;
const header = (namespace, name, messageId = randomBytes(16).toString('hex')) => ({ namespace, name, payloadVersion: '3', messageId });

let lwaFetchCount = 0;
let eventFetches = [];
const originalFetch = globalThis.fetch;

after(async () => {
  globalThis.fetch = originalFetch;
  await rm(testDir, { recursive: true, force: true });
});

function mockFetch({ eventStatus = 202, eventStatuses = null, omitRefreshTokenOnRefresh = false } = {}) {
  const statuses = Array.isArray(eventStatuses) ? [...eventStatuses] : [eventStatus];
  let statusIndex = 0;
  globalThis.fetch = async (url, options = {}) => {
    if (String(url) === 'https://api.amazon.com/auth/o2/token') {
      lwaFetchCount++;
      const body = new URLSearchParams(options.body);
      assert.equal(body.get('client_id'), 'test-alexa-event-client');
      assert.equal(body.get('client_secret'), 'test-alexa-event-secret');
      const grantType = body.get('grant_type');
      const tokenResponse = { access_token: `lwa-access-${lwaFetchCount}`, token_type: 'Bearer', expires_in: 3600 };
      if (grantType !== 'refresh_token' || !omitRefreshTokenOnRefresh) tokenResponse.refresh_token = `lwa-refresh-${lwaFetchCount}`;
      return new Response(JSON.stringify(tokenResponse), { status: 200, headers: { 'content-type': 'application/json' } });
    }
    if (String(url) === config.alexaEventGatewayUrl) {
      eventFetches.push({ url, options, body: JSON.parse(options.body) });
      const selectedStatus = statuses[Math.min(statusIndex, statuses.length - 1)];
      statusIndex += 1;
      return new Response('', { status: selectedStatus });
    }
    throw new Error(`Unexpected fetch target: ${url}`);
  };
}


test('Contact discovery does not claim proactive reporting until the Alexa Event Gateway grant is ready', async () => {
  mockFetch();
  const endpointId = 'hubitat-contact-no-event-grant';
  await amaInventory.registerHubitat({ endpointId, hubitatDeviceId: '268', friendlyName: 'Entry Door', capabilities: ['contactSensor'], commandUrl: 'http://hubitat.local/command' });
  await amaInventory.updateStateDetailed(endpointId, { contactSensor: { detectionState: 'NOT_DETECTED' } }, { timeOfSample: '2026-11-27T09:58:00.000Z' });
  const discovery = await handleAlexaDirective({ directive: {
    header: header('Alexa.Discovery', 'Discover'),
    payload: { scope: { type: 'BearerToken', token: linkedToken } }
  }});
  const endpoint = discovery.event.payload.endpoints.find(item => item.endpointId === endpointId);
  const contact = endpoint.capabilities.find(item => item.interface === 'Alexa.ContactSensor');
  assert.equal(contact.properties.retrievable, true);
  assert.equal(contact.properties.proactivelyReported, false);
  assert.equal(eventFetches.some(item => item.body.event.endpoint.endpointId === endpointId), false);
});

test('AcceptGrant exchanges the Alexa authorization code and persists the event-gateway grant', async () => {
  mockFetch();
  const messageId = 'accept-grant-test-message';
  const result = await handleAlexaDirective({ directive: {
    header: header('Alexa.Authorization', 'AcceptGrant', messageId),
    payload: {
      grant: { type: 'OAuth2.AuthorizationCode', code: 'one-time-amazon-authorization-code' },
      grantee: { type: 'BearerToken', token: linkedToken }
    }
  }});
  assert.equal(result.event.header.name, 'AcceptGrant.Response');
  assert.equal(result.event.header.messageId, messageId);
  const status = await alexaEventGateway.status();
  assert.equal(status.configured, true);
  assert.equal(status.permissionGrantStored, true);
  assert.ok(status.accessTokenExpiresAt);
  assert.equal(lwaFetchCount, 1);
});

test('Contact Sensor discovery advertises retrievable and proactive reporting', async () => {
  mockFetch();
  const device = await amaInventory.registerHubitat({
    endpointId: 'hubitat-contact-discovery', hubitatDeviceId: '271', friendlyName: 'Patio Door',
    capabilities: ['contactSensor'], commandUrl: 'http://hubitat.local/command'
  });
  await amaInventory.updateStateDetailed(device.endpointId, { contactSensor: { detectionState: 'NOT_DETECTED' } }, { timeOfSample: '2026-11-27T10:11:12.000Z' });
  const result = await handleAlexaDirective({ directive: {
    header: header('Alexa.Discovery', 'Discover'),
    payload: { scope: { type: 'BearerToken', token: linkedToken } }
  }});
  const endpoint = result.event.payload.endpoints.find(row => row.endpointId === device.endpointId);
  const contact = endpoint.capabilities.find(item => item.interface === 'Alexa.ContactSensor');
  assert.equal(contact.properties.retrievable, true);
  assert.equal(contact.properties.proactivelyReported, true);
});

test('Contact Sensor ReportState returns the stored state and actual sample timestamp', async () => {
  const sampleAt = '2026-11-27T10:11:12.000Z';
  await amaInventory.registerHubitat({
    endpointId: 'hubitat-contact-state', hubitatDeviceId: '272', friendlyName: 'Garage Entry',
    capabilities: ['contactSensor'], commandUrl: 'http://hubitat.local/command'
  });
  await amaInventory.updateStateDetailed('hubitat-contact-state', { contactSensor: { detectionState: 'DETECTED' } }, { timeOfSample: sampleAt });
  const result = await handleAlexaDirective({ directive: {
    header: header('Alexa', 'ReportState'),
    endpoint: { endpointId: 'hubitat-contact-state', scope: { type: 'BearerToken', token: linkedToken } },
    payload: {}
  }});
  const contact = result.context.properties.find(item => item.namespace === 'Alexa.ContactSensor');
  assert.equal(contact.value, 'DETECTED');
  assert.equal(contact.timeOfSample, sampleAt);
  assert.equal(result.event.endpoint.scope.token, linkedToken);
});

test('Hubitat contact transition sends ChangeReport with physical cause, exact sample time, and unchanged context', async () => {
  mockFetch();
  const endpointId = 'hubitat-contact-change';
  await amaInventory.registerHubitat({
    endpointId, hubitatDeviceId: '273', friendlyName: 'Side Door',
    capabilities: ['switch', 'contactSensor'], commandUrl: 'http://hubitat.local/command'
  });
  await amaInventory.updateStateDetailed(endpointId, {
    powerState: 'ON', contactSensor: { detectionState: 'NOT_DETECTED' }
  }, { timeOfSample: '2026-11-27T10:00:00.000Z' });
  const transitionAt = '2026-11-27T10:14:15.123Z';
  const result = await processHubitatStateUpdate(endpointId, {
    contactSensor: { detectionState: 'DETECTED' },
    _event: { source: 'hubitat_device_event', timeOfSample: transitionAt, cause: 'PHYSICAL_INTERACTION' }
  });
  assert.equal(result.changedProperties.length, 1);
  assert.equal(result.changeReport.ok, true);
  const endpointReports = eventFetches.filter(item => item.body.event.endpoint.endpointId === endpointId);
  assert.equal(endpointReports.length, 1);
  const { body, options } = endpointReports[0];
  assert.equal(options.method, 'POST');
  assert.match(options.headers.authorization, /^Bearer lwa-access-/);
  assert.equal(body.event.header.namespace, 'Alexa');
  assert.equal(body.event.header.name, 'ChangeReport');
  assert.equal(body.event.endpoint.endpointId, endpointId);
  assert.match(body.event.endpoint.scope.token, /^lwa-access-/);
  assert.equal(body.event.payload.change.cause.type, 'PHYSICAL_INTERACTION');
  assert.deepEqual(body.event.payload.change.properties, [{
    namespace: 'Alexa.ContactSensor', name: 'detectionState', value: 'DETECTED',
    timeOfSample: transitionAt, uncertaintyInMilliseconds: 0
  }]);
  assert.ok(body.context.properties.some(item => item.namespace === 'Alexa.PowerController' && item.value === 'ON'));
  assert.ok(body.context.properties.some(item => item.namespace === 'Alexa.EndpointHealth' && item.value.value === 'OK'));
  assert.ok(!body.context.properties.some(item => item.namespace === 'Alexa.ContactSensor'));
});

test('Duplicate Hubitat contact events do not create duplicate ChangeReports or alter sample time', async () => {
  mockFetch();
  const endpointId = 'hubitat-contact-dedupe';
  await amaInventory.registerHubitat({ endpointId, hubitatDeviceId: '274', friendlyName: 'Mudroom Door', capabilities: ['contactSensor'], commandUrl: 'http://hubitat.local/command' });
  const firstAt = '2026-11-27T10:20:00.000Z';
  await processHubitatStateUpdate(endpointId, { contactSensor: { detectionState: 'NOT_DETECTED' }, _event: { source: 'hubitat_initial_state', timeOfSample: firstAt } });
  const transitionAt = '2026-11-27T10:21:00.000Z';
  const first = await processHubitatStateUpdate(endpointId, { contactSensor: { detectionState: 'DETECTED' }, _event: { source: 'hubitat_device_event', timeOfSample: transitionAt } });
  const second = await processHubitatStateUpdate(endpointId, { contactSensor: { detectionState: 'DETECTED' }, _event: { source: 'hubitat_device_event', timeOfSample: '2026-11-27T10:22:00.000Z' } });
  assert.equal(first.changeReport.ok, true);
  assert.equal(second.changeReport.skipped, true);
  const endpointReports = eventFetches.filter(item => item.body.event.endpoint.endpointId === endpointId);
  assert.equal(endpointReports.length, 1);
  const stored = await amaInventory.get(endpointId);
  assert.equal(stored.propertySamples['Alexa.ContactSensor.detectionState'].timeOfSample, transitionAt);
});

test('Initial post-discovery state is sent as a PERIODIC_POLL ChangeReport', async () => {
  mockFetch();
  const endpointId = 'hubitat-contact-initial';
  await amaInventory.registerHubitat({ endpointId, hubitatDeviceId: '275', friendlyName: 'Utility Closet', capabilities: ['contactSensor'], commandUrl: 'http://hubitat.local/command' });
  await amaInventory.updateStateDetailed(endpointId, { contactSensor: { detectionState: 'NOT_DETECTED' } }, { timeOfSample: '2026-11-27T10:30:00.000Z' });
  const discovery = await handleAlexaDirective({ directive: {
    header: header('Alexa.Discovery', 'Discover'),
    payload: { scope: { type: 'BearerToken', token: linkedToken } }
  }});
  assert.ok(discovery.event.payload.endpoints.some(item => item.endpointId === endpointId));
  await new Promise(resolve => setImmediate(resolve));
  for (let i = 0; i < 20 && !eventFetches.some(item => item.body.event.endpoint.endpointId === endpointId); i++) await new Promise(resolve => setTimeout(resolve, 5));
  const endpointReports = eventFetches.filter(item => item.body.event.endpoint.endpointId === endpointId);
  assert.equal(endpointReports.length, 1);
  assert.equal(endpointReports[0].body.event.payload.change.cause.type, 'PERIODIC_POLL');
});

test('Report properties retain per-capability timestamps on multi-capability endpoints', async () => {
  const device = await amaInventory.registerHubitat({
    endpointId: 'hubitat-contact-multicap', hubitatDeviceId: '276', friendlyName: 'Multi Sensor',
    capabilities: ['switch', 'contactSensor'], commandUrl: 'http://hubitat.local/command'
  });
  await amaInventory.updateStateDetailed(device.endpointId, { powerState: 'ON', contactSensor: { detectionState: 'NOT_DETECTED' } }, { timeOfSample: '2026-11-27T10:40:00.000Z' });
  const contactAt = '2026-11-27T10:41:00.000Z';
  await amaInventory.updateStateDetailed(device.endpointId, { contactSensor: { detectionState: 'DETECTED' } }, { timeOfSample: contactAt });
  const stored = await amaInventory.get(device.endpointId);
  const report = getReportProperties(stored);
  assert.equal(report.find(item => item.namespace === 'Alexa.ContactSensor').timeOfSample, contactAt);
  assert.equal(report.find(item => item.namespace === 'Alexa.PowerController').timeOfSample, '2026-11-27T10:40:00.000Z');
});


test('Contact Sensor EndpointHealth is reported from the Hubitat healthStatus attribute', async () => {
  mockFetch();
  const endpointId = 'hubitat-contact-health';
  await amaInventory.registerHubitat({
    endpointId, hubitatDeviceId: '277', friendlyName: 'Patio Door',
    capabilities: ['contactSensor'], commandUrl: 'http://hubitat.local/command'
  });
  const initialAt = '2026-11-27T10:50:00.000Z';
  const initial = await processHubitatStateUpdate(endpointId, {
    contactSensor: { detectionState: 'NOT_DETECTED' }, connectivity: { value: 'OK' },
    _event: { source: 'hubitat_initial_state', timeOfSample: initialAt }
  });
  assert.equal(initial.changedProperties.length, 1);
  const stored = await amaInventory.get(endpointId);
  assert.deepEqual(stored.connectivity, { value: 'OK' });
  assert.equal(stored.propertySamples['Alexa.EndpointHealth.connectivity'].timeOfSample, initialAt);
  const discovery = await handleAlexaDirective({ directive: {
    header: header('Alexa.Discovery', 'Discover'),
    payload: { scope: { type: 'BearerToken', token: linkedToken } }
  }});
  const endpoint = discovery.event.payload.endpoints.find(item => item.endpointId === endpointId);
  const health = endpoint.capabilities.find(item => item.interface === 'Alexa.EndpointHealth');
  assert.equal(health.properties.retrievable, true);
  assert.equal(health.properties.proactivelyReported, true);

  const offlineAt = '2026-11-27T10:51:12.345Z';
  const offline = await processHubitatStateUpdate(endpointId, {
    connectivity: { value: 'UNREACHABLE' },
    _event: { source: 'hubitat_device_event', timeOfSample: offlineAt, cause: 'PERIODIC_POLL' }
  });
  assert.equal(offline.changeReport.ok, true);
  const event = [...eventFetches].reverse().find(item => item.body.event.endpoint.endpointId === endpointId);
  assert.equal(event.body.event.payload.change.cause.type, 'PERIODIC_POLL');
  assert.deepEqual(event.body.event.payload.change.properties, [{
    namespace: 'Alexa.EndpointHealth', name: 'connectivity', value: { value: 'UNREACHABLE' },
    timeOfSample: offlineAt, uncertaintyInMilliseconds: 0
  }]);
  assert.ok(event.body.context.properties.some(item => item.namespace === 'Alexa.ContactSensor' && item.value === 'NOT_DETECTED'));

  const onlineAt = '2026-11-27T10:52:15.000Z';
  const online = await processHubitatStateUpdate(endpointId, {
    connectivity: { value: 'OK' },
    _event: { source: 'hubitat_device_event', timeOfSample: onlineAt, cause: 'PERIODIC_POLL' }
  });
  assert.equal(online.changeReport.ok, true);
  const recovered = [...eventFetches].reverse().find(item => item.body.event.endpoint.endpointId === endpointId);
  assert.equal(recovered.body.event.payload.change.properties[0].value.value, 'OK');
  assert.equal(recovered.body.event.payload.change.properties[0].timeOfSample, onlineAt);
});

test('Unknown Hubitat healthStatus does not fabricate Alexa connectivity state', async () => {
  const endpointId = 'hubitat-contact-health-unknown';
  await amaInventory.registerHubitat({ endpointId, hubitatDeviceId: '278', friendlyName: 'Closet Door', capabilities: ['contactSensor'], commandUrl: 'http://hubitat.local/command' });
  const result = await processHubitatStateUpdate(endpointId, {
    contactSensor: { detectionState: 'NOT_DETECTED' },
    _event: { source: 'hubitat_initial_state', timeOfSample: '2026-11-27T10:55:00.000Z' }
  });
  assert.ok(!result.device.connectivity);
  const properties = getReportProperties(result.device);
  assert.deepEqual(properties.find(item => item.namespace === 'Alexa.EndpointHealth').value, { value: 'OK' });
});

test('Alexa Event Gateway status does not expose stored token values', async () => {
  const status = await alexaEventGateway.status();
  const serialized = JSON.stringify(status);
  assert.equal(status.configured, true);
  assert.equal(status.permissionGrantStored, true);
  assert.ok(!serialized.includes('lwa-access'));
  assert.ok(!serialized.includes('lwa-refresh'));
});


test('Alexa Event Gateway refresh accepts a refresh response that omits a replacement refresh token', async () => {
  mockFetch({ eventStatuses: [401, 202], omitRefreshTokenOnRefresh: true });
  const endpointId = 'hubitat-contact-refresh-no-rotation';
  await amaInventory.registerHubitat({ endpointId, hubitatDeviceId: '279', friendlyName: 'Laundry Door', capabilities: ['contactSensor'], commandUrl: 'http://hubitat.local/command' });
  await handleAlexaDirective({ directive: {
    header: header('Alexa.Authorization', 'AcceptGrant'),
    payload: { grant: { type: 'OAuth2.AuthorizationCode', code: 'contact-refresh-code' }, grantee: { type: 'BearerToken', token: linkedToken } }
  }});
  const before = await alexaEventGateway.status();
  assert.equal(before.permissionGrantStored, true);
  const transition = await processHubitatStateUpdate(endpointId, {
    contactSensor: { detectionState: 'DETECTED' },
    _event: { source: 'hubitat_device_event', timeOfSample: '2026-11-27T11:10:00.000Z' }
  });
  assert.equal(transition.changeReport.ok, true);
  assert.equal(transition.changeReport.attempts, 2);
  assert.equal(lwaFetchCount >= 2, true);
  const after = await alexaEventGateway.status();
  assert.equal(after.permissionGrantStored, true);
});

test('Alexa Event Gateway retries 429 and 503 responses twice before accepting the ChangeReport', async () => {
  mockFetch({ eventStatuses: [429, 503, 202] });
  const endpointId = 'hubitat-contact-transient-retry';
  await amaInventory.registerHubitat({ endpointId, hubitatDeviceId: '280', friendlyName: 'Workshop Door', capabilities: ['contactSensor'], commandUrl: 'http://hubitat.local/command' });
  await handleAlexaDirective({ directive: {
    header: header('Alexa.Authorization', 'AcceptGrant'),
    payload: { grant: { type: 'OAuth2.AuthorizationCode', code: 'contact-retry-code' }, grantee: { type: 'BearerToken', token: linkedToken } }
  }});
  const beforeCount = eventFetches.length;
  const transition = await processHubitatStateUpdate(endpointId, {
    contactSensor: { detectionState: 'DETECTED' },
    _event: { source: 'hubitat_device_event', timeOfSample: '2026-11-27T11:20:00.000Z' }
  });
  assert.equal(transition.changeReport.ok, true);
  assert.equal(transition.changeReport.attempts, 3);
  assert.equal(eventFetches.length - beforeCount, 3);
});

test('Alexa Event Gateway retries transport timeouts twice before returning failure or success', async () => {
  mockFetch();
  const endpointId = 'hubitat-contact-timeout-retry';
  await amaInventory.registerHubitat({ endpointId, hubitatDeviceId: '281', friendlyName: 'Office Door', capabilities: ['contactSensor'], commandUrl: 'http://hubitat.local/command' });
  await handleAlexaDirective({ directive: {
    header: header('Alexa.Authorization', 'AcceptGrant'),
    payload: { grant: { type: 'OAuth2.AuthorizationCode', code: 'contact-timeout-code' }, grantee: { type: 'BearerToken', token: linkedToken } }
  }});
  let attempts = 0;
  globalThis.fetch = async (url, options = {}) => {
    if (String(url) === 'https://api.amazon.com/auth/o2/token') {
      lwaFetchCount++;
      const body = new URLSearchParams(options.body);
      const response = { access_token: `lwa-access-${lwaFetchCount}`, token_type: 'Bearer', expires_in: 3600 };
      if (body.get('grant_type') !== 'refresh_token') response.refresh_token = `lwa-refresh-${lwaFetchCount}`;
      return new Response(JSON.stringify(response), { status: 200 });
    }
    if (String(url) === config.alexaEventGatewayUrl) {
      attempts++;
      if (attempts < 3) throw new Error('simulated event gateway timeout');
      eventFetches.push({ url, options, body: JSON.parse(options.body) });
      return new Response('', { status: 202 });
    }
    throw new Error(`Unexpected fetch target: ${url}`);
  };
  const transition = await processHubitatStateUpdate(endpointId, {
    contactSensor: { detectionState: 'DETECTED' },
    _event: { source: 'hubitat_device_event', timeOfSample: '2026-11-27T11:30:00.000Z' }
  });
  assert.equal(transition.changeReport.ok, true);
  assert.equal(transition.changeReport.attempts, 3);
  assert.equal(attempts, 3);
});


test('ColorTemperature changes send Alexa ChangeReport with Kelvin state', async () => {
  mockFetch();
  const endpointId = 'hubitat-color-temperature-change';
  await amaInventory.registerHubitat({
    endpointId, hubitatDeviceId: '642', friendlyName: 'Office Test Lamp',
    capabilities: ['switch', 'colorTemperature'], commandUrl: 'http://hubitat.local/command',
    initialState: { powerState: 'ON', colorTemperatureInKelvin: 2700 }
  });
  const discovery = await handleAlexaDirective({ directive: {
    header: header('Alexa.Discovery', 'Discover'),
    payload: { scope: { type: 'BearerToken', token: linkedToken } }
  }});
  const endpoint = discovery.event.payload.endpoints.find(row => row.endpointId === endpointId);
  const colorTemperature = endpoint.capabilities.find(item => item.interface === 'Alexa.ColorTemperatureController');
  assert.equal(colorTemperature.properties.retrievable, true);
  assert.equal(colorTemperature.properties.proactivelyReported, true);

  const sampleAt = '2026-12-10T18:22:30.000Z';
  const result = await processHubitatStateUpdate(endpointId, {
    colorTemperatureInKelvin: 5000,
    _event: { source: 'hubitat_device_event', timeOfSample: sampleAt, cause: 'PHYSICAL_INTERACTION' }
  });
  assert.equal(result.changedProperties.length, 1);
  assert.equal(result.changeReport.ok, true);
  const report = eventFetches.find(item => item.body.event.endpoint.endpointId === endpointId);
  assert.ok(report);
  assert.deepEqual(report.body.event.payload.change.properties, [{
    namespace: 'Alexa.ColorTemperatureController', name: 'colorTemperatureInKelvin', value: 5000,
    timeOfSample: sampleAt, uncertaintyInMilliseconds: 0
  }]);
});

test('ColorControl changes send Alexa ChangeReport with normalized HSB color', async () => {
  mockFetch();
  const endpointId = 'hubitat-color-control-change';
  await amaInventory.registerHubitat({
    endpointId, hubitatDeviceId: '72', friendlyName: 'Living Room Right Ambiance Lamp',
    capabilities: ['switch', 'color'], commandUrl: 'http://hubitat.local/command',
    initialState: { powerState: 'ON', color: { hue: 180, saturation: 1, brightness: 0.5 } }
  });
  const discovery = await handleAlexaDirective({ directive: {
    header: header('Alexa.Discovery', 'Discover'),
    payload: { scope: { type: 'BearerToken', token: linkedToken } }
  }});
  const endpoint = discovery.event.payload.endpoints.find(row => row.endpointId === endpointId);
  const color = endpoint.capabilities.find(item => item.interface === 'Alexa.ColorController');
  assert.equal(color.properties.retrievable, true);
  assert.equal(color.properties.proactivelyReported, true);

  const sampleAt = '2026-12-10T19:10:00.000Z';
  const result = await processHubitatStateUpdate(endpointId, {
    color: { hue: 270, saturation: 0.8, brightness: 0.65 },
    _event: { source: 'hubitat_device_event', timeOfSample: sampleAt, cause: 'PHYSICAL_INTERACTION' }
  });
  assert.equal(result.changeReport.ok, true);
  const report = eventFetches.find(item => item.body.event.endpoint.endpointId === endpointId);
  assert.ok(report);
  assert.deepEqual(report.body.event.payload.change.properties, [{
    namespace: 'Alexa.ColorController', name: 'color', value: { hue: 270, saturation: 0.8, brightness: 0.65 },
    timeOfSample: sampleAt, uncertaintyInMilliseconds: 0
  }]);
});

test('SwitchLevel brightness transitions send Alexa ChangeReport with brightness and power context', async () => {
  mockFetch();
  const endpointId = 'hubitat-brightness-change';
  await amaInventory.registerHubitat({
    endpointId, hubitatDeviceId: '39', friendlyName: 'Office Ceiling Light Dimmer',
    capabilities: ['switch', 'brightness'], commandUrl: 'http://hubitat.local/command'
  });
  await amaInventory.updateStateDetailed(endpointId, { powerState: 'ON', brightness: 24 }, { timeOfSample: '2026-12-10T16:00:00.000Z' });
  const discovery = await handleAlexaDirective({ directive: {
    header: header('Alexa.Discovery', 'Discover'),
    payload: { scope: { type: 'BearerToken', token: linkedToken } }
  }});
  const endpoint = discovery.event.payload.endpoints.find(row => row.endpointId === endpointId);
  const brightness = endpoint.capabilities.find(item => item.interface === 'Alexa.BrightnessController');
  assert.equal(brightness.properties.retrievable, true);
  assert.equal(brightness.properties.proactivelyReported, true);

  const sampleAt = '2026-12-10T16:01:02.345Z';
  const result = await processHubitatStateUpdate(endpointId, {
    brightness: 61,
    _event: { source: 'hubitat_device_event', timeOfSample: sampleAt, cause: 'PHYSICAL_INTERACTION' }
  });
  assert.equal(result.changedProperties.length, 1);
  assert.equal(result.changeReport.ok, true);
  const report = eventFetches.find(item => item.body.event.endpoint.endpointId === endpointId);
  assert.ok(report);
  assert.equal(report.body.event.header.name, 'ChangeReport');
  assert.equal(report.body.event.payload.change.cause.type, 'PHYSICAL_INTERACTION');
  assert.deepEqual(report.body.event.payload.change.properties, [{
    namespace: 'Alexa.BrightnessController', name: 'brightness', value: 61,
    timeOfSample: sampleAt, uncertaintyInMilliseconds: 0
  }]);
  assert.ok(report.body.context.properties.some(item => item.namespace === 'Alexa.PowerController' && item.value === 'ON'));
});
