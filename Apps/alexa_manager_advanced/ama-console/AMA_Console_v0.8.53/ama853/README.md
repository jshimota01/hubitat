# AMA Console v0.8.53 — Discovery exclusion clarity

## Deploy
1. Back up the live Console `index.html`.
2. Extract this ZIP and replace the live `index.html` with the included file.
3. Hard-refresh the Console (Ctrl+F5).
4. Open Intelligence → Discovery & Classification.

## Changes
- Renamed `Default Exclusions` to `Device Label/Name Exclusions`.
- Renamed `Special Categories Exclusions` to `Device Type Exclusions`.
- Added live counts for each enabled device-type exclusion and the unique total excluded/remaining.
- Device Management search is deliberately limited to Device Label and Device Name.
- The left navigator search opens Discovery and applies the query to the inventory lists, including devices hidden by Device Type Exclusions.
- Existing prefix-rule persistence and label-first/name-fallback behavior are unchanged.
- No NAS Service or Hubitat Parent update is required.
