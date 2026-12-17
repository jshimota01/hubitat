# AMA Console v0.7.33 — Preparation Workflow

## Package contents

- `index.html` — complete AMA Console website.
- `console-config.js` — private-LAN API configuration. Keep this file beside `index.html`.
- `README.md` — deployment notes and release summary.

## Deploy

1. Back up the current `index.html` and `console-config.js` in the Synology Web Station `myama` document root.
2. Extract this ZIP. It contains the three files listed above.
3. Copy `index.html` and `console-config.js` into the existing `myama` document root, replacing the previous versions. Keep both files together.
4. The supplied `console-config.js` preserves the previously packaged private-LAN API configuration. If your live file contains different working values, retain your live `console-config.js` rather than replacing it.
5. Hard-refresh the Console (Ctrl+F5).

## Changes in v0.7.33

- Updates the Discovery Inventory heading count to reflect the current Discovery result after eligibility and selected-capability filtering.
- Preparation candidates are derived from the final Discovery working set, rather than the broader inventory.
- Candidates without existing preparation records remain visible as NOT REVIEWED.
- Restructures Preparation into collapsible steps for Functional Classification, Capability & Compatibility Review, and Preparation Readiness.
- Moves Naming & Voice into Exposure & Approval.
- Moves Save & Continue to the top of Preparation.

## Scope and limitations

- Console-only update. It does not modify the Hubitat Parent app, AMA NAS service, Alexa integration, or Hubitat device records.
- The workflow layout and candidate handoff are updated. Editable per-device preparation decisions and NAS persistence are not implemented by this revision.
- Keep the Console and its configuration on the existing private LAN deployment.

## Rollback

Restore the backed-up `index.html` and `console-config.js`.
