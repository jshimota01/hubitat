import { readFile, writeFile, mkdir, rename } from 'node:fs/promises';
import { dirname } from 'node:path';
import { config } from './config.js';

export const hubitatInventoryStore = {
  async get() {
    try { return JSON.parse(await readFile(config.hubitatInventoryFile, 'utf8')); }
    catch (error) { if (error.code === 'ENOENT') return null; throw error; }
  },
  async save(inventory) {
    await mkdir(dirname(config.hubitatInventoryFile), { recursive: true });
    const temp = `${config.hubitatInventoryFile}.${process.pid}.tmp`;
    const document = { schemaVersion: 1, inventory: 'hubitat-source', ...inventory };
    await writeFile(temp, JSON.stringify(document, null, 2), { mode: 0o600 });
    await rename(temp, config.hubitatInventoryFile);
    return document;
  }
};
