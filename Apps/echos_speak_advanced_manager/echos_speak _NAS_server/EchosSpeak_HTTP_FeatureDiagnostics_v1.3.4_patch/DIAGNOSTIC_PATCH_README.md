# Echos Speak v1.3.4 — diagnostic logging patch

## Purpose
Adds diagnostic tracing to isolate intermittent Hubitat `POST /api/command` failures for `getDeviceFeatures`.

## Files
- `src/server.js`
- `src/commandDispatcher.js`
- `package.json`
- `package-lock.json`
- `CHANGELOG.md`

## What the patch logs
- HTTP request arrival, request ID, source IP, command, serial number, and request body key names.
- HTTP response finish/status/duration, request abort/error, and response-close-before-finish.
- Feature lookup entry, target resolution, coalescing, each supported display-setting method's callback outcome, sensor discovery and query stages, and final callback outcome.
- Only metadata and field names are logged; command payload values/text and returned sensor values are not added by this patch.

## What it does not change
- No command mapping or dispatch logic.
- No retries, polling, timers, or timeout values.
- No server HTTP timeout settings.
- No Amazon API method selection or call order.
- No Hubitat app/driver source.

Existing server timeout settings remain as supplied in v1.3.3:
- `server.setTimeout(5000)`
- `server.requestTimeout = 5000`
- `server.headersTimeout = 6000`

## Install
1. Back up the current `/volume1/docker/echos-speak` project directory.
2. Extract the ZIP contents into the existing project directory, preserving `data/session.json` and all persistent data.
3. Rebuild/recreate the Echos Speak container using the user's existing Docker Compose procedure.
4. Confirm startup reports version 1.3.4.
5. In Hubitat, reproduce the normal feature refresh once and collect:
   - Hubitat Device Manager app logs containing `[HTTP TRACE]`, `[FEATURE TRACE]`, and `[SENSOR TRACE]`.
   - NAS container logs for the same local-time window.

Do not share `data/session.json`, Amazon cookies, tokens, or other authentication material.

## Interpretation
- If Hubitat logs `[HTTP TRACE] ... RECEIVED` but NAS has no corresponding feature-stage activity, inspect request handling/connection behavior at the Express boundary.
- If NAS logs dispatcher entry and callback but Hubitat reports no response, inspect response completion/connection closure.
- If NAS logs a specific setting or sensor stage that stalls/fails, the trace narrows the failure to that Amazon library operation.
- Request IDs are generated per HTTP request and appear in the Express request lifecycle logs. Dispatcher logs are correlated by serial number and timestamps.
