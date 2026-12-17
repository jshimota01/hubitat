# AMA NAS Service v0.9.5 — Console Settings Compatibility

This maintenance release follows v0.9.4 and preserves the completed Contact Sensor implementation.

## Changes

- Adds NAS-owned persistence for per-device Primary Device Type human-review records (`amaConsole.deviceCompatibilityReviews.v1`).
- Stores the current fingerprint, Reviewed checkbox state, and update timestamp for each Hubitat device.
- Drops obsolete PASS/FAIL result fields; support status remains automatically derived from capability mappings and NAS adapter implementation.
- Keeps all previous v0.9.4 Contact Sensor behavior and Event Gateway authorization unchanged.

## Deployment

1. Back up the current NAS source folder.
2. Merge this archive over `/volume1/docker/alexa-manager-advanced`.
3. Preserve the existing `.env` file and entire `data/` directory. Neither is included in this archive.
4. Preserve any live Docker network, port, and volume overrides in `docker-compose.yml`.
5. Rebuild/restart the service using the deployment procedure in `DEPLOYMENT-v0.9.5.txt`.
6. Confirm `/api/health` reports `0.9.5`.
7. Deploy the separate Console v0.7.50 package after the NAS reports healthy.

## Verification

- `npm run check` — syntax checks.
- `npm test` — automated test suite, including NAS persistence and validation of per-device human-review records.

## Persistent data

Do not replace `.env` or `data/`. Existing Event Gateway grants, Amazon session state, Hubitat inventory, endpoints, and Console settings remain in place.
