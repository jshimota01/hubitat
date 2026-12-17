import express from 'express';
import helmet from 'helmet';
import { config } from './config.js';
import api from './routes/api.js';
import oauth from './routes/oauth.js';
import { log } from './logger.js';
import { loadAmazonState } from './amazon-auth.js';
import { loadAmazonInventory } from './amazon-inventory.js';
import { recordTelemetry } from './influx.js';

try {
  await loadAmazonState();
  await loadAmazonInventory();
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
app.use((err, _req, res, _next) => {
  log('error', 'Request processing error', { message: err.message });
  res.status(400).json({ error: 'bad_request' });
});
app.listen(config.port, '0.0.0.0', () => {
  log('info', `Service listening on port ${config.port}`, { publicBaseUrl: config.publicBaseUrl });
  recordTelemetry('service_started', { port: config.port });
});
