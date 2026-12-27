import test, { after } from 'node:test';
import assert from 'node:assert/strict';
import { mkdtemp, rm } from 'node:fs/promises';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { createHash, randomBytes } from 'node:crypto';

const testDir = await mkdtemp(join(tmpdir(), 'ama-v040-'));
process.env.DATA_DIR = testDir;
const { oauthStore } = await import('../src/oauth-store.js');
const { deviceStore } = await import('../src/device-store.js');
const { amaInventory } = await import('../src/ama-inventory.js');
const { handleAlexaDirective } = await import('../src/alexa.js');

const verifier = randomBytes(32).toString('base64url');
const challenge = createHash('sha256').update(verifier).digest('base64url');
const code = await oauthStore.createCode({ clientId: 'test-client', redirectUri: 'https://test.example/cb', codeChallenge: challenge, scope: 'alexa::all' });
const grant = await oauthStore.redeemCode({ code, clientId: 'test-client', redirectUri: 'https://test.example/cb', verifier });
const tokens = await oauthStore.issueTokens(grant.scope, 'test-client');
const token = tokens.access_token;
const header = (namespace, name) => ({ namespace, name, payloadVersion: '3', messageId: randomBytes(16).toString('hex'), correlationToken: 'test-correlation' });

after(async () => { await rm(testDir, { recursive: true, force: true }); });

test('AMA skill discovery is isolated from the Amazon household inventory', async () => {
    const result = await handleAlexaDirective({ directive: { header: header('Alexa.Discovery', 'Discover'), payload: { scope: { type: 'BearerToken', token } } } });
    assert.equal(result.event.header.name, 'Discover.Response');
    assert.deepEqual(result.event.payload.endpoints, []);
});

test('Discovery returns enabled endpoints for valid bearer token', async () => {
    await deviceStore.create({ endpointId: 'test-switch-1', friendlyName: 'Test Switch', manufacturerName: 'AMA Test', modelName: 'Virtual Switch' });
    const result = await handleAlexaDirective({ directive: { header: header('Alexa.Discovery', 'Discover'), payload: { scope: { type: 'BearerToken', token } } } });
    assert.equal(result.event.header.name, 'Discover.Response');
    assert.equal(result.event.payload.endpoints.length, 1);
    assert.equal(result.event.payload.endpoints[0].endpointId, 'test-switch-1');
    assert.ok(result.event.payload.endpoints[0].capabilities.some(item => item.interface === 'Alexa.PowerController'));
    const observed = await deviceStore.get('test-switch-1');
    assert.ok(observed.lastAlexaDiscoveryAt);
    assert.equal(observed.alexaDiscoveryResponseCount, 1);
});
test('PowerController TurnOn and TurnOff update local simulation', async () => {
    for (const [name, expected] of [['TurnOn', 'ON'], ['TurnOff', 'OFF']]) {
      const result = await handleAlexaDirective({ directive: { header: header('Alexa.PowerController', name), endpoint: { endpointId: 'test-switch-1', scope: { type: 'BearerToken', token } }, payload: {} } });
      assert.equal(result.event.header.name, 'Response');
      assert.equal(result.context.properties[0].value, expected);
    }
});
test('ReportState returns power and connectivity', async () => {
    const result = await handleAlexaDirective({ directive: { header: header('Alexa', 'ReportState'), endpoint: { endpointId: 'test-switch-1', scope: { type: 'BearerToken', token } }, payload: {} } });
    assert.equal(result.event.header.name, 'StateReport');
    assert.equal(result.context.properties.find(item => item.name === 'powerState').value, 'OFF');
    assert.equal(result.context.properties.find(item => item.name === 'connectivity').value.value, 'OK');
});
test('Invalid bearer token is rejected', async () => {
    const result = await handleAlexaDirective({ directive: { header: header('Alexa.Discovery', 'Discover'), payload: { scope: { type: 'BearerToken', token: 'bad-token' } } } });
    assert.equal(result.event.header.name, 'ErrorResponse');
    assert.equal(result.event.payload.type, 'INVALID_AUTHORIZATION_CREDENTIAL');
});

