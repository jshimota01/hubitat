import { mkdir, readFile, writeFile, rename } from 'node:fs/promises';
import { dirname } from 'node:path';
import { config } from './config.js';

const FILE = config.consoleSettingsFile;
const ALLOWED_KEYS = new Set([
  'ama.platformReadinessFilters.v1',
  'ama.hubitatDeviceExclusions.v1',
  'ama.selectionRequirements.v1',
  'ama.deviceManagement.stage1Capabilities.v1',
  'ama.discoveryPrefixExclusionRules.v1',
  'ama.deviceManagement.stage1SpecialCategories.v1',
  'amaConsole.intelligentAssignmentRules.v1',
  'amaConsole.classificationDefaults.v1',
  'amaConsole.deviceAssignments.v1',
  'amaConsole.deviceCompatibilityReviews.v1',
  'amaConsole.approvedExposureDevices.v1',
  'amaConsole.deviceExposureNames.v1',
  'amaConsole.deviceExposureCapabilities.v1',
  'amaConsole.deviceRooms.v1',
  'amaConsole.stageCompletion.v1',
  'amaConsole.alexaCapabilityMilestones.v1'
]);
let queue = Promise.resolve();

function object(value, name) {
  if (!value || typeof value !== 'object' || Array.isArray(value)) throw new TypeError(`${name}_must_be_object`);
  return value;
}
function boundedString(value, name, max = 160) {
  if (typeof value !== 'string' || !value.trim() || value.length > max) throw new TypeError(`invalid_${name}`);
  return value.trim();
}
function booleanFields(value, fields, name) {
  object(value, name);
  const out = {};
  for (const field of fields) {
    if (typeof value[field] !== 'boolean') throw new TypeError(`invalid_${name}_${field}`);
    out[field] = value[field];
  }
  return out;
}
function validateSetting(key, value) {
  if (!ALLOWED_KEYS.has(key)) throw new TypeError('unsupported_console_setting');
  if (value === null) return null; // null means restore the system default (delete persisted override).

  switch (key) {
    case 'ama.platformReadinessFilters.v1':
      return booleanFields(value, ['applyAmaManaged', 'applyAlreadyInAlexa'], 'platform_readiness_filters');
    case 'ama.hubitatDeviceExclusions.v1':
      return booleanFields(value, ['excludeEchoDevices', 'excludeTileDevices'], 'hubitat_exclusions');
    case 'ama.selectionRequirements.v1': {
      object(value, 'selection_requirements');
      if (!Array.isArray(value.categories) || value.categories.length > 100) throw new TypeError('invalid_selection_categories');
      const categories = [...new Set(value.categories.map(x => boundedString(x, 'selection_category', 80)))];
      return {
        schemaVersion: Number.isInteger(value.schemaVersion) ? value.schemaVersion : 7,
        categories,
        includeVirtual: value.includeVirtual !== false,
        includeUnclassified: value.includeUnclassified !== false,
        includeGroups: value.includeGroups !== false,
        includeTiles: value.includeTiles !== false,
        includeEchosSpeak: value.includeEchosSpeak !== false
      };
    }
    case 'ama.deviceManagement.stage1Capabilities.v1':
      if (!Array.isArray(value) || value.length > 200) throw new TypeError('invalid_stage1_capabilities');
      return [...new Set(value.map(x => boundedString(x, 'capability', 120)))];
    case 'ama.discoveryPrefixExclusionRules.v1': {
      if (!Array.isArray(value) || value.length > 250) throw new TypeError('invalid_discovery_prefix_rules');
      return value.map((rule, index) => {
        object(rule, `discovery_prefix_rule_${index}`);
        const id = boundedString(rule.id, 'discovery_prefix_rule_id', 80);
        if (typeof rule.prefix !== 'string' || !rule.prefix.trim() || rule.prefix.length > 120) throw new TypeError('invalid_discovery_prefix');
        if (rule.description != null && (typeof rule.description !== 'string' || rule.description.length > 180)) throw new TypeError('invalid_discovery_prefix_description');
        if (rule.enabled != null && typeof rule.enabled !== 'boolean') throw new TypeError('invalid_discovery_prefix_enabled');
        return { id, prefix: rule.prefix.replace(/^\s+/, ''), description: String(rule.description ?? '').trim(), enabled: rule.enabled !== false };
      });
    }
    case 'ama.deviceManagement.stage1SpecialCategories.v1':
      return booleanFields(value, ['includeGroups', 'includeVirtual', 'includeUnclassified', 'includeAlexaNamed', 'includeModeSwitches'], 'special_categories');
    case 'amaConsole.intelligentAssignmentRules.v1': {
      if (!Array.isArray(value) || value.length > 250) throw new TypeError('invalid_assignment_rules');
      return value.map((rule, index) => {
        object(rule, `assignment_rule_${index}`);
        const field = boundedString(rule.field, 'assignment_rule_field', 20);
        if (!['capability', 'driver', 'name'].includes(field)) throw new TypeError('invalid_assignment_rule_field');
        return {
          id: boundedString(rule.id, 'assignment_rule_id', 80),
          name: boundedString(rule.name, 'assignment_rule_name', 120),
          field,
          value: boundedString(rule.value, 'assignment_rule_value', 160),
          type: boundedString(rule.type, 'assignment_rule_type', 80),
          enabled: rule.enabled !== false
        };
      });
    }
    case 'amaConsole.classificationDefaults.v1': {
      object(value, 'classification_defaults');
      const entries = Object.entries(value);
      if (entries.length > 1000) throw new TypeError('too_many_classification_defaults');
      return Object.fromEntries(entries.map(([driver, type]) => [boundedString(driver, 'driver_name', 180), boundedString(type, 'classification_type', 80)]));
    }
    case 'amaConsole.deviceCompatibilityReviews.v1': {
      object(value, 'device_compatibility_reviews');
      const entries = Object.entries(value);
      if (entries.length > 10000) throw new TypeError('too_many_device_compatibility_reviews');
      return Object.fromEntries(entries.map(([deviceId, review]) => {
        object(review, 'device_compatibility_review');
        const normalized = {};
        if (review.fingerprint != null) normalized.fingerprint = boundedString(review.fingerprint, 'review_fingerprint', 4096);
        if (review.primaryReviewed != null) {
          if (typeof review.primaryReviewed !== 'boolean') throw new TypeError('invalid_device_compatibility_review_primaryReviewed');
          normalized.primaryReviewed = review.primaryReviewed;
        }
        if (review.updatedAt != null) normalized.updatedAt = boundedString(review.updatedAt, 'review_updated_at', 48);
        // Older PASS/FAIL review fields are intentionally discarded; only the
        // current human Reviewed confirmation is retained by this release.
        return [boundedString(deviceId, 'review_device_id', 80), normalized];
      }));
    }
    case 'amaConsole.approvedExposureDevices.v1': {
      object(value, 'approved_exposure_devices');
      const entries = Object.entries(value);
      if (entries.length > 10000) throw new TypeError('too_many_approved_exposure_devices');
      return Object.fromEntries(entries.map(([deviceId, approved]) => {
        if (typeof approved !== 'boolean') throw new TypeError('invalid_approved_exposure_device');
        return [boundedString(deviceId, 'approved_exposure_device_id', 80), approved];
      }).filter(([, approved]) => approved === true));
    }
    case 'amaConsole.deviceExposureNames.v1': {
      object(value, 'device_exposure_names');
      const entries = Object.entries(value);
      if (entries.length > 10000) throw new TypeError('too_many_device_exposure_names');
      return Object.fromEntries(entries.map(([deviceId, name]) => [
        boundedString(deviceId, 'exposure_name_device_id', 80),
        boundedString(name, 'alexa_device_name', 128)
      ]));
    }
    case 'amaConsole.deviceExposureCapabilities.v1': {
      object(value, 'device_exposure_capabilities');
      const entries = Object.entries(value);
      if (entries.length > 10000) throw new TypeError('too_many_device_exposure_capabilities');
      const allowed = new Set(['switch', 'brightness', 'contactSensor', 'motionSensor', 'temperatureSensor', 'humiditySensor', 'fan', 'fanSpeed']);
      return Object.fromEntries(entries.map(([deviceId, capabilities]) => {
        if (!Array.isArray(capabilities) || capabilities.length > 16) throw new TypeError('invalid_device_exposure_capabilities');
        const selected = [...new Set(capabilities.map(item => boundedString(item, 'exposure_capability', 80)))];
        if (selected.some(item => !allowed.has(item))) throw new TypeError('unsupported_device_exposure_capability');
        return [boundedString(deviceId, 'exposure_capability_device_id', 80), selected];
      }));
    }
    case 'amaConsole.deviceRooms.v1': {
      object(value, 'device_rooms');
      const entries = Object.entries(value);
      if (entries.length > 10000) throw new TypeError('too_many_device_rooms');
      return Object.fromEntries(entries.map(([deviceId, roomName]) => [
        boundedString(deviceId, 'room_device_id', 80),
        boundedString(roomName, 'room_name', 128)
      ]));
    }
    case 'amaConsole.alexaCapabilityMilestones.v1': {
      object(value, 'alexa_capability_milestones');
      const allowedMilestones = new Set(['adapter', 'exposure', 'reportState', 'changeReport', 'command']);
      const entries = Object.entries(value);
      if (entries.length > 100) throw new TypeError('too_many_capability_milestones');
      return Object.fromEntries(entries.map(([capability, milestones]) => {
        object(milestones, 'capability_milestones');
        const normalized = {};
        for (const [milestone, record] of Object.entries(milestones)) {
          if (!allowedMilestones.has(milestone)) throw new TypeError('invalid_capability_milestone');
          object(record, 'capability_milestone_record');
          if (typeof record.done !== 'boolean') throw new TypeError('invalid_capability_milestone_done');
          const item = { done: record.done };
          if (record.done) item.completedAt = boundedString(record.completedAt, 'capability_milestone_completed_at', 48);
          normalized[milestone] = item;
        }
        return [boundedString(capability, 'capability_key', 80), normalized];
      }));
    }
    case 'amaConsole.stageCompletion.v1': {
      object(value, 'stage_completion');
      const out = {};
      for (const stage of ['discovery', 'preparation', 'exposure']) {
        if (value[stage] != null) out[stage] = boundedString(value[stage], `stage_${stage}_timestamp`, 48);
      }
      return out;
    }
    case 'amaConsole.deviceAssignments.v1': {
      object(value, 'device_assignments');
      const entries = Object.entries(value);
      if (entries.length > 10000) throw new TypeError('too_many_device_assignments');
      return Object.fromEntries(entries.map(([deviceId, assignment]) => {
        object(assignment, 'device_assignment');
        const item = {};
        if (assignment.classification) item.classification = boundedString(assignment.classification, 'device_classification', 80);
        if (assignment.primaryDeviceType) item.primaryDeviceType = boundedString(assignment.primaryDeviceType, 'primary_device_type', 80);
        if (!Object.keys(item).length) throw new TypeError('empty_device_assignment');
        return [boundedString(deviceId, 'hubitat_device_id', 80), item];
      }));
    }
    default: throw new TypeError('unsupported_console_setting');
  }
}

