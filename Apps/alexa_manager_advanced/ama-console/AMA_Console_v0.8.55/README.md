# AMA Console v0.8.55 — Stage-scoped Discovery inventory

## Deploy
1. Back up the live Console `index.html`.
2. Extract this ZIP and replace the live `index.html` with the included file.
3. Hard-refresh the Console (Ctrl+F5).
4. Open Device Management → Discovery.

## Changes
- Discovery 1A applies Device Label/Name and Device Type exclusions.
- Discovery 1B applies selected Hubitat capabilities to the 1A survivors.
- The Discovery inventory table follows the selected 1A/1B subsection.
- The left navigator displays the cumulative Discovery waterfall and updates its counts after Intelligence settings change.
- Preparation starts from the Discovery 1B survivor set.
- All Hubitat Inventory retains all source devices and reports accurate exclusion reasons.
- Clear All Filters clears transient filters without changing saved policies, selections, assignments, approvals, or the selected subsection.
- Search remains limited to Device Label and Device Name.
- Console-only update; NAS Service and Hubitat Parent are unchanged.


Current release: v0.8.55. Preparation navigator search now targets the open subsection; Step 2C searches device identity, Hubitat capabilities, primary function, and additional Alexa function names.
