# AMA Console v0.8.46 — Device Management navigator and funnel counts

## Package contents
- `index.html` — complete AMA Console website.
- `README.md` — deployment instructions.
- `CHANGELOG.md` — release history.

## Deploy
1. Back up the current AMA Console `index.html` in the Synology Web Station `myama` document root.
2. Extract this ZIP. The three files are located directly at the ZIP root; there is no enclosing folder.
3. Replace the live `index.html` with the included file. Preserve the existing live configuration file unchanged.
4. Hard-refresh the Console (Ctrl+F5).
5. Open Device Management. The vertical navigator starts the session at Discovery and displays current device counts through the workflow.

## Scope of v0.8.45
- Adds a vertical, presentation-only Device Management navigator.
- Shows counts for the complete Hubitat source inventory, Discovery eligible devices, Preparation-ready devices, Identity survivors, approved devices, and confirmed Alexa exposures.
- Adds one shared Device Management search field that carries the same query into existing stage-specific device lists.
- Clears temporary Device Management search and pagination state on a fresh entry and returns to Discovery.
- Preserves saved device decisions, approvals, exposure records, Intelligence rules, and the existing workflow execution logic.
- Console-only release. NAS Service and Hubitat Parent are unchanged.

## Rollback
Restore the backed-up `index.html`.

## v0.8.46 hotfix
This release corrects top-level workspace visibility. The Device Management grid layout is now activated only when its workspace is active, allowing Intelligence and other sections to display independently.
