// Version: 1.4.8 (monitoring diagnostics exposed through command API)

// v1.4.7 passive trace; must load before alexa-remote2.
require('./phoenixHttpTrace');

const express = require('express');
const crypto = require('crypto');
const authManager = require('./authManager');
const commandDispatcher = require('./commandDispatcher');
const alexaWrapper = require('./alexaWrapper');
const logger = require('./logger');

const app = express();
const PORT = process.env.PORT || 4000;
const PROXY_PORT = process.env.PROXY_PORT || 4001;
const PROXY_HOST = process.env.PROXY_PUBLIC_HOST || '192.168.1.12';

app.use(express.json());

app.use((req, res, next) => {
  res.removeHeader('Access-Control-Allow-Origin');
  next();
});

// Diagnostic-only lifecycle tracing for Hubitat command requests.
// Deliberately logs metadata only; command payload values/text are never logged.
app.use('/api/command', (req, res, next) => {
  const requestId = crypto.randomUUID();
  const startedAt = Date.now();
  const body = req.body && typeof req.body === 'object' ? req.body : {};
  const command = typeof body.command === 'string' ? body.command : null;
  const serialNumber = typeof body.serialNumber === 'string'
    ? body.serialNumber
    : null;
  let finished = false;

  req.commandTraceId = requestId;
  logger.info('[HTTP TRACE] POST /api/command RECEIVED', {
    requestId,
    ip: req.ip,
    command,
    serialNumber,
    bodyKeys: Object.keys(body),
    contentLength: req.headers['content-length'] || null,
  });

  req.on('aborted', () => {
    logger.warn('[HTTP TRACE] POST /api/command REQUEST ABORTED', {
      requestId,
      command,
      serialNumber,
      elapsedMs: Date.now() - startedAt,
    });
  });

  req.on('error', (err) => {
    logger.error('[HTTP TRACE] POST /api/command REQUEST ERROR', {
      requestId,
      command,
      serialNumber,
      error: err.message || String(err),
    });
  });

  res.on('finish', () => {
    finished = true;
    logger.info('[HTTP TRACE] POST /api/command RESPONSE FINISHED', {
      requestId,
      command,
      serialNumber,
      statusCode: res.statusCode,
      elapsedMs: Date.now() - startedAt,
    });
  });

  res.on('close', () => {
    if (!finished) {
      logger.warn('[HTTP TRACE] POST /api/command RESPONSE CLOSED BEFORE FINISH', {
        requestId,
        command,
        serialNumber,
        statusCode: res.statusCode,
        headersSent: res.headersSent,
        writableEnded: res.writableEnded,
        elapsedMs: Date.now() - startedAt,
      });
    }
  });

  next();
});

// ============================================================
// Authentication
// ============================================================

app.get('/diagnostics', (req, res) => {
  res.json({ success: true, serverVersion: require('../package.json').version, ...commandDispatcher.diagnostics() });
});

app.get('/auth/status', (req, res) => {
  const status = authManager.getStatus();

  logger.info(
    `[Server] GET /auth/status requested from ${req.ip} -> State: ${status.state}`
  );

  res.json(status);
});

app.post('/auth/login', (req, res) => {
  logger.info(`[Server] POST /auth/login received from ${req.ip}`);

  const currentStatus = authManager.getStatus();

  if (currentStatus.state === 'AUTHENTICATING') {
    logger.info(
      '[Server] Proxy login already in progress. Returning existing proxy URL...'
    );

    return res.json({
      message: 'Proxy login already in progress.',
      proxyUrl: `http://${PROXY_HOST}:${PROXY_PORT}`,
      status: currentStatus,
    });
  }

  logger.info('[Server] Triggering authManager.startProxyAuth()...');
  authManager.startProxyAuth();

  res.json({
    message: 'Proxy authentication initialized.',
    proxyUrl: `http://${PROXY_HOST}:${PROXY_PORT}`,
    instructions:
      `Open http://${PROXY_HOST}:${PROXY_PORT} in a browser and complete Amazon login.`,
  });
});

// ============================================================
// Device Discovery
// ============================================================

