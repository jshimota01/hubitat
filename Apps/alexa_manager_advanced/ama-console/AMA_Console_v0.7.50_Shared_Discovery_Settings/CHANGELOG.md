# AMA Console Changelog

## v0.7.50 — Shared Discovery settings synchronization

- Fixes a NAS settings contract gap for per-device human Reviewed records in Step 2C.
- Loads the NAS-owned settings document before rendering Discovery and Intelligence controls.
- Migrates legacy browser-local values one key at a time so a single rejected/obsolete value cannot block all shared Discovery settings. Failed legacy items remain in the browser for retry instead of being discarded.
- Keeps Intelligence Special Categories and Discovery Stage 1A controls bound to the same `ama.selectionRequirements.v1` state, including Modes Switches.
- Makes the load error include the actual API error detail.
- Preserves the v0.7.49 responsive Step 2C three-column primary row and full-width three-across Other Capabilities grid.
- Preserves the Contact Sensor SUPPORTED logic and all existing configuration values.

## Deployment

1. Deploy NAS Service v0.9.5 first and verify it is healthy.
2. Replace `index.html` and `console-config.js` together in `/volume1/web/myama/`.
3. Hard-refresh the browser with Ctrl+F5.
4. Confirm the Discovery status says its shared settings loaded and the Modes Switches checkboxes agree in Intelligence and Discovery.
