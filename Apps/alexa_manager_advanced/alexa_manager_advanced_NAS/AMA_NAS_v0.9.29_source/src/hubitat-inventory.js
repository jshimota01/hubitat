import { config } from './config.js';
import { hubitatInventoryStore } from './hubitat-inventory-store.js';

function firstValue(...values) { return values.find(value => value !== undefined && value !== null && value !== '') ?? null; }

// The Hubitat /hub2/devicesList response is a tree. Preserve every raw data
// field while normalizing the API's name/secondaryName terminology for AMA.
export function normalizeHubitatDeviceList(payload, retrievedAt = new Date().toISOString(), capabilityPayload = null) {
  if (!payload || typeof payload !== 'object' || !Array.isArray(payload.devices)) {
    throw new TypeError('Hubitat response did not contain a devices array');
  }
  const capabilityRows = Array.isArray(capabilityPayload) ? capabilityPayload : (Array.isArray(capabilityPayload?.devices) ? capabilityPayload.devices : null);
  if (capabilityPayload != null && !capabilityRows) throw new TypeError('Hubitat capability response did not contain a device array');
  const capabilitiesById = new Map();
  for (const row of capabilityRows || []) {
    const id = firstValue(row?.id, row?.deviceId, row?.deviceID);
    if (id == null) continue;
    const caps = Array.isArray(row?.capabilities) ? row.capabilities.map(value => String(value)).filter(Boolean) : [];
    capabilitiesById.set(String(id), [...new Set(caps)]);
  }
  const devices = {};
  const flatten = (items, parentId = null) => {
    for (const item of items || []) {
      const data = item?.data && typeof item.data === 'object' ? item.data : {};
      const rawId = firstValue(data.id, item.id);
      if (rawId !== null) {
        const id = String(rawId);
        const hubitatLabel = String(data.name ?? '');
        const secondaryName = String(data.secondaryName ?? '');
        const hubitatName = secondaryName;
        const room = data.room && typeof data.room === 'object' ? data.room : {};
        const record = {
          id,
          hubitatDeviceId: id,
          hubitatName,
          hubitatLabel,
          driverType: String(data.type ?? ''),
          capabilities: capabilitiesById.get(id) || (Array.isArray(data.capabilities) ? [...new Set(data.capabilities.map(value => String(value)).filter(Boolean))] : []),
          parentId: parentId == null ? null : String(parentId),
          roomName: firstValue(data.roomName, item.roomName, room.name, room.label, typeof data.room === 'string' ? data.room : null),
          roomId: firstValue(data.roomId, data.roomID, item.roomId, item.roomID, room.id),
          rawData: data,
          rawRecord: { ...item, children: undefined }
        };
        devices[id] = record;
        flatten(item.children, id);
      } else {
        flatten(item?.children, parentId);
      }
    }
  };
  flatten(payload.devices);
  const deviceCount = Object.keys(devices).length;
  if (!deviceCount) throw new TypeError('Hubitat device-list response contained no identifiable devices');
  if (capabilityRows && capabilityRows.length > 0 && capabilitiesById.size === 0) throw new TypeError('Hubitat capability-list response contained no identifiable device IDs');
  if (capabilityRows && capabilityRows.length === 0) throw new TypeError('Hubitat capability-list response contained no device records');
  return {
    source: 'hubitat:/hub2/devicesList',
    retrievedAt,
    capabilitiesRetrievedAt: capabilityRows ? retrievedAt : null,
    capabilityDeviceCount: capabilitiesById.size,
    deviceCount,
    topLevelCount: payload.devices.length,
    devices,
    responseFields: Object.keys(payload).filter(key => key !== 'devices')
  };
}

export async function getCachedHubitatInventory() { return hubitatInventoryStore.get(); }
export async function refreshHubitatInventory() {
  // The modern device tree provides complete device identity and parent/child
  // structure. Hubitat's capability-list endpoint supplies the capability
  // declarations used by Intelligence and Device Management. Join by stable ID.
  const [devicesResponse, capabilitiesResponse] = await Promise.all([
    fetch(config.hubitatDevicesUrl, {
      method: 'GET', headers: { Accept: 'application/json' }, signal: AbortSignal.timeout(20000)
    }),
    fetch(config.hubitatCapabilitiesUrl, {
      method: 'GET', headers: { Accept: 'application/json' }, signal: AbortSignal.timeout(20000)
    })
  ]);
  if (!devicesResponse.ok) throw new Error(`Hubitat devicesList returned HTTP ${devicesResponse.status}`);
  if (!capabilitiesResponse.ok) throw new Error(`Hubitat listWithCapabilities returned HTTP ${capabilitiesResponse.status}`);
  const [devicePayload, capabilityPayload] = await Promise.all([devicesResponse.json(), capabilitiesResponse.json()]);
  const inventory = normalizeHubitatDeviceList(devicePayload, new Date().toISOString(), capabilityPayload);
  await hubitatInventoryStore.save(inventory);
  return inventory;
}
