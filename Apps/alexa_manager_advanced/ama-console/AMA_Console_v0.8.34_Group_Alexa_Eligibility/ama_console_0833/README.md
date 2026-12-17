AMA Console v0.8.34 — independent Group and Alexa-named eligibility

Package contents
- index.html — complete AMA Console website.
- README.md — deployment instructions.
- CHANGELOG.md — release history.

Deploy
1. Back up the current AMA Console index.html in the Synology Web Station myama document root.
2. Extract this ZIP.
3. Replace index.html with the included index.html. Preserve the existing live configuration file unchanged.
4. Hard-refresh the Console (Ctrl+F5).
5. Open Device Management → Discovery and review Stage 1A counts.

Changes in v0.8.34
- Group devices have a dedicated eligibility control. When Group Devices are allowed, the generic Other / Unclassified exclusion no longer silently removes them merely because groups have no Primary Device Type category.
- Alexa-named devices have a dedicated eligibility control. When Alexa-named Devices are allowed, the generic Other / Unclassified exclusion no longer silently removes them merely because they lack a Primary Device Type category.
- The dedicated Group and Alexa-named exclusion controls still take precedence when their respective checkboxes are checked.
- Virtual-device exclusion remains independent. An Alexa-named virtual device is still excluded when Virtual Devices is checked.
- Echo Devices exclusion remains separate and continues to target the configured Echos Speak device drivers.

Scope
- Console-only change. No NAS Service, Hubitat Parent, drivers, device records, or exposure records changed.
- Existing saved Stage 1 selections are preserved.

Rollback
Restore the backed-up index.html.
