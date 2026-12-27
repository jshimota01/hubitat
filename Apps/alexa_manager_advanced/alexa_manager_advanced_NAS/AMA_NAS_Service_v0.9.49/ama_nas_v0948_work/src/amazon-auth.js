import { mkdir, readFile, writeFile, rename } from 'node:fs/promises';
import { dirname } from 'node:path';
import { config } from './config.js';
import { log } from './logger.js';

const STATES = Object.freeze({
  UNINITIALIZED: 'UNINITIALIZED',
  VALIDATING: 'VALIDATING',
  AUTHENTICATING: 'AUTHENTICATING',
  AUTHENTICATED: 'AUTHENTICATED',
  AUTH_REQUIRED: 'AUTH_REQUIRED',
  DEGRADED: 'DEGRADED',
  ERROR: 'ERROR'
});

let remote = null;
let state = {
  status: STATES.UNINITIALIZED,
  authenticated: false,
  inventoryCount: 0,
  lastInventoryAt: null,
  lastError: null,
  proxyStartedAt: null,
  lastValidatedAt: null,
  sessionSavedAt: null
};
let operation = Promise.resolve();
let watchdog = null;
let validationInProgress = false;

async function readJson(path, fallback) {
  try { return JSON.parse(await readFile(path, 'utf8')); }
  catch (error) { if (error.code === 'ENOENT') return fallback; throw error; }
}

async function writeJson(path, value) {
  await mkdir(dirname(path), { recursive: true });
  const temp = `${path}.tmp`;
  await writeFile(temp, JSON.stringify(value, null, 2), { mode: 0o600 });
  await rename(temp, path);
}

function transition(status, reason = '') {
  const previous = state.status;
  state.status = status;
  state.authenticated = status === STATES.AUTHENTICATED;
  log('info', `Amazon authentication state: ${previous} -> ${status}${reason ? ` (${reason})` : ''}`);
}

function proxyUrl() {
  return `http://${config.amazonProxyOwnIp}:${config.amazonProxyPort}`;
}

function registrationData() {
  return remote?._options?.formerRegistrationData || null;
}

async function saveSession(data) {
  const formerRegistrationData = data?.formerRegistrationData || registrationData();
  if (!formerRegistrationData) throw new Error('Amazon authentication payload is missing formerRegistrationData.');
  await writeJson(config.amazonDataFile, {
    formerRegistrationData,
    savedAt: new Date().toISOString()
  });
  state.sessionSavedAt = new Date().toISOString();
}

function validateActiveSession() {
  if (!remote || validationInProgress) return;
  validationInProgress = true;
  transition(STATES.VALIDATING, 'checking Amazon session');
  remote.checkAuthentication((authenticated, error) => {
    validationInProgress = false;
    if (authenticated) {
      state.lastValidatedAt = new Date().toISOString();
      state.lastError = null;
      transition(STATES.AUTHENTICATED, 'Amazon session verified');
      startWatchdog();
      return;
    }
    const networkError = error && (
      ['ETIMEDOUT', 'EHOSTUNREACH', 'ENOTFOUND', 'EAI_AGAIN'].includes(error.code) ||
      /timeout|network|socket/i.test(error.message || '')
    );
    if (networkError) {
      state.lastError = String(error.message || error).slice(0, 400);
      transition(STATES.DEGRADED, 'session validation network error; saved session retained');
      return;
    }
    state.lastError = error ? String(error.message || error).slice(0, 400) : 'Amazon session expired or invalidated.';
    transition(STATES.AUTH_REQUIRED, 'Amazon session validation failed');
  });
}

function startWatchdog() {
  if (watchdog) clearInterval(watchdog);
  watchdog = setInterval(() => {
    if ([STATES.AUTHENTICATED, STATES.DEGRADED].includes(state.status)) {
      validateActiveSession();
    }
  }, 15 * 60 * 1000);
  watchdog.unref?.();
}

function getRemoteSession() {
  return { formerRegistrationData: registrationData() };
}

