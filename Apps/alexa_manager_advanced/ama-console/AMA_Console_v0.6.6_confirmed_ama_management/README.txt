AMA Console v0.6.5 — correct management classification and status styling


WHAT CHANGED IN v0.6.5
- Corrected the provisional Managed classification. A non-empty managementRecords entry by itself no longer makes a device Managed; the record must contain an explicit Managed status, meaningful preparation state/data, an Alexa-facing name, or an actual Amazon exposure observation. An explicit Primary Status supplied by AMA remains authoritative.
- Reused the same management-state test for the Managed count, lifecycle labels, and Device Management status filtering so the totals and visible rows stay consistent.
- Changed Primary Status labels to lightweight text buttons: Managed is light blue, Eligible is green, Excluded and not-evaluated states are grey/white, Attention Required is red, and Conflict is amber.
- Kept the existing fixed Primary Status sort order and name tie-breaker.

PACKAGE CONTENTS
- index.html: replace the existing Synology Web Station file at web/myama/index.html.
- console-config.js: unchanged private-LAN API configuration; retain the existing NAS copy.

WHAT CHANGED IN v0.6.4
- Fixed the underlying Primary Status sort mismatch: the table displayed a device as Managed when it had an exposure record, but the sort key previously checked only preparation records and could classify that same row as Eligible or Excluded. Sorting and display now use one shared Primary Status resolver, including exposure-only management records. Status groups use a fixed order and device name as the tie-breaker.
- Added Light - Dimmable as a third distinct Light classification, alongside Light - Color Temperature (CT) and Light - RGBW / Color.
- Added Switch - Relay and Tile as separate primary device types.
- Alphabetized the Primary Device Type dropdown options.
- Added Switch - Relay and Tiles to Discovery Requirements as separate categories. Both are excluded in the default configuration; users can opt in. Restoring defaults keeps them excluded. Existing saved Discovery Requirement choices are preserved, and the new categories start unchecked when no prior selection exists.

WHAT CHANGED IN v0.6.2
- Replaced the technical Device Type column with Primary Device Type in both Discovery and the unified Device Management inventory.
- Added Intelligence > Primary Device Types. It lists the actual Hubitat driver types found in the live inventory, the union of capabilities reported for each driver, and the number of devices using it.
- Each driver has a suggested primary type inferred from its driver name and capabilities, including Motion, Contact, Presence, Temperature, and Humidity sensor distinctions; THIPL drivers default to Temperature Sensor. Light classifications distinguish CT (Color Temperature) and RGBW / Color, and Dimmer is a separate type. The suggestion is clearly distinguished from an explicit assignment. Choose a type and it is applied immediately and saved automatically in this browser; no Save button is needed.
- Primary type mappings are applied consistently to the Discovery and Device Management lists. The original driver name and full capabilities remain available in the row/detail information and mapping table.
- Explicit primary type assignments are saved in this browser's local storage for this prototype. They are not yet written to Hubitat or the AMA service, and will not automatically follow the user to another browser or computer.
- Corrected Primary Status sorting to use a fixed status-group priority (Managed, Eligible, Conflict, Attention Required, Excluded, Not Yet Evaluated), with device name as the stable secondary sort. Clicking Primary Status keeps this consistent grouping rather than reversing the groups.
- Preserved the existing navigation, Control Center, inventory lifecycle, Discovery Requirements, API configuration, and snapshot integration.

IMPORTANT DATA NOTES
- The current Console snapshot does not necessarily provide every proposed evaluation field. When AMA does not supply a Primary Status, Reason, or issue list, the interface uses a provisional status based on meaningful preparation state, actual Amazon exposure observations, and Discovery Requirements. A managementRecords object existing by itself is not proof that a device is Managed.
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


Version 0.6.4 changes
- Expanded Intelligence > Discovery Requirements to include the current primary device taxonomy: separate dimmable, CT, and RGBW/color lights; specific sensor categories; separate Buttons and Controllers; Switch - Relay; and Garage Door Openers.
- Removed the broad Sensors (general) category.
- Added Garage Door Opener as a Primary Device Type and discovery category.
- Added Include Tiles under Additional Device Criteria, unchecked by default; Tiles are not controlled by the general virtual-device checkbox.
- Migrates older saved Discovery Requirements to the expanded category defaults while keeping Switch - Relay excluded and Tiles unchecked.
