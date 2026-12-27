## v0.9.49 — 2026-12-25
- Processes the resolved `ws-device-activity` record emitted by `alexa-remote2` directly through the existing voice-history normalization, persistence, deduplication, and Parent-forwarding pipeline.
- Uses the resolved record at `activity.data`; no additional polling or separate history store is introduced.
- Retains the existing raw `PUSH_ACTIVITY` refresh path as a fallback; the existing utterance-ID deduplication prevents duplicate heard events when both paths deliver the same record.
- Adds diagnostics for whether the resolved event includes its history record and whether processing inserted or updated an interaction.

## v0.9.48 — 2026-12-24
- Adds INFO-level tracing of Amazon HTTP/2 push command names so live PUSH_ACTIVITY delivery can be distinguished from successful manual voice-history retrieval.
- Logs when a PUSH_ACTIVITY notification is received and queued, then reports history and resolved-record processing counts.
- Reports failed Hubitat Parent callback delivery for normal heard/responded voice events.
- Keeps transcript text, Amazon entry IDs, and device serial numbers out of routine NAS diagnostics; no polling or command-pipeline changes.

## v0.9.46 - 2026-12-24
- Enables `autoQueryActivityOnTrigger` so the existing `PUSH_ACTIVITY` queue resolves against Amazon customer voice-history records.
- Adds diagnostic listeners for raw `PUSH_ACTIVITY`, unknown push commands, and unknown push messages; resolved activity remains diagnostic-only.
- Preserves the existing HTTP/2 push connection and does not add independent polling, Hubitat forwarding, or command-pipeline changes.

## v0.9.45 - 2026-12-24
- Enabled the existing alexa-remote2 HTTP/2 push connection.
- Added diagnostic logging for push connect, disconnect, errors, and `ws-device-activity` payloads.
- Voice activity remains diagnostic-only: no polling, filtering, persistence, or Hubitat forwarding is introduced.

## v0.9.44 — Read-only Amazon voice-history retrieval (2026-12-24)
- Adds an authenticated, explicit POST endpoint to retrieve Amazon `VOICE_HISTORY` records through the existing `alexa-remote2` session.
- Requests the broadest available time range and disables library-level transcript filtering.
- Returns the records and retrieval timing for inspection; does not persist, deduplicate, filter by Echo, forward to Hubitat, or alter Alexa command processing.
- Logs retrieval count and duration only; transcript contents are not written to service logs.

## v0.9.42 — Discovery special-category persistence alignment (2026-12-13)
- Fixed NAS validation/normalization for `ama.selectionRequirements.v1` to preserve the Console's current schema (v7), including `includeGroups`, `includeTiles`, and `includeEchosSpeak`.
- Removed obsolete `includeAlexaNamed` / `includeModeSwitches` normalization from the current selection-requirements record.
- Added regression coverage for the exact special-category payload and fresh-read persistence.
- No Hubitat Parent or Console source changes required.

# Changelog

## v0.9.47 — 2026-12-24
- Adds event-driven voice activity processing from Amazon PUSH_ACTIVITY notifications; no periodic voice-history polling.
- Retains deduplicated resolved voice interactions in `/app/data/voice-activity-history.json` (bounded to 50,000 records).
- Uses the resolved CUSTOMER_TRANSCRIPT record to identify the Echo that actually handled the request; arbitration-only devices do not create normal heard/responded events.
- Forwards concise heard/responded events and optional verbose arbitration/intent diagnostics through the existing authenticated Parent log callback.
- Synchronizes independent Normal and Verbose Voice Activity preferences from Parent registration.
- Exposes read-only history at `GET /api/v1/amazon/voice-activity/history`.


## 0.9.40 - 2026-12-11
- Retains first-exposure failures as disabled NAS endpoint records with structured stage, error code, HTTP status, message, and bounded attempt history; no silent rollback to the Available pool.
- Applies the same retained-failure behavior to single-device and batch exposure, including Parent authorization and Alexa AddOrUpdateReport failures. Previously discovered endpoints retain their prior enabled state while failed reconfiguration details are recorded.
- Adds an explicit, authenticated retry-reset route. It removes only a retained never-discovered failed endpoint after a deliberate Console action; the original failure remains in Console activity history.
- Batch responses now report retained failure counts and always report zero devices returned to Available automatically.
- Keeps failed device-grant diagnostics in the Parent snapshot across subscription rebuilds (Parent v0.7.50).


