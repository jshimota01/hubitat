# Kasa NAS API Service v0.2.5-dev

This is the API-only Docker service. The browser Console is deployed separately through Synology Web Station.

## Preserve live data
Do not replace the live `.env`, `data/`, or existing runtime state during deployment. This package intentionally excludes those items. The existing `config/inventory-baseline-v3.csv` remains a read-only project reference input and is not part of this application update.

## Network
The service defaults to `127.0.0.1:4180`. Keep host networking enabled for LAN discovery. The Console is served separately from Synology Web Station at `http://mykasa/` and calls the API at `http://mykasa:4180` using the existing credentialed CORS/session configuration.

## Workflow ownership
- NAS owns LAN discovery and the authoritative network inventory.
- Parent owns Kasa credentials and runs the sequential KLAP handshake authentication when explicitly requested by the Console through NAS.
- Parent independently reconciles the synchronized NAS inventory against Hubitat records.
- The Console exposes three separate operations: Discover KASA Devices on Network, Run Authentication, and Reconcile Hubitat Ownership.

## Local validation
`node --check server.js` verifies JavaScript syntax. In this release, the service was started locally with a test-only token; login, authenticated health, and snapshot responses succeeded. A Docker image build and Synology deployment have not yet been performed.

Authentication is executed by NAS. It retrieves only Parent-derived KLAP local hashes through the Parent OAuth API; plaintext credentials remain in Parent. After successful handshake, NAS reads get_device_info and component_nego to collect authenticated capability evidence. These reads do not issue device-control commands.


## v0.2.1-dev authentication correction

The NAS authentication executor uses the device application base URL (`http://DEVICE-IP:80/app`) for KLAP handshake and encrypted request endpoints. It retrieves the four credential values from the Hubitat Parent for each authentication run. Parent remains the only persistent credential store; the NAS does not persist the returned credential material.


## v0.2.5-dev release packaging
The package.json version field is the single authoritative NAS API version. The snapshot, /api/health response, and startup banner read that value at runtime. The redundant VERSION file has been removed.
