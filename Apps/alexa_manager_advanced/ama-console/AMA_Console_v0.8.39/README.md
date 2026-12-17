# AMA Console v0.8.39 — Amazon-to-Hubitat name reconciliation

## Package contents
- `index.html` — complete AMA Console website.
- `README.md` — deployment instructions.
- `CHANGELOG.md` — complete release history.

## Deploy
1. Back up the current AMA Console `index.html` in the Synology Web Station `myama` document root.
2. Extract this ZIP. The three files are located directly at the ZIP root; there is no enclosing folder.
3. Replace the live `index.html` with the included file. Preserve the existing live configuration file unchanged.
4. Hard-refresh the Console (Ctrl+F5).
5. Open Inventory → Amazon. Confirm the **Name Comparison to Hubitat** column shows the comparison result for AMA-origin devices.

## Name comparison behavior
- Amazon AMA-origin records are matched by the AMA endpoint ID suffix in Amazon's `applianceId` (for example, `hubitat-588`).
- The endpoint's `hubitatDeviceId` is then matched to the direct Hubitat inventory.
- Amazon's observed name is compared with the Hubitat device label, falling back to the Hubitat device name.
- Results are `Matches`, `Different — Hubitat: [name]`, `Unmatched`, or `Name unavailable`. Amazon devices not originating from AMA show `Not an AMA device`.
- This is read-only. It does not create relationship records, rename devices, change endpoint state, or affect Alexa exposure.

## Scope
Console-only release. No NAS Service, Hubitat Parent, drivers, device records, relationship records, or exposure records changed.

## Rollback
Restore the backed-up `index.html`.
