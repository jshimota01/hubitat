# Echos Speak NAS Server v1.4.4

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

Expected application version: `1.4.4`. Expected Node major: `v26.13.1`.

The build runs `npm install` using exact direct dependency versions in `package.json`. A complete registry-resolved `package-lock.json` is not included because the package-generation environment could not reach the npm registry; npm creates the resolved lockfile as part of the Docker image build. Consequently, transitive dependency resolution is not yet pinned in this source archive.

## Compatibility and behavior notes
- Express 5.3.0 is used by this Echos Speak server only.
- Existing HTTP routes and response structures are retained.
- `/api/command` now safely handles an absent/non-object JSON body and returns its normal validation error instead of throwing while destructuring.
- The asynchronous feature-state workflow, one-canonical-entity sensor targeting, PARTIAL result propagation, playback independence, and 10-second HTTP boundary are unchanged.
- No Hubitat files, credentials, session data, or AMA files are included.


## ENTITY diagnostic test

After deployment and successful authentication, run `GET /api/devices` once to populate the sensor association cache. Then POST `{"serialNumber":"YOUR_ECHO_SERIAL","command":"diagnoseSensorEntity"}` to `/api/command`. Poll with `diagnoseSensorEntityResult` using the same serial number. The diagnostic queries exactly one cached entity using `entityType: ENTITY`; production remains `APPLIANCE`.


## Separate ENTITY sensor diagnostics (v1.4.4)

After deployment and successful authentication, run `GET /api/devices` once to populate the sensor association cache. Run only one diagnostic at a time for the same Echo. Each command makes a separate Amazon query for the same single entity ID using `entityType: ENTITY`, then filters the returned states for the selected sensor namespace. The upstream Amazon query is entity-scoped; it does not offer a temperature-only or motion-only request filter. Production continues to use `APPLIANCE`.

Temperature start:
```bash
curl -sS -X POST http://192.168.1.22:4000/api/command \
 -H "Content-Type: application/json" \
 -d '{"serialNumber":"YOUR_ECHO_SERIAL","command":"diagnoseSensorEntityTemperature"}'
```

Temperature result:
```bash
curl -sS -X POST http://192.168.1.22:4000/api/command \
 -H "Content-Type: application/json" \
 -d '{"serialNumber":"YOUR_ECHO_SERIAL","command":"diagnoseSensorEntityTemperatureResult"}'
```

Motion start/result use `diagnoseSensorEntityMotion` and `diagnoseSensorEntityMotionResult` respectively. Wait for the first test to complete before starting the second, and allow Amazon's rate limit to clear before testing again if the result is `RATE_LIMITED`.