## 0.9.39 - 2026-12-11
- Adds authenticated Monitoring & Analysis maintenance endpoint to rebuild and verify Parent dynamic Hubitat device grants and subscriptions from enabled NAS endpoint records.
- Waits for the Parent subscription refresh timestamp to advance before reporting completion; records timeout/failure and completion events.
- Reports enabled endpoint authorization gaps and subscription totals without changing endpoint enablement, approval, capability selection, or Alexa exposure.

## v0.9.36 — Parent operations persistence concurrency fix
- Serializes all parent-operations mutations across the complete read-modify-write sequence, preventing concurrent Hubitat event handlers from racing on the same snapshot.
- Gives every staged write a unique exclusive temporary filename and retains atomic rename; cleans up staging files after failures.
- Applies the same serialization to management records, voice tests, monitoring events, exposure events, and legacy imports.
- Adds concurrent monitoring and mixed-mutation regression tests.

## v0.9.35 — Thermostat mode presentation correction
- Prefer Hubitat `thermostatMode` over `physicalThermostatMode` when reporting Alexa thermostat mode. This preserves the intentional dashboard `auto` mode while retaining physical mode for internal operation.
- Adds regression coverage for devices whose dashboard mode is `auto` while physical mode is `heat`.

# Changelog

## v0.9.47 — 2026-12-24
- Adds event-driven voice activity processing from Amazon PUSH_ACTIVITY notifications; no periodic voice-history polling.
- Retains deduplicated resolved voice interactions in `/app/data/voice-activity-history.json` (bounded to 50,000 records).
- Uses the resolved CUSTOMER_TRANSCRIPT record to identify the Echo that actually handled the request; arbitration-only devices do not create normal heard/responded events.
- Forwards concise heard/responded events and optional verbose arbitration/intent diagnostics through the existing authenticated Parent log callback.
- Synchronizes independent Normal and Verbose Voice Activity preferences from Parent registration.
- Exposes read-only history at `GET /api/v1/amazon/voice-activity/history`.


## 0.9.40 - 2026-12-11
- Retains first-exposure failures as disabled NAS endpoint records with structured stage, error code, HTTP status, message, and bounded attempt history; no silent rollback to the Available pool.
- Applies the same retained-failure behavior to single-device and batch exposure, including Parent authorization and Alexa AddOrUpdateReport failures. Previously discovered endpoints retain their prior enabled state while failed reconfiguration details are recorded.
- Adds an explicit, authenticated retry-reset route. It removes only a retained never-discovered failed endpoint after a deliberate Console action; the original failure remains in Console activity history.
- Batch responses now report retained failure counts and always report zero devices returned to Available automatically.
- Keeps failed device-grant diagnostics in the Parent snapshot across subscription rebuilds (Parent v0.7.50).


## v0.9.34 — Thermostat release identity correction
- Republishes the v0.9.33 thermostat implementation with runtime config, package metadata, and current release/deployment documentation aligned to v0.9.34.
- No thermostat behavior or dependency versions intentionally changed. Historical v0.9.32 and v0.9.33 entries are retained.

## v0.9.33 — Alexa ThermostatController foundation
- Adds Alexa.ThermostatController v3.2 discovery with dual lower/upper setpoints, supported-mode discovery, SetTargetTemperature, AdjustTargetTemperature, and SetThermostatMode.
- Adds thermostat ReportState and automatically includes Alexa.TemperatureSensor for thermostat endpoints.
- Routes thermostat commands through the authorized Hubitat Parent and uses Hubitat-confirmed post-command state so driver-enforced limits and separation remain authoritative.
- Preserves physicalThermostatMode precedence and driver safety interlocks; no Centralite driver changes.
- Does not advertise fan control, hold duration, scheduling, or live validation.

## v0.9.32 — Hubitat button event support
- Adds independent NAS adapters for PushableButton, HoldableButton, and DoubleTapableButton while retaining three separate capability keys.
- Discovers Alexa.SimpleEventSource instances per physical button, with supported single-push, long-push, and double-tap events based on the selected Hubitat capabilities.
- Adds authenticated Parent-to-NAS button-event delivery and Alexa Event Gateway SimpleEvent messages; button events remain stateless and do not enter ReportState or state deduplication.
- Preserves stable per-button Alexa instance identifiers across endpoint re-registration and carries Hubitat numberOfButtons metadata into discovery.
- Adds automated discovery and event-payload tests.


## v0.9.31 — Alexa ColorController
- Adds Alexa.ColorController discovery, SetColor, HSB state normalization, ReportState, and proactive color ChangeReport.
- Converts Alexa HSB (hue 0–360, saturation/brightness 0–1) to Hubitat setColor hue/saturation/level (0–100).
- Leaves driver-specific colorName generation entirely to Hubitat; AMA does not maintain a shared color-name table.
- Updates the Console capability matrix to mark ColorTemperature LIVE VALIDATED after the Office Test Lamp end-to-end test.


