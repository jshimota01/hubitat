## v0.8.79 — Capability Management read-only foundation (2026-12-28)

- Added Capability Management as a new top-level Console workspace without moving or replacing existing Device Management, Inventory, Intelligence, or Monitoring & Analysis areas.
- Added read-only views for live Hubitat capability coverage, Alexa interface names currently referenced by AMA adapters, NAS adapter implementation facts, and existing Console mapping rules.
- Displayed driver groups as source provenance while counting devices per capability.
- Made identity markers and overlapping/currently unassessed mapping rules visible rather than hiding them behind first-match behavior in this audit view.
- Clearly distinguished the current AMA adapter interface set from Amazon's full Smart Home interface catalog; the latter is not yet maintained as a complete catalog.
- Kept physical device identity and Alexa display category separate from functional capability and adapter implementation.
- No NAS Service or Hubitat Parent changes. No capability rules, device assignments, exposure selections, endpoint records, or stored settings were modified.

## v0.8.67 — Driver classification sorting and count placement (2026-12-27)

- Restored sortable column headers in Family Classification for Drivers and Alexa Category Classification, consistent with the rest of the Console.
- Added independent ascending/descending sorting for driver, device count, capability evidence, family, suggested category, and confirmed category fields as applicable.
- Renamed both Devices columns to Dev Cnt and moved them immediately beside Hubitat Driver.
- Preserved search filtering, editable defaults, and existing classification persistence.
- Console-only presentation update; no NAS Service or Hubitat Parent changes.

## v0.8.64 — Capability count column placement (2026-12-27)

- Moved Dev Cnt directly beside Hubitat Capability so the device count is visually associated with the Hubitat capability it measures.
- Preserved all existing table filters, sorting behavior, assessment details, and implementation status.
- Console-only presentation update; no NAS Service or Hubitat Parent changes.

## v0.8.63 — Capability scope filtering (2026-12-27)

- Added a Scope column to the Supported Device Capabilities matrix: ALEXA, HUB ONLY, or REVIEW.
- Added an independent Show Hubitat-only capabilities filter; Hubitat-only rows are hidden by default.
- Preserved the existing Hide capabilities without an Alexa interface filter; candidate Alexa mappings remain visible under that filter.
- Classified only explicit structural, command-helper, and identity-marker capabilities as Hubitat-only. Unknown or unresolved capabilities remain REVIEW rather than being silently hidden.
- Expanded capability details to include scope rationale and example drivers.
- Updated table sorting and empty-state layout for the new column.

## v0.8.62 — Capability roadmap and matrix redesign (2026-12-27)
- Rebuilt Supported Device Capabilities as a compact five-column working reference: Hubitat Capability, Alexa Interface, Dev Cnt, Assessment, and AMA Yes/No.
- Moved descriptions and detailed implementation evidence into per-row expandable Details sections.
- Distinguished approved Alexa mappings from candidate mappings under review; candidate mappings remain visible without being treated as approved or implemented.
- Added reviewed candidate records for AirQuality / AirQuality.Index, WindowBlind / Blind.Lift, WindowShade / Blind.Lift, Battery / InventoryLevelSensor (conditional), PressureMeasurement, and UltravioletIndex.
- Clarified PresenceSensor as having no established direct Alexa equivalent; MotionSensor and ContactSensor are not treated as substitutes.
- Classified Bulb and Light as identity-only markers, and ChangeLevel as a command capability rather than a separate Alexa function.
- Preserved existing implementation milestones for approved mappings; non-mappable and identity-only capabilities display a dash rather than a misleading implementation checkbox.
- Console-only update; no NAS Service or Hubitat Parent changes.

## v0.8.61 — Centralized inventory refresh actions (2026-12-27)
- Adds Hubitat Inventory, Amazon Data, and AMA Inventory refresh/reload actions to Control Center → System Maintenance while preserving their existing Inventory-page controls.
- Adds per-action in-progress, completion/failure, and timestamp feedback.
- Makes Reload AMA Inventory explicitly retrieve the NAS-owned endpoint registry, redraw the inventory view, and report the registered endpoint count; errors are surfaced instead of leaving the button apparently inert.
- Preserves existing Hubitat and Amazon refresh workflows and their underlying API routes.
- Console-only update; no NAS Service or Hubitat Parent changes.

