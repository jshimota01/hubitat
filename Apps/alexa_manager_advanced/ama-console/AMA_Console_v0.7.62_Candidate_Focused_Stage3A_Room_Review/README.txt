AMA CONSOLE v0.7.62 — CANDIDATE-FOCUSED STAGE 3A ROOM REVIEW

PACKAGE CONTENTS (all at ZIP root)
- index.html
- console-config.js (preserved from v0.7.54)
- README.txt
- CHANGELOG.md

REQUIRED NAS BASELINE
- AMA NAS Service v0.9.8. No NAS rebuild is required for this Console-only correction.

DEPLOYMENT
1. Back up `/volume1/web/myama/index.html`, `/volume1/web/myama/console-config.js`, and `/volume1/web/myama/console-version.js`.
2. Extract this ZIP.
3. Replace `index.html`, `console-config.js`, and `console-version.js` together in `/volume1/web/myama/`.
4. Preserve the working private-LAN `console-config.js` values if they differ from the supplied copy.
5. Hard-refresh the Console with Ctrl+F5.
6. Confirm the NAS health indicator remains healthy and the Hubitat Rooms intelligence card renders without a JavaScript error.
7. Confirm Intelligence → Exposure & Approval still shows the full Hubitat Room / Alexa Group mapping.
8. Open Device Management → Stage 3A and confirm it lists only the candidate devices carried forward from Preparation, with Hubitat Room and per-device Alexa Group selection.

STAGE 3A ROOM REVIEW
- Step 3A now reviews only the final candidate set carried forward from Preparation, rather than repeating the entire Hubitat inventory.
- The table reuses Preparation's device identity, capabilities, Classification, Primary Device Type, and Preparation status, then adds Hubitat Room and Intelligent Alexa Room / Override.
- The selected Alexa Group starts from the shared room-to-group mapping. A per-device override changes only that candidate's Alexa Group assignment and does not alter the shared mapping.
- Compact counts show candidate total, candidates with an Alexa Group, and candidates needing room review.
- The complete Hubitat room inventory and room-to-group mapping remain in the Intelligence area; no shared intelligence or saved overrides are discarded.

SCOPE
- Console update paired with NAS v0.9.8.
- NAS is v0.9.8; Hubitat Parent remains unchanged.
- Discovery and Preparation behavior is unchanged.

ROLLBACK
Restore the backed-up `index.html` and `console-config.js`.

GROUP HANDLING
- Loads Alexa Groups from the dedicated `/v1/amazon/groups` endpoint.
- Uses each actual Alexa Group name as-is; hierarchy does not hide, combine, or decorate selectable Groups.
- Suggests an exact Hubitat Room / Alexa Group name match first.
- Presents all actual Alexa Groups in alphabetical order for room and per-device overrides.


VERSION SOURCE (v0.7.59)
The single authoritative Console display version is maintained in console-version.js. The browser title and footer read from this file. Update its version value once per release; do not hard-code versions separately in index.html.

Version 0.7.61 specifically fixes the parent grid constraint by making the room mapping section span the full width of the policy-options container.