## v0.9.30 — Alexa ColorTemperatureController
- Adds Alexa.ColorTemperatureController discovery, SetColorTemperature, IncreaseColorTemperature, DecreaseColorTemperature, Kelvin state normalization, ReportState, and proactive ChangeReport support when Event Gateway authorization is available.
- Routes color-temperature commands through the Hubitat Parent callback; NAS does not directly execute Hubitat commands.
- Uses Hubitat's standard colorTemperature attribute and setColorTemperature(Kelvin) command.
- Preserves existing Switch, Brightness, Fan, Contact, Motion, Temperature, and Humidity adapters.
- Hubitat Parent updated to v0.7.40; AMA Console updated to v0.8.24.


## v0.9.29 — Explicit Alexa exposure function selection and diagnostics
- Adds persistent per-device Alexa function selection in the Console Approval stage; supported functions default selected, but each function can be explicitly included or excluded before exposure.
- Adds a visible Exposure Batch function summary so the selected interfaces can be reviewed before submission.
- Persists function selections in the NAS-owned Console settings document with strict capability validation.
- Reports the exact normalized endpoint capabilities and Alexa interface names included in AddOrUpdateReport, in the exposure response and activity/telemetry records.
- Adds regression coverage proving a dimmable light AddOrUpdateReport contains both Alexa.PowerController and Alexa.BrightnessController.
- Hubitat Parent remains v0.7.39; no Parent code change in this release.


## v0.9.28 - 2026-12-10 - SwitchLevel / Alexa brightness foundation
- Adds the Alexa.BrightnessController adapter with SetBrightness, AdjustBrightness, brightness normalization, and ReportState support.
- Routes Hubitat brightness commands through the registered Parent callback, including optional transition duration; omitted/zero duration remains immediate.
- Reports Hubitat level changes back into AMA state and sends Alexa ChangeReport when Event Gateway authorization is available.
- Preserves existing PowerController behavior and all existing sensor/fan capability adapters.


## v0.9.27 - 2026-12-09
- Makes individual AMA endpoint removal complete locally even when Alexa DeleteReport cannot be delivered (for example, after the Echo Skill has been removed). Alexa notification remains best-effort and its result is returned to the Console.
- Removes explicit cross-inventory relationships tied to the deleted AMA endpoint and refreshes the Parent endpoint registry after removal.
- Preserves all other AMA endpoints, Amazon inventory, Hubitat inventory, Console settings, authentication, and operational history.


## v0.9.26 - 2026-12-02
- Adds NAS-owned persistence for consolidated Parent management records, voice-test history, and exposure history, with an acknowledged legacy-state import path.
- Parent Console snapshots are composed by NAS from its existing Hubitat/Amazon inventories and NAS-owned operational records while preserving the established response fields.
- Moves the Console inventory scan to the NAS direct Hubitat inventory API; Parent no longer scans and retains a second full Hubitat device catalogue.
- Removes Parent-side persistent copies of Hubitat inventory, Amazon inventory, installed-driver catalogue, AMA endpoint registry snapshot, and duplicate subscription details after successful NAS connection/migration.
- Keeps only the active endpoint-to-device subscription map required for Hubitat event routing, plus compact operational status.
- Adds Parent-side send-if-changed suppression for normalized endpoint state, with forced initial-state synchronization and cache pruning when endpoint subscriptions change.
- Preserves existing Alexa endpoint state, capability adapters, command callbacks, exposure workflow, and Console snapshot field compatibility.


## v0.9.24 - 2026-12-01
- Extends direct Hubitat inventory refresh to retrieve both the complete `/hub2/devicesList` device tree and `/device/listWithCapabilities/json` capability declarations.
- Joins capability declarations to the complete device tree by stable Hubitat device ID, including nested child devices, and persists both together as one successful inventory snapshot.
- Treats failure of either live Hubitat source as a failed refresh so the API can return the last complete cached snapshot marked stale rather than presenting partial data as fresh.
- Derives the capability-list URL from `HUBITAT_DEVICES_URL`; an optional `HUBITAT_CAPABILITIES_URL` override is available without requiring a change to the existing `.env`.
- No changes to Alexa exposure, Parent authorization, Amazon inventory, or the Hubitat Parent app.

