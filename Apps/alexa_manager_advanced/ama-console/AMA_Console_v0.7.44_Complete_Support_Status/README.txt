AMA CONSOLE v0.7.44 — COMPLETE CAPABILITY SUPPORT STATUS

PACKAGE CONTENTS (ZIP ROOT)
- index.html — complete AMA Console website update.
- README.txt — deployment and interpretation instructions.
- CHANGELOG.md — release history.

console-config.js is intentionally NOT included. This update does not change it. Keep the currently deployed, working console-config.js beside index.html.

DEPLOYMENT
1. Back up the current /volume1/web/myama/index.html.
2. Open the ZIP. The deployable index.html is immediately at the ZIP root; there is no enclosing project folder.
3. Replace only /volume1/web/myama/index.html.
4. Do not replace or edit console-config.js for this update.
5. Open http://myama/ and hard-refresh with Ctrl+F5.
6. Open Device Management > Stage 2 Preparation > Step 2C — Functionality Review.

WHAT CHANGED
- Replaces LIMITED SUPPORT and other incomplete implementation labels with NOT YET FULLY SUPPORTED.
- Makes the support standard explicit: a capability is SUPPORTED only when its complete Alexa function is implemented and ready for Exposure. Sensor adapters that are not complete are marked NOT YET FULLY SUPPORTED.
- Removes internal reporting names and partial-implementation terminology from the Console's user-facing support labels.
- Keeps the support assessment separate from the human PASS / FAIL decision. The human result records whether you accept the function as suitable for this device; it does not change what the current AMA build can do.
- Keeps Step 2C focused on the per-device Primary Device Type and other Hubitat capabilities.
- Clarifies that Stage 2 Preparation determines whether an identified and reviewed device is ready to move to Stage 3 Exposure. Preparation itself does not create or expose an Alexa endpoint.

SUPPORT LEVELS
- SUPPORTED — the current AMA build fully implements the Alexa function, including the required commands, state handling, and reporting, and it is ready for Exposure.
- NOT YET FULLY SUPPORTED — an Alexa equivalent has been identified, but the current AMA build does not yet provide the complete function.
- NO ALEXA MATCH IDENTIFIED — AMA has not selected an equivalent Alexa function for this Hubitat capability.
- IDENTITY ONLY — the Hubitat capability is an identity hint, not a separate function to expose.

STEP 2D — IS THE DEVICE PREPARED?
Step 2D combines the Primary Device Type review, the Primary PASS / FAIL result, and the findings for the device's additional Hubitat capabilities.
- READY — the primary function is supported, the Primary Device Type is marked Reviewed, the primary result is PASS, and all additional functions have been reviewed without known limitations.
- READY WITH LIMITATIONS — the primary function is fully supported, but additional non-primary capabilities are not yet fully supported; their human reviews have been completed and passed. An incomplete primary function remains BLOCKED. The known limitations are displayed so they can be considered during Stage 3 Exposure.
- NEEDS REVIEW — one or more required human review decisions have not been recorded, or an additional function has been marked FAIL and needs consideration.
- BLOCKED — the Primary Device Type does not match a capability the device reports, the primary Alexa function is not supported by the current AMA build, there is no AMA mapping for the primary function, or the primary result is FAIL.

READY / READY WITH LIMITATIONS means the device may continue to Stage 3 Exposure. It does not mean an Alexa endpoint has already been created or exposed. Exposure is handled separately in Stage 3.

HUMAN REVIEW CONTROLS
- Reviewed checkbox: check only after visually confirming that the assigned Primary Device Type is the best possible fit for the device.
- PASS / FAIL buttons: record your review of the primary function and each additional functional Hubitat capability.
- These are human review records, not physical device tests. They do not override the AMA support level.
- Reviews are saved through the existing NAS Console settings API in the mounted AMA data/console-settings.json file and survive browser refreshes.
- If a device's Primary Device Type or Hubitat capability list changes, its prior review becomes stale and must be repeated.

SCOPE AND REQUIREMENTS
- Console-only update. No NAS source, Parent source, device inventory, endpoint inventory, or persisted review records are replaced.
- Requires the existing AMA NAS v0.9.3 Console settings API and the deployed Parent v0.7.24 / Candidate Selection v0.3.4 inventory feed.
- Existing console-config.js remains unchanged and must remain beside index.html.

VALIDATION
- Inline JavaScript syntax check: passed.
- Eight readiness logic tests: passed, covering READY, READY WITH LIMITATIONS, NEEDS REVIEW, BLOCKED, and primary/additional function outcomes.
- ZIP integrity check: performed at package creation.
- Live rendering and review persistence still require confirmation in the deployed browser.

ROLLBACK
Restore the backed-up index.html. No other deployed files need to be changed.
