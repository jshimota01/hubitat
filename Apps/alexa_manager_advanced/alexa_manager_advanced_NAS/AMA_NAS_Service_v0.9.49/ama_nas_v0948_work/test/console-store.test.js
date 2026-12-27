import test from 'node:test';
import assert from 'node:assert/strict';
import { validateRegistration } from '../src/console-store.js';

test('accepts the installed Hubitat LAN DNS registration', () => {
  const result = validateRegistration({
    snapshotUrl: 'http://hubitat.e-wiz.world/apps/api/1017/console/snapshot?access_token=local-token',
    scanUrl: 'http://hubitat.e-wiz.world/apps/api/1017/console/scan?access_token=local-token',
    commandUrl: 'http://hubitat.e-wiz.world/apps/api/1017/command?access_token=local-token',
    registryRefreshUrl: 'http://hubitat.e-wiz.world/apps/api/1017/console/registry/refresh?access_token=local-token',
    parentVersion: '0.7.24'
  });
  assert.equal(result.parentVersion, '0.7.24');
});
test('accepts a private RFC1918 Hubitat address', () => {
  assert.doesNotThrow(() => validateRegistration({
    snapshotUrl: 'http://192.168.1.36/apps/api/1017/console/snapshot?access_token=local-token',
    scanUrl: 'http://192.168.1.36/apps/api/1017/console/scan?access_token=local-token',
    commandUrl: 'http://192.168.1.36/apps/api/1017/command?access_token=local-token',
    registryRefreshUrl: 'http://192.168.1.36/apps/api/1017/console/registry/refresh?access_token=local-token'
  }));
});
test('rejects public hosts, HTTPS mismatch, and wrong paths', () => {
  assert.throws(() => validateRegistration({ snapshotUrl:'https://alexa.e-wiz.com/console/snapshot?access_token=x', scanUrl:'http://192.168.1.36/console/scan?access_token=x' }));
  const valid = {
    snapshotUrl:'http://192.168.1.36/apps/api/1017/console/snapshot?access_token=x',
    scanUrl:'http://192.168.1.36/apps/api/1017/console/scan?access_token=x',
    commandUrl:'http://192.168.1.36/apps/api/1017/command?access_token=x',
    registryRefreshUrl:'http://192.168.1.36/apps/api/1017/console/registry/refresh?access_token=x'
  };
  assert.throws(() => validateRegistration({ ...valid, snapshotUrl:'http://8.8.8.8/apps/api/1017/console/snapshot?access_token=x' }));
  assert.throws(() => validateRegistration({ ...valid, snapshotUrl:'http://192.168.1.36/wrong?access_token=x' }));
  assert.throws(() => validateRegistration({ ...valid, commandUrl: undefined }));
});

test('accepts and preserves the optional Parent discovery callback', () => {
  const result = validateRegistration({
    snapshotUrl: 'http://hubitat.e-wiz.world/apps/api/1017/console/snapshot?access_token=local-token',
    scanUrl: 'http://hubitat.e-wiz.world/apps/api/1017/console/scan?access_token=local-token',
    commandUrl: 'http://hubitat.e-wiz.world/apps/api/1017/command?access_token=local-token',
    registryRefreshUrl: 'http://hubitat.e-wiz.world/apps/api/1017/console/registry/refresh?access_token=local-token',
    discoveryUrl: 'http://hubitat.e-wiz.world/apps/api/1017/console/discovery?access_token=local-token',
    parentVersion: '0.7.33'
  });
  assert.equal(result.discoveryUrl, 'http://hubitat.e-wiz.world/apps/api/1017/console/discovery?access_token=local-token');
});
test('rejects an invalid optional Parent discovery callback', () => {
  const valid = {
    snapshotUrl:'http://192.168.1.36/apps/api/1017/console/snapshot?access_token=x',
    scanUrl:'http://192.168.1.36/apps/api/1017/console/scan?access_token=x',
    commandUrl:'http://192.168.1.36/apps/api/1017/command?access_token=x',
    registryRefreshUrl:'http://192.168.1.36/apps/api/1017/console/registry/refresh?access_token=x'
  };
  assert.throws(() => validateRegistration({ ...valid, discoveryUrl:'http://8.8.8.8/apps/api/1017/console/discovery?access_token=x' }));
  assert.throws(() => validateRegistration({ ...valid, discoveryUrl:'http://192.168.1.36/wrong?access_token=x' }));
});


test('accepts and preserves the optional Parent log callback', () => {
  const result = validateRegistration({
    snapshotUrl:'http://192.168.1.36/apps/api/1017/console/snapshot?access_token=x',
    scanUrl:'http://192.168.1.36/apps/api/1017/console/scan?access_token=x',
    commandUrl:'http://192.168.1.36/apps/api/1017/command?access_token=x',
    registryRefreshUrl:'http://192.168.1.36/apps/api/1017/console/registry/refresh?access_token=x',
    logUrl:'http://192.168.1.36/apps/api/1017/console/log?access_token=x'
  });
  assert.equal(result.logUrl, 'http://192.168.1.36/apps/api/1017/console/log?access_token=x');
});

test('rejects invalid Parent log callback paths', () => {
  const valid = {
    snapshotUrl:'http://192.168.1.36/apps/api/1017/console/snapshot?access_token=x',
    scanUrl:'http://192.168.1.36/apps/api/1017/console/scan?access_token=x',
    commandUrl:'http://192.168.1.36/apps/api/1017/command?access_token=x',
    registryRefreshUrl:'http://192.168.1.36/apps/api/1017/console/registry/refresh?access_token=x'
  };
  assert.throws(() => validateRegistration({ ...valid, logUrl:'http://192.168.1.36/wrong?access_token=x' }));
});
