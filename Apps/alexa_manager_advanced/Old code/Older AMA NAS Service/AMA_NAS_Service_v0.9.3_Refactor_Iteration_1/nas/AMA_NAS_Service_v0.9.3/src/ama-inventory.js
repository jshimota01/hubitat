import { randomUUID } from 'node:crypto';
import { amaInventoryStore } from './ama-inventory-store.js';
import { normalizeCapabilityKeys, normalizeDeviceState, getDefaultDisplayCategories } from './capabilities/index.js';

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
function validateCommandUrl(value) {
  const commandUrl = cleanText(value, 'commandUrl', 2048);
  const parsed = new URL(commandUrl);
  if (!['http:', 'https:'].includes(parsed.protocol) || parsed.username || parsed.password) throw new TypeError('Invalid commandUrl');
  return commandUrl;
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
    return amaInventoryStore.insert({ endpointId, friendlyName: cleanText(input.friendlyName, 'friendlyName', 128), description: typeof input.description === 'string' ? input.description.slice(0, 256) : 'Alexa Manager Advanced managed device', manufacturerName: typeof input.manufacturerName === 'string' && input.manufacturerName.trim() ? input.manufacturerName.trim().slice(0, 128) : 'Unspecified', modelName: typeof input.modelName === 'string' && input.modelName.trim() ? input.modelName.trim().slice(0, 128) : 'Unspecified', displayCategories: Array.isArray(input.displayCategories) && input.displayCategories.length ? input.displayCategories.slice(0, 5) : getDefaultDisplayCategories(normalizedCapabilities), capabilities: normalizedCapabilities, enabled: input.enabled !== false, ...normalizeDeviceState({ capabilities: normalizedCapabilities }, initialState), backend: 'local-simulation', createdAt: new Date().toISOString() });
  },
  async registerHubitat(input = {}) {
    const hubitatDeviceId = cleanText(String(input.hubitatDeviceId ?? ''), 'hubitatDeviceId', 64);
    const endpointId = input.endpointId ? cleanText(input.endpointId, 'endpointId', 256) : `hubitat-${hubitatDeviceId}`;
    if (!/^hubitat-[A-Za-z0-9_-]+$/.test(endpointId)) throw new TypeError('Invalid Hubitat endpointId');
    const normalizedCapabilities = requestedCapabilities(input);
    const initialState = { ...(input.initialState || input) };
    if (normalizedCapabilities.includes('switch') && initialState.powerState == null && initialState.switch == null) initialState.powerState = 'OFF';
    const base = { endpointId, friendlyName: cleanText(input.friendlyName, 'friendlyName', 128), description: typeof input.description === 'string' ? input.description.slice(0, 256) : 'Hubitat-managed device', manufacturerName: 'Hubitat', modelName: typeof input.modelName === 'string' ? input.modelName.slice(0, 128) : 'Hubitat Device', enabled: input.enabled !== false, backend: 'hubitat', hubitatDeviceId, commandUrl: validateCommandUrl(input.commandUrl), capabilities: normalizedCapabilities, updatedAt: new Date().toISOString() };
    const record = { ...base, displayCategories: Array.isArray(input.displayCategories) && input.displayCategories.length ? input.displayCategories.slice(0, 5) : getDefaultDisplayCategories(normalizedCapabilities), ...normalizeDeviceState({ capabilities: normalizedCapabilities }, initialState), };
    return amaInventoryStore.upsert(record);
  },
  async updatePower(endpointId, powerState) { if (!['ON', 'OFF'].includes(powerState)) throw new TypeError('Invalid powerState'); return this.updateState(endpointId, { powerState }); },
  async updateState(endpointId, state = {}) {
    const record = await amaInventoryStore.get(endpointId);
    if (!record || !record.enabled) return null;
    const normalized = normalizeDeviceState(record, state);
    if (!Object.keys(normalized).length) throw new TypeError('No supported capability state supplied');
    return amaInventoryStore.update(endpointId, { ...normalized, updatedAt: new Date().toISOString() });
  },
  async setPower(endpointId, powerState) { return this.updatePower(endpointId, powerState); },
  remove: endpointId => amaInventoryStore.remove(endpointId),
  recordDiscoveryResponse: ids => amaInventoryStore.recordDiscoveryResponse(ids)
};
