Kasa Web Console v0.1.1-dev — Web Station deployment

Destination:
  /volume1/web/mykasa/

Copy these three files into that existing Web Station document root:
  index.html
  app.js
  styles.css

The Console calls relative /api/... URLs and uses same-origin browser credentials.
Configure a Synology reverse proxy rule for the same hostname:
  Source: http(s)://mykasa.e-wiz.world/api/
  Destination: http://127.0.0.1:4180/api/

The proxy must support HTTP methods GET, POST, PUT and streaming responses (Server-Sent Events) for /api/stream. Preserve the /api/ path when forwarding.

Do not put Docker files, .env, data, or config in the Web Station document root.
Do not copy the Console files into the Docker project.
