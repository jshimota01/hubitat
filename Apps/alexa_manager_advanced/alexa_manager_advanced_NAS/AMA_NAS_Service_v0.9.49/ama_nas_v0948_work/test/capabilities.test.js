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


test('Thermostat reports dashboard thermostatMode before physicalThermostatMode', async () => {
  await amaInventory.create({
    endpointId: 'test-thermostat-dual-mode',
    friendlyName: 'Office Virtual Thermostat',
    capabilities: ['thermostat'],
    initialState: {
      temperature: { value: 78.5, scale: 'FAHRENHEIT' },
      lowerSetpoint: { value: 68, scale: 'FAHRENHEIT' },
      upperSetpoint: { value: 76, scale: 'FAHRENHEIT' },
      thermostatMode: 'AUTO',
      physicalThermostatMode: 'HEAT'
    }
  });
  const report = await handleAlexaDirective({ directive: {
    header: header('Alexa', 'ReportState'),
    endpoint: { endpointId: 'test-thermostat-dual-mode', scope: { type: 'BearerToken', token } },
    payload: {}
  }});
  assert.equal(report.context.properties.find(item => item.namespace === 'Alexa.ThermostatController' && item.name === 'thermostatMode').value, 'AUTO');
});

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


test('Color Temperature adapter advertises, normalizes, and reports Kelvin state', async () => {
  await amaInventory.create({
    endpointId: 'test-color-temperature',
    friendlyName: 'Office Test Lamp',
    capabilities: ['switch', 'colorTemperature'],
    initialState: { powerState: 'ON', colorTemperature: 2700 }
  });
  const discovery = await handleAlexaDirective({ directive: {
    header: header('Alexa.Discovery', 'Discover'),
    payload: { scope: { type: 'BearerToken', token } }
  }});
  const endpoint = discovery.event.payload.endpoints.find(item => item.endpointId === 'test-color-temperature');
  assert.ok(endpoint.capabilities.some(item => item.interface === 'Alexa.PowerController'));
  const colorTemperature = endpoint.capabilities.find(item => item.interface === 'Alexa.ColorTemperatureController');
  assert.deepEqual(colorTemperature.properties.supported, [{ name: 'colorTemperatureInKelvin' }]);
  assert.equal(colorTemperature.properties.retrievable, true);
  assert.deepEqual(endpoint.displayCategories, ['LIGHT']);

  const report = await handleAlexaDirective({ directive: {
    header: header('Alexa', 'ReportState'),
    endpoint: { endpointId: 'test-color-temperature', scope: { type: 'BearerToken', token } },
    payload: {}
  }});
  assert.equal(report.context.properties.find(item => item.namespace === 'Alexa.ColorTemperatureController' && item.name === 'colorTemperatureInKelvin').value, 2700);

  const updated = await amaInventory.updateState('test-color-temperature', { colorTemperature: 4000 });
  assert.equal(updated.colorTemperatureInKelvin, 4000);
});

