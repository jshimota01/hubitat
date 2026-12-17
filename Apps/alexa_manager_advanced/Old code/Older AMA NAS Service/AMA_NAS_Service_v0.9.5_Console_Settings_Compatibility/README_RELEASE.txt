AMA NAS SERVICE v0.9.5 — CONSOLE SETTINGS COMPATIBILITY

BASELINE
- Continues directly from the deployed v0.9.4 source.
- Retains the complete Contact Sensor / Alexa Event Gateway implementation.

CHANGES
- Adds `amaConsole.deviceCompatibilityReviews.v1` to the NAS Console settings allowlist and validation schema.
- Persists per-device fingerprint, Reviewed checkbox state, and update timestamp.
- Discards legacy PASS/FAIL fields, which are no longer used by the Console.
- This closes a settings-contract gap that could cause a bulk legacy migration to reject and leave Discovery settings unloaded.

SCOPE
- No Hubitat Parent or Candidate Selection code changes.
- No Alexa directive or Event Gateway behavior changes.
- No replacement of runtime `.env` or `data/` files.
