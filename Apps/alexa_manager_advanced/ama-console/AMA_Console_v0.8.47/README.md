# AMA Console v0.8.47 — User-managed Discovery prefix exclusions

## Package contents
- `index.html` — complete AMA Console website.
- `README.md` — deployment instructions.
- `CHANGELOG.md` — release history.

## Deploy
1. Back up the current live Console `index.html`.
2. Extract this ZIP; files are at the archive root.
3. Replace the live `index.html`.
4. Hard-refresh the Console (Ctrl+F5).
5. Open Intelligence → Discovery & Classification → Exclusions.

## v0.8.47 changes
- Replaces fixed default exclusion toggles with an editable prefix/description table.
- Starter rules: `Mode - ` and `Alexa - `, both enabled.
- Add, enable/disable, and delete prefix rules. Rules persist in AMA NAS Console settings.
- Case-insensitive prefix matching at the beginning of the Hubitat device name. Intentional trailing spaces are retained.
- Tiles remains a separate Special Categories exclusion and continues matching device name or driver.
- Group, Virtual, and Other / Unclassified remain in Special Categories.
- Modes Switches and Alexa-Named Devices are removed from Special Categories and handled by the prefix rules.
- Existing saved device decisions and exposure state are preserved.

Console-only release. NAS Service and Hubitat Parent are unchanged.

## Rollback
Restore the backed-up `index.html`.