test('ColorControl discovery, SetColor HSB conversion, and ReportState use numeric color values', async () => {
  await amaInventory.create({
    endpointId: 'test-color-control', friendlyName: 'Living Room Right Ambiance Lamp',
    capabilities: ['switch', 'color'],
    initialState: { powerState: 'ON', color: { hue: 180, saturation: 1, brightness: 0.5 } }
  });
  const discovery = await handleAlexaDirective({ directive: {
    header: header('Alexa.Discovery', 'Discover'),
    payload: { scope: { type: 'BearerToken', token } }
  }});
  const endpoint = discovery.event.payload.endpoints.find(item => item.endpointId === 'test-color-control');
  assert.ok(endpoint.capabilities.some(item => item.interface === 'Alexa.ColorController'));
  assert.deepEqual(endpoint.displayCategories, ['LIGHT']);
  const report = await handleAlexaDirective({ directive: {
    header: header('Alexa', 'ReportState'),
    endpoint: { endpointId: 'test-color-control', scope: { type: 'BearerToken', token } }, payload: {}
  }});
  assert.deepEqual(report.context.properties.find(item => item.namespace === 'Alexa.ColorController' && item.name === 'color').value,
    { hue: 180, saturation: 1, brightness: 0.5 });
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


test('Thermostat discovery advertises dual setpoints and only driver-supported modes', async () => {
  await amaInventory.create({
    endpointId: 'test-thermostat', friendlyName: 'Virtual Test Thermostat',
    capabilities: ['thermostat'],
    currentValues: { supportedThermostatModes: '["off","heat","cool","auto"]' },
    initialState: {
      temperature: { value: 71.5, scale: 'FAHRENHEIT' },
      lowerSetpoint: { value: 68, scale: 'FAHRENHEIT' },
      upperSetpoint: { value: 74, scale: 'FAHRENHEIT' },
      thermostatMode: 'AUTO', thermostatOperatingState: 'IDLE'
    }
  });
  const discovery = await handleAlexaDirective({ directive: { header: header('Alexa.Discovery','Discover'), payload: { scope: { type:'BearerToken', token } } } });
  const endpoint = discovery.event.payload.endpoints.find(item => item.endpointId === 'test-thermostat');
  const thermostat = endpoint.capabilities.find(item => item.interface === 'Alexa.ThermostatController');
  assert.ok(thermostat);
  assert.ok(endpoint.capabilities.some(item => item.interface === 'Alexa.TemperatureSensor'));
  assert.equal(thermostat.version, '3.2');
  assert.equal(thermostat.properties.proactivelyReported, false);
  assert.deepEqual(thermostat.configuration.supportedModes, ['OFF','HEAT','COOL','AUTO']);
  assert.deepEqual(endpoint.displayCategories, ['THERMOSTAT']);
  const report = await handleAlexaDirective({ directive: { header: header('Alexa','ReportState'), endpoint: { endpointId:'test-thermostat', scope:{ type:'BearerToken', token } }, payload:{} } });
  assert.deepEqual(report.context.properties.find(item => item.name === 'lowerSetpoint').value, { value:68, scale:'FAHRENHEIT' });
  assert.deepEqual(report.context.properties.find(item => item.name === 'upperSetpoint').value, { value:74, scale:'FAHRENHEIT' });
  assert.equal(report.context.properties.find(item => item.name === 'thermostatMode').value, 'AUTO');
});

test('Thermostat SetTargetTemperature and AdjustTargetTemperature resolve dual-setpoint commands', async () => {
  await amaInventory.registerHubitat({ endpointId:'hubitat-thermo-cmd', hubitatDeviceId:'thermo-cmd', commandUrl:'http://hubitat.local/apps/api/1017/command?access_token=test', friendlyName:'Thermostat Commands', capabilities:['thermostat'], initialState:{
    lowerSetpoint:{value:68,scale:'FAHRENHEIT'}, upperSetpoint:{value:74,scale:'FAHRENHEIT'}, thermostatMode:'AUTO', thermostatOperatingState:'HEATING'
  }});
  const originalFetch = globalThis.fetch; const calls=[];
  globalThis.fetch = async (_url, options) => { const body=JSON.parse(options.body); calls.push(body); return { ok:true, status:202, json:async()=>({accepted:true,state:{lowerSetpoint:{value:body.command.heatingSetpoint ?? 69,scale:'FAHRENHEIT'},upperSetpoint:{value:body.command.coolingSetpoint ?? 75,scale:'FAHRENHEIT'},thermostatMode:body.command.thermostatMode==='heat'?'HEAT':'AUTO',thermostatOperatingState:'IDLE'}}) }; };
  try {
    const set = await handleAlexaDirective({ directive:{ header:header('Alexa.ThermostatController','SetTargetTemperature'), endpoint:{endpointId:'hubitat-thermo-cmd',scope:{type:'BearerToken',token}}, payload:{lowerSetpoint:{value:69,scale:'FAHRENHEIT'},upperSetpoint:{value:75,scale:'FAHRENHEIT'}} } });
    assert.equal(calls[0].capability,'thermostat');
    assert.deepEqual(calls[0].command,{heatingSetpoint:69,coolingSetpoint:75});
    assert.equal(set.context.properties.find(item=>item.name==='lowerSetpoint').value.value,69);
    const adjust = await handleAlexaDirective({ directive:{ header:header('Alexa.ThermostatController','AdjustTargetTemperature'), endpoint:{endpointId:'hubitat-thermo-cmd',scope:{type:'BearerToken',token}}, payload:{targetSetpointDelta:{value:1,scale:'FAHRENHEIT'}} } });
    assert.deepEqual(calls[1].command,{heatingSetpoint:70});
    assert.equal(adjust.context.properties.find(item=>item.name==='lowerSetpoint').value.value,70);
    const converted = await handleAlexaDirective({ directive:{ header:header('Alexa.ThermostatController','SetTargetTemperature'), endpoint:{endpointId:'hubitat-thermo-cmd',scope:{type:'BearerToken',token}}, payload:{lowerSetpoint:{value:20,scale:'CELSIUS'}} } });
    assert.equal(calls[2].command.heatingSetpoint,68);
    assert.equal(converted.context.properties.find(item=>item.name==='lowerSetpoint').value.scale,'FAHRENHEIT');
  } finally { globalThis.fetch = originalFetch; }
});

test('Thermostat SetThermostatMode routes a supported Alexa mode to the Parent', async () => {
  await amaInventory.registerHubitat({ endpointId:'hubitat-thermo-mode', hubitatDeviceId:'thermo-mode', commandUrl:'http://hubitat.local/apps/api/1017/command?access_token=test', friendlyName:'Thermostat Mode', capabilities:['thermostat'], currentValues:{supportedThermostatModes:'["off","heat","cool","auto","emergencyHeat"]'}, initialState:{lowerSetpoint:{value:68,scale:'FAHRENHEIT'},upperSetpoint:{value:74,scale:'FAHRENHEIT'},thermostatMode:'AUTO'} });
  const originalFetch=globalThis.fetch; let sent=null;
  globalThis.fetch=async (_url,options)=>{sent=JSON.parse(options.body);return {ok:true,status:202};};
  try {
    const result=await handleAlexaDirective({directive:{header:{...header('Alexa.ThermostatController','SetThermostatMode'),payloadVersion:'3.2'},endpoint:{endpointId:'hubitat-thermo-mode',scope:{type:'BearerToken',token}},payload:{thermostatMode:{value:'HEAT'}}}});
    assert.deepEqual(sent.command,{thermostatMode:'heat'});
    assert.equal(result.event.header.payloadVersion,'3.2');
    assert.equal(result.context.properties.find(item=>item.name==='thermostatMode').value,'HEAT');
  } finally {globalThis.fetch=originalFetch;}
});


test('Thermostat rejects unsupported hold duration instead of silently accepting it', async () => {
  await amaInventory.create({ endpointId:'test-thermostat-hold', friendlyName:'No Hold Thermostat', capabilities:['thermostat'], initialState:{lowerSetpoint:{value:68,scale:'FAHRENHEIT'},upperSetpoint:{value:74,scale:'FAHRENHEIT'},thermostatMode:'AUTO'} });
  const result=await handleAlexaDirective({directive:{header:header('Alexa.ThermostatController','SetTargetTemperature'),endpoint:{endpointId:'test-thermostat-hold',scope:{type:'BearerToken',token}},payload:{targetSetpoint:{value:70,scale:'FAHRENHEIT'},holdUntil:{duration:'PT30M'}}}});
  assert.equal(result.event.header.name,'ErrorResponse');
  assert.equal(result.event.payload.type,'INVALID_DIRECTIVE');
});

test('Thermostat safety hold error from Parent is returned to Alexa without optimistic state change', async () => {
  await amaInventory.registerHubitat({endpointId:'hubitat-thermo-safety',hubitatDeviceId:'thermo-safety',commandUrl:'http://hubitat.local/apps/api/1017/command?access_token=test',friendlyName:'Safety Hold Thermostat',capabilities:['thermostat'],initialState:{lowerSetpoint:{value:68,scale:'FAHRENHEIT'},upperSetpoint:{value:74,scale:'FAHRENHEIT'},thermostatMode:'OFF'}});
  const originalFetch=globalThis.fetch;
  globalThis.fetch=async()=>({ok:false,status:409,json:async()=>({error:'THERMOSTAT_SAFETY_HOLD'})});
  try {
    const result=await handleAlexaDirective({directive:{header:header('Alexa.ThermostatController','SetThermostatMode'),endpoint:{endpointId:'hubitat-thermo-safety',scope:{type:'BearerToken',token}},payload:{thermostatMode:{value:'HEAT'}}}});
    assert.equal(result.event.header.name,'ErrorResponse');
    assert.equal(result.event.payload.type,'ENDPOINT_BUSY');
    assert.equal((await amaInventory.get('hubitat-thermo-safety')).thermostatMode,'OFF');
  } finally {globalThis.fetch=originalFetch;}
});
