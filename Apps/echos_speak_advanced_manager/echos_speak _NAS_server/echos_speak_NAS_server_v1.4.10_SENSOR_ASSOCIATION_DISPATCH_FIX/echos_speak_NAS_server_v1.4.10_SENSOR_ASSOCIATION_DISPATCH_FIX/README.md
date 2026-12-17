# Echos Speak NAS Server v1.4.10

## Live feature-state refresh behavior

Hubitat starts `getDeviceFeatureState` for routine live refreshes or `getDeviceFeaturesAsync` for initial capability bootstrap and receives an immediate pending acknowledgement. The NAS continues the existing capability-aware Amazon feature collector in the background. Hubitat performs one delayed result retrieval (45 seconds) using `getDeviceFeatureStateResult` or `getDeviceFeaturesResult` respectively; it does not hold the original HTTP connection open, increase the 10-second server boundary, or start a repeating poll.

The server retains the most recent per-Echo completion result, including capability metadata for bootstrap requests and exposes `/diagnostics` for sensor association cache counts, discovery time, live-state pending count, last completion time, elapsed duration, status, and error summary. `/diagnostics` is observational and does not trigger Amazon work.

Sensor queries continue to use one cached canonical Amazon appliance/entity ID per Echo. Sensor-level errors are propagated into the outer feature-state result, so a response with no usable sensor state is reported as `FAILED` or `PARTIAL`, not `COMPLETE`. Playback refresh remains a separate operation.

# Echos Speak NAS v1.3.6 — Targeted Sensor Cache Patch

## Baseline

This patch is based on the reconstructed v1.3.5 source: the uploaded v1.3.3 source archive, the v1.3.4 HTTP/feature diagnostics patch, and the v1.3.5 10-second HTTP timeout patch applied in order.

## Changes

- `src/commandDispatcher.js`
  - Adds a per-Echo Amazon Smart Home sensor-entity association cache.
  - Populates/rebuilds the cache during `/api/devices` inventory discovery, on initial discovery and when the discovered Echo serial/capability signature changes.
  - Preserves the last good cache if discovery fails or returns an invalid payload.
  - Coalesces concurrent cache discovery requests.
  - Changes individual sensor refreshes to use only cached entity IDs for the requested Echo.
  - Does not fall back to `getSmarthomeDevices()` when a targeted refresh has no cached mapping; it returns `SENSOR_MAPPING_NOT_CACHED` with a clear message instead.
- `src/server.js`, `package.json`, `package-lock.json`
  - Version updated to 1.3.6.
- `CHANGELOG.md`
  - Adds the v1.3.6 entry.

## Preserved

- v1.3.5 10-second NAS HTTP timeout experiment.
- v1.3.4 HTTP/feature diagnostic instrumentation.
- Existing command dispatch, WHA cluster routing, volume coalescing, playback verification, and Alexa API methods.
- Existing `querySmarthomeDevices(requests, 'APPLIANCE', 15000, callback)` behavior and timeout argument.

## Operational behavior

The first `/api/devices` request after NAS startup, or a change in discovered Echo inventory/capabilities, performs one global Smart Home entity discovery to build the mapping. Routine inventory polls with an unchanged serial/capability signature do not repeat that lookup. Individual refreshes use cached per-Echo identifiers only.

A sensor entity mapping change that occurs without a corresponding Echo inventory/capability signature change will not be detected automatically by this patch. A later explicit mapping-refresh control is a planned follow-on; this patch deliberately avoids introducing an unrequested new timer or retry policy.

## Validation performed

- `node --check src/commandDispatcher.js`
- `node --check src/server.js`
- Mocked Node harness verified one global Smart Home discovery during inventory initialization, preservation of all six entity identifiers across a multi-entity Echo mapping, exclusion of an unrelated Echo, and targeted state parsing.

No live Amazon account/API integration test was run in this environment.


## v1.3.8 sensor ID correction

Sensor discovery now stores one canonical appliance ID per Echo (preferring
`applianceId`, then `entityId`, then `applianceKey`). It no longer appends
`mergedApplianceIds`. Each targeted `querySmarthomeDevices()` call contains
exactly one `{ entityId, entityType: 'APPLIANCE' }` request. Temperature and
motion capability availability is retained as flags on that single mapping.


## Runtime modernization in v1.4.2

- Node.js base image: 26.13.1 Alpine (Active LTS security release)
- Express: pinned to 5.3.0
- alexa-remote2 and alexa-cookie2 remain at their existing tested versions, now pinned exactly
- `/api/command` safely normalizes an absent or non-object JSON body before validation
- Existing API routes, async command behavior, single-entity sensor targeting, and 10-second HTTP boundary are retained

A registry-resolved `package-lock.json` is not included: the package-generation environment could not reach the npm registry. The Docker image build runs `npm install` with exact direct dependency versions and generates its resolved lockfile inside the image. Transitive dependency versions are therefore not yet pinned in this source archive.


## ENTITY diagnostic in v1.4.3

This diagnostic build adds `diagnoseSensorEntity` and `diagnoseSensorEntityResult`. It queries the same cached canonical Echo sensor entity using `entityType: ENTITY`, captures returned capability states and response metadata, and leaves the production `APPLIANCE` sensor path unchanged. It will not start while a normal feature-state request is active for that Echo, and normal feature refreshes are briefly rejected while the diagnostic is running.


## Sensor entity ID behavior (v1.4.5)
Alexa discovery may expose both a modern UUID `entityId` and a legacy `applianceId`. The bridge now prefers `entityId` and queries it with `entityType: ENTITY`. If discovery exposes no `entityId`, it retains the legacy ID and uses `APPLIANCE`. Each physical Echo is still queried with exactly one ID.

For a one-off diagnostic, the exact ID may be supplied as top-level `entityId` or as `payload.entityId` in `/api/command`; this override affects the diagnostic only and does not mutate the discovery cache.


## Explicit sensor diagnostics (v1.4.6)

Diagnostics now require both `entityId` and `entityType`; they no longer reuse the
discovery cache or assume `ENTITY`. Use `ENTITY` with a UUID `entityId`, or
`APPLIANCE` with a legacy appliance identifier. A mismatched pair is rejected
before any Amazon request.

Example UUID diagnostic:
```json
{
  "serialNumber": "G6G22N063482007T",
  "command": "diagnoseSensorEntityMotion",
  "entityType": "ENTITY",
  "entityId": "c2a7cfa2-6885-4a4c-ad2e-95bdd4ef5870"
}
```

The exact outgoing `stateRequests` JSON is logged and included in the pending
acknowledgement and completed result. Each diagnostic sends exactly one entry.
Supply `entityType` on the corresponding result command to retrieve the matching
test; omitted result `entityType` defaults to `ENTITY`.

The production sensor collector and discovery cache behavior are unchanged.


## v1.4.7 Phoenix HTTP Trace

A passive trace records outbound `POST /api/phoenix/state` request target, non-secret headers, exact serialized body, HTTP response status/headers, and response body. Sensitive authentication headers are redacted. The hook loads before `alexa-remote2` and does not alter production sensor-query behavior. See `DEPLOYMENT.md`.


## Monitoring diagnostics commands (v1.4.10)

The monitoring snapshot is available through both `POST /api/command` command names:

- `getMonitoringDiagnostics`
- `diagnostics`

Neither command requires `serialNumber`; both return the same snapshot as `GET /diagnostics` and do not initiate an Amazon request. The snapshot includes `liveFeatureState.lastSerialNumber` to identify the Echo associated with the most recent live feature-state query. The command API still requires the bridge to be authenticated, consistent with the other `/api/command` operations.
