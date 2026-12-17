# Kasa Web Console v0.1.10-dev

## v0.1.8-dev (included baseline)

- Overview now labels the network scan count as Discovered Devices in Range, with a direct bookmark link to Network Discovery settings.
- Replaces the misleading Hubitat reconciled metric with Hubitat Managed Currently, counting discovered devices matched to existing Hubitat records.
- Ready for Installation now counts only authenticated Parent inventory records with AVAILABLE status and no existing Hubitat owner/name.
- Discovery Status now presents four distinct stages: IP Discovery, Protocol & Ownership, Authentication, and Naming.
- Adds a last IP discovery timestamp and a Refresh Discovery action that starts a new NAS network discovery scan.
- Improves typography, contrast, card density, and responsive layout through local CSS overrides in index.html. Existing styles.css is not modified.
- No NAS API, Hubitat Parent, driver, discovery protocol, authentication, or installation logic changed.


## v0.1.9-dev
- Removed Device Inventory from primary navigation and made the complete inventory block available at the bottom of every page.
- Moved Installation History, Recently Identified Devices, Latest Activity, and Management Event History into separate Monitoring & Diagnostics collapsible sections; all start collapsed.
- Made all eight Device Inventory columns sortable.
- Preserved existing discovery, authentication, reconciliation, installation, settings, and event data flows.

## v0.1.10-dev
- Removes the Overview Management connections panel and replaces the top-bar Live updates label with a Status button and three-dot status popup for NAS Console Service, Hubitat Parent, and Universal Driver.
- Moves the primary Discover Devices action from Overview to the Device Inventory header, replacing the former Run discovery control.
- Expands the Overview Discovery Status panel to the full content width.
- Moves IP observations from Discovery into a collapsed Monitoring & Diagnostics subsection.
- Makes sortable inventory headings visibly button-like and adds a sorting hint.
- Displays KLAP transport alongside the application protocol where deviceType identifies the legacy IoT or Smart protocol (for example, KLAP + IoT).
- Increases small supporting text sizes by approximately 10%.
- No NAS API, Hubitat Parent, driver, device-control, authentication, or installation behavior changed.
