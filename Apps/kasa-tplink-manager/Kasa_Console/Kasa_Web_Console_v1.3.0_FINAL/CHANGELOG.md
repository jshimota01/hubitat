## v1.3.0 — 2026-12-17
- Fixes the production version.js bootstrap so it loads app.js with a versioned cache key; restores Console login and application initialization.
- Status popup reports NAS Console Service, Hubitat Parent, KS200 Driver, and HS220 Driver independently.
- Displays live runtime versions for all four components and child-device counts for the KS200 and HS220 drivers.
- Removes the obsolete Universal Driver indicator and keeps the Overview Software Versions panel removed.
- Driver indicators use the NAS API health response; no NAS API, Hubitat Parent, driver, discovery, authentication, inventory, installation, or device-control code changed.

## v0.1.35-dev — 2026-12-07
- Corrects Monitoring & Diagnostics expandable-section alignment at the source of the conflict: the inline page stylesheet previously overrode the external grid layout with a flex/space-between rule.
- Uses a fixed indicator column, left-aligned section title, and right-aligned description. The unrelated expected-inventory disclosure layout is unchanged.
- No application logic, API, discovery, authentication, inventory, installation, or device-management behavior changed.

## v0.1.34-dev — 2026-12-07
- Keeps the Settings Hubitat Parent connection badge synchronized with the same live Parent status used by the Overview; configured but disconnected Parents display Offline, and unconfigured connections display Not tested.
- Aligns the five Monitoring & Diagnostics expandable information sections with a consistent indicator, title, and right-aligned description layout.
- Places Network Discovery, KLAP Authentication, and Hubitat Ownership reconciliation controls in one equal-width three-column desktop row; stacks them on narrow screens.
- No NAS API, Hubitat Parent, driver, discovery, authentication, installation, or device-management behavior changed.

## v0.1.33-dev - 2026-12-07
- Allows authenticated SmartProtocol/KLAP HS220 dimmers in Installation Management alongside IoT/KLAP HS220 and KS200 devices. Smart HS220 entries also require a verified capability response. Existing legacy-only duplicate-install rules remain unchanged.

## v0.1.32-dev — 2026-12-06
- Generalizes Installation Management from KS200-only to KS200 and HS220 IoT/KLAP devices.
- Adds HS220 eligibility only when the discovered service identity identifies the IoT family; SmartProtocol HS220 devices remain excluded.
- Updates installation labels, prompts, and status text while preserving authenticated-only eligibility and the Legacy Kasa/Tapo duplicate-install allowance. Kasa Manager-owned devices remain excluded.
- No NAS API, discovery, authentication, ownership, or device-control behavior changed.

## v0.1.30-dev — 2026-12-06
- After a successful KS200 child installation, invokes the existing `runOwnershipTask()` used by Monitoring & Diagnostics.
- Waits for the same Parent reconciliation completion path, then refreshes Parent data and the shared NAS-backed Device Inventory so ownership and availability reflect the new child.
- Keeps installation success distinct from reconciliation/refresh failure; if the child was created but reconciliation fails, the Console reports that clearly and directs the operator to the existing Monitoring ownership action.
- No Parent, NAS API, discovery, authentication, driver, styling, or endpoint changes.

# Changelog

## v0.1.31-dev — 2026-12-06
- Adds authenticated Legacy Kasa and Legacy Tapo devices to KS200 Installation eligibility while continuing to exclude devices already installed by Kasa Manager.
- Labels legacy entries in the installation selector; the operator supplies the replacement Hubitat name/label.
- Counts eligible legacy devices in Ready for Installation.
- Shows additional Hubitat ownership records as separate Device Inventory rows when multiple Hubitat records share one physical MAC. No NAS API, discovery, authentication, styling, or driver changes.

## v0.1.29-dev — 2026-12-06
- Uses NAS authentication succeeded counters for live authenticated-device progress instead of waiting for refreshed inventory rows.
- Polls Parent reconciliation progress every two seconds and displays completed / total records plus the current Hubitat record.
- Starts the synchronous Parent reconciliation request in the background while the Console polls progress; final completion still waits for the Parent response and terminal status.
- Keeps the discovery workflow order and existing device inventory/ownership logic unchanged.

## v0.1.28-dev — 2026-12-06
- Preserves the last valid discovery counters while a new scan is initializing, then replaces them with the new scan's actual results.
- Makes the authenticated counter monotonic during each authentication run: once a device succeeds, delayed or stale snapshots cannot decrement the count.
- Resets reconciliation progress at the start of each reconciliation and counts completion only after the current reconciliation operation is confirmed; prior ownership labels no longer imply current-run progress.
- Keeps all six numerator/denominator formats and the existing combined workflow and diagnostics.

