import { getParentRegistration } from './console-data-store.js';

const ALLOWED_LEVELS = new Set(['info', 'debug', 'trace', 'warn', 'error']);

/** Forward a concise NAS operational message to the registered Hubitat AMA Parent. */
export async function sendParentLog(message, level = 'info', source = 'nas') {
  const text = String(message ?? '').replace(/[\r\n\t]+/g, ' ').trim().slice(0, 500);
  const normalizedLevel = String(level || 'info').toLowerCase();
  if (!text) return { delivered: false, reason: 'empty_message' };
  if (!ALLOWED_LEVELS.has(normalizedLevel)) return { delivered: false, reason: 'invalid_level' };
  try {
    const registration = await getParentRegistration();
    if (!registration?.logUrl) return { delivered: false, reason: 'parent_log_callback_not_registered' };
    const response = await fetch(registration.logUrl, {
      method: 'POST',
      headers: { Accept: 'application/json', 'Content-Type': 'application/json' },
      body: JSON.stringify({ message: text, level: normalizedLevel, source }),
      signal: AbortSignal.timeout(8000)
    });
    const body = await response.json().catch(() => ({}));
    if (!response.ok || body.accepted !== true) {
      return { delivered: false, reason: `parent_log_http_${response.status}`, detail: body.error || body.message || null };
    }
    return { delivered: true, level: normalizedLevel };
  } catch (error) {
    return { delivered: false, reason: String(error?.message || error).slice(0, 300) };
  }
}
