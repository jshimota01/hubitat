# AMA Architecture — Contact Sensor completion (NAS v0.9.4)

## Ownership boundaries

- **AMA NAS** owns Alexa Smart Home directives, Event Gateway authorization, capability adapters, endpoint state and property timestamps, ChangeReport construction/retry, command orchestration, shared Console settings, and NAS-side persistence.
- **Hubitat Parent** is the generic Hubitat device I/O adapter. It subscribes to endpoint-enabled Hubitat attributes, normalizes state, forwards the Hubitat event timestamp/cause, and executes supported device commands. Alexa semantics remain in the NAS.
- **Candidate Selection** authorizes which Hubitat device wrappers the Parent may access.
- **AMA Console** is the policy/configuration client. It reads and writes operational decisions through the NAS and uses the Event Gateway status endpoint to show whether Contact Sensor is actually ready for Exposure.
- **InfluxDB** reporting remains integrated through the NAS. Echos Speak is separate and is not included.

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

A device can expose multiple independent capabilities. Contact, Switch, Motion, Temperature, Humidity, and EndpointHealth property samples are stored separately. A partial Contact Sensor update cannot overwrite Switch state. Duplicate contact state notifications do not emit duplicate ChangeReports or rewrite the sample time.

## Battery

Hubitat Battery information remains in the source inventory. This Contact Sensor release does not invent or advertise an Alexa battery interface; battery is a separate capability assessment and can be considered later.

## Component versions

- NAS v0.9.4
- Hubitat Parent v0.7.26
- Candidate Selection v0.3.4 (required authorization dependency; unchanged)
- Console v0.7.48

## Validation boundaries

NAS Node syntax checks and automated tests passed. Hubitat Groovy was source-reviewed but not compiled in an actual Hubitat runtime. Live Alexa Event Gateway authorization/delivery still requires the developer permission, event client credentials, customer AcceptGrant, and physical sensor test on the deployed system.