## v0.9.23 - 2026-12-01
- Corrects Stage 4B batch Exposure activity so `ama_endpoint_exposed` is recorded only after the Parent dynamic authorization is verified and Alexa accepts the targeted `AddOrUpdateReport`.
- Prevents a provisional NAS endpoint registration from being recorded as a completed exposure when the later Parent verification or Amazon notification fails.
- Retries Alexa Event Gateway HTTP 429, 500, and 503 responses, and transport timeouts, up to three times with at least one second between attempts.

## v0.9.22 - 2026-11-30
- Completes Stage 4B exposure with targeted Alexa.Discovery.AddOrUpdateReport after AMA registration and verified Parent authorization.
- Adds targeted Alexa.Discovery.DeleteReport before removing an AMA endpoint; failed Alexa removal retains the endpoint for retry.
- Exposure success now requires Alexa Event Gateway acceptance (HTTP 202), not merely an AMA registry write. If the targeted report cannot be delivered, the endpoint remains registered and the batch item remains failed/retryable.
- Keeps household-wide Alexa discovery as a separate commissioning/reconciliation operation.


## v0.9.21 - 2026-11-30
- Adds Alexa Fan endpoints with FAN display category and Alexa.PowerController on/off semantics.
- Adds optional Fan.Speed Alexa.RangeController support for Hubitat FanControl devices, including standard low-to-high speed commands.
- Routes Alexa power and fan-speed commands through the registered Hubitat Parent callback; removes the direct NAS-to-Hubitat runmethod command path.
- Allows Stage 4B to register endpoints before dynamic Parent authorization, then verifies the Parent grant after registry refresh; endpoints are disabled if the grant cannot be verified.
- Preserves existing Switch and sensor adapters and state reporting.

- Records directive type, response type, Alexa error type, endpoint count, and processing duration without logging tokens or request bodies.
- Adds focused Control Center cache-status and live-snapshot diagnostics, including fallback causes and connection-state source.
- Adds inbound/outbound HTTP status and duration tracing for the Alexa directive and Control Center status routes.
- No intended changes to exposure, inventory, account linking, discovery response behavior, or Hubitat command execution.

## v0.9.12
- Replaced metadata-only Connections & Security reporting with visible configured values for development.
- Included actual .env configuration values and persisted token/session/Hubitat callback contents in the API-key-protected inventory endpoint.
- Added Console API base/key and Influx token fields to the inventory contract.
- Added OAUTH_CLIENT_SECRET to the environment example.
- Deployment package continues to exclude live `.env` and `/data`; no runtime state is overwritten.
- Production security lockdown remains explicitly deferred.

## v0.9.10 — Cache-only Console status
- Adds authenticated GET `/v1/console/status`, a NAS-local status hydration endpoint. It reads the persisted Parent snapshot, NAS runtime callback counters, AMA registry, activity, and persisted integration verification results.
- Does not call Hubitat, Amazon, or InfluxDB and does not run the live Parent snapshot workflow.
- Retains `/v1/console/snapshot` as an explicit live diagnostic/refresh endpoint.

## v0.9.9 — Persistent source caching and scheduled refresh
- Persists Alexa Groups on the NAS; GET reads cache and POST /v1/amazon/groups/refresh performs live retrieval.
- GET /v1/hubitat/inventory now reads the NAS cache; POST remains the explicit live refresh.
- Adds background refresh of Hubitat inventory, Amazon household inventory, and Alexa Groups.
- Configurable with INVENTORY_REFRESH_INTERVAL_MINUTES (default 360; 0 disables).
- Browser initialization and navigation can read cached domains without contacting Amazon.

## v0.9.8 — Dedicated Alexa Groups retrieval
- Adds a read-only `/v1/amazon/groups` endpoint using `getSmarthomeGroups()` from the authenticated alexa-remote2 session.
- Returns the full `applianceGroups` records and hierarchy; reports the actual group count.
- Keeps Alexa Groups separate from the Amazon household device inventory.

# Changelog

## v0.9.47 — 2026-12-24
- Adds event-driven voice activity processing from Amazon PUSH_ACTIVITY notifications; no periodic voice-history polling.
- Retains deduplicated resolved voice interactions in `/app/data/voice-activity-history.json` (bounded to 50,000 records).
- Uses the resolved CUSTOMER_TRANSCRIPT record to identify the Echo that actually handled the request; arbitration-only devices do not create normal heard/responded events.
- Forwards concise heard/responded events and optional verbose arbitration/intent diagnostics through the existing authenticated Parent log callback.
- Synchronizes independent Normal and Verbose Voice Activity preferences from Parent registration.
- Exposes read-only history at `GET /api/v1/amazon/voice-activity/history`.


