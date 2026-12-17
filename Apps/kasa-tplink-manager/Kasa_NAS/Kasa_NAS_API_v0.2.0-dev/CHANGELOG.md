v0.2.0-dev 2026-12-06  NAS executes KLAP handshake1/handshake2 using derived credential hashes retrieved from Parent. After authentication, NAS performs authenticated get_device_info and component_nego reads, verifies response signature, and records service/capability results per device. Parent receives inventory/status synchronization only; it does not execute authentication.
v0.2.0-dev 2026-12-06  Moves KLAP handshake authentication execution to NAS. NAS retrieves Parent-owned derived hashes over OAuth, tests discovered KLAP devices sequentially, persists per-device results, and synchronizes results back to Parent. Discovery remains independent.
## v0.1.9-dev
- Adds an independent authentication request that synchronizes the NAS-discovered inventory to Hubitat Parent before invoking its KLAP authentication queue.
- Refreshes NAS inventory with per-device authentication and ownership results returned by Parent.
- Exposes Universal Driver presence in health reporting.

# Changelog

## v0.1.8-dev
- Writes a concise discovery lifecycle trace to Docker stdout: scan start, ICMP completion, per-device identification/classification, scan completion, and scan failure.
- Retains the existing persistent event history and snapshot structure.
- No discovery, authentication, inventory, Hubitat integration, installation, or device-control behavior changed.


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
