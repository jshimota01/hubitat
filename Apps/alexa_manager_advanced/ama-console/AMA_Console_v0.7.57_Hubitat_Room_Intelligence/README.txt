AMA CONSOLE v0.7.57 — SIMPLIFIED HUBITAT ROOM TO ALEXA GROUP INTELLIGENCE

PACKAGE CONTENTS (all at ZIP root)
- index.html
- console-config.js (preserved from v0.7.54)
- README.txt
- CHANGELOG.md

REQUIRED NAS BASELINE
- AMA NAS Service v0.9.8. No NAS rebuild is required for this Console-only correction.

DEPLOYMENT
1. Back up `/volume1/web/myama/index.html` and `/volume1/web/myama/console-config.js`.
2. Extract this ZIP.
3. Replace both files together in `/volume1/web/myama/`.
4. Preserve the working private-LAN `console-config.js` values if they differ from the supplied copy.
5. Hard-refresh the Console with Ctrl+F5.
6. Confirm the NAS health indicator remains healthy and the Hubitat Rooms intelligence card renders without a JavaScript error.
7. Confirm the Hubitat room count and room-to-group table remain populated.

FIX
- Calculates the inferred room candidate in a local variable before using it in the `roomAssignment` result. This corrects the `ReferenceError: inferred is not defined` seen in v0.7.54.
- Preserves source priority: Hubitat room assignment, then AMA-reviewed per-device override, then inferred candidate.
- Inferred room candidates remain suggestions and are not silently persisted as confirmed assignments.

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
