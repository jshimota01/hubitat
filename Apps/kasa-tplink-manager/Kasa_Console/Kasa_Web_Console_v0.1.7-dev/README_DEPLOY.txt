Kasa Web Console v0.1.7-dev deployment

1. Back up the existing Web Station files.
2. Extract this package.
3. Copy index.html and app.js to /volume1/web/mykasa/ and replace those two files only.
4. Leave styles.css unchanged.
5. Keep the existing http://mykasa hostname and API origin http://mykasa:4180 unchanged.
6. Close existing Console tabs and reopen http://mykasa. Use Ctrl+F5 for a hard refresh.

This is a Console-only update. Do not rebuild/restart the NAS API container and do not change Hubitat Parent or child drivers.
