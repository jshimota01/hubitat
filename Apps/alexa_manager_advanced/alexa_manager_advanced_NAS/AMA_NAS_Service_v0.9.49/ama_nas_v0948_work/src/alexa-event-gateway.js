import { randomUUID } from 'node:crypto';
import { config } from './config.js';
import { alexaEventTokenStore } from './alexa-event-token-store.js';
import { getReportProperties, getDiscoveryCapabilities, resolveButtonEvent, isButtonCapability } from './capabilities/index.js';
import { log } from './logger.js';

const LWA_TOKEN_URL = 'https://api.amazon.com/auth/o2/token';
const validCauses = new Set(['APP_INTERACTION', 'PERIODIC_POLL', 'PHYSICAL_INTERACTION', 'VOICE_INTERACTION']);
const delay = ms => new Promise(resolve => setTimeout(resolve, ms));

function formBody(values) {
  return new URLSearchParams(Object.entries(values).filter(([, value]) => value != null).map(([key, value]) => [key, String(value)])).toString();
}

async function exchangeLwa(form) {
  if (!config.alexaEventClientId || !config.alexaEventClientSecret) {
    throw new Error('Alexa Event Gateway credentials are not configured. Set ALEXA_EVENT_CLIENT_ID and ALEXA_EVENT_CLIENT_SECRET from the Alexa Developer Console Permissions page.');
  }
  const response = await fetch(LWA_TOKEN_URL, {
    method: 'POST',
    headers: { 'content-type': 'application/x-www-form-urlencoded;charset=UTF-8', accept: 'application/json' },
    body: formBody({
      ...form,
      client_id: config.alexaEventClientId,
      client_secret: config.alexaEventClientSecret
    }),
    signal: AbortSignal.timeout(8000)
  });
  const result = await response.json().catch(() => ({}));
  if (!response.ok || !result.access_token) {
    const code = result.error || `HTTP_${response.status}`;
    throw new Error(`Login with Amazon token exchange failed (${code}).`);
  }
  return result;
}

async function refreshGrant(grantKey, grant) {
  let tokens;
  try {
    tokens = await exchangeLwa({ grant_type: 'refresh_token', refresh_token: grant.refreshToken });
  } catch (error) {
    if (/invalid_grant/i.test(error.message)) {
      await alexaEventTokenStore.removeByKey(grantKey);
      log('warn', 'Alexa Event Gateway grant was revoked by Amazon; the saved event token was removed.');
    }
    throw error;
  }
  const saved = await alexaEventTokenStore.updateByKey(grantKey, tokens);
  if (!saved) throw new Error('Alexa Event Gateway grant disappeared during token refresh.');
  return saved;
}

async function getUsableGrant(granteeToken = null) {
  const grant = granteeToken
    ? await alexaEventTokenStore.getByGranteeToken(granteeToken)
    : await alexaEventTokenStore.getActive();
  if (!grant) throw new Error('Alexa Event Gateway authorization has not been granted. AcceptGrant has not completed.');
  if (grant.accessTokenExpiresAt <= Date.now() + 120_000) {
    const grantKey = grant.granteeTokenHash;
    return { grantKey, grant: await refreshGrant(grantKey, grant) };
  }
  return { grantKey: grant.granteeTokenHash, grant };
}

