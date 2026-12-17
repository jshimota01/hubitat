# AMA Console v0.8.17

Corrective release based on v0.8.16.

## Fix
- Corrects multi-capability exposure selection. Additional Alexa functions are now included when their NAS adapter is registered, their implementation milestone is complete, and the function is eligible for controlled live validation.
- This allows a Hubitat Temperature/Humidity device to expose both `Alexa.TemperatureSensor` and `Alexa.HumiditySensor` even when Humidity Sensor is the selected Primary Device Type.
- Preparation now describes eligible secondary functions as pending live validation instead of saying they cannot be offered.

## Install
Replace the existing Console `index.html` and `console-version.js` with these package files. Preserve the existing `console-config.js` and all NAS live data. Hard-refresh the browser after deployment.

## Important
This Console correction does not retroactively modify already registered endpoints. Re-submit/update the Guest Bedroom Temp/Humidity endpoint after deploying this version, then verify Alexa discovery and ReportState for both temperature and humidity.
