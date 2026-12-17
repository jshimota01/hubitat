import express from 'express';
import helmet from 'helmet';
import { config } from './config.js';
import api from './routes/api.js';
import oauth from './routes/oauth.js';
import { log } from './logger.js';
import { loadAmazonState } from './amazon-auth.js';
import { loadAmazonInventory, refreshAmazonInventory } from './amazon-inventory.js';
import { loadAmazonGroups, getAmazonGroups, refreshAmazonGroups } from './amazon-groups.js';
import { refreshHubitatInventory } from './hubitat-inventory.js';
import { recordTelemetry } from './influx.js';

try {
  await loadAmazonState();
  await loadAmazonInventory();
  await loadAmazonGroups();
} catch (error) {
  log('warn', 'Amazon saved state could not be loaded; existing AMA services will continue', {
    message: String(error?.message || error).slice(0, 300)
  });
}

const startupTimestamp = new Date().toISOString();
log('info', `Alexa Manager Advanced NAS v${config.appVersion}`, {
  environment: config.nodeEnv,
  startedAt: startupTimestamp
});

if (!config.oauthUsername || !config.oauthPassword) {
  log('warn', 'OAuth login is disabled: set OAUTH_USERNAME and OAUTH_PASSWORD before enabling account linking');
}
if (!config.oauthAllowedRedirectHosts.length) {
  log('warn', 'OAuth authorization is fail-closed until OAUTH_ALLOWED_REDIRECT_HOSTS is configured');
}
if (!config.alexaEventClientId || !config.alexaEventClientSecret) {
  log('warn', 'Alexa proactive events are not configured: set ALEXA_EVENT_CLIENT_ID and ALEXA_EVENT_CLIENT_SECRET and enable Send Alexa Events in the Alexa Developer Console.');
}

const app = express();
app.disable('x-powered-by');
// Narrow diagnostic request tracing for the Alexa directive and Control Center
// connection-status paths. Never record request bodies, tokens, or credentials.
app.use((req, res, next) => {
  const watched = req.path === '/api/v1/alexa/directive' || req.path === '/api/v1/console/status' || req.path === '/api/v1/console/snapshot';
  if (!watched) return next();
  const startedAt = Date.now();
  log('debug', 'Observed inbound AMA diagnostic request', { method: req.method, path: req.path, remoteAddress: req.ip, contentLength: Number(req.get('content-length') || 0) });
  res.on('finish', () => log(res.statusCode >= 400 ? 'warn' : 'debug', 'Observed outbound AMA diagnostic response', { method: req.method, path: req.path, statusCode: res.statusCode, durationMs: Date.now() - startedAt }));
  next();
});
const consoleOrigins = new Set(['http://myama', 'https://myama', 'http://myama.e-wiz.world', 'https://myama.e-wiz.world']);
app.use((req, res, next) => {
  const origin = req.headers.origin;
  if (origin && consoleOrigins.has(origin)) {
    res.setHeader('Access-Control-Allow-Origin', origin);
    res.setHeader('Vary', 'Origin');
    res.setHeader('Access-Control-Allow-Headers', 'Authorization, Content-Type, Accept');
    res.setHeader('Access-Control-Allow-Methods', 'GET, POST, PUT, PATCH, DELETE, OPTIONS');
  }
  if (req.method === 'OPTIONS') return res.status(origin && consoleOrigins.has(origin) ? 204 : 403).end();
  next();
});
app.use(helmet({ contentSecurityPolicy: { directives: { defaultSrc: ["'self'"], styleSrc: ["'unsafe-inline'"] } } }));
app.use(express.urlencoded({ extended: false, limit: '16kb' }));
app.use(express.json({ limit: '768kb', strict: true }));
app.use('/oauth', oauth);
app.use('/api', api);
app.get('/', (_req, res) => res.type('text/plain').send('Alexa Manager Advanced NAS service'));
app.use((err, req, res, _next) => {
  log('error', 'Request processing error', { method: req.method, path: req.path, message: String(err?.message || err).slice(0, 500), name: err?.name || 'Error' });
  res.status(400).json({ error: 'bad_request' });
});
app.listen(config.port, '0.0.0.0', () => {
  log('info', `Service listening on port ${config.port}`, { publicBaseUrl: config.publicBaseUrl, inventoryRefreshIntervalMinutes: config.inventoryRefreshIntervalMinutes });
  recordTelemetry('service_started', { port: config.port });
  // One-time bootstrap only when upgrading from a release that had no Groups cache.
  // Normal browser reloads and section navigation never call Amazon.
  if (!getAmazonGroups().retrievedAt) {
    refreshAmazonGroups().then(result => log('info', 'Initial Alexa Groups cache populated', { count: result.count, retrievedAt: result.retrievedAt }))
      .catch(error => log('warn', 'Initial Alexa Groups cache could not be populated; explicit or scheduled refresh can retry', { message: String(error?.message || error).slice(0, 300) }));
  }
  if (config.inventoryRefreshIntervalMinutes > 0) {
    const intervalMs = config.inventoryRefreshIntervalMinutes * 60 * 1000;
    const refreshScheduledInventories = async () => {
      for (const [name, refresh] of [['Hubitat inventory', refreshHubitatInventory], ['Amazon household inventory', refreshAmazonInventory], ['Amazon Groups', refreshAmazonGroups]]) {
        try { const result = await refresh(); log('info', `Scheduled ${name} refresh completed`, { retrievedAt: result.retrievedAt || null, count: result.deviceCount ?? result.count ?? null }); }
        catch (error) { log('warn', `Scheduled ${name} refresh failed; cached data retained`, { message: String(error?.message || error).slice(0, 300) }); }
      }
    };
    const timer = setInterval(refreshScheduledInventories, intervalMs);
    timer.unref?.();
  } else log('info', 'Scheduled inventory refresh is disabled');
});
