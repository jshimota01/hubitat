import { mkdir, readFile, writeFile, rename } from 'node:fs/promises';
import { dirname, join } from 'node:path';
import { config } from './config.js';
import { getParentRegistration } from './console-data-store.js';
import { sendParentLog } from './parent-log-bridge.js';
import { refreshAmazonVoiceHistory } from './amazon-voice-history.js';
import { log } from './logger.js';

const STORE_FILE = join(dirname(config.amazonDataFile), 'voice-activity-history.json');
const MAX_RECORDS = 50000;
let pendingPushes = [];
let flushTimer = null;
let flushRunning = false;
let flushAgain = false;
let storeQueue = Promise.resolve();

async function readStore() {
  try {
    const value = JSON.parse(await readFile(STORE_FILE, 'utf8'));
    return Array.isArray(value?.records) ? value : { schemaVersion: 1, records: [] };
  } catch (error) {
    if (error.code === 'ENOENT') return { schemaVersion: 1, records: [] };
    throw error;
  }
}

async function writeStore(value) {
  await mkdir(dirname(STORE_FILE), { recursive: true });
  const temp = `${STORE_FILE}.${process.pid}.tmp`;
  await writeFile(temp, JSON.stringify(value, null, 2), { mode: 0o600 });
  await rename(temp, STORE_FILE);
}

function itemOf(record, type) {
  return (Array.isArray(record?.voiceHistoryRecordItems) ? record.voiceHistoryRecordItems : [])
    .find(item => item?.recordItemType === type);
}

function textOf(item) {
  const value = item?.transcriptText ?? item?.agentVisualName ?? '';
  return String(value).replace(/[\r\n\t]+/g, ' ').trim();
}

function truncate(value, limit = 200) {
  const text = String(value || '').replace(/[\r\n\t]+/g, ' ').trim();
  return text.length > limit ? `${text.slice(0, limit - 1).trimEnd()}…` : text;
}

async function appendResolved(record) {
  const transcriptItem = itemOf(record, 'CUSTOMER_TRANSCRIPT');
  const transcript = textOf(transcriptItem);
  const utteranceId = transcriptItem?.utteranceId || itemOf(record, 'ALEXA_RESPONSE')?.utteranceId;
  if (!transcript || !utteranceId) return { inserted: false, updatedResponse: false, reason: 'not_a_resolved_customer_transcript' };
  const responseItem = itemOf(record, 'ALEXA_RESPONSE');
  const response = textOf(responseItem);
  const serialFromKey = String(record?.recordKey || '').split('#').pop();
  const serial = String(record?.deviceSerialNumber || record?.device?.deviceSerialNumber || serialFromKey || '');
  const event = {
    utteranceId: String(utteranceId),
    recordKey: record?.recordKey || null,
    timestamp: Number(transcriptItem?.timestamp || record?.timestamp || Date.now()),
    echoName: String(record?.device?.deviceName || record?.deviceName || 'Unknown Echo'),
    deviceSerialNumber: serial || null,
    transcript,
    response: response || null,
    domain: String(record?.domain || ''),
    intent: String(record?.intent || ''),
    skillName: String(record?.skillName || ''),
    utteranceType: String(record?.utteranceType || '')
  };
  const task = storeQueue.then(async () => {
    const store = await readStore();
    const existing = store.records.find(item => item.utteranceId === event.utteranceId);
    if (existing) {
      const responseArrived = !existing.response && Boolean(event.response);
      if (responseArrived) {
        existing.response = event.response;
        store.updatedAt = new Date().toISOString();
        await writeStore(store);
      }
      return { inserted: false, updatedResponse: responseArrived, event: existing };
    }
    store.records.push(event);
    store.records = store.records.slice(-MAX_RECORDS);
    store.updatedAt = new Date().toISOString();
    await writeStore(store);
    return { inserted: true, updatedResponse: false, event };
  });
  storeQueue = task.catch(() => {});
  return task;
}

async function publishResolved(event, settings, { heard = true, response = true } = {}) {
  if (settings.voiceActivityNormalEnabled === true) {
    if (heard) {
      const delivery = await sendParentLog(`${event.echoName} heard: "${truncate(event.transcript)}"`, 'info', 'voice_activity');
      if (!delivery.delivered) log('warn', 'Voice activity heard event was not delivered to Hubitat', { reason: delivery.reason || 'unknown' });
    }
    if (response && event.response) {
      const delivery = await sendParentLog(`${event.echoName} responded: "${truncate(event.response)}"`, 'info', 'voice_activity');
      if (!delivery.delivered) log('warn', 'Voice activity response event was not delivered to Hubitat', { reason: delivery.reason || 'unknown' });
    }
  }
  if (settings.voiceActivityVerboseEnabled === true) {
    await sendParentLog(`Voice activity detail: Echo=${event.echoName}; serial=${event.deviceSerialNumber || 'unknown'}; intent=${event.intent || 'unknown'}; domain=${event.domain || 'unknown'}; utteranceId=${event.utteranceId}; timestamp=${new Date(event.timestamp).toISOString()}; transcript=${truncate(event.transcript, 1000)}; response=${truncate(event.response || '(not supplied)', 1000)}.`, 'debug', 'voice_activity');
  }
}

