import { mkdir, readFile, writeFile, rename } from 'node:fs/promises';
import { dirname } from 'node:path';
import { createHash } from 'node:crypto';
import { config } from './config.js';

const file = config.alexaEventTokensFile;
let queue = Promise.resolve();
const keyFor = value => createHash('sha256').update(String(value)).digest('hex');

async function readDocument() {
  try {
    const document = JSON.parse(await readFile(file, 'utf8'));
    return { schemaVersion: 1, grants: document.grants || {}, activeGrantKey: document.activeGrantKey || null };
  } catch (error) {
    if (error.code === 'ENOENT') return { schemaVersion: 1, grants: {}, activeGrantKey: null };
    throw error;
  }
}
async function writeDocument(document) {
  await mkdir(dirname(file), { recursive: true });
  const temp = `${file}.${process.pid}.tmp`;
  await writeFile(temp, JSON.stringify(document, null, 2), { mode: 0o600 });
  await rename(temp, file);
}
async function mutate(fn) {
  const operation = queue.then(async () => {
    const document = await readDocument();
    const result = await fn(document);
    await writeDocument(document);
    return result;
  });
  queue = operation.catch(() => {});
  return operation;
}

export const alexaEventTokenStore = {
  keyFor,
  async save(granteeToken, tokens) {
    const grantKey = keyFor(granteeToken);
    return mutate(document => {
      document.grants[grantKey] = {
        granteeTokenHash: grantKey,
        accessToken: tokens.access_token,
        refreshToken: tokens.refresh_token,
        tokenType: tokens.token_type || 'Bearer',
        accessTokenExpiresAt: Date.now() + (Math.max(60, Number(tokens.expires_in) || 3600) * 1000),
        updatedAt: new Date().toISOString()
      };
      document.activeGrantKey = grantKey;
      return { grantKey, accessTokenExpiresAt: document.grants[grantKey].accessTokenExpiresAt };
    });
  },
  async getByGranteeToken(granteeToken) {
    const document = await readDocument();
    return document.grants[keyFor(granteeToken)] || null;
  },
  async getActive() {
    const document = await readDocument();
    return document.activeGrantKey ? (document.grants[document.activeGrantKey] || null) : null;
  },
  async updateByKey(grantKey, tokens) {
    return mutate(document => {
      const current = document.grants[grantKey];
      if (!current) return null;
      document.grants[grantKey] = {
        ...current,
        accessToken: tokens.access_token,
        refreshToken: tokens.refresh_token || current.refreshToken,
        tokenType: tokens.token_type || 'Bearer',
        accessTokenExpiresAt: Date.now() + (Math.max(60, Number(tokens.expires_in) || 3600) * 1000),
        updatedAt: new Date().toISOString()
      };
      return document.grants[grantKey];
    });
  },
  async removeByKey(grantKey) {
    return mutate(document => {
      delete document.grants[grantKey];
      if (document.activeGrantKey === grantKey) document.activeGrantKey = Object.keys(document.grants).at(-1) || null;
      return true;
    });
  },
  async status() {
    const document = await readDocument();
    const grant = document.activeGrantKey ? document.grants[document.activeGrantKey] : null;
    return {
      configured: Boolean(config.alexaEventClientId && config.alexaEventClientSecret),
      gatewayUrl: config.alexaEventGatewayUrl,
      permissionGrantStored: Boolean(grant?.refreshToken && grant?.accessToken),
      accessTokenExpiresAt: grant?.accessTokenExpiresAt ? new Date(grant.accessTokenExpiresAt).toISOString() : null,
      grantUpdatedAt: grant?.updatedAt || null,
      grantCount: Object.keys(document.grants).length
    };
  }
};