## 0.9.40 - 2026-12-11
- Retains first-exposure failures as disabled NAS endpoint records with structured stage, error code, HTTP status, message, and bounded attempt history; no silent rollback to the Available pool.
- Applies the same retained-failure behavior to single-device and batch exposure, including Parent authorization and Alexa AddOrUpdateReport failures. Previously discovered endpoints retain their prior enabled state while failed reconfiguration details are recorded.
- Adds an explicit, authenticated retry-reset route. It removes only a retained never-discovered failed endpoint after a deliberate Console action; the original failure remains in Console activity history.
- Batch responses now report retained failure counts and always report zero devices returned to Available automatically.
- Keeps failed device-grant diagnostics in the Parent snapshot across subscription rebuilds (Parent v0.7.50).


## v0.9.31 — Alexa ColorController
- Adds Alexa.ColorController discovery, SetColor, HSB state normalization, ReportState, and proactive color ChangeReport.
- Converts Alexa HSB (hue 0–360, saturation/brightness 0–1) to Hubitat setColor hue/saturation/level (0–100).
- Leaves driver-specific colorName generation entirely to Hubitat; AMA does not maintain a shared color-name table.
- Updates the Console capability matrix to mark ColorTemperature LIVE VALIDATED after the Office Test Lamp end-to-end test.


## v0.9.22 - 2026-11-30
- Completes Stage 4B exposure with targeted Alexa.Discovery.AddOrUpdateReport after AMA registration and verified Parent authorization.
- Adds targeted Alexa.Discovery.DeleteReport before removing an AMA endpoint; failed Alexa removal retains the endpoint for retry.
- Exposure success now requires Alexa Event Gateway acceptance (HTTP 202), not merely an AMA registry write. If the targeted report cannot be delivered, the endpoint remains registered and the batch item remains failed/retryable.
- Keeps household-wide Alexa discovery as a separate commissioning/reconciliation operation.


## v0.9.7 — Stage 3 room assignment settings

- Adds validated NAS persistence for `amaConsole.deviceRooms.v1`, storing per-Hubitat-device room overrides independently of device names.
- Preserves existing Console settings and all Alexa, Hubitat, Contact Sensor, and Event Gateway behavior.

## v0.9.6 — NAS-backed Alexa Device Names for Stage 3A

- Adds the validated NAS Console setting `amaConsole.deviceExposureNames.v1` for per-Hubitat-device Alexa-facing names.
- Preserves all existing settings, endpoint records, Contact Sensor reporting, and Event Gateway authorization.
- Does not create or expose Alexa endpoints; name preparation remains separate from final exposure approval.


## v0.9.5 — Console review settings compatibility

- Adds NAS persistence support for `amaConsole.deviceCompatibilityReviews.v1`, including per-device fingerprint, human Reviewed state, and update timestamp.
- Discards obsolete PASS/FAIL review fields so only the current human Reviewed confirmation is retained.
- Fixes the Console v0.7.48+ migration contract: per-device review records are now an accepted NAS setting and no longer cause the complete settings migration to be rejected.
- No changes to Alexa directives, Contact Sensor reporting, Event Gateway authorization, Hubitat Parent APIs, or live `.env`/`data/` contents.


## v0.9.4 - 2026-11-26 - Complete Contact Sensor reporting

- Advertises `Alexa.ContactSensor.detectionState` as retrievable and proactively reported.
- Adds `Alexa.Authorization.AcceptGrant` processing and the Login with Amazon event-gateway authorization-code exchange.
- Persists LWA event access/refresh tokens in the NAS `data/` directory and refreshes access tokens before expiry; event delivery retries once after HTTP 401.
- Sends `Alexa.ChangeReport` for Contact Sensor transitions received from Hubitat, with the real Hubitat event timestamp and `PHYSICAL_INTERACTION` cause.
- Sends the initial stored Contact Sensor state after Alexa discovery using `PERIODIC_POLL`, for low-power sensors.
- Persists per-property sample timestamps so ReportState and ChangeReport remain consistent.
- Includes the unchanged-state context properties and `Alexa.EndpointHealth.connectivity` in Contact Sensor ChangeReports.
- Adds an authenticated Event Gateway status endpoint for configuration and grant diagnostics.
- Adds Contact Sensor event, timestamp, persistence, grant, refresh, and gateway payload tests.

## v0.9.3 — 2026-11-26 — Coordinated capability framework release

