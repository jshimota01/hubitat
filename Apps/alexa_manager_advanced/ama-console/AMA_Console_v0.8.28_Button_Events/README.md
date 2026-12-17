AMA Console v0.8.28

Deploy index.html to the existing AMA Console web directory. The Console version is defined only by AMA_CONSOLE_VERSION in index.html. No separate console-version.js is used.

Coordinated release set: NAS v0.9.31, Hubitat Parent v0.7.41, AMA Console v0.8.28 (Console-only assessment update).

## v0.8.26 classification correction

Automatic Primary Device Type inference prioritizes Hubitat `ColorControl` over `ColorTemperature` and CT/CCT/tunable-white hints. Devices reporting both classify as `Light - RGBW / Color`; CT-only devices remain `Light - Color Temperature (CT)`. Manual per-device assignments remain authoritative.


## v0.8.28 live validation updates

The Platform Capability & Implementation Matrix now marks Switch (Alexa.PowerController), ContactSensor (Alexa.ContactSensor), and ColorControl (Alexa.ColorController) as LIVE VALIDATED. The assessment notes record the specific live tests and two-way Alexa/Hubitat behavior. No NAS or Hubitat Parent changes are included.
