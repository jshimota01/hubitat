# AMA Console v0.8.22 — Reconciled Deployment

This package updates the active Console page. The Console version is declared only in `index.html` as `AMA_CONSOLE_VERSION = '0.8.22'`.

## Change
Step 4A Approval now displays the supported Alexa functions for each device as explicit checkboxes. All supported functions are selected by default. You can remove a function from the exposure or restore it by checking it again. Selections are saved to AMA NAS. Step 4B shows the selected functions before exposure.

For Office Ceiling Light Dimmer, the expected selections are:
- Switch → Alexa.PowerController
- Switch Level / Dimming → Alexa.BrightnessController

After exposure, the result diagnostics show both the normalized capabilities requested and the exact Alexa interfaces included in AddOrUpdateReport.

## Deploy
1. Back up the current `web/myama` directory.
2. Replace `index.html` with this package's `index.html`.
3. Keep `CHANGELOG.md` and `README.md` if you want the server documentation current.
4. `check.js` and `console-config.js` are not loaded by this self-contained `index.html`; they may be removed after retaining your backup.
5. Hard-refresh the browser (Ctrl+F5).

This is coordinated with NAS v0.9.29. Hubitat Parent remains v0.7.39.