## v0.8.60 - Runtime and dependency visibility
- Adds a compact Runtime & Dependencies section to the Control Center Overview under Operational Status.
- Displays Node.js, npm, `alexa-cookie2`, and `alexa-remote2` versions supplied by the running NAS service.
- Shows unverified values explicitly and displays the NAS metadata check time.
- No settings, polling loop, or Hubitat Parent changes.

## v0.8.59 — Device-Specific Feature Profiles (2026-12-25)
- Added a separate Intelligence card for reusable RangeController feature profiles and per-device feature instances.
- Added profile fields for instance name, minimum, maximum, precision, optional unit, retrievable/proactive reporting policy, and read-only/controllable intent.
- Added per-device assignments keyed by stable Hubitat device ID, with independent minimum/maximum and instance overrides. Multiple feature instances can be assigned to one device.
- Persists the configuration in `amaConsole.deviceFeatureProfiles.v1` through the existing Console settings endpoint and read-after-write verification.
- Configuration-only: no NAS capability adapter, Parent driver, device discovery, approval, or exposure behavior changed.

## v0.8.56 — Preparation waterfall and Label/Name-only search (2026-12-14)
- Added a live Preparation waterfall to the left navigator showing Discovery survivors entering Preparation, Other/unclassifiable classifications, devices without an inferred or saved Primary Device Type, primary assignments not human-reviewed, and devices ready to pass to Identity.
- Kept the Preparation headline count tied to devices that actually pass Preparation; the additional breakdown explains the incoming population and outstanding work.
- Restricted the global navigator search and Preparation subsection filtering to Device Label and Device Name only, using case-insensitive partial matching.
- Removed capability, driver, primary-type, Alexa-function, and explanatory-text matching from Step 2C search.
- Updated placeholders and search guidance to match the Label/Name-only contract.
- Console-only update; no NAS Service or Hubitat Parent changes.

## v0.8.55
- Fixed Device Management navigator search routing so Preparation filters the currently open subsection (including Step 2C) instead of always filtering the classification list.
- Expanded Step 2C matching to include capability display names and mapped Alexa function names/reasons.

## v0.8.54 — Stage-scoped Discovery inventory and filter waterfall (2026-12-13)
- Rebuilt Discovery inventory as two explicit cumulative sets: Stage 1A applies Device Label/Name prefix exclusions plus Device Type exclusions; Stage 1B applies selected Hubitat capability filtering only to Stage 1A survivors.
- The Discovery inventory table now follows the open 1A or 1B subsection and displays only devices that have survived filters up to that point. Preparation consumes the Stage 1B survivor set.
- Added a live Discovery waterfall to the left navigator: starting inventory, unique Stage 1A exclusions, Stage 1A survivors, capability exclusions, and Discovery-eligible devices.
- All Hubitat Inventory now retains the complete source inventory; status and reason fields identify prefix, device-type, and capability exclusions rather than silently hiding devices behind a presentation-filter override.
- Added Clear All Filters for transient searches and status/display filters. It preserves saved Discovery rules, capability selections, assignments, approvals, and the currently selected workflow subsection.
- Search remains restricted to Device Label and Device Name. No NAS Service or Hubitat Parent changes.

## v0.8.53 — Discovery exclusion terminology, counts, and search (2026-12-13)
- Renamed `Default Exclusions` to `Device Label/Name Exclusions` and `Special Categories Exclusions` to `Device Type Exclusions` throughout the Intelligence UI and rule catalog.
- Added live Device Type Exclusion counts by type plus a unique excluded total and remaining count, calculated from the complete Hubitat inventory.
- Kept Device Management search intentionally narrow: Device Label and Device Name only.
- Fixed the left-side Device Management search to open Discovery and apply the query to the inventory lists; type-excluded devices are included in the search view.
- No changes to NAS Service, Hubitat Parent, exclusion persistence, prefix matching, or the underlying type-exclusion rules.

## v0.8.51 — Label-first Discovery prefix exclusions (2026-12-13)
- Applies user-managed Discovery prefix exclusions to the Hubitat Device Label when a nonblank label exists.
- Falls back to the Hubitat Device Name only when the Device Label is blank or whitespace.
- Retains case-insensitive matching at the beginning of the selected field and preserves intentional spaces in configured prefixes.
- Based on the v0.8.49 tested persistence implementation; does not change NAS persistence, prefix-rule records, or Special Categories.
- Console-only release. NAS Service and Hubitat Parent are unchanged.