async function postEvent(event, granteeToken = null, scopePlacement = 'endpoint') {
  let grantContext;
  try {
    grantContext = await getUsableGrant(granteeToken);
  } catch (error) {
    return { ok: false, status: null, message: String(error.message || error) };
  }
  let { grantKey, grant } = grantContext;
  let refreshedAfterUnauthorized = false;
  let retryCount = 0;
  let totalAttempts = 0;
  const retryDelays = [1000, 1500, 2000];
  const send = async () => {
    const body = { ...event, event: { ...event.event } };
    if (scopePlacement === 'payload') {
      body.event.payload = {
        ...(event.event.payload || {}),
        scope: { type: 'BearerToken', token: grant.accessToken }
      };
    } else {
      body.event.endpoint = {
        ...(event.event.endpoint || {}),
        scope: { type: 'BearerToken', token: grant.accessToken }
      };
    }
    return fetch(config.alexaEventGatewayUrl, {
      method: 'POST',
      headers: {
        authorization: `Bearer ${grant.accessToken}`,
        'content-type': 'application/json',
        accept: 'application/json'
      },
      body: JSON.stringify(body),
      signal: AbortSignal.timeout(2500)
    });
  };

  // Amazon requires transient event failures (429, 500, 503, or timeout)
  // to be retried up to three times. Bounded delays keep at least one
  // second between attempts and the retry window within 15 seconds.
  while (true) {
    let response;
    let transportError = null;
    totalAttempts += 1;
    try {
      response = await send();
    } catch (error) {
      transportError = error;
    }

    if (response?.status === 202) return { ok: true, status: 202, attempts: totalAttempts };

    if (response?.status === 401 && !refreshedAfterUnauthorized) {
      try {
        grant = await refreshGrant(grantKey, grant);
        refreshedAfterUnauthorized = true;
        continue;
      } catch (error) {
        return { ok: false, status: 401, message: String(error.message || error) };
      }
    }

    let responseText = '';
    if (response) responseText = await response.text().catch(() => '');
    const disabled = response?.status === 403 && /SKILL_DISABLED_EXCEPTION/i.test(responseText);
    if (disabled) {
      await alexaEventTokenStore.removeByKey(grantKey);
      log('warn', 'Alexa Event Gateway reports that the customer disabled AMA; the saved event grant was removed.');
      return { ok: false, status: response.status, message: responseText.slice(0, 500) || 'Alexa skill is disabled; event authorization was removed.' };
    }
    if (response?.status === 403 && /SKILL_NEVER_ENABLED_EXCEPTION/i.test(responseText)) {
      return { ok: false, status: 403, message: responseText.slice(0, 500) || 'Alexa reports that this skill has not been enabled for the customer.' };
    }

    const transient = Boolean(transportError) || [429, 500, 503].includes(response?.status);
    if (transient && retryCount < retryDelays.length) {
      await delay(retryDelays[retryCount]);
      retryCount += 1;
      continue;
    }
    return {
      ok: false,
      status: response?.status ?? null,
      attempts: totalAttempts,
      message: transportError
        ? String(transportError.message || transportError)
        : (responseText.slice(0, 500) || `Alexa Event Gateway returned HTTP ${response?.status ?? 'no response'}`)
    };
  }
}

