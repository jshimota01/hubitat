Kasa NAS API v0.1.2-dev — UPDATE PACKAGE

This is a minimal API source update for the already-deployed API service.

REPLACE ONLY these files in the existing project directory:
  /volume1/docker/kasa-tplink-manager/server.js
  /volume1/docker/kasa-tplink-manager/package.json

DO NOT replace, delete, or extract over:
  .env
  data/
  config/
  docker-compose.yml
  Dockerfile

The service continues to use the existing .env values, including HOST=192.168.1.13 and PORT=4180.
The API's default allowed browser origin is http://mykasa. No .env edit is required unless CONSOLE_ORIGIN is already explicitly set to a different value.

After replacing the two files, run over SSH:

  cd /volume1/docker/kasa-tplink-manager
  docker compose build --no-cache
  docker compose up -d --force-recreate

Then confirm the container is running:

  docker compose ps
  docker compose logs --tail=30

Expected startup lines include:
  Kasa-TPLink NAS API v0.1.2-dev listening on http://192.168.1.13:4180
  CORS Console origin: http://mykasa

Unauthenticated /api/health returning HTTP 401 is expected; it is protected by the existing console session authentication.

This is still a management API only. It does not implement Kasa device on/off commands. The Hubitat driver remains the device execution path.
