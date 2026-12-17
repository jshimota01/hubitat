AMA CONSOLE v0.7.67 — STARTUP DIAGNOSTICS TEST RELEASE

BASELINE
Built from the verified AMA Console v0.7.66 Two-Phase Cache-First Loading package. NAS v0.9.10 and Hubitat Parent v0.7.27 remain the deployment baseline. No Parent or NAS code change is included in this test package.

WHAT CHANGED
- NAS settings retrieval and five cached inventory-domain requests now begin concurrently.
- Legacy browser settings are migrated with one PATCH request instead of one sequential PATCH per key.
- Initial inventory is not fetched a second time during status hydration.
- Browser developer-console diagnostics report API request times, migration time, inventory rendering, Potential/Exposure rendering, status rendering, and total initialization time.

DEPLOYMENT
1. Back up the current /volume1/web/myama/index.html, console-config.js, and console-version.js.
2. Extract this ZIP.
3. Replace index.html and console-version.js in /volume1/web/myama/. Preserve the existing private console-config.js; it is not changed by this release.
4. Hard-refresh the Console with Ctrl+F5.
5. Confirm the footer reports v0.7.67.

TEST / TIMING COLLECTION
1. Open the Console in Firefox. Press F12 and select the Console tab.
2. Clear the console, then hard-refresh the page (Ctrl+F5).
3. Wait until the Console is fully usable and the [AMA startup] COMPLETE message appears.
4. In the Console tab, right-click and choose Save All Messages to File (or copy the complete [AMA startup] messages and final timing table).
5. Send that output along with the observed wall-clock time from refresh until the Console is usable.
6. If possible, also open the Network tab, enable Disable Cache, reload once, and save the request list with timing columns visible.

IMPORTANT
This is a diagnostic release, not a claim that the 20-second delay is fixed. The timing output distinguishes server/API waits from browser-side rendering and migration. Do not clear browser storage or NAS data as part of this test.

ROLLBACK
Restore the backed-up index.html and console-version.js. No NAS data or settings are changed by installing this Console package.
