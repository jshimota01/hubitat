# AMA Console v0.8.21

## Identity naming normalization
- Automatically recommended Alexa names replace `/` with the word `and`.
- Straight apostrophes (`'`) are removed from automatically recommended names.
- Normalization applies only to the generated recommendation sourced from the Hubitat Label/Name.
- Original Hubitat device names and labels are never modified.
- Manually saved Alexa names and existing Alexa endpoint names are preserved.

## Included baseline
- Retains the v0.8.20 SwitchLevel / Alexa BrightnessController review and dimmable-light classification.

## Install
Back up and replace the existing Console `index.html` with the file in this package. Preserve the existing `console-config.js` and all NAS live data. Hard-refresh the browser after deployment.
