'use strict';

/*
 * Temporary, narrowly scoped HTTP trace for alexa-remote2 Smart Home state calls.
 * Logs only POST requests whose path is /api/phoenix/state.
 * Authentication/session headers are redacted; no cookies or tokens are written.
 * This module is passive: it does not alter request options, body, response, or timing.
 */

const https = require('https');
const originalRequest = https.request;
const TARGET_PATH = '/api/phoenix/state';
const MAX_CAPTURE_BYTES = 128 * 1024;

function safeHeaders(headers) {
  const result = {};
  const source = headers || {};
  for (const [key, value] of Object.entries(source)) {
    const lower = key.toLowerCase();
    if (['cookie', 'authorization', 'proxy-authorization', 'x-amz-access-token', 'csrf', 'anti-csrftoken-a2z'].includes(lower)) {
      result[key] = '[REDACTED]';
    } else {
      result[key] = value;
    }
  }
  return result;
}

function requestDetails(options) {
  if (typeof options === 'string' || options instanceof URL) {
    const u = new URL(String(options));
    return {
      method: 'GET',
      protocol: u.protocol,
      hostname: u.hostname,
      port: u.port || null,
      path: `${u.pathname}${u.search}`,
      headers: {}
    };
  }
  const o = options || {};
  return {
    method: String(o.method || 'GET').toUpperCase(),
    protocol: o.protocol || 'https:',
    hostname: o.hostname || o.host || null,
    port: o.port || null,
    path: o.path || '/',
    headers: safeHeaders(o.headers)
  };
}

https.request = function tracedHttpsRequest(...args) {
  const details = requestDetails(args[0]);
  const isTarget = details.method === 'POST' && details.path.split('?')[0] === TARGET_PATH;
  if (!isTarget) return originalRequest.apply(this, args);

  const traceId = `${Date.now()}-${Math.random().toString(16).slice(2, 8)}`;
  const chunks = [];
  let capturedBytes = 0;
  let truncated = false;
  const startedAt = new Date().toISOString();

  console.log('[PHOENIX HTTP TRACE] REQUEST', JSON.stringify({
    traceId,
    startedAt,
    method: details.method,
    protocol: details.protocol,
    hostname: details.hostname,
    port: details.port,
    path: details.path,
    headers: details.headers
  }));

  const callbackIndex = args.findIndex((arg, index) => index > 0 && typeof arg === 'function');
  if (callbackIndex >= 0) {
    const originalCallback = args[callbackIndex];
    args[callbackIndex] = function tracedResponseCallback(res) {
      const responseHeaderSnapshot = safeHeaders(res.headers);
      const responseChunks = [];
      let responseBytes = 0;
      let responseTruncated = false;
      console.log('[PHOENIX HTTP TRACE] RESPONSE HEADERS', JSON.stringify({
        traceId,
        statusCode: res.statusCode,
        statusMessage: res.statusMessage,
        headers: responseHeaderSnapshot
      }));
      res.on('data', chunk => {
        if (responseBytes < MAX_CAPTURE_BYTES) {
          const b = Buffer.from(chunk);
          const remaining = MAX_CAPTURE_BYTES - responseBytes;
          responseChunks.push(b.subarray(0, remaining));
          responseBytes += Math.min(b.length, remaining);
          if (b.length > remaining) responseTruncated = true;
        } else {
          responseTruncated = true;
        }
      });
      res.on('end', () => {
        const responseBody = Buffer.concat(responseChunks).toString('utf8');
        console.log('[PHOENIX HTTP TRACE] RESPONSE BODY', JSON.stringify({
          traceId,
          completedAt: new Date().toISOString(),
          statusCode: res.statusCode,
          body: responseBody,
          truncated: responseTruncated
        }));
      });
      return originalCallback.call(this, res);
    };
  }

  const req = originalRequest.apply(this, args);
  const originalWrite = req.write;
  const originalEnd = req.end;

  req.write = function tracedWrite(chunk, encoding, callback) {
    if (chunk != null && capturedBytes < MAX_CAPTURE_BYTES) {
      const b = Buffer.isBuffer(chunk) ? chunk : Buffer.from(chunk, typeof encoding === 'string' ? encoding : undefined);
      const remaining = MAX_CAPTURE_BYTES - capturedBytes;
      chunks.push(b.subarray(0, remaining));
      capturedBytes += Math.min(b.length, remaining);
      if (b.length > remaining) truncated = true;
    } else if (chunk != null) {
      truncated = true;
    }
    return originalWrite.call(this, chunk, encoding, callback);
  };

  req.end = function tracedEnd(chunk, encoding, callback) {
    if (chunk != null && capturedBytes < MAX_CAPTURE_BYTES) {
      const b = Buffer.isBuffer(chunk) ? chunk : Buffer.from(chunk, typeof encoding === 'string' ? encoding : undefined);
      const remaining = MAX_CAPTURE_BYTES - capturedBytes;
      chunks.push(b.subarray(0, remaining));
      capturedBytes += Math.min(b.length, remaining);
      if (b.length > remaining) truncated = true;
    } else if (chunk != null) {
      truncated = true;
    }
    console.log('[PHOENIX HTTP TRACE] REQUEST BODY', JSON.stringify({
      traceId,
      body: Buffer.concat(chunks).toString('utf8'),
      truncated
    }));
    return originalEnd.call(this, chunk, encoding, callback);
  };

  req.on('error', err => {
    console.log('[PHOENIX HTTP TRACE] REQUEST ERROR', JSON.stringify({
      traceId,
      message: err && err.message ? err.message : String(err),
      completedAt: new Date().toISOString()
    }));
  });

  return req;
};

console.log('[PHOENIX HTTP TRACE] Installed; tracing POST /api/phoenix/state only.');
