import { mkdir, readFile, writeFile, rename } from 'node:fs/promises';
import { dirname } from 'node:path';
import { config } from './config.js';

export async function readAmazonInventory() {
  try { const value = JSON.parse(await readFile(config.amazonInventoryFile, 'utf8')); return { retrievedAt: value.retrievedAt || null, devices: Array.isArray(value.devices) ? value.devices : [] }; }
  catch (error) { if (error.code === 'ENOENT') return { retrievedAt: null, devices: [] }; throw error; }
}
export async function writeAmazonInventory(retrievedAt, devices) {
  await mkdir(dirname(config.amazonInventoryFile), { recursive: true });
  const temp = `${config.amazonInventoryFile}.${process.pid}.tmp`;
  const document = { schemaVersion: 1, inventory: 'amazon-household', source: 'alexa-remote2:getSmarthomeDevicesV2', retrievedAt, recordCount: devices.length, devices };
  await writeFile(temp, JSON.stringify(document, null, 2), { mode: 0o600 });
  await rename(temp, config.amazonInventoryFile);
  return document;
}
