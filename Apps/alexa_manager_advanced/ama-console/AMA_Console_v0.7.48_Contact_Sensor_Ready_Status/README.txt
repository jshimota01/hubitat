AMA CONSOLE v0.7.48 — CONTACT SENSOR COMPLETION STATUS

PACKAGE CONTENTS (ZIP ROOT)
- index.html — complete AMA Console website.
- console-config.js — readable NAS API connection configuration; included unchanged.
- README.txt — deployment notes.
- CHANGELOG.md — Console release history.

DEPLOYMENT
1. Back up the current `/volume1/web/myama/index.html` and `/volume1/web/myama/console-config.js`.
2. Extract this ZIP.
3. Copy BOTH `index.html` and `console-config.js` into `/volume1/web/myama/`, replacing the existing pair. Keep them together.
4. Open `http://myama/` and hard-refresh with Ctrl+F5.

WHAT CHANGED
- The Console reads `/api/v1/alexa/events/status` from the NAS during its live data load.
- The Contact Sensor assessment in Step 2C and the readiness result in Step 2D use this live status.
- Contact Sensor appears SUPPORTED only when the NAS reports that Alexa Event Messaging credentials are configured and an Alexa customer event authorization grant is stored.
- If not ready, the Console explains whether the NAS credentials or Alexa's Send Alexa Events authorization grant is missing.
- Other capability statuses and existing device assignments are unchanged.

EVENT AUTHORIZATION SETUP
The Event Messaging Client ID/Secret are separate from the ordinary account-linking OAuth credentials. Add them to the existing NAS `.env`, rebuild the NAS service, enable Send Alexa Events on the skill's PERMISSIONS page, and re-enable the skill in the Alexa app so Alexa sends AcceptGrant. The Console then reflects the NAS status without a manual setting.

PERSISTENCE AND CONFIGURATION
- `console-config.js` is included and is byte-for-byte unchanged from the prior complete Console configuration file.
- Operational exclusions, assignments, and review records remain NAS-persisted in `data/console-settings.json`.
- No Console settings or NAS data are reset by this update.

VALIDATION
- Inline JavaScript parsed successfully with Node.
- ZIP contents are at the ZIP root and archive integrity was checked.
- Live NAS/Developer Console authorization is not simulated by the static Console check.

ROLLBACK
Restore the backed-up `index.html` and `console-config.js` together.
