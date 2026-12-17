Kasa NAS API v0.1.6-dev

Replace only the API service source/package files in the existing Kasa project. Preserve the live .env, data/ directory (including state.json), config/, Dockerfile, docker-compose.yml, and all existing persistent content. Rebuild/restart the API container using the existing deployment workflow. The Console calls the NAS API; NAS forwards install requests to Hubitat Parent.