app.get('/api/devices', (req, res) => {
  const status = authManager.getStatus();

  if (!status.authenticated) {
    return res.status(401).json({
      success: false,
      error: 'Bridge server is not authenticated with Amazon.',
    });
  }

  commandDispatcher.getDevices((err, devices) => {
    if (err) {
      logger.error('[Server] Device discovery failed:', {
        error: err.message,
      });

      return res.status(500).json({
        success: false,
        error: err.message,
      });
    }

    res.json({
      success: true,
      count: devices.length,
      devices,
    });
  });
});


// ============================================================
// Temporary Music Provider Diagnostic
// ============================================================

app.get('/debug/music-providers', (req, res) => {

  const alexa = authManager.getAlexa();

  alexa.getMusicProviders((err, result) => {

    if (err) {
      return res.status(500).json({
        success: false,
        error: err.message
      });
    }

    res.json({
      success: true,
      providers: result
    });

  });

});

// ============================================================
// Playback State Query
// ============================================================
// Read-only convenience endpoint. Uses the same authoritative
// getPlaybackState() path exposed through POST /api/command.

app.get('/api/media/:serialNumber', (req, res) => {
  const status = authManager.getStatus();

  if (!status.authenticated) {
    return res.status(401).json({
      success: false,
      error: 'Bridge server is not authenticated with Amazon.',
    });
  }

  const serialNumber = req.params.serialNumber;

  commandDispatcher.getPlaybackState(serialNumber, (err, result) => {
    if (err) {
      logger.error('[Server] Playback state query failed:', {
        serialNumber,
        errorCode: err.code || null,
        error: err.message,
      });

      return res.status(err.code === 'COMMAND_TIMEOUT' ? 504 : 400).json({
        success: false,
        error: err.message,
      });
    }

    res.json({
      success: true,
      serialNumber,
      result,
    });
  });
});

// ============================================================
// ============================================================
// DIRECT TEXT COMMAND TEST
// Bypasses CommandDispatcher and invokeAlexa()
// Uses the existing authenticated Alexa Remote 2 instance.
// ============================================================

app.post('/api/textCommand-direct', (req, res) => {
  const status = authManager.getStatus();

  if (!status.authenticated) {
    return res.status(401).json({
      success: false,
      error: 'Bridge server is not authenticated with Amazon.',
    });
  }

  const { serialNumber, text } = req.body || {};

  if (!serialNumber || typeof serialNumber !== 'string') {
    return res.status(400).json({
      success: false,
      error: "Missing or invalid 'serialNumber'.",
    });
  }

  if (!text || typeof text !== 'string' || !text.trim()) {
    return res.status(400).json({
      success: false,
      error: "Missing or invalid 'text'.",
    });
  }

  const alexa = alexaWrapper.getAlexa();
  const startedAt = Date.now();

  logger.info(
    `[DirectTextTest] START textCommand for serial [${serialNumber}]`,
    { text }
  );

  try {
    alexa.sendSequenceCommand(
      serialNumber,
      'textCommand',
      text,
      (err, result) => {
        const durationMs = Date.now() - startedAt;

        if (err) {
          logger.error(
            `[DirectTextTest] CALLBACK ERROR for serial [${serialNumber}] after ${durationMs}ms`,
            {
              errorCode: err.code || null,
              error: err.message || String(err),
            }
          );
        } else {
          logger.info(
            `[DirectTextTest] CALLBACK SUCCESS for serial [${serialNumber}] after ${durationMs}ms`,
            {
              resultType: result === null ? 'null' : typeof result,
              hasResult: result !== undefined && result !== null,
            }
          );
        }
      }
    );

    return res.status(202).json({
      success: true,
      serialNumber,
      command: 'textCommand-direct',
      status: 'accepted',
      message: 'Direct Alexa Remote 2 call initiated.',
    });
  } catch (err) {
    logger.error(
      `[DirectTextTest] SYNCHRONOUS ERROR for serial [${serialNumber}]`,
      { error: err.message || String(err) }
    );

    return res.status(500).json({
      success: false,
      error: err.message || String(err),
    });
  }
});

// Command API
// ============================================================

