AMA NAS SERVICE v0.9.4 — COMPLETE CONTACT SENSOR

Baseline: the user-supplied AMA NAS v0.8.7 backup from 2026-11-26, plus the accepted coordinated refactor in v0.9.3. The discarded v0.8.8 package is not used.

This release completes the Contact Sensor path:
- Alexa.ContactSensor discovery with retrieval and proactive reporting correctly gated by the Event Gateway authorization state.
- ReportState with DETECTED/NOT_DETECTED and original Hubitat sample timestamp.
- ChangeReport for contact transitions with PHYSICAL_INTERACTION cause and unchanged EndpointHealth context.
- Initial post-discovery state ChangeReport with PERIODIC_POLL cause for low-power sensors.
- Hubitat healthStatus forwarding to Alexa.EndpointHealth when the driver declares that attribute.
- LWA Event Gateway AcceptGrant, token storage, token refresh, HTTP 401 refresh/retry, 429/503 retry, and transport-timeout retry.
- Console status API for Event Gateway configuration and grant state.

The Parent companion update is v0.7.26. It timestamps Hubitat events and subscribes to the optional healthStatus attribute for Contact Sensor devices. Candidate Selection v0.3.4 remains an unchanged required dependency.

The Console companion update is v0.7.48. It reports Contact Sensor as SUPPORTED only after the NAS confirms that Event Gateway credentials are configured and Alexa has granted event permission.

Do not overwrite the live `.env` or `data/` folder. This archive contains source and docs only; it excludes `.env`, runtime data, and node_modules.