function handleInitCallback(error, result, mode) {
  if (error) {
    const message = String(error.message || error);
    const proxyReady = mode === 'login' &&
      (/please open|proxy listening|open this url/i.test(message) ||
       message.includes(String(config.amazonProxyPort)) ||
       message.includes('http://'));
    if (proxyReady) {
      state.proxyStartedAt = new Date().toISOString();
      state.lastError = null;
      transition(STATES.AUTHENTICATING, 'Amazon login proxy listening');
      log('info', 'Amazon login proxy is ready', { proxyUrl: proxyUrl() });
      return;
    }
    state.lastError = message.slice(0, 400);
    transition(STATES.ERROR, 'Amazon initialization failed');
    log('warn', 'Amazon authentication initialization failed', { message: state.lastError });
    return;
  }

  const sessionData = getRemoteSession();
  if (!sessionData.formerRegistrationData) {
    state.lastError = 'Amazon login completed but formerRegistrationData was not available.';
    transition(STATES.AUTH_REQUIRED, 'session data unavailable');
    try { remote?.stopProxy?.(); } catch {}
    return;
  }

  saveSession(sessionData).then(() => {
    log('info', 'Amazon authentication payload saved');
    validateActiveSession();
  }).catch(saveError => {
    state.lastError = String(saveError.message || saveError).slice(0, 400);
    transition(STATES.AUTH_REQUIRED, 'session persistence failed');
    log('error', 'Could not persist Amazon session', { message: state.lastError });
  });
}

async function initializeRemote({ savedRegistrationData = null, mode = 'login' } = {}) {
  if (remote) return;
  const { default: AlexaRemote } = await import('alexa-remote2');
  remote = new AlexaRemote();
  // alexa-remote2 emits this after initial authentication and token refresh.
  // Persist the complete formerRegistrationData object, not only cookieData.
  remote.on('cookie', () => {
    saveSession(getRemoteSession()).catch(error => {
      state.lastError = String(error?.message || error).slice(0, 400);
      log('error', 'Could not persist refreshed Amazon session', { message: state.lastError });
    });
  });

  // Amazon activity is delivered over alexa-remote2's HTTP/2 push connection.
  // Keep this diagnostic-only initially: do not poll history or forward to Hubitat.
  remote.on('ws-connect', () => {
    log('info', 'Amazon push connection established');
  });
  remote.on('ws-disconnect', reason => {
    log('warn', 'Amazon push connection disconnected', {
      reason: reason == null ? null : String(reason).slice(0, 300)
    });
  });
  remote.on('ws-error', error => {
    log('warn', 'Amazon push connection error', {
      message: String(error?.message || error || 'Unknown push connection error').slice(0, 400)
    });
  });
  // Trace the actual command names arriving over Amazon's HTTP/2 push channel.
  // Keep payloads and identifiers out of routine logs; PUSH_ACTIVITY is the
  // trigger for resolving a customer voice-history record.
  remote.on('command', message => {
    const command = String(message?.command || 'unknown');
    log('info', 'Amazon push command received', { command });
    if (command === 'PUSH_ACTIVITY') {
      const payload = message.payload || {};
      log('info', 'Amazon PUSH_ACTIVITY received', {
        deviceSerialNumberPresent: Boolean(payload.dopplerId?.deviceSerialNumber),
        deviceTypePresent: Boolean(payload.dopplerId?.deviceType),
        timestampPresent: Boolean(payload.timestamp),
        entryIdPresent: Boolean(payload.key?.entryId)
      });
      import('./voice-activity.js').then(({ handleAmazonPushActivity }) => {
        handleAmazonPushActivity(payload);
        log('info', 'Amazon voice activity push queued');
      }).catch(error => log('warn', 'Could not queue Amazon voice activity', { message: String(error?.message || error).slice(0, 300) }));
    }
  });
  remote.on('ws-unknown-command', (command, payload) => {
    log('debug', 'Amazon push unknown command', {
      command: String(command || 'unknown').slice(0, 120),
      payload: payload == null ? null : JSON.stringify(payload).slice(0, 1200)
    });
  });
  remote.on('ws-unknown-message', incomingMsg => {
    log('debug', 'Amazon push unknown message', {
      message: incomingMsg == null ? null : JSON.stringify(incomingMsg).slice(0, 1200)
    });
  });
  remote.on('ws-device-activity', activity => {
    log('info', 'Amazon device activity push resolved by alexa-remote2', {
      activityType: typeof activity,
      activityPresent: Boolean(activity),
      recordPresent: Boolean(activity?.data)
    });
    import('./voice-activity.js')
      .then(({ handleResolvedAmazonActivity }) => handleResolvedAmazonActivity(activity))
      .catch(error => log('warn', 'Could not process resolved Amazon voice activity', {
        message: String(error?.message || error).slice(0, 300)
      }));
  });

  const options = {
    amazonPage: 'amazon.com',
    baseAmazonPage: 'amazon.com',
    amazonPageProxyLanguage: 'en_US',
    acceptLanguage: 'en-US',
    userLanguage: 'en-US',
    alexaServiceHost: 'alexa.amazon.com',
    proxyOnly: mode === 'login',
    proxyOwnIp: config.amazonProxyOwnIp,
    proxyPort: config.amazonProxyPort,
    proxyListenBind: '0.0.0.0',
    proxyLogLevel: 'info',
    usePushConnection: true,
    autoQueryActivityOnTrigger: true,
    cookieRefreshInterval: 7 * 24 * 60 * 60 * 1000,
    ...(savedRegistrationData ? {
      formerRegistrationData: savedRegistrationData,
      cookie: savedRegistrationData.localCookie,
      useLocalCookie: true
    } : {})
  };

  log('info', 'Initializing Amazon client', {
    mode,
    amazonPage: options.amazonPage,
    amazonPageProxyLanguage: options.amazonPageProxyLanguage,
    acceptLanguage: options.acceptLanguage,
    userLanguage: options.userLanguage,
    alexaServiceHost: options.alexaServiceHost,
    proxyOwnIp: options.proxyOwnIp,
    proxyPort: options.proxyPort,
    restoringSession: Boolean(savedRegistrationData)
  });

  remote.init(options, (error, result) => handleInitCallback(error, result, mode));
}

