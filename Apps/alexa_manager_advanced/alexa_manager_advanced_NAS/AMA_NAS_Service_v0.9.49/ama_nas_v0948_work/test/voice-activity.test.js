import test from 'node:test';
import assert from 'node:assert/strict';
import { mkdtemp, readFile, rm } from 'node:fs/promises';
import { tmpdir } from 'node:os';
import { join } from 'node:path';

const dataDir = await mkdtemp(join(tmpdir(), 'ama-voice-activity-'));
process.env.DATA_DIR = dataDir;
const { processVoiceHistoryRecords, handleResolvedAmazonActivity, getVoiceActivityHistory } = await import('../src/voice-activity.js');

test('stores only the winning Echo transcript and deduplicates arbitration fan-out', async () => {
  const utteranceId = 'test-utterance-1';
  const arbitration = serial => ({
    recordKey: `customer#1000#device#${serial}`, utteranceType: 'DEVICE_ARBITRATION',
    device: { deviceName: `Echo ${serial}` }, voiceHistoryRecordItems: [{ recordItemType: 'ASR_REPLACEMENT_TEXT', transcriptText: '' }]
  });
  const winner = {
    recordKey: 'customer#1000#device#SERIAL-WINNER', timestamp: 1000, utteranceType: 'GENERAL',
    device: { deviceName: 'Office Echo Right' }, domain: 'HomeAutomation', intent: 'TurnOnApplianceIntent',
    voiceHistoryRecordItems: [
      { recordItemType: 'CUSTOMER_TRANSCRIPT', utteranceId, timestamp: 1000, transcriptText: 'alexa turn on the kitchen' },
      { recordItemType: 'ALEXA_RESPONSE', utteranceId, timestamp: 1010, transcriptText: 'Okay, turning on the kitchen.' }
    ]
  };
  const first = await processVoiceHistoryRecords([arbitration('A'), arbitration('B'), arbitration('C'), winner], {});
  const second = await processVoiceHistoryRecords([arbitration('A'), arbitration('B'), arbitration('C'), winner], {});
  assert.equal(first.resolvedCount, 1);
  assert.equal(first.newlyStoredCount, 1);
  assert.equal(second.newlyStoredCount, 0);
  const history = await getVoiceActivityHistory({ limit: 10 });
  assert.equal(history.count, 1);
  assert.equal(history.records[0].echoName, 'Office Echo Right');
  assert.equal(history.records[0].transcript, 'alexa turn on the kitchen');
  assert.equal(history.records[0].response, 'Okay, turning on the kitchen.');
  assert.equal(history.records[0].deviceSerialNumber, 'SERIAL-WINNER');
});

test('fills in a response if Amazon delivers it after the transcript', async () => {
  const utteranceId = 'test-utterance-late-response';
  const heard = {
    recordKey: 'customer#2000#device#SERIAL-LATE', timestamp: 2000, utteranceType: 'GENERAL',
    device: { deviceName: 'Kitchen Echo' },
    voiceHistoryRecordItems: [{ recordItemType: 'CUSTOMER_TRANSCRIPT', utteranceId, timestamp: 2000, transcriptText: 'what time is it' }]
  };
  const response = {
    ...heard,
    voiceHistoryRecordItems: [
      ...heard.voiceHistoryRecordItems,
      { recordItemType: 'ALEXA_RESPONSE', utteranceId, timestamp: 2010, transcriptText: 'It is now 2:13 PM.' }
    ]
  };
  await processVoiceHistoryRecords([heard], {});
  const updated = await processVoiceHistoryRecords([response], {});
  assert.equal(updated.newlyStoredCount, 0);
  assert.equal(updated.responseUpdates, 1);
  const history = await getVoiceActivityHistory({ limit: 10 });
  const record = history.records.find(item => item.utteranceId === utteranceId);
  assert.equal(record.response, 'It is now 2:13 PM.');
});

test.after(async () => rm(dataDir, { recursive: true, force: true }));

const { validateRegistration } = await import('../src/console-data-store.js');

test('Parent registration carries the independent voice activity switches', () => {
  const base = {
    snapshotUrl: 'http://192.168.1.36/apps/api/1026/console/snapshot?access_token=x',
    scanUrl: 'http://192.168.1.36/apps/api/1026/console/scan?access_token=x',
    commandUrl: 'http://192.168.1.36/apps/api/1026/command?access_token=x',
    registryRefreshUrl: 'http://192.168.1.36/apps/api/1026/console/registry/refresh?access_token=x',
    logUrl: 'http://192.168.1.36/apps/api/1026/console/log?access_token=x',
    voiceActivityNormalEnabled: true, voiceActivityVerboseEnabled: false
  };
  const result = validateRegistration(base);
  assert.equal(result.voiceActivityNormalEnabled, true);
  assert.equal(result.voiceActivityVerboseEnabled, false);
});


test('processes the resolved alexa-remote2 activity.data record', async () => {
  const utteranceId = 'test-resolved-ws-device-activity';
  const record = {
    recordKey: 'customer#3000#device#SERIAL-RESOLVED', timestamp: 3000, utteranceType: 'GENERAL',
    device: { deviceName: 'Office Echo Left' },
    voiceHistoryRecordItems: [
      { recordItemType: 'CUSTOMER_TRANSCRIPT', utteranceId, timestamp: 3000, transcriptText: 'turn on the office light' },
      { recordItemType: 'ALEXA_RESPONSE', utteranceId, timestamp: 3010, transcriptText: 'Okay.' }
    ]
  };
  const result = await handleResolvedAmazonActivity({ data: record, creationTimestamp: 3000 });
  assert.equal(result.resolvedCount, 1);
  assert.equal(result.newlyStoredCount, 1);
  const history = await getVoiceActivityHistory({ limit: 10 });
  const saved = history.records.find(item => item.utteranceId === utteranceId);
  assert.equal(saved.echoName, 'Office Echo Left');
  assert.equal(saved.transcript, 'turn on the office light');
  assert.equal(saved.response, 'Okay.');
});
