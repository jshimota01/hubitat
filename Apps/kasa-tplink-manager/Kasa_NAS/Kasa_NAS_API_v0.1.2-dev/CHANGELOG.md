# Kasa NAS API v0.1.2-dev

- Added credentialed CORS for the exact Web Station origin `http://mykasa`.
- Added OPTIONS preflight handling for browser API requests.
- Preserved HttpOnly, host-scoped session cookies; browser credentials are now supported across the Console/API port boundary.
- Kept the API on port 4180 and left discovery, persistence, and device-command behavior unchanged.
- No reverse proxy, TLS certificate, FQDN portal, or Docker-hosted web assets required.
