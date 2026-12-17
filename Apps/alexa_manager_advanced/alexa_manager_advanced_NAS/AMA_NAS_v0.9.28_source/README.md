# AMA NAS Service v0.9.28

## SwitchLevel / Alexa brightness support
- Adds Alexa.BrightnessController discovery and state reporting.
- Supports SetBrightness and AdjustBrightness, delegated through the Hubitat Parent callback to the device's native `setLevel()` command.
- Preserves instant transitions when no duration is supplied or the duration is zero; positive Alexa transition durations are translated to Hubitat's rate argument.
- Forwards Hubitat `level` events as normalized 0–100 brightness state and sends Alexa ChangeReport when Event Gateway authorization is available.

## Deployment
1. Back up the current AMA NAS source tree and live `data/` directory.
2. Replace the source using `AMA_NAS_v0.9.28_source.zip`; preserve `.env` and `data/` exactly.
3. Run `npm run check` and `npm test`.
4. Rebuild and restart with `docker compose up -d --build`.
5. Confirm `/api/health` reports `0.9.28`.
6. Deploy Hubitat Parent v0.7.39 and Console v0.8.20 using their separate packages.
7. In the Console, confirm the Office Ceiling Light Dimmer (Hubitat ID 39) has both Switch and SwitchLevel selected for exposure.

No live NAS configuration, credentials, Amazon session, event grant, or inventory data is included in this source package.
