AMA CONSOLE v0.7.64 — CACHED INVENTORY REFRESH

PACKAGE CONTENTS (all at ZIP root)
- index.html
- console-config.js
- console-version.js
- README.txt
- CHANGELOG.md

BASELINE AND SCOPE
- Built directly from the verified v0.7.62 release archive.
- Preserves the v0.7.62 candidate-focused Stage 3A room workflow.
- Console-only update; AMA NAS Service v0.9.8 remains the required baseline. No NAS rebuild or Hubitat Parent change is required.

STAGE 3 WORKFLOW
- 3A — Rooms: only the final candidate devices carried forward from Preparation. The table retains device identity, capabilities, Classification, Primary Device Type, Preparation status, Hubitat Room, and Alexa Group assignment. The complete room inventory and shared room-to-group intelligence remain in Intelligence.
- 3B — Naming Analysis: read-only duplicate and similar-name analysis across Hubitat Device Names and Hubitat Labels, plus comparisons with names in the currently loaded Amazon household inventory. Displays each candidate’s 3A room and Alexa Group context. An Amazon name overlap is an observation, not proof of physical-device identity.
- 3C — Voice Analysis: placeholder for Alexa voice ambiguity analysis.
- 3D — Alexa Name Assignment: existing independently saved Alexa Device Name editor, moved to the final step. Hubitat Device Name and Hubitat Label remain unchanged.

DEPLOYMENT
1. Back up the current `/volume1/web/myama/index.html`, `/volume1/web/myama/console-config.js`, and `/volume1/web/myama/console-version.js`.
2. Extract this ZIP.
3. Replace `index.html`, `console-config.js`, and `console-version.js` together in `/volume1/web/myama/`. Preserve the working private-LAN `console-config.js` values if they differ from the packaged copy.
4. Hard-refresh the Console with Ctrl+F5.
5. Verify the footer reports v0.7.64.
6. Naming Analysis shows the NAS Amazon-inventory cache retrieval timestamp and refreshes after the explicit Amazon data refresh.
6. Open Device Management → Exposure & Approval. Confirm 3A shows only the Preparation candidate set (not the full 20-room inventory), then inspect 3B Naming Analysis.
7. Confirm Intelligence still contains the complete Hubitat Room / Alexa Group mapping.

VERSION SOURCE
`console-version.js` is the single authoritative display-version source. Do not hard-code a separate version in index.html.

ROLLBACK
Restore the backed-up `index.html`, `console-config.js`, and `console-version.js`.
