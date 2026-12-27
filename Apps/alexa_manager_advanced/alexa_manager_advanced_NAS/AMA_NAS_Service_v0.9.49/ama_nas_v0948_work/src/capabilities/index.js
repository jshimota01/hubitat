/**
 * AMA Alexa capability adapter registry.
 *
 * Alexa interface semantics live here, on the NAS. Hubitat reports its own
 * native attribute names; the Parent translates those into this registry's
 * normalized state contract. New Alexa capabilities are added as adapters,
 * without changing the central directive router.
 */
const isoNow = () => new Date().toISOString();

function normalizeScale(value) {
  const scale = String(value ?? '').trim().toUpperCase().replace(/°/g, '');
  if (['F', 'FAHRENHEIT'].includes(scale)) return 'FAHRENHEIT';
  if (['C', 'CELSIUS'].includes(scale)) return 'CELSIUS';
  return null;
}
function normalizeTemperature(state) {
  const raw = state?.temperature && typeof state.temperature === 'object'
    ? state.temperature.value : (state?.temperatureValue ?? state?.temperature);
  const scaleRaw = state?.temperature && typeof state.temperature === 'object'
    ? state.temperature.scale : (state?.temperatureScale ?? state?.scale ?? state?.unit);
  const value = Number(raw);
  const scale = normalizeScale(scaleRaw);
  return Number.isFinite(value) && scale ? { temperature: { value, scale } } : {};
}
function normalizeHumidity(state) {
  const raw = state?.relativeHumidity ?? state?.humidity;
  const value = Number(raw);
  return Number.isFinite(value) && value >= 0 && value <= 100 ? { relativeHumidity: value } : {};
}
function normalizeBrightness(state) {
  const raw = state?.brightness ?? state?.level;
  const value = Number(raw);
  return Number.isFinite(value) && value >= 0 && value <= 100 ? { brightness: Math.round(value) } : {};
}
function normalizeColorTemperature(state) {
  const raw = state?.colorTemperatureInKelvin ?? state?.colorTemperature;
  const value = Number(raw);
  return Number.isFinite(value) && value >= 1000 && value <= 10000
    ? { colorTemperatureInKelvin: Math.round(value) } : {};
}
function normalizeColor(state) {
  const raw = state?.color ?? state;
  const hue = Number(raw?.hue);
  const saturation = Number(raw?.saturation);
  const brightness = Number(raw?.brightness ?? raw?.level);
  if (![hue, saturation, brightness].every(Number.isFinite)) return {};
  if (hue < 0 || hue > 360 || saturation < 0 || saturation > 1 || brightness < 0 || brightness > 1) return {};
  return { color: { hue, saturation, brightness } };
}
const COLOR_TEMPERATURE_MIN = 1000;
const COLOR_TEMPERATURE_MAX = 10000;
const COLOR_TEMPERATURE_STEP = 500;
function normalizeTransitionTime(payload) {
  if (payload?.transitionTimeInMilliseconds == null) return undefined;
  const value = Number(payload.transitionTimeInMilliseconds);
  return Number.isFinite(value) && value >= 0 && value <= 600000 ? Math.round(value) : undefined;
}
const BUTTON_EVENT_DEFINITIONS = Object.freeze({
  pushableButton: { attribute: 'pushed', eventId: button => `Button.SinglePush.${button}`, assetId: 'Alexa.Button.SinglePush' },
  holdableButton: { attribute: 'held', eventId: button => `Button.LongPush.${button}`, assetId: 'Alexa.Button.LongPush' },
  doubleTapableButton: { attribute: 'doubleTapped', eventId: button => `Button.DoubleTap.${button}`, assetId: 'Alexa.Gestures.DoubleTap' }
});
function buttonFriendlyName(button) {
  const assets = ['Alexa.Button.MainButton','Alexa.Button.SecondButton','Alexa.Button.ThirdButton','Alexa.Button.FourthButton',
    'Alexa.Button.FifthButton','Alexa.Button.SixthButton','Alexa.Button.SeventhButton','Alexa.Button.EighthButton'];
  return assets[button - 1] || null;
}
function buttonCountFor(device) {
  const value = Number(device?.buttonCount ?? device?.exposureConfiguration?.buttonCount ?? 1);
  return Number.isInteger(value) && value >= 1 ? Math.min(value, 32) : 1;
}

