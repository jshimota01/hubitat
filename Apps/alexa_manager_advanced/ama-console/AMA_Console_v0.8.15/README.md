# AMA Console v0.8.15

## Package contents
- `index.html` — complete AMA Console website.
- `console-version.js` — auxiliary release marker.

## Deploy
1. Back up the current `index.html` in the Synology Web Station `myama` document root.
2. Replace `index.html` with the file in this package.
3. Keep the existing live `console-config.js` unchanged. It contains the private LAN API configuration and key and is intentionally not included in this release package.
4. Hard-refresh the Console (Ctrl+F5). Confirm the footer reports v0.8.15.

## Change in v0.8.15
Inventory → Alexa Manager now provides individual endpoint removal. Alexa DeleteReport is attempted but is not required for local NAS registry removal, allowing cleanup after the former Echo Skill has been disconnected. The NAS refreshes Parent endpoint subscriptions and reports the outcomes.
