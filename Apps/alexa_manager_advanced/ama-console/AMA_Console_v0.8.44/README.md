# AMA Console v0.8.44 — Intelligence Cards and rule authority

## Package contents
- `index.html` — complete AMA Console website.
- `README.md` — deployment instructions.
- `CHANGELOG.md` — release history.

## Deploy
1. Back up the current AMA Console `index.html` in the Synology Web Station `myama` document root.
2. Extract this ZIP. The three files are located directly at the ZIP root; there is no enclosing folder.
3. Replace the live `index.html` with the included file. Preserve the existing live configuration file unchanged.
4. Hard-refresh the Console (Ctrl+F5).
5. Review the Intelligence Preparation Cards, their Device Management Step 2A/2B/2C consumers, and Discovery exclusion defaults.

## Scope of v0.8.43
- Establishes reusable CSS standards for Sections, Subsections, Cards, and functional Panels.
- Groups the three Control Center result components inside one Results Panel; Operational Status and Recent Activity remain independent Panels.
- Combines Discovery & Classification into one Intelligence Overview navigation Card.
- Standardizes all expandable Card/Panel carets: blue, left-aligned, and state-indicating.
- Adds compact navigation shortcuts to Intelligence Subsections.
- Documents the approved naming principles inside Identity → Naming.
- Removes one unnecessary nested Card around the Platform Capability & Implementation Matrix.
- Does not modify tables, existing operational Panel outputs, APIs, data structures, or naming execution logic.
- Console-only release. NAS Service and Hubitat Parent are unchanged.

## Rollback
Restore the backed-up `index.html`.


### v0.8.43 structure notes
- Intelligence order now begins Overview → Platform Readiness → Discovery & Classification.
- Platform Capability & Implementation Matrix is now a Card within Platform Readiness.
- Ongoing Management remains in place for post-setup renaming, cleanup, reconciliation, and one-off upkeep.
- Parent device access maintenance is now located in Ongoing Management rather than Monitoring & Analysis.


## v0.8.44 Intelligence Cards
Preparation rules are documented in three Intelligence Cards and consumed by Device Management Steps 2A/2B/2C. The ordered Primary Device Type rules and driver Classification defaults are stored in the existing AMA NAS Console Settings store. Discovery app-prefix exclusions use the device-name prefix convention (`APP - `), not Hubitat app ownership.


## Scope of v0.8.44
- Establishes Intelligence as the policy authority for Discovery exclusions and Preparation classification, Primary Device Type, and functionality/readiness rules.
- Adds three Preparation Intelligence Cards mapped to Device Management Steps 2A, 2B, and 2C.
- Adds ordered, editable Primary Device Type rules; manual per-device overrides remain highest priority.
- Moves Discovery exclusion and special-category configuration ownership to Intelligence; Device Management now consumes the shared settings and links back to their cards rather than duplicating controls.
- Adds default-on application-prefix exclusions for `THIPL - `, `ZMA - `, `WOL - `, and `ECHOS - ` device names.
- Console-only release; NAS settings persistence and Hubitat Parent interfaces are unchanged.
- Adds explicit rule-to-consumer identifiers for Identity and Approval & Exposure Cards and their Device Management steps; documents current override authority and scope in Exceptions & Overrides.
