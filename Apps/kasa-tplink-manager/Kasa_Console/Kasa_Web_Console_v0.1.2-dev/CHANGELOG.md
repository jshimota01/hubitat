# Kasa Web Console v0.1.2-dev

- Console API requests now target `http://mykasa:4180` directly.
- Fetch requests include credentials so the API session cookie is sent across the port boundary.
- Server-Sent Events use credentialed EventSource connections.
- Web Station hostname remains the short name `mykasa`; no FQDN portal is used.
