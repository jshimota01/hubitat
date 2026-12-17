## v0.7.92 — Sortable inventory columns
- Added ascending/descending clickable sorting to every column in the Complete Hubitat Source Inventory table.
- Added ascending/descending clickable sorting to every column in the Amazon Household Devices table.
- Added ascending/descending clickable sorting to every column in the AMA Managed Endpoints table.
- Preserved the existing sort behavior in the Hubitat All Devices table.
- Sort state is retained across inventory refreshes; comparisons use locale-aware, case-insensitive natural sorting.
- Console-only change; no NAS, Parent, API, or persisted inventory behavior changed.

## v0.7.90
- Simplified Connections & Security to a read-only Console key reference plus the retained NAS `.env` listing.
- Rendered AMA_API_BASE, AMA_API_KEY, and AMA_INFLUX_TOKEN directly from the maintained Console source so they cannot appear missing from the Console's own inventory.
- Removed runtime credential/token, connection endpoint, and persistence-detail tables; removed the Environment Configuration Status column.
- Reordered Step 4A columns so Alexa Device Name precedes Final Review Decision.
- Removed redundant per-row Final Review Decision heading and explanatory text.
- Deferred Step 4B Exposure Inventory population until the user opens Step 4A.

## v0.7.89
- Completely removed the obsolete legacy child-app/module status block from Control Center Overview.
- Removed the legacy child-app status group from Control Center Health.
- Removed associated DOM update logic and status presentation; these legacy modules are no longer represented anywhere in the Console.
- Preserved core connection tests, device inventory, and operational workflows.

## v0.7.88
- Corrected Overview status: replaced misleading “Modules / 4 of 4 Installed” with “Legacy Child Apps / 0 of 4 Retired.”
- Replaced obsolete Health-page child-module installation reporting with an explicit retired status for all four legacy child app instances.
- Removed dependency on stale Parent `moduleStatus` values for module installation counts.
- Core connection health calculations and device inventory rendering are unchanged.

## v0.7.87
- Removes the separate `console-config.js` dependency; the current LAN API base and development API key are embedded directly in `index.html`, as requested.
- Keeps the Influx writer token available to the Health view from the same Console source.
- Replaces the metadata-only Connections & Security panel with visible actual values from the NAS runtime and persistent credential stores.
- Adds exact `.env` variable names/values, storage paths, token/session/callback contents, and production-transition actions.
- Makes the Approval table explicitly read-only for Alexa Device Name; assignment remains in Identity.
- Retains the Stage 03 Identity / Stage 04 Approval & Exposure workflow and existing device evaluation behavior.

## v0.7.85 — Release footer cache-bust and read-only Approval name
- Bumps the Console release source to **0.7.85** and adds a release-specific query string to `console-version.js` so browsers do not reuse a stale cached version file. The footer and document title continue to read from the single authoritative release source.
- Changes the Step 4A Alexa Device Name column to read-only text. Device names are established in Identity; Approval displays the resulting name for review and no longer offers an edit control.
- Preserves the consolidated Final Review Decision, device table, and existing evaluation logic.
- Console-only update; no NAS service, Hubitat Parent, API configuration, live data/, Amazon authentication state, or persisted inventory is modified.

## v0.7.84 — Identity / Approval layout corrections
- Intelligence navigation tabs now read **Identity** and **Approval & Exposure** without redundant stage numbers or dash prefixes.
- Preparation now advances with **Save & Continue to Identity**; Identity advances with **Save & Continue to Exposure**.
- Removed Step 3D from Identity. The Alexa Device Name and Final Review table now lives in Step 4A — Approval.
- Step 4A retains only the consolidated **Final Review Decision** status and explanation; the individual 2A–3C review lines and their Okay / Warning / Hard Stop statuses are no longer displayed.
- Step 4A table retains Hubitat Device Identity, Primary Device Type, Final Review Decision, and editable Alexa Device Name.
- Corrected approval wording to refer to **Identity**, not **Stage 03 Identity**.
- Ensured the approval table is populated when Stage 04 is opened.
- Console-only update; no NAS service, Hubitat Parent, API configuration, live data/, Amazon authentication state, or persisted inventory is modified.

