AMA Console v0.8.33 — Device-name lighting classification

Package contents
- index.html — complete AMA Console website.
- README.md — deployment notes.
- CHANGELOG.md — release history.

Deploy
1. Back up the current AMA Console index.html in the Synology Web Station myama document root.
2. Extract this ZIP.
3. Replace index.html with the included index.html. No console-config.js is included in this release; preserve the existing live configuration file unchanged.
4. Hard-refresh the Console (Ctrl+F5).
5. Open Device Management → Preparation → Step 2B — Primary Device Type and confirm the automatic suggestions.

Changes in v0.8.33
- Adds per-device-name lighting-purpose recognition for Overhead, Chandelier, Sconce, Ceiling Light, Vanity Light, Bulb, Light, and Lamp.
- Applies name evidence after explicit driver-family and color-function checks, so specialized device identities retain precedence.
- Keeps control functions capability-gated: SwitchLevel/level control is required for dimming; ColorControl is required for RGB; ColorTemperature is required for CT.
- A generic on/off switch with a recognized lighting name is classified as Light, not Light - Dimmable.
- Does not apply a global KS200 driver override; classification is evaluated per device using its own name/label and capabilities.

Expected examples
- “Garage Overhead Light Switch” with Switch only → Light.
- “Guest Bathroom Overhead Switch” with Switch only → Light.
- A named overhead device with SwitchLevel → Light - Dimmable.
- A device with ColorControl → Light - RGBW / Color.
- A device with ColorTemperature only → Light - Color Temperature (CT).
- An ordinary unnamed KS200 switch → Switch.

Scope
- Console-only change. NAS Service, Hubitat Parent, drivers, persisted device assignments, and exposure records are not modified.
- Existing explicit per-device Primary Device Type assignments remain authoritative.

Rollback
Restore the backed-up index.html. Keep the existing console configuration unchanged.
