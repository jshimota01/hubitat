# Changelog

## v0.1.7-dev
- Persisted discovery phase counters and a real 0–100% overall progress value across ICMP and KLAP phases.
- Snapshot now exposes inventoryCount and lastSuccessfulDiscoveryAt for diagnostics.
- A service restart during an in-progress scan marks that scan interrupted while retaining the last completed inventory.
- The new inventory is committed only after both discovery phases complete; failed scans retain the previous completed inventory.

# Kasa NAS API v0.1.6-dev

- Adds authenticated Console endpoint `POST /api/hubitat/devices/install`.
- Proxies installation requests to the Hubitat Parent `POST /api/devices/install` endpoint; the NAS never creates Hubitat devices.
- Records installation outcomes in the existing persistent state file and event history.
- Preserves existing state.json and data directory; no configuration or credential reset.
