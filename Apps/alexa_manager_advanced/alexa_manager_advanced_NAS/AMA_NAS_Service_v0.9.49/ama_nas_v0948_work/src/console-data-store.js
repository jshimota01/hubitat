import { readFile, writeFile, mkdir, rename } from 'node:fs/promises';
import { dirname } from 'node:path';
import { config } from './config.js';

async function readJson(path, fallback) {
  try { return JSON.parse(await readFile(path, 'utf8')); }
  catch (error) { if (error.code === 'ENOENT') return fallback; throw error; }
}
async function writeJsonAtomic(path, value) {
  await mkdir(dirname(path), { recursive: true });
  const temp = `${path}.${process.pid}.tmp`;
  await writeFile(temp, JSON.stringify(value, null, 2), { mode: 0o600 });
  await rename(temp, path);
}
function validHubitatUrl(value) {
  let url;
  try { url = new URL(value); } catch { return false; }
  if (url.protocol !== 'http:' || url.username || url.password || url.hash) return false;
  const host = url.hostname.toLowerCase();
  // Hubitat LAN DNS used by this installation, or RFC1918 IPv4 addresses.
  if (host === 'hubitat.e-wiz.world') return true;
  const m = host.match(/^(\d{1,3})\.(\d{1,3})\.(\d{1,3})\.(\d{1,3})$/);
  if (!m) return false;
  const [a,b,c,d] = m.slice(1).map(Number);
  return [a,b,c,d].every(n => n >= 0 && n <= 255) &&
    (a === 10 || (a === 172 && b >= 16 && b <= 31) || (a === 192 && b === 168));
}
export function validateRegistration(body) {
  if (!body || typeof body !== 'object' || Array.isArray(body)) throw new TypeError('registration_body_required');
  const snapshotUrl = String(body.snapshotUrl || '');
  const scanUrl = String(body.scanUrl || '');
  const commandUrl = String(body.commandUrl || '');
  const registryRefreshUrl = String(body.registryRefreshUrl || '');
  const discoveryUrl = body.discoveryUrl == null || body.discoveryUrl === '' ? '' : String(body.discoveryUrl);
  const logUrl = body.logUrl == null || body.logUrl === '' ? '' : String(body.logUrl);
  const voiceActivityNormalEnabled = body.voiceActivityNormalEnabled === true;
  const voiceActivityVerboseEnabled = body.voiceActivityVerboseEnabled === true;
  const required = [['snapshotUrl', snapshotUrl, '/console/snapshot'], ['scanUrl', scanUrl, '/console/scan'],
    ['commandUrl', commandUrl, '/command'], ['registryRefreshUrl', registryRefreshUrl, '/console/registry/refresh']];
  for (const [name, value, path] of required) {
    if (!validHubitatUrl(value)) throw new TypeError(`invalid_${name}`);
    const u = new URL(value);
    if (!u.pathname.endsWith(path) || !u.searchParams.has('access_token')) throw new TypeError(`invalid_${name}`);
  }
  if (logUrl) {
    if (!validHubitatUrl(logUrl)) throw new TypeError('invalid_logUrl');
    const u = new URL(logUrl);
    if (!u.pathname.endsWith('/console/log') || !u.searchParams.has('access_token')) throw new TypeError('invalid_logUrl');
  }
  if (discoveryUrl) {
    if (!validHubitatUrl(discoveryUrl)) throw new TypeError('invalid_discoveryUrl');
    const u = new URL(discoveryUrl);
    if (!u.pathname.endsWith('/console/discovery') || !u.searchParams.has('access_token')) throw new TypeError('invalid_discoveryUrl');
  }
  return {
    snapshotUrl, scanUrl, commandUrl, registryRefreshUrl, ...(discoveryUrl ? { discoveryUrl } : {}), ...(logUrl ? { logUrl } : {}),
    voiceActivityNormalEnabled, voiceActivityVerboseEnabled,
    registeredAt: String(body.registeredAt || new Date().toISOString()),
    parentVersion: String(body.parentVersion || 'unknown').slice(0, 32)
  };
}

export async function getParentRegistration() {
  return readJson(config.consoleParentFile, null);
}
export async function saveParentRegistration(registration) {
  const safe = validateRegistration(registration);
  await writeJsonAtomic(config.consoleParentFile, safe);
  return { registered: true, registeredAt: safe.registeredAt, parentVersion: safe.parentVersion };
}
export async function getCachedSnapshot() {
  return readJson(config.consoleSnapshotFile, null);
}
export async function saveSnapshot(snapshot) {
  await writeJsonAtomic(config.consoleSnapshotFile, snapshot);
  return snapshot;
}
export async function appendConsoleActivity(event) {
  const current = await readJson(config.consoleActivityFile, []);
  const list = Array.isArray(current) ? current : [];
  list.unshift({ ...event, recordedAt: new Date().toISOString() });
  await writeJsonAtomic(config.consoleActivityFile, list.slice(0, 200));
}
export async function getConsoleActivity() {
  return readJson(config.consoleActivityFile, []);
}


// Persistent operational verification timestamps survive NAS service restarts.
export async function getIntegrationHealth() {
  return readJson(config.integrationHealthFile, { hubitat: {}, influx: {} });
}
export async function saveIntegrationTest(name, result) {
  if (!['hubitat', 'influx'].includes(name)) throw new TypeError('invalid_integration_test_name');
  const current = await getIntegrationHealth();
  const next = { ...current, [name]: { ...(current[name] || {}), ...result } };
  await writeJsonAtomic(config.integrationHealthFile, next);
  return next[name];
}
