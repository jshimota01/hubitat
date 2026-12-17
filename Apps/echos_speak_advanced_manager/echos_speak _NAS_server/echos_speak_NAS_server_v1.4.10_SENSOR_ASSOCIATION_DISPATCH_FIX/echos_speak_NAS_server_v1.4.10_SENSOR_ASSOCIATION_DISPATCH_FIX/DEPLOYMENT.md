# Echos Speak Server v1.4.10 — Full Deployment

Complete server project based on v1.4.7, retaining explicit ENTITY/APPLIANCE diagnostic validation and adding passive tracing of the actual outbound Phoenix state HTTPS request.

## Install
Extract the complete archive into `/volume1/docker/echos-speak`, replacing application files. Preserve the existing `data/session.json`; it is intentionally excluded from this archive.

```bash
cd /volume1/docker/echos-speak
docker compose down
docker compose build --no-cache
docker compose up -d
docker exec echos-speak node -p "require('/app/package.json').version"
```

Expected version: `1.4.10`. Startup should include `[PHOENIX HTTP TRACE] Installed; tracing POST /api/phoenix/state only.`

## Run one diagnostic
Use the known UUID/ENTITY pairing for Office Echo Left w/Clock. Start once only:

```bash
curl -sS -X POST http://192.168.1.22:4000/api/command \
 -H "Content-Type: application/json" \
 -d '{
   "serialNumber": "G6G22N063482007T",
   "command": "diagnoseSensorEntityMotion",
   "entityType": "ENTITY",
   "entityId": "c2a7cfa2-6885-4a4c-ad2e-95bdd4ef5870"
 }'
```

After it completes, retrieve the saved result (no new Amazon request):

```bash
curl -sS -X POST http://192.168.1.22:4000/api/command \
 -H "Content-Type: application/json" \
 -d '{
   "serialNumber": "G6G22N063482007T",
   "command": "diagnoseSensorEntityMotionResult"
 }'
```

Collect the complete matching trace records:

```bash
docker compose logs --since=10m echos-speak 2>&1 | grep 'PHOENIX HTTP TRACE'
```

The trace captures method, host, path, non-secret headers, exact request body, HTTP response status/headers, and raw response body. Cookie, authorization, CSRF, and access-token headers are redacted. It only traces `POST /api/phoenix/state` and does not modify the request or production sensor-query behavior.

## Included
Complete source (`server.js`, `commandDispatcher.js`, `alexaWrapper.js`, `authManager.js`, `logger.js`), Docker files, `package.json`, startup script, documentation, and `src/phoenixHttpTrace.js`. No `node_modules`, built image, or `data/session.json`.


Version 1.4.8 added serial-number-free `getMonitoringDiagnostics` and `diagnostics` commands to POST `/api/command`, and adds the last queried Echo serial number to the monitoring snapshot.

## Sensor association investigation (v1.4.10)

After deployment, call `GET /api/devices` once to refresh the Amazon Smart Home sensor-association cache. Then inspect a specific Echo:

```bash
curl -sS -X POST http://192.168.1.22:4000/api/command \
  -H "Content-Type: application/json" \
  -d '{"serialNumber":"G6G22H0844260LVW","command":"getSensorAssociationDiagnostics"}'
```

The result lists every discovered temperature/motion-capable entity associated with that Echo, alongside the canonical entity currently selected by the production query. This diagnostic release does not change the production sensor-query selection yet.


## Dispatch fix in v1.4.10
The getSensorAssociationDiagnostics command is registered in the bridge dispatcher command-routing method and requires serialNumber.
