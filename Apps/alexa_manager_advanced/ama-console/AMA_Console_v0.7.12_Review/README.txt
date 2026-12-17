AMA Console v0.7.12 — Discovery Filter Integration Review

Incremental Console-only update based on v0.7.11.

CHANGES
- Renames the Overview inventory metric to HUBITAT DEVICES.
- Shows the complete discovered Hubitat device count and the count passing the saved presentation filter (for example, “168 of 202 Usable”).
- Evaluates presentation filtering against the complete discovered inventory, not only otherwise-unmanaged devices.
- Keeps Available distinct: devices that pass the filter and are not already managed by AMA.
- Updates the Intelligence card terminology: “Show All Device Types”, collapsible Types settings, and “Categories” for Echo Devices, Tiles, Group Devices, Virtual Devices, and Other / Unclassified Devices.
- Remembers whether the Types section is expanded or collapsed in this browser.
- Filter changes continue to reevaluate the current snapshot immediately; no discovery scan is triggered.
- Device Inventory continues to hide filtered devices unless “Show devices hidden by presentation filter” is enabled for inspection.
- Preserves the full discovered inventory and the existing console-config.js.

SCOPE / SAFETY
- Console-only. No Hubitat Parent app, NAS service, API contract, Primary table, or discovery scan implementation changes.
- Existing browser-saved filter settings are retained. New labels do not reset them.
- Existing console-config.js is included unchanged from v0.7.11.

DEPLOYMENT
- Review index.html locally before deployment.
- If approved, deploy index.html to the existing myama Web Station document root.
- Preserve the live console-config.js, .env, NAS data/, and service configuration.
- No container rebuild is required.

ROLLBACK
- Restore index.html from AMA_Console_v0.7.11.zip. Leave console-config.js unchanged.
