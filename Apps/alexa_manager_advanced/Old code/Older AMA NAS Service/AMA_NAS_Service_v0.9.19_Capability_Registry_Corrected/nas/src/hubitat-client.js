import { config } from './config.js';

// Hubitat's local runmethod endpoint is used directly by the NAS. This removes
// the retired Parent authorization selector from Alexa command execution.
function hubitatRunMethodUrl() {
  const inventoryUrl = new URL(config.hubitatDevicesUrl);
  return `${inventoryUrl.origin}/device/runmethod`;
}

export async function sendHubitatCommand(device, command, capability = 'switch') {
  if (!device || device.backend !== 'hubitat' || !/^[A-Za-z0-9_-]{1,64}$/.test(String(device.hubitatDeviceId || ''))) {
    throw new Error('Hubitat command target is not configured');
  }
  if (capability !== 'switch' || !['ON', 'OFF'].includes(String(command).toUpperCase())) {
    throw new Error(`Unsupported direct Hubitat command: ${capability}.${command}`);
  }
  const response = await fetch(hubitatRunMethodUrl(), {
    method: 'POST',
    headers: { Accept: 'application/json', 'Content-Type': 'application/json' },
    body: JSON.stringify({ id: String(device.hubitatDeviceId), method: String(command).toLowerCase(), args: [] }),
    signal: AbortSignal.timeout(8000)
  });
  if (!response.ok) throw new Error(`Hubitat runmethod returned HTTP ${response.status}`);
  return true;
}
