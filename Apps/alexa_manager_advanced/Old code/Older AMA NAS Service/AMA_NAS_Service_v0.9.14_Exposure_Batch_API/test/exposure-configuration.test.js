import test, { after } from 'node:test';
import assert from 'node:assert/strict';
import { mkdtemp, rm } from 'node:fs/promises';
import { tmpdir } from 'node:os';
import { join } from 'node:path';

const dataDir = await mkdtemp(join(tmpdir(), 'ama-exposure-config-'));
process.env.DATA_DIR = dataDir;
const { amaInventory } = await import('../src/ama-inventory.js');

after(async () => { await rm(dataDir, { recursive: true, force: true }); });

test('Hubitat AMA endpoint retains the complete approved Exposure Batch configuration', async () => {
  const exposureConfiguration = {
    classification: 'Detectors', primaryDeviceType: 'Contact Sensor',
    hubitat: { name: 'Front Door Contact', label: 'Front Door', driverType: 'Third Reality Contact Sensor' },
    identity: { alexaDeviceName: 'Front Door Contact', namingFindings: [], voiceFindings: [] },
    room: { name: 'Entryway', source: 'Hubitat' }, alexaGroup: { id: 'group-1', name: 'Entryway' },
    preparation: { readiness: 'READY', reasons: [], limitations: [], supportedCapabilities: ['contact'] },
    approval: { approved: true, decision: 'PASS' }
  };
  const saved = await amaInventory.registerHubitat({
    endpointId: 'hubitat-105', hubitatDeviceId: '105', friendlyName: 'Front Door Contact',
    capabilities: ['contact'], commandUrl: 'http://192.168.1.36/apps/api/1017/command',
    exposureConfiguration
  });
  assert.equal(saved.backend, 'hubitat');
  assert.equal(saved.friendlyName, 'Front Door Contact');
  assert.deepEqual(saved.exposureConfiguration, exposureConfiguration);
  const reloaded = await amaInventory.get('hubitat-105');
  assert.deepEqual(reloaded.exposureConfiguration.alexaGroup, { id: 'group-1', name: 'Entryway' });
});
