
import { config } from '../src/config.js';

const BASE_URL = 'http://192.168.1.23:4100/api/v1/devices';
const apply = process.argv.includes('--apply');
const requestedIds = process.argv.slice(2).filter(
  arg => !arg.startsWith('--')
);

const apiKey = config.apiKey || process.env.AMA_API_KEY || process.env.API_KEY;

if (!apiKey) {
  console.error('ERROR: AMA API key not found.');
  process.exit(1);
}

async function api(url, options = {}) {
  const response = await fetch(url, {
    ...options,
    headers: {
      Authorization: `Bearer ${apiKey}`,
      Accept: 'application/json',
      ...options.headers
    }
  });

  if (!response.ok) {
    throw new Error(`HTTP ${response.status}: ${await response.text()}`);
  }

  if (response.status === 204) return null;
  return response.json();
}

try {
  const result = await api(BASE_URL);
  const devices = Array.isArray(result) ? result : result.devices;

  if (!Array.isArray(devices)) {
    throw new Error('Unexpected device registry response.');
  }

  const disabled = devices.filter(device =>
    String(device.backend || '').toLowerCase() === 'hubitat' &&
    device.enabled === false
  );

  console.log(`NAS registry: ${devices.length} total endpoints`);
  console.log(`Disabled Hubitat endpoints: ${disabled.length}\n`);

  for (const device of disabled) {
    console.log('----------------------------------------');
    console.log(JSON.stringify(device, null, 2));
  }

  if (!apply) {
    console.log('\nREAD ONLY. No records changed.');
    console.log('Review the endpoint IDs before cleanup.');
    process.exit(0);
  }

  if (!requestedIds.length) {
    throw new Error(
      'Specify the exact endpoint IDs to remove after --apply.'
    );
  }

  let removed = 0;

  for (const id of requestedIds) {
    const device = disabled.find(
      item => String(item.endpointId) === id
    );

    if (!device) {
      console.log(`SKIPPED: ${id} is not a disabled Hubitat endpoint.`);
      continue;
    }

    await api(`${BASE_URL}/${encodeURIComponent(id)}`, {
      method: 'DELETE'
    });

    removed++;
    console.log(`REMOVED: ${device.friendlyName || id} (${id})`);
  }

  console.log(`\nCleanup finished. Removed ${removed} endpoint(s).`);

} catch (error) {
  console.error(`ERROR: ${error.message}`);
  process.exit(1);
}
