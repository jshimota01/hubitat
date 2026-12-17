# Kasa NAS API v0.1.6-dev

- Adds authenticated Console endpoint `POST /api/hubitat/devices/install`.
- Proxies installation requests to the Hubitat Parent `POST /api/devices/install` endpoint; the NAS never creates Hubitat devices.
- Records installation outcomes in the existing persistent state file and event history.
- Preserves existing state.json and data directory; no configuration or credential reset.
