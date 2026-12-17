# Changelog

## v0.8.26 — 2026-12-10
- Corrects automatic Primary Device Type precedence for color-capable lights.
- Hubitat `ColorControl` now takes precedence over `ColorTemperature` and CT/CCT/tunable-white driver or name hints.
- Devices with both capabilities classify as `Light - RGBW / Color`; `ColorTemperature`-only devices remain `Light - Color Temperature (CT)`.
- Preserves manually selected per-device Primary Device Type overrides and all per-device Alexa function selections.

# AMA Console Changelog

## v0.8.25 — ColorControl implementation
- Adds Alexa ColorController as an implemented capability in the capability relationship matrix.
- Documents numeric Alexa HSB to Hubitat hue/saturation/level mapping; driver-specific color names remain owned by Hubitat drivers.
- Promotes ColorTemperature to LIVE VALIDATED based on Office Test Lamp (Hubitat ID 642) app and voice testing.
- ColorControl remains pending live validation on Living Room Right Ambiance Lamp (Hubitat ID 72).

## v0.8.24 — ColorTemperature
- Adds ColorTemperature capability review and implementation readiness.
