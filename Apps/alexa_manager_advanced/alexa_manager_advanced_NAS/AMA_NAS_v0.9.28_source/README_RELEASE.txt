AMA NAS Service v0.9.24 release package.

This release refreshes the complete Hubitat device tree and capability declarations together, joining them by Hubitat device ID. Both requests must succeed before a new inventory snapshot is saved. On failure, the previous complete snapshot remains available and is marked stale. The capability-list URL is derived from HUBITAT_DEVICES_URL; HUBITAT_CAPABILITIES_URL is an optional override.

Deploy source using the existing Docker Compose workflow. This package intentionally excludes live .env and /data. Preserve both.

Historical release notes follow.

AMA NAS Service v0.9.12 release package.

Deploy source using the existing Docker Compose workflow. This package intentionally excludes live .env and /data. Do not replace, clear, or regenerate either during this source update. The Connections & Security inventory now displays actual development values through the API-key-protected Console endpoint.


## v0.9.18
- Expose the live NAS Alexa capability adapter registry to the Console.
- Persist per-capability implementation and real-device test milestones in NAS console settings.


## v0.9.19 — corrective version release
- Align runtime appVersion with package.json and package-lock.json so health/startup report 0.9.19.
- Retain NAS-authoritative Alexa capability registry and persisted milestone support.
