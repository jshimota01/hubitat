/**
 * AMA Alexa capability adapter registry.
 *
 * Alexa interface semantics live here, on the NAS. Hubitat reports its own
 * native attribute names; the Parent translates those into this registry's
 * normalized state contract. New Alexa capabilities are added as adapters,
 * without changing the central directive router.
 */
const isoNow = () => new Date().toISOString();

function normalizeScale(value) {
  const scale = String(value ?? '').trim().toUpperCase().replace(/°/g, '');
  if (['F', 'FAHRENHEIT'].includes(scale)) return 'FAHRENHEIT';
  if (['C', 'CELSIUS'].includes(scale)) return 'CELSIUS';
  return null;
}
function normalizeTemperature(state) {
  const raw = state?.temperature && typeof state.temperature === 'object'
    ? state.temperature.value : (state?.temperatureValue ?? state?.temperature);
  const scaleRaw = state?.temperature && typeof state.temperature === 'object'
    ? state.temperature.scale : (state?.temperatureScale ?? state?.scale ?? state?.unit);
  const value = Number(raw);
  const scale = normalizeScale(scaleRaw);
  return Number.isFinite(value) && scale ? { temperature: { value, scale } } : {};
}
function normalizeHumidity(state) {
  const raw = state?.relativeHumidity ?? state?.humidity;
  const value = Number(raw);
  return Number.isFinite(value) && value >= 0 && value <= 100 ? { relativeHumidity: value } : {};
}
function normalizeBrightness(state) {
  const raw = state?.brightness ?? state?.level;
  const value = Number(raw);
  return Number.isFinite(value) && value >= 0 && value <= 100 ? { brightness: Math.round(value) } : {};
}
function normalizeTransitionTime(payload) {
  if (payload?.transitionTimeInMilliseconds == null) return undefined;
  const value = Number(payload.transitionTimeInMilliseconds);
  return Number.isFinite(value) && value >= 0 && value <= 600000 ? Math.round(value) : undefined;
}
const FAN_SPEED_TO_RANGE = Object.freeze({ low: 1, 'medium-low': 2, medium: 3, 'medium-high': 4, high: 5 });
function fanSpeedToRange(value) { return FAN_SPEED_TO_RANGE[String(value ?? '').trim().toLowerCase()] ?? null; }
function rangeToFanSpeed(value) { const n = Math.round(Number(value)); return Object.keys(FAN_SPEED_TO_RANGE).find(key => FAN_SPEED_TO_RANGE[key] === n) || null; }