## v0.8.49 — Verified Exclusion persistence (2026-12-13)
- Changes Console settings writes from PATCH-acknowledgement success to read-after-write verification: after PATCH, the Console performs a fresh GET of `/v1/console/settings` and confirms every changed key matches the submitted value before reporting success.
- Uses key-order-independent comparison for nested objects and arrays, and updates the in-memory settings document only from the verified fresh read.
- Reports explicit persistence-verification failures for Discovery prefix exclusions and Special Categories, including the Echos Speak Devices exclusion; save status no longer claims success without a fresh NAS read.
- Applies the verified-write contract to all Console settings using the shared persistence helper, not only the Exclusion card.
- Console-only release. NAS Service and Hubitat Parent are unchanged.

## v0.8.48 — Echos Speak driver exclusion (2026-12-13)
- Adds Echos Speak Devices to Special Categories Exclusions.
- Excludes devices only when the Hubitat driver type exactly matches `Echos Speak Device Standard` or `Echos Speak Device W/Sensors` (case-insensitive exact comparison).
- Does not require device-name prefixes and does not use broad Echos/Alexa name, namespace, or origin matching.
- Enabled by default for existing and new configurations; users can disable it through the Special Categories checkbox.
- Console-only release. NAS Service and Hubitat Parent are unchanged.

## v0.8.47 — User-managed Discovery prefix exclusions (2026-12-13)
- Replaces the fixed Default Exclusions checkboxes with a NAS-persisted, user-managed prefix rule table.
- Seeds only two starter rules: `Mode - ` and `Alexa - `; users build the remaining list during testing.
- Supports adding a prefix and description, enabling/disabling individual rules, and deleting rules with confirmation. Prefix matching is case-insensitive, exact at the beginning of the Hubitat device name, and preserves intentional trailing spaces.
- Removes the fixed Echos Speak driver exclusion and all hard-coded THIPL, ZMA, WOL, and ECHOS prefix exclusions.
- Moves Tiles into Special Categories Exclusions, retaining name-or-driver detection. Removes Modes Switches and Alexa-Named Devices from Special Categories; they are handled by the two starter prefix rules.
- Preserves existing Discovery workflow and complete Hubitat inventory. Prefix changes affect the Discovery working set after evaluation; they do not expose devices to Alexa.
- Console-only release. NAS Service and Hubitat Parent are unchanged.

## v0.8.46 — Workspace visibility hotfix (2026-12-13)
- Fixes a CSS specificity regression introduced by the Device Management navigator: the inventory workspace grid layout now applies only while the Device Management workspace is active.
- Restores normal top-level workspace visibility so selecting Intelligence, Control Center, Inventory, or other sections hides Device Management as expected.
- Retains the navigator layout and all v0.8.45 behavior.

## v0.8.45 — Device Management navigator and live funnel counts (2026-12-13)
- Replaces the top-row Device Management stage tabs with a compact vertical visual navigator beside the existing workflow workspaces.
- Adds a complete Hubitat source-inventory count and stage counts for Discovery, Preparation, Identity, Approval, and confirmed Alexa Exposure.
- Counts are calculated from the current inventory and existing stage evaluation results; the navigator remains presentation-only and does not control workflow eligibility or saved decisions.
- Adds one shared Device Management search field that mirrors the existing stage-specific search controls, so the same query follows the user between workflow stages.
- Starts a fresh Device Management presentation session on entry: returns to Discovery, clears transient search text, resets temporary pagination, and collapses prior stage/substage disclosures without deleting saved device decisions or operational records.
- Keeps free navigation between stages; navigator badges and counts are informational.
- Console-only release. NAS Service and Hubitat Parent are unchanged.

