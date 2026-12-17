AMA CONSOLE v0.7.50 — SHARED DISCOVERY SETTINGS SYNCHRONIZATION

PACKAGE CONTENTS (all at ZIP root)
- index.html
- console-config.js (readable private-LAN config; preserved byte-for-byte from v0.7.49)
- README.txt
- CHANGELOG.md

REQUIRED NAS BASELINE
- AMA NAS Service v0.9.5. Deploy and verify the NAS update before this Console package.

DEPLOYMENT
1. Back up the current `/volume1/web/myama/index.html` and `console-config.js`.
2. Extract this ZIP.
3. Replace both `index.html` and `console-config.js` together in `/volume1/web/myama/`.
4. Do not mask or edit the supplied private-LAN configuration values unless the live API URL/key have intentionally changed.
5. Hard-refresh the Console with Ctrl+F5.
6. Open Intelligence > Discovery & Classification and check the Modes Switches exclusion.
7. Open Device Management > Discovery > Stage 1A > Special Category Exclusions. The Modes Switches checkbox must match Intelligence.
8. Confirm the Discovery settings status reports that shared settings loaded from AMA NAS.
9. In Step 2C, change one device's Reviewed checkbox, allow the save to complete, then reload and confirm the selection persists.

WHAT CHANGED
- Removes the all-or-nothing behavior from legacy settings migration: each local legacy setting is migrated separately, so one failed migration cannot block current shared Discovery settings.
- Adds clear per-key retry handling and retains failed legacy values locally.
- Preserves Step 2C layout, Primary Device Type mapping, Reviewed interaction, automatic capability support status, and Contact Sensor support state from v0.7.49.

ROLLBACK
Restore both backed-up files together. The NAS settings data remains NAS-owned and is not modified by this Console-only rollback.
