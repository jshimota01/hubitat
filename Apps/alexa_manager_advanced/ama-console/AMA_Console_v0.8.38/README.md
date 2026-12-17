# AMA Console v0.8.36 — Exposure exclusion consistency and Step 2C sorting

## Package contents
- `index.html` — complete AMA Console website.
- `README.md` — deployment instructions.
- `CHANGELOG.md` — release history.

## Deploy
1. Back up the current AMA Console `index.html` in the Synology Web Station `myama` document root.
2. Extract this ZIP. The three files are located directly at the ZIP root; there is no enclosing folder.
3. Replace the live `index.html` with the included file. Preserve the existing live configuration file unchanged.
4. Hard-refresh the Console (Ctrl+F5).
5. Open Device Management → Discovery. Confirm that the AMA exclusion count includes all AMA ownership evidence and that registered AMA devices are absent from the working inventory.
6. Open Preparation → Step 2C. Confirm that each of the three column headings sorts the device list and that the additional-capability details remain paired with their device.

## Changes in v0.8.36
- Discovery and Step 3B now use the same AMA exposure evidence. AMA registry records and Parent per-device exposure observations identifying AMA as owner are excluded at the start of the workflow.
- The exclusion summary uses the same evidence as the exclusion logic.
- Step 2C's three columns are sortable: Hubitat device identity, Primary Device Type, and Alexa compatibility/readiness.
- The 2C summary explicitly identifies additional function declarations as capabilities belonging to the listed devices, not additional devices.
- Amazon household relationships remain independently checked. An exact name-only match without a Hubitat-to-Amazon relationship remains a hard-stop identity check, not proof of ownership.

## Scope
Console-only release. No NAS Service, Hubitat Parent, drivers, device records, or exposure records changed. Existing saved settings and review records are preserved.

## Rollback
Restore the backed-up `index.html`.

## Release v0.8.38

- Retains failed exposure status in the device lifecycle and provides an explicit, confirmed retry reset.
- Shows failure stage and details; failed devices cannot silently re-enter the exposure batch.

## Release v0.8.37
Parent Device Access Maintenance is available under Monitoring & Analysis > Monitoring. It requests a Parent registry/subscription rebuild through the NAS and displays the verification results. It does not alter approvals or Alexa exposure decisions.
