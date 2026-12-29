# AMA Console v0.8.60 — Runtime and dependency visibility

## Deploy
1. Back up the live Console `index.html`.
2. Extract this ZIP and replace the live `index.html` with the included file.
3. Hard-refresh the Console (Ctrl+F5).
4. Open Device Management → Preparation and test the left navigator search in Step 2C.

## Changes
- Added a Preparation waterfall to the left navigator: incoming Discovery survivors, devices classified as Other/unclassifiable, devices without an inferred or saved Primary Device Type, primary assignments not human-reviewed, and devices ready to pass to Identity.
- Preparation's headline count remains the number that has actually passed Preparation and is ready to advance; the waterfall explains why the incoming population has not yet advanced.
- Restricted Device Management search in Preparation subsections, including Step 2C, to Device Label and Device Name only. Matching is case-insensitive and partial.
- Removed driver, capability, classification, Alexa-function, and explanatory-text matching from Step 2C search.
- Updated search guidance and placeholders to state the exact Label/Name-only behavior.
- No changes to Discovery filtering, capability mapping, NAS Service, or Hubitat Parent.

## Validation
Source-level JavaScript syntax and ZIP integrity checks are required before deployment. Live behavior must be verified in the user's Hubitat/NAS environment.

Current release: v0.8.60.


## v0.8.57 — Platform Readiness
Platform Readiness is the upstream inventory gate between Hubitat Inventory and Discovery.
Its two Intelligence controls are independently configurable and NAS-persisted:
- Apply AMA-Managed Filter
- Apply Already in Alexa Filter

The stage reports raw match counts, overlap, unique exclusions, and the resulting
inventory entering Discovery. Discovery then applies its own Label/Name, Device Type,
and capability filters. The full Hubitat source inventory remains unchanged.


## v0.8.59 — Device-Specific Feature Profiles
- Adds a collapsed-by-default Intelligence card under Platform Readiness for reusable RangeController feature profiles and per-device feature instances.
- Stores profile definitions and assignments in the existing NAS-persisted Console settings document using `amaConsole.deviceFeatureProfiles.v1`; save operations use the established PATCH plus fresh GET read-back verification.
- Supports independent per-device minimum/maximum overrides and instance-name overrides, allowing devices using the same profile to expose different ranges and allowing multiple instances per device.
- Captures RangeController precision, optional unit of measure, retrievable/proactively-reported property policy, and read-only versus controllable intent.
- This is configuration management only. It does not implement a NAS capability adapter, change Hubitat drivers, alter discovery/exposure, or connect devices to Alexa.
- Console-only update; no NAS Service or Hubitat Parent changes.

## Validation notes
- Feature configuration is saved through the existing `/v1/console/settings` endpoint.
- Live NAS persistence and Amazon discovery behavior must be verified in the user's environment before any profile is treated as operational.
