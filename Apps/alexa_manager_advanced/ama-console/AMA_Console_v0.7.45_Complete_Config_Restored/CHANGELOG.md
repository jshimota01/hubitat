## v0.7.45 — 2026-11-27
- Restores `console-config.js` to the complete standalone Console package.
- Includes the same readable API base URL and API key configuration carried by the previous complete v0.7.40 Console package.
- No behavior changes from v0.7.44. The existing support-status labels and Stage 2C/2D workflow are retained.
- Package contains deployable files at the ZIP root; no enclosing folder.

# AMA Console Changelog

## v0.7.44 — 2026-11-27 — Complete capability support status
- Replaces LIMITED SUPPORT and NOT SUPPORTED IN THIS BUILD labels with NOT YET FULLY SUPPORTED for incomplete or absent AMA implementations.
- Reserves SUPPORTED for Alexa functions fully implemented and ready for Exposure.
- Sensor capabilities without a complete implementation are marked NOT YET FULLY SUPPORTED.
- An incomplete Primary Device Type function now makes the device BLOCKED in Step 2D; incomplete additional functions remain visible as limitations after their human review.
- Removes the previous partial sensor state explanation from Step 2C and Step 2D.
- Console-only update. ZIP root contains index.html, README.txt, and CHANGELOG.md; console-config.js is unchanged and omitted.

## v0.7.43 — 2026-11-27 — Plain-language capability support and Preparation readiness
- Replaces the user-facing PARTIAL status with LIMITED SUPPORT and explains the practical limitation without requiring knowledge of Alexa reporting terminology.
- Explains that AMA can return a current sensor value when Alexa asks, but does not yet automatically notify Alexa when a sensor changes.
- Removes internal reporting names from the user-facing compatibility review.
- Clarifies that Stage 2 Preparation determines whether a device is ready to proceed to Stage 3 Exposure; no endpoint is created during Preparation.
- Adds READY WITH LIMITATIONS when a known limitation has been reviewed and accepted.
- Keeps unsupported or unmapped primary functionality BLOCKED; keeps outstanding human decisions in NEEDS REVIEW.
- Console-only update. ZIP root contains index.html, README.txt, and CHANGELOG.md. The existing console-config.js is unchanged and omitted.


## v0.7.42 — 2026-11-26 — Primary and additional capability review; actionable Step 2D readiness
- Rebuilds Step 2C around one device per row, using the exact final candidate set from Step 2B.
- Shows Hubitat Device Name, Hubitat Label, Hubitat Driver, Classification, and Primary Device Type separately.
- Checks the assigned Primary Device Type against the Hubitat capability declarations actually reported for the device.
- Shows the mapped Alexa interface and current NAS v0.9.3 adapter maturity for the primary function.
- Lists every other Hubitat capability underneath the same device's primary assessment, with an independent Alexa mapping / current AMA support result.
- Removes supported-attribute, supported-command, and current-value sample checks from the Step 2C compatibility model. Compatibility review uses Hubitat capability declarations only.
- Adds PASS / FAIL human compatibility results for the primary function and each additional functional capability.
- Adds a Primary Device Type **Reviewed** checkbox to record that a person visually confirmed the selected Primary Device Type is the best fit.
- Persists the human review records through the existing NAS Console settings API in `data/console-settings.json`.
- Invalidates saved review results when the Primary Device Type or Hubitat capability declaration list changes.
- Implements Step 2D as a live READY / NEEDS REVIEW / BLOCKED table with specific reasons, next actions, and a direct link to the corresponding Step 2C device.
- Console-only update. `console-config.js` is unchanged and omitted from the ZIP. ZIP contents are at the root with no enclosing project directory.

## v0.7.41 — 2026-11-26 — Step 2C Functionality & Compatibility Review (superseded by v0.7.42)
- Replaces the Step 2C explanatory placeholder with a live per-device table sourced from the exact Step 2B candidate set.
- Displays the existing Classification and Primary Device Type assignments for each device.
- Cross-references Hubitat-declared capabilities to known Alexa interfaces and NAS adapter maturity.
- The v0.7.41 implementation also checked supported attribute and command declarations. That approach is removed in v0.7.42; the agreed review is based on Hubitat capability declarations only.
- Preserves multi-capability devices by evaluating each function independently.
- Adds search and pagination; no new API route or persistent data migration was required for v0.7.41.
- No endpoint exposure or device control was performed by Step 2C.

## v0.7.40 — 2026-11-26 — NAS-persisted Console configuration and refactor iteration 1
- Baseline Console package used for the incremental Step 2C work.
