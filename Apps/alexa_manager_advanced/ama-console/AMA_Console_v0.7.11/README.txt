AMA Console v0.7.11

Incremental update from v0.7.10. Preserves the existing Console design, navigation, API configuration, and live NAS/Hubitat integration.

Changes:
- Renames the former Hubitat Discovery Requirements editor to Hubitat Discovered Device Filter. It now controls presentation and availability, not discovery itself.
- Keeps the complete live Hubitat inventory as the discovered dataset; the Hubitat count updates from each live snapshot.
- Makes Available count devices that pass the presentation filter and are not already managed by AMA. Managed devices are excluded from Available.
- Adds explicit Echo Devices, Tiles, and Group Devices filter controls, while retaining the existing capability categories and virtual/unclassified controls.
- Keeps Echo Devices separate from ordinary Hubitat devices. Echo Devices and Tiles default to excluded; existing category defaults are otherwise preserved.
- Device Inventory normally displays only devices passing the presentation filter.
- Adds “Show devices hidden by presentation filter” beside the status selector. It bypasses the filter for this view only and does not change saved filter settings.
- Filter changes immediately refresh the Overview counts and Device Inventory presentation using the current live snapshot.
- Preserves the full underlying inventory records; presentation filtering does not delete or prevent discovery of devices.

DEPLOYMENT
- Deploy index.html to the existing myama Web Station document root.
- Preserve the existing console-config.js exactly; it contains the current private AMA API configuration.
- No NAS service rebuild or Hubitat Parent update is required for this Console-only release.
- Keep the current NAS .env, data/, and service configuration untouched.

ROLLBACK
- Restore the previous index.html from the v0.7.10 package. Keep console-config.js unchanged.
