# AMA Console v0.8.52 — User-owned prefix exclusions

## Deploy
1. Back up the live Console `index.html`.
2. Extract this ZIP and replace the live `index.html` with the included file.
3. Hard-refresh the Console (Ctrl+F5).
4. Open Intelligence → Discovery & Classification → Exclusions.

## Changes
- Prefix exclusions are user-authored records only. No starter/default records are generated.
- If the NAS setting is absent, the Console loads an empty list; it does not seed `Mode - ` or `Alexa - `.
- Intelligent Defaults does not overwrite user-managed prefix rules.
- Prefix matching uses Device Label first, falling back to Device Name only when the label is blank. Matching is case-insensitive and anchored at the beginning.
- The UI no longer claims a change was saved merely because the table was rendered. Save success requires PATCH followed by a fresh GET that matches the submitted value.
- A failed verification is clearly reported as unverified.

## Validation
JavaScript syntax and ZIP integrity are checked during packaging. Live NAS persistence must still be tested after deployment.

Console-only release. NAS Service and Hubitat Parent are unchanged.

## Rollback
Restore the backed-up `index.html`.
