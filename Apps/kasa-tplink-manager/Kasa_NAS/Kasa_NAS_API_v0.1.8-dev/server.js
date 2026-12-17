'use strict';

const http = require('node:http');
const fs = require('node:fs');
const path = require('node:path');
const crypto = require('node:crypto');
const dgram = require('node:dgram');
const { spawn } = require('node:child_process');

const ROOT = __dirname;
const DATA_DIR = path.join(ROOT, 'data');
const STATE_FILE = path.join(DATA_DIR, 'state.json');
const HOST = process.env.HOST || '127.0.0.1';
const PORT = Number(process.env.PORT || 4180);
const ADMIN_TOKEN = process.env.KASA_CONSOLE_ADMIN_TOKEN || '';
const CONSOLE_ORIGIN = process.env.CONSOLE_ORIGIN || 'http://mykasa';
const DEFAULT_CONFIG = {
  lanSubnet: process.env.LAN_SUBNET || '192.168.1',
  lowIp: Number(process.env.LOW_IP || 41),
  highIp: Number(process.env.HIGH_IP || 56),
  pingTimeoutSeconds: Number(process.env.PING_TIMEOUT_SECONDS || 1),
  klapTimeoutMs: Number(process.env.KLAP_TIMEOUT_MS || 1500)
};

if (!ADMIN_TOKEN || ADMIN_TOKEN === 'REPLACE_WITH_A_LONG_RANDOM_SECRET') {
  console.error('FATAL: Set KASA_CONSOLE_ADMIN_TOKEN in the environment before starting.');
  process.exit(1);
}
if (!Number.isInteger(PORT) || PORT < 1 || PORT > 65535) throw new Error('Invalid PORT');
fs.mkdirSync(DATA_DIR, { recursive: true });

const sessions = new Map();
const clients = new Set();
let scanRunning = false;
let state = loadState();

function loadState() {
  try {
    const saved = JSON.parse(fs.readFileSync(STATE_FILE, 'utf8'));
    return {
      config: { ...DEFAULT_CONFIG, ...(saved.config || {}) },
      inventory: Array.isArray(saved.inventory) ? saved.inventory : [],
      expectedInventory: Array.isArray(saved.expectedInventory) ? saved.expectedInventory : [],
      discovery: (() => {
        const d = saved.discovery || { status: 'IDLE', phase: 'Not started', progress: '', startedAt: null, completedAt: null, summary: null, error: null };
        // A process restart cannot resume an in-memory scan. Mark it interrupted,
        // but retain the last completed inventory and summary for the Console.
        if (d.status === 'RUNNING' || d.status === 'SCANNING') {
          return { ...d, status: 'ERROR', phase: 'Interrupted by service restart',
            error: 'Discovery was interrupted when the NAS service restarted. Previous completed inventory is retained.',
            completedAt: null, percent: 0 };
        }
        return d;
      })(),
      events: Array.isArray(saved.events) ? saved.events.slice(-200) : [],
      hubitat: saved.hubitat || { status: 'NOT CONFIGURED', message: 'Hubitat Parent management API has not been connected.' },
      hubitatConfig: saved.hubitatConfig || { baseUrl: '', accessToken: '' },
      hubitatInventory: Array.isArray(saved.hubitatInventory) ? saved.hubitatInventory : [],
      installations: Array.isArray(saved.installations) ? saved.installations : []
    };
  } catch {
    return {
      config: DEFAULT_CONFIG,
      inventory: [],
      expectedInventory: loadBaseline(),
      discovery: { status: 'IDLE', phase: 'Not started', progress: '', startedAt: null, completedAt: null, summary: null, error: null },
      events: [],
      hubitat: { status: 'NOT CONFIGURED', message: 'Hubitat Parent management API has not been connected.' },
      hubitatConfig: { baseUrl: '', accessToken: '' }, hubitatInventory: [], installations: []
    };
  }
}