- Promotes the NAS capability adapter framework from the review build into a coordinated development release based on the supplied v0.8.7 source.
- Keeps Alexa discovery isolated to enabled records in the AMA endpoint registry; the Amazon household inventory is never used as an endpoint source.
- Supports Switch, Contact Sensor, Motion Sensor, Temperature Sensor, and Humidity Sensor adapter declarations and retrievable ReportState properties.
- Preserves v0.8.7 Switch records that have no capability metadata; partial sensor updates do not overwrite unrelated capability state.
- Adds persistent NAS-owned Console settings at `data/console-settings.json`, within the existing `./data:/app/data` volume.
- Aligns Hubitat Parent v0.7.24 and Candidate Selection v0.3.4 with registry-driven endpoint subscriptions, authorized device I/O, current-state synchronization, and capability-specific Hubitat state updates.
- Updates Console v0.7.40 to load/save operational decisions through the NAS and accurately identify sensor adapters as retrievable foundations.
- Proactive Alexa ChangeReport delivery and the full Console endpoint exposure approval workflow remain future iterations; sensor properties are declared retrievable, not proactively reported.
- Runtime `.env`, existing `data/`, OAuth state, Amazon session, and live inventory files are not included in the NAS release archive and must be preserved during deployment.

## v0.9.2 — Capability framework and shared Console configuration (superseded review build)

- Starts directly from the user's November 26 NAS v0.8.7 backup. The previously generated v0.8.8 package is discarded and is not merged.
- Adds a NAS-side Alexa capability adapter registry. The Alexa directive router delegates discovery declarations, command translation, state normalization, and ReportState property construction to adapters.
- Adds initial Switch, Contact Sensor, Motion Sensor, and Temperature Sensor adapters. Switch continues to support TurnOn/TurnOff; sensors support retrievable state. Proactive ChangeReport delivery is not implemented yet.
- New endpoint records carry normalized capability keys. Existing records without capability metadata retain the v0.8.7 Switch behavior. Partial sensor state updates do not overwrite unrelated capability state.
- Adds NAS-persisted Console configuration at `data/console-settings.json`, served by authenticated GET/PATCH `/api/v1/console/settings`. Validated settings include Discovery exclusions/requirements, capability selections, special categories, classification defaults, assignment rules, device assignments, and stage completion.
- Console v0.7.40 loads and saves those operational decisions through the NAS. Display-only settings remain browser-local. Existing supported browser-local operational settings are migrated on first load.
- Coordinates with Hubitat Parent v0.7.23 and Candidate Selection v0.3.4 for registry-driven subscriptions and authorized Hubitat device I/O.
- Review iteration only: do not deploy until proactive sensor reporting, Console endpoint capability/exposure management, and live end-to-end testing are complete.

## v0.8.7 — 2026-11-24
- Adds authenticated APIs to list, create, and remove explicit cross-inventory relationships.
- Stores Hubitat device ID, Amazon entityId, and AMA endpoint ID independently; at least two IDs are required.
- Prevents source IDs from being assigned to multiple relationship records.
- Normalizes Amazon entityId from entityId fields only; applianceId remains separate and is never substituted.
- Adds Amazon source classification from driverIdentity namespace/identifier and manufacturer evidence.
- Preserves independent inventories and prohibits name/pattern-based relationship inference.


## v0.8.6 — Hubitat inventory refresh fix (2026-11-21)

- Imports the shared service configuration into the Hubitat inventory module so the configured Hubitat devicesList URL is available during live refresh.
- Fixes the `config is not defined` runtime error; cached inventory remains intact and is replaced only after a successful live retrieval.
- No API contract, inventory schema, Amazon session, AMA endpoint registry, or relationship data changes.


## v0.8.5 — Inventory module separation (2026-11-21)

- Introduced `ama-inventory.js` as the AMA-managed endpoint lifecycle layer and `ama-inventory-store.js` as its persistence layer.
- AMA-managed endpoint records now persist in `ama-inventory.json` with a schema version, inventory name, update timestamp, and record count. Existing `devices.json` records are read as a one-time migration source; the legacy file is not deleted.
- Split Amazon authentication/session management into `amazon-auth.js`.
- Split Amazon household inventory retrieval and normalization into `amazon-inventory.js`, with persistence isolated in `amazon-inventory-store.js`.
- Amazon household inventory JSON now carries a schema version, inventory name, source, retrieval timestamp, and record count.
- Updated Alexa directives and API routes to use the AMA inventory domain module.
- Removed the duplicate `GET /v1/devices` route.
- Kept temporary compatibility exports for the previous `amazon.js` and `device-store.js` module paths while the Parent and Console contracts are migrated.
- No Amazon-native identity mapping is asserted by this release; the raw Amazon record remains preserved for later verification.


