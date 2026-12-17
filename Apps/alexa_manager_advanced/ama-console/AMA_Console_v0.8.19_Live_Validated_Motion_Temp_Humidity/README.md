# AMA Console v0.8.19

Corrective release based on v0.8.18.

## Validation status updates
- Motion (`Alexa.MotionSensor`) is now LIVE VALIDATED based on Guest Bedroom Motion/Lux (Hubitat ID 581). The user confirmed Alexa displayed motion detected and inactive in real time in step with Hubitat, and the motion event triggered a Hubitat light automation. This validates proactive Alexa state-change delivery as well as the live sensor path.
- TemperatureMeasurement and RelativeHumidityMeasurement remain LIVE VALIDATED based on Guest Bedroom Third Reality Temp/Humidity Sensor (Hubitat ID 636), with accurate readings confirmed to update in real time.

## Install
Replace the existing Console `index.html` and `console-version.js` with these package files. Preserve the existing `console-config.js` and all NAS live data. Hard-refresh the browser after deployment.

## Scope
Console-only capability status correction. No NAS service or Hubitat Parent update is required.
