# Kasa Web Console v0.1.2-dev

- Console API requests now target `http://mykasa:4180` directly.
- Fetch requests include credentials so the API session cookie is sent across the port boundary.
- Server-Sent Events use credentialed EventSource connections.
- Web Station hostname remains the short name `mykasa`; no FQDN portal is used.


## v0.1.3-dev integration update
- Added Hubitat Parent OAuth API configuration and connection test.
- Added Parent status/inventory retrieval and explicit discovery/reconciliation actions.
- Persisted Parent URL/token in NAS state.json; token is not exposed in Console snapshots.
- Corrected Console footer version to v0.1.2-dev.
