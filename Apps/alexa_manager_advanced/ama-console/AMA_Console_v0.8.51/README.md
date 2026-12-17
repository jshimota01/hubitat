# AMA Console v0.8.49 — Verified Exclusion persistence

## Deploy
1. Back up the live Console `index.html`.
2. Extract this ZIP and replace the live `index.html` with the included file.
3. Hard-refresh the Console (Ctrl+F5).
4. Open Intelligence → Discovery & Classification → Exclusions.

## Changes
- Every Console settings save now requires a successful PATCH followed by a fresh GET from AMA NAS.
- The Console compares each changed setting with the freshly returned value; only a match is reported as verified.
- Verification covers Discovery prefix rules and Special Categories, including Echos Speak Devices.
- A failed or mismatched read-back is reported as a persistence failure, not a successful save.
- The same verified-write behavior is used by all Console settings that share the common persistence helper.
- Existing v0.8.48 Echos Speak driver matching and v0.8.47 prefix-rule behavior are retained.

Console-only release. NAS Service and Hubitat Parent are unchanged.

## Rollback
Restore the backed-up `index.html`.


# AMA Console v0.8.51 — Label-first Discovery prefix exclusions

Discovery prefix exclusions now evaluate the Hubitat Device Label when it is nonblank, falling back to Device Name only when the label is empty or whitespace. Matching remains case-insensitive and anchored at the beginning of the selected field. This release is based on v0.8.49 and does not alter its PATCH plus fresh-GET persistence verification.

Deploy by backing up the live Console `index.html`, replacing it with the included `index.html`, and hard-refreshing the Console. Console-only release; no NAS Service or Hubitat Parent update is required.
