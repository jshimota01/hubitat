# Echos Speak v1.3.5 — NAS HTTP timeout experiment

## Purpose
A narrowly scoped experiment extending the NAS HTTP timeout boundary from 5 to 10 seconds while retaining the v1.3.4 diagnostic instrumentation.

## Files
- `src/server.js`
- `package.json`
- `package-lock.json`
- `CHANGELOG.md`

## Exact changes
- `HUB_HTTP_TIMEOUT_MS`: 5000 -> 10000 ms.
- `server.setTimeout`: 10000 ms.
- `server.requestTimeout`: 10000 ms.
- `server.headersTimeout`: 11000 ms (derived as `HUB_HTTP_TIMEOUT_MS + 1000`).
- Package/server version: 1.3.5.
- Existing v1.3.4 `[HTTP TRACE]`, `[FEATURE TRACE]`, and `[SENSOR TRACE]` diagnostics are retained.

## Explicitly unchanged
- Hubitat's existing 10-second HTTP timeout.
- All other timers and timeout settings.
- Command dispatch, Alexa API calls, retries, polling, feature collection, and sensor behavior.
- Persistent data, including `data/session.json` (not included in this patch).

## Install
1. Back up the current `/volume1/docker/echos-speak` project directory.
2. Extract the ZIP contents into that existing project directory, preserving `data/session.json` and all persistent data.
3. Rebuild/recreate the container using the existing Docker Compose procedure.
4. Confirm startup reports Echos Speak Server version 1.3.5 and `HTTP request timeout configured` with `timeoutMs: 10000`.
5. Test normal individual Echo refreshes, especially devices that previously experienced `NoHttpResponseException`.
6. Collect matching Hubitat and NAS logs. Compare request arrival, response completion/close, and Alexa sensor-query elapsed times.

## Important interpretation note
Hubitat's existing feature-request timeout is also 10 seconds. Matching the NAS timeout to it leaves little or no safety margin if a request approaches 10 seconds; this experiment tests whether the observed delays generally fit within the expanded window. Do not interpret a successful short test as proof that longer Alexa delays are eliminated.

Do not share `data/session.json`, Amazon cookies, tokens, or other authentication material.
