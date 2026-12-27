import { randomUUID } from 'node:crypto';
import { oauthStore } from './oauth-store.js';
import { amaInventory } from './ama-inventory.js';
import { sendHubitatCommand } from './hubitat-client.js';
import { getDiscoveryCapabilities, resolveCommand, normalizeDeviceState, getReportProperties } from './capabilities/index.js';
import { alexaEventGateway } from './alexa-event-gateway.js';

const now = () => new Date().toISOString();
const property = (namespace, name, value) => ({
  namespace, name, value, timeOfSample: now(), uncertaintyInMilliseconds: 0
});
const responseHeader = (requestHeader, namespace, name) => ({
  namespace, name, messageId: randomUUID(), payloadVersion: requestHeader.payloadVersion === '3.2' ? '3.2' : '3',
  ...(requestHeader.correlationToken ? { correlationToken: requestHeader.correlationToken } : {})
});

function errorResponse(requestHeader, type, message) {
  return { event: { header: responseHeader(requestHeader, 'Alexa', 'ErrorResponse'), payload: { type, message } } };
}

async function authorize(token) {
  if (typeof token !== 'string' || !token) return null;
  return oauthStore.validateAccessToken(token);
}


function discoveryEndpoint(device, eventGatewayAuthorized = false) {
  return {
    endpointId: device.endpointId,
    manufacturerName: device.manufacturerName,
    friendlyName: device.friendlyName,
    description: device.description,
    displayCategories: device.displayCategories,
    additionalAttributes: { manufacturer: device.manufacturerName, model: device.modelName },
    cookie: {},
    capabilities: getDiscoveryCapabilities(device, { eventGatewayAuthorized })
  };
}

