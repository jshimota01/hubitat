import { config } from './config.js';
import { hubitatInventoryStore } from './hubitat-inventory-store.js';

function firstValue(...values) { return values.find(value => value !== undefined && value !== null && value !== '') ?? null; }

// The Hubitat /hub2/devicesList response is a tree. Preserve every raw data
// field while normalizing the API's name/secondaryName terminology for AMA.
export function normalizeHubitatDeviceList(payload, retrievedAt = new Date().toISOString()) {
  if (!payload || typeof payload !== 'object' || !Array.isArray(payload.devices)) {
    throw new TypeError('Hubitat response did not contain a devices array');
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
  return {
    source: 'hubitat:/hub2/devicesList',
    retrievedAt,
    deviceCount,
    topLevelCount: payload.devices.length,
    devices,
    responseFields: Object.keys(payload).filter(key => key !== 'devices')
  };
}

export async function getCachedHubitatInventory() { return hubitatInventoryStore.get(); }
export async function refreshHubitatInventory() {
  const response = await fetch(config.hubitatDevicesUrl, {
    method: 'GET', headers: { Accept: 'application/json' }, signal: AbortSignal.timeout(20000)
  });
  if (!response.ok) throw new Error(`Hubitat devicesList returned HTTP ${response.status}`);
  const payload = await response.json();
  const inventory = normalizeHubitatDeviceList(payload);
  await hubitatInventoryStore.save(inventory);
  return inventory;
}
