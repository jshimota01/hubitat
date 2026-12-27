import test from 'node:test';
import assert from 'node:assert/strict';
import { getInventoryRelationships, saveInventoryRelationships } from '../src/inventory-relationship-store.js';

test('relationship store returns a list', async () => { const rows = await getInventoryRelationships(); assert.ok(Array.isArray(rows)); });

test('relationship store persists explicit source IDs', async () => {
 const before = await getInventoryRelationships();
 const marker = { relationshipId:'test-explicit-relationship', hubitatDeviceId:'hubitat-test-id', amazonEntityId:'amazon-test-entity', amaEndpointId:null, createdAt:'2026-01-01T00:00:00.000Z', updatedAt:'2026-01-01T00:00:00.000Z' };
 try { await saveInventoryRelationships([...before.filter(x=>x.relationshipId!==marker.relationshipId),marker]); const after=await getInventoryRelationships(); assert.ok(after.some(x=>x.relationshipId===marker.relationshipId)); } finally { await saveInventoryRelationships(before); }
});
