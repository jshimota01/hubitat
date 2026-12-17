AMA Console v0.8.35 — existing exposure exclusion and Amazon verification

Package contents
- index.html — complete AMA Console website.
- README.md — deployment instructions.
- CHANGELOG.md — release history.

Deploy
1. Back up the current AMA Console index.html in the Synology Web Station myama document root.
2. Extract this ZIP.
3. Replace index.html with the included index.html. Preserve the existing live configuration file unchanged.
4. Hard-refresh the Console (Ctrl+F5).
5. Open Device Management → Discovery and review Stage 1A counts. Confirm the new default-on exclusions for AMA-registered and explicitly Amazon-linked devices.

Changes retained from v0.8.34
- Group devices have a dedicated eligibility control. When Group Devices are allowed, the generic Other / Unclassified exclusion no longer silently removes them merely because groups have no Primary Device Type category.
- Alexa-named devices have a dedicated eligibility control. When Alexa-named Devices are allowed, the generic Other / Unclassified exclusion no longer silently removes them merely because they lack a Primary Device Type category.
- The dedicated Group and Alexa-named exclusion controls still take precedence when their respective checkboxes are checked.
- Virtual-device exclusion remains independent. An Alexa-named virtual device is still excluded when Virtual Devices is checked.
- Echo Devices exclusion remains separate and continues to target the configured Echos Speak device drivers.

Changes in v0.8.35
- Already registered AMA endpoints and explicitly Amazon-linked Hubitat devices are excluded from the initial Discovery working inventory by default.
- Exposure Status distinguishes an AMA registry record from confirmed Amazon household presence.
- An exact Amazon name match without an explicit relationship is flagged for identity verification and blocked from advancing; a name match alone is not treated as proof.
- Legacy Echo Skill detection remains as a defensive check.

Scope
- Console-only change. No NAS Service, Hubitat Parent, drivers, device records, or exposure records changed.
- Existing saved Stage 1 selections are preserved; the two new exclusions default to enabled when no prior value exists.

Rollback
Restore the backed-up index.html.
