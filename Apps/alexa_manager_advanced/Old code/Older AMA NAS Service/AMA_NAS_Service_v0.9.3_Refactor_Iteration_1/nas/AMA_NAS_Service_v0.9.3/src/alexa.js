import { randomUUID } from 'node:crypto';
import { oauthStore } from './oauth-store.js';
import { amaInventory } from './ama-inventory.js';
import { sendHubitatCommand } from './hubitat-client.js';
import { getDiscoveryCapabilities, resolveCommand, normalizeDeviceState, getReportProperties } from './capabilities/index.js';

const now = () => new Date().toISOString();
const property = (namespace, name, value) => ({
  namespace, name, value, timeOfSample: now(), uncertaintyInMilliseconds: 0
});
const responseHeader = (requestHeader, namespace, name) => ({
  namespace, name, messageId: randomUUID(), payloadVersion: '3',
  ...(requestHeader.correlationToken ? { correlationToken: requestHeader.correlationToken } : {})
});

function errorResponse(requestHeader, type, message) {
  return { event: { header: responseHeader(requestHeader, 'Alexa', 'ErrorResponse'), payload: { type, message } } };
}

async function authorize(token) {
  if (typeof token !== 'string' || !token) return null;
  return oauthStore.validateAccessToken(token);
}


function discoveryEndpoint(device) {
  return {
    endpointId: device.endpointId,
    manufacturerName: device.manufacturerName,
    friendlyName: device.friendlyName,
    description: device.description,
    displayCategories: device.displayCategories,
    additionalAttributes: { manufacturer: device.manufacturerName, model: device.modelName },
    cookie: {},
    capabilities: getDiscoveryCapabilities(device)
  };
}

export async function handleAlexaDirective(body) {
  const directive = body?.directive;
  const header = directive?.header;
  if (!header || typeof header.namespace !== 'string' || typeof header.name !== 'string' || header.payloadVersion !== '3') {
    return errorResponse(header || {}, 'INVALID_DIRECTIVE', 'A valid Smart Home API v3 directive is required.');
  }

  if (header.namespace === 'Alexa.Discovery' && header.name === 'Discover') {
    const token = directive.payload?.scope?.token;
    const auth = await authorize(token);
    if (!auth) return errorResponse(header, 'INVALID_AUTHORIZATION_CREDENTIAL', 'The access token is invalid or expired.');
    const devices = (await amaInventory.list()).filter(device => device.enabled);
    const endpoints = devices.map(discoveryEndpoint);
    // Record that Alexa invoked this skill's discovery handler and which AMA
    // endpoints were returned. Household inventory remains the independent
    // confirmation that Alexa retained/recognizes those endpoints.
    try { await amaInventory.recordDiscoveryResponse(endpoints.map(endpoint => endpoint.endpointId)); }
    catch { /* Discovery must still succeed if the optional audit write fails. */ }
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
        endpoint: { endpointId: device.endpointId },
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
    try { await sendHubitatCommand(device, resolved.command, resolved.capability); }
    catch { return errorResponse(header, 'ENDPOINT_UNREACHABLE', 'Hubitat could not be reached to execute the command.'); }
  }
  device = await amaInventory.updateState(endpoint.endpointId, resolved.state);
  return {
    event: {
      header: responseHeader(header, 'Alexa', 'Response'),
      endpoint: { endpointId: device.endpointId },
      payload: {}
    },
    context: { properties: getReportProperties(device, [resolved.capability]) }
  };

  return errorResponse(header, 'INVALID_DIRECTIVE', `Unsupported directive: ${header.namespace}.${header.name}`);
}