## v0.8.44 — Intelligence Cards and Preparation rule authority (2026-12-13)
- Reorganizes Preparation Intelligence into three section-specific Cards: Classification Rules, Primary Device Type Rules, and Functionality & Readiness Rules, mapped to Device Management Steps 2A, 2B, and 2C.
- Exposes the existing shared driver-classification defaults, adds an editable ordered Primary Device Type rule editor, and documents the automatic readiness gates and outcomes.
- Makes Primary Device Type evaluation consume the ordered Intelligence rules before built-in inference; individual device overrides remain highest priority.
- Makes Classification evaluation honor explicit driver defaults before automatic suggestions, while preserving individual device overrides.
- Adds default-on app-prefix exclusions for device names beginning exactly with `THIPL - `, `ZMA - `, `WOL - `, and `ECHOS - `; these use the established device-name convention rather than Hubitat app ownership queries.
- Adds a rule catalog and explicit Intelligence rule IDs on the corresponding Device Management steps so the relationship is identifiable in source.
- Maps existing Platform Readiness, Identity, and Approval & Exposure Cards to their Device Management consumers; replaces the Exceptions placeholder with a current override-authority and scope reference.
- Console-only change. Existing NAS settings persistence is reused; no NAS Service or Hubitat Parent changes.

## v0.8.42 — Hierarchy-colored disclosure carets
- Establishes a three-color caret vocabulary: Panels use pink, Cards use cyan, and Sections/Subsections use salmon.
- Keeps every caret to the left of its title; caret direction continues to show expanded or collapsed state.
- Applies the hierarchy colors to Intelligence Cards and Panels, Discovery disclosures, Health connection groups, and Device Management stages/substages.
- Presentation-only change; existing disclosure behavior, content, controls, tables, APIs, and data handling remain unchanged.

## v0.8.41 — Unified Panels and disclosure caret consistency
- Wraps the three existing Control Center result components in one shared Results Panel while preserving their position, three-column layout, content, and data bindings.
- Keeps Operational Status and Recent Activity as separate independent Panels with their existing spacing.
- Combines Discovery & Classification into one navigation Card on Intelligence → Overview, matching the single-card treatment used for Approval & Exposure; the destination remains the existing Discovery & Classification Subsection.
- Standardizes expandable Cards and Panels across the Console with a visible blue caret to the left of each title; the caret indicates expanded/collapsed state.
- Presentation-only change: no table, API, data structure, event, operational output, control action, or workflow logic changes.

## v0.8.40 — Console presentation standards, Intelligence navigation, and naming rules
- Establishes shared CSS presentation standards for Sections, Subsections, expandable Cards, and functional Panels.
- Improves the Intelligence Overview explanation and adds compact shortcuts to the seven Intelligence Subsections.
- Removes the unnecessary outer Card around the Platform Capability & Implementation Matrix Card; preserves its existing table and behavior.
- Expands Identity → Naming into documented rule Panels covering name ownership, normalization, approved room shorthand, duplicate/collision protection, and recommendations/manual decisions.
- Presentation-only pass: preserves existing operational outputs, tables, APIs, data structures, and naming execution logic.

## v0.8.39 — Amazon-to-Hubitat name reconciliation
- Renames the Amazon inventory comparison column to **Name Comparison to Hubitat**.
- Reconciles AMA-origin Amazon records by the stable AMA endpoint ID embedded in Amazon's `applianceId`, then resolves the endpoint's Hubitat device ID against the direct Hubitat inventory.
- Compares Amazon's observed name with the Hubitat device label (falling back to the Hubitat device name). Displays **Matches**, **Different — Hubitat: [name]**, **Unmatched**, or **Name unavailable**. Non-AMA Amazon devices are labeled **Not an AMA device**.
- Recalculates the comparison whenever the Amazon inventory view is rendered/refreshed; does not create relationships, rename devices, or change exposure state.
- Removes the dependency on manually recorded Device Relationships for this routine inventory audit.

# AMA Console Changelog

## v0.8.38 — Retained exposure failures and explicit retry
- Displays retained first-exposure failures in Step 3B with failure stage, error code, HTTP status, and message; failed devices remain visible as hard stops rather than appearing available.
- Adds an explicit “Clear failure for explicit retry” action. It calls the NAS retry-reset route, preserves the original failure in activity history, and returns the device to the normal approval workflow only after user confirmation.
- Keeps failed devices out of the Step 4B exposure batch until the failure has been explicitly cleared and the device re-approved.
- Preserves the v0.8.37 Parent access maintenance operation and all prior Discovery / Preparation / Identity / Approval behavior.


