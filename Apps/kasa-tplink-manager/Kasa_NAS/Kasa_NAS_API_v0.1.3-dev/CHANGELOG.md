# Kasa NAS API v0.1.2-dev

- Added credentialed CORS for the exact Web Station origin `http://mykasa`.
- Added OPTIONS preflight handling for browser API requests.
- Preserved HttpOnly, host-scoped session cookies; browser credentials are now supported across the Console/API port boundary.
- Kept the API on port 4180 and left discovery, persistence, and device-command behavior unchanged.
- No reverse proxy, TLS certificate, FQDN portal, or Docker-hosted web assets required.


## v0.1.3-dev integration update
- Added Hubitat Parent OAuth API configuration and connection test.
- Added Parent status/inventory retrieval and explicit discovery/reconciliation actions.
- Persisted Parent URL/token in NAS state.json; token is not exposed in Console snapshots.
- Corrected Console footer version to v0.1.2-dev.
