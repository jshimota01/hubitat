# Changelog

## 1.4.0 - 2026-11-23
- Decoupled Hubitat live feature-state requests from slow Amazon callbacks: request acknowledgement is immediate and the completed result is retained for one-shot retrieval.
- Added `getDeviceFeatureStateResult` and `getDeviceFeaturesResult` to retrieve pending/completed/partial/failed results without starting another Amazon query.
- Added `getDeviceFeaturesAsync` so initial capability bootstrap also acknowledges immediately and cannot leave Hubitat waiting on a slow Amazon sensor callback.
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
