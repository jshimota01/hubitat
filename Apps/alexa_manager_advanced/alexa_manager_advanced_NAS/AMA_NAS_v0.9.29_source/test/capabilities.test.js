import test, { after } from 'node:test';
import assert from 'node:assert/strict';
import { mkdtemp, rm } from 'node:fs/promises';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { createHash, randomBytes } from 'node:crypto';

const testDir = await mkdtemp(join(tmpdir(), 'ama-capabilities-'));
process.env.DATA_DIR = testDir;
const { oauthStore } = await import('../src/oauth-store.js');
const { amaInventory } = await import('../src/ama-inventory.js');
const { handleAlexaDirective } = await import('../src/alexa.js');
const verifier = randomBytes(32).toString('base64url');
const challenge = createHash('sha256').update(verifier).digest('base64url');
const code = await oauthStore.createCode({ clientId: 'test-client', redirectUri: 'https://test.example/cb', codeChallenge: challenge, scope: 'alexa::all' });
const grant = await oauthStore.redeemCode({ code, clientId: 'test-client', redirectUri: 'https://test.example/cb', verifier });
const token = (await oauthStore.issueTokens(grant.scope, 'test-client')).access_token;
const header = (namespace, name) => ({ namespace, name, payloadVersion: '3', messageId: randomBytes(16).toString('hex') });

after(async () => { await rm(testDir, { recursive: true, force: true }); });

test('Contact Sensor discovery advertises Alexa.ContactSensor, not PowerController', async () => {
  await amaInventory.create({ endpointId: 'test-contact-1', friendlyName: 'Front Door', capabilities: ['contactSensor'], initialState: { detectionState: 'DETECTED' } });
  const result = await handleAlexaDirective({ directive: { header: header('Alexa.Discovery', 'Discover'), payload: { scope: { type: 'BearerToken', token } } } });
  const endpoint = result.event.payload.endpoints.find(item => item.endpointId === 'test-contact-1');
  assert.ok(endpoint);
  assert.ok(endpoint.capabilities.some(item => item.interface === 'Alexa.ContactSensor'));
  assert.ok(!endpoint.capabilities.some(item => item.interface === 'Alexa.PowerController'));
  assert.deepEqual(endpoint.displayCategories, ['CONTACT_SENSOR']);
});

test('Contact Sensor ReportState returns detectionState using Alexa contact semantics', async () => {
  const result = await handleAlexaDirective({ directive: { header: header('Alexa', 'ReportState'), endpoint: { endpointId: 'test-contact-1', scope: { type: 'BearerToken', token } }, payload: {} } });
  assert.equal(result.event.header.name, 'StateReport');
  assert.equal(result.context.properties.find(item => item.namespace === 'Alexa.ContactSensor' && item.name === 'detectionState').value, 'DETECTED');
});

test('Contact Sensor state synchronization updates state without altering capability assignment', async () => {
  const updated = await amaInventory.updateState('test-contact-1', { detectionState: 'NOT_DETECTED' });
  assert.equal(updated.contactSensor.detectionState, 'NOT_DETECTED');
  assert.deepEqual(updated.capabilities, ['contactSensor']);
});


test('Temperature and Humidity adapters advertise and report their own Alexa properties', async () => {
  await amaInventory.create({
    endpointId: 'test-temp-humidity',
    friendlyName: 'Office Climate Sensor',
    capabilities: ['temperatureSensor', 'humiditySensor'],
    initialState: { temperature: { value: 21.5, scale: 'CELSIUS' }, relativeHumidity: 48.2 }
  });
  const discovery = await handleAlexaDirective({ directive: {
    header: header('Alexa.Discovery', 'Discover'),
    payload: { scope: { type: 'BearerToken', token } }
  }});
  const endpoint = discovery.event.payload.endpoints.find(item => item.endpointId === 'test-temp-humidity');
  assert.ok(endpoint.capabilities.some(item => item.interface === 'Alexa.TemperatureSensor'));
  assert.ok(endpoint.capabilities.some(item => item.interface === 'Alexa.HumiditySensor'));
  assert.deepEqual(endpoint.displayCategories, ['TEMPERATURE_SENSOR']);

  const report = await handleAlexaDirective({ directive: {
    header: header('Alexa', 'ReportState'),
    endpoint: { endpointId: 'test-temp-humidity', scope: { type: 'BearerToken', token } },
    payload: {}
  }});
  assert.deepEqual(
    report.context.properties.find(item => item.namespace === 'Alexa.TemperatureSensor').value,
    { value: 21.5, scale: 'CELSIUS' }
  );
  assert.equal(report.context.properties.find(item => item.namespace === 'Alexa.HumiditySensor').value, 48.2);
});

