// Cross-domain reconciliation belongs to the NAS. Identity joins must use
// explicit IDs only; mutable names and unverified Amazon fields are never keys.
import { amaInventory } from './ama-inventory.js';
import { getInventoryRelationships } from './inventory-relationship-store.js';

export async function getInventoryReconciliationInputs() {
  const [amaEndpoints, relationships] = await Promise.all([amaInventory.list(), getInventoryRelationships()]);
  return { amaEndpointCount: amaEndpoints.length, relationships, amaEndpoints };
}
