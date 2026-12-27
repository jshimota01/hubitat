import test from 'node:test';
import assert from 'node:assert/strict';
import { mkdtemp, rm } from 'node:fs/promises';
import { tmpdir } from 'node:os';
import { join } from 'node:path';

test('integration test evidence is persisted and merged by integration', async () => {
  const directory = await mkdtemp(join(tmpdir(), 'ama-integration-health-'));
  process.env.DATA_DIR = directory;
  try {
    const { getIntegrationHealth, saveIntegrationTest } = await import('../src/console-store.js');
    assert.deepEqual(await getIntegrationHealth(), { hubitat: {}, influx: {} });
    await saveIntegrationTest('hubitat', { lastTestAt: '2026-11-19T18:00:00.000Z', lastTestStatus: 'SUCCESS' });
    await saveIntegrationTest('influx', { lastVerifiedAt: '2026-11-19T18:01:00.000Z', lastVerifiedStatus: 'SUCCESS', lastSuccessfulWriteAt: '2026-11-19T18:01:00.000Z' });
    await saveIntegrationTest('influx', { lastVerifiedAt: '2026-11-19T18:02:00.000Z', lastVerifiedStatus: 'FAILED' });
    const state = await getIntegrationHealth();
    assert.equal(state.hubitat.lastTestStatus, 'SUCCESS');
    assert.equal(state.influx.lastVerifiedStatus, 'FAILED');
    assert.equal(state.influx.lastSuccessfulWriteAt, '2026-11-19T18:01:00.000Z');
    await assert.rejects(() => saveIntegrationTest('unknown', {}), /invalid_integration_test_name/);
  } finally {
    await rm(directory, { recursive: true, force: true });
  }
});
