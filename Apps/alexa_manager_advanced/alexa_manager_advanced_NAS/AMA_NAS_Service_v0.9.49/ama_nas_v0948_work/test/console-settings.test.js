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
      schemaVersion: 7, categories: ['switches', 'contact'], includeVirtual: false,
      includeUnclassified: true, includeGroups: false, includeTiles: false, includeEchosSpeak: false
    },
    'amaConsole.stageCompletion.v1': { discovery: '2026-11-26T10:00:00.000Z' },
    'amaConsole.deviceCompatibilityReviews.v1': {
      '105': { fingerprint: '{\"primary\":\"Contact Sensor\",\"capabilities\":[\"ContactSensor\"]}', primaryReviewed: true, updatedAt: '2026-11-27T05:00:00.000Z' }
    }
  });
  const reloaded = await consoleSettingsStore.get();
  assert.equal(reloaded.settings['ama.hubitatDeviceExclusions.v1'].excludeEchoDevices, true);
  assert.deepEqual(reloaded.settings['ama.deviceManagement.stage1Capabilities.v1'], ['Switch', 'ContactSensor']);
  assert.deepEqual(reloaded.settings['ama.selectionRequirements.v1'].categories, ['switches', 'contact']);
  assert.deepEqual(reloaded.settings['ama.selectionRequirements.v1'], {
    schemaVersion: 7, categories: ['switches', 'contact'], includeVirtual: false,
    includeUnclassified: true, includeGroups: false, includeTiles: false, includeEchosSpeak: false
  });
  assert.equal(reloaded.settings['amaConsole.stageCompletion.v1'].discovery, '2026-11-26T10:00:00.000Z');
  assert.equal(reloaded.settings['amaConsole.deviceCompatibilityReviews.v1']['105'].primaryReviewed, true);
  const persisted = JSON.parse(await readFile(join(dataDir, 'console-settings.json'), 'utf8'));
  assert.equal(persisted.schemaVersion, 1);
  assert.ok(persisted.updatedAt);
});

test('Console settings reject unsupported keys and malformed values', async () => {
  await assert.rejects(() => consoleSettingsStore.patch({ 'untrusted.key': { enabled: true } }), /unsupported_console_setting/);
  await assert.rejects(() => consoleSettingsStore.patch({
    'ama.hubitatDeviceExclusions.v1': { excludeEchoDevices: 'yes', excludeTileDevices: true }
  }), /invalid_hubitat_exclusions_excludeEchoDevices/);
  await assert.rejects(() => consoleSettingsStore.patch({
    'amaConsole.deviceCompatibilityReviews.v1': { '105': { primaryReviewed: 'yes' } }
  }), /invalid_device_compatibility_review_primaryReviewed/);
});


test('Alexa Device Names persist on the NAS as per-device exposure settings', async () => {
  const saved = await consoleSettingsStore.patch({
    'amaConsole.deviceExposureNames.v1': { '105': 'Front Door Contact', '208': 'Hallway Motion Sensor' }
  });
  assert.deepEqual(saved.settings['amaConsole.deviceExposureNames.v1'], {
    '105': 'Front Door Contact', '208': 'Hallway Motion Sensor'
  });
  const reloaded = await consoleSettingsStore.get();
  assert.equal(reloaded.settings['amaConsole.deviceExposureNames.v1']['105'], 'Front Door Contact');
  await assert.rejects(() => consoleSettingsStore.patch({
    'amaConsole.deviceExposureNames.v1': { '105': '   ' }
  }), /invalid_alexa_device_name/);
  await assert.rejects(() => consoleSettingsStore.patch({
    'amaConsole.deviceExposureNames.v1': { '105': 'A'.repeat(129) }
  }), /invalid_alexa_device_name/);
  const removed = await consoleSettingsStore.patch({ 'amaConsole.deviceExposureNames.v1': null });
  assert.equal(Object.hasOwn(removed.settings, 'amaConsole.deviceExposureNames.v1'), false);
});



test('Per-device Alexa exposure function selections persist on the NAS', async () => {
  const saved = await consoleSettingsStore.patch({
    'amaConsole.deviceExposureCapabilities.v1': { '39': ['switch', 'brightness'], '40': ['switch'] }
  });
  assert.deepEqual(saved.settings['amaConsole.deviceExposureCapabilities.v1'], {
    '39': ['switch', 'brightness'], '40': ['switch']
  });
  const reloaded = await consoleSettingsStore.get();
  assert.deepEqual(reloaded.settings['amaConsole.deviceExposureCapabilities.v1']['39'], ['switch', 'brightness']);
  await assert.rejects(() => consoleSettingsStore.patch({
    'amaConsole.deviceExposureCapabilities.v1': { '39': ['switch', 'madeUpCapability'] }
  }), /unsupported_device_exposure_capability/);
  await assert.rejects(() => consoleSettingsStore.patch({
    'amaConsole.deviceExposureCapabilities.v1': { '39': 'brightness' }
  }), /invalid_device_exposure_capabilities/);
});

