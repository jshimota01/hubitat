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
    const legacy = raw.legacyAppliance && typeof raw.legacyAppliance === 'object' ? raw.legacyAppliance : {};
    const identity = legacy.driverIdentity && typeof legacy.driverIdentity === 'object' ? legacy.driverIdentity : (raw.driverIdentity && typeof raw.driverIdentity === 'object' ? raw.driverIdentity : {});
    const namespace = String(identity.namespace || 'UNKNOWN');
    const identifier = String(identity.identifier || '');
    const manufacturerValue = legacy.manufacturerName ?? raw.manufacturer ?? null;
    const manufacturer = typeof manufacturerValue === 'object' ? String(manufacturerValue.value?.text || manufacturerValue.text || manufacturerValue.name || '') : String(manufacturerValue || '');
    let source = namespace;
    if (namespace === 'SKILL' && (identifier === 'eyJza2lsbElkIjoiYW16bjEuYXNrLnNraWxsLmM5MjQ5YTJmLWFjNGYtNDMzZC1iMWQzLWQ0MGRmOWU4NWU1YSIsInN0YWdlIjoiZGV2ZWxvcG1lbnQifQ==' || manufacturer.toLowerCase() === 'alexa manager advanced')) source = 'AMA';
    else if (namespace === 'SKILL' && manufacturer.toLowerCase() === 'hubitat') source = 'Legacy Echo Skill';
    else if (namespace === 'AAA' && manufacturer.toLowerCase() === 'amazon') source = 'Amazon native';
    else if (namespace === 'AlexaBridge') source = 'Alexa Bridge';
    else if (namespace === 'SKILL') source = 'Other skill';
    else if (namespace === 'AAA') source = 'Amazon ecosystem';
    else if (namespace === 'UNKNOWN') source = 'Unknown';
    const entityId = legacy.entityId ?? raw.entityId ?? null;
    const typeValues = legacy.applianceTypes ?? raw.applianceTypes;
    const entityType = raw.entityType ?? raw.type ?? (Array.isArray(typeValues) ? typeValues.join(', ') : (typeof typeValues === 'string' ? typeValues : null));
    return { index, entityId, applianceId: legacy.applianceId ?? raw.applianceId ?? null, entityType, name: raw.name ?? raw.friendlyName ?? raw.displayName ?? legacy.friendlyName ?? null, source, sourceNamespace: namespace, manufacturer: manufacturer || null, model: raw.model ?? legacy.modelName ?? null, capabilities: Array.isArray(raw.capabilities) ? raw.capabilities : [], properties: Array.isArray(raw.properties) ? raw.properties : [], raw };
  });
  const retrievedAt = new Date().toISOString();
  await writeAmazonInventory(retrievedAt, devices);
  inventory = { retrievedAt, devices };
  setAmazonInventorySummary({ count: devices.length, retrievedAt });
  return { retrievedAt, count: devices.length, devices };
}
export function getAmazonInventory() { return { retrievedAt: inventory.retrievedAt, count: inventory.devices.length, devices: inventory.devices }; }