const THERMOSTAT_MODE_MAP = Object.freeze({
  off: 'OFF', heat: 'HEAT', cool: 'COOL', auto: 'AUTO',
  emergencyheat: 'EM_HEAT', 'emergency heat': 'EM_HEAT'
});
function thermostatModeToAlexa(value) { return THERMOSTAT_MODE_MAP[String(value ?? '').trim().toLowerCase()] || null; }
function thermostatModeToHubitat(value) { return ({ OFF:'off', HEAT:'heat', COOL:'cool', AUTO:'auto', EM_HEAT:'emergencyHeat' })[String(value ?? '').trim().toUpperCase()] || null; }
function thermostatScale(value) { return normalizeScale(value); }
function thermostatTemperature(value, fallbackScale) {
  if (value == null) return null;
  const raw = typeof value === 'object' ? value.value : value;
  const scale = thermostatScale(typeof value === 'object' ? value.scale : fallbackScale);
  const number = Number(raw);
  return Number.isFinite(number) && scale ? { value: number, scale } : null;
}
function deviceThermostatModes(device) {
  let raw = device?.currentValues?.supportedThermostatModes;
  if (typeof raw === 'string') { try { raw = JSON.parse(raw); } catch { raw = null; } }
  if (!Array.isArray(raw)) raw = ['off', 'heat', 'cool', 'auto'];
  const modes = [...new Set(raw.map(thermostatModeToAlexa).filter(Boolean))];
  return modes.length ? modes : ['OFF', 'HEAT', 'COOL', 'AUTO'];
}
function normalizeThermostatState(state) {
  const result = {};
  const scale = state?.thermostatScale ?? state?.temperatureScale ?? state?.scale ?? state?.unit;
  const lower = thermostatTemperature(state?.lowerSetpoint ?? state?.heatingSetpoint, scale);
  const upper = thermostatTemperature(state?.upperSetpoint ?? state?.coolingSetpoint, scale);
  if (lower) result.lowerSetpoint = lower;
  if (upper) result.upperSetpoint = upper;
  // Hubitat dashboard-facing thermostatMode is authoritative for Alexa presentation.
  // Some supported drivers intentionally keep this at 'auto' while exposing the
  // actual operating mode separately as physicalThermostatMode.
  const mode = thermostatModeToAlexa(state?.thermostatMode ?? state?.physicalThermostatMode);
  if (mode) result.thermostatMode = mode;
  const operating = String(state?.thermostatOperatingState ?? '').trim().toUpperCase();
  if (operating) result.thermostatOperatingState = operating;
  return result;
}
function thermostatSetpointFromPayload(value, fallbackScale, isDelta = false) {
  const parsed = thermostatTemperature(value, fallbackScale);
  if (!parsed || !fallbackScale) return parsed;
  const targetScale = normalizeScale(fallbackScale);
  if (parsed.scale === targetScale) return parsed;
  let converted;
  if (isDelta) converted = targetScale === 'CELSIUS' ? parsed.value * 5 / 9 : parsed.value * 9 / 5;
  else converted = targetScale === 'CELSIUS' ? (parsed.value - 32) * 5 / 9 : parsed.value * 9 / 5 + 32;
  return { value: Math.round(converted * 100) / 100, scale: targetScale };
}

const FAN_SPEED_TO_RANGE = Object.freeze({ low: 1, 'medium-low': 2, medium: 3, 'medium-high': 4, high: 5 });
function fanSpeedToRange(value) { return FAN_SPEED_TO_RANGE[String(value ?? '').trim().toLowerCase()] ?? null; }
function rangeToFanSpeed(value) { const n = Math.round(Number(value)); return Object.keys(FAN_SPEED_TO_RANGE).find(key => FAN_SPEED_TO_RANGE[key] === n) || null; }

