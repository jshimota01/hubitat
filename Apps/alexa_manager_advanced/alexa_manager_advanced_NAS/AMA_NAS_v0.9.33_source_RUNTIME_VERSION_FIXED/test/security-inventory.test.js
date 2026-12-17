import test from 'node:test';
import assert from 'node:assert/strict';
import { getSecurityInventory } from '../src/security-inventory.js';

test('development security inventory exposes configured environment values and console values', async () => {
  const result = await getSecurityInventory({ apiBase: 'http://192.168.1.23:4100/api', apiKey: 'console-test-key', influxToken: 'console-influx-test' });
  assert.equal(result.securityMode, 'development-lan-not-hardened');
  assert.ok(result.credentials.some(x => x.source === 'AMA_API_KEY'));
  assert.ok(!result.credentials.some(x => x.id?.startsWith('console-')));
  assert.ok(result.environment.some(x => x.name === 'OAUTH_CLIENT_SECRET'));
  assert.ok(result.persistence.some(x => x.location === '/data/console-parent.json'));
  assert.ok(result.credentials.every(x => !['Runtime token store', 'Amazon session store', 'Parent registration store'].includes(x.source)));
  assert.ok(result.environment.some(x => x.name === 'HUBITAT_DEVICES_URL'));
  assert.ok(result.endpoints.some(x => x.name === 'Amazon login proxy'));
  assert.ok(result.persistence.some(x => x.location === '/data/*.json'));
});

test('NAS credential list excludes transient runtime records and Console-source duplicate constants', async () => {
  const result = await getSecurityInventory({});
  assert.ok(!result.credentials.some(x => ['console-api-base', 'console-api-key', 'console-influx-token', 'alexa-event-grants', 'oauth-issued-tokens', 'amazon-session', 'hubitat-callbacks'].includes(x.id)));
});
