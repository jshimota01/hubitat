AMA CONSOLE v0.7.69 — STEP 3B EXPOSURE STATUS FIX

PURPOSE
Corrects Step 3B Exposure Status so a device explicitly reported by the Hubitat Parent as exposed through the legacy Hubitat Echo Skill is shown as `Echo Skill`, rather than incorrectly showing `Available`.

WHAT CHANGES
- Reads the Parent's per-device exposure observation object, including its top-level owner and endpoint details.
- Continues to support the older array-shaped exposure observation.
- Uses explicit `LEGACY_HUBITAT` ownership evidence for the device; it does not infer device ownership from a matching name.
- Preserves AMA Connected and other observed exposure statuses.
- Analysis Findings, Amazon inventory name comparisons, proposed-name conflict detection, and name-save behavior are unchanged.

DEPLOYMENT
1. Back up `/volume1/web/myama/index.html` and `/volume1/web/myama/console-version.js`. Keep the existing `console-config.js` untouched.
2. Extract this package. Copy `index.html` and `console-version.js` into `/volume1/web/myama/`, replacing those two files.
3. Do not change `console-config.js`; it must retain the existing LAN API base and API key.
4. Open `http://myama`, hard-refresh with Ctrl+F5, and confirm footer version v0.7.69.
5. Open Step 3B Naming Analysis. Devices explicitly reported as `LEGACY_HUBITAT` by the Parent should show `Echo Skill`. Verify Analysis Findings remain as before.

SCOPE / PRESERVATION
Console-only change. No NAS service/container rebuild or restart. No Hubitat Parent update. No changes to `.env`, `data/`, Amazon authentication, inventory, relationships, Console settings, or API key.

ROLLBACK
Restore the backed-up `index.html` and `console-version.js`.
