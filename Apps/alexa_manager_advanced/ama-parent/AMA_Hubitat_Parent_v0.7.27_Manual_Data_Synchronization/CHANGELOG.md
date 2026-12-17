## v0.7.27 - 2026-11-27
- Added manual Parent controls for Hubitat Inventory and Alexa Groups refresh.
- Added Refresh All to request Hubitat, Amazon Household Inventory, and Alexa Groups updates.
- Added per-domain running/result feedback.
- Kept refresh execution and cache ownership on the NAS.

# Hubitat Parent Package Changelog

## Parent v0.7.26 — 2026-11-26 — Contact Sensor health reporting
- Subscribes to optional `healthStatus` when the authorized Contact Sensor driver declares the attribute.
- Maps `healthStatus=online` to Alexa EndpointHealth connectivity `OK` and `offline` to `UNREACHABLE`.
- Forwards the exact Hubitat event timestamp and uses `PERIODIC_POLL` for health transitions.
- Extends the NAS state-update callback timeout for Event Gateway token refresh and bounded ChangeReport retries.
- Preserves generic capability-aware device I/O and Switch command behavior.

## Parent v0.7.25 — 2026-11-26 — Contact Sensor timestamps
- Forwards the actual Hubitat Contact event timestamp and `PHYSICAL_INTERACTION` cause.
- Uses the timestamp from Hubitat currentState during initial NAS synchronization.

## Parent v0.7.24 — 2026-11-26 — Generic device I/O
- Completes the Parent-to-NAS generic endpoint callback contract.
- Supports registry-driven capability subscriptions and initial state synchronization.
- Adds humidity state normalization while preserving partial update isolation.

## Candidate Selection v0.3.4
- Included unchanged as the required explicit device authorization dependency for the Parent.