export const capabilityAdapters = Object.freeze({
  switch: Object.freeze({
    key: 'switch', interfaces: ['Alexa.PowerController'], displayCategories: ['SWITCH'],
    discovery: () => ({ type: 'AlexaInterface', interface: 'Alexa.PowerController', version: '3',
      properties: { supported: [{ name: 'powerState' }], proactivelyReported: false, retrievable: true } }),
    commands: Object.freeze({ 'Alexa.PowerController': Object.freeze({
      TurnOn: () => ({ command: 'ON', state: { powerState: 'ON' } }),
      TurnOff: () => ({ command: 'OFF', state: { powerState: 'OFF' } })
    }) }),
    normalizeState: state => {
      const value = state?.powerState ?? state?.switch;
      if (String(value ?? '').toLowerCase() === 'on') return { powerState: 'ON' };
      if (String(value ?? '').toLowerCase() === 'off') return { powerState: 'OFF' };
      // Partial sensor events must never fabricate OFF and overwrite Switch state.
      return {};
    },
    report: state => [{ namespace: 'Alexa.PowerController', name: 'powerState', value: state.powerState || 'OFF' }]
  }),
  fan: Object.freeze({
    key: 'fan', interfaces: ['Alexa.PowerController'], displayCategories: ['FAN'],
    discovery: () => ({ type: 'AlexaInterface', interface: 'Alexa.PowerController', version: '3',
      properties: { supported: [{ name: 'powerState' }], proactivelyReported: false, retrievable: true } }),
    commands: Object.freeze({ 'Alexa.PowerController': Object.freeze({
      TurnOn: () => ({ command: 'ON', state: { powerState: 'ON' } }),
      TurnOff: () => ({ command: 'OFF', state: { powerState: 'OFF' } })
    }) }),
    normalizeState: state => {
      const value = state?.powerState ?? state?.switch;
      if (String(value ?? '').toLowerCase() === 'on') return { powerState: 'ON' };
      if (String(value ?? '').toLowerCase() === 'off') return { powerState: 'OFF' };
      return {};
    },
    report: state => [{ namespace: 'Alexa.PowerController', name: 'powerState', value: state.powerState || 'OFF' }]
  }),
  brightness: Object.freeze({
    key: 'brightness', interfaces: ['Alexa.BrightnessController'], displayCategories: ['LIGHT'],
    discovery: ({ eventGatewayAuthorized = false } = {}) => ({ type: 'AlexaInterface', interface: 'Alexa.BrightnessController', version: '3',
      properties: { supported: [{ name: 'brightness' }], proactivelyReported: eventGatewayAuthorized === true, retrievable: true } }),
    commands: Object.freeze({ 'Alexa.BrightnessController': Object.freeze({
      SetBrightness: payload => {
        const brightness = Number(payload?.brightness);
        if (!Number.isInteger(brightness) || brightness < 0 || brightness > 100) return null;
        const transitionTimeInMilliseconds = normalizeTransitionTime(payload);
        return { command: brightness, ...(transitionTimeInMilliseconds === undefined ? {} : { transitionTimeInMilliseconds }),
          state: { brightness, powerState: brightness === 0 ? 'OFF' : 'ON' } };
      },
      AdjustBrightness: (payload, state) => {
        const delta = Number(payload?.brightnessDelta);
        const current = Number(state?.brightness);
        if (!Number.isFinite(delta) || !Number.isFinite(current)) return null;
        const brightness = Math.max(0, Math.min(100, Math.round(current + delta)));
        const transitionTimeInMilliseconds = normalizeTransitionTime(payload);
        return { command: brightness, ...(transitionTimeInMilliseconds === undefined ? {} : { transitionTimeInMilliseconds }),
          state: { brightness, powerState: brightness === 0 ? 'OFF' : 'ON' } };
      }
    }) }),
    normalizeState: normalizeBrightness,
    report: state => Number.isFinite(Number(state.brightness)) ? [{ namespace: 'Alexa.BrightnessController', name: 'brightness', value: Number(state.brightness) }] : []
  }),
  fanSpeed: Object.freeze({
    key: 'fanSpeed', interfaces: ['Alexa.RangeController'], displayCategories: ['FAN'],
    discovery: () => ({ type: 'AlexaInterface', interface: 'Alexa.RangeController', instance: 'Fan.Speed', version: '3',
      properties: { supported: [{ name: 'rangeValue' }], proactivelyReported: false, retrievable: true, nonControllable: false },
      capabilityResources: { friendlyNames: [{ '@type': 'asset', value: { assetId: 'Alexa.Setting.FanSpeed' } }] },
      configuration: { supportedRange: { minimumValue: 1, maximumValue: 5, precision: 1 }, presets: [
        { rangeValue: 1, presetResources: { friendlyNames: [{ '@type': 'asset', value: { assetId: 'Alexa.Value.Low' } }] } },
        { rangeValue: 3, presetResources: { friendlyNames: [{ '@type': 'asset', value: { assetId: 'Alexa.Value.Medium' } }] } },
        { rangeValue: 5, presetResources: { friendlyNames: [{ '@type': 'asset', value: { assetId: 'Alexa.Value.High' } }] } }
      ] } }),
    commands: Object.freeze({ 'Alexa.RangeController': Object.freeze({
      SetRangeValue: payload => { const speed = rangeToFanSpeed(payload?.rangeValue); return speed ? ({ command: speed, state: { fanSpeed: { rangeValue: Number(payload.rangeValue) } } }) : null; },
      AdjustRangeValue: (payload, state) => { const current = Number(state?.fanSpeed?.rangeValue || 1); const value = Math.max(1, Math.min(5, current + Number(payload?.rangeValueDelta || 0))); const speed = rangeToFanSpeed(value); return speed ? ({ command: speed, state: { fanSpeed: { rangeValue: value } } }) : null; }
    }) }),
    normalizeState: state => {
      const raw = state?.fanSpeed?.rangeValue ?? state?.fanSpeed?.speed ?? state?.speed;
      if (typeof raw === 'number' && Number.isFinite(raw) && raw >= 1 && raw <= 5) return { fanSpeed: { rangeValue: raw } };
      const mapped = fanSpeedToRange(raw);
      return mapped == null ? {} : { fanSpeed: { rangeValue: mapped } };
    },
    report: state => Number.isFinite(Number(state.fanSpeed?.rangeValue)) ? [{ namespace: 'Alexa.RangeController', instance: 'Fan.Speed', name: 'rangeValue', value: Number(state.fanSpeed.rangeValue) }] : []
  }),
  contactSensor: Object.freeze({
    key: 'contactSensor', interfaces: ['Alexa.ContactSensor'], displayCategories: ['CONTACT_SENSOR'],
    discovery: () => ({ type: 'AlexaInterface', interface: 'Alexa.ContactSensor', version: '3',
      properties: { supported: [{ name: 'detectionState' }], proactivelyReported: true, retrievable: true } }),
    normalizeState: state => {
      const value = state?.contactSensor?.detectionState ?? state?.contactDetectionState;
      return ['DETECTED', 'NOT_DETECTED'].includes(value) ? { contactSensor: { detectionState: value } } : {};
    },
    report: state => state.contactSensor?.detectionState ? [{ namespace: 'Alexa.ContactSensor', name: 'detectionState', value: state.contactSensor.detectionState }] : []
  }),
  motionSensor: Object.freeze({
    key: 'motionSensor', interfaces: ['Alexa.MotionSensor'], displayCategories: ['MOTION_SENSOR'],
    discovery: () => ({ type: 'AlexaInterface', interface: 'Alexa.MotionSensor', version: '3',
      properties: { supported: [{ name: 'detectionState' }], proactivelyReported: true, retrievable: true } }),
    normalizeState: state => {
      const value = state?.motionSensor?.detectionState ?? state?.motionDetectionState;
      return ['DETECTED', 'NOT_DETECTED'].includes(value) ? { motionSensor: { detectionState: value } } : {};
    },
    report: state => state.motionSensor?.detectionState ? [{ namespace: 'Alexa.MotionSensor', name: 'detectionState', value: state.motionSensor.detectionState }] : []
  }),
  temperatureSensor: Object.freeze({
    key: 'temperatureSensor', interfaces: ['Alexa.TemperatureSensor'], displayCategories: ['TEMPERATURE_SENSOR'],
    discovery: () => ({ type: 'AlexaInterface', interface: 'Alexa.TemperatureSensor', version: '3',
      properties: { supported: [{ name: 'temperature' }], proactivelyReported: true, retrievable: true } }),
    normalizeState: normalizeTemperature,
    report: state => state.temperature ? [{ namespace: 'Alexa.TemperatureSensor', name: 'temperature', value: state.temperature }] : []
  }),
  humiditySensor: Object.freeze({
    key: 'humiditySensor', interfaces: ['Alexa.HumiditySensor'], displayCategories: ['TEMPERATURE_SENSOR'],
    discovery: () => ({ type: 'AlexaInterface', interface: 'Alexa.HumiditySensor', version: '3',
      properties: { supported: [{ name: 'relativeHumidity' }], proactivelyReported: true, retrievable: true } }),
    normalizeState: normalizeHumidity,
    report: state => state.relativeHumidity != null ? [{ namespace: 'Alexa.HumiditySensor', name: 'relativeHumidity', value: state.relativeHumidity }] : []
  })
});

