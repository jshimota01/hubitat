Kasa NAS API v0.2.5-dev deployment

Extract the package into /volume1/docker/kasa-tplink-manager, replacing the packaged application files only:
  server.js
  package.json
  CHANGELOG.md
  README.md
  API_CONTRACT.md
  README_DEPLOY.txt

Do NOT replace or delete .env, data/, config/, Dockerfile, or docker-compose.yml. The deployment package intentionally excludes those environment and persistent-data items.

Rebuild using the existing deployment procedure (docker compose down; docker compose build; docker compose up -d).

Verify that /api/health, the /api/snapshot version field, and the startup banner all report the version in package.json (0.2.5-dev). The fixed Hubitat Parent API URL remains http://192.168.1.36/apps/api/1030. Then sign in to the Console and test discovery, authentication, and Hubitat ownership reconciliation independently.

Version 0.2.5-dev adds IOT-family KLAP capability evaluation and corrects IOT/SMART service-family classification. Run discovery, then authentication to refresh capability results. No Hubitat Parent or Console update is required.
