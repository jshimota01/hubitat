# AMA Console v0.8.64 — Capability scope filtering and count placement

## Deploy
1. Back up the live Console `index.html`.
2. Extract this ZIP and replace the live `index.html` with the included file.
3. Hard-refresh the Console (Ctrl+F5).
4. Open Device Management → Preparation and test the left navigator search in Step 2C.

## Changes
- Rebuilt the Intelligence → Supported Device Capabilities table as a compact implementation roadmap.
- Columns: Scope, Hubitat Capability, Dev Cnt, Alexa Interface, Assessment, and AMA Yes/No. Dev Cnt is immediately adjacent to Hubitat Capability.
- Expand Details on any row to see capability purpose, adapter evidence, assessment notes, and example drivers.
- Candidate Alexa relationships are explicitly distinguished from approved mappings and do not imply implementation.
- Added/updated AirQuality, FanControl, WindowShade, WindowBlind, Battery, PresenceSensor, PressureMeasurement, UltravioletIndex, Bulb, Light, and ChangeLevel assessments.
- Existing implementation milestone values are retained for approved mappings. Identity-only and unmapped rows do not show misleading Yes/No controls.
- No NAS Service or Hubitat Parent changes.

## Validation
Source-level JavaScript syntax and ZIP integrity checks are required before deployment. Live behavior must be verified in the user's Hubitat/NAS environment.

Current release: v0.8.64.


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

## Inventory refresh controls

Control Center → System Maintenance now provides the three source refresh actions: Refresh Hubitat Inventory, Refresh Amazon Data, and Reload AMA Inventory. Existing controls remain available on their Inventory tabs. Each maintenance action reports progress, result, and completion time.

## Capability scope filters (v0.8.63)

The Supported Device Capabilities matrix includes a Scope column with ALEXA, HUB ONLY, and REVIEW classifications. Hubitat-only structural, command-helper, and identity-marker capabilities are hidden by default and can be shown with the independent Show Hubitat-only capabilities filter. The existing Hide capabilities without an Alexa interface filter remains independent; candidate Alexa mappings remain visible when it is enabled. Unresolved capabilities remain REVIEW and are not automatically hidden.