export const capabilityAdapters = Object.freeze({
  switch: Object.freeze({
    key: 'switch', interfaces: ['Alexa.PowerController'], displayCategories: ['SWITCH'],
    discovery: () => ({ type: 'AlexaInterface', interface: 'Alexa.PowerController', version: '3',
      properties: { supported: [{ name: 'powerState' }], proactivelyReported: false, retrievable: true } }),
    commands: Object.freeze({ 'Alexa.PowerController': Object.freeze({
      TurnOn: () => ({ command: 'ON', state: { powerState: 'ON' } }),
      TurnOff: () => ({ command: 'OFF', state: { powerState: 'OFF' } })
    }) }),
    normalizeState: state => {
      const value = state?.powerState ?? state?.switch;
      if (String(value ?? '').toLowerCase() === 'on') return { powerState: 'ON' };
      if (String(value ?? '').toLowerCase() === 'off') return { powerState: 'OFF' };
      // Partial sensor events must never fabricate OFF and overwrite Switch state.
      return {};
    },
    report: state => [{ namespace: 'Alexa.PowerController', name: 'powerState', value: state.powerState || 'OFF' }]
  }),
  fan: Object.freeze({
    key: 'fan', interfaces: ['Alexa.PowerController'], displayCategories: ['FAN'],
    discovery: () => ({ type: 'AlexaInterface', interface: 'Alexa.PowerController', version: '3',
      properties: { supported: [{ name: 'powerState' }], proactivelyReported: false, retrievable: true } }),
    commands: Object.freeze({ 'Alexa.PowerController': Object.freeze({
      TurnOn: () => ({ command: 'ON', state: { powerState: 'ON' } }),
      TurnOff: () => ({ command: 'OFF', state: { powerState: 'OFF' } })
    }) }),
    normalizeState: state => {
      const value = state?.powerState ?? state?.switch;
      if (String(value ?? '').toLowerCase() === 'on') return { powerState: 'ON' };
      if (String(value ?? '').toLowerCase() === 'off') return { powerState: 'OFF' };
      return {};
    },
    report: state => [{ namespace: 'Alexa.PowerController', name: 'powerState', value: state.powerState || 'OFF' }]
  }),
  brightness: Object.freeze({
    key: 'brightness', interfaces: ['Alexa.BrightnessController'], displayCategories: ['LIGHT'],
    discovery: ({ eventGatewayAuthorized = false } = {}) => ({ type: 'AlexaInterface', interface: 'Alexa.BrightnessController', version: '3',
      properties: { supported: [{ name: 'brightness' }], proactivelyReported: eventGatewayAuthorized === true, retrievable: true } }),
    commands: Object.freeze({ 'Alexa.BrightnessController': Object.freeze({
      SetBrightness: payload => {
        const brightness = Number(payload?.brightness);
        if (!Number.isInteger(brightness) || brightness < 0 || brightness > 100) return null;
        const transitionTimeInMilliseconds = normalizeTransitionTime(payload);
        return { command: brightness, ...(transitionTimeInMilliseconds === undefined ? {} : { transitionTimeInMilliseconds }),
          state: { brightness, powerState: brightness === 0 ? 'OFF' : 'ON' } };
      },
      AdjustBrightness: (payload, state) => {
        const delta = Number(payload?.brightnessDelta);
        const current = Number(state?.brightness);
        if (!Number.isFinite(delta) || !Number.isFinite(current)) return null;
        const brightness = Math.max(0, Math.min(100, Math.round(current + delta)));
        const transitionTimeInMilliseconds = normalizeTransitionTime(payload);
        return { command: brightness, ...(transitionTimeInMilliseconds === undefined ? {} : { transitionTimeInMilliseconds }),
          state: { brightness, powerState: brightness === 0 ? 'OFF' : 'ON' } };
      }
    }) }),
    normalizeState: normalizeBrightness,
    report: state => Number.isFinite(Number(state.brightness)) ? [{ namespace: 'Alexa.BrightnessController', name: 'brightness', value: Number(state.brightness) }] : []
  }),
  color: Object.freeze({
    key: 'color', interfaces: ['Alexa.ColorController'], displayCategories: ['LIGHT'],
    discovery: ({ eventGatewayAuthorized = false } = {}) => ({ type: 'AlexaInterface', interface: 'Alexa.ColorController', version: '3',
      properties: { supported: [{ name: 'color' }], proactivelyReported: eventGatewayAuthorized === true, retrievable: true } }),
    commands: Object.freeze({ 'Alexa.ColorController': Object.freeze({
      SetColor: payload => {
        const color = normalizeColor(payload);
        if (!color.color) return null;
        const hubitatColor = { hue: Math.round(color.color.hue / 3.6), saturation: Math.round(color.color.saturation * 100), level: Math.round(color.color.brightness * 100) };
        return { command: hubitatColor, state: color };
      }
    }) }),
    normalizeState: normalizeColor,
    report: state => state.color ? [{ namespace: 'Alexa.ColorController', name: 'color', value: state.color }] : []
  }),
  colorTemperature: Object.freeze({
    key: 'colorTemperature', interfaces: ['Alexa.ColorTemperatureController'], displayCategories: ['LIGHT'],
    discovery: ({ eventGatewayAuthorized = false } = {}) => ({ type: 'AlexaInterface', interface: 'Alexa.ColorTemperatureController', version: '3',
      properties: { supported: [{ name: 'colorTemperatureInKelvin' }], proactivelyReported: eventGatewayAuthorized === true, retrievable: true } }),
    commands: Object.freeze({ 'Alexa.ColorTemperatureController': Object.freeze({
      SetColorTemperature: payload => {
        const value = Number(payload?.colorTemperatureInKelvin);
        if (!Number.isInteger(value) || value < COLOR_TEMPERATURE_MIN || value > COLOR_TEMPERATURE_MAX) return null;
        return { command: value, state: { colorTemperatureInKelvin: value } };
      },
      IncreaseColorTemperature: (_payload, state) => {
        const current = Number(state?.colorTemperatureInKelvin);
        if (!Number.isFinite(current)) return null;
        const value = Math.min(COLOR_TEMPERATURE_MAX, Math.round(current + COLOR_TEMPERATURE_STEP));
        return { command: value, state: { colorTemperatureInKelvin: value } };
      },
      DecreaseColorTemperature: (_payload, state) => {
        const current = Number(state?.colorTemperatureInKelvin);
        if (!Number.isFinite(current)) return null;
        const value = Math.max(COLOR_TEMPERATURE_MIN, Math.round(current - COLOR_TEMPERATURE_STEP));
        return { command: value, state: { colorTemperatureInKelvin: value } };
      }
    }) }),
    normalizeState: normalizeColorTemperature,
    report: state => Number.isFinite(Number(state.colorTemperatureInKelvin))
      ? [{ namespace: 'Alexa.ColorTemperatureController', name: 'colorTemperatureInKelvin', value: Number(state.colorTemperatureInKelvin) }] : []
  }),
  fanSpeed: Object.freeze({
    key: 'fanSpeed', interfaces: ['Alexa.RangeController'], displayCategories: ['FAN'],
    discovery: () => ({ type: 'AlexaInterface', interface: 'Alexa.RangeController', instance: 'Fan.Speed', version: '3',
      properties: { supported: [{ name: 'rangeValue' }], proactivelyReported: false, retrievable: true, nonControllable: false },
      capabilityResources: { friendlyNames: [{ '@type': 'asset', value: { assetId: 'Alexa.Setting.FanSpeed' } }] },
      configuration: { supportedRange: { minimumValue: 1, maximumValue: 5, precision: 1 }, presets: [
        { rangeValue: 1, presetResources: { friendlyNames: [{ '@type': 'asset', value: { assetId: 'Alexa.Value.Low' } }] } },
        { rangeValue: 3, presetResources: { friendlyNames: [{ '@type': 'asset', value: { assetId: 'Alexa.Value.Medium' } }] } },
        { rangeValue: 5, presetResources: { friendlyNames: [{ '@type': 'asset', value: { assetId: 'Alexa.Value.High' } }] } }
      ] } }),
    commands: Object.freeze({ 'Alexa.RangeController': Object.freeze({
      SetRangeValue: payload => { const speed = rangeToFanSpeed(payload?.rangeValue); return speed ? ({ command: speed, state: { fanSpeed: { rangeValue: Number(payload.rangeValue) } } }) : null; },
      AdjustRangeValue: (payload, state) => { const current = Number(state?.fanSpeed?.rangeValue || 1); const value = Math.max(1, Math.min(5, current + Number(payload?.rangeValueDelta || 0))); const speed = rangeToFanSpeed(value); return speed ? ({ command: speed, state: { fanSpeed: { rangeValue: value } } }) : null; }
    }) }),
    normalizeState: state => {
      const raw = state?.fanSpeed?.rangeValue ?? state?.fanSpeed?.speed ?? state?.speed;
      if (typeof raw === 'number' && Number.isFinite(raw) && raw >= 1 && raw <= 5) return { fanSpeed: { rangeValue: raw } };
      const mapped = fanSpeedToRange(raw);
      return mapped == null ? {} : { fanSpeed: { rangeValue: mapped } };
    },
    report: state => Number.isFinite(Number(state.fanSpeed?.rangeValue)) ? [{ namespace: 'Alexa.RangeController', instance: 'Fan.Speed', name: 'rangeValue', value: Number(state.fanSpeed.rangeValue) }] : []
  }),
  thermostat: Object.freeze({
    key: 'thermostat', interfaces: ['Alexa.ThermostatController'], displayCategories: ['THERMOSTAT'],
    discovery: ({ device, eventGatewayAuthorized = false } = {}) => ({ type: 'AlexaInterface', interface: 'Alexa.ThermostatController', version: '3.2',
      properties: { supported: [{ name: 'lowerSetpoint' }, { name: 'upperSetpoint' }, { name: 'thermostatMode' }],
        proactivelyReported: eventGatewayAuthorized === true, retrievable: true },
      configuration: { supportedModes: deviceThermostatModes(device) } }),
    commands: Object.freeze({ 'Alexa.ThermostatController': Object.freeze({
      SetTargetTemperature: (payload, state) => {
        if (payload?.holdUntil || payload?.schedule) return null;
        const mode = state?.thermostatMode || 'AUTO';
        const command = {}; const next = {};
        const lower = thermostatSetpointFromPayload(payload?.lowerSetpoint, state?.lowerSetpoint?.scale || state?.upperSetpoint?.scale);
        const upper = thermostatSetpointFromPayload(payload?.upperSetpoint, state?.upperSetpoint?.scale || state?.lowerSetpoint?.scale);
        const target = thermostatSetpointFromPayload(payload?.targetSetpoint, state?.lowerSetpoint?.scale || state?.upperSetpoint?.scale);
        if (lower) { command.heatingSetpoint = lower.value; next.lowerSetpoint = lower; }
        if (upper) { command.coolingSetpoint = upper.value; next.upperSetpoint = upper; }
        if (target) {
          if (mode === 'COOL' || (mode === 'AUTO' && state?.thermostatOperatingState === 'COOLING')) { command.coolingSetpoint = target.value; next.upperSetpoint = target; }
          else { command.heatingSetpoint = target.value; next.lowerSetpoint = target; }
        }
        if (!Object.keys(command).length) return null;
        return { command, state: next };
      },
      AdjustTargetTemperature: (payload, state) => {
        const delta = thermostatSetpointFromPayload(payload?.targetSetpointDelta, state?.lowerSetpoint?.scale || state?.upperSetpoint?.scale, true);
        if (!delta) return null;
        const mode = state?.thermostatMode || 'AUTO';
        const useCooling = mode === 'COOL' || (mode === 'AUTO' && state?.thermostatOperatingState === 'COOLING');
        const current = useCooling ? state?.upperSetpoint : state?.lowerSetpoint;
        if (!current || current.scale !== delta.scale) return null;
        const value = Math.round((current.value + delta.value) * 100) / 100;
        const next = { value, scale: current.scale };
        return { command: useCooling ? { coolingSetpoint: value } : { heatingSetpoint: value },
          state: useCooling ? { upperSetpoint: next } : { lowerSetpoint: next } };
      },
      SetThermostatMode: (payload, state, device) => {
        const mode = thermostatModeToHubitat(payload?.thermostatMode?.value);
        if (!mode || !deviceThermostatModes(device).includes(thermostatModeToAlexa(mode))) return null;
        return { command: { thermostatMode: mode }, state: { thermostatMode: thermostatModeToAlexa(mode) } };
      }
    }) }),
    normalizeState: normalizeThermostatState,
    report: state => {
      const items = [];
      if (state.lowerSetpoint) items.push({ namespace: 'Alexa.ThermostatController', name: 'lowerSetpoint', value: state.lowerSetpoint });
      if (state.upperSetpoint) items.push({ namespace: 'Alexa.ThermostatController', name: 'upperSetpoint', value: state.upperSetpoint });
      if (state.thermostatMode) items.push({ namespace: 'Alexa.ThermostatController', name: 'thermostatMode', value: state.thermostatMode });
      return items;
    }
  }),
  pushableButton: Object.freeze({
    key: 'pushableButton', interfaces: ['Alexa.SimpleEventSource'], displayCategories: ['REMOTE'],
    discovery: () => null, normalizeState: () => ({}), report: () => [],
    eventDefinition: BUTTON_EVENT_DEFINITIONS.pushableButton
  }),
  holdableButton: Object.freeze({
    key: 'holdableButton', interfaces: ['Alexa.SimpleEventSource'], displayCategories: ['REMOTE'],
    discovery: () => null, normalizeState: () => ({}), report: () => [],
    eventDefinition: BUTTON_EVENT_DEFINITIONS.holdableButton
  }),
  doubleTapableButton: Object.freeze({
    key: 'doubleTapableButton', interfaces: ['Alexa.SimpleEventSource'], displayCategories: ['REMOTE'],
    discovery: () => null, normalizeState: () => ({}), report: () => [],
    eventDefinition: BUTTON_EVENT_DEFINITIONS.doubleTapableButton
  }),
  contactSensor: Object.freeze({
    key: 'contactSensor', interfaces: ['Alexa.ContactSensor'], displayCategories: ['CONTACT_SENSOR'],
    discovery: () => ({ type: 'AlexaInterface', interface: 'Alexa.ContactSensor', version: '3',
      properties: { supported: [{ name: 'detectionState' }], proactivelyReported: true, retrievable: true } }),
    normalizeState: state => {
      const value = state?.contactSensor?.detectionState ?? state?.contactDetectionState;
      return ['DETECTED', 'NOT_DETECTED'].includes(value) ? { contactSensor: { detectionState: value } } : {};
    },
    report: state => state.contactSensor?.detectionState ? [{ namespace: 'Alexa.ContactSensor', name: 'detectionState', value: state.contactSensor.detectionState }] : []
  }),
  motionSensor: Object.freeze({
    key: 'motionSensor', interfaces: ['Alexa.MotionSensor'], displayCategories: ['MOTION_SENSOR'],
    discovery: () => ({ type: 'AlexaInterface', interface: 'Alexa.MotionSensor', version: '3',
      properties: { supported: [{ name: 'detectionState' }], proactivelyReported: true, retrievable: true } }),
    normalizeState: state => {
      const value = state?.motionSensor?.detectionState ?? state?.motionDetectionState;
      return ['DETECTED', 'NOT_DETECTED'].includes(value) ? { motionSensor: { detectionState: value } } : {};
    },
    report: state => state.motionSensor?.detectionState ? [{ namespace: 'Alexa.MotionSensor', name: 'detectionState', value: state.motionSensor.detectionState }] : []
  }),
  temperatureSensor: Object.freeze({
    key: 'temperatureSensor', interfaces: ['Alexa.TemperatureSensor'], displayCategories: ['TEMPERATURE_SENSOR'],
    discovery: () => ({ type: 'AlexaInterface', interface: 'Alexa.TemperatureSensor', version: '3',
      properties: { supported: [{ name: 'temperature' }], proactivelyReported: true, retrievable: true } }),
    normalizeState: normalizeTemperature,
    report: state => state.temperature ? [{ namespace: 'Alexa.TemperatureSensor', name: 'temperature', value: state.temperature }] : []
  }),
  humiditySensor: Object.freeze({
    key: 'humiditySensor', interfaces: ['Alexa.HumiditySensor'], displayCategories: ['TEMPERATURE_SENSOR'],
    discovery: () => ({ type: 'AlexaInterface', interface: 'Alexa.HumiditySensor', version: '3',
      properties: { supported: [{ name: 'relativeHumidity' }], proactivelyReported: true, retrievable: true } }),
    normalizeState: normalizeHumidity,
    report: state => state.relativeHumidity != null ? [{ namespace: 'Alexa.HumiditySensor', name: 'relativeHumidity', value: state.relativeHumidity }] : []
  })
});