## v0.7.82 — Correct Final Review hard-stop policy
- Final Review no longer treats 2C Functionality Review warnings or 2D Preparation Readiness warnings as automatic hard stops.
- These rows remain orange Warning indicators and the device decision becomes orange **Proceed — Ignore Warnings** when no true hard-stop condition exists.
- Red **Hard Stop — Cannot Proceed** remains reserved for an unassigned/unsupported Primary Device Type (2B) or unavailable Exposure Status (3A).
- Preserves the red rounded Hard Stop button styling from v0.7.81.
- Console-only update; no NAS service, Hubitat Parent, API configuration, or persisted data changes.

## v0.7.81 — Visible red Hard Stop status buttons
- Adds a global red pill treatment for `.status.bad`, matching the existing green Okay and orange Warning button shape.
- Step 3D Exposure Status now visibly renders **Hard Stop** inside a red rounded button rather than unstyled text.
- Step 3B Echo Skill / AMA unavailable exposure statuses also receive the red rounded button treatment.
- No decision logic, labels, startup code, NAS service, Hubitat Parent, API configuration, or persisted data changes.

## v0.7.80 — Exposure Status red pills and Step 3D hard-stop indicator
- Step 3B Exposure Status renders legacy Echo Skill ownership as a red status pill: **Unavailable - used by Echo Skill**.
- Step 3B Exposure Status renders existing AMA ownership as a red status pill: **Unavailable - in use by AMA**.
- Fixes the Step 3D review-line renderer to honor the severity argument; unavailable Exposure Status now displays a red **Hard Stop** pill instead of orange **Warning**.
- Other orange warnings remain orange and overridable. Existing hard-stop decision logic is unchanged.
- Preserves the complete Console startup scripts and the v0.7.79 startup recovery.
- Console-only update; no NAS service, Hubitat Parent, API configuration, or persisted data changes.

## v0.7.79 — Complete Console package recovery
- Repackages the complete v0.7.78 Console source, retaining all application scripts and startup functions.
- Corrects the defective v0.7.78 Red Exposure Status ZIP, which omitted a required inline application script.
- Retains red Exposure Status labels for legacy Echo Skill and existing AMA ownership.
- Retains Step 3D hard stops for unavailable exposure, missing or unsupported Primary Device Type, and unsupported functionality.
- No NAS service, Hubitat Parent, API configuration, or persisted data changes.

## v0.7.78 — Red Exposure Status ownership indicators
- Exposure Inventory now displays **Unavailable - used by Echo Skill** as a red status button.
- Exposure Inventory now displays **Unavailable - in use by AMA** as a red status button.
- The Step 3D Exposure Status line uses the same red **Hard Stop** button for either existing exposure owner.
- Exposure Status is Okay only when the device is genuinely Available; existing AMA exposure is no longer treated as available for a new exposure.
- Final Review hard-stop explanation identifies the specific exposure owner.
- Other warning override and hard-stop rules are unchanged.
- Console-only update; no NAS service or Hubitat Parent changes.

## v0.7.77 — Primary Device Type hard stops
- Step 3D now marks **2B · Primary Device Type** as a red **Hard Stop** when no Primary Device Type is assigned.
- A Primary Device Type whose Alexa support level is not `supported` is also a red **Hard Stop**.
- Either condition prevents the device from proceeding, regardless of overridable orange warnings.
- The Final Review Decision explains whether the type is missing or not yet supported.
- Existing hard stops for unsupported functionality and unavailable exposure ownership remain in force.
- Console-only update; no NAS service or Hubitat Parent changes.

## v0.7.76 — Red exposure hard stops for Echo Skill and AMA ownership
- Changes the Step 3D Exposure Status indicator from orange **Warning** to red **Hard Stop** whenever the device is already exposed and unavailable for new AMA exposure.
- Legacy Hubitat Echo Skill ownership now uses the red status style and retains the explicit label **Unavailable — Used by Echo Skill**.
- Existing AMA ownership now displays **Unavailable — Used by AMA** in red, with supporting text explaining that the device is already exposed through AMA and cannot be exposed again.
- Exposure Status is Okay only when the device is genuinely Available. Existing AMA ownership is no longer treated as an acceptable/green exposure state.
- The bottom Final Review decision remains **HARD STOP — Cannot Proceed** for either Echo Skill or AMA ownership, and its explanation names the actual owner.
- Other naming, voice, preparation, and override-warning behavior is unchanged.
- Console-only update; no NAS service or Hubitat Parent changes.

