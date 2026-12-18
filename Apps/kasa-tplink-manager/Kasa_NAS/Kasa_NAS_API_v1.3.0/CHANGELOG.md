## v1.3.0 — 2026-12-17
- Production release of the verified v0.2.7-dev implementation. No protocol or device behavior changes.
- Replaces legacy Universal Driver status reporting with separate KS200 and HS220 driver presence and child counts.

## v0.2.7-dev — 2026-12-07
- Adds the required SmartProtocol request timestamp and terminal UUID to SMART/KLAP capability evaluation requests.
- Retains the existing KLAP v2 handshake, encryption, sequence, and response verification; IoT request payloads are unchanged.
- No credential ownership, persistence, discovery, or Hubitat endpoint behavior changed.

## 0.2.5-dev — IOT capability evaluation and service-family correction
- Corrected discovery classification: `IOT.*` is IoT and `SMART.*` is Smart.
- Added KLAP IOT capability evaluation using `system.get_sysinfo`; retained the existing SMART evaluator.
- Authentication completion events now include device type, service family, and capability method outcomes.

# Changelog

## v0.2.6-dev — 2026-12-06
- Relays Parent reconciliation progress in Hubitat connection and inventory snapshots so the Console can display live per-record completion.
- Authentication execution, sequencing, credential handoff, device protocol operations, and inventory persistence are unchanged.

## v0.2.4-dev — 2026-12-06
- Fixes KLAP binary POST transport: use Node's HTTP client with an explicit Content-Length instead of fetch/Undici body framing.
- Applies the corrected transport to both Handshake 1 and Handshake 2 while preserving cookies, headers, response bytes, and timeout behavior.
- Retains Parent-owned credential retrieval and existing authentication diagnostics.

## v0.2.3-dev — 2026-12-06
- Add persisted NAS events and Docker stdout diagnostics for authentication-start CORS preflights and POST requests, including request origin and authentication state.
- Record CORS rejection, accepted requests, duplicate-running rejection, authentication workflow start, and Parent credential request start/failure.
- Keep credential material and hashes out of diagnostic logs.

## v0.2.2-dev — 2026-12-06
- Centralizes the NAS API runtime version in package.json; snapshot, health endpoint, and startup banner read the same value.
- Removes the redundant VERSION file to prevent conflicting release identifiers.
- Updates current API contract and deployment documentation to the current Parent and Console baselines.
- Preserves the configured Hubitat Parent API URL and all discovery/authentication behavior.

## v0.2.1-dev — 2026-12-06
- Correct KLAP endpoint paths to use the device application base URL `/app` for handshake1, handshake2, and encrypted requests.
- Correct handshake2 body to send one SHA-256 digest of `remoteSeed + localSeed + localHash`, matching the working Hubitat Parent and KS200 driver implementations. The prior NAS implementation double-hashed this value.
- Require all four Parent-maintained credential values at handoff: encoded username, encoded password, primary local hash, and alternate local hash. Credential values are held only in the active authentication operation and are not written to NAS inventory or settings.
- Record credential handoff diagnostics using presence and decoded hash lengths only; never log credential contents.
- Correct startup banner to describe NAS-owned KLAP authentication and capability evaluation.

v0.2.0-dev 2026-12-06  NAS executes KLAP handshake1/handshake2 using derived credential hashes retrieved from Parent. After authentication, NAS performs authenticated get_device_info and component_nego reads, verifies response signature, and records service/capability results per device. Parent receives inventory/status synchronization only; it does not execute authentication.
v0.2.0-dev 2026-12-06  Moves KLAP handshake authentication execution to NAS. NAS retrieves Parent-owned derived hashes over OAuth, tests discovered KLAP devices sequentially, persists per-device results, and synchronizes results back to Parent. Discovery remains independent.
## v0.1.9-dev
- Adds an independent authentication request that synchronizes the NAS-discovered inventory to Hubitat Parent before invoking its KLAP authentication queue.
- Refreshes NAS inventory with per-device authentication and ownership results returned by Parent.
- Exposes Universal Driver presence in health reporting.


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
