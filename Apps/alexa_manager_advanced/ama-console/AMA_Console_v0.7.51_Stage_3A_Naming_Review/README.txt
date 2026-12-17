AMA CONSOLE v0.7.51 — STAGE 3A NAMING & VOICE REVIEW

PACKAGE CONTENTS (all at ZIP root)
- index.html
- console-config.js (readable private-LAN configuration, preserved byte-for-byte from v0.7.50)
- README.txt
- CHANGELOG.md

REQUIRED NAS BASELINE
- AMA NAS Service v0.9.6. Deploy and verify the NAS update before this Console package.

DEPLOYMENT
1. Back up `/volume1/web/myama/index.html` and `/volume1/web/myama/console-config.js`.
2. Extract this ZIP.
3. Replace both files together in `/volume1/web/myama/`.
4. Preserve the working private-LAN `console-config.js` values; the supplied file is the byte-preserved configuration from v0.7.50.
5. Hard-refresh the Console with Ctrl+F5.
6. Open Device Management > Stage 03 Exposure & Approval > Step 3A — Naming & Voice.
7. Confirm the final Discovery candidate set is listed with Hubitat Device Name, Hubitat Label, driver, ID, Primary Device Type, Preparation Readiness, and Alexa Device Name.
8. Change an Alexa Device Name. The value is saved to the NAS as soon as the field changes. Reload the Console and confirm it persists.

BEHAVIOR
- Alexa Device Name defaults to Hubitat Label, or Hubitat Device Name when no label exists.
- A blanked field removes its override and restores the default.
- READY, READY WITH LIMITATIONS, NEEDS REVIEW, and BLOCKED candidates remain visible with readiness information.
- Stage 3A prepares names only. It does not create or expose Alexa endpoints.
- The Exposure Inventory distinguishes preparation readiness from actual Amazon exposure observation.

SCOPE
- Console and NAS shared-settings compatibility only.
- No Parent or Candidate Selection update is required.
- The v0.7.50 shared Discovery synchronization fix and v0.7.49 Step 2C grid are preserved.

ROLLBACK
Restore the backed-up `index.html` and `console-config.js`. The new NAS name setting may remain stored but is inert with the older Console.
