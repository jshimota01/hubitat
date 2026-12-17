# Echos Speak NAS Server v1.4.6

## Included
- Dockerfile (Node.js 26.13.1 Alpine)
- docker-compose.yml
- package.json (Express 5.3.0; Alexa libraries pinned to current project versions)
- CHANGELOG.md
- src/alexaWrapper.js
- src/authManager.js
- src/commandDispatcher.js
- src/logger.js
- src/server.js

## Persistent Amazon session
The persistent Amazon session is intentionally NOT included in this ZIP. Your existing `data/session.json` must remain on the Synology host.

The compose file mounts `./data` into `/app/data`, preserving the existing session across container rebuilds. Do not delete or replace `data/session.json`.

## Deploy on Synology
Extract the package contents into the existing `/volume1/docker/echos-speak` project directory, preserving the existing `data` directory and session file. Then:

```bash
cd /volume1/docker/echos-speak

docker compose down

docker compose build --no-cache

docker compose up -d

docker compose ps

docker exec echos-speak node --version

docker exec echos-speak npm --version

docker exec echos-speak node -p "require('/app/package.json').version"

docker compose logs --tail=100 echos-speak
```

Expected application version: `1.4.6`. Expected Node major: `v26.13.1`.

The build runs `npm install` using exact direct dependency versions in `package.json`. A complete registry-resolved `package-lock.json` is not included because the package-generation environment could not reach the npm registry; npm creates the resolved lockfile as part of the Docker image build. Consequently, transitive dependency resolution is not yet pinned in this source archive.

## Compatibility and behavior notes
- Express 5.3.0 is used by this Echos Speak server only.
- Existing HTTP routes and response structures are retained.
- `/api/command` now safely handles an absent/non-object JSON body and returns its normal validation error instead of throwing while destructuring.
- The asynchronous feature-state workflow, one-canonical-entity sensor targeting, PARTIAL result propagation, playback independence, and 10-second HTTP boundary are unchanged.
- No Hubitat files, credentials, session data, or AMA files are included.


## Sensor entity ID behavior (v1.4.5)
Discovery now prefers the modern Alexa `entityId` UUID and sends it with `entityType: ENTITY`. If no modern `entityId` is present, the cache falls back to `applianceId`/`applianceKey` and uses `APPLIANCE`. The production sensor query uses the matching cached type and still sends exactly one ID for each Echo.

The `/api/command` endpoint accepts a diagnostic ID as either top-level `entityId` or `payload.entityId`. An explicit diagnostic override does not modify the sensor discovery cache.

## Explicit sensor diagnostic test (v1.4.6)

A diagnostic must provide both `entityType` and its matching `entityId`. Use
`ENTITY` for a UUID `entityId`; use `APPLIANCE` for a legacy appliance ID. The
server rejects a mismatched pair before calling Amazon. The diagnostic never
silently takes an ID from the discovery cache.

Example UUID / ENTITY motion diagnostic:
```bash
curl -sS -X POST http://192.168.1.22:4000/api/command \
 -H "Content-Type: application/json" \
 -d '{"serialNumber":"G6G22N063482007T","command":"diagnoseSensorEntityMotion","entityType":"ENTITY","entityId":"c2a7cfa2-6885-4a4c-ad2e-95bdd4ef5870"}'
```

For a legacy ID, provide `"entityType":"APPLIANCE"` and its `AAA_...` appliance
identifier instead. The exact outgoing `stateRequests` JSON is written to the
server log and included in the diagnostic acknowledgement/result. Each test
contains exactly one request entry.

Retrieve the matching result with `diagnoseSensorEntityMotionResult` (or the
corresponding all-state/temperature result command), supplying the same
`entityType`. If omitted on a result command, the lookup defaults to `ENTITY`.

## Diagnostic behavior and production isolation

The temperature and motion diagnostic commands each make one entity-scoped Amazon
query; filtering to the selected namespace happens after the response is received.
The upstream request is not temperature-only or motion-only. Only one diagnostic
may run at a time for a given Echo.

Production discovery and sensor refresh continue to use the canonical cached ID
paired with its matching type (`ENTITY` for modern UUIDs, `APPLIANCE` for legacy
IDs). This diagnostic update does not alter that production path, polling,
timeouts, retries, authentication, or dependencies.
