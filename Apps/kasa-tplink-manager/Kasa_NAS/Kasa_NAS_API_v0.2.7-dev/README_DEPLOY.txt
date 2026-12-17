Kasa NAS API v0.2.7-dev deployment

Extract the package into /volume1/docker/kasa-tplink-manager, replacing the packaged application files only:
  server.js
  package.json
  CHANGELOG.md
  README.md
  API_CONTRACT.md
  README_DEPLOY.txt

Do NOT replace or delete .env, data/, config/, Dockerfile, or docker-compose.yml. The deployment package intentionally excludes those environment and persistent-data items.

Rebuild using the existing deployment procedure (docker compose down; docker compose build; docker compose up -d).

Verify that /api/health, the /api/snapshot version field, and the startup banner all report 0.2.7-dev. The fixed Hubitat Parent API URL remains http://192.168.1.36/apps/api/1030. Then sign in to the Console and test Smart HS220 authentication/capability evaluation, followed by ownership reconciliation. Existing IoT HS220 and KS200 behavior should remain unchanged.

This release corrects the SmartProtocol capability request envelope by including request_time_milis and terminal_uuid. It does not change the KLAP v2 handshake or encryption implementation.