## v0.7.75 — Final review override warnings and hard stops
- Changes the Step 3D final decision so ordinary orange warnings no longer prevent a device from proceeding.
- Devices with all eight checks green show **PASS — Ready for Exposure**.
- Devices with warnings but no hard-stop condition show **Proceed — Ignore Warnings**. This allows the device to continue to the final Exposure stage while retaining all warning details.
- An **Unavailable** Exposure Status in Step 3A is a red **HARD STOP — Cannot Proceed**.
- Any unsupported or unmapped functionality issue in Step 2C remains a red hard stop and prevents exposure.
- Only these hard-stop conditions prevent proceeding; other warnings, including room/group, preparation readiness, naming, and voice warnings, can be consciously overridden.
- The summary distinguishes fully passing devices, devices that may proceed with warnings, and hard stops.
- No automatic exposure is performed. The final Exposure stage remains the next workflow step.
- Console-only update; no NAS service or Hubitat Parent changes.

## v0.7.74 — Complete Preparation and Exposure final review
- Expands Step 3D to show separate green Okay / orange Warning lines for Step 2A Classification, Step 2B Primary Device Type, Step 2C Functionality Review, and Step 2D Preparation Readiness.
- Adds a separate Step 3C Voice Analysis line alongside Step 3B Name Analysis.
- Retains the Step 3A Room / Alexa Group check and the independent Exposure Status check.
- A device passes the Step 3D review only when all eight checks are green.
- Any issue in Step 2C Functionality Review is explicitly a hard stop and prevents exposure, including unsupported or unmapped primary/additional Alexa functions.
- A fully green device is marked eligible to proceed to the final Exposure decision; this review does not automatically expose the device.
- Existing source evaluations in Steps 2A–2D and 3A–3C are read, not rewritten. Final Alexa Device Name editing and NAS persistence remain unchanged.
- Console-only update; no NAS service or Hubitat Parent changes.

## v0.7.73 — Step 3D four-part final review
- Replaces the single Preparation Readiness presentation in Step 3D with four line-by-line evaluations for Room / Alexa Group, Preparation Readiness, Exposure Status, and Name Analysis.
- Each line displays its evaluated value, a green **Okay** or orange **Warning** indicator, and the reason when attention is needed.
- Room review shows the assigned Hubitat room and Alexa Group; missing room or group assignment is flagged.
- Preparation Readiness preserves the existing readiness assessment; only fully READY is marked Okay, while limitations, review requirements, or blockers are marked Warning with the underlying explanation.
- Exposure Status is evaluated independently from naming. Available and AMA Connected are Okay; legacy Echo Skill unavailability and other existing exposure ownership are Warning with the exposure reason.
- Name Analysis carries forward Step 3B Amazon/Hubitat findings and Step 3C Voice Analysis warnings without changing either stage's underlying findings.
- Step 3D refreshes when Step 3B naming analysis is recalculated, so proposed-name edits update the final review.
- Final Alexa Device Name editing and NAS persistence remain unchanged.
- Console-only update; no NAS service or Hubitat Parent changes.

## v0.7.72 — Independent exposure availability and naming conflict findings
- Changes the Step 3B Exposure Status label for confirmed legacy Hubitat Echo Skill exposure to **Unavailable — Used by Echo Skill**, with supporting text explaining that the device is already exposed through the legacy skill and is unavailable for new AMA exposure.
- Applies the same status wording whether legacy ownership comes from the Parent's per-device observation, an explicit Hubitat-to-Amazon relationship, or the conservative source-qualified inventory fallback.
- Keeps Exposure Status and Analysis Findings as independent evaluations: exposure status describes current exposure ownership/availability; Analysis Findings describes whether the proposed name already exists in the Amazon household inventory.
- Removes the special-case suppression that hid an Amazon name conflict when the matching endpoint was believed to be the candidate's own legacy endpoint. A proposed name already present in Amazon inventory now continues to show **Proposed name already exists in Amazon inventory**, even when Exposure Status independently says **Unavailable — Used by Echo Skill**.
- Does not use name collision as proof of exposure ownership. Legacy ownership still requires explicit ownership/relationship evidence or the existing exact Hubitat identity match plus legacy Echo Skill source metadata.
- Voice Naming findings, Intelligence rules, Step 3C carry-forward, proposed-name persistence, and all other Analysis Findings remain unchanged.
- Console-only update. No NAS service, Hubitat Parent, Amazon inventory, or Alexa endpoint mutation.

