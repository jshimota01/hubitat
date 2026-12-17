# AMA Console Changelog

## v0.7.41 — 2026-11-26 — Step 2C Functionality & Compatibility Review
- Replaces the Step 2C explanatory placeholder with a live per-device table sourced from the exact Step 2B candidate set.
- Displays the existing Classification and Primary Device Type assignments for each device.
- Cross-references Hubitat-declared capabilities to known Alexa interfaces and NAS adapter maturity.
- Checks Hubitat supported attribute and command declarations for implemented functions (Switch, Contact, Motion, Temperature, Humidity).
- Reports SwitchLevel, ColorControl, ColorTemperature, Thermostat, Lock, WindowCovering, FanControl, Button, Illuminance, and other unmapped functions as not implemented or requiring review, rather than implying support.
- Preserves multi-capability devices by evaluating each function independently.
- Adds search and pagination; no new API route or persistent data migration is required.
- No endpoint exposure or device control is performed by Step 2C.

## v0.7.40 — 2026-11-26 — NAS-persisted Console configuration and refactor iteration 1
- Baseline Console package used for this incremental Step 2C implementation.
