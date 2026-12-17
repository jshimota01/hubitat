AMA Console v0.7.39 — Discovery Exclusions / Classifications Layout

Changes:
- Reorganizes Discovery & Classification into two clearly separated sections: Exclusions and Classifications.
- Exclusions contains Default Exclusions and Special Categories Exclusions sub-cards.
- Special Categories now use consistent exclusion semantics: checked = EXCLUDE; unchecked = eligible.
- Applies the same checked/excluded semantics to the parallel Stage 1A special-category controls.
- Preserves the existing internal include flags and browser-saved values by inverting only the UI mapping, avoiding a settings migration or change to filtering rules.
- Hubitat Capabilities is grouped under Classifications.
- Preserves the complete Hubitat inventory and existing capability selection behavior.

Previous release history:
# AMA Console v0.7.39 — Modes Switches Prefix Correction

## Package contents

- `index.html` — complete AMA Console website.
- `console-config.js` — private-LAN API configuration. Keep this file beside `index.html`.
- `README.md` — deployment notes, release summary, scope, and rollback.

## Deploy

1. Back up the current `index.html` and `console-config.js` in the Synology Web Station `myama` document root.
2. Extract this ZIP. It contains the three files listed above.
3. Copy `index.html` and `console-config.js` into the existing `myama` document root, replacing the previous versions. Keep both files together.
4. The supplied `console-config.js` preserves the previously packaged private-LAN API configuration. If your live file contains different working values, retain your live `console-config.js` rather than replacing it.
5. Hard-refresh the Console (Ctrl+F5).

## Changes in v0.7.39

- Corrects the Modes Switches identifier to match Hubitat device NAMES beginning with `Virtual Mode -` (case-insensitive). The prior `Mode -` prefix was incorrect.
- Leaves inclusion semantics unchanged: checked means INCLUDE; unchecked means EXCLUDE.
- Does not match `Alexa Mode - ...` or names where `Virtual Mode -` appears anywhere other than the beginning.

## Changes in v0.7.37

- Adds **Modes Switches** to Intelligence → Special Categories and the corresponding Discovery Stage 1A controls.
- Matches only Hubitat device names that begin with the exact prefix `Virtual Mode -` (case-insensitive). Names such as `Alexa Mode - Away` do not match.
- Checked means INCLUDE; unchecked means EXCLUDE, consistent with the other Special Categories.
- Defaults to included for existing installations and new installations. The setting is persisted with the existing Special Categories preferences and participates in the existing Intelligent Defaults reset behavior.
- Leaves Alexa-named device matching unchanged and preserves the complete Hubitat inventory.

## Changes in v0.7.36

- Adds individual automatic/default selection and bulk reset controls for Preparation Classification and Primary Device Type assignments. Bulk resets clear only per-device overrides; they do not modify Intelligence defaults.
- Adds Stage 1A and whole-Discovery reset controls to restore exclusions, Special Categories, and capability selection to the current Intelligent Defaults. The existing individual Discovery controls remain available.
- Corrects automatic classification precedence so motion, contact, presence, occupancy, smoke, leak, water, and vibration detectors classify as Detectors ahead of environmental measurement evidence. Temperature, humidity, illuminance, air quality, and pressure remain Environmental.
- Preserves the Discovery eligibility and capability-selection logic; this release adds reset behavior without changing the underlying pass/fail rules.

## Changes retained from v0.7.35

- Reworks Preparation into a walkthrough: Step 2A Classification, Step 2B Primary Device Type, Step 2C compatibility review, Step 2D readiness, followed by Preparation Inventory.
- Moves Preparation Inventory below the steps and adds the same rows-per-page, Previous/Next, and page-count controls used by Discovery.
- Adds separate searchable, paginated device tables for Classification (Step 2A) and Primary Device Type (Step 2B).
- Separates the two concepts: **Classification** is the broad functional reporting family; **Primary Device Type** is the specific device identity.
- Adds seven initial fixed classifications: Lighting, Climate, Security, Detectors, Power, Environmental, and Other.
- Adds Intelligence → Preparation Requirements → Classification Defaults, with simple driver-level defaults and manual overrides.
- Allows per-device Classification and Primary Device Type overrides in their respective steps, independently.
- Adds clickable column sorting to both assignment tables and the final Preparation Inventory, with ascending/descending indicators matching Discovery Inventory.
- Keeps Discovery candidate selection and its existing filtering behavior unchanged.

## Classification definitions

- **Lighting:** lights, bulbs, dimmers, and lighting controllers.
- **Climate:** thermostats, heating, cooling, and HVAC devices.
- **Security:** locks, alarms, sirens, and security systems.
- **Detectors:** motion, contact, presence, occupancy, smoke, CO, leak, vibration, and similar event detectors.
- **Power:** switches, outlets, relays, and power controllers.
- **Environmental:** temperature, humidity, air quality, pressure, illuminance, and similar environmental measurements.
- **Other:** fallback for devices that do not reasonably fit another family.

A device's Classification is independent of its Primary Device Type. For example, a motion sensor is classified as Detectors even when used in a security routine.

## Scope and limitations

- Console-only update. It does not modify the Hubitat Parent app, AMA NAS service, Alexa integration, or Hubitat device records.
- Driver-level Classification Defaults and per-device overrides are saved in this browser's local storage. They are not yet persisted to the AMA NAS service or written to InfluxDB. InfluxDB reporting is a future use of the Classification field.
- Primary Device Type suggestions continue to use AMA's existing inference from driver, capabilities, and device-name evidence; individual overrides are saved in this browser.
- Preparation readiness and compatibility decisions are still workflow scaffolding; this release does not implement full per-device compatibility evaluation or readiness persistence.

## Rollback

Restore the backed-up `index.html` and `console-config.js`.


## Notes and behavior

- Preparation Classification and Primary Device Type remain independent. Each table has its own bulk reset; choosing the Automatic option in an individual row clears only that field for that device.
- Resetting Discovery restores Echo/Tile exclusions, Special Categories inheritance, and all currently reported Hubitat capabilities. It does not erase or replace the configured Intelligence Classification Defaults.
- All browser-side assignment and Discovery selections remain stored in this browser, consistent with the existing Console behavior.
