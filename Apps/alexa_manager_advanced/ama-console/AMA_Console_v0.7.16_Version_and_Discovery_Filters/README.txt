AMA CONSOLE v0.7.15 — INVENTORY STATUS AND LOADING FIX

FILES
- index.html — updated Console page; deploy this file.
- console-config.js — compatibility copy of the prior private-LAN settings, included so the release is a complete two-file Console deliverable.

IMPORTANT
Preserve the currently deployed console-config.js and its credentials. Do not overwrite it unless you have confirmed its apiBase and apiKey are the live values already in use. The config file is supplied for completeness and to make the required two-file structure explicit.

CHANGES
- HUBITAT DEVICES headline now reports the full discovered inventory count.
- Supporting line reports the Stage 1 usable count as “X of Y usable”, plus exclusions.
- When direct Hubitat refresh is stale/unavailable, the loading indicator changes to a static attention indicator instead of spinning indefinitely.
- Keeps the v0.7.14 three-inventory views and independent API requests.

DEPLOYMENT
1. Back up the currently deployed index.html.
2. Replace index.html with this release.
3. Keep the existing console-config.js unchanged.
4. Hard-refresh the browser.
