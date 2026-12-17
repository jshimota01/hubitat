AMA CONSOLE v0.7.54 — STAGE 3 ROOM MAPPING FIX

PACKAGE CONTENTS (all at ZIP root)
- index.html
- console-config.js (preserved from v0.7.51)
- README.txt
- CHANGELOG.md

REQUIRED NAS BASELINE
- AMA NAS Service v0.9.7. Deploy and verify the NAS update before this Console package.

DEPLOYMENT
1. Back up `/volume1/web/myama/index.html` and `/volume1/web/myama/console-config.js`.
2. Extract this ZIP.
3. Replace both files together in `/volume1/web/myama/`.
4. Preserve the working private-LAN `console-config.js` values; the supplied file is byte-preserved from the prior release.
5. Hard-refresh the Console with Ctrl+F5.
6. Open Device Management > Stage 03 Exposure & Approval.
7. Confirm Step 3A — Rooms, Step 3B — Voice, and Step 3C — Naming appear in that order, with the Save Stage 3 control at the top.
8. Confirm Hubitat room values are listed separately from inferred room candidates. Enter a room assignment in the Room Assignment column to save an AMA-specific per-device room override.

BEHAVIOR
- Hubitat roomName / roomId values are the authoritative room source when present.
- The inference fallback is intentionally conservative: recognizable room prefixes and explicit dash/colon/vertical-bar prefixes only. It does not assume arbitrary first words are room names.
- Inferred candidates remain suggestions; they are not automatically persisted as confirmed assignments.
- Per-device room overrides are stored separately from Hubitat Device Name, Hubitat Label, and Alexa Device Name.
- The room inventory uses room names represented by Hubitat devices. Empty Hubitat rooms that have no devices are not included because the current direct Hubitat inventory endpoint supplies device records, not a separate complete room catalog.
- Stage 3 review does not create or expose Alexa endpoints.

SCOPE
- Console v0.7.53 and NAS v0.9.7 shared-settings compatibility.
- No Hubitat Parent update is required; Parent v0.7.26 already reports roomName in its inventory records.
- Discovery and Preparation behavior is unchanged.

ROLLBACK
Restore the backed-up `index.html` and `console-config.js`. The new NAS room setting may remain stored but is inert with the older Console.


## v0.7.53 Stage 3 deployment

1. NAS Service v0.9.7 is already compatible with shared Console settings; no NAS rebuild is required for this Console-only release.
2. Replace `index.html` and `console-config.js` together in `/volume1/web/myama/`.
3. Hard-refresh the browser (Ctrl+F5).
4. Open Intelligence > Exposure & Approval to review Hubitat Room → Alexa Group suggestions.
5. Open Device Management > Stage 03 Exposure & Approval. Review 3A Rooms, then 3B Voice, then 3C Naming.
6. Room-to-group mappings and independent per-device group overrides save to the NAS settings store.

Alexa Groups are offered only when the Amazon inventory contains records explicitly identifiable as groups. The current Smart Home inventory may not expose group records; in that case the UI reports no identifiable groups rather than guessing.


## v0.7.54 correction

- Fixes a JavaScript ReferenceError in the Intelligence room-to-Alexa-Group mapping renderer (undefined `id` variable).
- Routes room mapping dropdown changes to the room-to-group persistence handler rather than the per-device override handler.
- No NAS rebuild required.
