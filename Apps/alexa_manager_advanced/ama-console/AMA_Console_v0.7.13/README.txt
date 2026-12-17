AMA CONSOLE v0.7.13 — DIRECT INVENTORY AND STAGE 1 EXCLUSIONS

CHANGES
- Uses NAS-owned direct Hubitat inventory as the complete discovery source instead of treating the Parent candidate snapshot as the discovery gate.
- Adds the separate Stage 1 Hubitat Device Exclusions card: exact Echos Speak driver types, Tile in Hubitat Device Name or driver type, and Alexa in Hubitat Device Name. All three default enabled.
- Keeps all discovered devices in the NAS complete inventory; exclusion settings only affect the Stage 1 working set and recalculate immediately without another scan.
- Overview HUBITAT DEVICES shows the post-Stage-1 count and a clickable “excluded of found” summary.
- Stage 2 Types and Categories operate only on Stage 1 remaining devices. Echo, Tiles, and Alexa are not Stage 2 category options. Group, Virtual, and Other/Unclassified remain Stage 2 categories.
- Existing Parent snapshot data is merged by Hubitat ID to retain capabilities, management records, and Amazon observations where available.
- Hubitat Label / Device Name are translated from the raw API fields; raw data and optional room fields are retained by the NAS.

FILES
- index.html: deploy to the existing Web Station document root for http://myama/.
- console-config.js: included unchanged for package completeness; preserve the currently deployed file and its credentials.

DEPLOYMENT
1. Back up the currently deployed index.html.
2. Deploy index.html to the existing myama document root.
3. Do not overwrite the live console-config.js.
4. Deploy and restart NAS Service v0.8.4 before opening this Console version.
5. Open http://myama/ and verify the direct inventory count, Stage 1 exclusion summary, and Stage 2 evaluation.

ROLLBACK
Restore the prior index.html. Leave console-config.js, NAS .env, and NAS data/ untouched.
