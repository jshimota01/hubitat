# Echos Speak NAS v1.3.7

- Added `getDeviceFeatureState` command for targeted live-state refreshes.
- The command reuses the existing targeted feature-state collector and returns only `serialNumber`, `state`, and `errors`; it does not return capability metadata.
- Preserves v1.3.6 sensor association cache, v1.3.5 timeout settings, and existing command/WHA behavior.
