/**
 * Hubitat command adapter. All device execution is delegated to the registered
 * Hubitat Parent callback; the NAS does not call Hubitat runmethod directly.
 */
export async function sendHubitatCommand(device, command, capability = 'switch', options = {}) {
  if (!device || device.backend !== 'hubitat' || !/^[A-Za-z0-9_-]{1,64}$/.test(String(device.hubitatDeviceId || '')) ||
      typeof device.commandUrl !== 'string' || !device.commandUrl) {
    throw new Error('Hubitat Parent command callback is not configured');
  }
  const normalizedCapability = String(capability || 'switch');
  const normalizedCommand = String(command || '').toUpperCase();
  if (normalizedCapability === 'switch' || normalizedCapability === 'fan') {
    if (!['ON', 'OFF'].includes(normalizedCommand)) throw new Error(`Unsupported command: ${normalizedCapability}.${command}`);
  } else if (normalizedCapability === 'fanSpeed') {
    if (!['LOW', 'MEDIUM-LOW', 'MEDIUM', 'MEDIUM-HIGH', 'HIGH'].includes(normalizedCommand)) throw new Error(`Unsupported fan speed: ${command}`);
  } else if (normalizedCapability === 'brightness') {
    const level = Number(command);
    if (!Number.isInteger(level) || level < 0 || level > 100) throw new Error(`Unsupported brightness level: ${command}`);
  } else {
    throw new Error(`Unsupported Parent command capability: ${normalizedCapability}`);
  }
  const response = await fetch(device.commandUrl, {
    method: 'POST',
    headers: { Accept: 'application/json', 'Content-Type': 'application/json' },
    body: JSON.stringify({ endpointId: device.endpointId, hubitatDeviceId: String(device.hubitatDeviceId), capability: normalizedCapability, command: normalizedCapability === 'brightness' ? Number(command) : normalizedCommand, ...(normalizedCapability === 'brightness' && Number.isFinite(Number(options.transitionTimeInMilliseconds)) && Number(options.transitionTimeInMilliseconds) > 0 ? { transitionTimeInMilliseconds: Number(options.transitionTimeInMilliseconds) } : {}) }),
    signal: AbortSignal.timeout(8000)
  });
  if (!response.ok) throw new Error(`Hubitat Parent command callback returned HTTP ${response.status}`);
  return true;
}
