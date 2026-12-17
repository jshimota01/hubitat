import test from 'node:test';
import assert from 'node:assert/strict';
import { normalizeHubitatDeviceList } from '../src/hubitat-inventory.js';

test('normalizes Hubitat name fields to AMA terminology and preserves raw fields', () => {
  const result = normalizeHubitatDeviceList({ devices: [{ data: {
    id: 1097, name: 'Virtual HTML Test Tile', secondaryName: 'Virtual HTML Test Tile Driver',
    type: 'Virtual HTML Test Tile Driver', manufacturer: 'Example'
  }, roomName: 'Office', roomId: 12 }] }, '2026-11-20T20:00:00.000Z');
  assert.equal(result.deviceCount, 1);
  assert.equal(result.devices['1097'].hubitatLabel, 'Virtual HTML Test Tile');
  assert.equal(result.devices['1097'].hubitatName, 'Virtual HTML Test Tile Driver');
  assert.equal(result.devices['1097'].driverType, 'Virtual HTML Test Tile Driver');
  assert.equal(result.devices['1097'].roomName, 'Office');
  assert.equal(result.devices['1097'].roomId, 12);
  assert.equal(result.devices['1097'].rawData.manufacturer, 'Example');
  assert.equal(result.devices['1097'].rawRecord.roomName, 'Office');
});

test('includes nested children in the complete inventory', () => {
  const result = normalizeHubitatDeviceList({ devices: [{ data: { id: 1, name: 'Parent', type: 'Parent Driver' }, children: [{ data: { id: 2, name: 'Child', secondaryName: 'Child Device', type: 'Child Driver' } }] }] });
  assert.equal(result.topLevelCount, 1);
  assert.equal(result.deviceCount, 2);
  assert.equal(result.devices['2'].parentId, '1');
});

test('rejects malformed or empty device-list responses', () => {
  assert.throws(() => normalizeHubitatDeviceList({}), /devices array/);
  assert.throws(() => normalizeHubitatDeviceList({ devices: [{ data: {} }] }), /no identifiable devices/);
});


test('does not invent a Hubitat Device Name when secondaryName is empty', () => {
  const result = normalizeHubitatDeviceList({ devices: [{ data: { id: 3, name: 'Display Label', secondaryName: '', type: 'Example Driver' } }] });
  assert.equal(result.devices['3'].hubitatLabel, 'Display Label');
  assert.equal(result.devices['3'].hubitatName, '');
});


test('live Hubitat refresh uses the configured devicesList URL', async () => {
  const { config } = await import('../src/config.js');
  const { refreshHubitatInventory } = await import('../src/hubitat-inventory.js');
  const { hubitatInventoryStore } = await import('../src/hubitat-inventory-store.js');
  const originalFetch = globalThis.fetch;
  const originalCached = await hubitatInventoryStore.get();
  let requestedUrl = null;
  globalThis.fetch = async (url) => {
    requestedUrl = url;
    return { ok: true, status: 200, json: async () => ({ devices: [{ data: { id: 987654, name: 'Refresh test', type: 'Test Driver' } }] }) };
  };
  try {
    const result = await refreshHubitatInventory();
    assert.equal(requestedUrl, config.hubitatDevicesUrl);
    assert.equal(result.deviceCount, 1);
    assert.equal(result.devices['987654'].hubitatDeviceId, '987654');
  } finally {
    globalThis.fetch = originalFetch;
    if (originalCached) await hubitatInventoryStore.save(originalCached);
  }
});