function loadBaseline() {
  const file = path.join(ROOT, 'config', 'inventory-baseline-v3.csv');
  if (!fs.existsSync(file)) return [];
  const lines = fs.readFileSync(file, 'utf8').replace(/^\uFEFF/, '').split(/\r?\n/).filter(Boolean);
  if (lines.length < 2) return [];
  const headers = parseCsvLine(lines[0]);
  return lines.slice(1).map(line => {
    const cells = parseCsvLine(line);
    const row = Object.fromEntries(headers.map((h, i) => [h, cells[i] || '']));
    return {
      expectedName: row['Device Name'], hostname: row.Hostname,
      modelExpected: row['Model Label'], expectedIp: row['New IP'] || row['IP Address'],
      previousIp: row['IP Address'], mac: normalizeMac(row.MAC),
      assignedProtocol: row['Assigned Protocol'], capabilityClass: row['Capability Class'],
      firmware: row.Firmware, hardwareVersion: row['app hardware version value'],
      appFirmware: row['app firmware value'], assignmentConfidence: row['Assignment Confidence'],
      notes: row['Basis / Notes']
    };
  }).filter(x => x.mac || x.expectedIp);
}

function parseCsvLine(line) {
  const out = []; let value = ''; let quoted = false;
  for (let i = 0; i < line.length; i++) {
    const c = line[i];
    if (c === '"' && quoted && line[i + 1] === '"') { value += '"'; i++; }
    else if (c === '"') quoted = !quoted;
    else if (c === ',' && !quoted) { out.push(value); value = ''; }
    else value += c;
  }
  out.push(value); return out;
}

function persist() {
  const tmp = `${STATE_FILE}.tmp`;
  fs.writeFileSync(tmp, JSON.stringify(state, null, 2), { mode: 0o600 });
  fs.renameSync(tmp, STATE_FILE);
}
function addEvent(level, message, details = {}) {
  const event = { id: crypto.randomUUID(), at: new Date().toISOString(), level, message, details };
  state.events.push(event); state.events = state.events.slice(-200); persist(); broadcast({ type: 'event', event });
  // Keep Docker logs quiet except for the small set of discovery lifecycle events.
  if (/^Discovery (started|completed|failed)|^ICMP sweep complete|^Kasa device identified|^Responding device not identified as Kasa/.test(message)) {
    console.log(`[${event.at}] ${String(level).toUpperCase()} ${message} ${JSON.stringify(details)}`);
  }
}
function snapshot() {
  return {
    version: '0.1.8-dev', config: state.config,
    discovery: state.discovery, inventory: state.inventory,
    inventoryCount: state.inventory.length,
    lastSuccessfulDiscoveryAt: state.discovery?.status === 'COMPLETE'
      ? (state.discovery.completedAt || null)
      : (state.discovery.lastSuccessfulCompletedAt || null),
    expectedInventory: state.expectedInventory,
    hubitat: state.hubitat, hubitatConfig: { baseUrl: state.hubitatConfig.baseUrl || '', configured: Boolean(state.hubitatConfig.accessToken) },
    hubitatInventory: state.hubitatInventory || [], installations: state.installations || [], events: state.events.slice(-60),
    scanRunning
  };
}
function broadcast(payload) {
  const frame = `data: ${JSON.stringify(payload)}\n\n`;
  for (const res of clients) { try { res.write(frame); } catch { clients.delete(res); } }
}
function validSubnet(s) { return /^\d{1,3}\.\d{1,3}\.\d{1,3}$/.test(s) && s.split('.').every(n => Number(n) <= 255); }
function validateConfig(c) {
  if (!validSubnet(c.lanSubnet)) throw new Error('LAN subnet must be three valid IPv4 octets, e.g. 192.168.1');
  if (!Number.isInteger(c.lowIp) || !Number.isInteger(c.highIp) || c.lowIp < 1 || c.highIp > 254 || c.lowIp > c.highIp || c.highIp - c.lowIp > 253) throw new Error('Invalid inclusive host range');
  if (!Number.isInteger(c.pingTimeoutSeconds) || c.pingTimeoutSeconds < 1 || c.pingTimeoutSeconds > 5) throw new Error('Ping timeout must be 1–5 seconds');
  if (!Number.isInteger(c.klapTimeoutMs) || c.klapTimeoutMs < 500 || c.klapTimeoutMs > 10000) throw new Error('KLAP timeout must be 500–10000 ms');
}
function normalizeMac(value) { return String(value || '').replace(/[^a-fA-F0-9]/g, '').toUpperCase(); }
function ipFor(host) { return `${state.config.lanSubnet}.${host}`; }
function isoNow() { return new Date().toISOString(); }

