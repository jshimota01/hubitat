# AMA NAS Service v0.9.36

## Release purpose
This release fixes concurrent persistence writes to the NAS-owned Parent operations document. All mutations are serialized across the full read-modify-write sequence, each staged write uses a unique temporary file, and replacement remains atomic. The fix covers management records, voice-test history, exposure history, monitoring events, and legacy imports.

No Hubitat Parent or AMA Console changes are included. Hubitat Parent remains v0.7.44 and AMA Console remains v0.8.31.

## Deployment
1. Back up the NAS source tree and live `data/` directory.
2. Replace application source files from this package. Preserve `.env`, `data/`, and `node_modules/`.
3. Run `npm run check` and `npm test`.
4. Rebuild and restart with `docker compose down`, `docker compose build --no-cache`, then `docker compose up -d`.
5. Confirm `/api/health` reports version `0.9.36` and status `ok`.
6. After normal Hubitat event traffic, validate `data/parent-operations.json` and the Parent operations status endpoint to confirm the corruption does not recur.


### v0.9.43 Platform Readiness settings
The Console setting `ama.platformReadinessFilters.v1` stores two required booleans:
`applyAmaManaged` and `applyAlreadyInAlexa`. The NAS validates both fields and persists
the setting in the existing NAS-owned console settings document.
