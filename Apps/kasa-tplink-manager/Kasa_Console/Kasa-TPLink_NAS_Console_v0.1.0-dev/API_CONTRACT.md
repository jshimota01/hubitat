# Kasa-TPLink Management API Contract — Draft v0.1

Status: proposed contract for the NAS Console and Hubitat Parent boundary. It is not yet implemented in the Hubitat Parent app.

## Ownership boundary

- **NAS Console manages** discovery, identity/inventory, protocol assessment, commissioning workflow, Hubitat reconciliation, installation eligibility, configuration workflow, diagnostics aggregation, and management history.
- The **Hubitat Parent app** is the trusted Hubitat-side integration endpoint. It reports Hubitat device records and ownership facts and performs Hubitat device-record lifecycle operations requested by the Console.
- The **universal Hubitat driver** owns all routine device communications directly with the Kasa device: KLAP/XOR sessions, commands, state reporting, and runtime health. The NAS Console is never in that traffic path.

## Transport and security

- NAS Console calls the Hubitat Parent's authenticated local HTTP(S) app endpoints.
- Hubitat Parent calls the NAS Console's authenticated management API for event/state callbacks where push updates are useful.
- Credentials are separate: NAS Console administrator session, Hubitat Parent API authorization, and device-local runtime credentials. Do not reuse one secret for another purpose.
- Never return device passwords, derived local hashes, KLAP session keys, cookies, or tokens in inventory responses or logs.
- Every mutating lifecycle operation must include an idempotency key and return an operation ID.
- All timestamps are ISO-8601 UTC. Device identity key is normalized MAC when available; Hubitat device ID and DNI are separate identifiers.

## NAS Console API (implemented subset)

| Method | Path | Purpose | Current status |
|---|---|---|---|
| POST | `/api/session/login` | Establish Console browser session | Implemented |
| POST | `/api/session/logout` | End Console browser session | Implemented |
| GET | `/api/snapshot` | Read Console config, inventory, discovery and events | Implemented |
| GET | `/api/stream` | Server-sent live management updates | Implemented |
| GET | `/api/events` | Read management event history | Implemented |
| POST | `/api/discovery/start` | Start non-mutating LAN discovery | Implemented |
| PUT | `/api/settings/network` | Save discovery range and timeout settings | Implemented |
| GET | `/api/hubitat/status` | Read Hubitat connector status | Placeholder only |
| GET | `/api/health` | Service health | Implemented |

## Proposed Hubitat Parent endpoints

The following paths and payloads are a draft. They must be reviewed against the current Parent app source before implementation.

### 1. Read Hubitat inventory

`GET /api/v1/management/inventory`

Response:

```json
{
  "schemaVersion": 1,
  "hub": { "id": "hub-local", "name": "Hubitat Elevation" },
  "generatedAt": "2026-12-04T20:00:00Z",
  "devices": [
    {
      "hubitatDeviceId": "123",
      "dni": "D8-44-89-2D-F1-91",
      "name": "Front Porch Switch",
      "label": "Front Porch Switch",
      "driverName": "Example Driver Name",
      "parentAppId": "536",
      "parentAppName": "Legacy Kasa",
      "manufacturer": "TP-Link",
      "model": "KS200",
      "mac": "D844892DF191",
      "ip": "192.168.1.44",
      "roomName": "Front Porch",
      "capabilities": ["Switch", "Refresh"],
      "driverHealth": "unknown",
      "lastActivityAt": null
    }
  ]
}
```

Parent reports facts; Console determines ownership classification and installation eligibility. `parentAppId` is useful evidence but must not be the sole ownership test. DNI/MAC, driver identity, parent ownership and device record ID must be considered together.

### 2. Request device-record installation/adoption

`POST /api/v1/management/devices`

```json
{
  "schemaVersion": 1,
  "idempotencyKey": "uuid",
  "operationId": "uuid",
  "action": "create-or-attach",
  "device": {
    "mac": "D844892DF191",
    "ip": "192.168.1.44",
    "model": "KS200",
    "protocol": "klap",
    "displayName": "Front Porch Switch",
    "capabilityProfile": "ks200-switch"
  },
  "preserveExistingRecord": true
}
```

The Parent must reject ambiguous or conflicting ownership. The Console must not send this request until reconciliation establishes eligibility. The implementation must first determine whether Hubitat supports the requested in-place driver swap while preserving device ID/DNI and dependent references. If not, it must report the limitation and use an explicitly approved migration strategy.

### 3. Request lifecycle operation

`POST /api/v1/management/operations`

Allowed initial operation types: `create-device`, `attach-driver`, `update-managed-configuration`, `remove-manager-owned-device`.

Each request carries `idempotencyKey`, `operationId`, `deviceIdentity`, `requestedBy`, and a narrowly scoped payload. Destructive operations require an explicit confirmation flag and must be restricted to records owned by this Kasa-TPLink Parent.

### 4. Push device/driver health

`POST /api/v1/management/driver-events`

```json
{
  "schemaVersion": 1,
  "eventId": "uuid",
  "occurredAt": "2026-12-04T20:00:00Z",
  "hubitatDeviceId": "123",
  "dni": "D8-44-89-2D-F1-91",
  "mac": "D844892DF191",
  "eventType": "health-status",
  "health": "online",
  "details": { "lastSuccessfulCommunicationAt": "2026-12-04T19:59:55Z" }
}
```

The driver should report health through the Parent using a bounded, deduplicated event strategy. The Console must not poll every driver or device continuously.

## Console reconciliation classifications

The Console should preserve the user's agreed vocabulary:

- **Managed** — this Kasa-TPLink Parent/driver manages the device.
- **In Use** — an existing legacy Kasa or Tapo integration owns it.
- **Available** — positively identified, supported, authenticated/commissioned as required, and confirmed not owned by another integration.
- **Unresolved** — ownership or identity evidence is incomplete or conflicting.
- **Unsupported** — model/capability is outside the current supported inventory.

Absence from a partial Hubitat inventory is not sufficient evidence for `Available`.

## Important non-goals

- No NAS proxy for routine device commands or state reporting.
- No NAS-hosted KLAP/XOR runtime sessions for normal operation.
- No device ON/OFF/dimming commands from the Console.
- No cloud dependency.
