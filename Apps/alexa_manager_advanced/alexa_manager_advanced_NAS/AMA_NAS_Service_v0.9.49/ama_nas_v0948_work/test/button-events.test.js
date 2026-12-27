import test, { after } from 'node:test';
import assert from 'node:assert/strict';
import { mkdtemp, rm } from 'node:fs/promises';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { createHash, randomBytes } from 'node:crypto';

const testDir = await mkdtemp(join(tmpdir(), 'ama-button-events-'));
process.env.DATA_DIR = testDir;
process.env.ALEXA_EVENT_CLIENT_ID = 'test-alexa-event-client';
process.env.ALEXA_EVENT_CLIENT_SECRET = 'test-alexa-event-secret';
process.env.ALEXA_EVENT_GATEWAY_URL = 'https://api.amazonalexa.com/v3/events';

const { oauthStore } = await import('../src/oauth-store.js');
const { amaInventory } = await import('../src/ama-inventory.js');
const { handleAlexaDirective } = await import('../src/alexa.js');
const { alexaEventGateway } = await import('../src/alexa-event-gateway.js');
const { getDiscoveryCapabilities, normalizeCapabilityKeys, getDefaultDisplayCategories, getCapabilityRegistry } = await import('../src/capabilities/index.js');
const { config } = await import('../src/config.js');

const verifier = randomBytes(32).toString('base64url');
const challenge = createHash('sha256').update(verifier).digest('base64url');
const code = await oauthStore.createCode({ clientId: 'test-client', redirectUri: 'https://test.example/cb', codeChallenge: challenge, scope: 'alexa::all' });
const linkGrant = await oauthStore.redeemCode({ code, clientId: 'test-client', redirectUri: 'https://test.example/cb', verifier });
const linkedToken = (await oauthStore.issueTokens(linkGrant.scope, 'test-client')).access_token;
const header = (namespace, name) => ({ namespace, name, payloadVersion: '3', messageId: randomBytes(16).toString('hex') });
let fetches = [];
const originalFetch = globalThis.fetch;

after(async () => { globalThis.fetch = originalFetch; await rm(testDir, { recursive: true, force: true }); });

test('three Hubitat button capabilities remain distinct and map to SimpleEventSource', async () => {
  assert.deepEqual(normalizeCapabilityKeys(['PushableButton','HoldableButton','DoubleTapableButton']), ['pushableButton','holdableButton','doubleTapableButton']);
  assert.deepEqual(getDefaultDisplayCategories(['pushableButton']), ['REMOTE']);
  const registry = getCapabilityRegistry();
  for (const key of ['pushableButton','holdableButton','doubleTapableButton']) {
    const adapter = registry.find(item => item.key === key);
    assert.ok(adapter);
    assert.deepEqual(adapter.interfaces, ['Alexa.SimpleEventSource']);
    assert.equal(adapter.eventImplemented, true);
  }
});

test('button discovery creates one stable SimpleEventSource instance per physical button with only supported gestures', async () => {
  const device = await amaInventory.registerHubitat({
    endpointId: 'hubitat-button-discovery', hubitatDeviceId: '901', friendlyName: 'Test Remote',
    capabilities: ['pushableButton','holdableButton','doubleTapableButton'], buttonCount: 2
  });
  assert.equal(device.buttonInstances.length, 2);
  const capabilities = getDiscoveryCapabilities(device);
  const sources = capabilities.filter(item => item.interface === 'Alexa.SimpleEventSource');
  assert.equal(sources.length, 2);
  assert.equal(sources[0].instance, device.buttonInstances[0]);
  assert.deepEqual(sources[0].configuration.supportedEvents.map(item => item.id), [
    'Button.SinglePush.1','Button.LongPush.1','Button.DoubleTap.1'
  ]);
  assert.deepEqual(sources[1].configuration.supportedEvents.map(item => item.id), [
    'Button.SinglePush.2','Button.LongPush.2','Button.DoubleTap.2'
  ]);
  const refreshed = await amaInventory.registerHubitat({
    endpointId: 'hubitat-button-discovery', hubitatDeviceId: '901', friendlyName: 'Test Remote',
    capabilities: ['pushableButton','holdableButton','doubleTapableButton'], buttonCount: 2
  });
  assert.deepEqual(refreshed.buttonInstances, device.buttonInstances);
});

test('Alexa discovery returns SimpleEventSource button instances and REMOTE category', async () => {
  const discovery = await handleAlexaDirective({ directive: {
    header: header('Alexa.Discovery', 'Discover'), payload: { scope: { type: 'BearerToken', token: linkedToken } }
  }});
  const endpoint = discovery.event.payload.endpoints.find(item => item.endpointId === 'hubitat-button-discovery');
  assert.ok(endpoint);
  assert.deepEqual(endpoint.displayCategories, ['REMOTE']);
  assert.equal(endpoint.capabilities.filter(item => item.interface === 'Alexa.SimpleEventSource').length, 2);
});

test('button SimpleEvent uses the matching instance, event id, and Hubitat event timestamp', async () => {
  fetches = [];
  globalThis.fetch = async (url, options = {}) => {
    if (String(url) === 'https://api.amazon.com/auth/o2/token') {
      const body = new URLSearchParams(options.body);
      return new Response(JSON.stringify({ access_token: 'lwa-button-access', refresh_token: 'lwa-button-refresh', token_type: 'Bearer', expires_in: 3600 }), { status: 200, headers: { 'content-type': 'application/json' } });
    }
    if (String(url) === config.alexaEventGatewayUrl) {
      fetches.push(JSON.parse(options.body));
      return new Response('', { status: 202 });
    }
    throw new Error(`Unexpected fetch target: ${url}`);
  };
  await alexaEventGateway.acceptGrant({ code: 'button-event-auth-code', granteeToken: linkedToken });
  const device = await amaInventory.get('hubitat-button-discovery');
  const result = await alexaEventGateway.sendSimpleButtonEvent(device, 'doubleTapableButton', 2, '2026-12-10T20:00:00.000Z', linkedToken);
  assert.equal(result.ok, true);
  assert.equal(result.eventId, 'Button.DoubleTap.2');
  assert.equal(fetches.length, 1);
  assert.equal(fetches[0].event.header.namespace, 'Alexa.SimpleEventSource');
  assert.equal(fetches[0].event.header.name, 'Event');
  assert.equal(fetches[0].event.header.instance, device.buttonInstances[1]);
  assert.equal(fetches[0].event.payload.id, 'Button.DoubleTap.2');
  assert.equal(fetches[0].event.payload.timestamp, '2026-12-10T20:00:00.000Z');
});