function pingOnce(ip) {
  return new Promise(resolve => {
    const args = process.platform === 'win32' ? ['-n', '1', '-w', String(state.config.pingTimeoutSeconds * 1000), ip] : ['-c', '1', '-W', String(state.config.pingTimeoutSeconds), ip];
    let settled = false;
    const finish = result => { if (!settled) { settled = true; resolve(result); } };
    const child = spawn('ping', args, { stdio: 'ignore' });
    const timer = setTimeout(() => { child.kill('SIGKILL'); finish(false); }, (state.config.pingTimeoutSeconds + 2) * 1000);
    child.on('error', () => { clearTimeout(timer); finish(false); });
    child.on('close', code => { clearTimeout(timer); finish(code === 0); });
  });
}

// KLAP discovery packet copied from the established v0.4.7 manager implementation.
// It is discovery-only: it does not authenticate, send commands, or alter a device.
const KLAP_DISCOVERY_HEX = '0200000101e51100095c11706d6f58577b22706172616d73223a7b227273615f6b6579223a222d2d2d2d2d424547494e205055424c4943204b45592d2d2d2d2d5c6e4d494942496a414e42676b71686b6947397730424151454641414f43415138414d49494243674b43415145416d684655445279687367797073467936576c4d385c6e54646154397a61586133586a3042712f4d6f484971696d586e2b736b4e48584d525a6550564134627532416257386d79744a5033445073665173795679536e355c6e6f425841674d303149674d4f46736350316258367679784d523871614b33746e466361665a4653684d79536e31752f564f2f47474f795436507459716f384e315c6e44714d77373563334b5a4952387a4c71516f744657747239543337536e50754a7051555a7055376679574b676377716e7338785a657a78734e6a6465534171765c6e3167574e75436a5356686d437931564d49514942576d616a37414c47544971596a5442376d645348562f2b614a32564467424c6d7770344c7131664c4f6a466f5c6e33737241683144744a6b537376376a624f584d51695666453873764b6877586177717661546b5658382f7a4f44592b2f64684f5374694a4e6c466556636c35585c6e4a514944415141425c6e2d2d2d2d2d454e44205055424c4943204b45592d2d2d2d2d5c6e227d7d';

function klapProbe(ip, timeoutMs) {
  return new Promise(resolve => {
    const socket = dgram.createSocket('udp4');
    let settled = false;
    const finish = result => { if (!settled) { settled = true; clearTimeout(timer); try { socket.close(); } catch {} resolve(result); } };
    const timer = setTimeout(() => finish(null), timeoutMs);
    socket.once('error', () => finish(null));
    socket.once('message', (msg, rinfo) => {
      try {
        if (msg.length <= 16) return finish(null);
        const jsonText = msg.subarray(16).toString('utf8').replace(/\0+$/g, '');
        const packet = JSON.parse(jsonText);
        const result = packet.result || {};
        const scheme = result.mgt_encrypt_schm || {};
        const mac = normalizeMac(result.mac || result.device_id || '');
        const model = result.device_model || result.model || 'Unknown model';
        if (!mac || !scheme.encrypt_type) return finish(null);
        finish({ ip: rinfo.address, responsePort: rinfo.port, model, alias: result.nickname || result.alias || model,
          mac, deviceType: result.device_type || '', encryptType: String(scheme.encrypt_type).toLowerCase(),
          httpPort: Number(scheme.http_port || 0), supportsHttps: Boolean(scheme.is_support_https),
          rawIdentity: { model, alias: result.nickname || result.alias || model, mac, deviceType: result.device_type || '', encryptType: scheme.encrypt_type, httpPort: scheme.http_port || null } });
      } catch { finish(null); }
    });
    socket.bind(() => socket.send(Buffer.from(KLAP_DISCOVERY_HEX, 'hex'), 20002, ip, err => { if (err) finish(null); }));
  });
}