export function normalizeCapabilityKeys(input) {
  const values = Array.isArray(input) ? input : (typeof input === 'string' ? [input] : []);
  const aliases = new Map([
    ['switch', 'switch'], ['alexapowercontroller', 'switch'], ['thermostat', 'thermostat'], ['alexathermostatcontroller', 'thermostat'], ['switchlevel', 'brightness'], ['brightness', 'brightness'], ['alexabrightnesscontroller', 'brightness'], ['fan', 'fan'], ['fanpower', 'fan'], ['fancontrol', 'fanSpeed'], ['fanspeed', 'fanSpeed'], ['fan_speed', 'fanSpeed'],
    ['colorcontrol', 'color'], ['color', 'color'], ['alexacolorcontroller', 'color'],
    ['colortemperature', 'colorTemperature'], ['colortemperaturecontroller', 'colorTemperature'], ['alexacolortemperaturecontroller', 'colorTemperature'],
    ['contact', 'contactSensor'], ['contactsensor', 'contactSensor'], ['alexacontactsensor', 'contactSensor'],
    ['motion', 'motionSensor'], ['motionsensor', 'motionSensor'], ['alexamotionsensor', 'motionSensor'],
    ['temperature', 'temperatureSensor'], ['temperaturemeasurement', 'temperatureSensor'], ['temperaturesensor', 'temperatureSensor'], ['alexatemperaturesensor', 'temperatureSensor'],
    ['humidity', 'humiditySensor'], ['humiditymeasurement', 'humiditySensor'], ['relativehumiditymeasurement', 'humiditySensor'], ['humiditysensor', 'humiditySensor'], ['alexahumiditysensor', 'humiditySensor'],
    ['pushablebutton', 'pushableButton'], ['holdablebutton', 'holdableButton'], ['doubletapablebutton', 'doubleTapableButton']
  ]);
  return [...new Set(values.map(value => aliases.get(String(value).trim().toLowerCase())).filter(Boolean))];
}