export const alexaEventGateway = {
  async acceptGrant({ code, granteeToken }) {
    if (typeof code !== 'string' || !code || typeof granteeToken !== 'string' || !granteeToken) {
      throw new TypeError('AcceptGrant requires both grant.code and grantee.token.');
    }
    const tokens = await exchangeLwa({ grant_type: 'authorization_code', code });
    if (!tokens.refresh_token) throw new Error('Login with Amazon did not return a refresh token for the Alexa Event Gateway grant.');
    const saved = await alexaEventTokenStore.save(granteeToken, tokens);
    log('info', 'Alexa Event Gateway authorization grant stored; proactive event delivery is available.');
    return saved;
  },

  async sendAddOrUpdateReport(device, granteeToken = null) {
    if (!device?.endpointId || device.enabled === false) {
      return { ok: false, status: null, message: 'AddOrUpdateReport requires an enabled endpoint with an endpointId.' };
    }
    const endpoint = {
      endpointId: device.endpointId,
      manufacturerName: device.manufacturerName || 'Hubitat',
      friendlyName: device.friendlyName,
      description: device.description || 'Hubitat-managed device',
      displayCategories: Array.isArray(device.displayCategories) ? device.displayCategories : [],
      additionalAttributes: { manufacturer: device.manufacturerName || 'Hubitat', model: device.modelName || 'Hubitat Device' },
      cookie: {},
      capabilities: getDiscoveryCapabilities(device, { eventGatewayAuthorized: true })
    };
    const advertisedInterfaces = endpoint.capabilities.map(item => item.interface).filter(Boolean);
    const event = {
      event: {
        header: { namespace: 'Alexa.Discovery', name: 'AddOrUpdateReport', messageId: randomUUID(), payloadVersion: '3' },
        payload: { endpoints: [endpoint], scope: { type: 'BearerToken', token: '' } }
      }
    };
    const result = await postEvent(event, granteeToken, 'payload');
    if (result.ok) log('info', `Alexa AddOrUpdateReport accepted for ${device.endpointId}; advertised interfaces: ${advertisedInterfaces.join(', ')}.`);
    else log('warn', `Alexa AddOrUpdateReport failed for ${device.endpointId}: ${result.message}; attempted interfaces: ${advertisedInterfaces.join(', ')}.`);
    return { ...result, advertisedInterfaces };
  },

  async sendDeleteReport(endpointId, granteeToken = null) {
    if (typeof endpointId !== 'string' || !endpointId.trim()) {
      return { ok: false, status: null, message: 'DeleteReport requires a valid endpointId.' };
    }
    const event = {
      event: {
        header: { namespace: 'Alexa.Discovery', name: 'DeleteReport', messageId: randomUUID(), payloadVersion: '3' },
        payload: { endpoints: [{ endpointId }], scope: { type: 'BearerToken', token: '' } }
      }
    };
    const result = await postEvent(event, granteeToken, 'payload');
    if (result.ok) log('info', `Alexa DeleteReport accepted for ${endpointId}.`);
    else log('warn', `Alexa DeleteReport failed for ${endpointId}: ${result.message}`);
    return result;
  },

  async sendSimpleButtonEvent(device, capability, buttonNumber, timestamp = null, granteeToken = null) {
    if (!device?.endpointId || !isButtonCapability(capability) || !Array.isArray(device.capabilities) || !device.capabilities.includes(capability)) {
      return { ok: false, status: null, message: 'SimpleEventSource requires an enabled button endpoint and a supported Hubitat button capability.' };
    }
    const button = Number(buttonNumber);
    if (!Number.isInteger(button) || button < 1 || button > Number(device.buttonCount || 1)) {
      return { ok: false, status: null, message: 'Button event number is outside the endpoint button count.' };
    }
    const resolved = resolveButtonEvent(capability, button);
    const instance = device.buttonInstances?.[button - 1];
    if (!resolved || !instance) return { ok: false, status: null, message: 'Button event instance is not configured for this endpoint.' };
    const observedAt = timestamp && Number.isFinite(Date.parse(timestamp)) ? new Date(timestamp).toISOString() : new Date().toISOString();
    const event = { event: { header: { namespace: 'Alexa.SimpleEventSource', name: 'Event', instance,
      messageId: randomUUID(), payloadVersion: '1.0' }, endpoint: { endpointId: device.endpointId },
      payload: { id: resolved.eventId, timestamp: observedAt } } };
    const result = await postEvent(event, granteeToken);
    if (result.ok) log('info', `Alexa SimpleEvent accepted for ${device.endpointId}: ${resolved.eventId}.`);
    else log('warn', `Alexa SimpleEvent failed for ${device.endpointId} (${resolved.eventId}): ${result.message}`);
    return { ...result, eventId: resolved.eventId, instance };
  },

  async sendContactChangeReport(device, changedProperty, { cause = 'PHYSICAL_INTERACTION', granteeToken = null } = {}) {
    if (!device?.endpointId || !changedProperty?.namespace || !changedProperty?.name) {
      return { ok: false, status: null, message: 'Sensor ChangeReport is missing endpoint or property data.' };
    }
    const safeCause = validCauses.has(cause) ? cause : 'PHYSICAL_INTERACTION';
    const properties = getReportProperties(device);
    const changedKey = `${changedProperty.namespace}.${changedProperty.name}`;
    const changed = properties.find(item => `${item.namespace}.${item.name}` === changedKey);
    if (!changed || changed.value == null) {
      return { ok: false, status: null, message: 'Sensor property state is not available for ChangeReport.' };
    }
    const context = properties.filter(item => `${item.namespace}.${item.name}` !== changedKey);
    const event = {
      event: {
        header: { namespace: 'Alexa', name: 'ChangeReport', messageId: randomUUID(), payloadVersion: '3' },
        endpoint: { endpointId: device.endpointId },
        payload: { change: { cause: { type: safeCause }, properties: [changed] } }
      },
      context: { properties: context }
    };
    const result = await postEvent(event, granteeToken);
    if (result.ok) log('info', `Alexa ChangeReport accepted for ${device.endpointId}.`);
    else log('warn', `Alexa ChangeReport failed for ${device.endpointId}: ${result.message}`);
    return result;
  },

  async sendInitialContactState(device, granteeToken = null) {
    const contact = getReportProperties(device).find(item => item.namespace === 'Alexa.ContactSensor' && item.name === 'detectionState');
    if (!contact) return { ok: false, status: null, message: 'No stored contact state is available for the initial report.' };
    return this.sendContactChangeReport(device, contact, { cause: 'PERIODIC_POLL', granteeToken });
  },

  status: () => alexaEventTokenStore.status()
};