## v0.1.27-dev — 2026-12-06
- Displays all six Discovery summary counters as dynamic numerator / denominator values.
- Reachable and Unreachable use the calculated configured IP-range size (high IP − low IP + 1) as denominator.
- Identified and No KLAP identity use the reachable-device count as denominator.
- Authenticated and Reconciled retain their identified-device denominators.
- Preserves the six-cell layout, live counter updates, combined workflow, diagnostics, and existing integrations.

## v0.1.26-dev — 2026-12-06
- Expands Discovery progress summary from four to six counters in a 3-column by 2-row desktop layout, with a responsive 2-column layout on narrow screens.
- Adds live Authenticated and Reconciled counters, displayed as completed devices / identified devices.
- Authenticated count updates from per-device authentication status; reconciled count updates from available Hubitat ownership fields and reaches the identified total when reconciliation completes.
- Preserves existing four discovery counters, workflow sequence, progress bar, diagnostic controls, ownership badges, sorting, and API integrations.

## v0.1.25-dev — 2026-12-06
- Combines network discovery, Parent protocol/inventory identification, KLAP authentication, and Hubitat ownership reconciliation behind the main Discover KASA Devices action.
- Adds workflow-level progress that reaches 100% only after all four stages complete; failures stop the workflow below 100% with the failed stage identified.
- Moves independent discovery, authentication, and ownership operations to Monitoring & Diagnostics, reusing the same task functions.
- Preserves existing NAS API endpoints, authentication behavior, reconciliation behavior, inventory rendering, ownership badges, sorting, and configured endpoints.

## v0.1.24-dev — 2026-12-06
- Corrects ownership badge matching by using valid JavaScript whitespace regular expressions.
- Evaluates the combined available ownership fields so generic owner state does not mask the integration label.
- Kasa Manager (App 1030) is green; Legacy Kasa and Legacy Tapo are orange; Not Owned and unrecognized ownership remain neutral.
- No inventory data, sorting, workflows, endpoints, or NAS/Hubitat components changed.

## v0.1.23-dev — 2026-12-06
- Makes Hubitat Ownership badge classification evaluate all available ownership fields, rather than allowing a generic owner field to mask the integration label.
- Ensures Kasa Manager (App 1030) is green, Legacy Kasa and Legacy Tapo are orange, and Not Owned or unrecognized ownership remains neutral.
- Retains inventory labels, sorting behavior, workflows, configured endpoints, and the prior v0.1.22-dev change history.


## v0.1.22-dev — 2026-12-06
- Changes Device Inventory Hubitat Ownership badge semantics: Kasa Manager (App 1030) is green, Legacy Kasa and Legacy Tapo are orange, and unowned or unrecognized ownership is neutral.
- Preserves ownership labels, sorting behavior, inventory data, workflows, and configured endpoints.

## v0.1.21-dev — 2026-12-06
- Fixes the authentication handler ReferenceError by declaring parentStageCompleted in Console state before use.
- Allows the confirmed authentication handler to proceed to the NAS POST /api/authentication/start request.
- Retains the v0.1.20 authentication progress messaging, request diagnostics, stage-message handling, styling, and configured endpoints.

## v0.1.20-dev — 2026-12-06
- Fix discovery rendering so routine snapshots no longer overwrite authentication and ownership stage feedback.
- Clear prior stage feedback only when a new network discovery run is explicitly started.
- Show immediate authentication request progress, confirm the NAS accepted the request, and display request/workflow errors.
- Add browser-console diagnostics for the authentication request and NAS response.
- Preserve the v0.1.19 primary-blue action button styling and all configured endpoints.

## v0.1.19-dev — 2026-12-06
- Styles the Run Authentication and Reconcile Hubitat Ownership actions as primary blue buttons for visual consistency with Discover.
- Preserves authentication, ownership, discovery, and all configured endpoints.

## v0.1.18-dev — 2026-12-06
- Centralizes the Console runtime version in version.js; sidebar and footer read the same value.
- Derives the app.js cache-busting query from the centralized version.
- Preserves the configured Hubitat Parent API URL (192.168.1.36/apps/api/1030) and Console API URL (mykasa:4180).
- Preserves the expected inventory reference count and existing workflow behavior.

## v0.1.16-dev
- Split network discovery, KLAP authentication, and Hubitat ownership into independent actions.
- Renamed network discovery actions and made Device Inventory refresh after each stage.
- Authentication now uses the credentials stored in the Hubitat Parent without rerunning discovery.
- Removed the redundant Parent discovery/reconciliation controls from Settings; the shared Device Inventory remains visible across pages.

## v0.1.15-dev
- Restores the missing Hubitat Parent connection badge and connection message in the Overview's Hubitat Managed Currently metric.
- The badge reflects the Parent connection state; the message displays the Parent-reported connection message.
- Makes the shared badge renderer ignore absent optional elements so a missing display element cannot abort the entire Console render.
- Adds the root favicon reference; include the supplied favicon.ico in the Web Station root.
- No NAS API, Hubitat Parent, driver, discovery, authentication, installation, or device-control logic changed.

