AMA Console v0.7.0 — NAS-local service connection

Built from the approved AMA Console v0.6.6 confirmed AMA management package. The existing interface, page structure, device lifecycle, policy controls, classifications, and management rendering are retained. The release changes the Console API destination to the local AMA NAS service at http://192.168.1.23:4100/api and improves offline/degraded-state handling.

Deploy index.html and console-config.js together into /volume1/web/myama. The console-config.js contains the existing private LAN AMA API key; keep the portal private to the LAN. No browser request is made to alexa.e-wiz.com, Amazon, or Hubitat.
