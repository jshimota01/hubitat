# Changelog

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
