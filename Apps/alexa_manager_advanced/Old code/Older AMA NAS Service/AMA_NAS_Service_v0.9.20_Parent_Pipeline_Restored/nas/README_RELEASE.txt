AMA NAS Service v0.9.12 release package.

Deploy source using the existing Docker Compose workflow. This package intentionally excludes live .env and /data. Do not replace, clear, or regenerate either during this source update. The Connections & Security inventory now displays actual development values through the API-key-protected Console endpoint.


## v0.9.18
- Expose the live NAS Alexa capability adapter registry to the Console.
- Persist per-capability implementation and real-device test milestones in NAS console settings.


## v0.9.19 — corrective version release
- Align runtime appVersion with package.json and package-lock.json so health/startup report 0.9.19.
- Retain NAS-authoritative Alexa capability registry and persisted milestone support.
