AMA Console v0.4.8 — Policies lifecycle organization

Website-only update based on v0.4.7.

Policies page changes:
- Keeps the page heading as “Policies”.
- Renames the requirements tab to “Policy Requirements”.
- Orders the primary policy cards to match the AMA lifecycle: Discovery Requirements, Preparation Requirements, Exposure and Approval Requirements.
- Renames the former Selection Requirements editor and its user-facing references to Discovery Requirements. Existing internal function names, element IDs, and saved preference keys are retained to avoid breaking behavior.
- Moves Ongoing Management and Exceptions and Overrides into a separate Policy Administration section beneath the primary lifecycle requirements.

The Discovery Requirements editor remains functional and continues to control Potential Inventory eligibility. No server, Hubitat, API configuration, or other Console page behavior is intentionally changed.

Install: replace web/myama/index.html with website/index.html. Keep the existing console-config.js and all NAS/Hubitat files unchanged. Hard-refresh the browser (Ctrl+F5).