## v0.1.14-dev
- Rejects delayed discovery snapshots from an older scan or an earlier nonterminal state of the same scan.
- Applies the same scan-freshness check to live progress messages.
- Keeps the newest NAS discovery completion state when Server-Sent Events and authenticated snapshot polling arrive out of order.
- No NAS API, Hubitat Parent, driver, discovery protocol, authentication, installation, or device-control logic changed.


## v0.1.12-dev
- Uses actual NAS-reported overall discovery percentage across ICMP and KLAP phases; removes the hardcoded 2% running indicator.
- Displays live reachable, unanswered, identified, and unidentified counts during discovery.
- Preserves visibility of Parent authentication and ownership results when NAS inventory rows contain placeholder values.
- Retains Parent inventory rows as a fallback if the NAS inventory payload is temporarily empty.
- Displays the Console version as v0.1.12-dev.

# Kasa Web Console v0.1.10-dev

## v0.1.8-dev (included baseline)

- Overview now labels the network scan count as Discovered Devices in Range, with a direct bookmark link to Network Discovery settings.
- Replaces the misleading Hubitat reconciled metric with Hubitat Managed Currently, counting discovered devices matched to existing Hubitat records.
- Ready for Installation now counts only authenticated Parent inventory records with AVAILABLE status and no existing Hubitat owner/name.
- Discovery Status now presents four distinct stages: IP Discovery, Protocol & Ownership, Authentication, and Naming.
- Adds a last IP discovery timestamp and a Refresh Discovery action that starts a new NAS network discovery scan.
- Improves typography, contrast, card density, and responsive layout through local CSS overrides in index.html. Existing styles.css is not modified.
- No NAS API, Hubitat Parent, driver, discovery protocol, authentication, or installation logic changed.


## v0.1.9-dev
- Removed Device Inventory from primary navigation and made the complete inventory block available at the bottom of every page.
- Moved Installation History, Recently Identified Devices, Latest Activity, and Management Event History into separate Monitoring & Diagnostics collapsible sections; all start collapsed.
- Made all eight Device Inventory columns sortable.
- Preserved existing discovery, authentication, reconciliation, installation, settings, and event data flows.

## v0.1.10-dev
- Removes the Overview Management connections panel and replaces the top-bar Live updates label with a Status button and three-dot status popup for NAS Console Service, Hubitat Parent, and Universal Driver.
- Moves the primary Discover Devices action from Overview to the Device Inventory header, replacing the former Run discovery control.
- Expands the Overview Discovery Status panel to the full content width.
- Moves IP observations from Discovery into a collapsed Monitoring & Diagnostics subsection.
- Makes sortable inventory headings visibly button-like and adds a sorting hint.
- Displays KLAP transport alongside the application protocol where deviceType identifies the legacy IoT or Smart protocol (for example, KLAP + IoT).
- Increases small supporting text sizes by approximately 10%.
- No NAS API, Hubitat Parent, driver, device-control, authentication, or installation behavior changed.


## v0.1.11-dev
- Restores the missing network-discovery action handler used by both Discover Devices buttons and the Overview Refresh Discovery control. The handler POSTs to the existing NAS `/api/discovery/start` endpoint, waits for completion, refreshes the snapshot, and displays errors in the Console.
- Keeps the primary Discover Devices action on the shared Device Inventory block without unexpectedly navigating away from the current page.
- Builds Device Inventory from the union of NAS-discovered devices and Parent inventory, matching records by normalized MAC and merging authentication/ownership fields. This prevents Parent configuration from hiding network-discovered devices that are not yet in Parent inventory.
- Updates the Console version label to v0.1.11-dev.
- No NAS API, Docker, persistent data, Hubitat Parent, or driver changes.


## v0.1.13-dev
- Forces authenticated API reads to bypass browser caching so discovery polling always reads the current NAS snapshot.
- Refreshes the snapshot when the live event stream opens or reconnects.
- Prevents late progress events from regressing a completed or failed discovery state.
- Polls discovery completion every two seconds and requires the NAS scan-running flag to be clear before treating Step 1 as complete.
- Adds a versioned app.js URL so browsers do not continue using a cached prior Console script after deployment.
- No NAS API, Hubitat Parent, driver, discovery, authentication, installation, or device-control logic changed.


## v1.3.0 — Status popup simplification
- Removed KS200 and HS220 driver indicators from the status popup.
- Removed the Software Versions panel from Overview.
- Added live NAS Console Service and Hubitat Parent versions inline beside their status names.
- Retained color-coded status dots for both services.
