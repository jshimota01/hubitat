import test from 'node:test';
import assert from 'node:assert/strict';
import { getSecurityInventory } from '../src/security-inventory.js';

test('development security inventory exposes configured environment values and console values', async () => {
  const result = await getSecurityInventory({ apiBase: 'http://192.168.1.23:4100/api', apiKey: 'console-test-key', influxToken: 'console-influx-test' });
  assert.equal(result.securityMode, 'development-lan-not-hardened');
  assert.ok(result.credentials.some(x => x.source === 'AMA_API_KEY'));
  assert.ok(result.credentials.some(x => x.value === 'console-test-key'));
  assert.ok(result.environment.some(x => x.name === 'OAUTH_CLIENT_SECRET'));
  assert.ok(result.persistence.some(x => x.location === '/data/console-parent.json'));
});