export function getDeviceCapabilityKeys(device) {
  const keys = normalizeCapabilityKeys(device?.capabilities);
  // A Hubitat Thermostat also exposes its ambient temperature through Alexa.TemperatureSensor.
  // This is an interface dependency, not a second user-selected device function.
  if (keys.includes('thermostat') && !keys.includes('temperatureSensor')) keys.push('temperatureSensor');
  // v0.8.7 compatibility: only records with no capability field at all default to Switch.
  const hasExplicitCapabilities = Array.isArray(device?.capabilities)
    ? device.capabilities.length > 0
    : (typeof device?.capabilities === 'string' && device.capabilities.trim().length > 0);
  return keys.length ? keys : (hasExplicitCapabilities ? [] : ['switch']);
}

export function getDefaultDisplayCategories(capabilities) {
  const keys = normalizeCapabilityKeys(capabilities);
  const categories = [...new Set(keys.flatMap(key => capabilityAdapters[key]?.displayCategories || []))];
  if (keys.some(key => key in BUTTON_EVENT_DEFINITIONS)) return ['REMOTE'];
  if (keys.includes('thermostat')) return ['THERMOSTAT'];
  if (keys.includes('brightness') || keys.includes('colorTemperature') || keys.includes('color')) return ['LIGHT'];
  return categories.length ? categories : ['SWITCH'];
}

