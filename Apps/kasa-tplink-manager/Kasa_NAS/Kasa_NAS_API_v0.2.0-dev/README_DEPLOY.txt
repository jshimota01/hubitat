Kasa NAS API v0.1.9-dev deployment

Extract the package into /volume1/docker/kasa-tplink-manager, replacing the packaged application files only:
  server.js
  package.json
  CHANGELOG.md
  README.md
  API_CONTRACT.md

Do NOT replace or delete .env, data/, config/, Dockerfile, or docker-compose.yml. The deployment package intentionally excludes those environment and persistent-data items.

Rebuild using the existing deployment procedure (docker compose down; docker compose build; docker compose up -d). Verify /api/health reports version 0.1.9-dev and then sign in to the Console and test the three independent Discovery-page stages.