function mergeInventory(discovered) {
  const oldByMac = new Map(state.inventory.map(d => [normalizeMac(d.mac), d]));
  const expectedByMac = new Map(state.expectedInventory.map(d => [normalizeMac(d.mac), d]));
  const seen = new Set();
  const current = discovered.map(d => {
    const key = normalizeMac(d.mac); seen.add(key);
    const prior = oldByMac.get(key) || {};
    const expected = expectedByMac.get(key) || {};
    return {
      ...prior, ...d,
      expectedName: expected.expectedName || prior.expectedName || '',
      hostname: expected.hostname || prior.hostname || '',
      expectedIp: expected.expectedIp || prior.expectedIp || '',
      capabilityClass: expected.capabilityClass || prior.capabilityClass || 'Unclassified',
      assignedProtocol: expected.assignedProtocol || prior.assignedProtocol || 'Unassigned / verify',
      assignmentConfidence: expected.assignmentConfidence || prior.assignmentConfidence || 'Not assessed',
      protocolAssessment: 'Observed KLAP discovery response',
      authenticationStatus: 'NOT TESTED',
      hubitatStatus: 'NOT RECONCILED',
      managementStatus: 'Pending Hubitat reconciliation',
      discoveryPresence: 'SEEN_THIS_SCAN',
      firstDiscoveredAt: prior.firstDiscoveredAt || isoNow(), lastDiscoveredAt: isoNow()
    };
  });
  // Retain previously discovered identities when a later scan does not hear them.
  const notSeen = state.inventory.filter(d => !seen.has(normalizeMac(d.mac))).map(d => ({
    ...d, discoveryPresence: 'NOT_SEEN_THIS_SCAN',
    managementStatus: d.managementStatus || 'Previously discovered; not heard in latest scan'
  }));
  return [...current, ...notSeen];
}

async function runDiscovery() {
  if (scanRunning) throw new Error('Discovery is already running');
  scanRunning = true;
  const startedAt = isoNow();
  const lastSuccessfulCompletedAt = state.discovery?.status === 'COMPLETE'
    ? (state.discovery.completedAt || null)
    : (state.discovery.lastSuccessfulCompletedAt || null);
  const targets = [];
  for (let n = state.config.lowIp; n <= state.config.highIp; n++) targets.push(ipFor(n));
  // Keep state.inventory untouched until a complete new scan is available.
  state.discovery = {
    status: 'RUNNING', phase: 'ICMP reachability sweep', progress: 'Starting',
    startedAt, completedAt: null, lastSuccessfulCompletedAt, summary: null, error: null,
    phaseCompleted: 0, phaseTotal: targets.length, phasePercent: 0,
    percent: 0, totalTargets: targets.length, reachable: 0, unanswered: 0,
    identified: 0, respondingUnidentified: 0
  };
  addEvent('info', 'Discovery started', { range: `${ipFor(state.config.lowIp)}–${ipFor(state.config.highIp)}`, targets: targets.length });
  broadcast({ type: 'snapshot', snapshot: snapshot() });
  const responsive = [];
  const unreachable = [];
  const discovered = [];
  const respondingUnidentified = [];
  let sendErrors = 0;
  try {
    for (let i = 0; i < targets.length; i++) {
      const ip = targets[i];
      const reachable = await pingOnce(ip);
      if (reachable) responsive.push(ip); else unreachable.push(ip);
      state.discovery.phase = 'ICMP reachability sweep';
      state.discovery.phaseCompleted = i + 1;
      state.discovery.phaseTotal = targets.length;
      state.discovery.phasePercent = Math.round(((i + 1) / Math.max(1, targets.length)) * 100);
      state.discovery.percent = Math.round(((i + 1) / Math.max(1, targets.length)) * 50);
      state.discovery.totalTargets = targets.length;
      state.discovery.reachable = responsive.length;
      state.discovery.unanswered = unreachable.length;
      state.discovery.progress = `Ping ${i + 1}/${targets.length} — ${ip}`;
      broadcast({ type: 'progress', discovery: state.discovery });
    }
    addEvent('info', 'ICMP sweep complete', { reachable: responsive.length, unanswered: unreachable.length, unansweredIps: unreachable, total: targets.length });
    state.discovery.phase = 'Sequential KLAP discovery';
    state.discovery.phaseCompleted = 0;
    state.discovery.phaseTotal = responsive.length;
    state.discovery.phasePercent = 0;
    state.discovery.percent = responsive.length ? 50 : 100;
    state.discovery.progress = responsive.length ? `Starting KLAP probes (0/${responsive.length})` : 'No responding IPs; KLAP phase skipped';
    state.discovery.reachable = responsive.length;
    state.discovery.unanswered = unreachable.length;
    broadcast({ type: 'progress', discovery: state.discovery });
    for (let i = 0; i < responsive.length; i++) {
      const ip = responsive[i];
      const found = await klapProbe(ip, state.config.klapTimeoutMs);
      if (found) {
        const item = { ...found, protocol: found.encryptType, discoveredAt: isoNow() };
        discovered.push(item);
        addEvent('info', 'Kasa device identified', { ip, model: found.model, mac: found.mac, protocol: found.encryptType });
      } else {
        respondingUnidentified.push(ip);
        addEvent('info', 'Responding device not identified as Kasa', { ip, classification: 'RESPONDING_UNIDENTIFIED' });
      }
      state.discovery.phase = 'Sequential KLAP discovery';
      state.discovery.phaseCompleted = i + 1;
      state.discovery.phaseTotal = responsive.length;
      state.discovery.phasePercent = Math.round(((i + 1) / Math.max(1, responsive.length)) * 100);
      state.discovery.percent = 50 + Math.round(((i + 1) / Math.max(1, responsive.length)) * 50);
      state.discovery.identified = discovered.length;
      state.discovery.respondingUnidentified = respondingUnidentified.length;
      state.discovery.progress = `KLAP probe ${i + 1}/${responsive.length} — ${ip}`;
      broadcast({ type: 'progress', discovery: state.discovery });
    }
    // Commit the new inventory only after both scan phases complete.
    state.inventory = mergeInventory(discovered);
    const completedAt = isoNow();
    state.discovery = {
      status: 'COMPLETE', completed: responsive.length, total: responsive.length,
      phase: 'Complete', progress: `${responsive.length} reachable; ${discovered.length} identified`,
      phaseCompleted: responsive.length, phaseTotal: responsive.length, phasePercent: 100,
      percent: 100, totalTargets: targets.length, reachable: responsive.length,
      unanswered: unreachable.length, identified: discovered.length,
      respondingUnidentified: respondingUnidentified.length,
      startedAt, completedAt, lastSuccessfulCompletedAt: completedAt, error: null,
      summary: { totalTargets: targets.length, reachable: responsive.length, unanswered: unreachable.length, unreachable: unreachable.length,
        klapTargets: responsive.length, identified: discovered.length, respondingUnidentified: respondingUnidentified.length,
        withoutIdentity: respondingUnidentified.length, sendErrors, authenticated: 0 },
      unansweredIps: unreachable, respondingUnidentifiedIps: respondingUnidentified
    };
    addEvent('info', 'Discovery completed', state.discovery.summary);
    persist(); broadcast({ type: 'snapshot', snapshot: snapshot() });
  } catch (err) {
    state.discovery = { ...state.discovery, status: 'ERROR', phase: 'Error', error: err.message, completedAt: isoNow() };
    addEvent('error', 'Discovery failed; previous completed inventory retained', { error: err.message });
    persist(); broadcast({ type: 'snapshot', snapshot: snapshot() });
  } finally {
    scanRunning = false;
    persist(); broadcast({ type: 'snapshot', snapshot: snapshot() });
  }
}

