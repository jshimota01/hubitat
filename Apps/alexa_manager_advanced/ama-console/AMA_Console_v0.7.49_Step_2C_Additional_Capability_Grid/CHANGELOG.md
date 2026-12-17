# AMA Console Changelog

## v0.7.49 — 2026-11-27 — Step 2C additional-capability grid layout
- Keeps the three primary review sections together across the top of each device record: Hubitat identity, Primary Device Type & human review, and Primary Alexa compatibility.
- Moves Other Hubitat Capabilities & Alexa Compatibility into a separate full-width section directly below the primary row.
- Displays additional capability cards in a responsive three-column grid, wrapping to two columns and then one on narrower screens.
- Preserves each capability's existing Alexa equivalent, support status, and explanatory note; preserves the existing human Reviewed control and NAS-backed settings behavior.
- No capability mapping, support logic, readiness calculation, API behavior, or exposure workflow changed.

## v0.7.48 — 2026-11-26 — Contact Sensor completion status from live NAS authorization
- Contact Sensor support now changes to SUPPORTED only when the NAS reports Event Gateway credentials configured and a customer authorization grant stored.
- When the status is not ready, Step 2C explains the exact missing setup item: NAS Event Messaging credentials, NAS Event Gateway status availability, or Alexa's customer grant.
- Step 2D uses the same live Contact Sensor support state; a Primary Contact Sensor is blocked until proactive Alexa event delivery is authorized.
- The Intelligence capability catalog reports the same live state and explanation.
- Includes the current readable `console-config.js` unchanged at the ZIP root.

## v0.7.47 — 2026-11-27 — Automatic capability status; human Reviewed only
- Removes PASS/FAIL rows and buttons from capability assessments.
- Keeps Primary Device Type Reviewed as the only human input in Step 2C.
- Step 2D calculates readiness from automatic support status, Reviewed, and additional capability limitations.

## v0.7.46 — 2026-11-27 — Shared Discovery settings synchronization
- Makes Intelligence-card Discovery Requirements the canonical settings for Stage 1A.
- Synchronizes the two views from NAS-loaded operational settings.

## v0.7.45 — 2026-11-27 — Complete Console configuration package
- Restores `console-config.js` to the full standalone Console package.
- Keeps the connection configuration readable and together with `index.html`.

## v0.7.44 — 2026-11-27 — Complete capability support status
- Uses SUPPORTED only for complete functionality and NOT YET FULLY SUPPORTED for incomplete functions.
- Blocks devices in Step 2D when their Primary Alexa function is incomplete.

## v0.7.43 — 2026-11-27 — Plain-language Preparation readiness
- Clarifies Stage 2 Preparation versus Stage 3 Exposure.

## v0.7.42 — 2026-11-26 — Primary and additional capability review
- Shows device identity, Primary Device Type function assessment, secondary Hubitat capabilities, and Reviewed confirmation.
- Persists human review through the NAS settings API.