app.post('/api/command', (req, res) => {
  const status = authManager.getStatus();

  if (!status.authenticated) {
    return res.status(401).json({
      success: false,
      error: 'Bridge server is not authenticated with Amazon.',
    });
  }

  // Express 5 leaves req.body undefined when no JSON body was parsed.
  // Normalize it before destructuring so empty/malformed requests receive
  // the API's normal 400 validation response instead of an exception.
  const body = req.body && typeof req.body === 'object' && !Array.isArray(req.body)
    ? req.body
    : {};
  const { serialNumber, command, payload, entityId, entityType } = body;

  if (!command) {
    return res.status(400).json({
      success: false,
      error: "Missing 'command' in request body.",
    });
  }

  if (!serialNumber && command !== 'announceAll' && command !== 'getMonitoringDiagnostics' && command !== 'diagnostics') {
    return res.status(400).json({
      success: false,
      error: "Missing 'serialNumber' in request body.",
    });
  }

  logger.info('[HTTP TRACE] /api/command DISPATCH', {
    requestId: req.commandTraceId || null,
    command,
    serialNumber: serialNumber || null,
    payloadKeys: payload && typeof payload === 'object'
      ? Object.keys(payload)
      : [],
  });

  // Volume commands are asynchronous by design.
  //
  // The existing dispatcher performs the actual Amazon operation in
  // the background. Hubitat should not wait for that operation to
  // finish. Final volume state is returned through /api/devices.
  //
  // We still detect synchronous validation errors so malformed volume
  // requests can receive an appropriate HTTP error immediately.
  if (
    command === 'volume' ||
    command === 'volumeUp' ||
    command === 'volumeDown'
  ) {
    let synchronousError = null;
    let responseSent = false;

    commandDispatcher.dispatch(
      serialNumber,
      command,
      payload || {},
      (err, result) => {
        if (responseSent) {
          if (err) {
            logger.error(
              '[Server] Volume command failed after HTTP acknowledgement:',
              {
                command,
                serialNumber,
                errorCode: err.code || null,
                error: err.message,
              }
            );
          }
          return;
        }

        // Dispatcher returned synchronously. Preserve validation errors.
        if (err) {
          synchronousError = err;
        }
      }
    );

    if (synchronousError) {
      return res.status(
        synchronousError.code === 'COMMAND_TIMEOUT' ? 504 : 400
      ).json({
        success: false,
        error: synchronousError.message,
      });
    }

    responseSent = true;

    return res.json({
      success: true,
      serialNumber,
      command,
      status: 'pending',
      result: 'Volume command accepted.',
    });
  }

  const commandPayload = payload && typeof payload === 'object' && !Array.isArray(payload)
    ? { ...payload }
    : {};
  // Support entityId at the top level (legacy diagnostic invocation) and
  // inside payload; an explicit payload value takes precedence.
  if (entityId !== undefined && commandPayload.entityId === undefined) {
    commandPayload.entityId = entityId;
  }
  if (entityType !== undefined && commandPayload.entityType === undefined) {
    commandPayload.entityType = entityType;
  }

  commandDispatcher.dispatch(
    serialNumber,
    command,
    commandPayload,
    (err, result) => {
      if (err) {
        logger.error('[Server] Command dispatch failed:', {
          command,
          serialNumber,
          errorCode: err.code || null,
          error: err.message,
        });

        return res.status(err.code === 'COMMAND_TIMEOUT' ? 504 : 400).json({
          success: false,
          error: err.message,
        });
      }

      res.json({
        success: true,
        serialNumber,
        command,
        result: result || 'Command executed successfully.',
      });
    }
  );
});

// ============================================================
// Server Startup
// ============================================================



// ============================================================
// Temporary AudioPlayer URL Diagnostic
// ============================================================


const server = app.listen(PORT, () => {
  logger.info('==================================================');
  logger.info(`Echos Speak Server running on port ${PORT}`);
  logger.info(
    `Configured Proxy Public Host: http://${PROXY_HOST}:${PROXY_PORT}`
  );
  logger.info('==================================================');

  authManager.boot();
});

const HUB_HTTP_TIMEOUT_MS = 10000;

// Hubitat -> Echos Speak HTTP boundary.
// Controlled timeout experiment: extend the NAS HTTP boundary to 10 seconds.
// No command, retry, polling, or Hubitat timeout behavior is changed.
server.setTimeout(HUB_HTTP_TIMEOUT_MS);
server.requestTimeout = HUB_HTTP_TIMEOUT_MS;
server.headersTimeout = HUB_HTTP_TIMEOUT_MS + 1000;

logger.info('[Server] HTTP request timeout configured', {
  timeoutMs: HUB_HTTP_TIMEOUT_MS
});
