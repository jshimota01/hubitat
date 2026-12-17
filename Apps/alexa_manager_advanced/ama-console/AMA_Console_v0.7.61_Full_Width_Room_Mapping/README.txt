AMA CONSOLE v0.7.61 — THREE-ACROSS HUBITAT ROOM / ALEXA GROUP REVIEW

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

ROOM INTELLIGENCE IMPROVEMENT
- Displays every Hubitat room as an editable mapping row and includes every Alexa Group in the review.
- Exact-name matches are preselected; saved room mappings remain authoritative.
- Alexa Groups without a corresponding Hubitat room appear as additional rows with `— — —` in the Hubitat Room column and an orange `No confident match` indicator.
- Uses three complete, equal-width tables across the full card width on desktop; two tables at intermediate widths and one on narrow screens. Each table contains all three fields: Hubitat Room, Suggested / Assigned Alexa Group, and Match. No horizontal scrolling or clipped table overflow.
- Alexa Group names remain actual names, alphabetically sorted; no synthetic hierarchy labels are introduced.
- Preserves the existing room inference behavior and per-device group override behavior.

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
