AMA CONSOLE v0.7.41 — STEP 2C FUNCTIONALITY & COMPATIBILITY REVIEW

PACKAGE CONTENTS
- Console/index.html — complete AMA Console website, version 0.7.41.
- Console/console-config.js — unchanged copy of the current v0.7.40 Console configuration file.
- CHANGELOG.md — release notes.

DEPLOYMENT
1. Back up the existing index.html in the Synology Web Station myama document root.
2. Extract this package.
3. Replace only the deployed index.html with Console/index.html.
4. Keep the currently deployed console-config.js and its working connection values. The included copy is provided for completeness; do not overwrite a locally edited configuration unless it is the same one you intend to keep.
5. Open http://myama/ and perform a hard refresh (Ctrl+F5).
6. Open Device Management > Preparation > Step 2C — Functionality & Compatibility Review.

REQUIRES
- AMA NAS Service v0.9.3 for the existing NAS-backed Console settings and inventory APIs.
- Hubitat Parent v0.7.24 and Candidate Selection v0.3.4 for the current inventory contract, including supportedAttributes, supportedCommands, and currentValues.

WHAT CHANGED IN v0.7.41
- Replaces the empty Step 2C placeholder with a per-device compatibility table.
- Uses the exact final candidate set shown in Step 2B (same exclusions, selected Hubitat capabilities, and AMA-managed-device filtering).
- Shows each device's Classification and Primary Device Type assignments from Step 2A/2B.
- Evaluates every recognized Hubitat function independently, including devices with multiple capabilities.
- Checks actual Hubitat capability declarations and, where the current NAS adapter exists, the required supported attribute and command declarations.
- Cross-references each function to its Alexa interface and the current NAS capability adapter status.
- Identifies functions that are partially implemented, not yet implemented, need semantic/mapping review, or lack required Hubitat evidence.
- Keeps unmapped Hubitat capabilities visible rather than silently dropping them.
- Adds search and pagination for larger inventories.
- Performs no endpoint registration, removal, Alexa discovery, or device command. Step 2C is a review only.

ASSESSMENT BOUNDARIES
- SUPPORTED means the NAS adapter exists and Hubitat reported the required attribute/command evidence. Switch control supports TurnOn/TurnOff and ReportState; proactive ChangeReport for external state changes is not yet enabled.
- PARTIAL means the NAS can advertise the Alexa interface and retrieve state, but proactive ChangeReport is not implemented yet. This currently applies to Contact, Motion, Temperature, and Humidity sensors.
- NOT IMPLEMENTED means a likely Alexa interface is identified but the NAS does not yet have that adapter.
- NEEDS REVIEW means Hubitat evidence is incomplete or AMA has not established the correct Alexa mapping/semantics yet.
- Current attribute samples are informational only; absence of a sample at scan time is not treated as proof of incompatibility.
- Temperature values require a valid Celsius/Fahrenheit unit at runtime. Candidate Selection's current-value snapshot does not independently prove the unit.
- Battery reporting is not implemented. It will therefore remain visible as an unmapped/review item if the Hubitat inventory reports a corresponding capability.
- Illuminance is shown as requiring mapping review; AMA does not currently assign it an Alexa interface.
- This is an inventory-evidence review, not a physical hardware certification or a guarantee that Amazon will accept a future endpoint.

VALIDATION
- Inline JavaScript syntax check: passed.
- Compatibility helper tests with representative synthetic inventory: passed (Switch; multi-capability contact/motion/temperature/humidity/illuminance sensor; SwitchLevel dimmer; missing Contact attribute).
- Live Hubitat rendering and live Alexa certification have not been performed by this package build.

ROLLBACK
Restore the backed-up index.html. No NAS files, Parent files, or persisted device/Console settings are changed by this Console-only release.
