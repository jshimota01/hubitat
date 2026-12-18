Kasa Web Console v1.3.0 deployment

Deploy index.html, app.js, version.js, styles.css, favicon.ico, and CHANGELOG.md to /volume1/web/mykasa/.

version.js is the single authoritative Console runtime version source. The sidebar and footer read it, and it supplies the app.js cache-busting value. Do not add separate version literals to index.html or app.js.

The fixed Hubitat Parent API URL remains http://192.168.1.36/apps/api/1030. The Console API base URL remains http://mykasa:4180.

This is a Console-only production release and bootstrap correction. Deploy all listed files together. No NAS API or Hubitat Parent code change is required.
