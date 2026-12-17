Kasa NAS API v0.1.8-dev

Replace only server.js, package.json, and CHANGELOG.md in /volume1/docker/kasa-tplink-manager/. Preserve the live .env, data/ (including state.json), config/, Dockerfile, and docker-compose.yml. Rebuild/restart using the existing deployment script.

After deployment, follow discovery output with: sudo docker compose logs -f --since=2m --timestamps --tail=100