## v0.7.71 — Source-qualified legacy Echo Skill status fallback
- Fixes Step 3B Exposure Status when the Parent has not yet established an explicit Hubitat-to-Amazon relationship for a legacy endpoint.
- A candidate is shown as **Existing — Echo Skill** only when an exact match to its Hubitat Device Name or Hubitat Label is found in Amazon inventory AND that endpoint's source metadata identifies the legacy Hubitat Echo Skill.
- A generic name match without legacy source metadata is not treated as legacy exposure and remains subject to the existing status logic.
- Uses a warning-style status; supporting text explains that the endpoint is already present through the legacy skill.
- Leaves Analysis Findings, proposed-name comparisons, Voice Naming rules, and Step 3C handoff unchanged.
- Console-only update. No NAS service, Hubitat Parent, inventory, or Alexa exposure mutation.

## v0.7.70 — Voice naming intelligence and Step 3C carry-forward
- Adds configurable Voice Naming Rules to Intelligence → Exposure & Approval → Voice Naming Rules.
- Adds advisory checks for primary device-type words in proposed names (for example, a Light named “Hallway Light”), singular/plural collisions, similar spoken names, and same-type duplicate names across different rooms.
- Rule toggles are persisted in NAS shared Console settings under `amaConsole.voiceNamingRules.v1`; defaults are enabled and warnings never block names.
- Step 3B Analysis Findings remains unchanged and continues to report its existing Hubitat/Amazon naming checks. Voice-rule findings are kept separate and carried into Step 3C.
- Step 3C now displays the Step 3B candidate names, primary device types, room assignments, and voice findings for review before Step 3D.
- Room names are recommended when they distinguish competing devices; they are not required on every Alexa-facing name.
- Console-only change. No NAS service, Hubitat Parent, Amazon inventory, or exposure behavior changes.

## v0.7.69 — Step 3B legacy Echo Skill exposure status
- Fixes Step 3B Exposure Status to consume the Parent per-device exposure observation object (`owner`, `endpoints`, and status metadata) as well as the older array form.
- Displays `Echo Skill` when the Parent explicitly reports `LEGACY_HUBITAT` ownership for that Hubitat device.
- Retains AMA Connected and other observed exposure distinctions; ambiguous or unassociated Amazon records are not assigned to a Hubitat device by name.
- Leaves Analysis Findings and all proposed-name comparison logic unchanged.
- Console-only update; NAS service, Hubitat Parent, settings, API configuration, and persisted data are unchanged.

## v0.7.68 — LAN API routing and legacy settings normalization
- Routes all browser-to-NAS Console API traffic directly to the NAS LAN address `http://192.168.1.23:4100/api`; public HTTPS remains reserved for external Alexa account-linking and directive traffic.
- Keeps the existing private `console-config.js` API key intact; deployment updates only its `apiBase` value.
- Normalizes legacy `stage1SpecialCategories` migration values to the complete Boolean schema expected by NAS v0.9.10, preserving explicit false values and defaulting missing flags to true.
- No NAS service, container, `.env`, authentication state, inventory, or `data/` changes.

## v0.7.67 — Startup timing and parallel initialization test
- Starts NAS Console settings retrieval and the five cached inventory-domain requests concurrently instead of waiting for settings (including legacy migration) before beginning inventory loading.
- Batches all legacy localStorage setting migrations into one PATCH request; failed migrations remain available for retry and do not block Console startup.
- Prevents a second inventory fetch during Console snapshot/status hydration after the initial parallel inventory load.
- Adds browser-console timing diagnostics for each NAS API request, legacy migration, inventory-domain rendering, initial Potential/Exposure rendering, operational status rendering, and total startup.
- Diagnostic output is emitted as `[AMA startup]` messages and a final timing table in the browser developer console. This is a measurement release; use its timings to identify the remaining delay before further optimization.

## v0.7.66 — Two-phase cache-first startup
- Loads the cached Hubitat, Amazon household, Alexa Groups, AMA endpoint, and relationship inventories first, in parallel.
- Makes Inventory and exposure worktables available before operational status hydration.
- Replaces ordinary startup use of `/v1/console/snapshot` with the NAS cache-only `/v1/console/status` endpoint.
- Defers Alexa Event Gateway status retrieval until after inventory rendering and does not block Console readiness on it.
- Keeps the live snapshot endpoint available for explicit connection diagnostics; normal page load no longer performs a synchronous live Parent roundtrip.

