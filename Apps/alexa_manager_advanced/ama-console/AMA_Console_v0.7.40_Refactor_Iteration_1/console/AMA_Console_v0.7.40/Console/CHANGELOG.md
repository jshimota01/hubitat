# AMA Console Changelog

## v0.7.40 — 2026-11-26 — NAS-persisted operational configuration and capability foundation

- Moves shared operational Discovery, Classification, Preparation assignment, and stage-completion decisions to the AMA NAS settings API and `data/console-settings.json`.
- Migrates supported existing browser-local operational settings on first load; display mode, time format, disclosure state, and presentation-only filters remain browser-local.
- Retains the v0.7.39 Discovery Exclusions / Classifications layout and checked-means-exclude semantics for Special Categories.
- Updates the Preparation capability catalog to show Switch as implemented and Contact, Motion, Temperature, and Humidity as retrievable foundations, not fully supported proactive sensors.
- Keeps the existing private-LAN `console-config.js` in the package in readable form.

## v0.7.39 — 2026-11-26 — Discovery Exclusions / Classifications layout

- Separates Discovery & Classification into two sections: Exclusions and Classifications.
- Exclusions contains Default Exclusions and Special Categories Exclusions.
- Special Category checkboxes use consistent exclusion semantics: checked means EXCLUDE; unchecked means eligible.
- Hubitat Capabilities remains under Classifications as factual, read-only source data.
- Preserves the complete Hubitat inventory and does not delete excluded devices.

## v0.7.38 — 2026-11-26 — Modes Switches prefix correction

- Matches Hubitat device names that begin with `Virtual Mode -`, case-insensitive.
- Does not match `Alexa Mode - ...` or a name with that phrase elsewhere in the text.
- Preserves the existing category selection and Alexa-named group behavior.

## v0.7.37 — 2026-11-26 — Modes Switches category

- Adds Modes Switches to Intelligence Special Categories and matching Discovery Stage 1A controls.
- Uses the explicit `Virtual Mode -` name prefix as the intended device signature.
- Preserves the complete Hubitat inventory and existing discovery filtering model.

## v0.7.36 — 2026-11-25 — Preparation defaults and Discovery reset controls

- Adds individual automatic/default and bulk reset controls for Preparation Classification and Primary Device Type assignments.
- Adds Stage 1A and whole-Discovery reset controls for exclusions, Special Categories, and capability selection.
- Corrects automatic classification precedence so event detectors classify as Detectors ahead of environmental measurement evidence.
- Preserves existing Discovery eligibility and capability-selection behavior.

## v0.7.35 — 2026-11-25 — Preparation walkthrough

- Structures Preparation into Classification, Primary Device Type, Capability & Compatibility Review, and Preparation Readiness.
- Moves Preparation Inventory below the steps and adds search, pagination, and sorting controls.
- Separates broad functional Classification from the specific Primary Device Type.
- Adds driver-level Classification Defaults and per-device overrides.

## v0.7.34 and earlier — Preparation and Discovery foundations

- Preserves the earlier two-pass Discovery work, complete Hubitat source inventory, Stage 1 exclusions/capability selection, Special Categories, and the separation between Hubitat capabilities and AMA functional classification.
- Maintains separate Hubitat Device Name, Hubitat Label, and Alexa Device Name fields.
- Maintains non-destructive discovery: excluded devices remain in the complete source inventory.
