AMA Console v0.7.83 — Identity / Approval & Exposure Restructure

PACKAGE CONTENTS
- index.html — complete AMA Console website.
- console-version.js — centralized Console release version source.
- CHANGELOG.md — complete retained release history.
- README.txt — deployment and release notes.

WHAT CHANGED IN v0.7.83
1. Stage 03 is now named Identity throughout the Console.
2. The existing Stage 03 workflow remains intact:
   - 3A Rooms
   - 3B Naming Analysis
   - 3C Voice Analysis
   - 3D Alexa Name Assignment
3. A new final Stage 04 — Approval & Exposure has been added:
   - 4A Approval
   - 4B Exposure
4. The Exposure Inventory has moved from Stage 03 to Step 4B.
5. Intelligence now has separate Stage 03 — Identity and Stage 04 — Approval & Exposure sections.
   - Identity retains Hubitat Rooms, Naming, and Voice Naming Rules.
   - Stage 04 contains Approval Requirements and Exposure Requirements.
6. Stage progression now follows Discovery → Preparation → Identity → Approval & Exposure.

IMPORTANT BEHAVIOR
- This is a Console-only structural/UI update.
- Existing Stage 03 rendering and NAS settings keys are retained internally to preserve saved room mappings, naming overrides, voice rules, and existing inventory behavior.
- Stage 4A establishes the approval workflow and policy location. It does not yet create or persist device approval decisions.
- Step 4B displays the existing Exposure Inventory; it does not introduce new endpoint registration or exposure actions.
- No NAS service, Hubitat Parent, API configuration, .env, live data/, Amazon authentication state, or persisted inventory is modified by this package.

DEPLOYMENT
1. Back up the current Console files in /volume1/web/myama/.
2. Extract this package.
3. Replace index.html and console-version.js in the existing Console document root.
4. Preserve the currently working console-config.js; this package does not include or replace it.
5. Hard-refresh the Console (Ctrl+F5).
6. Verify Device Management shows Stage 03 Identity followed by Stage 04 Approval & Exposure.
7. Verify Intelligence has separate Stage 03 — Identity and Stage 04 — Approval & Exposure tabs.

ROLLBACK
Restore the backed-up index.html and console-version.js. Keep the existing console-config.js unchanged.