## v0.7.65 — 2026-11-27
- Reworks Step 3B into a four-column naming worktable: Hubitat Device (Device Name stacked above Label), Exposure Status, editable Proposed Alexa Name, and Analysis Findings.
- Removes the 3A Alexa Room column from 3B to reclaim space without removing or changing the underlying room assignments.
- Adds sortable column headers for all four 3B columns, with visible ascending/descending indicators.
- Exposure Status uses existing Hubitat exposure observations and explicit inventory relationships to distinguish legacy Echo Skill, AMA Connected, other connected, and Available devices.
- Prefills the Proposed Alexa Name from an identified existing endpoint when available; otherwise uses the saved name or Hubitat Label / Device Name fallback.
- Saves edits through the existing AMA NAS Console settings store and carries the proposed name into Step 3D. Conflict analysis now evaluates the proposed name, not the Hubitat reference names.
- Preserves v0.7.64 cached-inventory behavior and existing Stage 3A / 3C / 3D workflows.

## v0.7.64 — 2026-11-27
- Reloads Naming Analysis from the latest NAS-cached Amazon inventory after Console initialization and explicit Amazon refresh.
- Displays the Amazon inventory cache retrieval timestamp in Naming Analysis.
- Clarifies the explicit Amazon refresh action as refreshing Amazon household inventory and Alexa Groups.

## v0.7.63 — Stage 3B Naming Analysis (built on verified v0.7.62)
- Preserves the verified v0.7.62 candidate-focused Stage 3A implementation unchanged: Stage 3A renders only the final Preparation candidate set, not the full Hubitat inventory.
- Adds Step 3B Naming Analysis for duplicate Hubitat Device Names / Labels and exact or similar name overlaps with the loaded Amazon household inventory.
- Shows each candidate’s confirmed Step 3A room and Alexa Group context; name-prefix inference is not promoted to an authoritative room assignment.
- Keeps Step 3B read-only. Final Alexa Device Name assignment remains in Step 3D; Voice Analysis is Step 3C.
- Candidate set is shared by 3A and 3B and is recalculated from the final Discovery selection after Preparation filters.
- Preserves centralized version source, room/group mappings, overrides, and all v0.7.62 behavior outside the added analysis step.

## v0.7.62 — Candidate-focused Stage 3A room review
- Replaces the all-Hubitat room inventory and 202-device review list in Device Management → Stage 3A with a focused table of the same final candidate set carried forward from Preparation.
- Reuses Preparation device identity, capabilities, Classification, Primary Device Type, and Preparation status, then adds the Hubitat Room and intelligent Alexa Group assignment.
- Shows only Hubitat-reported or explicitly user-confirmed device rooms as the Hubitat Room; unconfirmed device-name inference is not silently promoted to an authoritative room.
- Applies the shared Hubitat-room-to-Alexa-Group mapping as the initial suggestion, while keeping per-device Alexa Group overrides independent from the shared intelligence mapping.
- Adds compact candidate, assigned-group, and needs-review counts. Existing saved room mappings, device room assignments, and per-device Alexa Group overrides are preserved.
- Removes the redundant full-inventory room summary and all-device review from the Stage 3A workflow. Intelligence inventory and room-to-group mapping remain available in the Intelligence area.
- Preserves the centralized Console version source; NAS and Hubitat Parent behavior are unchanged.

## v0.7.61 — Full-width room mapping
- Fixed the actual parent-layout constraint: the room mapping section now spans the full width of the two-column policy-options grid.
- Wrapped the mapping heading, explanatory text, and three-table grid in a dedicated full-width container.
- Retained three complete side-by-side tables, each with Hubitat Room, Alexa Group, and Match columns.
- Preserved the centralized Console version source.

## v0.7.60 — Three-across complete room-mapping tables
- Reworks the Hubitat Rooms intelligence mapping into three complete, equal-width tables arranged left to right across the full card width. Each table retains all three data fields: Hubitat Room, Suggested / Assigned Alexa Group, and Match.
- Distributes mapping rows vertically within each table, filling the first table before the second and third.
- Removes the inherited 620px table minimum width for this component and uses fixed, compact column proportions so the tables fit without horizontal scrolling or clipped overflow.
- Keeps group selectors usable within their allocated width and allows match-status labels to wrap.
- Uses two complete tables at intermediate widths and one on narrow screens.
- Preserves room mappings, device overrides, inventory logic, and the centralized version source.


