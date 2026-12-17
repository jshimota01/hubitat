import { getAmazonRemote, amazonStatus } from './amazon-auth.js';
import { readAmazonGroups, writeAmazonGroups } from './amazon-groups-store.js';
let groups = { retrievedAt: null, count: 0, groups: { applianceGroups: [] } };
export async function loadAmazonGroups() { groups = await readAmazonGroups(); return getAmazonGroups(); }
export function getAmazonGroups() { return groups; }
export async function refreshAmazonGroups() {
  const remote = getAmazonRemote();
  if (!remote || !amazonStatus().authenticated) throw new Error('Amazon account is not authenticated. Complete Amazon login first.');
  if (typeof remote.getSmarthomeGroups !== 'function') throw new Error('Installed alexa-remote2 does not provide getSmarthomeGroups().');
  const result = await new Promise((resolve, reject) => remote.getSmarthomeGroups((error, value) => error ? reject(error) : resolve(value)));
  const applianceGroups = Array.isArray(result?.applianceGroups) ? result.applianceGroups : [];
  groups = await writeAmazonGroups(applianceGroups);
  return getAmazonGroups();
}
