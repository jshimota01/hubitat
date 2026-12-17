AMA Console v0.7.8

Deploy index.html and console-config.js together to /volume1/web/myama.
Preserve the supplied console-config.js values exactly.

Changes in v0.7.6:
- Health adds individual tests for Hubitat → AMA NAS, AMA NAS service, Alexa callback evidence, and AMA NAS → InfluxDB.
- Adds Test All to run the four checks sequentially and report the results.
- The InfluxDB test uses POST /api/v1/telemetry/test. A successful write updates NAS Influx status and the refreshed Health display; a failed write remains visible as an error.
- Hubitat test retrieves a fresh Parent snapshot through the existing NAS snapshot route.
- NAS test calls the existing /health endpoint.
- Amazon-initiated Alexa callback cannot be forced by the Console. Its button explicitly verifies recorded successful callback evidence; Test All includes this verification and does not misrepresent it as an outbound probe.

No NAS service, container, .env file, Hubitat app, Amazon session, or Echos Speak resource is modified by this Console package.


Changes in v0.7.7 (presentation correction):
- Operational Status label changed to “Core connection status”.
- Core Connections button now displays “4 of 4 Healthy” (title case).
- Modules button now displays “4 of 4 Installed” (title case) and uses the green success styling when all four modules are installed.
- No data, API, test, or connection logic changed in this correction.


Changes in v0.7.8 (version and package correction):
- Corrected the internal browser title and visible footer version to v0.7.8.
- Preserved the approved Operational Status wording and title-case summary values: “Core connection status”, “4 of 4 Healthy”, and “4 of 4 Installed”.
- Packaged index.html, console-config.js, and README.txt at the ZIP root; no extra subfolder.
- No additional functional changes beyond the v0.7.6 Health tests and v0.7.7 presentation correction.
