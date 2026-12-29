# MYES Console v5.0.0

## Purpose
Initial NAS-hosted visual staging package for the Echos Speak Environment Manager.

## Contents
- `index.html` — staged Environment Manager interface.
- `myes.js` — placeholder for the separately maintained NAS console JavaScript; no application logic is currently in this file.
- `README.md` — this file.

## Deployment
1. Extract all three files directly into the Synology Web Station document root `/web/myes`.
2. Confirm the files are at the document-root level (not inside an additional folder).
3. Open the configured MYES Web Station URL in a browser.

## Stage 1 limitations
This is a visual staging build only. The existing interface logic remains in `index.html`. NAS-to-Hubitat API integration, authentication, and the NAS Event Log are not implemented. Do not use this build to operate or manage Echo devices. The existing Hubitat-hosted Environment Manager remains unchanged and available.

Version: 5.0.0