test('Existing endpoints without capability metadata retain Switch behavior', async () => {
  const result = await amaInventory.create({ endpointId: 'test-old-switch', friendlyName: 'Old Switch' });
  assert.deepEqual(result.capabilities, ['switch']);
  assert.equal(result.powerState, 'OFF');
});

test('partial sensor updates do not overwrite Switch state on multi-capability endpoints', async () => {
  await amaInventory.create({
    endpointId: 'test-multi-capability',
    friendlyName: 'Combination Sensor',
    capabilities: ['switch', 'contactSensor'],
    initialState: { powerState: 'ON', detectionState: 'NOT_DETECTED' }
  });
  const updated = await amaInventory.updateState('test-multi-capability', { detectionState: 'DETECTED' });
  assert.equal(updated.contactSensor.detectionState, 'DETECTED');
  assert.equal(updated.powerState, 'ON');
  const report = await handleAlexaDirective({ directive: {
    header: header('Alexa', 'ReportState'),
    endpoint: { endpointId: 'test-multi-capability', scope: { type: 'BearerToken', token } },
    payload: {}
  }});
  assert.equal(report.context.properties.find(item => item.namespace === 'Alexa.PowerController' && item.name === 'powerState').value, 'ON');
  assert.equal(report.context.properties.find(item => item.namespace === 'Alexa.ContactSensor' && item.name === 'detectionState').value, 'DETECTED');
});


test('Contact and Motion state remain independent on a combined sensor endpoint', async () => {
  await amaInventory.create({
    endpointId: 'test-contact-motion',
    friendlyName: 'Combined Sensor',
    capabilities: ['contactSensor', 'motionSensor'],
    initialState: {
      contactSensor: { detectionState: 'NOT_DETECTED' },
      motionSensor: { detectionState: 'DETECTED' }
    }
  });
  const updated = await amaInventory.updateState('test-contact-motion', {
    contactSensor: { detectionState: 'DETECTED' }
  });
  assert.equal(updated.contactSensor.detectionState, 'DETECTED');
  assert.equal(updated.motionSensor.detectionState, 'DETECTED');
  const report = await handleAlexaDirective({ directive: {
    header: header('Alexa', 'ReportState'),
    endpoint: { endpointId: 'test-contact-motion', scope: { type: 'BearerToken', token } },
    payload: {}
  }});
  assert.equal(report.context.properties.find(item => item.namespace === 'Alexa.ContactSensor').value, 'DETECTED');
  assert.equal(report.context.properties.find(item => item.namespace === 'Alexa.MotionSensor').value, 'DETECTED');
});

test('SwitchLevel brightness adapter advertises Alexa brightness and normalizes 0-100 state', async () => {
  await amaInventory.create({
    endpointId: 'test-brightness',
    friendlyName: 'Office Ceiling Light Dimmer',
    capabilities: ['switch', 'brightness'],
    initialState: { powerState: 'ON', level: 37 }
  });
  const discovery = await handleAlexaDirective({ directive: {
    header: header('Alexa.Discovery', 'Discover'),
    payload: { scope: { type: 'BearerToken', token } }
  }});
  const endpoint = discovery.event.payload.endpoints.find(item => item.endpointId === 'test-brightness');
  assert.ok(endpoint.capabilities.some(item => item.interface === 'Alexa.PowerController'));
  assert.ok(endpoint.capabilities.some(item => item.interface === 'Alexa.BrightnessController'));
  assert.deepEqual(endpoint.displayCategories, ['LIGHT']);

  const report = await handleAlexaDirective({ directive: {
    header: header('Alexa', 'ReportState'),
    endpoint: { endpointId: 'test-brightness', scope: { type: 'BearerToken', token } },
    payload: {}
  }});
  assert.equal(report.context.properties.find(item => item.namespace === 'Alexa.BrightnessController' && item.name === 'brightness').value, 37);

  const updated = await amaInventory.updateState('test-brightness', { level: 62 });
  assert.equal(updated.brightness, 62);
  assert.equal(updated.powerState, 'ON');
});
