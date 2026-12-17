Kasa Web Console v0.1.30-dev deployment

Deploy index.html, app.js, version.js, styles.css, and favicon.ico to /volume1/web/mykasa/.

version.js is the single authoritative Console runtime version source. The sidebar and footer read it, and it supplies the app.js cache-busting value. Do not add separate version literals to index.html or app.js.

The fixed Hubitat Parent API URL remains http://192.168.1.36/apps/api/1030. The Console API base URL remains http://mykasa:4180.

Deploy the matching NAS API v0.2.4-dev package for the independent authentication workflow support. No Hubitat Parent code change is required for this Console release.