## v0.8.37 — Parent device access maintenance
- Adds Monitoring & Analysis maintenance action to rebuild and verify Parent dynamic Hubitat device grants and event subscriptions from enabled NAS endpoint records.
- Displays the registry, authorization, active-subscription, skipped-endpoint, and missing-authorization counts returned by the NAS.
- Refreshes the Console snapshot after the maintenance operation; does not modify approvals, capability selections, endpoint enablement, or Alexa exposure.
- Preserves all v0.8.36 Discovery exclusion and Step 2C sorting behavior.

## v0.8.36 — Consistent AMA exposure exclusions and sortable Step 2C review
- Unifies Discovery exclusion and Step 3B exposure classification around the same AMA ownership evidence: AMA registry records, linked AMA endpoint records, and Parent per-device exposure observations identifying AMA as owner.
- Ensures devices identified as already registered/managed by AMA are removed from the initial Discovery working inventory and cannot reappear later as new-device candidates.
- Updates the exclusion summary count to include the same AMA registry and exposure evidence used by the actual exclusion decision.
- Adds sorting to all three Step 2C Per-device Functionality Review columns: Hubitat device identity, Primary Device Type, and Alexa compatibility/readiness. Sorting preserves each device's paired additional-capabilities row.
- Clarifies that additional function declarations are additional capabilities reported by the same devices, not additional devices.
- Preserves the separate Amazon relationship and exact-name safety checks; a name-only match is still not treated as proof of identity.
- Console-only release; no NAS Service or Hubitat Parent changes.

## v0.8.35 — Existing exposure exclusion and independent Amazon verification
- Adds default-on Discovery exclusions for devices already registered as AMA endpoints and devices explicitly linked to an Amazon household endpoint.
- Applies both exclusions to the initial Discovery working inventory while retaining excluded devices in the complete Hubitat inventory.
- Separates AMA registry ownership from confirmed Amazon household presence in the Exposure Status column; an AMA registry record no longer implies Amazon has the endpoint.
- Flags exact Amazon-name matches without a Hubitat-to-Amazon relationship as **Amazon name match — verify identity**, a hard stop rather than treating a name match as proof.
- Keeps the legacy Echo Skill ownership check as a defensive compatibility check; no NAS or Parent changes.
- Console-only release.

## v0.8.34 — independent Group and Alexa-named eligibility
- Prevents the generic Other / Unclassified exclusion from overriding the dedicated Group Devices inclusion setting.
- Prevents the generic Other / Unclassified exclusion from overriding the dedicated Alexa-named Devices inclusion setting.
- Preserves explicit exclusion behavior for Groups, Alexa-named devices, Virtual Devices, and Echos Speak devices; these remain separate controls.
- Console-only change; no NAS, Parent, driver, device-record, or exposure changes.

## v0.8.33 — Device-name lighting classification
- Adds individual device-name evidence for common lighting terms, including Overhead, Chandelier, Sconce, Ceiling Light, Vanity Light, Bulb, Light, and Lamp.
- Evaluates name evidence after explicit driver-family and color-function checks, preventing generic naming hints from overriding specialized identities.
- Keeps actual control functions gated by reported capabilities: SwitchLevel/level control for dimming, ColorControl for RGB, and ColorTemperature for CT.
- Generic on/off switches named for a lighting purpose classify as Light rather than Light - Dimmable.
- Applies per device; no global KS200 driver mapping is introduced.
- Preserves manual per-device Primary Device Type overrides.
- Console-only release; no NAS, Parent, driver, or device-record changes.

## v0.8.32 — Primary Device Type classification correction
- Adds Light as a distinct on/off-only Primary Device Type.
- Separates semantic device purpose from supported control capabilities.
- Requires SwitchLevel/level control for automatic dimmable-light classification.
- Preserves RGB and ColorTemperature as distinct capability-driven classifications.

# Changelog

## v0.8.31 — Thermostat adapter implementation status
- Updates the capability matrix to show Alexa.ThermostatController as implemented at source level, pending Hubitat and Alexa live validation.
- Documents the first milestone scope: dual setpoints, mode control, ReportState, and ambient temperature reporting; fan, hold, and scheduling remain excluded.
- No Centralite or Advanced vThermostat driver changes.