test('Hubitat-backed switch delegates Alexa power commands to the registered Parent callback', async () => {
    await amaInventory.registerHubitat({
      endpointId: 'hubitat-123', hubitatDeviceId: '123', friendlyName: 'Hubitat Test Switch',
      capabilities: ['switch'], commandUrl: 'http://hubitat.local/apps/api/1017/command?access_token=test',
      initialState: { powerState: 'OFF' }
    });
    const originalFetch = globalThis.fetch;
    let called = null;
    globalThis.fetch = async (url, options) => {
      called = { url, body: JSON.parse(options.body) };
      return { ok: true, status: 202 };
    };
    try {
      const result = await handleAlexaDirective({ directive: {
        header: header('Alexa.PowerController', 'TurnOn'),
        endpoint: { endpointId: 'hubitat-123', scope: { type: 'BearerToken', token } }, payload: {}
      } });
      assert.equal(called.url, 'http://hubitat.local/apps/api/1017/command?access_token=test');
      assert.deepEqual(called.body, { endpointId: 'hubitat-123', hubitatDeviceId: '123', capability: 'switch', command: 'ON' });
      assert.equal(result.context.properties[0].value, 'ON');
    } finally { globalThis.fetch = originalFetch; }
});

test('Hubitat-backed brightness SetBrightness and AdjustBrightness delegate to Parent with optional transition', async () => {
    await amaInventory.registerHubitat({
      endpointId: 'hubitat-39', hubitatDeviceId: '39', friendlyName: 'Office Ceiling Light Dimmer',
      capabilities: ['switch', 'brightness'],
      commandUrl: 'http://hubitat.local/apps/api/1017/command?access_token=test',
      initialState: { powerState: 'ON', brightness: 35 }
    });
    const originalFetch = globalThis.fetch;
    const calls = [];
    globalThis.fetch = async (url, options) => {
      calls.push({ url, body: JSON.parse(options.body) });
      return { ok: true, status: 202 };
    };
    try {
      const set = await handleAlexaDirective({ directive: {
        header: header('Alexa.BrightnessController', 'SetBrightness'),
        endpoint: { endpointId: 'hubitat-39', scope: { type: 'BearerToken', token } },
        payload: { brightness: 72 }
      } });
      assert.deepEqual(calls[0].body, { endpointId: 'hubitat-39', hubitatDeviceId: '39', capability: 'brightness', command: 72 });
      assert.equal(set.context.properties.find(item => item.namespace === 'Alexa.BrightnessController').value, 72);
      assert.equal(set.context.properties.find(item => item.namespace === 'Alexa.PowerController').value, 'ON');

      const adjust = await handleAlexaDirective({ directive: {
        header: header('Alexa.BrightnessController', 'AdjustBrightness'),
        endpoint: { endpointId: 'hubitat-39', scope: { type: 'BearerToken', token } },
        payload: { brightnessDelta: -12, transitionTimeInMilliseconds: 2500 }
      } });
      assert.deepEqual(calls[1].body, { endpointId: 'hubitat-39', hubitatDeviceId: '39', capability: 'brightness', command: 60, transitionTimeInMilliseconds: 2500 });
      assert.equal(adjust.context.properties.find(item => item.namespace === 'Alexa.BrightnessController').value, 60);
    } finally { globalThis.fetch = originalFetch; }
});


