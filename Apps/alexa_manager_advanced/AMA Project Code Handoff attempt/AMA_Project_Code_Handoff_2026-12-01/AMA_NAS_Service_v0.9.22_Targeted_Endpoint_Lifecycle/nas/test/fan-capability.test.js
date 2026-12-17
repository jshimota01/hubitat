import test, { after } from 'node:test';
import assert from 'node:assert/strict';
import { mkdtemp, rm } from 'node:fs/promises';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { createHash, randomBytes } from 'node:crypto';

const testDir = await mkdtemp(join(tmpdir(), 'ama-fan-'));
process.env.DATA_DIR = testDir;
const { oauthStore } = await import('../src/oauth-store.js');
const { amaInventory } = await import('../src/ama-inventory.js');
const { handleAlexaDirective } = await import('../src/alexa.js');
const originalFetch = globalThis.fetch;
const calls = [];
globalThis.fetch = async (url, options = {}) => {
  calls.push({ url: String(url), options, body: JSON.parse(options.body || '{}') });
  return new Response(JSON.stringify({ accepted: true }), { status: 202, headers: { 'content-type': 'application/json' } });
};
const verifier = randomBytes(32).toString('base64url');
const challenge = createHash('sha256').update(verifier).digest('base64url');
const code = await oauthStore.createCode({ clientId: 'fan-test', redirectUri: 'https://test.example/cb', codeChallenge: challenge, scope: 'alexa::all' });
const grant = await oauthStore.redeemCode({ code, clientId: 'fan-test', redirectUri: 'https://test.example/cb', verifier });
const token = (await oauthStore.issueTokens(grant.scope, 'fan-test')).access_token;
const header = (namespace, name) => ({ namespace, name, payloadVersion: '3', messageId: randomBytes(16).toString('hex') });
const endpoint = { endpointId: 'hubitat-fan-588', hubitatDeviceId: '588', friendlyName: 'Bathroom Fan', commandUrl: 'http://hubitat.local/apps/api/1017/command?access_token=test' };

after(async () => { globalThis.fetch = originalFetch; await rm(testDir, { recursive: true, force: true }); });

test('On/off-only Fan is discovered as FAN with PowerController, not as SWITCH', async () => {
  await amaInventory.registerHubitat({ ...endpoint, capabilities: ['fan'], initialState: { powerState: 'OFF' } });
  const result = await handleAlexaDirective({ directive: { header: header('Alexa.Discovery', 'Discover'), payload: { scope: { type: 'BearerToken', token } } } });
  const fan = result.event.payload.endpoints.find(item => item.endpointId === endpoint.endpointId);
  assert.deepEqual(fan.displayCategories, ['FAN']);
  assert.ok(fan.capabilities.some(item => item.interface === 'Alexa.PowerController'));
  assert.ok(!fan.capabilities.some(item => item.interface === 'Alexa.RangeController'));
  assert.ok(!fan.capabilities.some(item => item.interface === 'Alexa.ContactSensor'));
});

test('Fan TurnOn is delegated to the Parent command callback', async () => {
  const result = await handleAlexaDirective({ directive: {
    header: header('Alexa.PowerController', 'TurnOn'),
    endpoint: { endpointId: endpoint.endpointId, scope: { type: 'BearerToken', token } }, payload: {}
  }});
  assert.equal(result.event.header.name, 'Response');
  const call = calls.at(-1);
  assert.equal(call.url, endpoint.commandUrl);
  assert.deepEqual(call.body, { endpointId: endpoint.endpointId, hubitatDeviceId: '588', capability: 'fan', command: 'ON' });
});

test('FanControl adds Alexa RangeController Fan.Speed and delegates speed changes to Parent', async () => {
  const speedEndpoint = { ...endpoint, endpointId: 'hubitat-fan-speed-589', hubitatDeviceId: '589', friendlyName: 'Ceiling Fan' };
  await amaInventory.registerHubitat({ ...speedEndpoint, capabilities: ['fan', 'fanSpeed'], initialState: { powerState: 'ON', fanSpeed: { rangeValue: 3 } } });
  const discovery = await handleAlexaDirective({ directive: { header: header('Alexa.Discovery', 'Discover'), payload: { scope: { type: 'BearerToken', token } } } });
  const fan = discovery.event.payload.endpoints.find(item => item.endpointId === speedEndpoint.endpointId);
  const range = fan.capabilities.find(item => item.interface === 'Alexa.RangeController');
  assert.equal(range.instance, 'Fan.Speed');
  assert.deepEqual(range.configuration.supportedRange, { minimumValue: 1, maximumValue: 5, precision: 1 });

  const set = await handleAlexaDirective({ directive: {
    header: { ...header('Alexa.RangeController', 'SetRangeValue'), instance: 'Fan.Speed' },
    endpoint: { endpointId: speedEndpoint.endpointId, scope: { type: 'BearerToken', token } }, payload: { rangeValue: 5 }
  }});
  assert.equal(set.event.header.name, 'Response');
  assert.equal(calls.at(-1).body.capability, 'fanSpeed');
  assert.equal(calls.at(-1).body.command, 'HIGH');
  assert.equal(set.context.properties.find(item => item.namespace === 'Alexa.RangeController').value, 5);
});

test('Fan ReportState returns power and optional speed with distinct Alexa properties', async () => {
  const result = await handleAlexaDirective({ directive: {
    header: header('Alexa', 'ReportState'),
    endpoint: { endpointId: 'hubitat-fan-speed-589', scope: { type: 'BearerToken', token } }, payload: {}
  }});
  assert.equal(result.context.properties.find(item => item.namespace === 'Alexa.PowerController').value, 'ON');
  assert.equal(result.context.properties.find(item => item.namespace === 'Alexa.RangeController' && item.instance === 'Fan.Speed').value, 5);
});
