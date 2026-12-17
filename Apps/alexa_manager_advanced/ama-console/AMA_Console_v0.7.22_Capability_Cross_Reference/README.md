# AMA Console v0.7.22 — Supported Device Capability Cross-Reference

## Package contents

- `index.html` — complete AMA Console website.
- `console-config.js` — existing private-LAN API configuration. Keep beside `index.html` and preserve the currently working values.
- `README.md` — deployment notes.

## Deploy

1. Back up the current `index.html` and `console-config.js` in the Synology Web Station `myama` document root.
2. Extract this ZIP.
3. Replace `index.html` and `console-config.js` in the existing document root. The supplied `console-config.js` is byte-preserved from the previous package; if the live file has different working values, retain the live copy.
4. Hard-refresh the Console (Ctrl+F5).
5. Open Intelligence → Preparation Requirements. After live Hubitat inventory loads, the Supported Device Capabilities table will show the household counts for each reported Hubitat capability.

## Changes in v0.7.22

- Replaces the placeholder Supported Device Capabilities tile with a three-way cross-reference: Hubitat capability evidence, Amazon Alexa interface, and AMA implementation status.
- Adds dynamic counts from the current Stage 1 working inventory. Counts are device counts, not summed capability declarations; devices with overlapping capabilities are counted once per row.
- Explicitly distinguishes Hubitat `Bulb`, `Light`, and `Switch`. All three provide on/off behavior; `Bulb` is the explicit bulb identity marker, `Light` is a light marker, and `Switch` alone indicates generic on/off support. Overlap is expected.
- Does not infer bulb identity from `SwitchLevel`. Dimming, color, and color-temperature are separate functions.
- Adds initial mappings for brightness, color, color temperature, thermostat, temperature, motion, contact, lock, humidity, shades, fans, and button events.
- Keeps Readiness and Conflict Resolution as separate Preparation Requirements cards.

## Important interpretation

The catalog is an initial household capability map, not a claim that every mapped Hubitat driver has been functionally tested. The live counts are based on capability declarations reported in the current inventory. The table's AMA status describes server implementation maturity. A per-device PASS must later verify the device's actual attributes and commands, the selected Alexa interface, and the complete AMA directive and state-report behavior.

The current confirmed AMA control baseline is `Alexa.PowerController` on/off (TurnOn, TurnOff, and power state reporting). The additional interfaces are marked not implemented. This Console-only update does not modify the NAS service, Hubitat Parent, device drivers, inventory records, or exposure behavior.

## Rollback

Restore the backed-up `index.html` and `console-config.js`.
