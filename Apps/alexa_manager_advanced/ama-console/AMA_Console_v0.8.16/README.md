# AMA Console v0.8.16

Corrective release based on v0.8.15.

## Fix
- Corrected one extra closing `</div>` in the AMA Inventory panel markup. This had prematurely closed the main Console shell, placing Inventory Data, Intelligence, Operations, and Settings outside the original `.shell > main` layout.
- Preserved the individual AMA endpoint Remove action and its status reporting.

## Install
Replace the existing Console `index.html` and `console-version.js` with these package files. Preserve the existing `console-config.js` and other live configuration. Hard-refresh the browser after deployment.
