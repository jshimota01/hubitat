Echos Speak NAS Server v1.4.2

This package contains the complete NAS application source and deployment files.

New in v1.4.2:
- Live feature-state requests return an immediate acknowledgement.
- Amazon feature reads complete in the background.
- Hubitat retrieves the completed result once, after 45 seconds; there is no repeating poll and no timeout increase.
- Full capability bootstrap uses the same asynchronous completion flow.
- /diagnostics reports sensor-association cache coverage and live-state query health.
- Sensor results are reported as COMPLETE, PARTIAL, or FAILED rather than treating an empty sensor response as success.

Deploy by extracting the package over the existing Echos Speak project while retaining the existing persistent data directory. The docker-compose.yml mounts ./data into /app/data. Do not replace the existing session file with an empty file.

After extraction, use the existing Docker Compose rebuild/recreate procedure and verify startup reports version 1.4.2.


Runtime modernization: Node.js 26.13.1 Alpine, Express 5.3.0. Alexa dependencies remain at alexa-cookie2 5.0.6 and alexa-remote2 8.1.1. The /api/command handler now safely handles an absent JSON body.
