AMA Console v0.4.3 — Operational Status grouping

Replace ONLY web/myama/index.html with website/index.html.
Leave console-config.js unchanged. No NAS service rebuild, Hubitat Parent update, or child-app changes are required.

Changes:
- Groups Hubitat, Synology NAS, and Amazon under Core connections (expanded by default).
- Separates InfluxDB under Supporting services (collapsed by default).
- Groups the four Parent-managed child apps under AMA support modules, summarized as 4 OF 4 READY (collapsed by default).
- Makes all three groups expandable/collapsible in both Control Center Overview and Health.
- Retains the existing live snapshot API and device inventory behavior.
