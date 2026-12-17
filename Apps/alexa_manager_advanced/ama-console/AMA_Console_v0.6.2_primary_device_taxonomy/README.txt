AMA Console v0.6.2 — expanded primary device taxonomy and status sort correction

PACKAGE CONTENTS
- index.html: replace the existing Synology Web Station file at web/myama/index.html.
- console-config.js: unchanged private-LAN API configuration; retain the existing NAS copy.

WHAT CHANGED IN v0.6.2
- Replaced the technical Device Type column with Primary Device Type in both Discovery and the unified Device Management inventory.
- Added Intelligence > Primary Device Types. It lists the actual Hubitat driver types found in the live inventory, the union of capabilities reported for each driver, and the number of devices using it.
- Each driver has a suggested primary type inferred from its driver name and capabilities, including Motion, Contact, Presence, Temperature, and Humidity sensor distinctions; THIPL drivers default to Temperature Sensor. Light classifications distinguish CT (Color Temperature) and RGBW / Color, and Dimmer is a separate type. The suggestion is clearly distinguished from an explicit assignment. Choose a type and it is applied immediately and saved automatically in this browser; no Save button is needed.
- Primary type mappings are applied consistently to the Discovery and Device Management lists. The original driver name and full capabilities remain available in the row/detail information and mapping table.
- Explicit primary type assignments are saved in this browser's local storage for this prototype. They are not yet written to Hubitat or the AMA service, and will not automatically follow the user to another browser or computer.
- Corrected Primary Status sorting to use a fixed status-group priority (Managed, Eligible, Conflict, Attention Required, Excluded, Not Yet Evaluated), with device name as the stable secondary sort. Clicking Primary Status keeps this consistent grouping rather than reversing the groups.
- Preserved the existing navigation, Control Center, inventory lifecycle, Discovery Requirements, API configuration, and snapshot integration.

IMPORTANT DATA NOTES
- The current Console snapshot does not necessarily provide every proposed evaluation field. When AMA does not supply a Primary Status, Reason, or issue list, the interface uses a transparent provisional status based on existing management records and Discovery Requirements.
- Suggested primary types are UI-side inferences from reported Hubitat driver names and capabilities. They are not authoritative Hubitat classifications. Review and explicitly assign the type that best describes the driver's primary purpose in this environment.
- A single driver can be used by devices with different purposes. This first prototype assigns a type at the driver level; a future per-device override can be added if the live environment demonstrates that it is needed.
- Capabilities remain the underlying evidence for eligibility and compatibility. Primary Device Type is a consistent user-facing classification and does not replace capability evaluation.
- This is a GUI prototype. It does not implement new Hubitat app behavior, device preparation commands, naming writes, conflict resolution actions, or new server-side evaluations.

INSTALLATION
1. Back up the current web/myama/index.html.
2. Replace only web/myama/index.html with this package's index.html.
3. Keep the existing console-config.js unchanged.
4. Refresh the Console with Ctrl+F5.

This package is not deployed to the NAS. Review it in a test copy before replacing the current Console.