test('Hubitat room overrides persist independently by device ID', async () => {
  const saved = await consoleSettingsStore.patch({
    'amaConsole.deviceRooms.v1': { '105': 'Master Bedroom', '208': 'Kitchen' }
  });
  assert.deepEqual(saved.settings['amaConsole.deviceRooms.v1'], { '105': 'Master Bedroom', '208': 'Kitchen' });
  const reloaded = await consoleSettingsStore.get();
  assert.equal(reloaded.settings['amaConsole.deviceRooms.v1']['105'], 'Master Bedroom');
  await assert.rejects(() => consoleSettingsStore.patch({
    'amaConsole.deviceRooms.v1': { '105': '   ' }
  }), /invalid_room_name/);
  await assert.rejects(() => consoleSettingsStore.patch({
    'amaConsole.deviceRooms.v1': { '105': 'R'.repeat(129) }
  }), /invalid_room_name/);
});

test('Console settings null removes an override and restores defaults', async () => {
  await consoleSettingsStore.patch({ 'ama.deviceManagement.stage1Capabilities.v1': ['Switch'] });
  const result = await consoleSettingsStore.patch({ 'ama.deviceManagement.stage1Capabilities.v1': null });
  assert.equal(Object.hasOwn(result.settings, 'ama.deviceManagement.stage1Capabilities.v1'), false);
});


test('Alexa capability milestones persist Done timestamps and support reopening', async () => {
  const completedAt = '2026-11-30T18:00:00.000Z';
  const saved = await consoleSettingsStore.patch({
    'amaConsole.alexaCapabilityMilestones.v1': {
      contactSensor: { adapter: { done: true, completedAt }, changeReport: { done: false } }
    }
  });
  assert.equal(saved.settings['amaConsole.alexaCapabilityMilestones.v1'].contactSensor.adapter.completedAt, completedAt);
  const reopened = await consoleSettingsStore.patch({
    'amaConsole.alexaCapabilityMilestones.v1': {
      contactSensor: { adapter: { done: false } }
    }
  });
  assert.deepEqual(reopened.settings['amaConsole.alexaCapabilityMilestones.v1'].contactSensor.adapter, { done: false });
  await assert.rejects(() => consoleSettingsStore.patch({
    'amaConsole.alexaCapabilityMilestones.v1': { contactSensor: { adapter: { done: true } } }
  }), /invalid_capability_milestone_completed_at/);
});

test.after(async () => { await rm(dataDir, { recursive: true, force: true }); });


test('Step 4A approval selections persist as explicit per-device approvals', async () => {
  const saved = await consoleSettingsStore.patch({
    'amaConsole.approvedExposureDevices.v1': { '105': true, '270': false, '271': true }
  });
  assert.deepEqual(saved.settings['amaConsole.approvedExposureDevices.v1'], { '105': true, '271': true });
  const reloaded = await consoleSettingsStore.get();
  assert.deepEqual(reloaded.settings['amaConsole.approvedExposureDevices.v1'], { '105': true, '271': true });
  await assert.rejects(() => consoleSettingsStore.patch({
    'amaConsole.approvedExposureDevices.v1': { '105': 'yes' }
  }), /invalid_approved_exposure_device/);
});


test('Discovery prefix exclusions persist as user-authored rules and preserve trailing prefix spaces', async () => {
  const rules = [
    { id: 'prefix-wol-test', prefix: 'WOL - ', description: 'Wake On Lan devices created by User App', enabled: true },
    { id: 'prefix-zma-test', prefix: 'ZMA - ', description: 'Zone Manager devices', enabled: true }
  ];
  const saved = await consoleSettingsStore.patch({ 'ama.discoveryPrefixExclusionRules.v1': rules });
  assert.deepEqual(saved.settings['ama.discoveryPrefixExclusionRules.v1'], rules);
  const reloaded = await consoleSettingsStore.get();
  assert.deepEqual(reloaded.settings['ama.discoveryPrefixExclusionRules.v1'], rules);
  await assert.rejects(() => consoleSettingsStore.patch({
    'ama.discoveryPrefixExclusionRules.v1': [{ id: 'bad', prefix: '   ', description: '', enabled: true }]
  }), /invalid_discovery_prefix/);
  await assert.rejects(() => consoleSettingsStore.patch({
    'ama.discoveryPrefixExclusionRules.v1': [{ id: 'bad', prefix: 'WOL - ', description: '', enabled: 'yes' }]
  }), /invalid_discovery_prefix_enabled/);
});


test('Platform Readiness filters persist and validate both independent controls', async () => {
  const filters = { applyAmaManaged: true, applyAlreadyInAlexa: false };
  const saved = await consoleSettingsStore.patch({
    'ama.platformReadinessFilters.v1': filters
  });
  assert.deepEqual(saved.settings['ama.platformReadinessFilters.v1'], filters);
  const reloaded = await consoleSettingsStore.get();
  assert.deepEqual(reloaded.settings['ama.platformReadinessFilters.v1'], filters);
  await assert.rejects(() => consoleSettingsStore.patch({
    'ama.platformReadinessFilters.v1': { applyAmaManaged: true }
  }), /invalid_platform_readiness_filters_applyAlreadyInAlexa/);
  await assert.rejects(() => consoleSettingsStore.patch({
    'ama.platformReadinessFilters.v1': { applyAmaManaged: 'yes', applyAlreadyInAlexa: false }
  }), /invalid_platform_readiness_filters_applyAmaManaged/);
});