test('Hubitat-backed ColorTemperature directives delegate Kelvin commands to Parent', async () => {
    await amaInventory.registerHubitat({
      endpointId: 'hubitat-642', hubitatDeviceId: '642', friendlyName: 'Office Test Lamp',
      capabilities: ['switch', 'colorTemperature'],
      commandUrl: 'http://hubitat.local/apps/api/1017/command?access_token=test',
      initialState: { powerState: 'ON', colorTemperatureInKelvin: 2700 }
    });
    const originalFetch = globalThis.fetch;
    const calls = [];
    globalThis.fetch = async (url, options) => { calls.push({ url, body: JSON.parse(options.body) }); return { ok: true, status: 202 }; };
    try {
      const set = await handleAlexaDirective({ directive: {
        header: header('Alexa.ColorTemperatureController', 'SetColorTemperature'),
        endpoint: { endpointId: 'hubitat-642', scope: { type: 'BearerToken', token } },
        payload: { colorTemperatureInKelvin: 4000 }
      }});
      assert.deepEqual(calls[0].body, { endpointId: 'hubitat-642', hubitatDeviceId: '642', capability: 'colorTemperature', command: 4000 });
      assert.equal(set.context.properties.find(item => item.namespace === 'Alexa.ColorTemperatureController').value, 4000);

      const increase = await handleAlexaDirective({ directive: {
        header: header('Alexa.ColorTemperatureController', 'IncreaseColorTemperature'),
        endpoint: { endpointId: 'hubitat-642', scope: { type: 'BearerToken', token } }, payload: {}
      }});
      assert.deepEqual(calls[1].body, { endpointId: 'hubitat-642', hubitatDeviceId: '642', capability: 'colorTemperature', command: 4500 });
      assert.equal(increase.context.properties.find(item => item.namespace === 'Alexa.ColorTemperatureController').value, 4500);

      const decrease = await handleAlexaDirective({ directive: {
        header: header('Alexa.ColorTemperatureController', 'DecreaseColorTemperature'),
        endpoint: { endpointId: 'hubitat-642', scope: { type: 'BearerToken', token } }, payload: {}
      }});
      assert.deepEqual(calls[2].body, { endpointId: 'hubitat-642', hubitatDeviceId: '642', capability: 'colorTemperature', command: 4000 });
      assert.equal(decrease.context.properties.find(item => item.namespace === 'Alexa.ColorTemperatureController').value, 4000);
    } finally { globalThis.fetch = originalFetch; }
});

test('Hubitat-backed ColorController SetColor delegates numeric Hubitat color map to Parent', async () => {
    await amaInventory.registerHubitat({
      endpointId: 'hubitat-color-72', hubitatDeviceId: '72', friendlyName: 'Living Room Right Ambiance Lamp',
      capabilities: ['switch', 'color'], commandUrl: 'http://hubitat.local/apps/api/1017/command?access_token=test',
      initialState: { powerState: 'ON', color: { hue: 180, saturation: 1, brightness: 0.5 } }
    });
    const originalFetch = globalThis.fetch;
    const calls = [];
    globalThis.fetch = async (url, options) => { calls.push({ url, body: JSON.parse(options.body) }); return { ok: true, status: 202 }; };
    try {
      const result = await handleAlexaDirective({ directive: {
        header: header('Alexa.ColorController', 'SetColor'),
        endpoint: { endpointId: 'hubitat-color-72', scope: { type: 'BearerToken', token } },
        payload: { color: { hue: 270, saturation: 0.8, brightness: 0.65 } }
      }});
      assert.deepEqual(calls[0].body, { endpointId: 'hubitat-color-72', hubitatDeviceId: '72', capability: 'color', command: { hue: 75, saturation: 80, level: 65 } });
      assert.deepEqual(result.context.properties.find(item => item.namespace === 'Alexa.ColorController' && item.name === 'color').value,
        { hue: 270, saturation: 0.8, brightness: 0.65 });
    } finally { globalThis.fetch = originalFetch; }
});

test('Hubitat-backed SetBrightness zero remains an immediate off-level command', async () => {
    await amaInventory.registerHubitat({
      endpointId: 'hubitat-39-zero', hubitatDeviceId: '39', friendlyName: 'Office Ceiling Light Dimmer',
      capabilities: ['switch', 'brightness'],
      commandUrl: 'http://hubitat.local/apps/api/1017/command?access_token=test',
      initialState: { powerState: 'ON', brightness: 45 }
    });
    const originalFetch = globalThis.fetch;
    let body = null;
    globalThis.fetch = async (_url, options) => { body = JSON.parse(options.body); return { ok: true, status: 202 }; };
    try {
      const result = await handleAlexaDirective({ directive: {
        header: header('Alexa.BrightnessController', 'SetBrightness'),
        endpoint: { endpointId: 'hubitat-39-zero', scope: { type: 'BearerToken', token } },
        payload: { brightness: 0, transitionTimeInMilliseconds: 0 }
      } });
      assert.deepEqual(body, { endpointId: 'hubitat-39-zero', hubitatDeviceId: '39', capability: 'brightness', command: 0 });
      assert.equal(result.context.properties.find(item => item.namespace === 'Alexa.PowerController').value, 'OFF');
    } finally { globalThis.fetch = originalFetch; }
});
