import { mkdir, readFile, writeFile, rename } from 'node:fs/promises';
import { dirname } from 'node:path';
import { config } from './config.js';

export async function readAmazonGroups() {
  try {
    const value = JSON.parse(await readFile(config.amazonGroupsFile, 'utf8'));
    const applianceGroups = Array.isArray(value?.groups?.applianceGroups) ? value.groups.applianceGroups : [];
    return { retrievedAt: value.retrievedAt || null, count: applianceGroups.length, groups: { applianceGroups } };
  } catch (error) { if (error.code === 'ENOENT') return { retrievedAt: null, count: 0, groups: { applianceGroups: [] } }; throw error; }
}
export async function writeAmazonGroups(applianceGroups) {
  await mkdir(dirname(config.amazonGroupsFile), { recursive: true });
  const document = { schemaVersion: 1, source: 'alexa-remote2:getSmarthomeGroups', retrievedAt: new Date().toISOString(), count: applianceGroups.length, groups: { applianceGroups } };
  const temp = `${config.amazonGroupsFile}.${process.pid}.tmp`;
  await writeFile(temp, JSON.stringify(document, null, 2), { mode: 0o600 });
  await rename(temp, config.amazonGroupsFile);
  return document;
}
