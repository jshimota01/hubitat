import { getAmazonRemote, amazonStatus, setAmazonInventorySummary } from './amazon-auth.js';
import { readAmazonInventory, writeAmazonInventory } from './amazon-inventory-store.js';

let inventory = { retrievedAt: null, devices: [] };
export async function loadAmazonInventory() { inventory = await readAmazonInventory(); setAmazonInventorySummary({ count: inventory.devices.length, retrievedAt: inventory.retrievedAt }); return getAmazonInventory(); }
export async function refreshAmazonInventory() {
  const remote = getAmazonRemote();
  if (!remote || !amazonStatus().authenticated) throw new Error('Amazon account is not authenticated. Complete Amazon login first.');
  const result = await new Promise((resolve, reject) => {
    if (typeof remote.getSmarthomeDevicesV2 !== 'function') { reject(new Error('Installed alexa-remote2 does not provide getSmarthomeDevicesV2().')); return; }
    remote.getSmarthomeDevicesV2((error, devices) => error ? reject(error) : resolve(devices));
  });
  const rows = Array.isArray(result) ? result : Array.isArray(result?.devices) ? result.devices : Array.isArray(result?.appliances) ? result.appliances : Array.isArray(result?.entities) ? result.entities : Array.isArray(result?.smarthomeDevices) ? result.smarthomeDevices : null;
  if (!rows) throw new Error('Amazon returned an unrecognized Smart Home inventory response; cached inventory was preserved.');
  const devices = rows.map((item, index) => {
    const raw = item && typeof item === 'object' ? item : { value: item };
    return { index, entityId: raw.entityId ?? raw.id ?? raw.applianceId ?? null, entityType: raw.entityType ?? raw.type ?? null, name: raw.name ?? raw.friendlyName ?? raw.displayName ?? null, manufacturer: raw.manufacturer ?? null, model: raw.model ?? null, capabilities: Array.isArray(raw.capabilities) ? raw.capabilities : [], properties: Array.isArray(raw.properties) ? raw.properties : [], raw };
  });
  const retrievedAt = new Date().toISOString();
  await writeAmazonInventory(retrievedAt, devices);
  inventory = { retrievedAt, devices };
  setAmazonInventorySummary({ count: devices.length, retrievedAt });
  return { retrievedAt, count: devices.length, devices };
}
export function getAmazonInventory() { return { retrievedAt: inventory.retrievedAt, count: inventory.devices.length, devices: inventory.devices }; }