## v0.8.30 — Button controller and multi-button Alexa mapping
- Maps the Button primary device type to its implemented PushableButton, HoldableButton, and DoubleTapableButton functions, eliminating the false primary-type no-match result.
- Adds ReleasableButton to the capability matrix as an explicitly unmapped function because Alexa REMOTE SimpleEventSource has no standard release-event asset.
- Documents Alexa's supported multi-instance SimpleEventSource model: each logical button gets its own instance; TS004F knob clockwise/counterclockwise events arrive as button 2/button 3 and can be represented as Second Button/Third Button routine triggers.
- No NAS Service or Hubitat Parent changes; existing three-button discovery and event routing already support the three logical button instances.

## v0.8.29 — Multifunction button classification
- Prioritizes button-controller identity over secondary TemperatureMeasurement when inferring Primary Device Type.
- Classifies button controllers and devices with button-event capabilities as Detectors, rather than Environmental or Power based on secondary measurement or generic switch wording.
- Applies to PushableButton, HoldableButton, DoubleTapableButton, and ReleasableButton evidence; temperature remains available as a separate capability for Alexa exposure.
- No NAS Service or Hubitat Parent changes.


## v0.8.28 — Button event implementation
- Adds separate PushableButton, HoldableButton, and DoubleTapableButton capability rows, each mapped to Alexa.SimpleEventSource.
- Documents single-push, long-push, and double-tap event forwarding; implementation is complete at source level and live validation remains pending.
- Keeps the three Hubitat capabilities separate in the capability relationship matrix.


## v0.8.27 — Live validation updates
- Promotes Switch / Alexa.PowerController to LIVE VALIDATED based on Linen Closet switch and Bathroom Fan app and voice testing, including fast two-way Hubitat/Alexa state synchronization.
- Promotes ContactSensor / Alexa.ContactSensor to LIVE VALIDATED based on Linen Closet contact testing and confirmed fast, accurate Hubitat/Alexa state synchronization.
- Promotes ColorControl / Alexa.ColorController to LIVE VALIDATED based on full Living Room Right Ambiance Lamp RGBW testing, including Alexa app color wheel, presets, voice commands, and fast two-way state synchronization.
- Preserves existing device counts, implementation milestone values, and all other capability assessments.

## v0.8.26 — 2026-12-10
- Corrects automatic Primary Device Type precedence for color-capable lights.
- Hubitat `ColorControl` now takes precedence over `ColorTemperature` and CT/CCT/tunable-white driver or name hints.
- Devices with both capabilities classify as `Light - RGBW / Color`; `ColorTemperature`-only devices remain `Light - Color Temperature (CT)`.
- Preserves manually selected per-device Primary Device Type overrides and all per-device Alexa function selections.

# AMA Console Changelog

## v0.8.38 — Retained exposure failures and explicit retry
- Displays retained first-exposure failures in Step 3B with failure stage, error code, HTTP status, and message; failed devices remain visible as hard stops rather than appearing available.
- Adds an explicit “Clear failure for explicit retry” action. It calls the NAS retry-reset route, preserves the original failure in activity history, and returns the device to the normal approval workflow only after user confirmation.
- Keeps failed devices out of the Step 4B exposure batch until the failure has been explicitly cleared and the device re-approved.
- Preserves the v0.8.37 Parent access maintenance operation and all prior Discovery / Preparation / Identity / Approval behavior.


## v0.8.25 — ColorControl implementation
- Adds Alexa ColorController as an implemented capability in the capability relationship matrix.
- Documents numeric Alexa HSB to Hubitat hue/saturation/level mapping; driver-specific color names remain owned by Hubitat drivers.
- Promotes ColorTemperature to LIVE VALIDATED based on Office Test Lamp (Hubitat ID 642) app and voice testing.
- ColorControl remains pending live validation on Living Room Right Ambiance Lamp (Hubitat ID 72).

## v0.8.24 — ColorTemperature
- Adds ColorTemperature capability review and implementation readiness.

