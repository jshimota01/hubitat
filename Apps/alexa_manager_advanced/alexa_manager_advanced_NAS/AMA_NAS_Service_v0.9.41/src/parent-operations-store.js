import { readFile, writeFile, mkdir, rename, rm } from 'node:fs/promises';
import { randomUUID } from 'node:crypto';
import { dirname } from 'node:path';
import { config } from './config.js';

const LIMITS = Object.freeze({ voiceTests: 200, exposureEvents: 250, monitoringEvents: 500 });

// All read-modify-write operations for this document must be serialized. Without
// this queue, concurrent Hubitat events can read the same snapshot and race while
// writing the same temporary filename, corrupting or losing persisted records.
let mutationQueue = Promise.resolve();
function serializeMutation(operation) {
  const result = mutationQueue.then(operation);
  // Keep the queue usable after a failed operation while still returning the
  // original rejection to the caller that initiated it.
  mutationQueue = result.catch(() => {});
  return result;
}
async function read() {
  try {
    const value = JSON.parse(await readFile(config.parentOperationsFile, 'utf8'));
    return value && typeof value === 'object' && !Array.isArray(value)
      ? { schemaVersion: 1, managementRecords: {}, candidateMetadata: {}, voiceTests: [], exposureEvents: [], monitoringEvents: [], ...value }
      : { schemaVersion: 1, managementRecords: {}, candidateMetadata: {}, voiceTests: [], exposureEvents: [], monitoringEvents: [] };
  } catch (error) {
    if (error.code === 'ENOENT') return { schemaVersion: 1, managementRecords: {}, candidateMetadata: {}, voiceTests: [], exposureEvents: [], monitoringEvents: [] };
    throw error;
  }
}
async function write(value) {
  await mkdir(dirname(config.parentOperationsFile), { recursive: true });
  // A unique temp path prevents independent writers/processes from sharing a
  // partially-written staging file. The mutation queue protects this process'
  // complete read-modify-write sequence; rename keeps readers on old-or-new JSON.
  const temp = `${config.parentOperationsFile}.${process.pid}.${randomUUID()}.tmp`;
  try {
    await writeFile(temp, JSON.stringify(value, null, 2), { flag: 'wx', mode: 0o600 });
    await rename(temp, config.parentOperationsFile);
  } catch (error) {
    await rm(temp, { force: true }).catch(() => {});
    throw error;
  }
}
function cleanRecord(value) {
  if (!value || typeof value !== 'object' || Array.isArray(value)) throw new TypeError('operation_record_must_be_object');
  return structuredClone(value);
}
export const parentOperationsStore = {
  async get() { return read(); },
  async getStatus() {
    const current = await read();
    return { managementRecordCount: Object.keys(current.managementRecords).length, candidateMetadataCount: Object.keys(current.candidateMetadata || {}).length, voiceTestCount: current.voiceTests.length,
      exposureEventCount: current.exposureEvents.length, monitoringEventCount: current.monitoringEvents.length,
      lastExposureEventAt: current.exposureEvents.at(-1)?.at || null, lastMonitoringEventAt: current.monitoringEvents.at(-1)?.at || null };
  },
  async saveManagementRecord(deviceId, record) {
    const id = String(deviceId || '').trim();
    if (!id) throw new TypeError('device_id_required');
    return serializeMutation(async () => {
      const current = await read();
      current.managementRecords[id] = { ...cleanRecord(record), updatedAt: new Date().toISOString() };
      await write(current);
      return current.managementRecords[id];
    });
  },
  async addVoiceTest(record) {
    return serializeMutation(async () => {
      const current = await read();
      current.voiceTests.push({ ...cleanRecord(record), recordedAt: new Date().toISOString() });
      current.voiceTests = current.voiceTests.slice(-LIMITS.voiceTests);
      await write(current);
      return current.voiceTests.at(-1);
    });
  },
  async addMonitoringEvent(name, payload = {}) {
    return serializeMutation(async () => {
      const current = await read();
      current.monitoringEvents.push({ name: String(name || 'parent.event'), payload: cleanRecord(payload), at: new Date().toISOString() });
      current.monitoringEvents = current.monitoringEvents.slice(-LIMITS.monitoringEvents);
      await write(current);
      return current.monitoringEvents.at(-1);
    });
  },
  async addExposureEvent(name, payload = {}) {
    return serializeMutation(async () => {
      const current = await read();
      current.exposureEvents.push({ name: String(name || 'exposure.event'), payload: cleanRecord(payload), at: new Date().toISOString() });
      current.exposureEvents = current.exposureEvents.slice(-LIMITS.exposureEvents);
      await write(current);
      return current.exposureEvents.at(-1);
    });
  },
  async importLegacy(payload = {}) {
    return serializeMutation(async () => {
      const current = await read();
      let imported = false;
      const legacyCandidateMetadata = payload.candidateMetadata && typeof payload.candidateMetadata === 'object' && !Array.isArray(payload.candidateMetadata) ? payload.candidateMetadata : {};
      current.candidateMetadata = { ...(current.candidateMetadata || {}) };
      for (const [id, record] of Object.entries(legacyCandidateMetadata)) {
        if (!current.candidateMetadata[id]) { current.candidateMetadata[id] = structuredClone(record); imported = true; }
      }
      const legacyRecords = payload.managementRecords && typeof payload.managementRecords === 'object' && !Array.isArray(payload.managementRecords) ? payload.managementRecords : {};
      for (const [id, record] of Object.entries(legacyRecords)) {
        const existing = current.managementRecords[id];
        const legacyTime = Date.parse(record?.updatedAt || record?.recordedAt || 0) || 0;
        const existingTime = Date.parse(existing?.updatedAt || existing?.recordedAt || 0) || 0;
        if (!existing || legacyTime > existingTime) { current.managementRecords[id] = structuredClone(record); imported = true; }
      }
      const mergeHistory = (target, incoming, limit) => {
        const known = new Set(target.map(item => JSON.stringify(item)));
        for (const item of incoming) {
          const key = JSON.stringify(item);
          if (!known.has(key)) { target.push(structuredClone(item)); known.add(key); imported = true; }
        }
        return target.slice(-limit);
      };
      if (Array.isArray(payload.voiceTests)) current.voiceTests = mergeHistory(current.voiceTests, payload.voiceTests, LIMITS.voiceTests);
      if (Array.isArray(payload.exposureEvents)) current.exposureEvents = mergeHistory(current.exposureEvents, payload.exposureEvents, LIMITS.exposureEvents);
      if (Array.isArray(payload.monitoringEvents)) current.monitoringEvents = mergeHistory(current.monitoringEvents, payload.monitoringEvents, LIMITS.monitoringEvents);
      if (imported) await write(current);
      return { imported, managementRecordCount: Object.keys(current.managementRecords).length, candidateMetadataCount: Object.keys(current.candidateMetadata || {}).length, voiceTestCount: current.voiceTests.length, exposureEventCount: current.exposureEvents.length, monitoringEventCount: current.monitoringEvents.length };
    });
  }
};
