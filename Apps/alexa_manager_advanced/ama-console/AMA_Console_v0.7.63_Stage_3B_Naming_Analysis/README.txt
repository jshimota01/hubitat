AMA CONSOLE v0.7.63 — STAGE 3B NAMING ANALYSIS

PACKAGE CONTENTS
- index.html
- console-config.js
- console-version.js
- CHANGELOG.md
- README.txt

REQUIRED NAS BASELINE
- AMA NAS Service v0.9.8. Console-only update; no NAS rebuild required.

DEPLOYMENT
1. Back up the current index.html, console-config.js, and console-version.js in /volume1/web/myama/.
2. Extract this package.
3. Replace index.html and console-version.js. Preserve the live console-config.js values; the included file is supplied for package completeness only.
4. Hard-refresh the Console (Ctrl+F5).
5. Confirm the footer shows v0.7.63.
6. Open Device Management → Exposure & Approval → Step 3B Naming Analysis.

STAGE 3 WORKFLOW
- 3A Rooms
- 3B Naming Analysis
- 3C Voice Analysis (next implementation step)
- 3D Alexa Name Assignment

NAMING ANALYSIS
- Uses the same final candidate list used by the Exposure workflow after Discovery selection and Preparation eligibility filters.
- Carries each candidate's Step 3A Hubitat Room and assigned Alexa Group into the analysis view.
- Detects duplicate normalized Hubitat Device Names and Labels among candidates.
- Compares Hubitat names and labels with the loaded Amazon household inventory, reporting exact and similar name overlaps.
- Distinguishes findings from confirmed device identity: a matching Amazon name is not treated as a proven device relationship.
- Read-only analysis. It does not rename Hubitat devices, change room mappings, or assign final Alexa names.
- Amazon comparison status indicates whether Amazon household inventory is available; Hubitat-only checks remain available if it is not.

VERSION SOURCE
The one authoritative Console version is console-version.js. The title/footer read from that file.
