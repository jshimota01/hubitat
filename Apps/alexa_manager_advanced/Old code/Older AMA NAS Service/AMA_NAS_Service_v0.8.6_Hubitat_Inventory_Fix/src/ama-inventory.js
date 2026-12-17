import { randomUUID } from 'node:crypto';
import { amaInventoryStore } from './ama-inventory-store.js';

function cleanText(value, name, max = 128) {
  if (typeof value !== 'string' || !value.trim() || value.length > max) throw new TypeError(`Invalid ${name}`);
  return value.trim();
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
    return amaInventoryStore.insert({ endpointId, friendlyName: cleanText(input.friendlyName, 'friendlyName', 128), description: typeof input.description === 'string' ? input.description.slice(0, 256) : 'Alexa Manager Advanced managed device', manufacturerName: typeof input.manufacturerName === 'string' && input.manufacturerName.trim() ? input.manufacturerName.trim().slice(0, 128) : 'Unspecified', modelName: typeof input.modelName === 'string' && input.modelName.trim() ? input.modelName.trim().slice(0, 128) : 'Unspecified', displayCategories: Array.isArray(input.displayCategories) && input.displayCategories.length ? input.displayCategories.slice(0, 5) : ['SWITCH'], enabled: input.enabled !== false, powerState: input.powerState === 'ON' ? 'ON' : 'OFF', backend: 'local-simulation', createdAt: new Date().toISOString() });
  },
  async registerHubitat(input = {}) {
    const hubitatDeviceId = cleanText(String(input.hubitatDeviceId ?? ''), 'hubitatDeviceId', 64);
    const endpointId = input.endpointId ? cleanText(input.endpointId, 'endpointId', 256) : `hubitat-${hubitatDeviceId}`;
    if (!/^hubitat-[A-Za-z0-9_-]+$/.test(endpointId)) throw new TypeError('Invalid Hubitat endpointId');
    const record = { endpointId, friendlyName: cleanText(input.friendlyName, 'friendlyName', 128), description: typeof input.description === 'string' ? input.description.slice(0, 256) : 'Hubitat-managed switch', manufacturerName: 'Hubitat', modelName: typeof input.modelName === 'string' ? input.modelName.slice(0, 128) : 'Hubitat Device', displayCategories: ['SWITCH'], enabled: input.enabled !== false, powerState: input.powerState === 'ON' ? 'ON' : 'OFF', backend: 'hubitat', hubitatDeviceId, commandUrl: validateCommandUrl(input.commandUrl), updatedAt: new Date().toISOString() };
    return amaInventoryStore.upsert(record);
  },
  async updatePower(endpointId, powerState) { if (!['ON', 'OFF'].includes(powerState)) throw new TypeError('Invalid powerState'); const record = await amaInventoryStore.get(endpointId); if (!record || !record.enabled) return null; return amaInventoryStore.update(endpointId, { powerState, updatedAt: new Date().toISOString() }); },
  async setPower(endpointId, powerState) { return this.updatePower(endpointId, powerState); },
  remove: endpointId => amaInventoryStore.remove(endpointId),
  recordDiscoveryResponse: ids => amaInventoryStore.recordDiscoveryResponse(ids)
};
