# AMA Architecture — NAS-owned persistence and lightweight Parent adapter (NAS v0.9.30 / Parent v0.7.40 / Console v0.8.24)

## Ownership boundaries

- **AMA NAS** is the persistent application service and source for AMA-managed inventory, direct Hubitat inventory, Amazon household inventory, device relationships, capability adapters, endpoint state and property timestamps, Alexa directives, Event Gateway authorization, ChangeReport construction/retry, management/preparation records, exposure history, voice-test history, Console snapshots/activity, and operational orchestration.
- **Hubitat Parent** is the local communication and execution adapter. It owns Hubitat authorization grants, active endpoint-to-device subscription mapping, live event receipt/normalization, initial state reads, authorized device command execution, Alexa discovery voice sequencing, and compact operational diagnostics. It does not own durable inventory or workflow/history databases.
- **Hubitat** remains authoritative for physical device state and device command execution. NAS obtains inventory directly through Hubitat's local APIs; Parent is not a second inventory crawler.
- **AMA Console** is the policy/configuration client. It reads and writes operational decisions through NAS APIs. NAS composes the established Console snapshot shape from NAS-owned inventory and operations stores plus a lightweight Parent runtime snapshot.
- **InfluxDB** owns time-series telemetry. Echos Speak remains separate and is not included.

## Persistence principle

The Parent retains only state required to execute current work: active subscriptions, the minimal normalized last-forwarded state used for change suppression, current discovery-sequence status, authorization/runtime diagnostics, and compact timestamps/results. Durable records are stored on NAS. The initial migration release (Parent v0.7.38) imported legacy management, voice-test, exposure, and monitoring records to NAS and removes the local copies only after NAS confirms the import request.

The NAS's `parent-operations.json` stores durable Parent-originated management, voice-test, and exposure records and the migrated historical event collections. The direct Hubitat and Amazon inventory stores remain the authoritative inventory sources. Console snapshot composition overlays those NAS-owned records into the established response contract so the UI does not need to change merely because ownership is corrected.

## Contact Sensor interface

| Hubitat input | Alexa interface/property | Mapping |
|---|---|---|
| `contact=open` | `Alexa.ContactSensor.detectionState` | `DETECTED` |
| `contact=closed` | `Alexa.ContactSensor.detectionState` | `NOT_DETECTED` |
| `healthStatus=online` | `Alexa.EndpointHealth.connectivity` | `OK` |
| `healthStatus=offline` | `Alexa.EndpointHealth.connectivity` | `UNREACHABLE` |

The Parent subscribes to `contact` for Contact Sensor endpoints and also subscribes to the optional `healthStatus` attribute only when that driver declares it. It forwards the true Hubitat event timestamp. `unknown` is not converted into a false online/offline claim.

## Alexa reporting lifecycle

1. Alexa invokes discovery. The NAS advertises Contact Sensor as retrievable. It advertises proactive reporting only when Event Gateway credentials are configured and an Alexa customer authorization grant is stored.
2. NAS handles `Alexa.Authorization.AcceptGrant`, verifies the normal account-link token, exchanges the authorization code and Event Messaging client credentials at LWA, and stores the event access/refresh tokens under the customer's hashed grantee token in `data/alexa-event-gateway.json`.
3. NAS returns `ReportState` from the latest stored properties with their real sample timestamps.
4. For a Hubitat `contact` transition, Parent sends normalized `detectionState`, the exact Hubitat timestamp, and a `PHYSICAL_INTERACTION` cause. NAS persists the state and timestamp, sends a `ChangeReport`, and includes the unchanged EndpointHealth/current state properties in context.
5. Immediately after discovery, NAS sends the known contact state as an initial `PERIODIC_POLL` ChangeReport. This supports low-power contact sensors that might not answer a poll immediately.
6. For Hubitat `healthStatus` transitions, Parent sends connectivity state with the sample timestamp; NAS sends an EndpointHealth ChangeReport.
7. On 401, NAS refreshes the LWA event token and retries. On 429, 503, or transport timeout, it makes two additional bounded retries.

## Event authorization

The Alexa Event Gateway grant is separate from the normal account-linking OAuth credential. The user enables Send Alexa Events in the skill's PERMISSIONS page, copies the Alexa Skill Messaging Client ID and Secret, adds those values to the existing NAS `.env`, rebuilds the container, and re-enables the AMA skill so Alexa sends a fresh AcceptGrant. The NAS stores the token pair in the existing `data/` volume.

## Multi-capability behavior

A device can expose multiple independent capabilities. Contact, Switch, Motion, Temperature, Humidity, Brightness, Color Temperature, and EndpointHealth property samples are stored separately. A partial Contact Sensor update cannot overwrite Switch state. Duplicate contact state notifications do not emit duplicate ChangeReports or rewrite the sample time.

## Color Temperature

| Hubitat input | Alexa interface/property | Mapping |
|---|---|---|
| `colorTemperature` | `Alexa.ColorTemperatureController.colorTemperatureInKelvin` | Kelvin integer (1000–10000 accepted by the Alexa adapter) |

The Parent subscribes to the native `colorTemperature` attribute for endpoints whose approved capability list includes `colorTemperature`. It normalizes the Hubitat value to Kelvin and forwards state changes to NAS. Alexa `SetColorTemperature`, `IncreaseColorTemperature`, and `DecreaseColorTemperature` directives are translated by the NAS adapter and executed only through the Parent's authorized `setColorTemperature(Kelvin)` callback. The adapter uses a 500 K step for increase/decrease directives. ReportState and ChangeReport use the same Kelvin property.

## Battery

Hubitat Battery information remains in the source inventory. This Contact Sensor release does not invent or advertise an Alexa battery interface; battery is a separate capability assessment and can be considered later.

## Component versions

- NAS v0.9.30
- Hubitat Parent v0.7.40
- AMA Console v0.8.24
- Candidate Selection child app is retired; its former responsibilities are consolidated into the AMA Parent app.

## Validation boundaries

NAS Node syntax checks and automated tests passed. Hubitat Groovy was source-reviewed but not compiled in an actual Hubitat runtime. Live Alexa Event Gateway authorization/delivery still requires the developer permission, event client credentials, customer AcceptGrant, and physical sensor test on the deployed system.
