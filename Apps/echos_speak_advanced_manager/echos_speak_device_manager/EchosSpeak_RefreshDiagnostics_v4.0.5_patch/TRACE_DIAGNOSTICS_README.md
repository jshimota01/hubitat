# Echos Speak Refresh Diagnostics Patch

## Package versions
- Device Manager parent app: v4.0.5
- Standard child driver: v4.0.4
- W/Sensors child driver: v4.0.4

## Purpose
Add explicit, correlated-by-device trace markers across both child drivers and the Device Manager app so a refresh can be followed from the GUI button through driver delegation, parent routing, playback HTTP request/response, feature HTTP request/response, and completion/failure.

## Trace marker families
- `[REFRESH FLOW][DRIVER]`: child-driver entry, WHA resolution, parent delegation, returned result, exception, and exit. Appears in the individual device's logs when that driver's Trace logging is enabled.
- `[REFRESH FLOW][APP]`: Device Manager targeted refresh, single-device playback worker, fleet playback worker, authoritative fleet reconciliation, and scheduled trailing refresh. Appears in the Device Manager app logs when app Trace logging is enabled.
- `[REFRESH FLOW][HTTP]`: media GET and feature POST request, response status, payload handling, callback completion, or exception. Appears in Device Manager app logs.

## Distinguishing refresh scopes
- Single-device worker logs `Scope: SINGLE` and includes the device serial and caller.
- Explicit fleet playback logs `Scope: FLEET`, target count/list, per-device dispatch, and success/failure totals.
- Full authoritative reconciliation logs `Scope: FULL FLEET RECONCILIATION`; each device dispatch identifies `Caller: syncDeviceStates`.
- Scheduled post-command refresh logs `Scope: QUEUED DEVICE(S)` and lists the queued devices.

## Enable logging
1. In the Echos Speak Device Manager app, enable Trace logging.
2. On the Echo device being tested, enable Trace logging in that device's driver preferences.
3. Save each setting before testing. Saving app preferences can trigger normal app configuration/initialization behavior; allow that to settle before clearing logs and beginning a test.
4. Clear Hubitat logs, click Refresh once on one device, then capture both the device log and Device Manager app log.

## Expected single-device trace
The device log should show `[REFRESH FLOW][DRIVER]` start, delegation to `parent.refreshDeviceData(serial)`, returned result, and end.
The app log should show `[REFRESH FLOW][APP]` targeted start, `Scope: SINGLE` with caller `refreshDeviceData/child-driver`, and targeted end. HTTP markers should show one `/api/media/{serial}` GET and the subsequent `getDeviceFeatures` POST.
There should be no `Scope: FLEET`, `syncDeviceStates START`, or requests for other device serials from that isolated test.

## Scope and safety
- Diagnostic logging only; no intended functional change to refresh selection or routing.
- Existing HTTP timeouts are unchanged: media GET remains 5 seconds; feature POST remains 10 seconds.
- Existing 5-second trailing refresh scheduling is unchanged.
- No NAS files or services are changed.
- This patch has passed source-level review and delimiter sanity checks where applicable, but has NOT been compiled by Hubitat or live-tested. Hubitat installation and live validation remain required.