## v0.8.36 — Consistent AMA exposure exclusions and sortable Step 2C review
- Unifies Discovery exclusion and Step 3B exposure classification around the same AMA ownership evidence: AMA registry records, linked AMA endpoint records, and Parent per-device exposure observations identifying AMA as owner.
- Ensures devices identified as already registered/managed by AMA are removed from the initial Discovery working inventory and cannot reappear later as new-device candidates.
- Updates the exclusion summary count to include the same AMA registry and exposure evidence used by the actual exclusion decision.
- Adds sorting to all three Step 2C Per-device Functionality Review columns: Hubitat device identity, Primary Device Type, and Alexa compatibility/readiness. Sorting preserves each device's paired additional-capabilities row.
- Clarifies that additional function declarations are additional capabilities reported by the same devices, not additional devices.
- Preserves the separate Amazon relationship and exact-name safety checks; a name-only match is still not treated as proof of identity.
- Console-only release; no NAS Service or Hubitat Parent changes.


## v0.8.43 — Intelligence structure and management placement (2026-12-12)

- Added **Platform Readiness** as the first working Intelligence Subsection, immediately after Overview.
- Moved the existing Platform Capability & Implementation Matrix Card into Platform Readiness without changing its table, IDs, controls, or data-rendering functions.
- Updated Intelligence Overview shortcuts and descriptions to reflect the new workflow order.
- Retained **Ongoing Management** and clarified its role as the home for post-setup renaming, cleanup, reconciliation, corrective actions, and one-off device/integration upkeep.
- Relocated the existing **Parent device access maintenance** operation from Monitoring & Analysis into Ongoing Management; its command, status, and result element IDs are unchanged.
- Updated the Intelligence disclosure wrapper so all content inside Ongoing Management is retained when the Subsection is made collapsible.
- Monitoring & Analysis is left focused on monitoring, analysis, and reporting; no monitoring/reporting behavior or data structures were changed.
- No NAS or Hubitat Parent changes.

## v0.8.52 — User-owned prefix records and truthful persistence status (2026-12-13)
- Removed all built-in Discovery prefix starter records. Missing NAS key now loads as an empty user-owned list.
- Startup migration no longer seeds `Mode - ` or `Alexa - ` (or any other defaults).
- Intelligent Defaults no longer creates, replaces, or deletes user-managed prefix rules.
- Prefix-rule rendering no longer claims changes are saved. Load status distinguishes a saved NAS key from an absent key; save success is reported only after PATCH plus fresh GET verification.
- Save failure status explicitly warns that the change was not verified.
- Retains label-first matching with Device Name fallback from v0.8.51.
- Console-only; NAS Service and Hubitat Parent unchanged.


## v0.8.57
- Added an upstream Platform Readiness stage between the complete Hubitat source inventory and Discovery.
- Added two independent Intelligence cards: Apply AMA-Managed Filter and Apply Already in Alexa Filter.
- Persisted both filter choices through the NAS-owned console settings document with fresh-read verification.
- Added Platform Readiness waterfall counts for source total, each filter's matches, overlap, unique exclusions, and devices entering Discovery.
- Discovery now starts from Platform Readiness survivors; its label/name, device-type, and capability filters run only afterward.
- Removed the late AMA-managed exclusion from Preparation and downstream stage handoff so devices are accounted for before Discovery.
- Kept the complete Hubitat source inventory intact.
- Renamed the Preparation review count to Readiness Reviewed.

## v0.8.65 — Unified driver family and Alexa category classification (2026-12-27)

- Renamed the driver classification card to **Family Classification for Drivers** and clarified that Family is an internal AMA organizational classification.
- Added **Alexa Category Classification** as a separate Intelligence rule card with driver-level category defaults, evidence-based suggestions, confirmation status, search, device counts, and persisted settings.
- Added Alexa Category as a separate Discovery Preparation step. Device-level category overrides are stored independently and do not alter driver defaults.
- Category evaluation uses explicit device overrides first, then confirmed driver defaults, then evidence-based suggestions. Unconfirmed suggestions remain visibly flagged for review.
- Kept Primary Device Type separate from Alexa Category and shifted the Preparation step labels accordingly.
- Preserved existing family defaults, primary-device-type rules, and per-device assignments.


## v0.8.66 — Full-width classification card cleanup (2026-12-27)