export function getDiscoveryCapabilities(device, { eventGatewayAuthorized = false } = {}) {
  const result = [{ type: 'AlexaInterface', interface: 'Alexa', version: '3' }];
  for (const key of getDeviceCapabilityKeys(device)) {
    const adapter = capabilityAdapters[key];
    if (!adapter) continue;
    const declared = adapter.discovery({ eventGatewayAuthorized, device });
    if (declared) {
      if (['contactSensor', 'motionSensor', 'temperatureSensor', 'humiditySensor'].includes(key)) {
        declared.properties = { ...declared.properties, proactivelyReported: eventGatewayAuthorized === true };
      }
      result.push(declared);
    }
  }
  const buttonKeys = getDeviceCapabilityKeys(device).filter(key => BUTTON_EVENT_DEFINITIONS[key]);
  if (buttonKeys.length) {
    const count = buttonCountFor(device);
    for (let button = 1; button <= count; button += 1) {
      const instance = Array.isArray(device.buttonInstances) ? device.buttonInstances[button - 1] : null;
      if (typeof instance !== 'string' || !instance) continue;
      const supportedEvents = buttonKeys.map(key => {
        const definition = BUTTON_EVENT_DEFINITIONS[key];
        return { id: definition.eventId(button), friendlyNames: [{ '@type': 'asset', value: { assetId: definition.assetId } }] };
      });
      const assetId = buttonFriendlyName(button);
      result.push({ type: 'AlexaInterface', interface: 'Alexa.SimpleEventSource', instance, version: '1.0', properties: {},
        capabilityResources: { friendlyNames: assetId ? [{ '@type': 'asset', value: { assetId } }] : [{ '@type': 'text', value: { text: `Button ${button}`, locale: 'en-US' } }] },
        configuration: { supportedEvents } });
    }
  }
  const healthReportingAvailable = eventGatewayAuthorized === true && getDeviceCapabilityKeys(device).includes('contactSensor') && Boolean(device?.connectivity);
  result.push({ type: 'AlexaInterface', interface: 'Alexa.EndpointHealth', version: '3',
    properties: { supported: [{ name: 'connectivity' }], proactivelyReported: healthReportingAvailable, retrievable: true } });
  return result;
}

