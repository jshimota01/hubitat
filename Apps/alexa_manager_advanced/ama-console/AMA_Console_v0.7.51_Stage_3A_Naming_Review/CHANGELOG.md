# AMA Console Changelog

## v0.7.51 — Stage 3A Naming & Voice review

- Implements the previously unpopulated Stage 3A Naming & Voice view with the final Discovery candidate devices.
- Displays Hubitat Device Name, Hubitat Label, driver, device ID, Primary Device Type, and calculated Preparation Readiness for each candidate.
- Adds an editable Alexa Device Name, defaulting to Hubitat Label or Hubitat Device Name.
- Saves each Alexa Device Name to the NAS-owned Console settings document; a blank value removes the override and restores the default.
- Keeps NEEDS REVIEW and BLOCKED candidates visible with their specific readiness reasons rather than silently omitting them.
- Populates the Exposure Inventory from the final Discovery candidate set and shows calculated readiness separately from observed Alexa exposure.
- Does not create or expose Alexa endpoints. Final exposure approval remains a separate future step.
- Preserves the v0.7.50 shared Discovery settings fix, the v0.7.49 three-column Step 2C capability grid, and current Contact Sensor SUPPORTED status.

## Deployment

1. Deploy NAS Service v0.9.6 first and verify `/api/health` reports `0.9.6`.
2. Replace `index.html` and `console-config.js` together in `/volume1/web/myama/`.
3. Hard-refresh the browser with Ctrl+F5.
4. Open Device Management > Stage 03 Exposure & Approval > Step 3A — Naming & Voice.
5. Confirm the final Discovery candidates appear with readiness statuses and editable Alexa Device Names.
6. Change one name and confirm the save message reports that it was saved to AMA NAS; reload and confirm it persists.

## Scope

- Console-only UI and NAS shared-settings persistence change.
- No Hubitat Parent or Candidate Selection app update.
- No endpoint is registered or exposed to Alexa by this release.
