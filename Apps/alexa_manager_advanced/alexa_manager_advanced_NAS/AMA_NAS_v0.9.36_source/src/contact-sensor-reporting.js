import { amaInventory } from './ama-inventory.js';
import { alexaEventGateway } from './alexa-event-gateway.js';

export async function processHubitatStateUpdate(endpointId, body = {}) {
  const { _event = {}, ...state } = body && typeof body === 'object' ? body : {};
  const metadata = {
    timeOfSample: _event.timeOfSample,
    source: _event.source || 'hubitat_device_event',
    cause: _event.cause || 'PHYSICAL_INTERACTION'
  };
  const result = await amaInventory.updateStateDetailed(endpointId, state, metadata);
  if (!result) return null;

  const reportableChange = result.changedProperties.find(item =>
    (['Alexa.ContactSensor', 'Alexa.MotionSensor'].includes(item.namespace) && item.name === 'detectionState') ||
    (item.namespace === 'Alexa.TemperatureSensor' && item.name === 'temperature') ||
    (item.namespace === 'Alexa.HumiditySensor' && item.name === 'relativeHumidity') ||
    (item.namespace === 'Alexa.BrightnessController' && item.name === 'brightness') ||
    (item.namespace === 'Alexa.ColorTemperatureController' && item.name === 'colorTemperatureInKelvin') ||
    (item.namespace === 'Alexa.ColorController' && item.name === 'color') ||
    (item.namespace === 'Alexa.EndpointHealth' && item.name === 'connectivity')
  );
  let changeReport = { ok: false, skipped: true, message: 'No reportable capability state transition occurred.' };
  if (reportableChange && metadata.source === 'hubitat_device_event') {
    const cause = reportableChange.namespace === 'Alexa.EndpointHealth' ? 'PERIODIC_POLL' : metadata.cause;
    changeReport = await alexaEventGateway.sendContactChangeReport(result.device, reportableChange, { cause });
  }
  return { ...result, changeReport };
}
