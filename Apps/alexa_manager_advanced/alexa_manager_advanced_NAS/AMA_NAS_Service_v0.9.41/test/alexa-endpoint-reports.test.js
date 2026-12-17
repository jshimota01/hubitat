import test, { after } from 'node:test';
import assert from 'node:assert/strict';
import { mkdtemp, rm } from 'node:fs/promises';
import { tmpdir } from 'node:os';
import { join } from 'node:path';

const testDir = await mkdtemp(join(tmpdir(), 'ama-endpoint-reports-'));
process.env.DATA_DIR = testDir;
const { alexaEventTokenStore } = await import('../src/alexa-event-token-store.js');
const { alexaEventGateway } = await import('../src/alexa-event-gateway.js');

after(async () => { await rm(testDir, { recursive: true, force: true }); });

test('AddOrUpdateReport sends only the new endpoint with payload scope', async () => {
  await alexaEventTokenStore.save('test-grantee', { access_token: 'test-access-token', refresh_token: 'test-refresh-token', expires_in: 3600 });
  const originalFetch = globalThis.fetch;
  let request;
  globalThis.fetch = async (url, options) => {
    request = { url, options, body: JSON.parse(options.body) };
    return { status: 202, ok: true, text: async () => '' };
  };
  try {
    const result = await alexaEventGateway.sendAddOrUpdateReport({
      endpointId: 'hubitat-558', friendlyName: 'Bathroom Fan', manufacturerName: 'Hubitat',
      modelName: 'Kasa Plug Switch', description: 'Bathroom Fan', displayCategories: ['FAN'],
      enabled: true, capabilities: ['fan'], powerState: 'ON'
    });
    assert.equal(result.ok, true);
    assert.equal(request.url, 'https://api.amazonalexa.com/v3/events');
    assert.equal(request.options.headers.authorization, 'Bearer test-access-token');
    assert.equal(request.body.event.header.namespace, 'Alexa.Discovery');
    assert.equal(request.body.event.header.name, 'AddOrUpdateReport');
    assert.equal(request.body.event.payload.scope.token, 'test-access-token');
    assert.equal(request.body.event.payload.endpoints.length, 1);
    assert.equal(request.body.event.payload.endpoints[0].endpointId, 'hubitat-558');
    assert.equal(request.body.event.payload.endpoints[0].friendlyName, 'Bathroom Fan');
    assert.ok(request.body.event.payload.endpoints[0].capabilities.some(x => x.interface === 'Alexa.PowerController'));
    assert.equal(request.body.event.endpoint, undefined);
  } finally { globalThis.fetch = originalFetch; }
});


test('AddOrUpdateReport advertises PowerController and BrightnessController for a dimmable light', async () => {
  const originalFetch = globalThis.fetch;
  let body;
  globalThis.fetch = async (_url, options) => { body = JSON.parse(options.body); return { status: 202, ok: true, text: async () => '' }; };
  try {
    const result = await alexaEventGateway.sendAddOrUpdateReport({
      endpointId: 'hubitat-39', friendlyName: 'Office Ceiling Light Dimmer', manufacturerName: 'Hubitat',
      modelName: 'Jasco/GE 43080 Dimming Switch', displayCategories: ['LIGHT'], enabled: true,
      capabilities: ['switch', 'brightness'], powerState: 'OFF', brightness: 0
    });
    const endpoint = body.event.payload.endpoints[0];
    const interfaces = endpoint.capabilities.map(item => item.interface);
    assert.ok(interfaces.includes('Alexa.PowerController'));
    assert.ok(interfaces.includes('Alexa.BrightnessController'));
    assert.deepEqual(result.advertisedInterfaces, interfaces);
    assert.deepEqual(endpoint.displayCategories, ['LIGHT']);
    const brightness = endpoint.capabilities.find(item => item.interface === 'Alexa.BrightnessController');
    assert.deepEqual(brightness.properties.supported, [{ name: 'brightness' }]);
    assert.equal(brightness.properties.retrievable, true);
  } finally { globalThis.fetch = originalFetch; }
});

test('DeleteReport targets only the requested endpoint', async () => {
  const originalFetch = globalThis.fetch;
  let body;
  globalThis.fetch = async (_url, options) => { body = JSON.parse(options.body); return { status: 202, ok: true, text: async () => '' }; };
  try {
    const result = await alexaEventGateway.sendDeleteReport('hubitat-558');
    assert.equal(result.ok, true);
    assert.equal(body.event.header.name, 'DeleteReport');
    assert.deepEqual(body.event.payload.endpoints, [{ endpointId: 'hubitat-558' }]);
    assert.equal(body.event.payload.scope.token, 'test-access-token');
  } finally { globalThis.fetch = originalFetch; }
});


test('AddOrUpdateReport retries HTTP 500 and 429 with bounded attempts', async () => {
  const originalFetch = globalThis.fetch;
  const statuses = [500, 429, 503, 202];
  let attempts = 0;
  globalThis.fetch = async () => {
    const status = statuses[attempts++];
    return { status, ok: status === 202, text: async () => '' };
  };
  try {
    const result = await alexaEventGateway.sendAddOrUpdateReport({
      endpointId: 'hubitat-retry-test', friendlyName: 'Retry Test', enabled: true,
      capabilities: ['switch'], displayCategories: ['SWITCH']
    });
    assert.equal(result.ok, true);
    assert.equal(result.status, 202);
    assert.equal(result.attempts, 4);
    assert.equal(attempts, 4);
  } finally { globalThis.fetch = originalFetch; }
});
