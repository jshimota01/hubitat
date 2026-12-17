# AMA Console v0.7.19 — Device Management Stage 2 handoff

## Package contents

- `index.html` — complete AMA Console website.
- `console-config.js` — private-LAN API configuration. Keep this file beside `index.html`.

## Deploy

1. Back up the existing files in the Synology Web Station `myama` document root.
2. Extract this ZIP.
3. Copy `index.html` and `console-config.js` into the existing `myama` document root, replacing the previous versions.
4. Preserve the working `console-config.js` values if your live API base URL or credentials differ from the supplied configuration.
5. Reload the Console with a hard refresh (Ctrl+F5).
6. Open Device Management, wait for the live Hubitat inventory to load, then open Stage 1 Discovery and choose **Save & Continue to Preparation**.
7. Confirm Stage 2 lists the devices that pass the current Stage 1 Types filter. Devices without existing preparation records should appear as **NOT REVIEWED**.

## What changed in v0.7.19

- Stage 2 now displays the current Discovery candidate set: devices remaining after Stage 1 exclusions that pass the Discovery Types filter, excluding endpoints already managed by AMA.
- Candidates without preparation records are included and labeled **NOT REVIEWED**.
- The Stage 2 accordion summary reports candidate and reviewed counts rather than counting only existing preparation records.
- The complete Hubitat inventory remains unchanged; Stage 1 exclusions and Types filtering only determine the candidate set passed to Preparation.

## Scope and limitations

- This is a Console-only change. It does not modify the Hubitat Parent app, NAS service, Alexa integration, or device records.
- Existing preparation records are displayed where present. This revision does not create or persist new preparation records; it fixes the Stage 1-to-Stage 2 candidate handoff and presentation.
- The supplied configuration is for the private LAN Console. Keep it in the existing private network deployment and retain your currently working configuration values.

## Rollback

Restore the backed-up `index.html` and `console-config.js` files.
