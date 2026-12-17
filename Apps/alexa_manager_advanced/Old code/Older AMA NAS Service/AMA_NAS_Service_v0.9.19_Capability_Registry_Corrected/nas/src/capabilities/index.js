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
      properties: { supported: [{ name: 'detectionState' }], proactivelyReported: false, retrievable: true } }),
    normalizeState: state => {
      const value = state?.motionSensor?.detectionState ?? state?.motionDetectionState;
      return ['DETECTED', 'NOT_DETECTED'].includes(value) ? { motionSensor: { detectionState: value } } : {};
    },
    report: state => state.motionSensor?.detectionState ? [{ namespace: 'Alexa.MotionSensor', name: 'detectionState', value: state.motionSensor.detectionState }] : []
  }),
  temperatureSensor: Object.freeze({
    key: 'temperatureSensor', interfaces: ['Alexa.TemperatureSensor'], displayCategories: ['TEMPERATURE_SENSOR'],
    discovery: () => ({ type: 'AlexaInterface', interface: 'Alexa.TemperatureSensor', version: '3',
      properties: { supported: [{ name: 'temperature' }], proactivelyReported: false, retrievable: true } }),
    normalizeState: normalizeTemperature,
    report: state => state.temperature ? [{ namespace: 'Alexa.TemperatureSensor', name: 'temperature', value: state.temperature }] : []
  }),
  humiditySensor: Object.freeze({
    key: 'humiditySensor', interfaces: ['Alexa.HumiditySensor'], displayCategories: ['TEMPERATURE_SENSOR'],
    discovery: () => ({ type: 'AlexaInterface', interface: 'Alexa.HumiditySensor', version: '3',
      properties: { supported: [{ name: 'relativeHumidity' }], proactivelyReported: false, retrievable: true } }),
    normalizeState: normalizeHumidity,
    report: state => state.relativeHumidity != null ? [{ namespace: 'Alexa.HumiditySensor', name: 'relativeHumidity', value: state.relativeHumidity }] : []
  })
});

export function normalizeCapabilityKeys(input) {
  const values = Array.isArray(input) ? input : (typeof input === 'string' ? [input] : []);
  const aliases = new Map([
    ['switch', 'switch'], ['alexapowercontroller', 'switch'],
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
  return categories.length ? categories : ['SWITCH'];
}

export function getDiscoveryCapabilities(device, { eventGatewayAuthorized = false } = {}) {
  const result = [{ type: 'AlexaInterface', interface: 'Alexa', version: '3' }];
  for (const key of getDeviceCapabilityKeys(device)) {
    const adapter = capabilityAdapters[key];
    if (!adapter) continue;
    const declared = adapter.discovery();
    if (key === 'contactSensor') {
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
    if (typeof commandFactory === 'function') return { capability: key, ...commandFactory(payload) };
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
