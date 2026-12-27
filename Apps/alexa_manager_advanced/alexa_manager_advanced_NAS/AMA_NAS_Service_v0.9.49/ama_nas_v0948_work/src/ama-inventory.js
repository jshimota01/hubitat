import { randomUUID } from 'node:crypto';
import { amaInventoryStore } from './ama-inventory-store.js';
import { normalizeCapabilityKeys, normalizeDeviceState, getDefaultDisplayCategories, getReportProperties } from './capabilities/index.js';

function cleanText(value, name, max = 128) {
  if (typeof value !== 'string' || !value.trim() || value.length > max) throw new TypeError(`Invalid ${name}`);
  return value.trim();
}
function requestedCapabilities(input) {
  const supplied = Object.prototype.hasOwnProperty.call(input || {}, 'capabilities');
  const normalized = normalizeCapabilityKeys(input?.capabilities);
  if (normalized.length) return normalized;
  if (!supplied) return ['switch']; // compatibility for older Switch endpoint registration payloads.
  throw new TypeError('At least one supported Alexa capability must be selected');
}
export const amaInventory = {
  list: () => amaInventoryStore.list(),
  get: endpointId => amaInventoryStore.get(endpointId),
  async create(input = {}) {
    const records = await amaInventoryStore.list();
    if (records.length >= 300) throw new RangeError('Maximum of 300 endpoints reached');
    const endpointId = input.endpointId ? cleanText(input.endpointId, 'endpointId', 256) : `ama-${randomUUID()}`;
    if (!/^[A-Za-z0-9 _\-=#;:?@&]+$/.test(endpointId)) throw new TypeError('Invalid endpointId characters');
    const normalizedCapabilities = requestedCapabilities(input);
    const initialState = { ...(input.initialState || input) };
    if (normalizedCapabilities.includes('switch') && initialState.powerState == null && initialState.switch == null) initialState.powerState = 'OFF';
    const createdAt = new Date().toISOString();
    const record = { endpointId, friendlyName: cleanText(input.friendlyName, 'friendlyName', 128), description: typeof input.description === 'string' ? input.description.slice(0, 256) : 'Alexa Manager Advanced managed device', manufacturerName: typeof input.manufacturerName === 'string' && input.manufacturerName.trim() ? input.manufacturerName.trim().slice(0, 128) : 'Unspecified', modelName: typeof input.modelName === 'string' && input.modelName.trim() ? input.modelName.trim().slice(0, 128) : 'Unspecified', displayCategories: Array.isArray(input.displayCategories) && input.displayCategories.length ? input.displayCategories.slice(0, 5) : getDefaultDisplayCategories(normalizedCapabilities), capabilities: normalizedCapabilities, enabled: input.enabled !== false, ...normalizeDeviceState({ capabilities: normalizedCapabilities }, initialState), backend: 'local-simulation', createdAt, updatedAt: createdAt };
    record.propertySamples = Object.fromEntries(getReportProperties(record).map(item => [`${item.namespace}.${item.name}`, { timeOfSample: createdAt, uncertaintyInMilliseconds: 0 }]));
    return amaInventoryStore.insert(record);
  },
  async registerHubitat(input = {}) {
    const hubitatDeviceId = cleanText(String(input.hubitatDeviceId ?? ''), 'hubitatDeviceId', 64);
    const endpointId = input.endpointId ? cleanText(input.endpointId, 'endpointId', 256) : `hubitat-${hubitatDeviceId}`;
    if (!/^hubitat-[A-Za-z0-9_-]+$/.test(endpointId)) throw new TypeError('Invalid Hubitat endpointId');
    const normalizedCapabilities = requestedCapabilities(input);
    const initialState = { ...(input.initialState || input) };
    if (normalizedCapabilities.includes('switch') && initialState.powerState == null && initialState.switch == null) initialState.powerState = 'OFF';
    const existing = await amaInventoryStore.get(endpointId);
    const buttonCapabilities = normalizedCapabilities.some(key => ['pushableButton','holdableButton','doubleTapableButton'].includes(key));
    const requestedButtonCount = Number(input.buttonCount);
    const buttonCount = buttonCapabilities && Number.isInteger(requestedButtonCount) && requestedButtonCount >= 1
      ? Math.min(requestedButtonCount, 32) : (buttonCapabilities ? Math.min(Math.max(Number(existing?.buttonCount) || 1, 1), 32) : undefined);
    const buttonInstances = buttonCapabilities
      ? Array.from({ length: buttonCount }, (_, index) => existing?.buttonInstances?.[index] || randomUUID()) : undefined;
    const base = { endpointId, commandUrl: typeof input.commandUrl === 'string' ? input.commandUrl : undefined, currentValues: input.currentValues && typeof input.currentValues === 'object' ? { supportedThermostatModes: input.currentValues.supportedThermostatModes } : undefined, friendlyName: cleanText(input.friendlyName, 'friendlyName', 128), description: typeof input.description === 'string' ? input.description.slice(0, 256) : 'Hubitat-managed device', manufacturerName: 'Hubitat', modelName: typeof input.modelName === 'string' ? input.modelName.slice(0, 128) : 'Hubitat Device', enabled: input.enabled !== false, backend: 'hubitat', hubitatDeviceId, capabilities: normalizedCapabilities, ...(buttonCapabilities ? { buttonCount, buttonInstances } : {}), updatedAt: new Date().toISOString() };
    const createdAt = new Date().toISOString();
    const record = { ...base, createdAt, displayCategories: Array.isArray(input.displayCategories) && input.displayCategories.length ? input.displayCategories.slice(0, 5) : getDefaultDisplayCategories(normalizedCapabilities), exposureConfiguration: input.exposureConfiguration && typeof input.exposureConfiguration === 'object' ? structuredClone(input.exposureConfiguration) : undefined, ...normalizeDeviceState({ capabilities: normalizedCapabilities }, initialState) };
    record.propertySamples = Object.fromEntries(getReportProperties(record).map(item => [`${item.namespace}.${item.name}`, { timeOfSample: createdAt, uncertaintyInMilliseconds: 0 }]));
    return amaInventoryStore.upsert(record);
  },
  async updatePower(endpointId, powerState) { if (!['ON', 'OFF'].includes(powerState)) throw new TypeError('Invalid powerState'); return this.updateState(endpointId, { powerState }); },
  async updateStateDetailed(endpointId, state = {}, metadata = {}) {
    const record = await amaInventoryStore.get(endpointId);
    if (!record || !record.enabled) return null;
    const normalized = normalizeDeviceState(record, state);
    if (!Object.keys(normalized).length) throw new TypeError('No supported capability state supplied');
    const candidate = { ...record, ...normalized };
    const before = new Map(getReportProperties(record).map(item => [`${item.namespace}.${item.name}`, item.value]));
    const after = getReportProperties(candidate);
    const observedAt = metadata.timeOfSample && Number.isFinite(Date.parse(metadata.timeOfSample))
      ? new Date(metadata.timeOfSample).toISOString() : new Date().toISOString();
    const propertySamples = { ...(record.propertySamples || {}) };
    const changedProperties = [];
    const touchedKeys = new Set();
    if (normalized.powerState != null) touchedKeys.add('Alexa.PowerController.powerState');
    if (normalized.fanSpeed?.rangeValue != null) touchedKeys.add('Alexa.RangeController.rangeValue');
    if (normalized.contactSensor?.detectionState != null) touchedKeys.add('Alexa.ContactSensor.detectionState');
    if (normalized.motionSensor?.detectionState != null) touchedKeys.add('Alexa.MotionSensor.detectionState');
    if (normalized.temperature != null) touchedKeys.add('Alexa.TemperatureSensor.temperature');
    if (normalized.relativeHumidity != null) touchedKeys.add('Alexa.HumiditySensor.relativeHumidity');
    if (normalized.brightness != null) touchedKeys.add('Alexa.BrightnessController.brightness');
    if (normalized.colorTemperatureInKelvin != null) touchedKeys.add('Alexa.ColorTemperatureController.colorTemperatureInKelvin');
    if (normalized.color != null) touchedKeys.add('Alexa.ColorController.color');
    if (normalized.connectivity?.value != null) touchedKeys.add('Alexa.EndpointHealth.connectivity');

    const initialSnapshot = metadata.source === 'hubitat_initial_state';
    // Connectivity defaults to OK in Alexa context until a concrete Hubitat
    // healthStatus arrives. Persist that first concrete value even if it is OK.
    const connectivityBaselineAdded = normalized.connectivity != null && record.connectivity == null;
    for (const item of after) {
      const key = `${item.namespace}.${item.name}`;
      const changed = JSON.stringify(before.get(key)) !== JSON.stringify(item.value);
      if (changed) {
        const sample = { timeOfSample: observedAt, uncertaintyInMilliseconds: 0 };
        propertySamples[key] = sample;
        changedProperties.push({ ...item, ...sample });
      } else if (connectivityBaselineAdded && key === 'Alexa.EndpointHealth.connectivity') {
        propertySamples[key] = { timeOfSample: observedAt, uncertaintyInMilliseconds: 0 };
      } else if (initialSnapshot && touchedKeys.has(key) && !propertySamples[key]) {
        // A first Hubitat snapshot is the best available sample time even when
        // its value matches a registration default. Duplicate live events do
        // not rewrite the last actual state-change timestamp.
        propertySamples[key] = { timeOfSample: observedAt, uncertaintyInMilliseconds: 0 };
      } else if (initialSnapshot && touchedKeys.has(key) && propertySamples[key]?.timeOfSample === record.createdAt) {
        propertySamples[key] = { timeOfSample: observedAt, uncertaintyInMilliseconds: 0 };
      }
    }
    const initialSampleUpdated = initialSnapshot && [...touchedKeys].some(key =>
      propertySamples[key]?.timeOfSample === observedAt &&
      before.has(key) && !changedProperties.some(item => `${item.namespace}.${item.name}` === key)
    );
    if (!changedProperties.length && !initialSampleUpdated && !connectivityBaselineAdded) return { device: record, changedProperties: [] };
    const updated = await amaInventoryStore.update(endpointId, { ...normalized, propertySamples, updatedAt: new Date().toISOString() });
    return { device: updated, changedProperties };
  },
  async updateState(endpointId, state = {}) {
    const result = await this.updateStateDetailed(endpointId, state);
    return result?.device || null;
  },
  async setPower(endpointId, powerState) { return this.updatePower(endpointId, powerState); },
  async setEnabled(endpointId, enabled) { return amaInventoryStore.update(endpointId, { enabled: enabled === true, updatedAt: new Date().toISOString() }); },
  async recordExposureFailure(endpointId, failure, enabled = false) {
    const current = await amaInventoryStore.get(endpointId);
    if (!current) return null;
    const previous = Array.isArray(current.exposureFailures) ? current.exposureFailures : [];
    const entry = { ...failure, failedAt: new Date().toISOString() };
    return amaInventoryStore.update(endpointId, { enabled: enabled === true, exposureFailure: entry, exposureFailures: [...previous, entry].slice(-10), updatedAt: new Date().toISOString() });
  },
  remove: endpointId => amaInventoryStore.remove(endpointId),
  recordDiscoveryResponse: ids => amaInventoryStore.recordDiscoveryResponse(ids)
};
