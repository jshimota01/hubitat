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
