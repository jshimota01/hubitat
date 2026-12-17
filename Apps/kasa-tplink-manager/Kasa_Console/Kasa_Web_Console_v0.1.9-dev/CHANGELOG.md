# Kasa Web Console v0.1.9-dev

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
