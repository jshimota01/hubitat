# AMA Console v0.7.23 — Primary Device Type Discovery

## Included files
- `index.html` — Console v0.7.23
- `console-config.js` — preserved existing Console configuration
- `README.md` — deployment and change notes

## Changes in v0.7.23
- Discovery category filters now use the Intelligence **Primary Device Type Assignment** (`primaryDeviceType`) rather than independently matching raw capabilities.
- A device assigned or inferred as a Light category will not also appear in Switches merely because it declares the Hubitat Switch capability.
- Switches now includes only Primary Device Types `Switch` and `Switch - Relay`.
- Lights and Dimmers are distinct primary-type filters; `Light - Dimmable`, `Light - RGBW / Color`, and `Light - Color Temperature (CT)` appear in Lights.
- `SwitchLevel` with a switch/light/bulb declaration defaults to `Light - Dimmable`, per the current AMA policy that dimmable switches are lighting unless their driver has an explicit assignment.
- Driver-specific classifications are evaluated before broad capability fallbacks. The driver assignment in Intelligence remains editable and saved in this browser.
- Capability evidence remains available for inspection and is not discarded; it is simply no longer used to place a device into multiple Discovery type lists.

## Audit notes
- Manual driver assignments take precedence over automatic classification.
- Automatic driver-name heuristics are provisional and should be audited against the household's actual driver list. In particular, driver names containing `Reading` or `Torche` currently default to `Other` so they do not leak into Switches; assign a more specific type in Intelligence if appropriate.
- The automatic fallback uses Hubitat capability names as evidence only after driver-family checks.
- This is a Console-side change. It does not modify the AMA NAS service, Hubitat Parent app, device records, or Amazon endpoints.

## Deployment
1. Back up the current `index.html` and `console-config.js` in the Synology Web Station `myama` document root.
2. Extract this ZIP. The three files are at the ZIP root.
3. Replace `index.html` with the included file. Preserve the live `console-config.js` if it contains configuration newer than the included copy; otherwise use the included unchanged copy.
4. Hard-refresh the Console in the browser.

No NAS service rebuild or Hubitat app update is required.
