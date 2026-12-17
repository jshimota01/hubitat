Kasa Web Console v0.1.2-dev — UPDATE PACKAGE

Replace ONLY this file in the existing Web Station document root:
  /volume1/web/mykasa/app.js

Leave index.html and styles.css unchanged. Do not move any files into Docker.

Open the Console at:
  http://mykasa/

The frontend calls the API at:
  http://mykasa:4180

The API must be updated to v0.1.2-dev for cross-origin CORS and credentialed session handling.