export function normalizeCapabilityKeys(input) {
  const values = Array.isArray(input) ? input : (typeof input === 'string' ? [input] : []);
  const aliases = new Map([
    ['switch', 'switch'], ['alexapowercontroller', 'switch'], ['switchlevel', 'brightness'], ['brightness', 'brightness'], ['alexabrightnesscontroller', 'brightness'], ['fan', 'fan'], ['fanpower', 'fan'], ['fancontrol', 'fanSpeed'], ['fanspeed', 'fanSpeed'], ['fan_speed', 'fanSpeed'],
    ['contact', 'contactSensor'], ['contactsensor', 'contactSensor'], ['alexacontactsensor', 'contactSensor'],
    ['motion', 'motionSensor'], ['motionsensor', 'motionSensor'], ['alexamotionsensor', 'motionSensor'],
    ['temperature', 'temperatureSensor'], ['temperaturemeasurement', 'temperatureSensor'], ['temperaturesensor', 'temperatureSensor'], ['alexatemperaturesensor', 'temperatureSensor'],
    ['humidity', 'humiditySensor'], ['humiditymeasurement', 'humiditySensor'], ['relativehumiditymeasurement', 'humiditySensor'], ['humiditysensor', 'humiditySensor'], ['alexahumiditysensor', 'humiditySensor']
  ]);
  return [...new Set(values.map(value => aliases.get(String(value).trim().toLowerCase())).filter(Boolean))];
}

export function getDeviceCapabilityKeys(device) {
  const keys = normalizeCapabilityKeys(device?.capabilities);
  // v0.8.7 compatibility: only records with no capability field at all default to Switch.
  const hasExplicitCapabilities = Array.isArray(device?.capabilities)
    ? device.capabilities.length > 0
    : (typeof device?.capabilities === 'string' && device.capabilities.trim().length > 0);
  return keys.length ? keys : (hasExplicitCapabilities ? [] : ['switch']);
}