async function readDocument() {
  try {
    const parsed = JSON.parse(await readFile(FILE, 'utf8'));
    return { schemaVersion: 1, updatedAt: parsed.updatedAt || null, settings: parsed.settings && typeof parsed.settings === 'object' && !Array.isArray(parsed.settings) ? parsed.settings : {} };
  } catch (error) {
    if (error.code === 'ENOENT') return { schemaVersion: 1, updatedAt: null, settings: {} };
    throw error;
  }
}
async function writeDocument(document) {
  await mkdir(dirname(FILE), { recursive: true });
  const temp = `${FILE}.${process.pid}.tmp`;
  await writeFile(temp, JSON.stringify(document, null, 2), { mode: 0o600 });
  await rename(temp, FILE);
}
async function mutate(fn) {
  const operation = queue.then(async () => {
    const document = await readDocument();
    const result = await fn(document);
    document.updatedAt = new Date().toISOString();
    await writeDocument(document);
    return result;
  });
  queue = operation.catch(() => {});
  return operation;
}

export const consoleSettingsStore = {
  async get() { return readDocument(); },
  async patch(changes) {
    object(changes, 'settings');
    const entries = Object.entries(changes);
    if (!entries.length || entries.length > ALLOWED_KEYS.size) throw new TypeError('invalid_settings_patch_size');
    return mutate(document => {
      for (const [key, value] of entries) {
        const validated = validateSetting(key, value);
        if (validated === null) delete document.settings[key];
        else document.settings[key] = validated;
      }
      const bytes = Buffer.byteLength(JSON.stringify(document.settings));
      if (bytes > 512 * 1024) throw new TypeError('console_settings_payload_too_large');
      return document;
    });
  }
};
