AMA CONSOLE v0.7.40

Package contents:
- Console/index.html — complete Console source.
- Console/console-config.js — current API base URL and AMA API key in readable form (not masked).

DEPLOYMENT
1. Back up the existing index.html and console-config.js in the Synology Web Station myama document root.
2. Copy both files from Console/ into the existing myama document root, replacing the previous versions.
3. Hard-refresh http://myama/ (Ctrl+F5).
4. Confirm the Connection status shows the NAS and Hubitat snapshot, then confirm the Operational Settings status indicates shared settings were loaded from the NAS.

PERSISTENCE
Operational Discovery, classification, assignment, and stage-completion settings are stored by the NAS in data/console-settings.json under the existing Docker data mount. The first Console load migrates supported existing browser-local operational settings into the NAS. Display-only preferences remain local to the browser.

CAPABILITY CATALOG
Switch is shown as implemented. Contact, Motion, Temperature, and Humidity are shown as FOUNDATION / RETRIEVABLE ONLY because proactive Alexa ChangeReport is not included yet.

The full endpoint approval/exposure lifecycle UI remains a future iteration; this Console release establishes shared settings and accurately reflects the current capability foundation.

Release history is preserved in CHANGELOG.md.
