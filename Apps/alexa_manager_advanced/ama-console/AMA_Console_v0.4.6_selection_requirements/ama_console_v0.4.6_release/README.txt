AMA Console v0.4.6 — Selection Requirements

Website-only update based on v0.4.5.

Install:
1. Extract website/index.html.
2. Replace /volume1/web/myama/index.html (web/myama/index.html in File Station).
3. Keep the existing console-config.js unchanged. The copy included here is supplied only for reference; do not replace it.
4. Reload http://myama/ with Ctrl+F5.

Changes:
- Policies tab now contains Selection Requirements as its editable policy section.
- Select device categories that qualify for Potential Inventory. A device qualifies when it matches at least one selected category; categories overlap intentionally.
- Additional criteria independently control virtual devices and other/unclassified devices.
- All categories, virtual devices, and unclassified devices are included by default, preserving the current broad discovery view until the user chooses otherwise.
- Potential Inventory explicitly states that it is based on active Selection Requirements.
- Policy evaluation reports eligible candidates, excluded candidates, and the pre-policy candidate total.
- Changes immediately reevaluate Potential Inventory without deleting or modifying the underlying Hubitat discovery records, preparation records, or Amazon exposure observations.
- Policies are saved in this browser's local storage. This is deliberately simple for the private single-user Console; the setting is browser-specific and is not written back to Hubitat or NAS.

No NAS rebuild or Hubitat app update is required.
