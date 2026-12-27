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



test('joins Hubitat capability declarations to the complete device tree by device ID', () => {
  const result = normalizeHubitatDeviceList({ devices: [
    { data: { id: 10, name: 'Contact', type: 'Contact Driver' } },
    { data: { id: 11, name: 'Switch', type: 'Switch Driver' } }
  ] }, '2026-12-01T12:00:00.000Z', [
    { id: 10, capabilities: ['ContactSensor', 'Battery', 'ContactSensor'] },
    { id: 11, capabilities: ['Switch'] }
  ]);
  assert.deepEqual(result.devices['10'].capabilities, ['ContactSensor', 'Battery']);
  assert.deepEqual(result.devices['11'].capabilities, ['Switch']);
  assert.equal(result.capabilityDeviceCount, 2);
  assert.equal(result.capabilitiesRetrievedAt, result.retrievedAt);
});

test('rejects malformed capability-list responses instead of marking the inventory fresh', () => {
  assert.throws(() => normalizeHubitatDeviceList({ devices: [{ data: { id: 1, name: 'Device' } }] }, undefined, { unexpected: true }), /capability response did not contain a device array/);
});

test('rejects an empty capability-list response instead of marking the inventory fresh', () => {
  assert.throws(() => normalizeHubitatDeviceList({ devices: [{ data: { id: 1, name: 'Device' } }] }, undefined, []), /capability-list response contained no device records/);
});

test('live Hubitat refresh uses the configured devicesList URL', async () => {
  const { config } = await import('../src/config.js');
  const { refreshHubitatInventory } = await import('../src/hubitat-inventory.js');
  const { hubitatInventoryStore } = await import('../src/hubitat-inventory-store.js');
  const originalFetch = globalThis.fetch;
  const originalCached = await hubitatInventoryStore.get();
  const requestedUrls = [];
  globalThis.fetch = async (url) => {
    requestedUrls.push(url);
    if (url === config.hubitatDevicesUrl) return { ok: true, status: 200, json: async () => ({ devices: [{ data: { id: 987654, name: 'Refresh test', type: 'Test Driver' } }] }) };
    if (url === config.hubitatCapabilitiesUrl) return { ok: true, status: 200, json: async () => [{ id: 987654, capabilities: ['ContactSensor', 'Battery'] }] };
    throw new Error(`Unexpected Hubitat URL: ${url}`);
  };
  try {
    const result = await refreshHubitatInventory();
    assert.deepEqual(requestedUrls.sort(), [config.hubitatDevicesUrl, config.hubitatCapabilitiesUrl].sort());
    assert.equal(new URL(config.hubitatCapabilitiesUrl).pathname, '/device/listWithCapabilities/json');
    assert.equal(result.deviceCount, 1);
    assert.equal(result.devices['987654'].hubitatDeviceId, '987654');
    assert.deepEqual(result.devices['987654'].capabilities, ['ContactSensor', 'Battery']);
  } finally {
    globalThis.fetch = originalFetch;
    if (originalCached) await hubitatInventoryStore.save(originalCached);
  }
});