export function getDefaultDisplayCategories(capabilities) {
  const keys = normalizeCapabilityKeys(capabilities);
  const categories = [...new Set(keys.flatMap(key => capabilityAdapters[key]?.displayCategories || []))];
  if (keys.includes('brightness')) return ['LIGHT'];
  return categories.length ? categories : ['SWITCH'];
}

export function getDiscoveryCapabilities(device, { eventGatewayAuthorized = false } = {}) {
  const result = [{ type: 'AlexaInterface', interface: 'Alexa', version: '3' }];
  for (const key of getDeviceCapabilityKeys(device)) {
    const adapter = capabilityAdapters[key];
    if (!adapter) continue;
    const declared = adapter.discovery({ eventGatewayAuthorized });
    if (['contactSensor', 'motionSensor', 'temperatureSensor', 'humiditySensor'].includes(key)) {
      declared.properties = { ...declared.properties, proactivelyReported: eventGatewayAuthorized === true };
    }
    result.push(declared);
  }
  const healthReportingAvailable = eventGatewayAuthorized === true && getDeviceCapabilityKeys(device).includes('contactSensor') && Boolean(device?.connectivity);
  result.push({ type: 'AlexaInterface', interface: 'Alexa.EndpointHealth', version: '3',
    properties: { supported: [{ name: 'connectivity' }], proactivelyReported: healthReportingAvailable, retrievable: true } });
  return result;
}

export function normalizeDeviceState(device, state = device) {
  const normalized = {};
  const connectivity = state?.connectivity?.value ?? state?.connectivity;
  if (['OK', 'UNREACHABLE'].includes(String(connectivity ?? '').toUpperCase())) {
    normalized.connectivity = { value: String(connectivity).toUpperCase() };
  }
  const keys = getDeviceCapabilityKeys(device);
  const sensorKeys = keys.filter(key => key === 'contactSensor' || key === 'motionSensor');
  for (const key of keys) {
    const adapter = capabilityAdapters[key];
    if (!adapter) continue;
    let capabilityState = state;
    if (sensorKeys.length === 1 && state?.detectionState != null && state?.contactSensor == null && state?.motionSensor == null && state?.contactDetectionState == null && state?.motionDetectionState == null) {
      capabilityState = { ...state, [key]: { detectionState: state.detectionState } };
    }
    Object.assign(normalized, adapter.normalizeState(capabilityState));
  }
  return normalized;
}

function propertySample(device, item) {
  const key = `${item.namespace}.${item.name}`;
  const sample = device?.propertySamples?.[key] || {};
  return {
    timeOfSample: sample.timeOfSample || device?.createdAt || device?.updatedAt || isoNow(),
    uncertaintyInMilliseconds: Number.isFinite(Number(sample.uncertaintyInMilliseconds))
      ? Number(sample.uncertaintyInMilliseconds) : 0
  };
}

export function getReportProperties(device, selectedCapabilities = null) {
  const state = normalizeDeviceState(device);
  const properties = [];
  const selected = selectedCapabilities ? new Set(selectedCapabilities) : null;
  for (const key of getDeviceCapabilityKeys(device)) {
    if (selected && !selected.has(key)) continue;
    const adapter = capabilityAdapters[key];
    if (!adapter) continue;
    for (const item of adapter.report(state)) properties.push({ ...item, ...propertySample(device, item) });
  }
  const health = { namespace: 'Alexa.EndpointHealth', name: 'connectivity', value: state.connectivity || { value: 'OK' } };
  properties.push({ ...health, ...propertySample(device, health) });
  return properties;
}

export function resolveCommand(device, namespace, name, payload = {}) {
  for (const key of getDeviceCapabilityKeys(device)) {
    const commandFactory = capabilityAdapters[key]?.commands?.[namespace]?.[name];
    if (typeof commandFactory === 'function') { const result = commandFactory(payload, normalizeDeviceState(device)); return result ? { capability: key, ...result } : null; }
  }
  return null;
}

// Sanitized implementation inventory for the Console. This is derived from the
// actual adapter registry, not a second hand-maintained capability catalog.
export function getCapabilityRegistry() {
  return Object.values(capabilityAdapters).map(adapter => ({
    key: adapter.key, interfaces: [...adapter.interfaces],
    discoveryImplemented: typeof adapter.discovery === 'function',
    stateNormalizationImplemented: typeof adapter.normalizeState === 'function',
    reportStateImplemented: typeof adapter.report === 'function',
    commandNamespaces: Object.keys(adapter.commands || {})
  }));
}
