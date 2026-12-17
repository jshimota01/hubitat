# AMA Console v0.8.24 — Color Temperature capability

This Console release coordinates with NAS v0.9.30 and Hubitat Parent v0.7.40.

## Changes
- Adds the Alexa ColorTemperatureController adapter to the capability review and makes the function eligible for controlled live validation on Office Test Lamp (Hubitat ID 642).
- Keeps the Color Temperature implementation milestone separate from end-to-end live validation.
- Records SwitchLevel / Brightness as LIVE VALIDATED after the successful Office Ceiling Light Dimmer (Hubitat ID 39) test.
- Ensures a Color Temperature primary light type retains its Switch / PowerController function.

## Deployment
1. Back up the current `web/myama/index.html`.
2. Replace `index.html` with this package's file.
3. Deploy NAS v0.9.30 and install Hubitat Parent v0.7.40 as coordinated release components.
4. Hard-refresh the browser.

Version source remains exclusively in `index.html` as `AMA_CONSOLE_VERSION = '0.8.24'`. No separate console-version.js file is used.
