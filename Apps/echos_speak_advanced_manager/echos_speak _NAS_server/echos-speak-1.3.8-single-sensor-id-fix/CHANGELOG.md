# Echos Speak NAS v1.3.8

- Fixes targeted Smart Home sensor lookups to query exactly one canonical appliance ID per Echo.
- Stops combining `applianceId`, `entityId`, `applianceKey`, and `mergedApplianceIds` into multi-ID requests.
- Retains the first canonical ID for an Echo and combines temperature/motion capability flags without adding more IDs.
- Preserves the existing sensor cache, discovery flow, timeout settings, and all unrelated command/WHA behavior.

# Echos Speak NAS v1.3.7

- Added `getDeviceFeatureState` command for targeted live-state refreshes.
- The command reuses the existing targeted feature-state collector and returns only `serialNumber`, `state`, and `errors`; it does not return capability metadata.
- Preserves v1.3.6 sensor association cache, v1.3.5 timeout settings, and existing command/WHA behavior.
