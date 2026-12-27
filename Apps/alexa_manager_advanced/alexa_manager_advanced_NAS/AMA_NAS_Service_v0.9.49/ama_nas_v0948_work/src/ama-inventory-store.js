import { mkdir, readFile, writeFile, rename } from 'node:fs/promises';
import { dirname } from 'node:path';
import { config } from './config.js';

const file = config.amaInventoryFile;
let queue = Promise.resolve();

async function readFileJson(path) {
  try { return JSON.parse(await readFile(path, 'utf8')); }
  catch (error) { if (error.code === 'ENOENT') return null; throw error; }
}
async function readRecords() {
  const current = await readFileJson(file);
  if (current) return Array.isArray(current.records) ? current.records : [];
  // One-time migration from the former generic devices.json registry.
  const legacy = await readFileJson(config.amaInventoryLegacyFile);
  return Array.isArray(legacy?.devices) ? legacy.devices : [];
}
async function writeRecords(records) {
  await mkdir(dirname(file), { recursive: true });
  const temp = `${file}.${process.pid}.tmp`;
  const document = { schemaVersion: 1, inventory: 'ama-managed', updatedAt: new Date().toISOString(), recordCount: records.length, records };
  await writeFile(temp, JSON.stringify(document, null, 2), { mode: 0o600 });
  await rename(temp, file);
  return document;
}
async function mutate(fn) {
  const operation = queue.then(async () => {
    const records = await readRecords();
    const result = await fn(records);
    await writeRecords(records);
    return result;
  });
  queue = operation.catch(() => {});
  return operation;
}

export const amaInventoryStore = {
  async list() { return readRecords(); },
  async get(endpointId) { return (await readRecords()).find(record => record.endpointId === endpointId) || null; },
  async insert(record) { return mutate(records => { if (records.some(item => item.endpointId === record.endpointId)) throw new Error('endpointId already exists'); records.push(record); return record; }); },
  async upsert(record) { return mutate(records => { const index = records.findIndex(item => item.endpointId === record.endpointId); if (index < 0) records.push(record); else records[index] = { ...records[index], ...record }; return records.find(item => item.endpointId === record.endpointId); }); },
  async update(endpointId, changes) { return mutate(records => { const record = records.find(item => item.endpointId === endpointId); if (!record) return null; Object.assign(record, changes); return record; }); },
  async remove(endpointId) { return mutate(records => { const index = records.findIndex(item => item.endpointId === endpointId); if (index < 0) return false; records.splice(index, 1); return true; }); },
  async recordDiscoveryResponse(endpointIds = []) { const ids = new Set((Array.isArray(endpointIds) ? endpointIds : []).filter(id => typeof id === 'string')); const observedAt = new Date().toISOString(); return mutate(records => { let recorded = 0; for (const record of records) { if (!ids.has(record.endpointId)) continue; record.lastAlexaDiscoveryAt = observedAt; record.alexaDiscoveryResponseCount = (Number(record.alexaDiscoveryResponseCount) || 0) + 1; recorded += 1; } return { observedAt, endpointCount: ids.size, recordedEndpointCount: recorded }; }); }
};