## v0.7.59 — Centralized Console Version Source
- Added `console-version.js` as the single authoritative source for the Console release version.
- The browser title and visible footer now read from that source instead of independently hard-coded strings.
- Removed the stale v0.7.57 display strings that remained in the v0.7.58 package.
- Future releases need only update `console-version.js`; the release package name and changelog remain release metadata.
## v0.7.58 — Complete Alexa Group room coverage and two-column review

- Expands the Hubitat Rooms intelligence card to account for every actual Alexa Group, not only Groups already matched to a Hubitat room.
- Keeps Hubitat-reported rooms as editable mapping rows; exact-name matches are preselected and saved overrides remain authoritative.
- Adds an Alexa-only row for each Group without a corresponding Hubitat room, showing `— — —` for Hubitat Room and an orange `No confident match` status.
- Splits the review into two balanced side-by-side columns on wider screens and stacks them on narrower screens.
- Sorts Alexa Groups alphabetically and continues to display only their actual names.
- Does not create Groups or change NAS / Hubitat Parent behavior.

## v0.7.57 — Simplified Hubitat Room to Alexa Group intelligence

- Uses every actual Alexa Group as a valid room-mapping choice; no Group is hidden because it has child Groups.
- Matches Hubitat room names to exact Alexa Group names first, including groups such as Bathroom, Downstairs, and Upstairs.
- Sorts Alexa Group choices alphabetically and displays only the actual Group name.
- Removes synthetic hierarchy-decorated labels such as `Bathroom · Upstairs` and removes parent/leaf terminology from the room-mapping summary.
- Applies the same complete, alphabetized Group list to per-device Group overrides.
- Preserves existing saved room mappings and per-device overrides; no NAS or Hubitat Parent update required.

## v0.7.56 — Dedicated Alexa Groups and leaf-level assignment
- Reads Alexa Groups from the dedicated NAS `/v1/amazon/groups` endpoint, not the Amazon household device inventory.
- Preserves all Groups and `childIds` hierarchy in the Console data model.
- Restricts room and per-device assignment choices to lowest-level Groups (Groups with no child Groups).
- Displays parent-group context alongside eligible leaf-group choices.

## v0.7.55 — Stage 3 room inference runtime fix
- Fixes the `inferred is not defined` ReferenceError in `roomAssignment` by calculating the inferred room candidate before using it in the returned assignment record.
- Keeps Hubitat room assignments authoritative, AMA per-device overrides second, and inferred room candidates as fallback suggestions.
- No NAS or Hubitat Parent update required.

# AMA Console Changelog

## v0.7.54 — Stage 3 room mapping runtime fix
- Fixes the undefined `id` reference that stopped Console inventory rendering when the Hubitat Rooms intelligence table was rendered.
- Fixes the room mapping dropdown to persist the selected Alexa Group against the Hubitat room, using `saveRoomGroupMapping`.
- Corrects release documentation to show Stage 3 order: 3A Rooms, 3B Voice, 3C Naming.
- No NAS or Hubitat Parent update required.


## v0.7.53 — Stage 3 room/group assignment and corrected workflow order

- Corrects Stage 3 order to 3A Rooms, 3B Voice, 3C Naming. Final Alexa naming follows room assignment and voice review.
- Adds an Intelligence > Exposure & Approval room-to-group mapping table driven by observed Hubitat room names and explicitly identifiable Alexa Group records in the Amazon inventory.
- Provides automatic exact/normalized room-to-group suggestions and persistent user overrides.
- Adds Alexa Group assignment to the active Stage 3 device review table; device rows inherit the room-level mapping and permit an independently persisted per-device override.
- Adds the room-to-group mapping setting to NAS-persisted Console settings.
- Preserves existing room assignments, three independent name fields, Stage 1/2 workflows, and exposure inventory behavior.
- Does not create Alexa Groups or expose devices. If the current Amazon inventory response does not explicitly identify groups, the selector remains unassigned rather than treating ordinary devices as groups.


## v0.7.52 — Stage 3 room intelligence and workflow structure