async function callHubitat(pathname, method = 'GET', allowHttpError = false) {
  const cfg = state.hubitatConfig || {};
  if (!cfg.baseUrl || !cfg.accessToken) throw new Error('Hubitat Parent API is not configured');
  const target = new URL(cfg.baseUrl.replace(/\/$/, '') + pathname);
  target.searchParams.set('access_token', cfg.accessToken);
  const response = await fetch(target, { method, headers: { 'Accept': 'application/json, text/plain' }, signal: AbortSignal.timeout(20000) });
  const text = await response.text();
  if (!response.ok && !allowHttpError) throw new Error(`Hubitat returned HTTP ${response.status}: ${text.slice(0, 500)}`);
  if (pathname === '/api/status') {
    if (!text.includes('KASA_API_STATUS_OK')) throw new Error(`Unexpected Hubitat status response: ${text.slice(0, 300)}`);
    return { raw: text };
  }
  try { return text ? JSON.parse(text) : {}; }
  catch { throw new Error(`Hubitat returned invalid JSON from ${pathname}: ${text.slice(0, 300)}`); }
}
async function testHubitatConnection() {
  const status = await callHubitat('/api/status');
  const inventory = await callHubitat('/api/inventory');
  const devices = Array.isArray(inventory.devices) ? inventory.devices : [];
  state.hubitatInventory = devices;
  const parentFields = parseParentStatus(status.raw);
  state.hubitat = { status: 'CONNECTED', message: `Connected to Hubitat Parent. ${devices.length} discovered device(s) reported.`,
    connectedAt: isoNow(), parentStatus: status.raw, parentVersion: parentFields.version || '', parentDiscoveryStatus: parentFields.discoveryStatus || 'UNKNOWN', parentReconciliationStatus: parentFields.reconciliationStatus || 'UNKNOWN', discoveredCount: Number(inventory.discoveredCount ?? devices.length),
    reconciliationStatus: inventory.reconciliationStatus || 'UNKNOWN', reconciliationScannedAt: inventory.reconciliationScannedAt || null,
    relatedDevices: (Array.isArray(inventory.hubitatInventory) ? inventory.hubitatInventory.length : devices.length),
    ownershipInventory: Array.isArray(inventory.hubitatInventory) ? inventory.hubitatInventory : [] };
  persist(); addEvent('info', 'Hubitat Parent connection verified', { discovered: devices.length, reconciliationStatus: state.hubitat.reconciliationStatus });
  broadcast({ type: 'snapshot', snapshot: snapshot() });
  return { hubitat: state.hubitat, inventory };
}

