# AMA Architecture — Refactor Iteration 1

## Ownership boundaries

- **AMA NAS** owns Alexa Smart Home directives, capability adapters, endpoint registry/state, Alexa property translation, command orchestration, Amazon session/inventory services, shared Console settings, and NAS-side telemetry/Influx integration.
- **Hubitat Parent** is the generic Hubitat device-I/O adapter. It reads the NAS endpoint registry, authorizes devices through Candidate Selection, subscribes to attributes needed by each enabled endpoint, normalizes Hubitat-native values, sends state updates to NAS, and executes supported commands. It does not own Alexa interface semantics.
- **Candidate Selection** controls which Hubitat device wrappers the Parent may access. v0.3.4 exposes read-only lookup helpers based on the existing `capability.*` selector.
- **AMA Console** is the policy/configuration client. It calls the NAS and stores operational decisions in the existing NAS `data/` directory. It does not call Hubitat or Amazon directly.
- **InfluxDB** reporting is integrated through the NAS. Echos Speak remains a separate project and is not included here.

## Capability adapters

Each adapter provides a stable internal key, Alexa discovery declaration, supported commands if any, normalization of state, and ReportState property generation. New capabilities can be added without rewriting the central directive router. One device may carry multiple capabilities.

| Internal key | Alexa interface | Commands / reporting |
|---|---|---|
| `switch` | `Alexa.PowerController` | TurnOn / TurnOff / ReportState |
| `contactSensor` | `Alexa.ContactSensor` | ReportState |
| `motionSensor` | `Alexa.MotionSensor` | ReportState |
| `temperatureSensor` | `Alexa.TemperatureSensor` | ReportState with scale |
| `humiditySensor` | `Alexa.HumiditySensor` | ReportState (`relativeHumidity`) |

The sensor interfaces are marked retrievable. Proactive `ChangeReport` is not yet sent. Battery is not advertised using an incomplete interface. Illuminance and the other Alexa interface families are future extensions.

## Switch command path

1. Alexa sends a Smart Home v3 directive to the NAS.
2. NAS validates the account-linking token, loads the AMA endpoint, and resolves the directive through the relevant capability adapter.
3. NAS translates TurnOn/TurnOff into the generic Parent callback envelope.
4. Parent validates the endpoint/device relationship and resolves the device only through Candidate Selection's authorization method.
5. Parent invokes `on()` or `off()` on Hubitat.
6. NAS updates its canonical endpoint state and returns the Alexa response.

The NAS is the command orchestrator and Alexa translator. Parent is the device I/O adapter.

## Sensor state path

1. Parent retrieves the enabled Hubitat-backed endpoint registry from NAS.
2. Parent subscribes only to Hubitat attributes requested by each endpoint's assigned capabilities.
3. Hubitat events are normalized (for example, Contact `open` → `DETECTED`; `closed` → `NOT_DETECTED`).
4. Parent sends partial capability state to the NAS endpoint state route.
5. NAS merges and persists the new state. Alexa ReportState reads the state through the capability adapters.

Partial updates do not overwrite unrelated capability values on multi-capability devices.

## Persistent Console configuration

Operational settings are stored at `data/console-settings.json`, inside the existing Docker bind mount `./data:/app/data`. `GET/PATCH /api/v1/console/settings` is the shared NAS read/write path. The store validates setting keys/shapes, serializes concurrent writes, and atomically replaces the JSON file. First Console load migrates supported prior browser-local operational settings. Presentation preferences remain browser-local.

## Compatibility

- Existing v0.8.7 AMA endpoint records without explicit capability metadata remain Switch endpoints.
- New Hubitat endpoints carry explicit capability keys.
- The old `switchDevices` path remains temporarily as a Switch compatibility fallback while Parent/Candidate Selection migrate.
- Amazon household inventory remains independent and read-only. Alexa `Discover` returns enabled endpoints from the AMA endpoint registry only.

## Current limitations

- Sensor proactive `ChangeReport` is not implemented.
- Console endpoint capability assignment and full exposure lifecycle controls are not complete.
- Live Hubitat Groovy compilation and end-to-end Alexa testing remain to be done on the actual installation.

## Component versions

- NAS v0.9.3 (from v0.8.7 baseline)
- Parent v0.7.24
- Candidate Selection v0.3.4
- Console v0.7.40