## 0.8.4 — 2026-11-20
- Adds NAS-owned direct retrieval of the complete Hubitat `/hub2/devicesList` inventory.
- Normalizes Hubitat `name` to Hubitat Label and `secondaryName` to Hubitat Device Name while preserving every raw device data field.
- Flattens nested child-device entries and retains optional room name/ID values when present.
- Persists the last successful complete inventory in `data/hubitat-inventory.json`; failed refreshes retain and serve the last successful snapshot with stale status.
- Adds authenticated direct inventory retrieval and refresh routes for AMA Console.
- Does not change Parent registration, legacy scan route, Amazon exposure, OAuth, or existing data stores.

## v0.8.3 - Persisted Core connection verification
- Adds NAS-persisted Hubitat-to-NAS connection-test timestamp and result.
- Adds NAS-persisted InfluxDB test-write verification timestamp and result, including the last successful test-write timestamp.
- Exposes verification evidence in the authenticated Console snapshot.
- Preserves existing Hubitat registration, inventory, Amazon authentication, OAuth, InfluxDB configuration, device registry, and legacy APIs/data.

## v0.8.2 - NAS-owned Alexa endpoint status in Console snapshot
- Adds the enabled AMA endpoint registry summary to the authenticated Console snapshot.
- Reports registered enabled endpoints separately from endpoints actually returned in an Alexa Discover response.
- Includes the latest successful discovery-response observation timestamp.
- Supports standalone simulated/test endpoints as well as Hubitat-backed endpoints; does not infer connected status from the Hubitat candidate inventory.
- Does not change Alexa discovery, command handling, Amazon authentication, OAuth, credentials, persistent device records, or Echos Speak.

## v0.8.0 - NAS-owned AMA Console service boundary
- Adds authenticated Parent registration, NAS-owned Console snapshot composition/cache, scan orchestration, and activity history.
- Console reads and writes only through the local NAS API; it does not contact Hubitat or Alexa directly.
- NAS fetches the registered Parent snapshot/scan URLs, stores the latest successful snapshot and operation history, and returns stale cached data with an explicit degraded status if Hubitat is temporarily unreachable.
- Adds strict CORS allow-list for the private myama portal origins.
- Preserves existing Amazon authentication, OAuth, Alexa directive, device registry, telemetry, InfluxDB, and legacy APIs/data formats.

## v0.7.4 - Alexa discovery observation tracking
- Records when Alexa invokes the AMA Smart Home discovery handler and which enabled AMA endpoint IDs are returned.
- Persists per-endpoint last discovery time and response count; exposes these observations through the authenticated read-only device registry.
- Discovery remains successful if the optional audit write fails. Amazon household inventory remains the separate confirmation of endpoint presence/ownership.

# Alexa Manager Advanced NAS Changelog


## v0.7.3 - 2026-11-12
- Synchronizes the runtime-reported service version with the package version (`0.7.3`), so health, status, monitoring, startup logs, and Influx telemetry report the same release.
- Replaces the stale 0.7.0 README with documentation for the current 0.7.3 NAS service, current APIs, current Amazon inventory integration, monitoring behavior, and deployment workflow.
- Updates deployment instructions to describe the complete backup/archive model used for this installation, including `.env` and the `data/` snapshot, while clearly distinguishing a source overlay from restoring runtime data.
- Documents the current InfluxDB configuration as `DundeeHome / HubAlexa` and clarifies that the test-write endpoint is an explicit diagnostic operation independent of continuous telemetry enablement.
- Corrects version references and removes obsolete companion-app release references from the NAS documentation.
- No changes to Amazon authentication/session behavior, OAuth behavior, API-key handling, InfluxDB write behavior, device exposure, or the running data format.

## v0.7.2 - 2026-11-11
- Adds an install-time, AMA-local compatibility patch to the installed `alexa-cookie2` proxy.
- Removes only Amazon's `upgrade-insecure-requests` directive from proxied Content-Security-Policy headers, preventing browser HTTPS upgrades of the local HTTP-only login proxy.
- Preserves other CSP directives, Amazon redirects, cookie handling, proxy listener behavior, and the Echos Speak authentication/session lifecycle model.
- Patch is reapplied automatically during `npm install` / Docker image builds and is idempotent.
- Does not modify Echos Speak, persistent Amazon session data, inventory data, Hubitat APIs, or Docker Compose configuration.