function parseParentStatus(raw) {
  const out = {};
  for (const line of String(raw || '').split(/\r?\n/)) { const i = line.indexOf('='); if (i > 0) out[line.slice(0, i).trim()] = line.slice(i + 1).trim(); }
  return out;
}

function safeEqual(a, b) {
  const aa = Buffer.from(String(a)); const bb = Buffer.from(String(b));
  return aa.length === bb.length && crypto.timingSafeEqual(aa, bb);
}
function parseCookies(req) {
  return Object.fromEntries((req.headers.cookie || '').split(';').map(s => s.trim()).filter(Boolean).map(s => { const i = s.indexOf('='); return [s.slice(0, i), decodeURIComponent(s.slice(i + 1) || '')]; }));
}
function authenticated(req) {
  const sid = parseCookies(req).kasa_console_sid;
  const expires = sid && sessions.get(sid);
  if (!expires || expires < Date.now()) { if (sid) sessions.delete(sid); return false; }
  sessions.set(sid, Date.now() + 8 * 60 * 60 * 1000); return true;
}
function corsHeaders(origin) {
  if (!origin) return {};
  if (origin !== CONSOLE_ORIGIN) return null;
  return {
    'Access-Control-Allow-Origin': CONSOLE_ORIGIN,
    'Access-Control-Allow-Credentials': 'true',
    'Access-Control-Allow-Methods': 'GET, POST, PUT, OPTIONS',
    'Access-Control-Allow-Headers': 'Content-Type',
    'Access-Control-Max-Age': '600',
    'Vary': 'Origin'
  };
}
function sendJson(res, status, obj, extraHeaders = {}) { res.writeHead(status, { 'Content-Type': 'application/json; charset=utf-8', 'Cache-Control': 'no-store', ...extraHeaders }); res.end(JSON.stringify(obj)); }
function readBody(req) { return new Promise((resolve, reject) => { let data = ''; req.on('data', chunk => { data += chunk; if (data.length > 65536) reject(new Error('Request body too large')); }); req.on('end', () => { try { resolve(data ? JSON.parse(data) : {}); } catch { reject(new Error('Invalid JSON body')); } }); req.on('error', reject); }); }
const server = http.createServer(async (req, res) => {
  const url = new URL(req.url, `http://${req.headers.host || 'localhost'}`);
  const cors = corsHeaders(req.headers.origin);
  if (cors === null) return sendJson(res, 403, { error: 'Origin not allowed' }, { 'Vary': 'Origin' });
  try {
    if (req.method === 'OPTIONS' && url.pathname.startsWith('/api/')) {
      res.writeHead(204, { ...cors, 'Content-Length': '0' });
      return res.end();
    }
    if (req.method === 'POST' && url.pathname === '/api/session/login') {
      const body = await readBody(req);
      if (!safeEqual(body.token || '', ADMIN_TOKEN)) return sendJson(res, 401, { error: 'Invalid access token' }, cors || {});
      const sid = crypto.randomBytes(32).toString('hex'); sessions.set(sid, Date.now() + 8 * 60 * 60 * 1000);
      res.writeHead(200, { 'Content-Type': 'application/json', 'Cache-Control': 'no-store', ...cors, 'Set-Cookie': `kasa_console_sid=${sid}; HttpOnly; SameSite=Strict; Path=/; Max-Age=28800` });
      return res.end(JSON.stringify({ ok: true }));
    }
    if (req.method === 'POST' && url.pathname === '/api/session/logout') {
      const sid = parseCookies(req).kasa_console_sid; if (sid) sessions.delete(sid);
      res.writeHead(200, { ...cors, 'Set-Cookie': 'kasa_console_sid=; HttpOnly; SameSite=Strict; Path=/; Max-Age=0', 'Content-Type': 'application/json' }); return res.end('{"ok":true}');
    }
    if (url.pathname.startsWith('/api/') && !authenticated(req)) return sendJson(res, 401, { error: 'Authentication required' }, cors || {});
    if (req.method === 'GET' && url.pathname === '/api/snapshot') return sendJson(res, 200, snapshot(), cors || {});
    if (req.method === 'GET' && url.pathname === '/api/events') return sendJson(res, 200, { events: state.events.slice(-100) }, cors || {});
    if (req.method === 'GET' && url.pathname === '/api/stream') {
      res.writeHead(200, { ...cors, 'Content-Type': 'text/event-stream', 'Cache-Control': 'no-cache, no-transform', Connection: 'keep-alive' });
      res.write(`data: ${JSON.stringify({ type: 'snapshot', snapshot: snapshot() })}\n\n`); clients.add(res); req.on('close', () => clients.delete(res)); return;
    }
    if (req.method === 'POST' && url.pathname === '/api/discovery/start') {
      if (scanRunning) return sendJson(res, 409, { error: 'Discovery already running' }, cors || {});
      runDiscovery(); return sendJson(res, 202, { accepted: true, message: 'Discovery started' }, cors || {});
    }
    if (req.method === 'PUT' && url.pathname === '/api/settings/network') {
      const body = await readBody(req);
      const next = { ...state.config, lanSubnet: String(body.lanSubnet || ''), lowIp: Number(body.lowIp), highIp: Number(body.highIp), pingTimeoutSeconds: Number(body.pingTimeoutSeconds), klapTimeoutMs: Number(body.klapTimeoutMs) };
      validateConfig(next); state.config = next; persist(); addEvent('info', 'Network discovery settings updated', { range: `${ipFor(next.lowIp)}–${ipFor(next.highIp)}` });
      return sendJson(res, 200, { config: state.config }, cors || {});
    }
    if (req.method === 'PUT' && url.pathname === '/api/settings/hubitat') {
      const body = await readBody(req);
      const baseUrl = String(body.baseUrl || '').trim().replace(/\/$/, '');
      const accessToken = String(body.accessToken || '').trim();
      let parsed;
      try { parsed = new URL(baseUrl); } catch { throw new Error('Enter a valid Hubitat Parent API Base URL'); }
      if (!['http:', 'https:'].includes(parsed.protocol) || !/^\/apps\/api\/\d+$/.test(parsed.pathname)) throw new Error('Base URL must look like http://192.168.1.36/apps/api/1030');
      if (!accessToken) throw new Error('Enter the Hubitat Parent access token');
      state.hubitatConfig = { baseUrl, accessToken }; state.hubitat = { status: 'PENDING', message: 'Settings saved. Test the Parent connection.' };
      persist(); addEvent('info', 'Hubitat Parent connection settings saved', { baseUrl });
      return sendJson(res, 200, { ok: true, hubitat: state.hubitat }, cors || {});
    }
    if (req.method === 'POST' && url.pathname === '/api/hubitat/test') {
      const result = await testHubitatConnection();
      return sendJson(res, 200, { ok: true, hubitat: result.hubitat, inventory: result.inventory, discoveredCount: result.inventory.discoveredCount ?? (result.inventory.devices || []).length }, cors || {});
    }
    if (req.method === 'GET' && url.pathname === '/api/hubitat/refresh') {
      const result = await testHubitatConnection();
      return sendJson(res, 200, { ok: true, hubitat: result.hubitat, inventory: result.inventory, discoveredCount: result.inventory.discoveredCount ?? (result.inventory.devices || []).length }, cors || {});
    }
    if (req.method === 'POST' && url.pathname === '/api/hubitat/discovery/start') {
      const result = await callHubitat('/api/discovery/start', 'POST');
      addEvent('info', 'Hubitat Parent discovery requested', { response: result });
      state.hubitat = { ...state.hubitat, message: 'Hubitat Parent accepted the discovery request.', discoveryRequest: result, lastActionAt: isoNow() };
      persist(); broadcast({ type: 'snapshot', snapshot: snapshot() });
      return sendJson(res, 202, { ok: true, result }, cors || {});
    }
    if (req.method === 'POST' && url.pathname === '/api/hubitat/reconcile') {
      const result = await callHubitat('/api/reconcile', 'POST');
      addEvent('info', 'Hubitat Parent reconciliation requested', { response: result });
      state.hubitat = { ...state.hubitat, message: result.message || 'Hubitat reconciliation requested.', reconciliation: result, lastActionAt: isoNow() };
      persist(); broadcast({ type: 'snapshot', snapshot: snapshot() });
      return sendJson(res, 202, { ok: true, result }, cors || {});
    }
    if (req.method === 'GET' && url.pathname === '/api/hubitat/inventory') {
      const result = await callHubitat('/api/inventory');
      state.hubitatInventory = Array.isArray(result.devices) ? result.devices : [];
      state.hubitat = { ...state.hubitat, relatedDevices: (result.hubitatInventory || []).length, discoveredCount: result.discoveredCount || 0,
        reconciliationStatus: result.reconciliationStatus || 'UNKNOWN', reconciliationScannedAt: result.reconciliationScannedAt || null };
      persist(); broadcast({ type: 'snapshot', snapshot: snapshot() });
      return sendJson(res, 200, result, cors || {});
    }
    if (req.method === 'POST' && url.pathname === '/api/hubitat/devices/install') {
      const body = await readBody(req);
      const dni = normalizeMac(body.dni || body.mac || '');
      const label = String(body.label || '').trim();
      if (!/^[A-F0-9]{12}$/.test(dni)) return sendJson(res, 400, { ok: false, status: 'INVALID_IDENTITY', message: 'Select a discovered device with a valid MAC address.' }, cors || {});
      if (!state.hubitatConfig?.accessToken) return sendJson(res, 409, { ok: false, status: 'PARENT_NOT_CONFIGURED', message: 'Connect the Hubitat Parent before installation.' }, cors || {});
      // The Console asks NAS to proxy the command; only the Hubitat Parent creates the child.
      const query = `?dni=${encodeURIComponent(dni)}${label ? `&label=${encodeURIComponent(label)}` : ''}`;
      const result = await callHubitat(`/api/devices/install${query}`, 'POST', true);
      const record = { dni, label: label || result.name || '', status: result.status || 'UNKNOWN', childDni: result.childDni || '', childId: result.childId || '', name: result.name || label || '', model: result.model || 'KS200', ip: result.ip || '', at: isoNow(), message: result.message || '' };
      state.installations = [...(state.installations || []).filter(x => x.dni !== dni), record].slice(-100);
      persist();
      addEvent(result.ok ? 'info' : 'warn', `Hubitat Parent installation ${record.status.toLowerCase()}`, { dni, name: record.name, childDni: record.childDni, status: record.status });
      await testHubitatConnection();
      return sendJson(res, 200, { ...result, installation: record }, cors || {});
    }
    if (req.method === 'GET' && url.pathname === '/api/hubitat/status') return sendJson(res, 200, state.hubitat, cors || {});
    if (req.method === 'GET' && url.pathname === '/api/health') return sendJson(res, 200, { status: 'ok', version: '0.1.6-dev', discoveryRunning: scanRunning, hubitat: state.hubitat.status }, cors || {});
    if (url.pathname.startsWith('/api/')) return sendJson(res, 404, { error: 'Unknown API route' }, cors || {});
    return sendJson(res, 404, { error: 'Unknown API route. Console files are served by Synology Web Station.' }, cors || {});
  } catch (err) { return sendJson(res, 400, { error: err.message || 'Request failed' }, cors || {}); }
});
server.listen(PORT, HOST, () => {
  console.log(`Kasa-TPLink NAS API v0.1.6-dev listening on http://${HOST}:${PORT}`);
  console.log(`CORS Console origin: ${CONSOLE_ORIGIN}`);
  console.log('Management API only. No Kasa device commands or runtime driver traffic are implemented here.');
});
