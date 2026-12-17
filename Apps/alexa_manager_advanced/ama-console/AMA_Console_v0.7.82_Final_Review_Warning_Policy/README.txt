AMA CONSOLE v0.7.72 — INDEPENDENT EXPOSURE STATUS AND NAME CONFLICTS

Purpose
Adds configurable, advisory voice-naming rules to Intelligence and uses those rules during Step 3B Naming Analysis. Step 3C now receives and displays the same candidate-level findings, proposed Alexa names, primary device types, and room assignments.

Voice rules (default ON)
- Type vs. name conflict: flags a proposed name that repeats its own primary device type, such as a Light named “Hallway Light” or simply “Light”.
- Singular vs. plural collision: flags counterparts such as Light/Lights or Fan/Fans when another proposed name or Amazon inventory entry uses the counterpart.
- Similar spoken names: flags close text-similarity matches as a caution, not a prediction of certain Alexa recognition failure.
- Room context for competing devices: flags same-type devices with the same proposed name assigned to different rooms.

All findings are warnings. They do not block names, change approval, or expose/deregister any Alexa endpoint.

Room naming recommendation
Room names are not mandatory on every Alexa Device Name. Use a room prefix when it meaningfully distinguishes similar devices across the household. Alexa room/group context can help, but the Console does not assume it reliably disambiguates identical spoken names.

Data handling
- Rule settings persist to AMA NAS shared Console settings as amaConsole.voiceNamingRules.v1.
- Step 3B Analysis Findings remains unchanged: it continues to report the existing Hubitat/Amazon naming checks. Voice findings are evaluated alongside the Step 3B data but are displayed separately in Step 3C.
- Step 3C displays the Step 3B candidate-level analysis in the same Console session. Proposed names continue to persist through the existing NAS setting and remain carried into Step 3D.
- Existing console-config.js must be preserved; this package contains no API key or API-base configuration.

Installation
1. Back up the current /volume1/web/myama/index.html, console-version.js, and CHANGELOG.md.
2. Replace those three files from this package in /volume1/web/myama/.
3. Do NOT replace console-config.js.
4. Open http://myama and hard-refresh with Ctrl+F5.
5. In Intelligence → Exposure & Approval → Voice Naming Rules, verify the four rule controls. Their changes should report that they were saved to AMA NAS.
6. Open Device Management → Stage 03 Exposure & Approval. Step 3B should show the added voice warnings; Step 3C should show the carried-forward candidate analysis.

Scope
Console-only update. No NAS service rebuild/restart, Hubitat Parent or Child update, Amazon inventory mutation, or Alexa endpoint exposure operation is included.


v0.7.71 change
- Step 3B can now identify legacy Echo Skill endpoints from Amazon inventory source metadata when the explicit Parent relationship is not available. It requires an exact Hubitat Device Name or Hubitat Label match plus legacy Echo Skill source metadata.
- Status text: “Existing — Echo Skill” with supporting explanation. Analysis Findings are not changed.

v0.7.72 change
- Confirmed legacy Echo Skill exposure now displays “Unavailable — Used by Echo Skill” in Exposure Status, with supporting text explaining that the endpoint is already exposed through the legacy skill and is unavailable for new AMA exposure.
- Exposure Status and Analysis Findings are evaluated independently. An existing Amazon endpoint can produce both “Unavailable — Used by Echo Skill” and “Proposed name already exists in Amazon inventory” on the same row.
- Name conflict detection no longer suppresses a match merely because the endpoint is believed to be the candidate's own legacy endpoint. A name collision is still a naming conflict.
- Legacy ownership detection still requires explicit ownership/relationship evidence or the conservative exact Hubitat identity + legacy source metadata fallback. A name match alone does not establish Echo Skill ownership.

v0.7.73 — Step 3D Final Review
The Step 3D review contains four independent lines: Room / Alexa Group, Preparation Readiness, Exposure Status, and Name Analysis. Each line displays the evaluated value and green Okay or orange Warning status. Name Analysis carries forward Step 3B findings and Step 3C voice warnings. Original findings remain unchanged.

v0.7.74 — Step 3D Final Review
Eight independent checks are displayed: 2A Classification, 2B Primary Device Type, 2C Functionality Review, 2D Preparation Readiness, 3A Room, Exposure Status, 3B Name Analysis, and 3C Voice Analysis. Each has an Okay or Warning indicator and supporting reason. All eight must be Okay to pass the review. Any Functionality Review issue is a hard stop. Passing marks a device eligible for the final Exposure decision; it does not expose the device automatically.

v0.7.75 — Final Review Decisions
- All green: PASS — Ready for Exposure.
- Orange warnings without a hard stop: Proceed — Ignore Warnings. The device may continue to the final Exposure stage.
- Red hard stop: HARD STOP — Cannot Proceed.
- An Unavailable Exposure Status in Step 3A is a hard stop.
- Any unsupported or unmapped Functionality Review issue in Step 2C remains a hard stop.
- Other warnings remain visible but may be consciously overridden.
- This review does not automatically expose devices.

v0.7.76 — Exposure ownership hard stops
- Exposure Status is red and displays “Hard Stop” when a device is already used by the legacy Echo Skill or AMA.
- Echo Skill: “Unavailable — Used by Echo Skill”.
- AMA: “Unavailable — Used by AMA”.
- Only a genuinely Available device receives a green Okay exposure status.
- The final review hard-stop reason identifies whether Echo Skill or AMA currently owns the exposure.

v0.7.77 — Primary Device Type hard stops
- Missing Primary Device Type: red Hard Stop; cannot proceed.
- Primary Device Type not yet supported for Alexa exposure: red Hard Stop; cannot proceed.
- The final decision explains the specific Primary Device Type failure.

v0.7.78 — Exposure Status owner indicators
- Echo Skill-owned device: red “Unavailable - used by Echo Skill” status.
- AMA-owned device: red “Unavailable - in use by AMA” status.
- Both statuses show a red Hard Stop in Step 3D and prevent the device from proceeding to new exposure.
- Only a genuinely Available device receives an Okay Exposure Status.

v0.7.79 — Complete Console package recovery
This release restores the complete application source and startup logic omitted from the defective v0.7.78 Red Exposure Status ZIP. It retains the v0.7.78 Exposure Status and Step 3D hard-stop changes.
Install index.html, console-version.js, and CHANGELOG.md. Preserve the existing console-config.js.

v0.7.80 — Exposure Status visual correction
- Step 3B uses red status pills for “Unavailable - used by Echo Skill” and “Unavailable - in use by AMA”.
- Step 3D Exposure Status uses a red “Hard Stop” pill when unavailable; the review-line renderer now respects hard-stop severity.
- Existing startup recovery and other review logic are retained.
Install index.html, console-version.js, and CHANGELOG.md. Preserve console-config.js.

v0.7.81 — Red Hard Stop button styling
- Makes the Hard Stop status a visible red rounded pill/button matching the shape of Okay and Warning.
- Applies the same red status styling to unavailable Echo Skill and AMA exposure status labels in Step 3B.
- This is a visual-only CSS correction. Preserve console-config.js.

v0.7.82 — Final Review decision correction
- 2C Functionality Review and 2D Preparation Readiness are warnings, not automatic hard stops.
- If either has warnings, but Primary Device Type is assigned/supported and Exposure Status is available, Final Review shows orange “Proceed — Ignore Warnings”.
- Red Hard Stop remains for missing/unsupported Primary Device Type or unavailable Exposure Status.
- Preserve console-config.js.