- Removed the large half-width Default behavior callout from Family Classification for Drivers.
- Removed the redundant half-width explanatory callout from Alexa Category Classification.
- Reworked both cards into single-column, full-width layouts so the driver tables and search controls use the available page width.
- Moved the useful automatic-classification explanations into compact, optional help disclosures below the relevant tables.
- Preserved existing classification controls, persistence, inference, counts, and Discovery behavior.
- Console-only; no NAS Service or Hubitat Parent changes.


## v0.8.68 — Dominant Hubitat capability (2026-12-27)

- Added a sortable Dominant Capability column to Alexa Category Classification between Classification Evidence and Suggested Category.
- Displays the exact reported identity markers Light, Bulb, and/or Outlet for each driver; shows an em dash when none are reported.
- Kept the field informational: it contributes classification evidence but does not automatically confirm or override an Alexa category.
- Preserved independent table sorting, search, driver category defaults, and Discovery overrides.
- Console-only; no NAS Service or Hubitat Parent changes.


## v0.8.69 — Console version metadata correction (2026-12-27)

- Corrected `AMA_CONSOLE_VERSION` from the stale `0.8.65` value to `0.8.69`.
- The footer and browser document title both consume this single constant, so both now report the running Console release.
- No functional UI or classification behavior changed.


## v0.8.70 — Classification section organization (2026-12-27)

- Moved Family Classification for Drivers and Alexa Category Classification out of the Preparation section and into Discovery & Classification.
- Grouped both driver-default cards under a dedicated Driver Classification Defaults subsection.
- Retained the existing card IDs, data stores, rendering functions, sort behavior, and driver-default controls.
- Updated section descriptions and Intelligence overview text to reflect that Discovery owns driver-level classification defaults, while Preparation retains primary device type, compatibility, and readiness review.
- Updated the Intelligence rule catalog identifiers and section metadata for the relocated driver classification rules.
- Corrected the Console version constant to 0.8.70.


## v0.8.75 — Group Device Management sections in Intelligence (2026-12-28)

- Kept Overview, Platform Readiness, Ongoing Management, and Exceptions as top-level Intelligence sections.
- Grouped Discovery & Classification, Preparation, Identity, and Approval & Exposure under an expandable/collapsible Device Management submenu.
- The Device Management submenu is expanded by default and can be collapsed or reopened from its summary.
- Preserved existing panel IDs, tab binding behavior, and rule/card content.
- Updated Console version constant to 0.8.75.


## v0.8.76 — Intelligence section consistency and live filter summaries (2026-12-28)

- Added visible section headings to Identity and Approval & Exposure, matching the title-and-lead structure used by other Device Management sections.
- Kept Ongoing Management's section heading and clarified its introductory description.
- Split Exceptions & Overrides into separate Exceptions and Overrides cards; the Exceptions card is an intentional placeholder for future exception rules.
- Added visual spacing between the Platform Readiness filter labels and their explanatory text.
- Populated AMA-managed and Already in Alexa filter summaries from the current inventory snapshot when Control Center loads/renders inventory, replacing stale waiting placeholders.
- Updated Console version constant to 0.8.76.


## v0.8.77 — Intelligence section presentation and submenu behavior (2026-12-28)

- Kept Ongoing Management as a standard section with its visible heading and introductory text; it is no longer converted into one large collapsible disclosure.
- Kept the Device Management submenu open while navigating within its four child sections.
- Automatically collapses the Device Management submenu when selecting another Intelligence section (Overview, Platform Readiness, Ongoing Management, or Exceptions).
- Also collapses the submenu when navigating away from Intelligence to another main workspace.
- Updated Console version constant to 0.8.77.


## v0.8.78 — Horizontal Device Management stage navigation (2026-12-28)

- Replaced the floating/click-to-open Device Management dropdown in Intelligence with a horizontal second-level navigation row directly below the primary Intelligence tabs.
- The primary Device Management tab remains highlighted while one of its four stages is active.
- The second-level row appears for Discovery & Classification, Preparation, Identity, and Approval & Exposure, and hides automatically when navigating to Overview, Platform Readiness, Ongoing Management, or Exceptions.
- Clicking Device Management returns to the last selected stage, defaulting to Discovery & Classification when no stage has been selected.
- Updated programmatic Intelligence navigation helpers to use the same panel-selection function.
- Preserved existing section panel IDs, card contents, and settings.
- Updated Console version constant to 0.8.78.
