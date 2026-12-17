AMA CONSOLE v0.7.65 — NAMING ANALYSIS WORKTABLE

PACKAGE CONTENTS (all at ZIP root)
- index.html
- console-config.js
- console-version.js
- README.txt
- CHANGELOG.md

BASELINE AND SCOPE
- Built directly from the verified v0.7.64 release archive in the AMA Library.
- Preserves the v0.7.62 candidate-focused Stage 3A room workflow.
- Console-only update; AMA NAS Service v0.9.9 is the required baseline. No NAS rebuild or Hubitat Parent change is required.

STAGE 3 WORKFLOW
- 3A — Rooms: only the final candidate devices carried forward from Preparation. The table retains device identity, capabilities, Classification, Primary Device Type, Preparation status, Hubitat Room, and Alexa Group assignment. The complete room inventory and shared room-to-group intelligence remain in Intelligence.
- 3B — Naming Analysis: sortable worktable with Hubitat Device Name stacked over Hubitat Label; Exposure Status (Echo Skill, AMA Connected, Already Connected, or Available); editable Proposed Alexa Name; and Analysis Findings. Existing names prefill only when current exposure data or an explicit inventory relationship identifies an endpoint. Proposed names are saved to AMA NAS and shared with Step 3D. The 3A Alexa Room column is removed from this table only; room assignments remain in the 3A workflow. Name overlap alone is a conflict, not proof of device identity.
- 3C — Voice Analysis: placeholder for Alexa voice ambiguity analysis.
- 3D — Alexa Name Assignment: existing independently saved Alexa Device Name editor, moved to the final step. Hubitat Device Name and Hubitat Label remain unchanged.

DEPLOYMENT
1. Back up the current `/volume1/web/myama/index.html`, `/volume1/web/myama/console-config.js`, and `/volume1/web/myama/console-version.js`.
2. Extract this ZIP.
3. Replace `index.html`, `console-config.js`, and `console-version.js` together in `/volume1/web/myama/`. Preserve the working private-LAN `console-config.js` values if they differ from the packaged copy.
4. Hard-refresh the Console with Ctrl+F5.
5. Verify the footer reports v0.7.64.
6. Naming Analysis shows the NAS Amazon-inventory cache retrieval timestamp and refreshes after the explicit Amazon data refresh.
7. Open Device Management → Exposure & Approval. Confirm 3A shows only the Preparation candidate set (not the full 20-room inventory), then inspect 3B Naming Analysis.
7. Confirm Intelligence still contains the complete Hubitat Room / Alexa Group mapping.

VERSION SOURCE
`console-version.js` is the single authoritative display-version source. Do not hard-code a separate version in index.html.

ROLLBACK
Restore the backed-up `index.html`, `console-config.js`, and `console-version.js`.


## v0.7.66 startup behavior
Console initialization loads cached inventory domains first. Health, Activity, and NAS operational status are hydrated afterward through the cache-only NAS status endpoint. The ordinary page-load path no longer calls the live Parent snapshot endpoint.
