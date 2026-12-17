AMA Console v0.7.5

Deploy index.html and console-config.js together to /volume1/web/myama.
Preserve the supplied console-config.js values.

New in v0.7.5:
- Settings now includes a Timestamp format dropdown. Options: US date/time, US long date/time, US 24-hour, date-only, and time-only.
- Timestamp preference is saved in this browser and applied throughout the Console.
- Health shows the InfluxDB token and documents its source: /volume1/docker/alexa-manager-advanced/.env, INFLUX_TOKEN. The application reads it in src/config.js via process.env.INFLUX_TOKEN.
- Health includes a deliberate Test InfluxDB write action using POST /api/v1/telemetry/test. It does not run on every page refresh.
- Alexa callback evidence is displayed when supplied by NAS v0.8.1 or later.

Security note: This is intentionally an exposed development console per owner instruction. The API key and Influx token are visible to anyone who can load the local page or inspect browser source/config. Before adding security or allowing access beyond the trusted LAN, move secrets out of browser-delivered files, rotate credentials, and restrict access.

No NAS service, container, .env file, Hubitat app, Amazon session, or Echos Speak resource is modified by deploying this Console package.
