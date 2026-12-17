# Echos Speak — Device vs Fleet Refresh Scope Change Notes

Prepared: 2026-11-22

## Purpose

Correct the refresh scope so a command sent to one Echo does not trigger a full fleet reconciliation. Reduce redundant playback-state reads while preserving the existing explicit fleet discovery/reconciliation path.

## Source baseline

These revisions were made from the files uploaded in this conversation:

- Device Manager parent v4.0.3
- Standard child driver v4.0.2
- W/Sensors child driver v4.0.2

The NAS ZIP was inspected for endpoint behavior. Its existing `GET /api/media/:serialNumber` endpoint calls `commandDispatcher.getPlaybackState(serialNumber, ...)`, and the dispatcher uses `alexa.getPlayerInfo(serialNumber, ...)`. This is already a per-device endpoint; no NAS changes are included in this patch.

## Files in this patch

| File | New version | Scope of changes |
|---|---:|---|
| `echos_speak_device_manager_parent_v4.0.4.groovy` | 4.0.4 | Adds targeted and fleet playback routines; changes trailing async refresh from fleet reconciliation to targeted refresh queue; removes full endpoint-map lookup from targeted child refresh; reuses targeted playback routine during fleet reconciliation. |
| `echos_speak_device_standard_v4.0.3.groovy` | 4.0.3 | Removes the second, duplicate media-state request from `refresh()`; parent performs the single targeted refresh. |
| `echos_speak_device_w-sensors_v4.0.3.groovy` | 4.0.3 | Same targeted-refresh correction as Standard driver. |

## Command scope decisions

### One-device commands

All of these retain the target child DNI/serial number through `sendBridgeCommand()`:

- Volume changes (`volume`, including `setVolume`, `volumeUp`, `volumeDown`, mute/unmute volume dispatch)
- `speak`
- `announce`
- `playText` (driver routes this through `speak`)
- `voiceCmdAsText`
- `play`, `pause`, `stop`, `previousTrack`, `nextTrack`
- `dnd`
- Display brightness/power and adaptive brightness commands
- `togglePlayback` state lookup
- Child driver `refresh()`

The four asynchronous command types that previously scheduled fleet synchronization were `volume`, `speak`, `announce`, and `playText`. Their trailing state refresh now targets only the originating serial number.

### Fleet operations

These retain fleet scope:

- `syncDeviceStates()` — authoritative Amazon endpoint discovery, selected-device validation, orphan cleanup, and full child reconciliation.
- Scheduled background `syncDeviceStates()` — existing scheduled fleet reconciliation is unchanged.
- `refreshManagedDeviceFleet()` — explicit fleet refresh used by Environment Manager.
- `refreshFleetPlaybackStates()` — new explicit playback-only fleet refresh; does not discover endpoints or delete children.

## Code changes in detail

1. Added `refreshDevicePlaybackState(serialNumber)`:
   - Requires one serial number.
   - Finds only that Hubitat child.
   - Calls the existing `/api/media/{serialNumber}` endpoint once.
   - Applies the returned playback, volume, and mute data to that child only.
   - Does not enumerate devices or fetch the endpoint map.

2. Added `refreshFleetPlaybackStates()`:
   - Iterates existing Echo children, excluding the server-status child.
   - Calls the targeted routine once per child.
   - Reports requested/succeeded/failed counts.

3. Changed `refreshDeviceData(serialNumber)`:
   - No longer calls `getRawAmazonEndpointMap(true)` for a one-device refresh.
   - Uses cached discovery data if available, then does one targeted playback refresh and targeted feature fetch.
   - No-argument call still delegates to full `syncDeviceStates()` for compatibility.

4. Replaced `scheduledTrailingSync()`:
   - The old handler called `syncDeviceStates()` after one of four asynchronous commands.
   - New queue coalesces pending serial numbers for five seconds and calls `refreshDevicePlaybackState()` for each distinct target.
   - Multiple commands for the same Echo in the delay window produce one trailing playback read; commands to different Echoes retain their own target IDs.
   - Initialization resets the pending-queue marker so a Hubitat restart/update cannot leave the queue permanently marked as scheduled after a callback is lost.

5. Changed both child drivers' `refresh()` methods:
   - Removed their second call to `fetchDeviceMediaState()`.
   - Parent `refreshDeviceData(serialNumber)` now owns the targeted refresh and playback parsing.

6. Changed fleet reconciliation to reuse `refreshDevicePlaybackState(dni)` after parsing cached discovery data. The discovery and orphan cleanup steps remain intact.

## Expected effects

- A pending `volume`, `speak`, `announce`, or `playText` command no longer triggers endpoint discovery, auth telemetry refresh, selected-device reconciliation, child iteration, and playback reads for every Echo.
- A child `refresh()` now makes one media-state request rather than two.
- The four pending-command types share the same fix for both child drivers because both dispatch through the same parent `sendBridgeCommand()`.
- Explicit fleet operations remain fleet operations.

## Intentional behavior boundary / possible follow-up

A targeted child refresh no longer immediately checks whether that serial number still exists in Amazon's endpoint inventory. That validity/orphan check is performed by the existing scheduled or explicitly requested fleet reconciliation. If a device disappears between fleet reconciliations, its child may remain until the next fleet sync; this is deliberate to avoid turning a one-device refresh into a fleet operation.

The NAS API and Alexa wrapper are unchanged. The uploaded NAS source confirms the media endpoint is serial-targeted, but the currently deployed NAS build/version was not independently verified as identical to the uploaded ZIP.

## Post-install validation plan

1. Install parent v4.0.4, then both child drivers v4.0.3 in Hubitat. Preserve local copies of the currently installed versions first.
2. Confirm Hubitat accepts all three source files and that child devices remain associated with the parent.
3. On one Standard-driver Echo, issue a volume change and inspect logs: expect one `sendBridgeCommand` for the target and one delayed `fetchDeviceMediaState` for that same serial. There should be no `syncDeviceStates()` or `/api/devices` request caused by that command.
4. Repeat with `speak` or `announce` on one Echo. Confirm no other Echo serials receive playback-state requests.
5. Repeat targeted `refresh()` on one Standard child and one W/Sensors child. Expect one `/api/media/{serial}` request per refresh, not two.
6. Verify `togglePlayback()` still performs its targeted media read and then sends play/pause only to that child.
7. Run the explicit fleet refresh from Environment Manager. Confirm `/api/devices` discovery/reconciliation still occurs and each selected child receives its own playback-state update.
8. Allow or trigger the scheduled fleet reconciliation and verify orphan/selection behavior remains intact.

Do not change timeouts or NAS code as part of this first deployment. Capture Hubitat and NAS logs if any validation step fails; resolve one observed regression at a time.

## Rollback

If a regression appears, restore all three previous source versions together:

- Device Manager parent v4.0.3
- Standard child driver v4.0.2
- W/Sensors child driver v4.0.2

Do not roll back only one component unless diagnosing a specific compatibility issue; the three files are a coordinated revision.

## Security note

The uploaded NAS ZIP included `data/session.json` containing Amazon session/authentication material. It is intentionally excluded from this patch bundle. Treat that uploaded session material as exposed and renew the Amazon session/cookies when practical. Do not include `data/session.json` in future source archives.
