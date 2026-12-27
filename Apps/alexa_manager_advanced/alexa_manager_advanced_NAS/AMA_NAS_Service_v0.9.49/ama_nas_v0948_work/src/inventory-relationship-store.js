import { mkdir, readFile, writeFile, rename } from 'node:fs/promises';
import { dirname } from 'node:path';
import { config } from './config.js';

export async function getInventoryRelationships() {
  try {
    const value = JSON.parse(await readFile(config.inventoryRelationshipsFile, 'utf8'));
    return Array.isArray(value.relationships) ? value.relationships : [];
  } catch (error) { if (error.code === 'ENOENT') return []; throw error; }
}
export async function saveInventoryRelationships(relationships) {
  if (!Array.isArray(relationships)) throw new TypeError('relationships must be an array');
  await mkdir(dirname(config.inventoryRelationshipsFile), { recursive: true });
  const temp = `${config.inventoryRelationshipsFile}.${process.pid}.tmp`;
  const document = { schemaVersion: 1, inventory: 'cross-domain-relationships', updatedAt: new Date().toISOString(), recordCount: relationships.length, relationships };
  await writeFile(temp, JSON.stringify(document, null, 2), { mode: 0o600 });
  await rename(temp, config.inventoryRelationshipsFile);
  return document;
}