- Reorganizes Stage 03 into Step 3A — Rooms, Step 3B — Naming, and Step 3C — Voice.
- Moves the Stage 3 Save control to the top of the stage, matching the established Stage 1/2 workflow pattern.
- Adds a Hubitat Room Inventory view using roomName/roomId already preserved in the direct Hubitat inventory.
- Adds conservative room-name inference from recognizable room prefixes or explicit name delimiters; inferred values remain suggestions, not authoritative room assignments.
- Adds per-device AMA room overrides, persisted independently from Hubitat Device Name, Hubitat Label, and Alexa Device Name.
- Groups devices by identified room and reports Hubitat-backed, AMA-reviewed, inferred, and unassigned room evidence.
- Refactors Intelligence > Exposure & Approval to contain Hubitat Rooms, Naming, Voice, and Exposure Approval cards without a redundant standalone Naming & Voice section heading.
- Leaves Discovery, Preparation, and endpoint exposure behavior unchanged.

## v0.7.51 — Stage 3A Naming & Voice review

- Implements the previously unpopulated Stage 3A Naming & Voice view with the final Discovery candidate devices.
- Displays Hubitat Device Name, Hubitat Label, driver, device ID, Primary Device Type, and calculated Preparation Readiness for each candidate.
- Adds an editable Alexa Device Name, defaulting to Hubitat Label or Hubitat Device Name.
- Saves each Alexa Device Name to the NAS-owned Console settings document; a blank value removes the override and restores the default.
- Keeps NEEDS REVIEW and BLOCKED candidates visible with their specific readiness reasons rather than silently omitting them.
- Populates the Exposure Inventory from the final Discovery candidate set and shows calculated readiness separately from observed Alexa exposure.
- Does not create or expose Alexa endpoints. Final exposure approval remains a separate future step.
- Preserves the v0.7.50 shared Discovery settings fix, the v0.7.49 three-column Step 2C capability grid, and current Contact Sensor SUPPORTED status.

## Deployment

1. Deploy NAS Service v0.9.6 first and verify `/api/health` reports `0.9.6`.
2. Replace `index.html` and `console-config.js` together in `/volume1/web/myama/`.
3. Hard-refresh the browser with Ctrl+F5.
4. Open Device Management > Stage 03 Exposure & Approval > Step 3A — Naming & Voice.
5. Confirm the final Discovery candidates appear with readiness statuses and editable Alexa Device Names.
6. Change one name and confirm the save message reports that it was saved to AMA NAS; reload and confirm it persists.

## Scope

- Console-only UI and NAS shared-settings persistence change.
- No Hubitat Parent or Candidate Selection app update.
- No endpoint is registered or exposed to Alexa by this release.

## v0.7.83 — Separate Identity from Approval & Exposure
- Renames Device Management Stage 03 from “Exposure & Approval” to “Identity” throughout the Console.
- Retains the existing Stage 03 identity workflow and its four established steps: 3A Rooms, 3B Naming Analysis, 3C Voice Analysis, and 3D Alexa Name Assignment.
- Adds a final Stage 04 — Approval & Exposure, with Step 4A Approval and Step 4B Exposure, using the existing stage and substage visual structure.
- Moves the Exposure Inventory from Stage 03 Identity into Step 4B Exposure.
- Separates Intelligence guidance into Stage 03 — Identity and Stage 04 — Approval & Exposure. Room mapping, Naming, and Voice Naming Rules remain with Identity; Approval Requirements and Exposure Requirements now live in Stage 04.
- Updates the Device Management progression so Preparation leads to Identity, and Identity leads to Approval & Exposure.
- Preserves the existing internal Stage 03 exposure renderer and NAS settings key to avoid breaking saved room, naming, voice, and inventory data. The user-facing stage label and workflow are Identity.
- Stage 4A establishes the approval decision boundary and policy location; it does not fabricate an approval state or automatically enable endpoint exposure. Approval decision controls are a subsequent implementation task.
- Console-only update. No NAS service, Hubitat Parent, API configuration, or persisted data changes.

## 0.7.91 — Approval and Exposure Batch
- Added explicit Step 4A approval checkboxes for every non-Hard-Stop candidate; approvals persist to NAS.
- Replaced Step 4B Exposure Inventory with an Exposure Batch containing only approved devices.
- Added Expose to Alexa action to submit complete device identity, type, room/group, preparation, and approval data to NAS batch registration.
- Restored the complete useful Connections & Security reference, removed the Environment Status/SET column, and retained .env, endpoints, credentials, and persistence sections while excluding transient runtime credentials.
