import { resolve } from 'node:path';

const amazonProxyPort = Number.parseInt(process.env.AMAZON_PROXY_PORT || '3456', 10);
if (!Number.isInteger(amazonProxyPort) || amazonProxyPort < 1 || amazonProxyPort > 65535) throw new Error('Invalid AMAZON_PROXY_PORT');

const port = Number.parseInt(process.env.PORT || '4100', 10);
if (!Number.isInteger(port) || port < 1 || port > 65535) throw new Error('Invalid PORT');

const hubitatDevicesUrl = process.env.HUBITAT_DEVICES_URL || 'http://192.168.1.36/hub2/devicesList';
const hubitatCapabilitiesUrl = process.env.HUBITAT_CAPABILITIES_URL || new URL('/device/listWithCapabilities/json', hubitatDevicesUrl).toString();

export const config = Object.freeze({
  appVersion: '0.9.29',
  nodeEnv: process.env.NODE_ENV || 'production',
  influxEnabled: /^(1|true|yes|on)$/i.test(process.env.INFLUX_ENABLED || 'false'),
  influxUrl: (process.env.INFLUX_URL || '').replace(/\/$/, ''),
  influxOrg: process.env.INFLUX_ORG || '',
  influxBucket: process.env.INFLUX_BUCKET || '',
  influxToken: process.env.INFLUX_TOKEN || '',
  port,
  amazonProxyPort,
  amazonProxyOwnIp: process.env.AMAZON_PROXY_OWN_IP || '192.168.1.23',
  amazonServiceHost: process.env.AMAZON_SERVICE_HOST || 'layla.amazon.com',
  amazonDataFile: resolve(process.env.DATA_DIR || '/app/data', 'amazon-session.json'),
  amazonInventoryFile: resolve(process.env.DATA_DIR || '/app/data', 'amazon-inventory.json'),
  amazonGroupsFile: resolve(process.env.DATA_DIR || '/app/data', 'amazon-groups.json'),
  inventoryRefreshIntervalMinutes: Math.max(0, Number.parseInt(process.env.INVENTORY_REFRESH_INTERVAL_MINUTES || '360', 10) || 0),
  apiKey: process.env.AMA_API_KEY || '',
  hubitatDevicesUrl,
  hubitatCapabilitiesUrl,
  publicBaseUrl: (process.env.PUBLIC_BASE_URL || 'https://alexa.e-wiz.com').replace(/\/$/, ''),
  oauthUsername: process.env.OAUTH_USERNAME || '',
  oauthPassword: process.env.OAUTH_PASSWORD || '',
  oauthClientId: process.env.OAUTH_CLIENT_ID || '',
  oauthClientSecret: process.env.OAUTH_CLIENT_SECRET || '',
  oauthAllowedRedirectHosts: (process.env.OAUTH_ALLOWED_REDIRECT_HOSTS || '').split(',').map(x => x.trim().toLowerCase()).filter(Boolean),
  alexaEventClientId: process.env.ALEXA_EVENT_CLIENT_ID || '',
  alexaEventClientSecret: process.env.ALEXA_EVENT_CLIENT_SECRET || '',
  alexaEventGatewayUrl: (process.env.ALEXA_EVENT_GATEWAY_URL || 'https://api.amazonalexa.com/v3/events').replace(/\/$/, ''),
  dataFile: resolve(process.env.DATA_DIR || '/app/data', 'oauth-store.json'),
  amaInventoryFile: resolve(process.env.DATA_DIR || '/app/data', 'ama-inventory.json'),
  amaInventoryLegacyFile: resolve(process.env.DATA_DIR || '/app/data', 'devices.json'),
  inventoryRelationshipsFile: resolve(process.env.DATA_DIR || '/app/data', 'inventory-relationships.json'),
  consoleParentFile: resolve(process.env.DATA_DIR || '/app/data', 'console-parent.json'),
  consoleSnapshotFile: resolve(process.env.DATA_DIR || '/app/data', 'console-snapshot.json'),
  consoleActivityFile: resolve(process.env.DATA_DIR || '/app/data', 'console-activity.json'),
  consoleSettingsFile: resolve(process.env.DATA_DIR || '/app/data', 'console-settings.json'),
  parentOperationsFile: resolve(process.env.DATA_DIR || '/app/data', 'parent-operations.json'),
  hubitatInventoryFile: resolve(process.env.DATA_DIR || '/app/data', 'hubitat-inventory.json'),
  integrationHealthFile: resolve(process.env.DATA_DIR || '/app/data', 'integration-health.json'),
  alexaEventTokensFile: resolve(process.env.DATA_DIR || '/app/data', 'alexa-event-gateway.json')
});
