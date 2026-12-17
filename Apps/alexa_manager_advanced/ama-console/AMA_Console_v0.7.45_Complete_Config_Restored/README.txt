AMA CONSOLE v0.7.45 — COMPLETE CONSOLE DEPLOYMENT PACKAGE

PACKAGE CONTENTS (ZIP ROOT)
- index.html — complete AMA Console website (v0.7.45).
- console-config.js — readable Console API configuration, carried forward unchanged from the previous complete v0.7.40 package.
- README.txt — deployment and interpretation instructions.
- CHANGELOG.md — complete release history, including v0.7.45 and v0.7.44.

Both deployable files are at the ZIP root. There is no enclosing project folder. Do not discard console-config.js; index.html loads it directly.

DEPLOYMENT
1. Back up the currently deployed /volume1/web/myama/index.html and /volume1/web/myama/console-config.js.
2. Extract this ZIP. The four files listed above are immediately visible at the ZIP root.
3. Copy BOTH index.html and console-config.js into /volume1/web/myama/, replacing the existing pair. Keep them beside each other.
4. Do not change the values in console-config.js during this update. The included file preserves the readable API base URL and API key from the previous complete Console package.
5. Open http://myama/ and hard-refresh with Ctrl+F5.
6. Confirm the Console connects to the NAS, loads the live Hubitat inventory, and retrieves shared review settings.
7. Open Device Management > Stage 2 Preparation > Step 2C — Functionality Review.

WHAT CHANGED IN v0.7.45
- Packaging correction only: restores console-config.js to the complete standalone Console deployment package.
- The index.html behavior is carried forward from v0.7.44 without functional changes.
- Support labels remain: SUPPORTED, NOT YET FULLY SUPPORTED, NO ALEXA MATCH IDENTIFIED, and IDENTITY ONLY.
- Step 2D continues to distinguish READY, READY WITH LIMITATIONS, NEEDS REVIEW, and BLOCKED.

CONFIGURATION
- console-config.js is intentionally readable for development and troubleshooting.
- It contains the API base URL and current AMA API key used by the Console.
- Keep this file beside index.html. Do not rename it; index.html loads it by that exact filename.
- The configuration file is included so the ZIP is self-contained and the complete Console can be deployed/restored as a pair.

SCOPE
- Console-only update. No NAS source, Parent source, device inventory, endpoint inventory, or persisted review records are replaced.
- Requires the existing AMA NAS v0.9.3 Console settings API and deployed Parent v0.7.24 / Candidate Selection v0.3.4 inventory feed.
- Does not change the contents of the NAS data directory.

VALIDATION
- Inline JavaScript syntax check: previously passed for the v0.7.44 source, which is unchanged except for version labels.
- ZIP integrity and required root contents checked for this package.
- Configuration file byte-for-byte matches the previous complete v0.7.40 Console package.
- Live rendering and NAS connection must be confirmed after deployment.

ROLLBACK
Restore the backed-up index.html and console-config.js together.
