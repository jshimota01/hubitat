AMA Console v0.5.0 — Inventory lifecycle overview and Discovery usability

PACKAGE CONTENTS
- index.html: replace the existing Synology Web Station file at web/myama/index.html.
- console-config.js: unchanged configuration file; retain the existing NAS copy.

CHANGES IN v0.5.0
- Potential Inventory now opens to a three-stage Guided Enrollment overview: Discovery, Preparation, and Exposure.
- Each lifecycle stage opens its own workspace; the former left-side step list and title-only Continue behavior are removed.
- Preparation and Exposure workspaces display the corresponding records reported by the AMA Parent and Amazon inventory.
- Sort indicators are visible beside every sortable Discovery column; the active direction is highlighted.
- Discovery Type column no longer dumps every device capability. With All device types selected it shows the driver type; with a specific filter selected it shows only matching capabilities.
- The selected-device capability summary follows the same filter and does not expose the entire capability list.
- Existing Inventory, Policies, Operations, API configuration, and Hubitat/AMA data contracts are preserved.

INSTALLATION
1. Back up the current web/myama/index.html.
2. Replace only web/myama/index.html with this package's index.html.
3. Keep the existing console-config.js unchanged.
4. Refresh the Console with Ctrl+F5.

This package is not deployed to the NAS.
