import test from 'node:test';
import assert from 'node:assert/strict';
import { mkdtemp, readFile, rm } from 'node:fs/promises';
import { tmpdir } from 'node:os';
import { join } from 'node:path';

const dataDir = await mkdtemp(join(tmpdir(), 'ama-console-settings-'));
process.env.DATA_DIR = dataDir;
const { consoleSettingsStore } = await import('../src/console-settings-store.js');

 test('Console settings persist as one NAS-owned document and merge partial updates', async () => {
  const first = await consoleSettingsStore.patch({
    'ama.hubitatDeviceExclusions.v1': { excludeEchoDevices: true, excludeTileDevices: false },
    'ama.deviceManagement.stage1Capabilities.v1': ['Switch', 'ContactSensor']
  });
  assert.equal(first.schemaVersion, 1);
  assert.equal(first.settings['ama.hubitatDeviceExclusions.v1'].excludeTileDevices, false);

  await consoleSettingsStore.patch({
    'ama.selectionRequirements.v1': {
      schemaVersion: 5, categories: ['switches', 'contact'], includeVirtual: false,
      includeUnclassified: true, includeGroups: true, includeAlexaNamed: false, includeModeSwitches: true
    },
    'amaConsole.stageCompletion.v1': { discovery: '2026-11-26T10:00:00.000Z' }
  });
  const reloaded = await consoleSettingsStore.get();
  assert.equal(reloaded.settings['ama.hubitatDeviceExclusions.v1'].excludeEchoDevices, true);
  assert.deepEqual(reloaded.settings['ama.deviceManagement.stage1Capabilities.v1'], ['Switch', 'ContactSensor']);
  assert.deepEqual(reloaded.settings['ama.selectionRequirements.v1'].categories, ['switches', 'contact']);
  assert.equal(reloaded.settings['amaConsole.stageCompletion.v1'].discovery, '2026-11-26T10:00:00.000Z');
  const persisted = JSON.parse(await readFile(join(dataDir, 'console-settings.json'), 'utf8'));
  assert.equal(persisted.schemaVersion, 1);
  assert.ok(persisted.updatedAt);
});

test('Console settings reject unsupported keys and malformed values', async () => {
  await assert.rejects(() => consoleSettingsStore.patch({ 'untrusted.key': { enabled: true } }), /unsupported_console_setting/);
  await assert.rejects(() => consoleSettingsStore.patch({
    'ama.hubitatDeviceExclusions.v1': { excludeEchoDevices: 'yes', excludeTileDevices: true }
  }), /invalid_hubitat_exclusions_excludeEchoDevices/);
});

test('Console settings null removes an override and restores defaults', async () => {
  await consoleSettingsStore.patch({ 'ama.deviceManagement.stage1Capabilities.v1': ['Switch'] });
  const result = await consoleSettingsStore.patch({ 'ama.deviceManagement.stage1Capabilities.v1': null });
  assert.equal(Object.hasOwn(result.settings, 'ama.deviceManagement.stage1Capabilities.v1'), false);
});

test.after(async () => { await rm(dataDir, { recursive: true, force: true }); });
