## v1.4.7 (2026-11-23)
- Added passive HTTPS tracing for POST /api/phoenix/state requests.
- Captures actual request target, non-secret headers, serialized body, HTTP response status/headers, and response body.
- Redacts cookie, authorization, CSRF, and access-token headers.
- Loads trace hook before alexaWrapper/alexa-remote2.
- Preserves v1.4.6 explicit entityId/entityType diagnostic validation and one-entry stateRequests behavior.
- Does not alter production sensor-query behavior.
- Full deployment package excludes data/session.json; preserve the existing NAS session file.

# Changelog

## 1.4.8 (2026-12-14)
- Expose `getMonitoringDiagnostics` and `diagnostics` as serial-number-free `/api/command` commands.
- Route both commands through the CommandDispatcher and return the same monitoring snapshot; diagnostics are available even before the Alexa client is initialized.
- Keep the GET `/diagnostics` endpoint and have it use the shared `diagnostics()` method.
- Include `lastSerialNumber` in `liveFeatureState` so the latest query status and error can be attributed to the Echo that produced them.
- Preserve existing monitoring counters, sensor query behavior, and all Alexa command paths.

## 1.4.6 - 2026-11-23
- Require sensor diagnostics to receive an explicit `entityType` and matching `entityId`; diagnostics no longer silently reuse the cached ID with a hard-coded ENTITY type.
- Validate ENTITY UUIDs and reject UUID/APPLIANCE or non-UUID/ENTITY pairings before any Amazon request.
- Support both ENTITY and APPLIANCE diagnostic queries, with exactly one `stateRequests` entry.
- Log and return the exact outgoing `stateRequests` JSON body so request syntax and ID/type pairing can be verified.
- Allow `entityType` and `entityId` at the top level or inside `payload` on `/api/command`.
- Keep production sensor-query behavior and cache selection unchanged.

## 1.4.5 - 2026-11-23
- Prefer Alexa discovery `entityId` (UUID) over legacy `applianceId` when building the Echo sensor association cache.
- Store the identifier's matching entity type and query modern IDs as `ENTITY`; legacy fallback IDs remain `APPLIANCE`.
- Make ENTITY diagnostics honor an explicit `entityId` supplied either at the request top level or in `payload.entityId`.
- Keep each sensor query scoped to exactly one ID; no multi-entity or WHA group query is introduced.
- Preserve existing `data/` and Amazon session files.

# Changelog

## 1.4.4 - 2026-11-23
- Added independent ENTITY diagnostic commands for temperature and motion, each making its own single-entity Amazon query.
- Each test filters the returned capability states to its selected namespace (`Alexa.TemperatureSensor` or `Alexa.MotionSensor`) and reports the total extracted state count for context.
- Added explicit `RATE_LIMITED` result classification for Amazon's "Too many requests" response.
- Prevents overlapping ENTITY tests for the same Echo; temperature and motion tests must run sequentially.
- The Amazon API query itself is entity-scoped, not capability-scoped; filtering applies to diagnostic evaluation, not the upstream request.
- Existing production APPLIANCE sensor behavior remains unchanged.


## 1.4.3 - 2026-11-23
- Added an isolated, asynchronous ENTITY-type Echo sensor diagnostic using the same cached canonical entity ID.
- Added `diagnoseSensorEntity` and `diagnoseSensorEntityResult` commands.
- Diagnostic captures returned capability namespace/name/value/sample time, response shape, Amazon message, and structured response errors.
- Diagnostic refuses to overlap an active normal feature-state request for the same Echo.
- Existing production sensor query remains unchanged and continues to use one canonical entity with `entityType: APPLIANCE`.
- No changes to User-Agent, retries, polling, HTTP timeout, playback, authentication, or dependency versions.


## 1.4.2 - 2026-11-23

- Modernized the NAS container runtime to Node.js 26.13.1 Alpine (Active LTS).
- Upgraded Express from the 4.x line to exactly 5.3.0.
- Pinned alexa-cookie2 5.0.6 and alexa-remote2 8.1.1 exactly; no Alexa library behavior change intended.
- Normalized absent/non-object JSON request bodies in POST /api/command so Express 5's undefined req.body cannot cause destructuring errors; invalid requests follow existing 400 validation behavior.
- Preserved the existing route set, asynchronous command model, single-entity sensor targeting, partial sensor-result reporting, and 10-second HTTP boundary.
- Docker image build resolves and installs the exact direct dependencies and generates its lockfile in the image build layer. A complete registry-resolved package-lock could not be generated in the offline build environment.


## 1.4.1 - 2026-11-23
- Fixed live feature-state result classification by propagating temperature and motion errors from the sensor collector into the outer feature result. A completed Amazon response with missing sensor values is now reported as PARTIAL (when other live values exist) or FAILED (when no live values exist), rather than COMPLETE.
- Preserved null sensor values as null; no synthetic values or stale-value substitutions are introduced on the NAS.
- No changes to request targeting, asynchronous timing, HTTP timeouts, playback, discovery, or sensor polling behavior.

## 1.4.0 - 2026-11-23
- Decoupled Hubitat live feature-state requests from slow Amazon callbacks: request acknowledgement is immediate and the completed result is retained for one-shot retrieval.
- Added `getDeviceFeatureStateResult` to retrieve pending/completed/partial/failed results without starting another Amazon query.
- Added `/diagnostics` with sensor-association cache and live feature-state monitoring metrics.
- Preserved one canonical Amazon appliance/entity ID per Echo, existing 10-second Hubitat HTTP boundary, and existing capability/display/sensor collector.


## 1.3.9 - 2026-11-22
- Added target-scoped, credential-safe diagnostics for the single-entity Amazon sensor query response.
- Expanded sensor-state extraction to recognize direct state objects as well as capabilityStates arrays.
- Preserved the one-entity-per-Echo request behavior introduced in 1.3.8.

# Echos Speak NAS v1.3.8

- Fixes targeted Smart Home sensor lookups to query exactly one canonical appliance ID per Echo.
- Stops combining `applianceId`, `entityId`, `applianceKey`, and `mergedApplianceIds` into multi-ID requests.
- Retains the first canonical ID for an Echo and combines temperature/motion capability flags without adding more IDs.
- Preserves the existing sensor cache, discovery flow, timeout settings, and all unrelated command/WHA behavior.

# Echos Speak NAS v1.3.7

- Added `getDeviceFeatureState` command for targeted live-state refreshes.
- The command reuses the existing targeted feature-state collector and returns only `serialNumber`, `state`, and `errors`; it does not return capability metadata.
- Preserves v1.3.6 sensor association cache, v1.3.5 timeout settings, and existing command/WHA behavior.


## 1.4.9 (2026-12-14)
- Preserve every discovered Amazon sensor-capable entity record per Echo serial number instead of discarding non-canonical entity IDs during cache construction.
- Add the serial-scoped `getSensorAssociationDiagnostics` command to report the canonical production mapping and all discovered candidate entity IDs with their individual temperature/motion capability flags.
- Keep the existing production sensor query unchanged; this release adds the evidence needed to confirm or rule out multi-entity association as the cause of missing temperature/motion state.


## 1.4.10 (2026-12-14)
- Fix: register getSensorAssociationDiagnostics in the bridge dispatcher command-routing method. The v1.4.9 handler was mistakenly placed inside setDeviceFeature and was unreachable from command dispatch.
