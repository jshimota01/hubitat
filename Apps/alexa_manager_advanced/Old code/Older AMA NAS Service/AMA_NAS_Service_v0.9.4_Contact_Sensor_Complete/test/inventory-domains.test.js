import test, { after } from 'node:test';
import assert from 'node:assert/strict';
import { mkdtemp, readFile, rm, writeFile } from 'node:fs/promises';
import { tmpdir } from 'node:os';
import { join } from 'node:path';

const dir = await mkdtemp(join(tmpdir(), 'ama-inventory-domains-'));
process.env.DATA_DIR = dir;
const { amaInventory } = await import('../src/ama-inventory.js');
const { getInventoryRelationships, saveInventoryRelationships } = await import('../src/inventory-relationship-store.js');
const { hubitatInventoryStore } = await import('../src/hubitat-inventory-store.js');

after(async () => { await rm(dir, { recursive: true, force: true }); });

test('legacy devices.json is read as a migration source and new writes use ama-inventory.json', async () => {
  await writeFile(join(dir, 'devices.json'), JSON.stringify({ devices: [{ endpointId: 'legacy-1', friendlyName: 'Legacy' }] }));
  const records = await amaInventory.list();
  assert.ok(records.some(record => record.endpointId === 'legacy-1'));
});

test('AMA managed inventory persists to a named, versioned JSON document', async () => {
  const record = await amaInventory.create({ endpointId: 'ama-test-1', friendlyName: 'Test Endpoint' });
  assert.equal(record.endpointId, 'ama-test-1');
  const file = JSON.parse(await readFile(join(dir, 'ama-inventory.json'), 'utf8'));
  assert.equal(file.inventory, 'ama-managed');
  assert.equal(file.schemaVersion, 1);
  assert.ok(file.records.some(item => item.endpointId === 'ama-test-1'));
});

test('Hubitat inventory store writes an explicitly named source inventory', async () => {
  await hubitatInventoryStore.save({ source: 'test', retrievedAt: '2026-11-21T00:00:00.000Z', deviceCount: 1, devices: { '123': { hubitatDeviceId: '123' } } });
  const file = JSON.parse(await readFile(join(dir, 'hubitat-inventory.json'), 'utf8'));
  assert.equal(file.inventory, 'hubitat-source');
  assert.equal(file.devices['123'].hubitatDeviceId, '123');
});

test('relationship store starts empty and persists only explicit relationship records', async () => {
  assert.deepEqual(await getInventoryRelationships(), []);
  await saveInventoryRelationships([{ hubitatDeviceId: '123', amaEndpointId: 'ama-uuid-example', amazonNativeId: null }]);
  const saved = JSON.parse(await readFile(join(dir, 'inventory-relationships.json'), 'utf8'));
  assert.equal(saved.inventory, 'cross-domain-relationships');
  assert.equal(saved.relationships[0].amazonNativeId, null);
});
