## v0.9.9 Persistent source caching
- GET endpoints serve cached Amazon Groups and Hubitat inventory.
- Explicit POST routes refresh these sources from Amazon/Hubitat.
- Background refresh interval is configured in the existing .env with INVENTORY_REFRESH_INTERVAL_MINUTES (default 360 minutes; 0 disables).
- This application package does not contain or overwrite .env or data/.

AMA NAS SERVICE v0.9.7 — STAGE 3 ROOM ASSIGNMENT SETTINGS

BASELINE
- Continues from NAS Service v0.9.6.
- Preserves all existing Alexa, Hubitat, Contact Sensor, Event Gateway, and Console settings behavior.

CHANGES
- Adds validated `amaConsole.deviceRooms.v1` to the NAS Console settings allowlist.
- Stores per-Hubitat-device room overrides independently from device names.
- Limits Hubitat device IDs to 80 characters and room names to 128 characters.

DEPLOYMENT
1. Back up the current NAS service folder and runtime `data/` directory.
2. Replace the service source files with this package. Do not replace the live `.env` or `data/` directory.
3. Run `docker compose build --no-cache`.
4. Restart the AMA container with `docker compose up -d`.
5. Verify `/api/health` reports version `0.9.7`.
6. Deploy Console v0.7.52 separately.

SCOPE
- No Hubitat Parent or Candidate Selection code changes.
- No Alexa directive or Event Gateway behavior changes.
- No changes to runtime credentials or persisted data files.


## v0.9.8 Alexa Groups
- Adds GET `/api/v1/amazon/groups` (API-key protected, read-only).
- Retrieves `getSmarthomeGroups()` from the authenticated alexa-remote2 session.
- Returns `{ retrievedAt, count, groups: { applianceGroups } }`; count reflects the actual applianceGroups array.
- Does not alter Alexa Group membership or device exposure.


## v0.9.10
The Console may use authenticated GET /v1/console/status for background status hydration. This endpoint is cache-only and does not contact Hubitat, Amazon, or InfluxDB. The existing /v1/console/snapshot endpoint remains available for explicit live diagnostics. Preserve the existing .env and data/ volume during deployment; neither is included in this package.
