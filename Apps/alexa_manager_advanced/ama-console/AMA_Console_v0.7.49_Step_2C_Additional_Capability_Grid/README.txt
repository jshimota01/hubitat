AMA CONSOLE v0.7.49 — STEP 2C CAPABILITY REVIEW LAYOUT

PACKAGE CONTENTS (ZIP ROOT)
- index.html — complete AMA Console website.
- console-config.js — readable NAS API connection configuration; included unchanged from v0.7.48.
- README.txt — deployment notes.
- CHANGELOG.md — Console release history.

DEPLOYMENT
1. Back up the current /volume1/web/myama/index.html and /volume1/web/myama/console-config.js.
2. Extract this ZIP.
3. Copy BOTH index.html and console-config.js into /volume1/web/myama/, replacing the existing pair. Keep them together.
4. Open http://myama/ and hard-refresh with Ctrl+F5.

WHAT CHANGED
- Step 2C keeps the three primary areas together across the top of each device: Hubitat identity, Primary Device Type & human review, and Primary Alexa compatibility.
- Other Hubitat Capabilities & Alexa Compatibility now appears below those three areas, across the full device width.
- Additional capability cards display three across, wrapping to two and then one column on narrower screens.
- Existing capability names, Alexa equivalents, automatic support status, explanations, and the Reviewed checkbox remain unchanged.

WHAT DID NOT CHANGE
- No capability matching or support-level rules were changed.
- No readiness calculation, discovery filtering, saved assignment, human-review persistence, NAS API, Event Gateway authorization, or Exposure behavior was changed.
- NAS-persisted Console settings remain in data/console-settings.json.

VALIDATION
- Inline JavaScript syntax check passed.
- HTML parser structural check passed.
- ZIP archive integrity checked; all four deployable files are at the ZIP root.
- console-config.js was copied byte-for-byte from v0.7.48.

ROLLBACK
Restore the backed-up index.html and console-config.js together.