export async function processVoiceHistoryRecords(records, settings = {}) {
  const resolved = (Array.isArray(records) ? records : [])
    .filter(record => record?.utteranceType !== 'DEVICE_ARBITRATION' && itemOf(record, 'CUSTOMER_TRANSCRIPT'))
    .sort((a, b) => Number(a.timestamp || 0) - Number(b.timestamp || 0));
  let newlyStoredCount = 0;
  let responseUpdates = 0;
  for (const record of resolved) {
    const saved = await appendResolved(record);
    if (saved.inserted) { newlyStoredCount++; await publishResolved(saved.event, settings); }
    else if (saved.updatedResponse) { responseUpdates++; await publishResolved(saved.event, settings, { heard: false, response: true }); }
  }
  return { resolvedCount: resolved.length, newlyStoredCount, responseUpdates };
}

// alexa-remote2 emits the matched customer-history record as activity.data.
// Process that resolved record directly instead of discarding it after diagnostics.
export async function handleResolvedAmazonActivity(activity = {}) {
  const record = activity?.data;
  if (!record || typeof record !== 'object') {
    return { resolvedCount: 0, newlyStoredCount: 0, responseUpdates: 0, ignored: true };
  }
  const registration = await getParentRegistration();
  const result = await processVoiceHistoryRecords([record], registration || {});
  if (result.newlyStoredCount || result.responseUpdates) {
    log('info', 'Amazon resolved voice activity processed', result);
  }
  return result;
}

async function flushPushes() {
  if (flushRunning) { flushAgain = true; return; }
  flushRunning = true;
  try {
    do {
      flushAgain = false;
      const pushes = pendingPushes.splice(0);
      if (!pushes.length) continue;
      const registration = await getParentRegistration();
      // Voice history is always collected and retained. Parent preferences only
      // decide which resolved events are forwarded to Hubitat.
      const result = await refreshAmazonVoiceHistory();
      const records = Array.isArray(result.records) ? result.records : [];
      const processing = await processVoiceHistoryRecords(records, registration || {});
      log('info', 'Amazon push-triggered voice history processed', {
        pushCount: pushes.length,
        historyRecordCount: records.length,
        ...processing,
        normalForwardingEnabled: registration?.voiceActivityNormalEnabled === true,
        verboseForwardingEnabled: registration?.voiceActivityVerboseEnabled === true
      });
      if (registration?.voiceActivityVerboseEnabled === true) {
        for (const push of pushes) {
          await sendParentLog(`Amazon arbitration/push: serial=${push.deviceSerialNumber || 'unknown'}; deviceType=${push.deviceType || 'unknown'}; entryId=${push.entryId || 'unknown'}; timestamp=${push.timestamp || 'unknown'}.`, 'debug', 'voice_activity');
        }
      }
    } while (flushAgain || pendingPushes.length);
  } catch (error) {
    log('warn', 'Amazon push-triggered voice history processing failed', { message: String(error?.message || error).slice(0, 400) });
  } finally {
    flushRunning = false;
    if (pendingPushes.length) scheduleFlush();
  }
}

function scheduleFlush() {
  if (flushTimer) clearTimeout(flushTimer);
  flushTimer = setTimeout(() => {
    flushTimer = null;
    flushPushes().catch(error => log('warn', 'Voice activity flush failed', { message: String(error?.message || error) }));
  }, 1500);
  flushTimer.unref?.();
}

export function handleAmazonPushActivity(payload = {}) {
  const doppler = payload?.dopplerId || {};
  pendingPushes.push({
    deviceSerialNumber: String(doppler.deviceSerialNumber || payload?.deviceSerialNumber || ''),
    deviceType: String(doppler.deviceType || ''),
    entryId: String(payload?.key?.entryId || ''),
    timestamp: payload?.timestamp || null
  });
  scheduleFlush();
}

export async function getVoiceActivityHistory({ limit = 100 } = {}) {
  const store = await readStore();
  const safeLimit = Math.max(1, Math.min(1000, Number(limit) || 100));
  return { schemaVersion: 1, updatedAt: store.updatedAt || null, count: store.records.length, records: store.records.slice(-safeLimit).reverse() };
}
