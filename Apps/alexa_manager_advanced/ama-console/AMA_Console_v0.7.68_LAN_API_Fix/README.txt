AMA CONSOLE v0.7.68 — LAN API ROUTING FIX

PURPOSE
The Console is hosted and used on the home LAN at http://myama. This release sends browser API requests directly to the AMA NAS LAN API at http://192.168.1.23:4100/api instead of hairpinning through https://alexa.e-wiz.com. The NAS remains the sole source of Console data and settings.

WHAT CHANGES
- Console API traffic: browser -> 192.168.1.23:4100 -> AMA NAS.
- External Alexa account linking and Smart Home directives continue to use the public HTTPS domain.
- Legacy special-category settings are normalized before migration, avoiding invalid_special_categories_includeModeSwitches.
- NAS code, Docker configuration, .env, data/, Amazon authentication, and persisted inventories are not modified.

DEPLOYMENT
1. Back up `/volume1/web/myama/index.html`, `console-version.js`, and `console-config.js`.
2. Extract this package and copy `index.html` and `console-version.js` into `/volume1/web/myama/`, replacing those two files.
3. Preserve the existing `console-config.js` and its API key. Run `sh patch-local-api.sh` from the extracted package directory on the NAS, or make the single apiBase change in the existing config: `apiBase: 'http://192.168.1.23:4100/api'`. The patch script creates a timestamped backup and changes only apiBase.
4. Open `http://myama` and hard-refresh with Ctrl+F5. Confirm footer version v0.7.68.
5. In Firefox Network, Console API GET requests should now show domain `192.168.1.23` and should no longer generate the six slow public-domain OPTIONS requests.

IMPORTANT
Do not replace `console-config.js` with a generic config file. The existing file contains the private API key and must be preserved. The NAS API already allows the `http://myama` CORS origin and is bound to `192.168.1.23:4100`; no NAS rebuild or restart is required.

ROLLBACK
Restore the three backed-up Console files. No NAS rollback is necessary.
