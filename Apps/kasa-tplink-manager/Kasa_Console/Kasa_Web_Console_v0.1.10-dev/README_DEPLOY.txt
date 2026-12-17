Kasa Web Console v0.1.10-dev deployment

1. Back up the current Web Station index.html and app.js.
2. Extract this package.
3. Copy index.html and app.js to /volume1/web/mykasa/ and replace those two files only.
4. Leave styles.css, NAS API files, .env, data/, config/, Docker Compose, and Hubitat apps/drivers unchanged.
5. Keep the existing http://mykasa hostname and API origin http://mykasa:4180 unchanged.
6. Close existing Console tabs and reopen http://mykasa. Use Ctrl+F5 for a hard refresh.

This is a Console-only update. Do not rebuild or restart the NAS API container.

Status note: NAS status reflects successful snapshot/API availability; Hubitat Parent status reflects the Parent connection state. The Console currently has no dedicated Universal Driver runtime-health feed. Its dot remains red until the Console receives an explicit online/healthy driver report; this is not proof that the driver is offline.