## v0.7.1 - 2026-11-11
- Reworks Amazon authentication to follow the proven Echos Speak `alexa-remote2` session lifecycle.
- Uses US Amazon region and English login settings (`amazon.com`, `en_US`, `en-US`, `alexa.amazon.com`).
- Uses the complete `formerRegistrationData` payload for persistent session storage and restoration, including the local cookie expected by `alexa-remote2`.
- Adds explicit Amazon session validation and a 15-minute validation watchdog.
- Separates `AUTHENTICATING`, `AUTHENTICATED`, `AUTH_REQUIRED`, `DEGRADED`, and `ERROR` states.
- Keeps Amazon session and household inventory files separate from Hubitat device registry and OAuth storage.
- Retains read-only household inventory retrieval through `getSmarthomeDevicesV2()`.
- Preserves existing Hubitat, OAuth, monitoring, and InfluxDB APIs.

## v0.7.0 - 2026-11-11
- Initial Amazon household inventory integration and login proxy.


## 0.8.1 - 2026-11-19
- Added runtime Alexa Smart Home callback counters and last-received / last-success timestamps to the authenticated Console snapshot.
- A callback is counted successful when the directive handler returns a non-ErrorResponse event.
- Callback evidence is in-memory and resets when the NAS service restarts; it is operational evidence, not a durable audit log.
- Existing authenticated InfluxDB test-write endpoint is unchanged; Console can invoke it deliberately to validate the configured writer token.

## v0.9.13 — Connections & Security API route
- Registers the existing security inventory provider at `GET /api/v1/console/security-inventory` behind the standard API-key middleware.
- Fixes the Settings > Connections & Security HTTP 404. No credential or persistent-data changes.

## 0.9.14 — Stage 4 Exposure Batch
- Added authenticated batch registration for explicitly approved Console devices.
- Validates each Hubitat device against the NAS-owned direct Hubitat inventory; no Parent candidate selector is required.
- Persists the complete Console exposure configuration (classification, primary type, identity, room, Alexa Group, preparation, and approval) with each AMA endpoint.
- Removed transient runtime token/session/callback records from the Connections & Security credential list; retained .env, Console source credentials, endpoints, and persistent-data locations.


## 0.9.15 — Remove Parent selector from exposure and command path
- NAS Exposure Batch validates approved devices against its direct Hubitat inventory and registers them without Parent command or registry-refresh callbacks.
- Alexa Switch commands now execute directly through Hubitat's local `/device/runmethod` endpoint; AMA records no longer require or store a Parent `commandUrl`.
- Removed Parent registry-refresh dependency from single exposure, batch exposure, compatibility registration, and endpoint removal.
- Corrected service version metadata so `/api/health` reports `0.9.15`, matching package metadata.
- Preserves existing `.env` and mounted `data/` at deployment.


## v0.9.17 — Parent Alexa discovery proxy
- Accepts an optional validated `discoveryUrl` in the Parent registration, preserving compatibility with older Parent registrations.
- Adds the API-key-protected `POST /v1/console/alexa-discovery` proxy route to invoke the Parent-owned voice discovery sequence.
- Records accepted/rejected discovery requests in Console activity and telemetry.
- No changes to Alexa directives, endpoint registration, capabilities, or persistent inventory.


## v0.9.18
- Expose the live NAS Alexa capability adapter registry to the Console.
- Persist per-capability implementation and real-device test milestones in NAS console settings.


## v0.9.19 — version correction
- Correct runtime appVersion to 0.9.19 so /api/health and startup logs agree with package metadata.
- Retain NAS-authoritative Alexa capability registry and persisted implementation milestones.

## v0.9.38 - 2026-12-11
- Records failed exposure attempts in Console activity and telemetry, and sends a WARN message to the Hubitat Parent log bridge.
- Removes failed provisional first-exposure registrations so devices can be retried without manual endpoint cleanup; previously Alexa-discovered endpoints are preserved.
- Adds dry-run-first recovery for legacy disabled, never-discovered Hubitat endpoint registrations.
- Corrects the runtime-reported service version.


## v0.9.41 - Discovery prefix exclusion persistence
- Adds NAS allow-list and validation for `ama.discoveryPrefixExclusionRules.v1`, the user-managed Discovery prefix exclusion collection used by Console.
- Persists rule IDs, prefixes (including intentional trailing spaces), descriptions, and enabled flags through the existing authenticated Console settings PATCH/GET API.
- Adds store regression coverage proving rules survive a fresh read and malformed rules are rejected.
- No changes to Amazon authentication, Hubitat inventory, Alexa endpoints, or existing persistent data.


## v0.9.43
- Added NAS-validated persistence for the two independent Platform Readiness filters: AMA-managed and Already in Alexa.
- Preserved fresh-read verification through the existing Console settings endpoint.
