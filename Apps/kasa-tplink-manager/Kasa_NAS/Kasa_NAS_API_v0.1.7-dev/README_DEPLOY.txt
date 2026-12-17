Kasa NAS API v0.1.7-dev

Replace only the API service source/package files in the existing Kasa project. Preserve the live .env, data/ directory (including state.json), config/, Dockerfile, and docker-compose.yml. Rebuild/restart the API container using the existing deployment workflow. The Console calls the NAS API; NAS forwards installation requests to Hubitat Parent.

The service reads the existing data/state.json at startup. It does not require deleting, resetting, or migrating that file. Existing completed inventory is retained if a new discovery scan fails or the service restarts during a scan.
