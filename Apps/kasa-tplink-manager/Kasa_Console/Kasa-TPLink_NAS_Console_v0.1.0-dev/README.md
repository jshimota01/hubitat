# Kasa-TPLink NAS Console v0.1.0-dev

First development foundation for the external Kasa-TPLink management Console.

## Agreed architecture

**NAS Console manages. Hubitat drivers operate.**

The NAS Console is responsible for discovery, inventory, identity, protocol assessment, commissioning workflow, Hubitat reconciliation, installation eligibility, configuration workflow, and management diagnostics.

The Hubitat Parent app remains the Hubitat integration point. The universal Hubitat driver communicates directly with Kasa devices for normal commands, state reporting, KLAP/XOR runtime sessions, and device health. The NAS Console is not a proxy and does not issue device-control commands.

## What this development build does

- Provides a browser-based management shell with Overview, Discovery, Device Inventory, Installation, Monitoring & Diagnostics, and Settings.
- Uses a single Discover Devices action.
- Runs one ICMP reachability probe per configured address, then sequential KLAP UDP/20002 discovery for reachable addresses.
- Persists discovery results, expected inventory reference data, settings, and management events under `data/`.
- Pushes progress to the browser using Server-Sent Events (SSE); no Hubitat dynamic-page refresh is involved.
- Includes the supplied v3 inventory as reference data. Its Assigned Protocol column remains an assumption unless discovery/other evidence verifies it.
- Provides an authenticated browser session using an administrator token.

## Explicitly not implemented yet

- Hubitat Parent API and live Hubitat inventory reconciliation.
- Automatic KLAP authentication/commissioning.
- Device creation, driver attachment, migration, or removal.
- Runtime device communication, state reporting, or device commands.
- XOR discovery in the NAS Console.

Those are intentionally not implied by the current UI. The installation page remains disabled until Hubitat ownership is positively reconciled. The NAS Console never reports a device as Available merely because it is absent from the discovered subset.

## Requirements

- Synology NAS with Container Manager / Docker support.
- Node.js 20 or later (included in the container image).
- LAN access to the Kasa devices.
- A long random administrator token.

## Deployment

This package is a development build. Do not replace or modify an existing live Kasa service, `.env`, data directory, or container. Deploy it as a separate test container/directory.

1. Extract this package into a new directory on the NAS, for example `/volume1/docker/kasa-console-dev/`.
2. Copy `.env.example` to `.env` and set `KASA_CONSOLE_ADMIN_TOKEN` to a long random secret.
3. Review `LAN_SUBNET`, `LOW_IP`, and `HIGH_IP`. Defaults are the current agreed scan range `192.168.1.41–192.168.1.56`.
4. Build and start using the included `docker-compose.yml`.
5. Open `http://NAS-LAN-IP:4180` from the trusted LAN and sign in with the token.

The container uses host networking because KLAP UDP discovery must reach devices directly on the LAN. It does not use `ports:` with host networking. The included Dockerfile installs `iputils-ping` and runs the service as root inside the isolated container to permit the ping utility; restrict access to the container and NAS host.

For a reverse proxy, configure it only after local LAN validation. Do not expose this development Console directly to the public internet. HTTPS and stronger identity integration should be completed before remote access is enabled.

## Persistent data and packaging safety

- `data/` is a persistent bind mount and is never included as live state in a release archive.
- `.env` is user-owned and excluded from the package archive.
- `config/inventory-baseline-v3.csv` is a read-only project reference input, not runtime state.
- Updating the application must not overwrite `.env` or `data/`.
- The first run seeds expected inventory from the bundled CSV only if no state file exists.

## Local development / checks

```bash
npm run check
npm start
```

Set environment variables before starting. The service exits if the administrator token is not configured.

## Validation status

- Node syntax checks: to be run for this package before handoff.
- Local API/session smoke test: to be run before handoff.
- Physical LAN discovery: not run in this environment.
- Synology container deployment: not run.
- Hubitat Parent integration: not implemented.

See `API_CONTRACT.md` for the proposed Hubitat Parent API boundary and reconciliation rules.
