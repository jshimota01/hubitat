AMA Console v0.7.1 — NAS-local service connection

Based on the uploaded AMA Console v0.7.0 release. This is an incremental update; existing navigation, inventory workflows, policies, and device lifecycle UI are retained.

Changes in v0.7.1
- Corrected the Managed / exposed counter to count devices with meaningful AMA preparation records or Amazon exposure observations. Final approved-and-verified exposure remains a distinct lifecycle status.
- Updated the document title and visible footer version to v0.7.1.
- Reworked Control Center → Health into a connection register. InfluxDB is included with core connections; the separate Supporting services group is removed. The four AMA functional modules remain grouped separately.
- Shows the configured AMA Console API URL and API key, plus verified NAS, Amazon, and proxy ports. Values not available from the live status payload (notably Hubitat IP/port and InfluxDB URL/token) are explicitly marked for verification rather than guessed.

Deployment
Deploy index.html and console-config.js together into /volume1/web/myama. Preserve the existing console-config.js values; this package does not rotate or replace credentials. Keep the portal private to the LAN.

Isolation note
Echos Speak is a separate application and is not an AMA dependency. Its container, ports 4000/4001, credentials, sessions, and files are not touched by this Console update. AMA's port 4100 is its REST API; port 3456 is the Amazon login proxy only, not a second REST API.
