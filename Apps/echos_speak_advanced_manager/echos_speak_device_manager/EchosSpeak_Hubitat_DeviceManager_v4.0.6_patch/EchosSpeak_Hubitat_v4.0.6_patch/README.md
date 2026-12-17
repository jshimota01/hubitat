# Echos Speak Device Manager Parent v4.0.6

## Changes

- Separates `reconcileDeviceInventory()` from `refreshFleetPlaybackStates()`.
- Inventory reconciliation performs endpoint discovery, selected-device reconciliation, child creation/removal, cached metadata application, registry update, and app-label update. It does not retrieve playback state.
- Fleet playback refresh iterates the already-managed selected child list and issues one targeted `refreshDevicePlaybackState(serialNumber)` operation per child. It performs no inventory discovery.
- `syncDeviceStates()` remains the scheduled/compatibility orchestration entry point and calls the two operations in order, preserving the existing schedule and overall behavior.
- The existing 60-second feature-fetch cooldown and in-flight suppression remain. The cooldown timestamp is now recorded only after a successful HTTP response, so a failed attempt does not suppress the next eligible retry.

## Preserved

- No timer intervals, HTTP timeout values, or retry intervals changed.
- Targeted child refresh still uses `refreshDeviceData(serialNumber)`.
- Existing WHA cluster metadata and child-driver command routing are untouched.
- Existing syncDeviceStates() return semantics are preserved.

## Validation

Source-level inspection completed. A Groovy runtime/compiler was not available in the working environment, so this file has not been compiled against Hubitat's Groovy runtime. Install as a controlled Hubitat code update and verify the app logs and child refresh behavior before proceeding to the next implementation stage.
