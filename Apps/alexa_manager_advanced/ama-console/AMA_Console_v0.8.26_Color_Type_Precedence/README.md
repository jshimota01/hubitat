AMA Console v0.8.26

Deploy index.html to the existing AMA Console web directory. The Console version is defined only by AMA_CONSOLE_VERSION in index.html. No separate console-version.js is used.

Coordinated release set: NAS v0.9.31, Hubitat Parent v0.7.41, AMA Console v0.8.26.

## v0.8.26 classification correction

Automatic Primary Device Type inference prioritizes Hubitat `ColorControl` over `ColorTemperature` and CT/CCT/tunable-white hints. Devices reporting both classify as `Light - RGBW / Color`; CT-only devices remain `Light - Color Temperature (CT)`. Manual per-device assignments remain authoritative.