export function normalizeDeviceState(device, state = device) {
  const normalized = {};
  const connectivity = state?.connectivity?.value ?? state?.connectivity;
  if (['OK', 'UNREACHABLE'].includes(String(connectivity ?? '').toUpperCase())) {
    normalized.connectivity = { value: String(connectivity).toUpperCase() };
  }
  const keys = getDeviceCapabilityKeys(device);
  const sensorKeys = keys.filter(key => key === 'contactSensor' || key === 'motionSensor');
  for (const key of keys) {
    const adapter = capabilityAdapters[key];
    if (!adapter) continue;
    let capabilityState = state;
    if (sensorKeys.length === 1 && state?.detectionState != null && state?.contactSensor == null && state?.motionSensor == null && state?.contactDetectionState == null && state?.motionDetectionState == null) {
      capabilityState = { ...state, [key]: { detectionState: state.detectionState } };
    }
    Object.assign(normalized, adapter.normalizeState(capabilityState));
  }
  return normalized;
}

function propertySample(device, item) {
  const key = `${item.namespace}.${item.name}`;
  const sample = device?.propertySamples?.[key] || {};
  return {
    timeOfSample: sample.timeOfSample || device?.createdAt || device?.updatedAt || isoNow(),
    uncertaintyInMilliseconds: Number.isFinite(Number(sample.uncertaintyInMilliseconds))
      ? Number(sample.uncertaintyInMilliseconds) : 0
  };
}

