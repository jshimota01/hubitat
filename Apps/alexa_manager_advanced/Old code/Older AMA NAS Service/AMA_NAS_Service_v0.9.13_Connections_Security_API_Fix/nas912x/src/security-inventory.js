import { readFile, access } from 'node:fs/promises';
import { config } from './config.js';

async function readJson(path) {
  try { return JSON.parse(await readFile(path, 'utf8')); }
  catch (error) { if (error.code === 'ENOENT') return null; throw error; }
}
function envValue(name, value) {
  return { name, value: value === undefined || value === null || value === '' ? '' : String(value), configured: value !== undefined && value !== null && value !== '' };
}
function credential(id, name, purpose, source, location, value, futureAction, note = '') {
  return { id, name, purpose, source, location, value: value === undefined || value === null || value === '' ? '' : String(value), configured: value !== undefined && value !== null && value !== '', futureAction, note };
}
function pretty(value) { return value == null ? '' : JSON.stringify(value, null, 2); }

// Development inventory by design: values are returned to the local Console
// through the existing API-key-protected endpoint. This is not production hardening.
export async function getSecurityInventory(consoleConfig = {}) {
  const [amazonSession, oauthStore, alexaEventTokens, parentRegistration] = await Promise.all([
    readJson(config.amazonDataFile), readJson(config.dataFile),
    readJson(config.alexaEventTokensFile), readJson(config.consoleParentFile)
  ]);
  const credentials = [
    credential('ama-api', 'AMA NAS API key', 'Authenticates Console and Hubitat Parent requests to the NAS API.', 'AMA_API_KEY', '.env', config.apiKey, 'Rotate this value and update Hubitat Parent plus Console source during online lockdown.'),
    credential('influx', 'InfluxDB writer token', 'Allows NAS telemetry writes to InfluxDB.', 'INFLUX_TOKEN', '.env', config.influxToken, 'Rotate the InfluxDB token and update the NAS .env during online lockdown.'),
    credential('oauth-login-user', 'OAuth login username', 'Username for AMA account linking.', 'OAUTH_USERNAME', '.env', config.oauthUsername, 'Replace with production account credentials.'),
    credential('oauth-login-password', 'OAuth login password', 'Password for AMA account linking.', 'OAUTH_PASSWORD', '.env', config.oauthPassword, 'Replace with a unique production password.'),
    credential('oauth-client-id', 'OAuth client ID', 'Identifies the configured account-linking client.', 'OAUTH_CLIENT_ID', '.env', config.oauthClientId, 'Confirm the production Alexa skill client registration.'),
    credential('oauth-client-secret', 'OAuth client secret', 'Authenticates the account-linking client.', 'OAUTH_CLIENT_SECRET', '.env', config.oauthClientSecret, 'Set and rotate the production client secret.'),
    credential('alexa-event-client-id', 'Alexa Event Gateway client ID', 'Identifies proactive Alexa event delivery.', 'ALEXA_EVENT_CLIENT_ID', '.env', config.alexaEventClientId, 'Reissue/update with Alexa Developer Console during lockdown.'),
    credential('alexa-event-client-secret', 'Alexa Event Gateway client secret', 'Authenticates proactive Alexa event delivery.', 'ALEXA_EVENT_CLIENT_SECRET', '.env', config.alexaEventClientSecret, 'Reissue/update with Alexa Developer Console during lockdown.'),
    credential('alexa-event-grants', 'Alexa permission-grant tokens', 'Customer-granted access and refresh tokens for Alexa Events.', 'Runtime token store', '/data/alexa-event-gateway.json', pretty(alexaEventTokens), 'Revoke/re-authorize the grant if required; preserve this file during ordinary deployments.'),
    credential('oauth-issued-tokens', 'Issued OAuth codes and token hashes', 'Authorization codes and access/refresh token records. The store contains SHA-256 hashes, not reusable plaintext tokens.', 'Runtime token store', '/data/oauth-store.json', pretty(oauthStore), 'Review/revoke active grants during production rollout.'),
    credential('amazon-session', 'Amazon authentication session', 'Maintains the authenticated Amazon remote session.', 'Amazon session store', '/data/amazon-session.json', pretty(amazonSession), 'Re-authenticate/revoke session state as part of production transition.'),
    credential('hubitat-callbacks', 'Hubitat Parent callback URLs and access tokens', 'NAS callback destinations registered by the Hubitat Parent. Access tokens are embedded in URL query strings.', 'Parent registration store', '/data/console-parent.json', pretty(parentRegistration), 'Regenerate callback tokens and re-register the Parent during online lockdown.'),
    credential('console-api-base', 'Console API base URL', 'Browser-to-NAS API endpoint currently used by the Console.', 'AMA_CONSOLE_API_BASE in index.html', 'Console source: index.html', consoleConfig.apiBase, 'Update the Console source if the NAS API address changes.'),
    credential('console-api-key', 'Console API key copy', 'Bearer key used by the Console API client.', 'AMA_CONSOLE_API_KEY in index.html', 'Console source: index.html', consoleConfig.apiKey, 'Keep synchronized with AMA_API_KEY and Hubitat Parent.'),
    credential('console-influx-token', 'Console Influx token copy', 'Legacy Health display value; NAS writes use INFLUX_TOKEN.', 'AMA_CONSOLE_INFLUX_TOKEN in index.html', 'Console source: index.html', consoleConfig.influxToken, 'Prefer one authoritative NAS .env value; keep visible during development as requested.')
  ];
  const env = [
    envValue('PORT', process.env.PORT || '4100'), envValue('NODE_ENV', config.nodeEnv),
    envValue('DATA_DIR', process.env.DATA_DIR || '/app/data'), envValue('AMA_API_KEY', config.apiKey),
    envValue('PUBLIC_BASE_URL', config.publicBaseUrl), envValue('OAUTH_USERNAME', config.oauthUsername),
    envValue('OAUTH_PASSWORD', config.oauthPassword), envValue('OAUTH_CLIENT_ID', config.oauthClientId),
    envValue('OAUTH_CLIENT_SECRET', config.oauthClientSecret), envValue('OAUTH_ALLOWED_REDIRECT_HOSTS', (config.oauthAllowedRedirectHosts||[]).join(',')),
    envValue('ALEXA_EVENT_CLIENT_ID', config.alexaEventClientId), envValue('ALEXA_EVENT_CLIENT_SECRET', config.alexaEventClientSecret),
    envValue('ALEXA_EVENT_GATEWAY_URL', config.alexaEventGatewayUrl), envValue('INFLUX_ENABLED', String(config.influxEnabled)),
    envValue('INFLUX_URL', config.influxUrl), envValue('INFLUX_ORG', config.influxOrg), envValue('INFLUX_BUCKET', config.influxBucket),
    envValue('INFLUX_TOKEN', config.influxToken), envValue('AMAZON_PROXY_PORT', String(config.amazonProxyPort)),
    envValue('AMAZON_PROXY_OWN_IP', config.amazonProxyOwnIp), envValue('AMAZON_SERVICE_HOST', config.amazonServiceHost),
    envValue('HUBITAT_DEVICES_URL', config.hubitatDevicesUrl), envValue('INVENTORY_REFRESH_INTERVAL_MINUTES', String(config.inventoryRefreshIntervalMinutes))
  ];
  return {
    generatedAt: new Date().toISOString(), securityMode: 'development-lan-not-hardened',
    note: 'DEVELOPMENT VISIBILITY: actual configured values are displayed here intentionally. This inventory does not edit or rotate credentials. Production security lockdown is deferred until the owner chooses the online transition.',
    credentials,
    environment: env,
    endpoints: [
      { name: 'AMA NAS API', setting: 'PUBLIC_BASE_URL / Console API base', location: '.env and Console index.html', value: config.publicBaseUrl, purpose: 'NAS public/reverse-proxy base and Console API destination.' },
      { name: 'Hubitat device inventory', setting: 'HUBITAT_DEVICES_URL', location: '.env', value: config.hubitatDevicesUrl, purpose: 'NAS-to-Hubitat local inventory request.' },
      { name: 'InfluxDB', setting: 'INFLUX_URL / INFLUX_ORG / INFLUX_BUCKET', location: '.env', value: `${config.influxUrl || '(not set)'} · ${config.influxOrg || '(org not set)'} / ${config.influxBucket || '(bucket not set)'}`, purpose: 'NAS telemetry destination.' },
      { name: 'Amazon login proxy', setting: 'AMAZON_PROXY_OWN_IP / AMAZON_PROXY_PORT / AMAZON_SERVICE_HOST', location: '.env', value: `${config.amazonProxyOwnIp}:${config.amazonProxyPort} · ${config.amazonServiceHost}`, purpose: 'Local Amazon authentication proxy configuration.' },
      { name: 'Alexa Event Gateway', setting: 'ALEXA_EVENT_GATEWAY_URL', location: '.env', value: config.alexaEventGatewayUrl, purpose: 'Amazon endpoint for proactive Alexa events.' }
    ],
    persistence: [
      { name: 'Console settings and policies', location: '/data/console-settings.json', purpose: 'Shared operational settings and policies.' },
      { name: 'Hubitat Parent registration', location: '/data/console-parent.json', purpose: 'Callback URLs, including access_token query parameters.' },
      { name: 'Alexa Event grants', location: '/data/alexa-event-gateway.json', purpose: 'Active grant access and refresh tokens.' },
      { name: 'OAuth store', location: '/data/oauth-store.json', purpose: 'Authorization and token hashes plus associated records.' },
      { name: 'Amazon session', location: '/data/amazon-session.json', purpose: 'Amazon remote authentication session.' },
      { name: 'Inventory, relationships, snapshots and activity', location: '/data/*.json', purpose: 'Persistent operational state; preserve during deployments.' },
      { name: 'NAS environment', location: '.env', purpose: 'Server-side connection settings and credentials; preserve during source-package updates.' }
    ]
  };
}
