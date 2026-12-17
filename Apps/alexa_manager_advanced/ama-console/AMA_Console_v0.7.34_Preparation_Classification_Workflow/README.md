# AMA Console v0.7.34 — Preparation Classification Workflow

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

## Changes in v0.7.34

- Reworks Preparation into a walkthrough: Step 2A assignments, Step 2B compatibility review, Step 2C readiness, followed by Preparation Inventory.
- Moves Preparation Inventory below the steps and adds the same rows-per-page, Previous/Next, and page-count controls used by Discovery.
- Adds a paginated, searchable Step 2A device assignment table.
- Separates the two concepts: **Classification** is the broad functional reporting family; **Primary Device Type** is the specific device identity.
- Adds seven initial fixed classifications: Lighting, Climate, Security, Detectors, Power, Environmental, and Other.
- Adds Intelligence → Preparation Requirements → Classification Defaults, with simple driver-level defaults and manual overrides.
- Allows per-device Classification and Primary Device Type overrides in Step 2A.
- Removes the Step 2A navigation that incorrectly sent users to the Control Center.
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