export function getReportProperties(device, selectedCapabilities = null) {
  const state = normalizeDeviceState(device);
  const properties = [];
  const selected = selectedCapabilities ? new Set(selectedCapabilities) : null;
  for (const key of getDeviceCapabilityKeys(device)) {
    if (selected && !selected.has(key)) continue;
    const adapter = capabilityAdapters[key];
    if (!adapter) continue;
    for (const item of adapter.report(state)) properties.push({ ...item, ...propertySample(device, item) });
  }
  const health = { namespace: 'Alexa.EndpointHealth', name: 'connectivity', value: state.connectivity || { value: 'OK' } };
  properties.push({ ...health, ...propertySample(device, health) });
  return properties;
}

export function resolveCommand(device, namespace, name, payload = {}) {
  for (const key of getDeviceCapabilityKeys(device)) {
    const commandFactory = capabilityAdapters[key]?.commands?.[namespace]?.[name];
    if (typeof commandFactory === 'function') { const result = commandFactory(payload, normalizeDeviceState(device), device); return result ? { capability: key, ...result } : null; }
  }
  return null;
}

// Sanitized implementation inventory for the Console. This is derived from the
// actual adapter registry, not a second hand-maintained capability catalog.
export function getCapabilityRegistry() {
  return Object.values(capabilityAdapters).map(adapter => ({
    key: adapter.key, interfaces: [...adapter.interfaces],
    discoveryImplemented: typeof adapter.discovery === 'function',
    stateNormalizationImplemented: typeof adapter.normalizeState === 'function',
    reportStateImplemented: typeof adapter.report === 'function',
    eventImplemented: Boolean(adapter.eventDefinition),
    commandNamespaces: Object.keys(adapter.commands || {})
  }));
}

export function resolveButtonEvent(capability, buttonNumber) {
  const definition = BUTTON_EVENT_DEFINITIONS[capability];
  const button = Number(buttonNumber);
  if (!definition || !Number.isInteger(button) || button < 1 || button > 32) return null;
  return { attribute: definition.attribute, eventId: definition.eventId(button) };
}
export function isButtonCapability(capability) { return Object.prototype.hasOwnProperty.call(BUTTON_EVENT_DEFINITIONS, capability); }