export function amazonStatus() {
  return {
    ...state,
    proxyPort: config.amazonProxyPort,
    proxyOwnIp: config.amazonProxyOwnIp,
    proxyUrl: proxyUrl()
  };
}

export async function loadAmazonState() {
  const savedSession = await readJson(config.amazonDataFile, null);
  if (savedSession?.formerRegistrationData) {
    state.sessionSavedAt = savedSession.savedAt || null;
    transition(STATES.VALIDATING, 'restoring saved Amazon session');
    await initializeRemote({ savedRegistrationData: savedSession.formerRegistrationData, mode: 'restore' });
  } else {
    transition(STATES.AUTH_REQUIRED, 'no saved Amazon session');
  }
}

export function startAmazonLogin() {
  const task = operation.then(async () => {
    if (remote && [STATES.AUTHENTICATING, STATES.AUTHENTICATED, STATES.DEGRADED].includes(state.status)) {
      return { started: true, status: state.status, proxyUrl: proxyUrl() };
    }
    if (remote) {
      try { remote.stop?.(); } catch {}
      remote = null;
    }
    state.lastError = null;
    state.proxyStartedAt = new Date().toISOString();
    transition(STATES.AUTHENTICATING, 'starting Amazon proxy login');
    await initializeRemote({ mode: 'login' });
    return { started: true, status: STATES.AUTHENTICATING, proxyUrl: proxyUrl() };
  });
  operation = task.catch(() => {});
  return task;
}


export function getAmazonRemote() { return remote; }

// Inventory metadata is supplied by the separate household-inventory module.
export function setAmazonInventorySummary({ count = 0, retrievedAt = null } = {}) {
  state.inventoryCount = Number(count) || 0;
  state.lastInventoryAt = retrievedAt;
}
