KASA-TPLink NAS API v0.1.3-dev — UPDATE

This is an API-only update. Keep the existing Docker project, .env, docker-compose.yml, and data/ directory.

1. Extract this package on your workstation.
2. Copy ONLY server.js and package.json into /volume1/docker/kasa-tplink-manager/, replacing those two files.
3. From that existing directory, rebuild and restart:

   docker compose build --no-cache
   docker compose up -d --force-recreate

4. Confirm the container is running and the API responds at http://mykasa:4180/api/health (401 from an unauthenticated request is expected).

Do NOT replace .env, docker-compose.yml, data/, or any persisted state. The Hubitat Parent URL/token entered in Console Settings are stored in the existing data/state.json.
