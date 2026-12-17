AMA Console v0.7.85 — Identity / Approval Layout Corrections

PACKAGE CONTENTS
- index.html — complete AMA Console website.
- console-version.js — centralized Console release version source.
- CHANGELOG.md — complete retained release history.
- README.txt — deployment and release notes.

WHAT CHANGED IN v0.7.85
1. Intelligence navigation labels are now simply Identity and Approval & Exposure.
2. Preparation advances to Identity; Identity advances to Exposure.
3. Step 3D — Alexa Name Assignment has been removed from Identity.
4. The Step 3D device table has moved into Step 4A — Approval.
5. Step 4A shows only the consolidated Final Review Decision and its resulting status indicator, not the individual review lines and status pills.
6. The Step 4A table retains Hubitat Device Identity, Primary Device Type, Final Review Decision, and the editable Alexa Device Name.
7. Approval copy now refers to Identity without the redundant stage number.

IMPORTANT BEHAVIOR
- This is a Console-only layout and navigation correction.
- Existing room, naming, voice, and device assignment settings remain on their existing NAS keys.
- Final Review remains an assessment; this release does not add persisted approval decisions or automatically expose devices.
- Step 4B Exposure remains separate from Step 4A Approval.
- No NAS service, Hubitat Parent, API configuration, .env, live data/, Amazon authentication state, or persisted inventory is modified by this package.
