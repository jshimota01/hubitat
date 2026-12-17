# AMA Console v0.8.43 — presentation consistency pass

## Package contents
- `index.html` — complete AMA Console website.
- `README.md` — deployment instructions.
- `CHANGELOG.md` — release history.

## Deploy
1. Back up the current AMA Console `index.html` in the Synology Web Station `myama` document root.
2. Extract this ZIP. The three files are located directly at the ZIP root; there is no enclosing folder.
3. Replace the live `index.html` with the included file. Preserve the existing live configuration file unchanged.
4. Hard-refresh the Console (Ctrl+F5).
5. Review the Section/Subsection framing, Intelligence Overview shortcuts, Discovery Cards, and Identity → Naming Card.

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
