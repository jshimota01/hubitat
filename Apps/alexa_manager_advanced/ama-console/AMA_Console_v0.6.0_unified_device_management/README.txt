AMA Console v0.6.0 — unified device management and simplified Intelligence

PACKAGE CONTENTS
- index.html: replace the existing Synology Web Station file at web/myama/index.html.
- console-config.js: unchanged private-LAN API configuration; retain the existing NAS copy.

WHAT CHANGED
- Primary navigation is now Control Center, Device Management, Intelligence, and Monitoring & Analysis. Application settings remain at the gear.
- Control Center's existing Overview, Health, and Activity structure is retained.
- Device Management now uses a Dashboard and one unified Device Inventory. The inventory includes every discovered Hubitat device, whether eligible, excluded, already managed, or observed in Amazon.
- The unified inventory shows a concise Primary Status, Reason, and lifecycle position. Selecting a device opens its Hubitat Device Name, Hubitat Label, Alexa Device Name, capabilities, and issue details when supplied by AMA data.
- Multiple independent issues can be displayed in the selected-device detail area without creating duplicate device rows.
- Intelligence replaces Policies and is focused on rule configuration: Discovery Requirements, Preparation Requirements, Naming & Voice, Exposure & Approval, Ongoing Management, and Exceptions & Overrides.
- Discovery Requirements remain configurable and saved locally in the browser. Excluded devices remain visible in Device Inventory.
- Monitoring & Analysis replaces Operations. Monitoring and Maintenance remain; Reports now provides a simple inventory-wide reporting landing page with clear placeholders for evaluations not yet supplied by the current data contract.
- Existing API endpoints and the Hubitat/NAS snapshot integration are retained. No Hubitat app, NAS service, or API behavior was changed.

IMPORTANT DATA NOTES
- The current Console snapshot does not necessarily provide every proposed evaluation field. When AMA does not supply a Primary Status, Reason, or issue list, the interface uses a transparent provisional status based on existing management records and Discovery Requirements, and explains when detailed evaluation data is not yet available.
- The voice-conflict report is intentionally shown as pending rather than inventing a result. Relationship-based voice evaluation requires evaluation data from AMA.
- This is a GUI prototype. It does not implement new device preparation commands, naming writes, conflict resolution actions, or new server-side evaluations.

INSTALLATION
1. Back up the current web/myama/index.html.
2. Replace only web/myama/index.html with this package's index.html.
3. Keep the existing console-config.js unchanged.
4. Refresh the Console with Ctrl+F5.

This package is not deployed to the NAS.
