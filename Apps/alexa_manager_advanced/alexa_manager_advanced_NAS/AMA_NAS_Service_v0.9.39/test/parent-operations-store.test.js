import test from 'node:test';
import assert from 'node:assert/strict';
import { mkdtemp, rm } from 'node:fs/promises';
import { tmpdir } from 'node:os';
import { join } from 'node:path';

const dir = await mkdtemp(join(tmpdir(), 'ama-parent-operations-'));
process.env.DATA_DIR = dir;
const { parentOperationsStore } = await import('../src/parent-operations-store.js');

test('Parent operational records persist on NAS and remain separated by purpose', async () => {
  await parentOperationsStore.saveManagementRecord('636', { approvedForAmazon: true, amazonName: 'Guest Bedroom Temp/Humidity' });
  await parentOperationsStore.addVoiceTest({ deviceName: 'Office Echo', result: 'success' });
  await parentOperationsStore.addExposureEvent('device.exposed', { deviceId: '636' });
  const stored = await parentOperationsStore.get();
  assert.equal(stored.managementRecords['636'].approvedForAmazon, true);
  assert.equal(stored.voiceTests.length, 1);
  assert.equal(stored.exposureEvents.length, 1);
  assert.equal(stored.monitoringEvents.length, 0);
});

test('legacy import merges missing records without overwriting newer NAS records', async () => {
  await parentOperationsStore.saveManagementRecord('636', { approvedForAmazon: true, updatedAt: '2026-12-02T10:00:00.000Z' });
  const result = await parentOperationsStore.importLegacy({
    managementRecords: {
      '636': { approvedForAmazon: false, updatedAt: '2026-12-01T10:00:00.000Z' },
      '581': { approvedForAmazon: true, updatedAt: '2026-12-01T10:00:00.000Z' }
    },
    voiceTests: [{ id: 'legacy-voice-1' }],
    exposureEvents: [{ name: 'legacy.exposure', at: 123 }],
    monitoringEvents: [{ name: 'legacy.monitor', at: 123 }]
  });
  const stored = await parentOperationsStore.get();
  assert.equal(result.imported, true);
  assert.equal(stored.managementRecords['636'].approvedForAmazon, true);
  assert.equal(stored.managementRecords['581'].approvedForAmazon, true);
  assert.equal(stored.voiceTests.length, 2);
  assert.equal(stored.exposureEvents.length, 2);
  assert.equal(stored.monitoringEvents.length, 1);
});

test('legacy import is idempotent', async () => {
  const payload = { voiceTests: [{ id: 'same-test' }] };
  await parentOperationsStore.importLegacy(payload);
  await parentOperationsStore.importLegacy(payload);
  const stored = await parentOperationsStore.get();
  assert.equal(stored.voiceTests.filter(item => item.id === 'same-test').length, 1);
});


test('concurrent mutations are serialized without losing or corrupting monitoring events', async () => {
  const before = (await parentOperationsStore.get()).monitoringEvents.length;
  const count = 80;
  await Promise.all(Array.from({ length: count }, (_, index) =>
    parentOperationsStore.addMonitoringEvent(`concurrent.event.${index}`, { sequence: index })
  ));

  const stored = await parentOperationsStore.get();
  const added = stored.monitoringEvents.slice(-count);
  assert.equal(added.length, count);
  assert.equal(new Set(added.map(item => item.payload.sequence)).size, count);
  assert.deepEqual(new Set(added.map(item => item.name)),
    new Set(Array.from({ length: count }, (_, index) => `concurrent.event.${index}`)));
  assert.equal(stored.monitoringEvents.length, Math.min(500, before + count));
});

test('concurrent mixed mutations preserve each operational history and management record', async () => {
  await Promise.all([
    ...Array.from({ length: 12 }, (_, index) =>
      parentOperationsStore.saveManagementRecord(`parallel-${index}`, { approvedForAmazon: true })
    ),
    ...Array.from({ length: 12 }, (_, index) =>
      parentOperationsStore.addVoiceTest({ id: `parallel-voice-${index}` })
    ),
    ...Array.from({ length: 12 }, (_, index) =>
      parentOperationsStore.addExposureEvent(`parallel.exposure.${index}`, { sequence: index })
    ),
    ...Array.from({ length: 12 }, (_, index) =>
      parentOperationsStore.addMonitoringEvent(`parallel.monitor.${index}`, { sequence: index })
    )
  ]);

  const stored = await parentOperationsStore.get();
  for (let index = 0; index < 12; index++) {
    assert.equal(stored.managementRecords[`parallel-${index}`].approvedForAmazon, true);
    assert.ok(stored.voiceTests.some(item => item.id === `parallel-voice-${index}`));
    assert.ok(stored.exposureEvents.some(item => item.name === `parallel.exposure.${index}`));
    assert.ok(stored.monitoringEvents.some(item => item.name === `parallel.monitor.${index}`));
  }
  assert.doesNotThrow(() => JSON.parse(JSON.stringify(stored)));
});

test.after(async () => { await rm(dir, { recursive: true, force: true }); });

test('legacy candidate metadata is retained separately from refreshed Hubitat inventory', async () => {
  await parentOperationsStore.importLegacy({ candidateMetadata: {
    '581': { amazonName: 'Guest Bedroom Motion', approvedForAmazon: true, namingReviewStatus: 'PASSED' }
  } });
  const stored = await parentOperationsStore.get();
  assert.equal(stored.candidateMetadata['581'].amazonName, 'Guest Bedroom Motion');
  assert.equal(stored.candidateMetadata['581'].approvedForAmazon, true);
});

test('monitoring events persist on NAS with bounded history', async () => {
  await parentOperationsStore.addMonitoringEvent('parent.initialized', { parentVersion: '0.7.38' });
  const stored = await parentOperationsStore.get();
  assert.equal(stored.monitoringEvents.at(-1).name, 'parent.initialized');
  assert.equal(stored.monitoringEvents.at(-1).payload.parentVersion, '0.7.38');
});