export async function handleAlexaDirective(body) {
  const directive = body?.directive;
  const header = directive?.header;
  if (!header || typeof header.namespace !== 'string' || typeof header.name !== 'string' || !['3', '3.2'].includes(header.payloadVersion)) {
    return errorResponse(header || {}, 'INVALID_DIRECTIVE', 'A valid Smart Home API v3 directive is required.');
  }

  if (header.namespace === 'Alexa.Authorization' && header.name === 'AcceptGrant') {
    const grant = directive.payload?.grant;
    const grantee = directive.payload?.grantee;
    if (grant?.type !== 'OAuth2.AuthorizationCode' || grantee?.type !== 'BearerToken' || !grant.code || !grantee.token) {
      return { event: { header: { namespace: 'Alexa.Authorization', name: 'ErrorResponse', messageId: header.messageId, payloadVersion: '3' }, payload: { type: 'ACCEPT_GRANT_FAILED', message: 'The AcceptGrant request is missing a supported authorization code or customer token.' } } };
    }
    const linkedAccount = await authorize(grantee.token);
    if (!linkedAccount) {
      return { event: { header: { namespace: 'Alexa.Authorization', name: 'ErrorResponse', messageId: header.messageId, payloadVersion: '3' }, payload: { type: 'ACCEPT_GRANT_FAILED', message: 'The customer account-link token could not be validated by AMA.' } } };
    }
    try {
      await alexaEventGateway.acceptGrant({ code: grant.code, granteeToken: grantee.token });
      return { event: { header: { namespace: 'Alexa.Authorization', name: 'AcceptGrant.Response', messageId: header.messageId, payloadVersion: '3' }, payload: {} } };
    } catch (error) {
      return { event: { header: { namespace: 'Alexa.Authorization', name: 'ErrorResponse', messageId: header.messageId, payloadVersion: '3' }, payload: { type: 'ACCEPT_GRANT_FAILED', message: String(error.message || error).slice(0, 300) } } };
    }
  }

  if (header.namespace === 'Alexa.Discovery' && header.name === 'Discover') {
    const token = directive.payload?.scope?.token;
    const auth = await authorize(token);
    if (!auth) return errorResponse(header, 'INVALID_AUTHORIZATION_CREDENTIAL', 'The access token is invalid or expired.');
    const devices = (await amaInventory.list()).filter(device => device.enabled);
    let eventGatewayAuthorized = false;
    try {
      const eventStatus = await alexaEventGateway.status();
      eventGatewayAuthorized = eventStatus.configured === true && eventStatus.permissionGrantStored === true;
    } catch { /* Discovery remains available even when proactive event authorization is not ready. */ }
    const endpoints = devices.map(device => discoveryEndpoint(device, eventGatewayAuthorized));
    // Record that Alexa invoked this skill's discovery handler and which AMA
    // endpoints were returned. Household inventory remains the independent
    // confirmation that Alexa retained/recognizes those endpoints.
    try { await amaInventory.recordDiscoveryResponse(endpoints.map(endpoint => endpoint.endpointId)); }
    catch { /* Discovery must still succeed if the optional audit write fails. */ }
    const contactEndpoints = eventGatewayAuthorized ? devices.filter(device =>
      device.capabilities?.includes('contactSensor') && normalizeDeviceState(device).contactSensor?.detectionState
    ) : [];
    if (contactEndpoints.length) {
      // Amazon requires an initial ChangeReport after discovery for low-power
      // contact sensors that cannot directly answer polling requests. AMA keeps
      // the latest Hubitat sample locally and sends it immediately after the
      // synchronous discovery response has been returned.
      setImmediate(() => {
        for (const device of contactEndpoints) {
          alexaEventGateway.sendInitialContactState(device, token).catch(() => {});
        }
      });
    }
    return { event: { header: responseHeader(header, 'Alexa.Discovery', 'Discover.Response'), payload: { endpoints } } };
  }

  if (header.namespace === 'Alexa' && header.name === 'ReportState') {
    const endpoint = directive.endpoint;
    const auth = await authorize(endpoint?.scope?.token);
    if (!auth) return errorResponse(header, 'INVALID_AUTHORIZATION_CREDENTIAL', 'The access token is invalid or expired.');
    if (typeof endpoint?.endpointId !== 'string') return errorResponse(header, 'INVALID_DIRECTIVE', 'The endpointId is missing.');
    const device = await amaInventory.get(endpoint.endpointId);
    if (!device || !device.enabled) return errorResponse(header, 'NO_SUCH_ENDPOINT', 'The endpoint does not exist or is disabled.');
    return {
      event: {
        header: responseHeader(header, 'Alexa', 'StateReport'),
        endpoint: { scope: { type: 'BearerToken', token: endpoint.scope?.token }, endpointId: device.endpointId },
        payload: {}
      },
      context: { properties: getReportProperties(device) }
    };
  }

  // All capability-specific commands are resolved through the adapter
  // registry. The directive router does not enumerate device interfaces.
  const endpoint = directive.endpoint;
  const auth = await authorize(endpoint?.scope?.token);
  if (!auth) return errorResponse(header, 'INVALID_AUTHORIZATION_CREDENTIAL', 'The access token is invalid or expired.');
  if (typeof endpoint?.endpointId !== 'string') return errorResponse(header, 'INVALID_DIRECTIVE', 'The endpointId is missing.');
  let device = await amaInventory.get(endpoint.endpointId);
  if (!device || !device.enabled) return errorResponse(header, 'NO_SUCH_ENDPOINT', 'The endpoint does not exist or is disabled.');
  const resolved = resolveCommand(device, header.namespace, header.name, directive.payload || {});
  if (!resolved) return errorResponse(header, 'INVALID_DIRECTIVE', `Unsupported command for endpoint: ${header.namespace}.${header.name}`);
  if (device.backend === 'hubitat') {
    try {
      const parentResult = await sendHubitatCommand(device, resolved.command, resolved.capability, { transitionTimeInMilliseconds: resolved.transitionTimeInMilliseconds });
      if (parentResult?.state && typeof parentResult.state === 'object') resolved.state = parentResult.state;
    } catch (error) {
      const message = String(error?.message || '');
      if (message.includes('THERMOSTAT_SAFETY_HOLD')) return errorResponse(header, 'ENDPOINT_BUSY', 'The thermostat safety hold is active. Clear the safety hold before changing its operating mode.');
      return errorResponse(header, 'ENDPOINT_UNREACHABLE', 'Hubitat could not be reached to execute the command.');
    }
  }
  device = await amaInventory.updateState(endpoint.endpointId, resolved.state);
  return {
    event: {
      header: responseHeader(header, 'Alexa', 'Response'),
      endpoint: { endpointId: device.endpointId },
      payload: {}
    },
    context: { properties: getReportProperties(device, [resolved.capability, ...(resolved.state?.powerState != null ? ['switch'] : [])]) }
  };

  return errorResponse(header, 'INVALID_DIRECTIVE', `Unsupported directive: ${header.namespace}.${header.name}`);
}
