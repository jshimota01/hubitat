# AMA NAS Service v0.9.9 — Persistent inventory caching and scheduled refresh

This release adds NAS-owned persistence for Stage 3 per-device room overrides. It continues the v0.9.6 codebase and preserves the existing Alexa directive, Hubitat integration, Contact Sensor reporting, and Event Gateway behavior.

## Added setting

- `amaConsole.deviceRooms.v1`: a map of Hubitat device IDs to confirmed AMA room names. Each room name is validated and limited to 128 characters.

## Deployment

1. Back up the current AMA NAS project and runtime data.
2. Replace the service source with this release package, preserving the live `.env` and `data/` directory.
3. Rebuild and restart using `DEPLOYMENT-v0.9.9.txt`.
4. Confirm `/api/health` reports `0.9.7`.
5. Deploy the separate Console v0.7.52 package.
