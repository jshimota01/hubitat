/**
 * Alexa Manager Advanced (AMA) - Parent Application
 * Hubitat Elevation C-7 | Namespace: jshimota
 * Version: 0.7.67
 *
 * Purpose:
 * Local-first consolidated parent application providing the Hubitat-to-NAS
 * communication, subscription, and device-execution adapter.
 *
 * The Console owns device-management policy and workflow. The NAS owns persistent
 * AMA data and orchestration. The Parent is a local Hubitat execution adapter
 * that retrieves requested device data, executes authorized commands, manages
 * subscriptions, and returns results through the NAS.
 * Durable inventories, management records, and operational histories are NAS-owned.
 * The Parent retains only active execution state and compact diagnostics.
 *
 * Design boundaries:
 * - The AMA NAS owns Alexa capability semantics, directive translation, endpoint registry, and state orchestration.
 * - Hubitat requires apps to be granted device access through a selector. The
 *   Parent's hidden access grant is a platform permission boundary, not an AMA
 *   inventory, selection policy, approval list, or source of Console decisions.
 * - Hubitat remains authoritative for physical device state and execution.
 * - Console and NAS own management policy and stored data; the Parent does not
 *   maintain a competing management workflow.
 * - Hubitat-side InfluxDB reporting is an independent destination, not routed
 *   through the NAS.
 **/
/**
 * Copyright 2026 James Shimota
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at:
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 **/
/**
 * Changelog:
 * v0.7.67 - 2026/12/24 - Keeps logging preference changes out of Parent reinitialization.
 *   - Logging-only changes update the saved settings baseline and logging transition state without unsubscribing or rebuilding NAS-managed device subscriptions.
 *   - Operational setting changes and code-version updates retain the existing initialization path.
 *   - Prevents the automatic Debug logging timeout from triggering an unnecessary full subscription rebuild.
 * v0.7.66 - 2026/12/24 - Adds Error logging to Parent logging preference transition detection.
 *   - Tracks Error logging state on install and reports enabled/disabled transitions on save.
 *   - Treats Error logging preference changes as settings changes requiring Parent reinitialization.
 * v0.7.65 - 2026/12/24 - Includes logging preference changes in the Parent save lifecycle decision.
*   - Logging preference transitions now count as settings changes and trigger reinitialization.
*   - Determines and logs the lifecycle outcome only after all settings changes are evaluated.
* v0.7.64 - 2026/12/24 - Restores straightforward, three-outcome app save lifecycle logging.
 *   - Logs every Done as unchanged, settings saved, or application version updated.
 *   - Reports logging preference transitions independently, following the Echos Speak pattern.
 *   - Keeps settings snapshots as the initialization decision only; lifecycle reporting is unconditional.
 * v0.7.63 - 2026/12/24 - Keeps first-run settings snapshot migration from reporting every setting as changed.
 *   - Emits a concise save confirmation when upgrading from the legacy snapshot format.
 *   - Lists only actual setting differences after the new snapshot baseline is established.
 * v0.7.62 - 2026/12/24 - Fixes settings snapshot type mismatch in updated().
 *   - Returns the settings snapshot as a Map, matching the lifecycle comparison logic.
 *   - Safely establishes a new Map snapshot when upgrading from the prior String-based snapshot.
 *   - Preserves unconditional settings-save logging and setting-name change reporting.
 * v0.7.61 - 2026/12/24 - Restores unconditional settings-save lifecycle logging.
 *   - Logs an Info-level "Settings changed and saved" message whenever any app setting changes, regardless of Debug/Trace/Info preference switches.
 *   - Lists changed setting names without exposing their values; logs version-only updates separately.
 *   - Keeps Debug/Trace for detailed initialization diagnostics.
 * v0.7.60 - 2026/12/24 - Adds end-to-end diagnostics for Parent/NAS callback and device-event paths.
 *   - Logs NAS callback receipt, source, level, acceptance, and voice-activity routing at Debug/Trace.
 *   - Adds registration and endpoint-registry request/response diagnostics, including callback URL presence and subscription totals.
 *   - Adds explicit Debug event markers for inbound Hubitat device events while preserving detailed Trace payloads.
 *   - Preserves NAS routes, registration fields, event normalization, state delivery, and all existing behavior.
 * v0.7.59 - 2026/12/24 - Connects independent voice activity preferences to NAS push-driven reporting.
 *   - Synchronizes Normal and Verbose Voice Activity preferences during Parent registration.
 *   - Stores deduplicated resolved interactions on NAS and forwards concise heard/responded events when enabled.
 *   - Forwards verbose arbitration and activity diagnostics independently of general Parent debug logging.
 * v0.7.57 - 2026/12/24 - Standardizes Parent logging under the fixed app label and reduces routine INFO noise.
 *   - Uses the exact label 'Alexa Manager Advanced' without version numbers for the Hubitat app and all Parent log prefixes.
 *   - Logs a single concise INFO event when the Alexa Discovery button is pressed; detailed submission flow moves to DEBUG.
 *   - Moves routine install, update, initialization, and uninstall lifecycle messages to DEBUG.
 *   - Removes the obsolete Show Version in App Label preference.
 * v0.7.56 - 2026/12/24 - Simplifies Alexa discovery to a single direct discover command.
 *   - Removes the mute/unmute commands and all discovery sequencing delays.
 *   - Issues only voiceCmdAsText('discover') through the selected Echo.
 *   - Reports the command as submitted without claiming the asynchronous bridge operation completed.
 * v0.7.54 - 2026/12/24 - Reorganizes Parent preferences and introduces independent voice activity controls.
 *   - Groups NAS service, Alexa discovery/voice activity, startup recovery, and diagnostics into collapsible sections.
 *   - Adds independent Normal and Verbose Voice Activity settings as the first UI/configuration stage.
 *   - Removes the obsolete visible Access Grant section while preserving existing authorization resolution and legacy setting fallback.
 * v0.7.53 - 2026/12/17 - Adds opt-in local Parent diagnostics and an on-demand snapshot.
 *   - Counts Hubitat events, normalized events, unchanged-state suppression, and NAS state requests/results/timings.
 *   - Diagnostics remain in Parent state and are never transmitted to the NAS.
 * v0.7.52 - 2026/12/17 - Adds the Virtual Mode Status Tracker Tile selector to the Parent GUI.
 *   - Adds a single-device capability.sensor selector in a visible Startup Recovery section.
 *   - Uses the same Hubitat selector type and device label as Echos Speak Environment Manager.
 *   - Preserves v0.7.51 dynamic-grant authorization reporting and all existing Parent APIs.
 * v0.7.51 - 2026/12/17 - Includes every currently resolvable dynamic Hubitat device grant in the Parent authorization snapshot.
 *   - Builds Exposure Batch authorization IDs from verified dynamic grants, not only devices with active subscriptions.
 *   - Rechecks each dynamic grant through the existing authorized-device resolver so stale or unresolved grants are excluded.
 *   - Preserves manual Access Grant IDs, NAS-owned endpoint policy, and device subscription behavior.
 * v0.7.50 - 2026/12/11 - Preserves failed dynamic device-grant diagnostics across subscription rebuilds.
 * v0.7.49 - 2026/12/11 - Adds NAS-originated operational log messages.
 *   - Registers an authenticated /console/log callback with the AMA NAS.
 *   - Accepts bounded single-line messages at info, debug, trace, warn, or error level.
 *   - Prefixes forwarded messages with AMA NAS for clear source identification.
 * v0.7.48 - 2026/12/11 - Reduces routine Parent logging noise.
 *   - Moves initialization, registry, connection-verification, registration, and subscription summaries to Debug.
 *   - Moves per-device dynamic access-grant resolution messages to Trace.
 *   - Preserves Info for meaningful lifecycle activity and leaves all warnings/errors visible.
 * v0.7.47 - 2026/12/11 - Makes Parent settings snapshots safe for Hubitat device selections.
 *   - Serializes selected device references by device ID instead of calling toString() on Hubitat device objects.
 *   - Prevents stale/unresolved device references from invoking getDisplayName() during updated() when snapshotting settings.
 *   - Preserves NAS-owned Hubitat inventory refresh; the Parent access grant remains a separate authorization list.
 * v0.7.46 - 2026/12/11 - Prevents app-label refresh failures from interrupting Parent updates.
 *   - Guards the optional Hubitat app-label lookup/update and logs a warning if Hubitat cannot resolve the display name.
 *   - Preserves the Parent update lifecycle, settings snapshot, initialization, and Console refresh logging.
 * v0.7.45 - 2026/12/11 - Logs AMA Console Hubitat inventory refresh requests at the Parent.
 *   - Adds an immediate Info log when the Parent receives the Console refresh request, before forwarding it to the NAS.
 *   - Preserves the existing NAS refresh request, completion logging, and inventory ownership.
 * v0.7.44 - 2026/12/10 - Reports dashboard-facing thermostatMode to Alexa instead of physicalThermostatMode.
 *   - Preserves intentional Auto mode used by dual-setpoint Hubitat dashboards; physical mode remains available internally.
 * v0.7.43 - 2026/12/10 - Adds Alexa ThermostatController command execution and state synchronization.
 *   - Subscribes to thermostat ambient temperature, dual setpoints, physical mode, and operating mode attributes.
 *   - Executes standard setThermostatMode(), setHeatingSetpoint(), and setCoolingSetpoint() commands through the authorized Parent device wrapper.
 *   - Returns the Hubitat-confirmed thermostat state to the NAS after command execution; preserves driver-owned safety and setpoint enforcement.
 * v0.7.42 - 2026/12/10 - Adds PushableButton, HoldableButton, and DoubleTapableButton event forwarding.
 *   - Detects all three Hubitat button capabilities and subscribes to their stateless event attributes.
 *   - Forwards button number and event timestamp to the NAS SimpleEventSource adapter; no fake state is stored.
 *   - Preserves existing color, sensor, switch, and endpoint subscription behavior.
 * v0.7.41 - 2026/12/10 - Adds Alexa ColorControl execution and Hubitat color-state subscriptions.
 *   - Subscribes to hue, saturation, and level for enabled ColorControl endpoints and forwards normalized HSB state.
 *   - Executes NAS ColorController commands through Hubitat setColor([hue, saturation, level]) using native 0-100 values.
 *   - Preserves existing device-specific colorName behavior; AMA does not impose a shared color-name table.
 * v0.7.40 - 2026/12/10 - Adds Hubitat ColorTemperature state subscriptions and Alexa color-temperature command execution.
 *   - Subscribes to the native colorTemperature attribute for enabled ColorTemperature endpoints and forwards normalized Kelvin state.
 *   - Executes NAS ColorTemperature directives through the standard one-argument setColorTemperature(Kelvin) command.
 *   - Keeps existing Switch, Brightness, Fan, sensor, authorization, and send-if-changed behavior unchanged.
 * v0.7.39 - 2026/12/10 - Adds Hubitat SwitchLevel state subscriptions and Alexa brightness command execution.
 *   - Subscribes to the native level attribute for enabled brightness endpoints and forwards normalized 0-100 brightness state.
 *   - Executes NAS brightness directives through setLevel(), preserving instant commands and optional transition duration.
 *   - Keeps Switch power handling, authorization checks, send-if-changed forwarding, and existing capability routes unchanged.
 * v0.7.38 - 2026/12/02 - Re-centers persistent ownership on NAS and reduces Parent state retention.
 *   - Migrates management, voice-test, exposure, and monitoring history to NAS before removing legacy Parent copies.
 *   - Stops retaining full Hubitat/Amazon inventories, installed-driver catalogues, and duplicate endpoint-registry/subscription snapshots.
 *   - Uses the NAS direct Hubitat inventory for Console inventory refresh and status; Parent remains the authorized device-I/O/subscription adapter.
 *   - Moves durable management and voice/exposure records to NAS-backed operations APIs; monitoring history is forwarded to NAS telemetry.
 *   - Adds send-if-changed state forwarding with forced initial-state synchronization and cache pruning for inactive endpoints.
 * v0.7.37 - 2026/11/30 - Adds Parent-owned Fan power and optional speed control for AMA endpoints.
 *   - Subscribes to switch state for Fan power and FanControl speed state when those functions are registered.
 *   - Routes Alexa Fan on/off and speed commands through the Parent callback; no NAS-to-Hubitat direct command path is used.
 *   - Includes dynamically granted endpoint devices in the Parent authorization snapshot used by Exposure Batch validation.
 * v0.7.36 - 2026/11/30 - Corrects the dynamic device-setting test to use Hubitat's documented app.updateSetting() and settings map pattern.
 *   - Uses the original capability.* approach: app.updateSetting(name, [value:deviceId, type:'capability.*']), then reads settings[name].
 *   - Removes the unsupported getSetting() calls and capability-specific type selection added in v0.7.35.
 *   - Keeps the existing subscription pipeline and manual fallback unchanged for this isolated test.
 * v0.7.35 - 2026/11/30 - Tests dynamic per-device Hubitat access grants from the NAS endpoint registry.
 *   - Attempts to create a capability-typed Parent device setting for each enabled Hubitat endpoint using app.updateSetting().
 *   - Resolves and verifies the resulting DeviceWrapper before creating event subscriptions.
 *   - Retains the manual Access Grant selector as a fallback and diagnostic control until dynamic authorization is proven on the live hub.
 *   - Reports dynamic grant attempts, successes, failures, and actual active attribute subscriptions in the Parent snapshot.
 *   - Does not change NAS ownership, endpoint eligibility, command routing, or event normalization.
 * v0.7.34 - 2026/11/30 - Restores and traces the consolidated Parent device-event subscription pipeline.
 *   - Restores the hidden Hubitat Access Grant selector so authorized device access can be reviewed and maintained.
 *   - Adds focused trace records for NAS registry refresh, endpoint authorization, attribute subscriptions, inbound events, and NAS state-update results.
 *   - Exposes active subscription diagnostics and last received event in the Parent Console snapshot.
 *   - Preserves the NAS-owned endpoint registry, existing command routes, capability normalization, and state delivery contract.
 * v0.7.33 - 2026/11/28 - Makes Parent Alexa discovery observable and callable from the AMA Console.
 *   - Registers the authenticated discovery endpoint with the NAS for Console-to-Parent proxying.
 *   - Adds explicit discovery phases and ordered start/phase/command/restore logging.
 *   - Refreshes the Parent page every 5 seconds while discovery is running.
 *   - Preserves the tested mute -> 3-second delay -> discover -> 55-second delay -> unmute sequence.
 * v0.7.32 - 2026/11/28 - Restores Parent-owned on-demand Alexa discovery initiation.
 *   - Adds a configurable Echo SpeechSynthesis selector and manual Run Alexa Discovery control.
 *   - Runs mute -> 3-second delay -> voiceCmdAsText("discover") -> 55-second delay -> unmute using scheduled callbacks.
 *   - Adds authenticated Console discovery trigger endpoint and registers its URL with the NAS.
 *   - Exposes discovery progress/result in the Parent Console snapshot without changing device or NAS discovery ownership.
 * v0.7.31 - 2026/11/28 - Removes completed child-retirement and obsolete access-grant UI sections.
 *   - Removes the HUBITAT ACCESS GRANT and LEGACY CHILD APP CLEANUP sections from Parent preferences.
 *   - Removes the one-time child-retirement button handler and migration/deletion routine; all four child instances were already retired.
 *   - Retains the established NAS-managed endpoint command and event-subscription paths without changing their behavior.
 * v0.7.30 - 2026/11/28 - Consolidates AMA child-app responsibilities into the Parent and retires the four child branches.
 *   - Removes all four child-app creation controls and child-module UI from Parent.
 *   - Replaces child lookups/delegation with Parent-owned management, voice, exposure, and monitoring state.
 *   - Adds an explicit legacy-child retirement action that snapshots accessible child data before deletion.
 *   - Preserves existing NAS connection, Hubitat command, sensor subscription, inventory, and Console APIs.
 * v0.7.29 - 2026/11/28 - Streamlines Parent to a Hubitat execution and communication adapter.
 *   - Removes Parent-facing inventory management, manual refresh, and discovery-test controls.
 *   - Keeps the Hubitat device selector only as a hidden platform access grant required by Hubitat security.
 *   - Removes Parent-side virtual-device filtering; Console/NAS policies decide which discovered devices are handled.
 *   - Removes the completed Candidate Selection migration routine and all runtime child dependency.
 *   - Preserves NAS routes, snapshot fields, inventory retrieval, command execution, and state subscriptions.
 * v0.7.28 - 2026/11/28 - Moves Candidate Selection inventory and authorization ownership into Parent.
 *   - Parent now owns the explicit capability.* device selector, inventory scan, metadata collection, and device-I/O authorization.
 *   - Retains migrated Parent inventory state; no Candidate Selection runtime dependency remains.
 *   - Preserves NAS/Console inventory fields, snapshot keys, scan route, and authorization ID contract.
 *   - Removes Candidate Selection child installation and all ongoing child calls; existing child can be uninstalled after Parent update.
 * v0.7.27 - 2026/11/27 - Adds Parent-controlled manual synchronization triggers.
 *   - Adds individual refresh actions for Hubitat Inventory, Amazon Household Inventory, and Alexa Groups.
 *   - Adds Refresh All and per-domain pending/result timestamps without changing NAS cache ownership.
 *   - Routes all refresh requests through the authenticated Parent-to-NAS connection.
 * v0.7.26 - 2026/11/26 - Completes Contact Sensor state and endpoint-health event delivery.
 *   - Subscribes to the optional healthStatus attribute when a Contact Sensor driver declares it.
 *   - Maps healthStatus online/offline to Alexa.EndpointHealth connectivity OK/UNREACHABLE.
 *   - Sends health transitions with PERIODIC_POLL cause and the actual Hubitat event timestamp.
 *   - Allows enough response time for NAS Event Gateway token refresh and bounded ChangeReport retries.
 *   - Preserves timestamped contact transitions, generic device I/O, and existing Switch behavior.
 * v0.7.25 - 2026/11/27 - Adds timestamped Contact Sensor state delivery for Alexa ChangeReport.
 *   - Sends the actual Hubitat event timestamp and PHYSICAL_INTERACTION cause with contact state transitions.
 *   - Sends the timestamp from Hubitat's currentState snapshot during initial NAS synchronization.
 *   - Preserves the generic capability-aware event contract and existing Switch behavior.
 * v0.7.24 - 2026/11/26 - Completes the Parent-to-NAS generic device I/O contract.
 *   - Registers the authenticated generic command callback and registry-refresh callback with the NAS.
 *   - Adds current-state synchronization when a NAS-managed endpoint subscription is established.
 *   - Adds humidity state normalization and preserves independent partial capability updates.
 * v0.7.23 - 2026/11/26 - Generalizes Parent device I/O for the NAS capability framework.
 *   - Replaces the Switch-only callback boundary with capability-aware state subscriptions and command validation.
 *   - Resolves devices only through Candidate Selection's explicit authorized-device selector, retaining Switch compatibility fallback.
 *   - Subscribes only to enabled NAS-managed Hubitat endpoints; Switch and Contact Sensor state events synchronize to the NAS.
 *   - Keeps Alexa-specific directive translation and interface ownership in the NAS.
 * v0.7.22 - 2026/11/24 - Corrects AMA Control Center button contrast and styling.
 *   - Changes the link to a green Echos Speak-style button with forced white bold text.
 *   - Preserves the direct http://myama destination and new-tab behavior.
 * v0.7.21 - 2026/11/24 - Simplifies Parent GUI Control Center navigation.
 *   - Adds one direct button to open http://myama in a new browser tab.
 *   - Removes the unnecessary configurable Console URL preference.
 *   - Uses no unsupported Groovy HTML encoding methods.
 * v0.7.20 - 2026/11/24 - Fixes Control Center link rendering in Hubitat's Groovy runtime.
 *   - Replaces unsupported String.encodeAsHTML() with a local HTML escaping helper.
 *   - Preserves the configurable URL validation and Parent GUI navigation link.
 * v0.7.19 - 2026/11/24 - Adds direct navigation from the Parent app to the AMA Console Control Center.
 *   - Adds a configurable AMA Console URL and a prominent Open Control Center link in the Parent GUI.
 *   - Preserves existing NAS service, inventory, discovery-test, and child-module behavior.
 * v0.7.18 - 2026/11/22 - Corrects the discovery-test selector label and Parent version reporting.
 *   - Changes the Echo device selector title to 'Select Echo Device'.
 *   - Aligns version() with the file header so Hubitat logs and the UI report v0.7.18.
 *   - Leaves the existing discovery command sequence and Echos Speak integration unchanged.
 * v0.7.17 - 2026/11/22 - Fixes the Parent discovery-test page rendering error.
 *   - Escapes the quoted discover label in the explanatory HTML paragraph so Groovy does not interpret it as a method call.
 *   - Preserves the v0.7.16 Office Left discovery button and its 3-second / 55-second scheduled sequence.
 * v0.7.16 - 2026/11/22 - Adds a Parent-owned Office Left Alexa discovery test control.
 *   - Adds an explicit SpeechSynthesis device selector validated against Office Left serial G6G22N063482007T.
 *   - Adds a GUI button that mutes the selected Echo, waits 3 seconds, issues the text voice command "discover", waits 55 seconds, and unmutes to restore its saved volume.
 *   - Uses Hubitat scheduled callbacks; no blocking sleep, NAS discovery endpoint, or Echos Speak app modification.
 *   - Preserves all existing AMA Parent APIs, inventory ownership boundaries, and child-module contracts.
 * v0.7.15 - 2026/11/21 - Establishes strict inventory ownership boundaries and removes unverified Amazon-to-Hubitat identity inference.
 *   - Hubitat device IDs remain the only Hubitat source identity; Amazon household records are not joined by parsing applianceId patterns.
 *   - Amazon inventory observations remain read-only compatibility data; the NAS is the canonical Amazon/AMA registry owner.
 *   - Console-facing Parent snapshot explicitly identifies Hubitat inventory as the Parent-owned source domain.
 *   - Preserves existing child APIs and the NAS endpoint registration/state synchronization contract.
 * v0.7.14 - 2026/11/18 - Standardizes Parent preferences/logging and simplifies the operational interface.
 *   - Applies app_master_template_v1.2.2 logging preferences, centralized logging, version demarcation, label control, and debug timeout.
 *   - Combines NAS connection, health test, and Amazon inventory operations into one readable service section.
 *   - Adds explicit NAS health status and prominent Amazon inventory refresh feedback with local timestamps.
 *   - Moves module links out of the prominent position and removes the Legacy Endpoint Compatibility UI section while retaining callback code/settings.
 *   - Preserves AMA service APIs, child communication, inventory reconciliation, and legacy command behavior.
 * v0.7.13 - 2026/11/18 - Imports AMA Alexa-skill discovery observations from NAS and exposes per-device confirmation evidence.
 *   - Keeps Alexa household inventory as the independent source for endpoint presence and skill ownership.
 *   - Adds read-only NAS skill endpoint registry refresh and per-device discovery observation to Console snapshots.
 *   - Does not create, modify, disable, or remove Alexa endpoints.
 *   - Keeps Hubitat authoritative and all device commands outside the Console snapshot API.
 *   - Preserves the existing legacy /command route and its behavior.
 * v0.7.11 - 2026/11/11 - Fixes Groovy numeric coercion during Amazon inventory freshness calculation.
 *   - Replaces ambiguous Math.max(Long, BigDecimal) with explicit long arithmetic.
 *   - Records successful refresh time before distributing the refreshed snapshot.
 *   - Replaces the remaining mixed-number Math.max expression in the Parent status page.
 * v0.7.10 - 2026/11/11 - Removes unsupported top-level static fields and Java time parsing from the Hubitat app script.
 *   - Uses literal AMA skill identifiers inside methods; no class-field declarations are required.
 *   - Calculates snapshot freshness from the Parent's persisted successful-refresh timestamp.
 *   - Preserves the v0.7.8 inventory normalization, reconciliation, and child distribution behavior.
 * v0.7.9 - 2026/11/11 - Replaces Java Base64 decoding with Hubitat-sandbox-safe AMA skill identifier matching.
 *   - Recognizes the confirmed AMA development skill by its exact encoded driverIdentity identifier.
 *   - Avoids java.util.Base64 APIs rejected by Hubitat's Groovy sandbox.
 *   - Refreshes the authenticated Amazon Smart Home inventory through the existing NAS API.
 *   - Normalizes endpoint owner, skill stage, Hubitat ID, enabled state, aliases, and reachability.
 *   - Separates AMA endpoints from legacy Hubitat and other integrations by Amazon skill identity.
 *   - Distributes read-only exposure observations to all child branches and exposes parent query APIs.
 *   - Retains the last successful snapshot on refresh failure; monitoring never triggers endpoint mutations.
 * v0.7.7 - 2026/11/11 - Adds parent-mediated NAS monitoring status retrieval for the AMA System Monitor.
 *   - Keeps NAS URL and API key ownership in the Parent.
 *   - Returns the authenticated NAS health snapshot to Monitoring & Analytics.
 *   - Preserves the parent-only inter-module communication boundary.
 * v0.7.6 - 2026/11/11 - Aligns the descriptive source header with the executable version(). No functional changes.
 * v0.7.5 - 2026/11/10 - Adds parent-owned forwarding of complete Hubitat telemetry events to the NAS.
 *   - Uses the existing parent-owned AMA URL and API key.
 *   - Sends the complete event envelope to the NAS telemetry ingestion endpoint.
 *   - Does not make child-to-child calls or expose NAS credentials in child preferences.
 * v0.7.4 - 2026/11/10 - Clears stale switch subscriptions and preserves callback compatibility.
 *   - Unsubscribes prior parent subscriptions before registering current callbacks.
 *   - Adds switchEventHandler compatibility wrapper for previously registered Hubitat callbacks.
 * v0.7.3 - 2026/11/10 - Forwards subscribed legacy switch state events to Monitoring & Analytics.
 *   - Adds Hubitat-originated switch event telemetry through the Parent-to-Monitoring branch.
 *   - Keeps NAS state synchronization independent and unchanged.
 *   - Telemetry forwarding is attempted even when NAS API settings are unavailable.
 * v0.7.2 - 2026/11/10 - Aligns the parent to the InfluxDB-enabled Monitoring & Analytics child and canonical branch identities.
 *   - Preserves legacy child-name lookup for existing installations.
 * v0.7.1 - 2026/11/10 - Aligns all four child app type names and parent references.
 *   - Uses Candidate Selection, Candidate Preparation, Exposure Management, and Monitoring & Analytics consistently.
 *   - Retains legacy-name fallback in child lookup to help existing installations transition safely.
 * v0.6.0 - 2026/11/10 - Establishes the first voice-intelligence and naming-learning foundation.
 *   - Updates subordinate application display titles while preserving installed child app type identities.
 *   - Adds parent-mediated voice-test reporting and retrieval APIs.
 * v0.5.4 - 2026/11/10 - Isolates child notification failures during inventory delegation.
 *   - A failure in one child no longer prevents delivery to the other child.
 * v0.5.3 - 2026/11/09 - Formalized parent-centered, hub-and-spoke module communication.
 *   - All child-to-child communication is prohibited; all requests and updates route through parent APIs.
 *   - Parent receives module status and inventory updates, then delegates to other children.
 *   - Adds public APIs for module status, inventory notifications, and management records.
 *   - Preserves installed app identities and existing child state.
 * v0.5.2 - 2026/11/09 - Clarified child application names for source/version management.
 *   - Renames all three branch applications with the explicit 'Child' suffix.
 * v0.7.55 - 2026/12/24 - Refines Parent preferences and removes the unused manual Hubitat Access Grant fallback.
 *   - Separates Diagnostics from the standard App Preferences & Logging Options section.
 *   - Starts all collapsible sections collapsed and uses title-case section headings.
 *   - Simplifies Hubitat Startup Recovery to a single Mode Tracking Tile selector and concise description.
 *   - Removes the unused devicesToScan selector and manual device-resolution fallback; retains dynamic device settings.
 *   - Keeps the normal and verbose voice activity switches independent and unchanged.
 * v0.5.0 - 2026/11/09 - Initial parent/child architecture foundation.
 *   - Replaces the single-page v0.4.x integration layout with a parent application.
 *   - Adds Device Handling, Device Management, and Monitoring & Analytics branches.
 *   - Retains the existing AMA NAS URL/API key preference names for transition compatibility.
 *   - Adds parent delegation methods for child coordination and a shared logging policy.
 *   - Does not automatically expose, register, or remove any device from Amazon.
 **/

String version() { return '0.7.67' }
String timeStamp() { return '2026/12/24' }

/** HTML-escape a value without relying on optional Groovy web extensions. */

definition(
    name: 'Alexa Manager Advanced',
    namespace: 'jshimota',
    author: 'James Shimota',
    description: 'Local-first Hubitat parent application for Alexa Manager Advanced.',
    category: 'Integrations',
    singleInstance: true,
    iconUrl: '',
    iconX2Url: '',
    iconX3Url: '',
    importUrl: ''
)

preferences {
    page(name: 'mainPage')
}

mappings {
    path('/command') { action: [POST: 'commandHandler'] }
    path('/console/snapshot') { action: [GET: 'consoleSnapshotHandler'] }
    path('/console/scan') { action: [POST: 'consoleScanHandler'] }
    path('/console/log') { action: [POST: 'consoleLogHandler'] }
    path('/console/registry/refresh') { action: [POST: 'consoleRegistryRefreshHandler'] }
    path('/console/discovery') { action: [POST: 'consoleDiscoveryHandler'] }
}

def mainPage() {
    updateAppLabel()
    dynamicPage(name: 'mainPage', title: '', install: true, uninstall: true, refreshInterval: (state.alexaDiscoveryRunning == true ? 5 : 0)) {
        section() {
            paragraph "<div style='background-color:#1A252F;color:#FFFFFF;padding:12px;border-radius:6px;text-align:center;margin-bottom:10px;'>" +
                      "<h2 style='color:#FFFFFF;margin:0;font-size:18px;font-weight:600;'>Alexa Manager Advanced</h2>" +
                      "<span style='font-size:12px;opacity:0.85;'>Hubitat Parent Application v${version()} (${timeStamp()})</span></div>"
            paragraph "Hubitat remains authoritative for device state and commands. The consolidated Parent owns Hubitat integration, device execution, preparation records, exposure coordination, and monitoring callbacks for the AMA Console and NAS."
            paragraph "<div style='margin:12px 0 16px;'><a href='http://myama' target='_blank' rel='noopener' style='display:inline-block !important;background:#218838 !important;border:1px solid #1e7e34;border-radius:7px;padding:11px 18px;text-decoration:none !important;font-weight:700 !important;color:#ffffff !important;-webkit-text-fill-color:#ffffff;box-shadow:0 2px 5px rgba(0,0,0,0.18);'><span style='color:#ffffff !important;-webkit-text-fill-color:#ffffff;font-weight:700 !important;'>Open AMA Control Center &#8599;</span></a></div>"
        }

        section('AMA NAS Service', hideable: true, hidden: true) {
            input name: 'amaUrl', type: 'text', title: 'AMA NAS Base URL', description: 'Local URL for the AMA service, for example http://192.168.1.23:4100', required: true, submitOnChange: true
            input name: 'amaApiKey', type: 'password', title: 'AMA API Key', required: true
            String nasStatus = state.nasStatus?.toString() ?: 'Not tested'
            String nasColor = nasStatus == 'Connected' ? '#218838' : (nasStatus == 'Testing' ? '#B9770E' : '#B03A2E')
            paragraph "<b>NAS service:</b> <span style='color:${nasColor};font-weight:600;'>${nasStatus}</span>" +
                      (state.nasVersion ? " &nbsp; <b>Version:</b> ${state.nasVersion}" : '')
            if (state.nasLastTestAt) paragraph "<b>Last connection test:</b> ${formatLocalDateTime(state.nasLastTestAt)}"
            if (state.nasLastError) paragraph "<div style='color:#B03A2E;'><b>Connection error:</b> ${state.nasLastError}</div>"
            input name: 'btnTestNasService', type: 'button', title: state.nasStatus == 'Testing' ? 'Testing NAS Service…' : 'Test NAS Connection'
        }

        section('Alexa Discovery & Voice Activity', hideable: true, hidden: true) {
            paragraph '<b>Alexa Discovery</b>'
            paragraph "Select an Echo device that supports SpeechSynthesis. Run Alexa Discovery issues only the spoken text command 'discover' through that Echo."
            if (state.alexaDiscoveryRunning == true) {
                paragraph "<div style='background:#FFF3CD;color:#856404;padding:10px;border-radius:4px;font-weight:600;'><b>${state.alexaDiscoveryPhase ?: 'RUNNING'}</b> — ${state.alexaDiscoveryStatus ?: 'Alexa discovery sequence running'}</div>"
                paragraph "<b>Selected Echo:</b> ${state.alexaDiscoveryDeviceName ?: 'Unknown'}"
            } else {
                input name: 'alexaDiscoveryEcho', type: 'capability.speechSynthesis', title: 'Select Echo Device', required: false, multiple: false, submitOnChange: true
                if (settings.alexaDiscoveryEcho) {
                    paragraph "<b>Selected Echo:</b> ${settings.alexaDiscoveryEcho.displayName}"
                } else {
                    paragraph "<b>Selected Echo:</b> Not selected"
                }
                if (state.alexaDiscoveryStatus) paragraph "<b>Last run:</b> ${state.alexaDiscoveryPhase ?: 'COMPLETE'} — ${state.alexaDiscoveryStatus}"
                if (state.alexaDiscoveryStartedAt) paragraph "<b>Last started:</b> ${formatLocalDateTime(state.alexaDiscoveryStartedAt)}"
            }
            input name: 'btnRunAlexaDiscovery', type: 'button', title: state.alexaDiscoveryRunning == true ? 'Alexa Discovery Running…' : 'Run Alexa Discovery'
            paragraph "<div style='font-size:12px;color:#666;'>Only one command is issued: 'discover'. No mute, unmute, or follow-up commands are sent.</div>"
            paragraph "<hr style='border:0;border-top:1px solid #E0E0E0;margin:12px 0;'/>"
            paragraph '<b>Voice Activity Reporting</b>'
            input name: 'voiceActivityEnabled', type: 'bool', title: 'Enable Normal Voice Activity', defaultValue: false, submitOnChange: true
            paragraph 'Publishes concise events identifying what an Echo heard and what it said in response.'
            input name: 'voiceActivityVerboseEnabled', type: 'bool', title: 'Enable Verbose Voice Activity', defaultValue: false, submitOnChange: true
            paragraph 'Enables detailed supporting Amazon activity diagnostics. This setting is independent of Normal Voice Activity.'
            paragraph 'The NAS continuously processes Amazon push-triggered activity and retains resolved voice history. These switches control which activity events are forwarded to Hubitat.'
        }

        section('Hubitat Startup Recovery', hideable: true, hidden: true) {
            input name: 'modeStatusTracker', type: 'capability.sensor', title: 'Mode Tracking Tile', required: false, multiple: false, submitOnChange: false
            paragraph 'Select the virtual tile used to report Hubitat startup recovery status.'
        }

        section('Diagnostics', hideable: true, hidden: true) {
            input name: 'parentDiagnosticsEnabled', type: 'bool', title: 'Enable local Parent diagnostics', defaultValue: false, submitOnChange: true
            input name: 'btnParentDiagnosticsSnapshot', type: 'button', title: 'Capture Parent Diagnostics Snapshot'
            paragraph "<b>Status:</b> ${settings.parentDiagnosticsEnabled == true ? 'Enabled' : 'Disabled'}"
            if (state.parentDiagnosticsSnapshotAt) paragraph "<b>Last snapshot:</b> ${formatLocalDateTime(state.parentDiagnosticsSnapshotAt)}"
            if (state.parentDiagnosticsSnapshot) paragraph "<pre style='white-space:pre-wrap;'>${groovy.json.JsonOutput.toJson(state.parentDiagnosticsSnapshot)}</pre>"
            paragraph 'Counters are stored locally in Parent state. They are not sent to the NAS and reset when diagnostics are enabled.'
        }

        section('App Preferences & Logging Options', hideable: true, hidden: true) {
            paragraph "<hr style='border:0;border-top:1px solid #E0E0E0;margin:8px 0;'/>"
            input name: 'logInfoEnable', type: 'bool', title: 'Logging - Enable Info Logging', defaultValue: true, required: true
            input name: 'logErrorEnable', type: 'bool', title: 'Logging - Enable Error Logging', defaultValue: true, required: true
            input name: 'logWarnEnable', type: 'bool', title: 'Logging - Enable Warning Logging', defaultValue: true, required: true
            input name: 'logDebugEnable', type: 'bool', title: 'Logging - Enable Debug Logging', defaultValue: false, required: true
            input name: 'logTraceEnable', type: 'bool', title: 'Logging - Enable Trace Logging', defaultValue: false, required: true
        }
    }
}

void installed() {
    checkAndLogVersionDemarcation()
    logDebug "Installing Parent v${version()} (${timeStamp()})..."
    state.lastSettingsSnapshot = captureSettingsSnapshot()
    state.lastLogInfoEnable = getSettingBool('logInfoEnable', true)
    state.lastLogErrorEnable = getSettingBool('logErrorEnable', true)
    state.lastLogWarnEnable = getSettingBool('logWarnEnable', true)
    state.lastLogDebugEnable = getSettingBool('logDebugEnable', false)
    state.lastLogTraceEnable = getSettingBool('logTraceEnable', false)
    initialize(true)
}

void updated() {
    String previousVersion = state.appVersion?.toString()
    boolean codeVersionChanged = previousVersion != version()
    checkAndLogVersionDemarcation()

    Map currentSnapshot = captureSettingsSnapshot()
    Map previousSnapshot = state.lastSettingsSnapshot instanceof Map ? (state.lastSettingsSnapshot as Map) : null
    List changedSettingKeys = changedSettings(previousSnapshot, currentSnapshot)
    Set loggingSettingKeys = [
        'logInfoEnable', 'logErrorEnable', 'logWarnEnable',
        'logDebugEnable', 'logTraceEnable'
    ] as Set

    // Logging preferences affect only log output. They must not cause the
    // Parent to tear down and rebuild its NAS-managed device subscriptions.
    boolean settingsChanged = previousSnapshot == null ||
        changedSettingKeys.any { key -> !loggingSettingKeys.contains(key) }
    boolean loggingSettingsChanged = checkParentLoggingChanges()

    // Always report the outcome of Done, independently of logging preferences.
    if (codeVersionChanged) {
        log.info "Alexa Manager Advanced: App version updated to v${version()}."
    } else if (settingsChanged || loggingSettingsChanged) {
        log.info 'Alexa Manager Advanced: App settings updated and saved.'
    } else {
        log.info 'Alexa Manager Advanced: App closed without settings changes.'
    }

    boolean diagnosticsNowEnabled = settings.parentDiagnosticsEnabled == true
    if (diagnosticsNowEnabled && state.lastParentDiagnosticsEnabled != true) state.parentDiagnostics = [:]
    state.lastParentDiagnosticsEnabled = diagnosticsNowEnabled

    // Always advance the snapshot, including after logging-only changes, so
    // those changes are not rediscovered on the next Done operation.
    state.lastSettingsSnapshot = currentSnapshot

    if (settingsChanged || codeVersionChanged) {
        logDebug 'Operational settings or code version modification detected. Re-establishing Parent connections and callbacks.'
        unsubscribe()
        unschedule()
        initialize(false)
    } else {
        logDebug 'Parent app closed without setting or version changes; initialization skipped.'
    }
    updateAppLabel()
}

private boolean checkParentLoggingChanges() {
    boolean changed = false
    Map current = [
        logInfoEnable: getSettingBool('logInfoEnable', true),
        logErrorEnable: getSettingBool('logErrorEnable', true),
        logWarnEnable: getSettingBool('logWarnEnable', true),
        logDebugEnable: getSettingBool('logDebugEnable', false),
        logTraceEnable: getSettingBool('logTraceEnable', false)
    ]
    current.each { key, value ->
        String stateKey = "last${key[0].toUpperCase()}${key.substring(1)}"
        if (state[stateKey] != null && state[stateKey] != value) {
            changed = true
            String label = key.replace('log', '').replace('Enable', '')
            log.warn "Alexa Manager Advanced: ${label} logging changed: ${state[stateKey] ? 'ENABLED' : 'DISABLED'} -> ${value ? 'ENABLED' : 'DISABLED'}."
        }
        state[stateKey] = value
    }
    return changed
}

void appButtonHandler(String buttonName) {
    if (buttonName == 'btnParentDiagnosticsSnapshot') {
        captureParentDiagnosticsSnapshot()
    } else if (buttonName == 'btnTestNasService') {
        testAmaNasService()
    } else if (buttonName == 'btnRunAlexaDiscovery') {
        logInfo 'Alexa Discovery button pushed.'
        startAlexaDiscovery('Parent GUI button')
    }
}

private void parentDiagnosticIncrement(String key, Long durationMs = null) {
    if (settings.parentDiagnosticsEnabled != true) return
    Map d = state.parentDiagnostics instanceof Map ? new LinkedHashMap(state.parentDiagnostics as Map) : [:]
    d[key] = ((d[key] ?: 0L) as Long) + 1L
    if (durationMs != null) {
        d.totalNasRequestMs = ((d.totalNasRequestMs ?: 0L) as Long) + durationMs
        d.maxNasRequestMs = Math.max((d.maxNasRequestMs ?: 0L) as Long, durationMs)
    }
    d.lastUpdatedAt = now()
    state.parentDiagnostics = d
}
private void captureParentDiagnosticsSnapshot() {
    Map d = state.parentDiagnostics instanceof Map ? new LinkedHashMap(state.parentDiagnostics as Map) : [:]
    Long requests = (d.nasRequests ?: 0L) as Long
    d.averageNasRequestMs = requests > 0 ? Math.round(((d.totalNasRequestMs ?: 0L) as Long) / (double)requests * 100.0d) / 100.0d : 0
    state.parentDiagnosticsSnapshot = [enabled:settings.parentDiagnosticsEnabled == true, capturedAt:now(), counters:d]
    state.parentDiagnosticsSnapshotAt = now()
    logInfo 'Captured local Parent diagnostics snapshot.'
}

/** Issue a single voice-initiated Alexa discovery command through the selected Echo. */
private Map startAlexaDiscovery(String requestSource = 'Parent GUI button') {
    logDebug "Alexa discovery requested from ${requestSource}."
    if (state.alexaDiscoveryRunning == true) {
        state.alexaDiscoveryStatus = 'Already running; duplicate request ignored.'
        state.alexaDiscoveryPhase = 'RUNNING'
        logWarn state.alexaDiscoveryStatus
        return [accepted:false, running:true, message:state.alexaDiscoveryStatus]
    }
    def echo = settings.alexaDiscoveryEcho
    if (!echo) {
        state.alexaDiscoveryStatus = 'Not started: select an Echo device supporting SpeechSynthesis.'
        state.alexaDiscoveryPhase = 'NOT_READY'
        logWarn state.alexaDiscoveryStatus
        return [accepted:false, running:false, message:state.alexaDiscoveryStatus]
    }

    state.alexaDiscoveryRunning = true
    state.alexaDiscoveryPhase = 'ISSUING_DISCOVER'
    state.alexaDiscoveryStartedAt = now()
    state.alexaDiscoveryCompletedAt = null
    state.alexaDiscoveryRequestSource = requestSource
    state.alexaDiscoveryDeviceId = echo.id?.toString()
    state.alexaDiscoveryDeviceDni = echo.deviceNetworkId?.toString()
    state.alexaDiscoveryDeviceName = echo.displayName?.toString() ?: echo.name?.toString() ?: 'Selected Echo'
    state.alexaDiscoveryStatus = "Submitting voice command 'discover' through ${state.alexaDiscoveryDeviceName}."
    logDebug "Alexa discovery: issuing voiceCmdAsText('discover') through ${state.alexaDiscoveryDeviceName}."

    try {
        echo.voiceCmdAsText('discover')
        state.alexaDiscoveryPhase = 'SUBMITTED'
        state.alexaDiscoveryStatus = "Discovery command submitted to ${state.alexaDiscoveryDeviceName}; bridge completion is asynchronous."
        logDebug "Alexa discovery submitted through ${state.alexaDiscoveryDeviceName}."
        return [accepted:true, running:false, phase:state.alexaDiscoveryPhase, message:state.alexaDiscoveryStatus, device:state.alexaDiscoveryDeviceName]
    } catch (Exception e) {
        state.alexaDiscoveryPhase = 'FAILED'
        state.alexaDiscoveryStatus = "Discovery command could not be submitted: ${e.message}"
        logError state.alexaDiscoveryStatus
        return [accepted:false, running:false, phase:state.alexaDiscoveryPhase, message:state.alexaDiscoveryStatus]
    } finally {
        state.alexaDiscoveryRunning = false
        state.alexaDiscoveryCompletedAt = now()
    }
}

void uninstalled() {
    logDebug 'Uninstalling Parent application.'
    unsubscribe()
    unschedule()
}

private void initialize(Boolean isInstall = false) {
    checkAndLogVersionDemarcation()
    updateAppLabel()
    state.installationVersion = version()
    state.initializedAt = now()
    state.moduleCommunicationModel = 'CONSOLIDATED_PARENT_NO_CHILD_APPS'
    ensureLegacyCommandEndpoint()
    registerConsoleEndpointWithNas()
    if (isAmaConfigured()) {
        testAmaNasService()
        if (state.nasStatus?.toString() == 'Connected') migrateLegacyParentStateToNas()
    }
    // The NAS owns endpoint eligibility and capability assignments. The Parent
    // subscribes only to enabled Hubitat endpoints returned by that registry.
    requestAmaSkillEndpointRegistryRefresh('Parent initialization')
    if (isInstall) {
        app.updateSetting('logDebugEnable', [type:'bool', value:true])
        logInfo 'Debug logging enabled for 30 minutes.'
        runIn(1800, 'disableDebugLogging')
    } else if (getSettingBool('logDebugEnable', false)) {
        logInfo 'Debug logging active. Automatic turn-off scheduled.'
        runIn(1800, 'disableDebugLogging', [overwrite:false])
    } else {
        unschedule('disableDebugLogging')
    }
    logDebug 'Parent initialized; NAS-managed Hubitat subscriptions will refresh from the endpoint registry.'
}

void disableDebugLogging() {
    if (getSettingBool('logDebugEnable', false)) {
        logWarn '30 minutes have elapsed. Automatically disabling debug logging.'
        app.updateSetting('logDebugEnable', [type:'bool', value:false])
    }
}

private void checkAndLogVersionDemarcation() {
    String currentVersion = version()
    if (state.appVersion?.toString() != currentVersion) {
        logTrace "=================== APP VERSION UPDATE: v${currentVersion} (${timeStamp()}) ==================="
        state.appVersion = currentVersion
    }
}

private Map captureSettingsSnapshot() {
    Map snapshot = [:]
    List keys = settings.keySet().collect { it.toString() }.findAll { key -> !(key == 'label' || key.startsWith('btn')) }.sort()
    keys.each { key ->
        Object value = null
        try { value = settings[key] } catch (Exception ignored) { value = null }

        // Hubitat capability selectors return DeviceWrapper objects. Calling
        // toString() on those wrappers can invoke getDisplayName() internally;
        // a stale/deleted device reference then throws during updated().
        // Snapshot only stable IDs for device selections, never their display text.
        if (value instanceof Collection) {
            List selectedIds = []
            value.each { candidate ->
                try {
                    Object deviceId = candidate?.id
                    selectedIds << (deviceId != null ? deviceId.toString() : '<unresolved-device>')
                } catch (Exception ignored) {
                    selectedIds << '<unresolved-device>'
                }
            }
            snapshot[key] = selectedIds.sort()
        } else if (value != null) {
            try {
                Object deviceId = value.id
                if (deviceId != null) snapshot[key] = "device:${deviceId}"
                else snapshot[key] = value.toString()
            } catch (Exception ignored) {
                // Do not let an optional or stale setting object prevent Save.
                snapshot[key] = '<unresolved-setting-value>'
            }
        } else {
            snapshot[key] = null
        }
    }
    return snapshot
}

private List changedSettings(Map previousSnapshot, Map currentSnapshot) {
    if (previousSnapshot == null) return currentSnapshot.keySet().collect { it.toString() }.sort()
    Set allKeys = [] as Set
    allKeys.addAll(previousSnapshot.keySet())
    allKeys.addAll(currentSnapshot.keySet())
    return allKeys.findAll { key -> previousSnapshot[key] != currentSnapshot[key] }
        .collect { it.toString() }.sort()
}

private void ensureLegacyCommandEndpoint() {
    if (!state.accessToken) {
        try { createAccessToken() }
        catch (Exception e) { state.lastError = "Could not create local command token: ${e.message}"; logWarn state.lastError }
    }
}

def appCommandUrl() {
    return state.accessToken ? "${getFullLocalApiServerUrl()}/command?access_token=${state.accessToken}" : null
}

def endpointIdFor(dev) { "hubitat-${dev.id}" }

/**
 * Experimental dynamic device setting, following the Hubitat community example:
 * app.updateSetting(name, [value: deviceId, type: "capability.*"])
 * def dev = settings[name]
 *
 * This is the behavior under test. Do not substitute getSetting() or infer a
 * capability-specific selector type here.
 */
private Object ensureDynamicHubitatDeviceGrant(String deviceId, Map endpoint) {
    String id = deviceId?.toString()?.trim()
    if (!id) return null
    String settingName = "amaDynamicDevice_${id}"
    try {
        logTrace "DYNAMIC ACCESS GRANT: requesting ${settingName} for Hubitat device ${id} using capability.*."
        app.updateSetting(settingName, [value:id, type:'capability.*'])
        def resolved = settings[settingName]
        if (resolved != null && resolved.id?.toString() == id) {
            state.amaDynamicGrantResults = (state.amaDynamicGrantResults instanceof Map ? state.amaDynamicGrantResults : [:]) +
                [(id):[status:'SETTING_RESOLVED', settingName:settingName, capabilityType:'capability.*', checkedAt:now()]]
            logTrace "DYNAMIC DEVICE SETTING RESOLVED: Hubitat device ${id} is available as settings.${settingName}."
            return resolved
        }
        String detail = resolved == null ? 'settings entry is null' : "settings entry resolved device ID ${resolved.id}"
        state.amaDynamicGrantResults = (state.amaDynamicGrantResults instanceof Map ? state.amaDynamicGrantResults : [:]) +
            [(id):[status:'NOT_RESOLVED', settingName:settingName, capabilityType:'capability.*', detail:detail, checkedAt:now()]]
        logWarn "DYNAMIC DEVICE SETTING NOT RESOLVED: device ${id}; ${detail}. No manual device selector is configured."
    } catch (Exception e) {
        state.amaDynamicGrantResults = (state.amaDynamicGrantResults instanceof Map ? state.amaDynamicGrantResults : [:]) +
            [(id):[status:'ERROR', settingName:settingName, detail:e.message?.toString(), checkedAt:now()]]
        logWarn "DYNAMIC DEVICE SETTING ERROR: device ${id}; ${e.message}. No manual device selector is configured."
    }
    return null
}

/** Resolve a device from the Parent-managed dynamic setting created for this Hubitat device. */
private Object getAuthorizedHubitatDevice(String deviceId) {
    String id = deviceId?.toString()?.trim()
    if (!id) return null
    def dynamicDevice = settings["amaDynamicDevice_${id}"]
    if (dynamicDevice != null) {
        try { if (dynamicDevice.id?.toString() == id) return dynamicDevice } catch (Exception ignored) { }
    }
    return null
}

private List normalizeEndpointCapabilities(Map endpoint) {
    List raw = endpoint.capabilities instanceof Collection ? endpoint.capabilities.collect { it.toString() } : []
    if (!raw) raw = ['switch'] // v0.8.7 Switch endpoint compatibility
    Map aliases = [contact:'contactSensor', motion:'motionSensor', temperature:'temperatureSensor', humidity:'humiditySensor', fanControl:'fanSpeed', switchLevel:'brightness', colorControl:'color']
    return raw.collect { aliases[it] ?: it }.unique()
}

private Boolean amaDeviceSupportsAttribute(def dev, String attributeName) {
    if (!dev || !attributeName) return false
    try {
        def definitions = dev.getSupportedAttributes()
        if (definitions instanceof Collection) {
            return definitions.any { item ->
                String name = null
                try { name = item?.name?.toString() } catch (Exception ignored) { }
                if (!name) {
                    String raw = item?.toString() ?: ''
                    name = raw.contains(' ') ? raw.substring(raw.lastIndexOf(' ') + 1) : raw
                }
                name?.trim() == attributeName
            }
        }
    } catch (Exception ignored) { }
    try { return dev.currentState(attributeName) != null } catch (Exception ignored) { }
    return false
}

private void refreshAmaDeviceSubscriptionsFromRecords(Collection endpointRecords) {
    logTrace "Starting AMA subscription rebuild from NAS registry: ${endpointRecords?.size() ?: 0} endpoint record(s); Parent dynamic device access currently resolves ${getAuthorizedHubitatDeviceIds().size()} device(s)."
    // This Parent owns the AMA device subscriptions. Clear the prior set before
    // rebuilding it from the NAS registry so removed/disabled endpoints stop reporting.
    unsubscribe()
    Map subscriptions = [:]
    int subscribedCount = 0
    int skippedCount = 0
    (endpointRecords ?: []).each { row ->
        Map endpoint = row instanceof Map ? row as Map : [:]
        String endpointId = endpoint.endpointId?.toString()
        String deviceId = endpoint.hubitatDeviceId?.toString()
        if (endpoint.enabled == false || endpoint.backend?.toString() != 'hubitat') {
            logTrace "Subscription skip: endpoint=${endpointId ?: 'unknown'}, backend=${endpoint.backend}, enabled=${endpoint.enabled}."
            return
        }
        if (!deviceId || !endpointId) {
            skippedCount++
            logWarn "Subscription skip: NAS Hubitat endpoint is missing endpointId or hubitatDeviceId (endpoint=${endpointId ?: 'unknown'})."
            return
        }
        // Try a dynamic, per-device Hubitat setting before falling back to the
        // legacy manual selector. This is intentionally verified on the live
        // Hubitat platform before we treat it as an authorization grant.
        def dev = ensureDynamicHubitatDeviceGrant(deviceId, endpoint)
        if (!dev) dev = getAuthorizedHubitatDevice(deviceId)
        if (!dev) {
            skippedCount++
            logWarn "AMA SUBSCRIPTION BLOCKED: endpoint=${endpointId}, Hubitat device=${deviceId}; dynamic device setting was not verified. No state subscription was created."
            return
        }
        List capabilities = normalizeEndpointCapabilities(endpoint)
        List attributes = []
        if (capabilities.contains('switch') || capabilities.contains('fan')) attributes << 'switch'
        if (capabilities.contains('fanSpeed') && amaDeviceSupportsAttribute(dev, 'speed')) attributes << 'speed'
        if (capabilities.contains('brightness') && amaDeviceSupportsAttribute(dev, 'level')) attributes << 'level'
        if (capabilities.contains('colorTemperature') && amaDeviceSupportsAttribute(dev, 'colorTemperature')) attributes << 'colorTemperature'
        if (capabilities.contains('color')) {
            ['hue','saturation','level'].each { colorAttribute ->
                if (amaDeviceSupportsAttribute(dev, colorAttribute)) attributes << colorAttribute
            }
        }
        if (capabilities.contains('contactSensor')) attributes << 'contact'
        if (capabilities.contains('motionSensor')) attributes << 'motion'
        if (capabilities.contains('temperatureSensor')) attributes << 'temperature'
        if (capabilities.contains('humiditySensor')) attributes << 'humidity'
        if (capabilities.contains('thermostat')) {
            ['temperature','heatingSetpoint','coolingSetpoint','physicalThermostatMode','thermostatMode','thermostatOperatingState','supportedThermostatModes','safetyStatus'].each { thermostatAttribute ->
                if (amaDeviceSupportsAttribute(dev, thermostatAttribute)) attributes << thermostatAttribute
            }
        }
        if (capabilities.contains('pushableButton')) attributes << 'pushed'
        if (capabilities.contains('holdableButton')) attributes << 'held'
        if (capabilities.contains('doubleTapableButton')) attributes << 'doubleTapped'
        if (capabilities.contains('contactSensor') && amaDeviceSupportsAttribute(dev, 'healthStatus')) attributes << 'healthStatus'
        attributes.unique().each { attributeName ->
            subscribe(dev, attributeName, amaDeviceEventHandler)
            subscribedCount++
            logTrace "AMA SUBSCRIBED: ${dev.displayName ?: dev.name} [${deviceId}] attribute=${attributeName}, endpoint=${endpointId}."
            syncCurrentAmaAttribute(dev, endpoint, attributeName)
        }
        subscriptions[deviceId] = [endpointId:endpointId, hubitatDeviceId:deviceId,
            friendlyName:(endpoint.friendlyName ?: dev.displayName ?: dev.name ?: "Device ${deviceId}").toString(),
            capabilities:capabilities, attributes:attributes.unique(), buttonCount:(dev.currentValue('numberOfButtons') ?: 1) as Integer, subscribedAt:now(),
            lastAlexaDiscoveryAt:endpoint.lastAlexaDiscoveryAt, discoveryResponseCount:(endpoint.alexaDiscoveryResponseCount ?: 0) as Integer]
    }
    state.amaDeviceEndpointsByHubitatId = subscriptions
    // Preserve failed and unresolved dynamic-grant diagnostics even when the
    // endpoint did not become an active subscription. Keep a bounded history
    // so a rebuild cannot erase the evidence needed to troubleshoot a device.
    Map grantResults = state.amaDynamicGrantResults instanceof Map ? new LinkedHashMap(state.amaDynamicGrantResults as Map) : [:]
    if (grantResults.size() > 250) {
        grantResults = grantResults.sort { a, b ->
            (b.value?.checkedAt ?: 0L) <=> (a.value?.checkedAt ?: 0L)
        }.take(250)
    }
    state.amaDynamicGrantResults = grantResults
    Map forwardedCache = state.amaLastForwardedState instanceof Map ? new LinkedHashMap(state.amaLastForwardedState as Map) : [:]
    Set activeEndpointIds = subscriptions.values().collect { it.endpointId?.toString() } as Set
    forwardedCache.keySet().toList().each { key -> if (!activeEndpointIds.contains(key.toString())) forwardedCache.remove(key) }
    state.amaLastForwardedState = forwardedCache
    state.amaDeviceSubscriptionRefreshedAt = now()
    state.amaDeviceSubscriptionCount = subscribedCount
    state.amaDeviceSubscriptionSkippedCount = skippedCount
    state.remove('amaDeviceSubscriptionDetails')
    logDebug "Refreshed NAS-managed Hubitat subscriptions: ${subscriptions.size()} endpoint(s), ${subscribedCount} attribute subscription(s), ${skippedCount} skipped endpoint(s)."
    logTrace "AMA subscription rebuild complete. Active device IDs=${subscriptions.keySet().join(',') ?: 'none'}."
}

/** Hubitat event adapter: normalize only Hubitat-native values. Alexa semantics
 * remain in the NAS capability adapters.
 */
private Map normalizeHubitatAttributeState(def dev, String attributeName, Object rawValue, Object rawUnit = null) {
    String value = rawValue?.toString()?.trim()?.toLowerCase()
    if (attributeName == 'switch' && value in ['on', 'off']) return [powerState:value.toUpperCase()]
    if (attributeName == 'colorTemperature') {
        BigDecimal number = null
        try { number = new BigDecimal(rawValue.toString()) } catch (Exception ignored) { }
        if (number != null && number >= 1000 && number <= 10000) return [colorTemperatureInKelvin:number.setScale(0, BigDecimal.ROUND_HALF_UP).intValue()]
    }
    if (attributeName == 'level') {
        BigDecimal number = null
        try { number = new BigDecimal(rawValue.toString()) } catch (Exception ignored) { }
        if (number != null && number >= 0 && number <= 100) return [brightness:number.setScale(0, BigDecimal.ROUND_HALF_UP).intValue()]
    }
    if (attributeName in ['hue','saturation','color','level']) {
        BigDecimal hue = null; BigDecimal saturation = null; BigDecimal level = null
        try { hue = new BigDecimal((attributeName == 'hue' ? rawValue : dev.currentValue('hue')).toString()) } catch (Exception ignored) { }
        try { saturation = new BigDecimal((attributeName == 'saturation' ? rawValue : dev.currentValue('saturation')).toString()) } catch (Exception ignored) { }
        try { level = new BigDecimal((attributeName == 'level' ? rawValue : dev.currentValue('level')).toString()) } catch (Exception ignored) { }
        if (hue != null && saturation != null && level != null && hue >= 0 && hue <= 100 && saturation >= 0 && saturation <= 100 && level >= 0 && level <= 100) {
            Map result = [color:[hue:Math.round(hue.doubleValue() * 3.6d), saturation:(saturation.doubleValue() / 100.0d), brightness:(level.doubleValue() / 100.0d)]]
            if (attributeName == 'level') result.brightness = level.setScale(0, BigDecimal.ROUND_HALF_UP).intValue()
            return result
        }
    }
    if (attributeName == 'speed' && value in ['low', 'medium-low', 'medium', 'medium-high', 'high']) {
        Map speedValues = [low:1, 'medium-low':2, medium:3, 'medium-high':4, high:5]
        return [fanSpeed:[rangeValue:speedValues[value]]]
    }
    if (attributeName == 'contact' && value in ['open', 'closed']) return [contactSensor:[detectionState:(value == 'open' ? 'DETECTED' : 'NOT_DETECTED')]]
    if (attributeName == 'motion' && value in ['active', 'inactive']) return [motionSensor:[detectionState:(value == 'active' ? 'DETECTED' : 'NOT_DETECTED')]]
    if (attributeName == 'temperature') {
        BigDecimal number = null
        try { number = new BigDecimal(rawValue.toString()) } catch (Exception ignored) { }
        String unitText = rawUnit?.toString()
        if (!unitText) { try { unitText = dev?.currentState('temperature')?.unit?.toString() } catch (Exception ignored) { } }
        String scale = unitText?.toUpperCase()?.contains('C') ? 'CELSIUS' : (unitText?.toUpperCase()?.contains('F') ? 'FAHRENHEIT' : null)
        if (number != null && scale) return [temperature:[value:number, scale:scale]]
    }
    if (attributeName in ['heatingSetpoint','coolingSetpoint']) {
        BigDecimal number = null
        try { number = new BigDecimal(rawValue.toString()) } catch (Exception ignored) { }
        String unitText = rawUnit?.toString()
        if (!unitText) { try { unitText = dev?.currentState(attributeName)?.unit?.toString() } catch (Exception ignored) { } }
        String scale = unitText?.toUpperCase()?.contains('C') ? 'CELSIUS' : (unitText?.toUpperCase()?.contains('F') ? 'FAHRENHEIT' : null)
        if (number != null && scale) return [(attributeName == 'heatingSetpoint' ? 'lowerSetpoint' : 'upperSetpoint'):[value:number, scale:scale]]
    }
    if (attributeName in ['physicalThermostatMode','thermostatMode']) {
        // Report the dashboard-facing mode. Some thermostat drivers deliberately
        // lock thermostatMode to auto for dual-setpoint dashboards while tracking
        // actual heat/cool/off operation in physicalThermostatMode.
        Object dashboardMode = dev?.currentValue('thermostatMode')
        String modeValue = (dashboardMode != null ? dashboardMode : rawValue)?.toString()?.trim()?.toLowerCase()
        Map modeMap = [off:'OFF', heat:'HEAT', cool:'COOL', auto:'AUTO', emergencyheat:'EM_HEAT', 'emergency heat':'EM_HEAT']
        String mode = modeMap[modeValue]
        return mode ? [thermostatMode:mode] : [:]
    }
    if (attributeName == 'thermostatOperatingState') {
        return [thermostatOperatingState:rawValue?.toString()?.trim()?.toUpperCase()]
    }
    if (attributeName == 'humidity') {
        BigDecimal number = null
        try { number = new BigDecimal(rawValue.toString()) } catch (Exception ignored) { }
        if (number != null && number >= 0 && number <= 100) return [relativeHumidity:number]
    }
    if (attributeName == 'healthStatus') {
        if (value == 'online') return [connectivity:[value:'OK']]
        if (value == 'offline') return [connectivity:[value:'UNREACHABLE']]
        // 'unknown' is not an Alexa connectivity state. Preserve the prior
        // value rather than falsely declaring an unverified endpoint offline.
    }
    return [:]
}

private void syncCurrentAmaAttribute(def dev, Map endpoint, String attributeName) {
    try {
        Object value = dev?.currentValue(attributeName)
        if (value == null) return
        Object unit = null
        Object sampledAt = null
        try {
            def current = dev?.currentState(attributeName)
            unit = current?.unit
            sampledAt = current?.date
        } catch (Exception ignored) { }
        Map normalized = normalizeHubitatAttributeState(dev, attributeName, value, unit)
        if (normalized) syncAmaStateToNas(endpoint, normalized, 'hubitat_initial_state', sampledAt)
    } catch (Exception e) {
        logWarn "Could not read initial ${attributeName} state for AMA endpoint ${endpoint.endpointId}: ${e.message}"
    }
}

private String formatAmaEventTimestamp(Object value) {
    Date sampledAt = null
    try {
        if (value instanceof Date) sampledAt = value as Date
        else if (value instanceof Number) sampledAt = new Date((value as Number).longValue())
    } catch (Exception ignored) { }
    if (!sampledAt) sampledAt = new Date()
    return sampledAt.format("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", TimeZone.getTimeZone('UTC'))
}

private void syncAmaStateToNas(Map endpoint, Map normalized, String eventSource = 'hubitat_device_event', Object sampledAt = null, String eventCause = null) {
    String endpointId = endpoint.endpointId?.toString()
    if (!endpointId || !normalized || normalized.isEmpty() || !isAmaConfigured()) return
    if (!sendIfChanged(endpointId, normalized, eventSource == 'hubitat_initial_state')) {
        parentDiagnosticIncrement('unchangedStateSuppressed')
        logTrace "AMA STATE SUPPRESSED: endpoint=${endpointId}; normalized state is unchanged."
        return
    }
    Map body = new LinkedHashMap(normalized)
    logTrace "AMA STATE OUT: endpoint=${endpointId}, source=${eventSource}, state=${groovy.json.JsonOutput.toJson(normalized)}."
    body._event = [
        source:eventSource ?: 'hubitat_device_event',
        timeOfSample:formatAmaEventTimestamp(sampledAt),
        cause:(eventCause ?: (normalized.contactSensor ? 'PHYSICAL_INTERACTION' : 'PERIODIC_POLL'))
    ]
    Long diagnosticRequestStarted = now()
    parentDiagnosticIncrement('nasRequests')
    try {
        httpPutJson([uri:getAmaBaseUrl(), path:"/api/v1/devices/${endpointId}/state",
            headers:getAmaApiHeaders(), body:body, timeout:20]) { resp ->
            if (resp?.status >= 200 && resp?.status < 300) {
                parentDiagnosticIncrement('nasHttpSuccess', now() - diagnosticRequestStarted)
                rememberAmaForwardedState(endpointId, normalized)
                state.lastSync = now(); state.remove('lastError')
                state.lastAmaEventForwardedAt = now()
                state.lastAmaEventForwarded = [endpointId:endpointId, status:resp.status, at:now(), source:eventSource]
                logTrace "AMA STATE ACCEPTED BY NAS: endpoint=${endpointId}, HTTP ${resp.status}."
            } else {
                parentDiagnosticIncrement('nasHttpFailure', now() - diagnosticRequestStarted)
                state.lastError = "NAS state sync HTTP ${resp?.status ?: 'unknown'} for ${endpointId}"
                logWarn state.lastError
            }
        }
    } catch (Exception e) {
        parentDiagnosticIncrement('nasHttpFailure', now() - diagnosticRequestStarted)
        state.lastError = "NAS state sync failed for ${endpointId}: ${e.message}"
        logWarn state.lastError
    }
}

private Boolean sendIfChanged(String endpointId, Map normalized, Boolean force = false) {
    if (force) return true
    Map cache = state.amaLastForwardedState instanceof Map ? state.amaLastForwardedState as Map : [:]
    Map prior = cache[endpointId] instanceof Map ? cache[endpointId] as Map : [:]
    Map priorProperties = prior.properties instanceof Map ? prior.properties as Map : [:]
    return (normalized ?: [:]).any { key, value ->
        groovy.json.JsonOutput.toJson(priorProperties[key.toString()]) != groovy.json.JsonOutput.toJson(value)
    }
}

private void rememberAmaForwardedState(String endpointId, Map normalized) {
    Map cache = state.amaLastForwardedState instanceof Map ? new LinkedHashMap(state.amaLastForwardedState as Map) : [:]
    Map prior = cache[endpointId] instanceof Map ? cache[endpointId] as Map : [:]
    Map properties = prior.properties instanceof Map ? new LinkedHashMap(prior.properties as Map) : [:]
    (normalized ?: [:]).each { key, value -> properties[key.toString()] = value }
    cache[endpointId] = [properties:properties, at:now()]
    // Keep only currently active endpoint IDs; this is a small operational cache,
    // not a history of prior exposures.
    Map active = state.amaDeviceEndpointsByHubitatId instanceof Map ? state.amaDeviceEndpointsByHubitatId as Map : [:]
    Set activeEndpointIds = active.values().collect { row -> row?.endpointId?.toString() }.findAll { it } as Set
    cache.keySet().toList().each { key -> if (!activeEndpointIds.contains(key.toString())) cache.remove(key) }
    state.amaLastForwardedState = cache
}

void amaDeviceEventHandler(evt) {
    parentDiagnosticIncrement('eventsReceived')
    String deviceId = evt?.deviceId?.toString()
    String attributeName = evt?.name?.toString()
    Map registry = state.amaDeviceEndpointsByHubitatId instanceof Map ? state.amaDeviceEndpointsByHubitatId as Map : [:]
    Map endpoint = registry[deviceId] instanceof Map ? registry[deviceId] as Map : [:]
    String eventAt = evt?.date?.toString() ?: new Date().toString()
    logDebug "Hubitat event received by AMA Parent: device=${evt?.displayName ?: deviceId ?: 'unknown'}, attribute=${attributeName ?: 'unknown'}."
    logTrace "AMA EVENT IN: deviceId=${deviceId}, deviceName=${evt?.displayName ?: 'unknown'}, attribute=${attributeName}, value=${evt?.value}, timestamp=${eventAt}."
    if (!endpoint) {
        logTrace "AMA EVENT IGNORED: no active NAS endpoint subscription maps Hubitat device ${deviceId}."
        return
    }
    Map buttonAttributes = [pushed:'pushableButton', held:'holdableButton', doubleTapped:'doubleTapableButton']
    String buttonCapability = buttonAttributes[attributeName]
    if (buttonCapability) {
        if (!(endpoint.capabilities instanceof Collection) || !endpoint.capabilities.contains(buttonCapability)) {
            logTrace "AMA BUTTON EVENT IGNORED: endpoint=${endpoint.endpointId}, attribute=${attributeName} is not enabled for ${endpoint.capabilities}."
            return
        }
        Integer buttonNumber = null
        try { buttonNumber = new BigDecimal(evt?.value?.toString()).intValueExact() } catch (Exception ignored) { }
        Integer buttonCount = (endpoint.buttonCount ?: 1) as Integer
        if (buttonNumber == null || buttonNumber < 1 || buttonNumber > buttonCount) {
            logWarn "AMA BUTTON EVENT REJECTED: endpoint=${endpoint.endpointId}, attribute=${attributeName}, value=${evt?.value}; expected button number 1-${buttonCount}."
            return
        }
        if (!isAmaConfigured()) return
        try {
            httpPostJson([uri:getAmaBaseUrl(), path:"/api/v1/devices/${endpoint.endpointId}/button-event", headers:getAmaApiHeaders(),
                body:[capability:buttonCapability, buttonNumber:buttonNumber, timestamp:formatAmaEventTimestamp(evt?.date)], timeout:12]) { resp ->
                if (resp?.status == 202) {
                    state.lastAmaButtonEvent = [endpointId:endpoint.endpointId, capability:buttonCapability, buttonNumber:buttonNumber, at:now(), status:202]
                    logTrace "AMA BUTTON EVENT ACCEPTED: endpoint=${endpoint.endpointId}, capability=${buttonCapability}, button=${buttonNumber}."
                } else {
                    logWarn "AMA BUTTON EVENT FAILED: endpoint=${endpoint.endpointId}, capability=${buttonCapability}, button=${buttonNumber}, HTTP ${resp?.status ?: 'unknown'}."
                }
            }
        } catch (Exception e) { logWarn "AMA BUTTON EVENT TRANSPORT FAILED for ${endpoint.endpointId}: ${e.message}" }
        return
    }
    Map capabilities = [switch:'switch', level:'brightness', hue:'color', saturation:'color', color:'color', colorTemperature:'colorTemperature', speed:'fanSpeed', contact:'contactSensor', motion:'motionSensor', temperature:'temperatureSensor', humidity:'humiditySensor', healthStatus:'contactSensor', heatingSetpoint:'thermostat', coolingSetpoint:'thermostat', physicalThermostatMode:'thermostat', thermostatMode:'thermostat', thermostatOperatingState:'thermostat', supportedThermostatModes:'thermostat']
    String capability = capabilities[attributeName]
    if (attributeName == 'level' && endpoint.capabilities instanceof Collection && endpoint.capabilities.contains('color') && !endpoint.capabilities.contains('brightness')) capability = 'color'
    if (attributeName == 'switch' && endpoint.capabilities instanceof Collection && endpoint.capabilities.contains('fan')) capability = 'fan'
    if (!capability || !(endpoint.capabilities instanceof Collection) || !endpoint.capabilities.contains(capability)) {
        logTrace "AMA EVENT IGNORED: endpoint=${endpoint.endpointId}, attribute=${attributeName}, capability=${capability ?: 'unsupported'} is not in ${endpoint.capabilities}."
        return
    }
    def dev = getAuthorizedHubitatDevice(deviceId)
    if (!dev) {
        logWarn "AMA EVENT BLOCKED: device=${deviceId}, endpoint=${endpoint.endpointId}; Parent authorization grant no longer resolves this device."
        return
    }
    Map normalized = normalizeHubitatAttributeState(dev, attributeName, evt.value, evt.unit)
    if (!normalized) {
        logTrace "AMA EVENT NOT NORMALIZED: endpoint=${endpoint.endpointId}, attribute=${attributeName}, value=${evt.value}, unit=${evt.unit}."
        return
    }
    Map telemetry = [hubitatDeviceId:endpoint.hubitatDeviceId, endpointId:endpoint.endpointId,
        deviceName:endpoint.friendlyName, capability:capability, attribute:attributeName,
        value:evt.value?.toString(), eventSource:'hubitat_device_event'] + normalized
    state.lastAmaDeviceEventAt = now()
    state.lastAmaDeviceEvent = [hubitatDeviceId:deviceId, endpointId:endpoint.endpointId,
        deviceName:endpoint.friendlyName, attribute:attributeName, value:evt.value?.toString(), at:now()]
    parentDiagnosticIncrement('eventsNormalized')
    logTrace "AMA EVENT NORMALIZED: endpoint=${endpoint.endpointId}, payload=${groovy.json.JsonOutput.toJson(telemetry)}."
    try {
        reportChildEvent('device.state.updated', telemetry)
        logTrace "AMA MONITORING EVENT RECORDED: endpoint=${endpoint.endpointId}, capability=${capability}."
    } catch (Exception e) {
        logWarn "Could not record ${capability} event for Monitoring & Analytics on ${endpoint.endpointId}: ${e.message}"
    }
    String eventCause = attributeName == 'healthStatus' ? 'PERIODIC_POLL' : 'PHYSICAL_INTERACTION'
    syncAmaStateToNas(endpoint, normalized, 'hubitat_device_event', evt?.date, eventCause)
}

// Compatibility entry point for callbacks retained from earlier app versions.
void switchEventHandler(evt) {
    legacySwitchEventHandler(evt)
}

void legacySwitchEventHandler(evt) {
    def dev = getAuthorizedHubitatDevice(evt?.deviceId?.toString())
    if (!dev) return

    String endpointId = endpointIdFor(dev)
    String powerState = evt.value == 'on' ? 'ON' : 'OFF'

    /*
     * Hubitat telemetry is independent of NAS state synchronization.
     * The Parent remains the only communication path to Monitoring & Analytics.
     * A telemetry failure must never prevent the existing NAS state update.
     */
    try {
        reportChildEvent('device.state.updated', [
            hubitatDeviceId: "${dev.id}",
            endpointId: endpointId,
            deviceName: dev.displayName?.toString() ?: dev.name?.toString() ?: "Device ${dev.id}",
            capability: 'switch',
            attribute: evt.name?.toString() ?: 'switch',
            value: evt.value?.toString(),
            powerState: powerState,
            unit: evt.unit?.toString(),
            description: evt.descriptionText?.toString(),
            eventSource: 'hubitat_device_event'
        ])
    } catch (Exception e) {
        logWarn "Could not forward switch event to Monitoring & Analytics for ${endpointId}: ${e.message}"
    }

    // Preserve the existing NAS state synchronization behavior.
    if (!isAmaConfigured()) return
    try {
        httpPutJson([uri: getAmaBaseUrl(), path: "/api/v1/devices/${endpointId}/state", headers: getAmaApiHeaders(), body: [powerState: powerState], timeout: 8]) { resp ->
            if (resp.status >= 200 && resp.status < 300) { state.lastSync = now(); state.remove('lastError') }
            else state.lastError = "Legacy state sync HTTP ${resp.status}"
        }
    } catch (Exception e) { state.lastError = "Legacy state sync failed: ${e.message}"; logWarn state.lastError }
}

/** Register Parent-owned Console URLs with the NAS. This avoids manually copying
 * the Hubitat access token into the website. The Console is a private LAN tool;
 * the NAS stores the URLs in its existing data volume and proxies requests.
 */
private void registerConsoleEndpointWithNas() {
    if (!isAmaConfigured() || !state.accessToken) {
        logDebug "Skipping NAS Parent callback registration: configured=${isAmaConfigured()}, accessTokenPresent=${state.accessToken ? true : false}."
        return
    }
    logTrace 'Preparing Parent callback registration with the NAS.'
    // Use the LAN DNS name so the NAS/Docker host does not depend on Hubitat's current IP.
    String base = getFullLocalApiServerUrl().replaceFirst(/https?:\/\/[^\/]+/, 'http://hubitat.e-wiz.world')
    Map registration = [
        snapshotUrl: "${base}/console/snapshot?access_token=${state.accessToken}",
        scanUrl: "${base}/console/scan?access_token=${state.accessToken}",
        logUrl: "${base}/console/log?access_token=${state.accessToken}",
        commandUrl: "${base}/command?access_token=${state.accessToken}",
        registryRefreshUrl: "${base}/console/registry/refresh?access_token=${state.accessToken}",
        discoveryUrl: "${base}/console/discovery?access_token=${state.accessToken}",
        voiceActivityNormalEnabled: settings.voiceActivityEnabled == true,
        voiceActivityVerboseEnabled: settings.voiceActivityVerboseEnabled == true,
        registeredAt: new Date().format("yyyy-MM-dd'T'HH:mm:ss.SSSXXX", location?.timeZone ?: TimeZone.getDefault()),
        parentVersion: version()
    ]
    logDebug "Registering Parent callbacks with NAS: snapshot, scan, command, registry refresh, discovery, and log; voice activity normal=${registration.voiceActivityNormalEnabled}, verbose=${registration.voiceActivityVerboseEnabled}."
    try {
        httpPostJson([uri:getAmaBaseUrl(), path:'/api/v1/console/parent/register',
                      headers:getAmaApiHeaders(), body:registration, timeout:8]) { resp ->
            if (resp?.status >= 200 && resp?.status < 300) {
                state.consoleRegistrationAt = now()
                state.remove('consoleRegistrationError')
                logDebug "Registered Hubitat Parent callbacks with AMA NAS; HTTP ${resp.status}; normal voice activity=${registration.voiceActivityNormalEnabled}, verbose voice activity=${registration.voiceActivityVerboseEnabled}."
                logTrace 'NAS Parent registration response accepted.'
            } else {
                state.consoleRegistrationError = "Console registration HTTP ${resp?.status ?: 'unknown'}"
                logWarn state.consoleRegistrationError
                logTrace "NAS Parent registration rejected; HTTP ${resp?.status ?: 'unknown'}."
            }
        }
    } catch (Exception e) {
        state.consoleRegistrationError = "Console registration failed: ${e.message}"
        logWarn state.consoleRegistrationError
        logTrace "NAS Parent registration exception: ${e.class?.name}: ${e.message}"
    }
}

def consoleSnapshotHandler() {
    Map inventoryStatus = getInventoryStatus()
    Map snapshot = [
        generatedAt: new Date().format("yyyy-MM-dd'T'HH:mm:ss.SSSXXX", location?.timeZone ?: TimeZone.getDefault()),
        inventoryOwnership: [hubitat:'AMA_NAS_DIRECT_HUBITAT_API', amazonHousehold:'AMA_NAS', amaManaged:'AMA_NAS', candidateMetadata:'AMA_NAS', relationships:'AMA_NAS'],
        parent: [name:'Alexa Manager Advanced', version:version(), initializedAt:state.initializedAt,
                 lastError:state.lastError, nasStatus:state.nasStatus],
        alexaDiscovery: [running:state.alexaDiscoveryRunning == true, phase:state.alexaDiscoveryPhase, status:state.alexaDiscoveryStatus,
            deviceName:state.alexaDiscoveryDeviceName, requestSource:state.alexaDiscoveryRequestSource, startedAt:state.alexaDiscoveryStartedAt, completedAt:state.alexaDiscoveryCompletedAt],
        inventoryStatus: inventoryStatus,
        authorizedHubitatDeviceIds: getAuthorizedHubitatDeviceIds(),
        amaDeviceSubscriptions: [refreshedAt:state.amaDeviceSubscriptionRefreshedAt,
            endpointCount:(state.amaDeviceEndpointsByHubitatId instanceof Map ? state.amaDeviceEndpointsByHubitatId.size() : 0),
            attributeSubscriptionCount:state.amaDeviceSubscriptionCount ?: 0,
            skippedEndpointCount:state.amaDeviceSubscriptionSkippedCount ?: 0,
            active:state.amaDeviceEndpointsByHubitatId instanceof Map ? state.amaDeviceEndpointsByHubitatId : [:],
            dynamicGrantResults:state.amaDynamicGrantResults instanceof Map ? state.amaDynamicGrantResults : [:],
            lastEvent:state.lastAmaDeviceEvent, lastEventAt:state.lastAmaDeviceEventAt,
            lastForwarded:state.lastAmaEventForwarded, lastForwardedAt:state.lastAmaEventForwardedAt],
        moduleStatus: getModuleStatus(inventoryStatus),
        exposureStatus: getExposureManagementStatus(),
        amazonInventoryStatus: getAmazonInventoryStatus(),
        amaSkillEndpointRegistryStatus: getAmaSkillEndpointRegistryStatus(),
        amazonReconciliation: [:]
    ]
    render contentType:'application/json', data: groovy.json.JsonOutput.toJson(snapshot)
}

def consoleScanHandler() {
    logInfo 'AMA Console refresh received. Sending Hubitat inventory refresh request to NAS.'
    requestDeviceInventoryScan('AMA Console request')
    render status:202, contentType:'application/json', data: groovy.json.JsonOutput.toJson([accepted:true, requestedAt:new Date().format("yyyy-MM-dd'T'HH:mm:ss.SSSXXX", location?.timeZone ?: TimeZone.getDefault())])
}

def consoleLogHandler() {
    Map body = request.JSON instanceof Map ? request.JSON as Map : [:]
    String message = body.message?.toString()?.replaceAll(/[\r\n\t]+/, ' ')?.trim()
    String level = body.level?.toString()?.toLowerCase() ?: 'info'
    String source = body.source?.toString()?.toLowerCase() ?: ''
    logDebug "NAS callback received: route=/console/log, source=${source ?: 'nas'}, level=${level}, messagePresent=${message ? true : false}."
    logTrace "NAS callback payload: source=${source ?: 'nas'}, level=${level}, message=${message ?: '(empty)'}."
    if (!message) {
        render status:400, contentType:'application/json', data:groovy.json.JsonOutput.toJson([accepted:false, error:'message_required'])
        return
    }
    if (!(level in ['info','debug','trace','warn','error'])) {
        render status:400, contentType:'application/json', data:groovy.json.JsonOutput.toJson([accepted:false, error:'invalid_log_level'])
        return
    }
    if (message.length() > 500) message = message.substring(0, 500)
    if (source == 'voice_activity') {
        logDebug "Routing NAS voice-activity callback to Hubitat app log at ${level.toUpperCase()} level."
        // The dedicated Voice Activity switches are the opt-in gate. Do not
        // additionally require the unrelated global Debug logging preference.
        String prefix = 'Alexa Manager Advanced: '
        switch (level) {
            case 'info':  log.info  "${prefix}${message}"; break
            case 'debug': log.debug "${prefix}${message}"; break
            case 'trace': log.trace "${prefix}${message}"; break
            case 'warn':  log.warn  "${prefix}${message}"; break
            case 'error': log.error "${prefix}${message}"; break
        }
    } else {
        logMessage(level, "AMA NAS: ${message}")
    }
    logTrace "NAS callback accepted: source=${source ?: 'nas'}, level=${level}."
    render status:202, contentType:'application/json', data:groovy.json.JsonOutput.toJson([accepted:true, level:level])
}

def consoleRegistryRefreshHandler() {
    logDebug 'NAS requested Parent endpoint-registry refresh.'
    logTrace 'Entering consoleRegistryRefreshHandler from NAS callback.'
    requestAmaSkillEndpointRegistryRefresh('NAS endpoint registry changed')
    render status:202, contentType:'application/json', data:groovy.json.JsonOutput.toJson([accepted:true, requestedAt:new Date().format("yyyy-MM-dd'T'HH:mm:ss.SSSXXX", location?.timeZone ?: TimeZone.getDefault())])
}

def consoleDiscoveryHandler() {
    Map result = startAlexaDiscovery('AMA Console Health page')
    Integer responseStatus = result.accepted == true ? 202 : (result.running == true ? 409 : 400)
    render status:responseStatus, contentType:'application/json', data:groovy.json.JsonOutput.toJson(result + [requestedAt:new Date().format("yyyy-MM-dd'T'HH:mm:ss.SSSXXX", location?.timeZone ?: TimeZone.getDefault())])
}

def commandHandler() {
    Map body = request.JSON instanceof Map ? request.JSON as Map : [:]
    String deviceId = body.hubitatDeviceId?.toString()
    String endpointId = body.endpointId?.toString()
    String capability = body.capability?.toString() ?: 'switch'
    Object commandValue = body.command
    String command = commandValue?.toString()?.toUpperCase()
    def dev = getAuthorizedHubitatDevice(deviceId)
    if (!dev || endpointId != endpointIdFor(dev)) {
        render status:404, contentType:'application/json', data:'{"error":"unknown_or_unauthorized_device"}'
        return
    }
    // Hubitat remains the sole device-execution authority. NAS directives are
    // translated to this Parent callback; the NAS never calls Hubitat directly.
    try {
        if (capability in ['switch', 'fan']) {
            if (!(command in ['ON','OFF'])) {
                render status:400, contentType:'application/json', data:'{"error":"unsupported_command"}'
                return
            }
            if (command == 'ON') dev.on() else dev.off()
        } else if (capability == 'brightness') {
            BigDecimal requestedLevel = null
            try { requestedLevel = new BigDecimal(commandValue.toString()) } catch (Exception ignored) { }
            if (requestedLevel == null || requestedLevel < 0 || requestedLevel > 100 || requestedLevel.stripTrailingZeros().scale() > 0) {
                render status:400, contentType:'application/json', data:'{"error":"invalid_brightness_level"}'
                return
            }
            if (!amaDeviceSupportsAttribute(dev, 'level')) {
                render status:400, contentType:'application/json', data:'{"error":"brightness_not_supported"}'
                return
            }
            Integer level = requestedLevel.intValue()
            BigDecimal transitionMs = null
            try { if (body.transitionTimeInMilliseconds != null) transitionMs = new BigDecimal(body.transitionTimeInMilliseconds.toString()) } catch (Exception ignored) { }
            if (transitionMs != null && transitionMs > 0) {
                Integer rateSeconds = Math.max(1, (int)Math.ceil(transitionMs.doubleValue() / 1000.0d))
                dev.setLevel(level, rateSeconds)
            } else {
                // Omitted or zero transition means an immediate level change.
                dev.setLevel(level)
            }
        } else if (capability == 'colorTemperature') {
            BigDecimal requestedKelvin = null
            try { requestedKelvin = new BigDecimal(commandValue.toString()) } catch (Exception ignored) { }
            if (requestedKelvin == null || requestedKelvin < 1000 || requestedKelvin > 10000 || requestedKelvin.stripTrailingZeros().scale() > 0) {
                render status:400, contentType:'application/json', data:'{"error":"invalid_color_temperature"}'
                return
            }
            if (!amaDeviceSupportsAttribute(dev, 'colorTemperature')) {
                render status:400, contentType:'application/json', data:'{"error":"color_temperature_not_supported"}'
                return
            }
            // Use the standard one-argument Hubitat command for broad custom-driver compatibility.
            dev.setColorTemperature(requestedKelvin.intValue())
        } else if (capability == 'color') {
            Map colorMap = commandValue instanceof Map ? commandValue as Map : [:]
            BigDecimal requestedHue = null; BigDecimal requestedSaturation = null; BigDecimal requestedLevel = null
            try { requestedHue = new BigDecimal(colorMap.hue.toString()) } catch (Exception ignored) { }
            try { requestedSaturation = new BigDecimal(colorMap.saturation.toString()) } catch (Exception ignored) { }
            try { requestedLevel = new BigDecimal(colorMap.level.toString()) } catch (Exception ignored) { }
            if (requestedHue == null || requestedSaturation == null || requestedLevel == null || requestedHue < 0 || requestedHue > 100 || requestedSaturation < 0 || requestedSaturation > 100 || requestedLevel < 0 || requestedLevel > 100) {
                render status:400, contentType:'application/json', data:'{"error":"invalid_color_map"}'
                return
            }
            if (!amaDeviceSupportsAttribute(dev, 'hue') || !amaDeviceSupportsAttribute(dev, 'saturation') || !amaDeviceSupportsAttribute(dev, 'level')) {
                render status:400, contentType:'application/json', data:'{"error":"color_control_not_supported"}'
                return
            }
            dev.setColor([hue:requestedHue.intValue(), saturation:requestedSaturation.intValue(), level:requestedLevel.intValue()])
        } else if (capability == 'thermostat') {
            Map thermostatCommand = commandValue instanceof Map ? commandValue as Map : [:]
            if (!thermostatCommand || thermostatCommand.keySet().any { !(it in ['heatingSetpoint','coolingSetpoint','thermostatMode']) }) {
                render status:400, contentType:'application/json', data:'{"error":"invalid_thermostat_command"}'
                return
            }
            if (thermostatCommand.thermostatMode != null) {
                String requestedMode = thermostatCommand.thermostatMode.toString()
                if (!(requestedMode in ['off','heat','cool','auto','emergencyHeat']) || !amaDeviceSupportsAttribute(dev, 'thermostatMode') || !dev.hasCommand('setThermostatMode')) {
                    render status:400, contentType:'application/json', data:'{"error":"thermostat_mode_not_supported"}'
                    return
                }
                if (requestedMode != 'off' && dev.currentValue('safetyStatus')?.toString() == 'active') {
                    render status:409, contentType:'application/json', data:'{"error":"THERMOSTAT_SAFETY_HOLD"}'
                    return
                }
                dev.setThermostatMode(requestedMode)
            }
            if (thermostatCommand.heatingSetpoint != null) {
                BigDecimal requestedHeat = null
                try { requestedHeat = new BigDecimal(thermostatCommand.heatingSetpoint.toString()) } catch (Exception ignored) { }
                if (requestedHeat == null || !dev.hasCommand('setHeatingSetpoint')) {
                    render status:400, contentType:'application/json', data:'{"error":"heating_setpoint_not_supported"}'
                    return
                }
                dev.setHeatingSetpoint(requestedHeat)
            }
            if (thermostatCommand.coolingSetpoint != null) {
                BigDecimal requestedCool = null
                try { requestedCool = new BigDecimal(thermostatCommand.coolingSetpoint.toString()) } catch (Exception ignored) { }
                if (requestedCool == null || !dev.hasCommand('setCoolingSetpoint')) {
                    render status:400, contentType:'application/json', data:'{"error":"cooling_setpoint_not_supported"}'
                    return
                }
                dev.setCoolingSetpoint(requestedCool)
            }
            String scale = location?.temperatureScale?.toString() ?: 'F'
            Map actualState = [:]
            Object heat = dev.currentValue('heatingSetpoint'); Object cool = dev.currentValue('coolingSetpoint')
            if (heat != null) actualState.lowerSetpoint = [value:heat, scale:(scale == 'C' ? 'CELSIUS' : 'FAHRENHEIT')]
            if (cool != null) actualState.upperSetpoint = [value:cool, scale:(scale == 'C' ? 'CELSIUS' : 'FAHRENHEIT')]
            Object dashboardMode = dev.currentValue('thermostatMode') ?: dev.currentValue('physicalThermostatMode')
            Map modeMap = [off:'OFF', heat:'HEAT', cool:'COOL', auto:'AUTO', emergencyHeat:'EM_HEAT']
            if (dashboardMode != null && modeMap[dashboardMode.toString()] != null) actualState.thermostatMode = modeMap[dashboardMode.toString()]
            Object opState = dev.currentValue('thermostatOperatingState')
            if (opState != null) actualState.thermostatOperatingState = opState.toString().toUpperCase()
            Object ambient = dev.currentValue('temperature')
            if (ambient != null) actualState.temperature = [value:ambient, scale:(scale == 'C' ? 'CELSIUS' : 'FAHRENHEIT')]
            render status:202, contentType:'application/json', data:groovy.json.JsonOutput.toJson([accepted:true, endpointId:endpointId, hubitatDeviceId:deviceId, capability:capability, command:'THERMOSTAT', state:actualState])
            return
        } else if (capability == 'fanSpeed') {
            String speed = command?.toLowerCase()
            if (!(speed in ['low','medium-low','medium','medium-high','high'])) {
                render status:400, contentType:'application/json', data:'{"error":"unsupported_fan_speed"}'
                return
            }
            if (!amaDeviceSupportsAttribute(dev, 'speed')) {
                render status:400, contentType:'application/json', data:'{"error":"fan_speed_not_supported"}'
                return
            }
            dev.setSpeed(speed)
        } else {
            render status:400, contentType:'application/json', data:'{"error":"unsupported_capability_command"}'
            return
        }
        render status:202, contentType:'application/json', data:groovy.json.JsonOutput.toJson([accepted:true, endpointId:endpointId, hubitatDeviceId:deviceId, capability:capability, command:command])
    } catch (Exception e) {
        logWarn "Hubitat ${capability} command failed for ${dev.displayName}: ${e.message}"
        render status:500, contentType:'application/json', data:'{"error":"command_failed"}'
    }
}

private void updateAppLabel() {
    // Keep the Hubitat GUI label versioned; logMessage() deliberately uses a
    // separate fixed, version-free prefix for all operational log entries.
    try {
        String expected = "Alexa Manager Advanced v${version()}"
        def currentLabel = app?.label
        if (currentLabel != null && currentLabel.toString() != expected) app.updateLabel(expected)
    } catch (Exception e) {
        logWarn "Could not refresh Parent app label; continuing normally: ${e.message}"
    }
}

private String formatLocalDateTime(Object value) {
    if (value == null) return 'Not available'
    try {
        Date parsed
        if (value instanceof Date) parsed = value as Date
        else if (value instanceof Number) parsed = new Date((value as Number).longValue())
        else {
            String raw = value.toString().trim()
            try { parsed = Date.parse("yyyy-MM-dd'T'HH:mm:ss.SSSXXX", raw) }
            catch (Exception ignored) {
                try { parsed = Date.parse("yyyy-MM-dd'T'HH:mm:ssXXX", raw) }
                catch (Exception ignoredAgain) { parsed = Date.parse('yyyy-MM-dd HH:mm:ss', raw) }
            }
        }
        return parsed.format("MMMM d, yyyy 'at' h:mm a", location?.timeZone ?: TimeZone.getDefault())
    } catch (Exception ignored) { return value.toString() }
}

public Boolean testAmaNasService() {
    if (!isAmaConfigured()) {
        state.nasStatus = 'Unavailable'
        state.nasLastError = 'Enter both the AMA NAS Base URL and API Key before testing the connection.'
        state.nasLastTestAt = now()
        logError state.nasLastError
        return false
    }
    state.nasStatus = 'Testing'
    state.nasLastError = null
    try {
        httpGet([uri:getAmaBaseUrl(), path:'/api/health', timeout:8]) { healthResp ->
            if (!(healthResp?.status >= 200 && healthResp?.status < 300)) {
                state.nasStatus = 'Unavailable'
                state.nasLastTestAt = now()
                state.nasLastError = "NAS health check returned HTTP ${healthResp?.status ?: 'unknown'}."
                logError state.nasLastError
                return
            }
            Map health = healthResp.data instanceof Map ? healthResp.data : (healthResp.data ? (parseJson(healthResp.data.toString()) ?: [:]) : [:])
            if (!health.status?.toString()?.equalsIgnoreCase('ok')) {
                state.nasStatus = 'Unavailable'
                state.nasLastTestAt = now()
                state.nasLastError = 'NAS health endpoint responded, but did not report status OK.'
                logError state.nasLastError
                return
            }
            state.nasVersion = health.version?.toString()
            // Verify the configured API key as well as basic network reachability.
            try {
                httpGet([uri:getAmaBaseUrl(), path:'/api/v1/devices', headers:getAmaApiHeaders(), timeout:8]) { registryResp ->
                    state.nasLastTestAt = now()
                    Map registry = registryResp?.data instanceof Map ? registryResp.data : (registryResp?.data ? (parseJson(registryResp.data.toString()) ?: [:]) : [:])
                    if (registryResp?.status >= 200 && registryResp?.status < 300 && registry.devices instanceof Collection) {
                        state.nasStatus = 'Connected'
                        state.nasLastError = null
                        logDebug "AMA NAS connection and API key verified${state.nasVersion ? ' (v' + state.nasVersion + ')' : ''}."
                    } else {
                        state.nasStatus = 'Unavailable'
                        state.nasLastError = registryResp?.status == 401 || registryResp?.status == 403 ?
                            'NAS is reachable, but the configured API Key was rejected.' :
                            "Authenticated NAS registry check failed (HTTP ${registryResp?.status ?: 'unknown'})."
                        logError state.nasLastError
                    }
                }
            } catch (Exception e) {
                state.nasStatus = 'Unavailable'
                state.nasLastTestAt = now()
                state.nasLastError = "Authenticated NAS check failed: ${e.message}"
                logError state.nasLastError
            }
        }
        return true
    } catch (Exception e) {
        state.nasStatus = 'Unavailable'
        state.nasLastTestAt = now()
        state.nasLastError = "NAS health check failed: ${e.message}"
        logError state.nasLastError
        return false
    }
}

/* Parent-owned service boundary. Child apps must not each maintain separate NAS credentials. */
public String getAmaBaseUrl() {
    return (settings.amaUrl ?: '').toString().trim().replaceAll('/+$', '')
}

public Map getAmaApiHeaders() {
    return [Authorization: "Bearer ${settings.amaApiKey ?: ''}", Accept: 'application/json']
}

public Boolean isAmaConfigured() {
    return (getAmaBaseUrl() && settings.amaApiKey) ? true : false
}

/* Parent-owned telemetry transport. Children submit complete events to the Parent;
   the Parent forwards them to the NAS using its existing service credentials. */
public Boolean forwardTelemetryEvent(String eventName, Map payload = [:]) {
    if (!isAmaConfigured()) {
        logWarn 'Telemetry event not forwarded: AMA NAS connection is not configured.'
        return false
    }
    Map envelope = [
        event: eventName ?: 'hubitat_event',
        timestamp: new Date().format("yyyy-MM-dd'T'HH:mm:ss.SSSXXX", location?.timeZone ?: TimeZone.getDefault()),
        payload: payload ?: [:]
    ]
    try {
        httpPostJson([uri: getAmaBaseUrl(), path: '/api/v1/telemetry/hubitat-event',
                      headers: getAmaApiHeaders(), body: envelope, timeout: 8]) { resp ->
            if (resp.status >= 200 && resp.status < 300) {
                state.lastTelemetryForwardAt = now()
                state.remove('lastTelemetryForwardError')
                logDebug "Forwarded telemetry event '${eventName}' to AMA NAS."
            } else {
                state.lastTelemetryForwardError = "Telemetry HTTP ${resp.status}"
                logWarn state.lastTelemetryForwardError
            }
        }
        return true
    } catch (Exception e) {
        state.lastTelemetryForwardError = "Telemetry forwarding failed: ${e.message}"
        logWarn state.lastTelemetryForwardError
        return false
    }
}

/* Parent-owned authenticated monitoring read. The Monitoring child never stores NAS credentials. */
public Boolean requestMonitoringStatus() {
    if (!isAmaConfigured()) {
        String detail = 'AMA NAS monitoring status unavailable: Parent connection is not configured.'
        state.lastMonitoringStatusError = detail
        logWarn detail
        return false
    }
    try {
        httpGet([uri: getAmaBaseUrl(), path: '/api/v1/monitoring/status',
                 headers: getAmaApiHeaders(), timeout: 8]) { resp ->
            if (resp.status >= 200 && resp.status < 300) {
                Map body = resp.data instanceof Map ? resp.data : (resp.data ? (parseJson(resp.data.toString()) ?: [:]) : [:])
                state.remove('lastMonitoringStatusError')
                state.nasMonitoringStatus = body
                state.nasMonitoringStatusAt = now()
                logDebug 'Retrieved AMA NAS monitoring status.'
            } else {
                String detail = "AMA NAS monitoring status returned HTTP ${resp.status}."
                state.lastMonitoringStatusError = detail
                logWarn detail
            }
        }
        return true
    } catch (Exception e) {
        String detail = "AMA NAS monitoring request failed: ${e.message}"
        state.lastMonitoringStatusError = detail
        logWarn detail
        return false
    }
}


/** Parent-controlled refresh of an individual NAS-cached data domain. */
private Boolean requestDataDomainRefresh(String domain, String apiPath) {
    if (!isAmaConfigured()) {
        state["sync${domain.capitalize()}Pending"] = false
        state["sync${domain.capitalize()}Result"] = 'ERROR: Parent NAS connection is not configured.'
        return false
    }
    if (state["sync${domain.capitalize()}Pending"] == true) {
        logDebug "${domain} refresh already pending; duplicate request suppressed."
        return true
    }
    state["sync${domain.capitalize()}Pending"] = true
    state["sync${domain.capitalize()}Result"] = 'Running…'
    state["sync${domain.capitalize()}StartedAt"] = now()
    try {
        httpPostJson([uri:getAmaBaseUrl(), path:apiPath, headers:getAmaApiHeaders(), body:[:], timeout:45]) { resp ->
            state["sync${domain.capitalize()}Pending"] = false
            state["sync${domain.capitalize()}CompletedAt"] = now()
            if (resp?.status >= 200 && resp?.status < 300) {
                Map body = resp.data instanceof Map ? resp.data : (resp.data ? (parseJson(resp.data.toString()) ?: [:]) : [:])
                String retrieved = body.retrievedAt?.toString() ?: body.retrieved_at?.toString() ?: 'timestamp unavailable'
                String countLabel = body.deviceCount != null ? "${body.deviceCount} devices" : (body.count != null ? "${body.count} records" : 'updated')
                state["sync${domain.capitalize()}Result"] = "SUCCESS: ${countLabel}; ${retrieved}"
                logInfo "${domain.capitalize()} refresh completed: ${countLabel}; ${retrieved}."
                if (domain == 'hubitat') {
                    state.hubitatInventoryLastRefreshAt = now()
                }
            } else {
                state["sync${domain.capitalize()}Result"] = "ERROR: NAS refresh returned HTTP ${resp?.status ?: 'unknown'}. Existing cache retained."
                logWarn state["sync${domain.capitalize()}Result"]
            }
            if (state.syncAllPending == true && !(['hubitat','groups'].any { state["sync${it.capitalize()}Pending"] == true }) && state.amazonInventoryRefreshPending != true) {
                state.syncAllPending = false
                state.syncAllCompletedAt = now()
            }
        }
        return true
    } catch (Exception e) {
        state["sync${domain.capitalize()}Pending"] = false
        state["sync${domain.capitalize()}CompletedAt"] = now()
        state["sync${domain.capitalize()}Result"] = "ERROR: ${e.message}"
        logError state["sync${domain.capitalize()}Result"]
        return false
    }
}

/* Parent-owned Amazon inventory and endpoint ownership reconciliation.
 * Only this Parent contacts the NAS. The snapshot is normalized and read-only;
 * it never creates, updates, disables, or removes an Alexa endpoint.
 */
public Boolean requestAmazonInventoryRefresh(String reason = 'Parent request') {
    if (!isAmaConfigured()) {
        state.amazonInventoryLastError = 'Amazon inventory refresh unavailable: Parent NAS connection is not configured.'
        state.amazonInventoryLastCompletedAt = now()
        logError state.amazonInventoryLastError
        return false
    }
    if (state.amazonInventoryRefreshPending == true && state.amazonInventoryRefreshStartedAt &&
        (now() - (state.amazonInventoryRefreshStartedAt as Long)) < 300000L) {
        logDebug 'Amazon inventory refresh already in progress; duplicate request suppressed.'
        return true
    }
    state.amazonInventoryRefreshPending = true
    state.amazonInventoryRefreshStartedAt = now()
    state.amazonInventoryRefreshReason = reason ?: 'Parent request'
    try {
        // NAS performs retrieval, normalization, persistence and reconciliation.
        // Parent receives only a compact completion result, never the inventory.
        httpPostJson([uri:getAmaBaseUrl(), path:'/api/v1/amazon/inventory/refresh',
                      headers:getAmaApiHeaders(), body:[:], timeout:30]) { resp ->
            state.amazonInventoryRefreshPending = false
            state.amazonInventoryLastCompletedAt = now()
            if (resp?.status >= 200 && resp?.status < 300) {
                Map body = resp.data instanceof Map ? resp.data : (resp.data ? (parseJson(resp.data.toString()) ?: [:]) : [:])
                state.amazonInventoryRetrievedAt = body.retrievedAt
                state.amazonInventoryLastSuccessAt = now() as Long
                state.amazonInventoryLastError = null
                state.amazonInventoryLastReason = state.amazonInventoryRefreshReason
                state.amazonInventoryLastResult = "SUCCESS:Amazon inventory refreshed on NAS — ${body.count ?: 0} endpoints."
                distributeAmazonInventoryUpdate(getAmazonInventoryStatus(), [:])
                requestAmaSkillEndpointRegistryRefresh('After Amazon inventory refresh')
                logInfo state.amazonInventoryLastResult
            } else {
                state.amazonInventoryLastError = "NAS Amazon inventory refresh returned HTTP ${resp?.status ?: 'unknown'}."
                state.amazonInventoryLastResult = 'ERROR:' + state.amazonInventoryLastError
                logError state.amazonInventoryLastError
                notifyAmazonInventoryFailure(state.amazonInventoryLastError)
            }
            if (state.syncAllPending == true && state.syncHubitatPending != true && state.syncGroupsPending != true) {
                state.syncAllPending = false
                state.syncAllCompletedAt = now()
            }
        }
        return true
    } catch (Exception e) {
        state.amazonInventoryRefreshPending = false
        state.amazonInventoryLastCompletedAt = now()
        state.amazonInventoryLastError = "NAS Amazon inventory refresh failed: ${e.message}"
        state.amazonInventoryLastResult = 'ERROR:' + state.amazonInventoryLastError
        logError state.amazonInventoryLastError
        notifyAmazonInventoryFailure(state.amazonInventoryLastError)
        return false
    }
}

/** Read the NAS Smart Home skill's own discovery observations. These are
 * evidence that Alexa invoked AMA discovery and received the endpoint list;
 * they do not replace the independent Alexa household inventory check.
 */
public Boolean requestAmaSkillEndpointRegistryRefresh(String reason = 'Parent request') {
    logDebug "Starting NAS endpoint-registry retrieval; reason=${reason}."
    if (!isAmaConfigured()) {
        logWarn 'Cannot refresh AMA endpoint registry: NAS URL/API key is not configured.'
        return false
    }
    logTrace "Requesting NAS AMA endpoint registry; reason=${reason}; url=${getAmaBaseUrl()}/api/v1/devices."
    try {
        httpGet([uri:getAmaBaseUrl(), path:'/api/v1/devices', headers:getAmaApiHeaders(), timeout:12]) { resp ->
            if (resp?.status >= 200 && resp?.status < 300) {
                Map body = resp.data instanceof Map ? resp.data : (resp.data ? (parseJson(resp.data.toString()) ?: [:]) : [:])
                if (!(body.devices instanceof Collection)) {
                    state.amaSkillRegistryLastError = 'NAS AMA endpoint registry response did not contain a devices collection; previous snapshot retained.'
                    logWarn state.amaSkillRegistryLastError
                    return
                }
                // Endpoint metadata is already held in the single active subscription map.
                // Do not persist a second copy of the NAS registry on Hubitat.
                state.remove('amaSkillEndpointRegistry')
                state.amaSkillRegistryLastSuccessAt = now() as Long
                state.amaSkillRegistryLastReason = reason ?: 'Parent request'
                state.remove('amaSkillRegistryLastError')
                logDebug "NAS endpoint-registry response received: ${(body.devices as Collection).size()} endpoint record(s)."
                logTrace "NAS endpoint-registry payload accepted; endpoint IDs=${(body.devices as Collection).collect { it?.endpointId ?: 'unknown' }.join(',')}."
                refreshAmaDeviceSubscriptionsFromRecords(body.devices as Collection)
                logDebug "Retrieved AMA Alexa skill endpoint registry: ${(body.devices as Collection).size()} endpoints; ${state.amaDeviceSubscriptionCount ?: 0} attribute subscriptions active."
            } else {
                state.amaSkillRegistryLastError = "NAS AMA endpoint registry returned HTTP ${resp?.status ?: 'unknown'}; previous snapshot retained."
                logWarn state.amaSkillRegistryLastError
                logTrace "NAS endpoint-registry request failed at HTTP layer; status=${resp?.status ?: 'unknown'}."
            }
        }
        return true
    } catch (Exception e) {
        state.amaSkillRegistryLastError = "NAS AMA endpoint registry refresh failed: ${e.message}"
        logWarn state.amaSkillRegistryLastError
        logTrace "NAS endpoint-registry request exception: ${e.class?.name}: ${e.message}"
        return false
    }
}

public Map getAmaSkillEndpointRegistrySnapshot() {
    Map active = state.amaDeviceEndpointsByHubitatId instanceof Map ? state.amaDeviceEndpointsByHubitatId as Map : [:]
    return [endpointCount:active.size(), byDevice:active, retrievedAt:state.amaDeviceSubscriptionRefreshedAt]
}

private Map getAmaSkillDiscoveryForDevice(String deviceId) {
    Map snapshot = getAmaSkillEndpointRegistrySnapshot()
    Map byDevice = snapshot.byDevice instanceof Map ? snapshot.byDevice as Map : [:]
    return byDevice[deviceId?.toString()] instanceof Map ? byDevice[deviceId.toString()] as Map : [:]
}

public Map getAmaSkillEndpointRegistryStatus() {
    Map snapshot = getAmaSkillEndpointRegistrySnapshot()
    long ageMinutes = -1L
    try { if (state.amaSkillRegistryLastSuccessAt) ageMinutes = Math.max(0L, ((now() as Long) - (state.amaSkillRegistryLastSuccessAt as Long)) / 60000L) }
    catch (Exception ignored) { ageMinutes = -1L }
    return [available:snapshot.endpointCount != null, fresh:(ageMinutes >= 0L && ageMinutes <= 120L),
        endpointCount:(snapshot.endpointCount ?: 0) as Integer, retrievedAt:snapshot.retrievedAt,
        ageMinutes:ageMinutes, lastError:state.amaSkillRegistryLastError]
}

private Map normalizeAmazonInventory(Map response) {
    List normalized = []
    Map byDevice = [:]
    Map counts = [:]
    List rows = response.devices instanceof Collection ? response.devices as List : []

    rows.each { rowObject ->
        Map row = rowObject instanceof Map ? rowObject as Map : [:]
        Map raw = row.raw instanceof Map ? row.raw as Map : [:]
        Map legacy = raw.legacyAppliance instanceof Map ? raw.legacyAppliance as Map :
                     (row.legacyAppliance instanceof Map ? row.legacyAppliance as Map : [:])
        Map identity = legacy.driverIdentity instanceof Map ? legacy.driverIdentity as Map : [:]
        Map decoded = identifyKnownAmazonSkillIdentifier(identity.identifier?.toString())
        String skillId = decoded.skillId?.toString() ?: ''
        String stage = decoded.stage?.toString() ?: ''
        String namespace = identity.namespace?.toString() ?: 'UNKNOWN'
        String manufacturer = normalizeAmazonManufacturer(row.manufacturer ?: legacy.manufacturerName ?: raw.manufacturer)
        String owner
        if (namespace == 'SKILL' && (skillId == 'amzn1.ask.skill.c9249a2f-ac4f-433d-b1d3-d40df9e85e5a' || manufacturer.equalsIgnoreCase('Alexa Manager Advanced'))) {
            owner = 'AMA'
        } else if (namespace == 'SKILL' && manufacturer.equalsIgnoreCase('Hubitat')) {
            owner = 'LEGACY_HUBITAT'
        } else if (namespace == 'AAA' && manufacturer.equalsIgnoreCase('Amazon')) {
            owner = 'NATIVE_AMAZON'
        } else if (namespace == 'AlexaBridge') {
            owner = 'ALEXA_BRIDGE'
        } else if (namespace == 'AAA') {
            owner = "AAA_${manufacturer.toUpperCase().replaceAll('[^A-Z0-9]+', '_')}"
        } else if (namespace == 'AlexaBridge') {
            owner = "ALEXA_BRIDGE_${manufacturer.toUpperCase().replaceAll('[^A-Z0-9]+', '_')}"
        } else if (namespace == 'SKILL') {
            owner = "OTHER_SKILL_${manufacturer.toUpperCase().replaceAll('[^A-Z0-9]+', '_')}"
        } else {
            owner = 'OTHER'
        }

        String applianceId = (legacy.applianceId ?: row.applianceId ?: '').toString()
        // applianceId is an Amazon/skill payload field, not proof of a Hubitat
        // device identity. Never infer a Hubitat ID from its textual pattern.
        // A relationship must be supplied by the NAS relationship registry.
        String hubitatDeviceId = null
        String entityId = (legacy.entityId ?: row.entityId ?: row.endpointId ?: '').toString()
        List aliases = []
        if (legacy.aliases instanceof Collection) {
            aliases = legacy.aliases.collect { alias ->
                alias instanceof Map ? (alias.friendlyName ?: alias.name)?.toString() : null
            }.findAll { it }.unique()
        }
        Map network = legacy.applianceNetworkState instanceof Map ? legacy.applianceNetworkState as Map : [:]
        List types = legacy.applianceTypes instanceof Collection ? legacy.applianceTypes.collect { it.toString() } : []
        Map endpoint = [
            owner:owner,
            sourceNamespace:namespace,
            manufacturer:manufacturer,
            skillId:skillId ?: null,
            skillStage:stage ?: null,
            name:(row.name ?: row.friendlyName ?: legacy.friendlyName ?: 'Unnamed endpoint').toString(),
            friendlyName:(legacy.friendlyName ?: row.name ?: 'Unnamed endpoint').toString(),
            aliases:aliases,
            applianceId:applianceId ?: null,
            entityId:entityId ?: null,
            hubitatDeviceId:hubitatDeviceId,
            identityAssociation:'UNVERIFIED',
            endpointTypes:types,
            isEnabled:legacy.isEnabled == null ? null : (legacy.isEnabled as Boolean),
            reachability:network.reachability?.toString(),
            createdAt:network.createdAt,
            lastSeenAt:network.lastSeenAt
        ]
        normalized << endpoint
        counts[owner] = ((counts[owner] ?: 0) as Integer) + 1
        if (hubitatDeviceId) {
            List matches = byDevice[hubitatDeviceId] instanceof List ? byDevice[hubitatDeviceId] as List : []
            matches << endpoint
            byDevice[hubitatDeviceId] = matches
        }
    }

    return [retrievedAt:(response.retrievedAt ?: new Date().format("yyyy-MM-dd'T'HH:mm:ss.SSSXXX", location?.timeZone ?: TimeZone.getDefault())).toString(),
            endpointCount:normalized.size(), counts:counts, endpoints:normalized, byDevice:byDevice]
}

/*
 * Hubitat's Groovy sandbox rejects java.util.Base64 decoder calls. The AMA
 * skill identity is stable and was confirmed from the live Amazon inventory,
 * so classify this exact opaque identifier without decoding it at runtime.
 * The current account is linked to the AMA development-stage skill.
 */
private Map identifyKnownAmazonSkillIdentifier(String identifier) {
    if (identifier == 'eyJza2lsbElkIjoiYW16bjEuYXNrLnNraWxsLmM5MjQ5YTJmLWFjNGYtNDMzZC1iMWQzLWQ0MGRmOWU4NWU1YSIsInN0YWdlIjoiZGV2ZWxvcG1lbnQifQ==') {
        return [skillId:'amzn1.ask.skill.c9249a2f-ac4f-433d-b1d3-d40df9e85e5a', stage:'development']
    }
    return [:]
}

private String normalizeAmazonManufacturer(Object value) {
    if (value instanceof Map) {
        Map map = value as Map
        if (map.value instanceof Map && map.value.text != null) return map.value.text.toString()
        if (map.text != null) return map.text.toString()
        if (map.name != null) return map.name.toString()
    }
    return value == null ? 'UNKNOWN' : value.toString()
}

public Map getAmazonInventorySnapshot() {
    if (!isAmaConfigured()) return [:]
    Map snapshot = [:]
    try {
        httpGet([uri:getAmaBaseUrl(), path:'/api/v1/amazon/inventory', headers:getAmaApiHeaders(), timeout:12]) { resp ->
            if (resp?.status >= 200 && resp?.status < 300) {
                Map body = resp.data instanceof Map ? resp.data : (resp.data ? (parseJson(resp.data.toString()) ?: [:]) : [:])
                List devices = body.devices instanceof List ? body.devices as List : []
                Map ownerAliases = ['AMA':'AMA', 'Legacy Echo Skill':'LEGACY_HUBITAT', 'Amazon native':'NATIVE_AMAZON',
                    'Alexa Bridge':'ALEXA_BRIDGE', 'Unknown':'OTHER']
                List normalized = devices.collect { row ->
                    Map item = row instanceof Map ? row as Map : [:]
                    String source = item.source?.toString() ?: 'OTHER'
                    String owner = ownerAliases[source] ?: (source == 'Other skill' ? 'OTHER_SKILL' : (source == 'Amazon ecosystem' ? 'NATIVE_AMAZON' : 'OTHER'))
                    [owner:owner, sourceNamespace:item.sourceNamespace, manufacturer:item.manufacturer,
                     name:item.name ?: 'Unnamed endpoint', friendlyName:item.name ?: 'Unnamed endpoint',
                     applianceId:item.applianceId, entityId:item.entityId, endpointTypes:item.entityType ? [item.entityType.toString()] : [],
                     reachability:null, isEnabled:null, hubitatDeviceId:null]
                }
                snapshot = [retrievedAt:body.retrievedAt, endpointCount:(body.count ?: normalized.size()) as Integer,
                    endpoints:normalized, counts:normalized.countBy { it.owner ?: 'OTHER' }]
            }
        }
    } catch (Exception e) { logWarn "Could not retrieve NAS-owned Amazon inventory: ${e.message}" }
    return snapshot
}

public Map getAmazonInventoryStatus() {
    Map snapshot = getAmazonInventorySnapshot()
    long ageMinutes = -1L
    try {
        if (snapshot.retrievedAt) ageMinutes = Math.max(0L, ((now() as Long) - Date.parse("yyyy-MM-dd'T'HH:mm:ss.SSSX", snapshot.retrievedAt.toString()).time) / 60000L)
    } catch (Exception ignored) { }
    boolean available = snapshot.endpointCount != null
    boolean fresh = available && ageMinutes >= 0L && ageMinutes <= 120L
    return [available:available, fresh:fresh, stale:(available && !fresh), endpointCount:(snapshot.endpointCount ?: 0) as Integer,
        counts:snapshot.counts instanceof Map ? snapshot.counts : [:], retrievedAt:snapshot.retrievedAt,
        ageMinutes:ageMinutes, refreshPending:state.amazonInventoryRefreshPending == true,
        lastError:state.amazonInventoryLastError, lastReason:state.amazonInventoryLastReason]
}

public Map getAmazonExposureForDevice(String deviceId) {
    String id = deviceId?.toString()
    Map snapshot = getAmazonInventorySnapshot()
    Map status = getAmazonInventoryStatus()
    if (!id || !snapshot) return [checked:false, status:'NOT_CHECKED', endpoints:[], endpointCount:0, snapshotFresh:false, skillDiscovery:getAmaSkillDiscoveryForDevice(id)]
    List matches = snapshot.byDevice instanceof Map && snapshot.byDevice[id] instanceof List ?
                   snapshot.byDevice[id] as List : []
    if (!matches) {
        // Parent no longer infers household-to-Hubitat associations from an
        // Amazon payload string. Absence of an explicit NAS relationship is
        // unknown, not proof that Alexa has no representation for this device.
        return [checked:false, status:'UNVERIFIED_RELATIONSHIP', endpoints:[], endpointCount:0,
                snapshotFresh:status.fresh == true, retrievedAt:status.retrievedAt,
                relationshipAuthority:'AMA_NAS', skillDiscovery:getAmaSkillDiscoveryForDevice(id)]
    }
    List matchedOwners = matches.collect { it.owner?.toString() }.unique()
    String owner = matchedOwners.size() == 1 ? matches[0].owner.toString() : 'MIXED'
    String observedStatus = matches.size() > 1 ? (matchedOwners.size() > 1 ? 'MULTI_OWNER_EXPOSURE' : 'DUPLICATE_ENDPOINTS') : 'EXPOSED'
    return [checked:true, status:observedStatus,
            owner:owner, endpoints:matches, endpointCount:matches.size(),
            snapshotFresh:status.fresh == true, retrievedAt:status.retrievedAt, skillDiscovery:getAmaSkillDiscoveryForDevice(id)]
}

public Map getAmazonEndpointsBySource() {
    Map result = [:]
    getAmazonInventorySnapshot().endpoints?.each { endpoint ->
        String owner = endpoint.owner?.toString() ?: 'OTHER'
        List items = result[owner] instanceof List ? result[owner] as List : []
        items << endpoint
        result[owner] = items
    }
    return result
}

public Map buildAmazonReconciliationSummary() {
    Map status = getAmazonInventoryStatus()
    Map candidates = getDeviceInventory()
    Map management = getManagementRecords()
    List endpoints = getAmazonInventorySnapshot().endpoints instanceof List ? getAmazonInventorySnapshot().endpoints as List : []
    List amaEndpoints = endpoints.findAll { it.owner == 'AMA' }
    int approved = 0, approvedNotExposed = 0, approvedWithoutAma = 0, approvedWithLegacy = 0, approvedWithOther = 0
    int withAma = 0, withLegacy = 0, withOther = 0, notChecked = 0, duplicateAma = 0, multiOwner = 0
    candidates.each { deviceId, candidate ->
        Map record = management[deviceId.toString()] instanceof Map ? management[deviceId.toString()] as Map : [:]
        if (record.approvedForAmazon == true) approved++
        Map observed = getAmazonExposureForDevice(deviceId.toString())
        List found = observed.endpoints instanceof List ? observed.endpoints as List : []
        int amaCount = found.count { it.owner == 'AMA' }
        if (amaCount > 1) duplicateAma++
        if (observed.status == 'MULTI_OWNER_EXPOSURE') multiOwner++
        boolean hasLegacy = found.any { it.owner == 'LEGACY_HUBITAT' }
        boolean hasOther = found.any { !(it.owner in ['AMA', 'LEGACY_HUBITAT']) }
        if (amaCount > 0) withAma++
        if (hasLegacy) withLegacy++
        if (hasOther) withOther++
        if (!found && observed.checked != true) notChecked++
        if (record.approvedForAmazon == true && status.fresh == true && amaCount == 0) {
            approvedWithoutAma++
            if (!found) approvedNotExposed++
            else if (found.any { it.owner == 'LEGACY_HUBITAT' }) approvedWithLegacy++
            else approvedWithOther++
        }
    }
    int disabledAma = amaEndpoints.count { it.isEnabled == false }
    int unreachableAma = amaEndpoints.count { it.reachability && !it.reachability.equalsIgnoreCase('REACHABLE') }
    int unknownReachabilityAma = amaEndpoints.count { !it.reachability }
    // Cross-domain orphan and match counts are intentionally not calculated
    // here. The NAS relationship registry is the sole authority for those joins.
    return [available:status.available, fresh:status.fresh, endpointCount:status.endpointCount,
            relationshipAuthority:'AMA_NAS', identityJoinStatus:'EXPLICIT_RELATIONSHIPS_ONLY',
            approvedCandidates:approved, approvedNotExposed:approvedNotExposed,
            approvedWithoutAmaEndpoint:approvedWithoutAma, approvedWithLegacyExposure:approvedWithLegacy,
            approvedWithOtherExposure:approvedWithOther, candidatesWithAma:withAma, candidatesWithLegacyHubitat:withLegacy,
            candidatesWithOtherExposure:withOther, candidatesNotChecked:notChecked, duplicateAmaMatches:duplicateAma,
            multiOwnerExposureCount:multiOwner,
            amaEndpointCount:amaEndpoints.size(), disabledAmaEndpoints:disabledAma,
            unreachableAmaEndpoints:unreachableAma, unknownReachabilityAmaEndpoints:unknownReachabilityAma,
            amaEndpointsWithoutCandidate:null, relationshipsPendingNasReconciliation:true]
}

private void distributeAmazonInventoryUpdate(Map status, Map reconciliation) {
    recordParentMonitoringEvent('amazon.inventory.updated', [status:status ?: [:], reconciliation:reconciliation ?: [:]])
}

private void notifyAmazonInventoryFailure(String detail) {
    state.lastAmazonInventoryError = detail?.toString()
    recordParentMonitoringEvent('amazon.inventory.error', [message:detail?.toString()])
}

private Map getNasHubitatInventory() {
    if (!isAmaConfigured()) return [:]
    Map result = [:]
    try {
        httpGet([uri:getAmaBaseUrl(), path:'/api/v1/hubitat/inventory', headers:getAmaApiHeaders(), timeout:12]) { resp ->
            if (resp?.status >= 200 && resp?.status < 300) result = resp.data instanceof Map ? resp.data : (resp.data ? (parseJson(resp.data.toString()) ?: [:]) : [:])
        }
    } catch (Exception e) { logWarn "Could not retrieve NAS-owned Hubitat inventory: ${e.message}" }
    return result
}

public Map getInventoryStatus() {
    Map inventory = getNasHubitatInventory()
    Map devices = inventory.devices instanceof Map ? inventory.devices as Map : [:]
    return [deviceCount:(inventory.deviceCount ?: devices.size()) as Integer,
            presentCount:(inventory.deviceCount ?: devices.size()) as Integer,
            unverifiedCount:0, lastScan:inventory.retrievedAt,
            lastResult:inventory.deviceCount ? "NAS inventory contains ${inventory.deviceCount} Hubitat devices." : 'NAS inventory has not yet been refreshed.',
            lastScanReason:'NAS direct Hubitat inventory', durationMs:null,
            hubitatPlatformVersion:null, installedDriverCount:null,
            inventoryOwner:'AMA_NAS']
}

public Map getDeviceInventory() {
    // Compatibility accessor: do not retain or reconstruct a second inventory
    // inside Hubitat. Inventory consumers use the NAS Hubitat inventory API.
    return [:]
}

public Map getDeviceInventoryEntry(String deviceId) { return [:] }

public List getAuthorizedHubitatDeviceIds() {
    List ids = []

    // Exposure Batch authorization must reflect the Parent's actual device grants,
    // not just devices that currently have an active AMA state subscription.
    // A valid dynamic grant can exist before/without a subscription record.
    Map dynamicGrantResults = state.amaDynamicGrantResults instanceof Map ? state.amaDynamicGrantResults as Map : [:]
    Map dynamicEndpoints = state.amaDeviceEndpointsByHubitatId instanceof Map ? state.amaDeviceEndpointsByHubitatId as Map : [:]
    Set dynamicGrantIds = [] as Set
    dynamicGrantIds.addAll(dynamicGrantResults.keySet().collect { it?.toString() }.findAll { it })
    dynamicGrantIds.addAll(dynamicEndpoints.keySet().collect { it?.toString() }.findAll { it })

    dynamicGrantIds.each { id ->
        // Re-resolve against the current Hubitat setting so stale diagnostics or
        // deleted/unresolved devices never become authorization grants.
        if (getAuthorizedHubitatDevice(id)) ids << id
    }
    return ids.unique().sort()
}

public Boolean isHubitatDeviceAuthorizedForIo(String deviceId) {
    return getAuthorizedHubitatDevice(deviceId) != null
}

public void requestDeviceInventoryScan(String reason = 'Parent request') {
    if (!isAmaConfigured()) return
    try {
        httpPostJson([uri:getAmaBaseUrl(), path:'/api/v1/hubitat/inventory/refresh', headers:getAmaApiHeaders(), body:[reason:(reason ?: 'Parent request')], timeout:30]) { resp ->
            if (resp?.status >= 200 && resp?.status < 300) {
                Map body = resp.data instanceof Map ? resp.data : [:]
                state.lastScan = body.retrievedAt ?: now()
                state.lastScanResult = "NAS refreshed Hubitat inventory: ${body.deviceCount ?: 0} devices."
                state.lastInventoryUpdate = now()
                state.lastInventoryStatus = getInventoryStatus()
                logInfo state.lastScanResult
            } else logWarn "NAS Hubitat inventory refresh returned HTTP ${resp?.status ?: 'unknown'}."
        }
    } catch (Exception e) { logWarn "NAS Hubitat inventory refresh failed: ${e.message}" }
}

public void scanDeviceInventory(String reason = 'Requested scan') {
    requestDeviceInventoryScan(reason)
}

private Map getHubEnvironment() {
    Map cached = state.hubEnvironment instanceof Map ? state.hubEnvironment : [:]
    if (cached && cached.checkedAt && (now() - (cached.checkedAt as Long)) < 300000L) return cached
    String platform = null
    try { platform = getPlatformVersion()?.toString() } catch (Exception ignored) { }
    Map result = [platformVersion:platform, installedDriverCount:null, checkedAt:now()]
    state.hubEnvironment = result
    return result
}

private Map resolveDriverInfo(String driverType, Map dataValues) {
    String version = null
    ['driverVersion','driver_version','Driver Version'].each { key ->
        if (!version && dataValues?.get(key)?.toString()?.trim()) version = dataValues.get(key).toString().trim()
    }
    return [namespace:null, version:version]
}

private Map inspectDevice(dev) {
    Map attributes = readDefinitionNames(dev, 'getSupportedAttributes')
    Map commands = readDefinitionNames(dev, 'getSupportedCommands')
    Map capabilities = readCapabilities(dev)
    Map currentValues = readCurrentStates(dev)
    /* currentStates is a useful snapshot; currentValue() supplements wrappers/drivers
       where the snapshot is incomplete or unavailable. */
    currentValues.putAll(readCurrentValues(dev, attributes.names as List))
    Map dataValues = readDataValues(dev)
    Map groupInfo = detectGroupMembership(dev, dataValues, currentValues)
    Map driverInfo = resolveDriverInfo(dev.typeName?.toString(), dataValues)
    String driverType = safeString(dev.typeName) ?: 'Unknown Driver'
    boolean isGroupDevice = driverType.toLowerCase().contains('group')

    String id = dev.id?.toString()
    String hubitatName = safeString(dev.name)
    String hubitatLabel = safeString(dev.label)
        return [
        deviceId: id,
        hubitatName: hubitatName,
        hubitatLabel: hubitatLabel,
        roomName: safeString(readProperty(dev, 'roomName')),
        driverType: driverType,
        driverNamespace: driverInfo.namespace,
        driverVersion: driverInfo.version,
        isGroupDevice: isGroupDevice,
        groupDeviceDriver: isGroupDevice ? driverType : null,
        deviceNetworkId: safeString(dev.deviceNetworkId),
        manufacturer: dataValues.manufacturer ?: dataValues.MANUFACTURER ?: null,
        model: dataValues.model ?: dataValues.MODEL ?: null,
        firmwareVersion: dataValues.firmwareVersion ?: dataValues.firmware ?: null,
        serialNumber: dataValues.serialNumber ?: dataValues.serial ?: null,
        softwareVersion: dataValues.softwareVersion ?: dataValues.software_version ?: null,
        hardwareVersion: dataValues.hardwareVersion ?: dataValues.hardware_version ?: null,
        dataValues: dataValues,
        capabilities: capabilities.names,
        capabilityDetectionMethod: capabilities.method,
        supportedAttributes: attributes.names,
        supportedCommands: commands.names,
        currentValues: currentValues,
        groupMembershipStatus: groupInfo.status,
        groupMembershipEvidence: groupInfo.evidence,
        hubitatPlatformVersion: getHubEnvironment().platformVersion,
        detectedAt: formatTimestamp(now())
    ]
}

private Boolean hasDetectedMetadataChanged(Map previous, Map detected) {
    if (!previous) return true
    List scannerFields = ['hubitatName','hubitatLabel','roomName','driverType','driverNamespace','driverVersion','isGroupDevice','groupDeviceDriver','deviceNetworkId','manufacturer','model','firmwareVersion','serialNumber','softwareVersion','hardwareVersion','dataValues','capabilities','capabilityDetectionMethod','supportedAttributes','supportedCommands','currentValues','groupMembershipStatus','groupMembershipEvidence','hubitatPlatformVersion']
    return scannerFields.any { key -> previous[key] != detected[key] }
}

private Map mergeDetectedMetadata(Map previous, Map detected) {
    Map merged = new LinkedHashMap(previous ?: [:])
    merged.remove('displayName')
    /* Scanner-owned fields are refreshed. User/AMA-owned fields are deliberately retained. */
    detected.each { key, value -> merged[key] = value }
    merged.presentInHubitat = true
    merged.firstDiscovered = previous.firstDiscovered ?: detected.detectedAt
    merged.lastDiscovered = detected.detectedAt
    /* Amazon Name starts from Hubitat Label, but a nonblank managed name is never overwritten. */
    if (!(merged.amazonName?.toString()?.trim()) || merged.amazonNameDefaultedFromLabel == true) {
        merged.amazonName = detected.hubitatLabel ?: detected.hubitatName ?: ''
        merged.amazonNameDefaultedFromLabel = true
    }
    if (!merged.containsKey('amazonCapabilities')) merged.amazonCapabilities = []
    if (!merged.containsKey('approvedForAmazon')) merged.approvedForAmazon = false
    if (!merged.containsKey('exposureStatus')) merged.exposureStatus = 'NOT_EXPOSED'
    if (!merged.containsKey('namingReviewStatus')) merged.namingReviewStatus = 'NOT_REVIEWED'
    return merged
}

/*
 * Best-effort membership detection from metadata actually exposed by the device.
 * Hubitat drivers do not all publish group membership in a common field. A negative
 * result therefore means "not detected from available metadata", not proof of no group.
 */
private Map detectGroupMembership(dev, Map dataValues, Map currentValues) {
    List evidence = []
    Map sources = [dataValues:(dataValues ?: [:]), currentValues:(currentValues ?: [:])]
    sources.each { sourceName, sourceMap ->
        sourceMap.each { key, value ->
            String normalizedKey = key.toString().toLowerCase().replaceAll('[^a-z0-9]', '')
            String textValue = value == null ? '' : value.toString().trim()
            boolean membershipKey = normalizedKey in [
                'group', 'groups', 'groupid', 'groupids', 'groupname', 'groupnames',
                'groupmembership', 'groupmemberships', 'memberof', 'memberofgroups',
                'hubitatgroup', 'hubitatgroups', 'groupmember', 'isgroupmember'
            ]
            boolean membershipText = textValue.toLowerCase().contains('group member') ||
                                     textValue.toLowerCase().contains('member of group')
            if ((membershipKey && textValue && !(textValue.equalsIgnoreCase('false')) &&
                 !(textValue.equalsIgnoreCase('no')) && !(textValue.equals('[]'))) || membershipText) {
                evidence << "${sourceName}.${key}=${textValue.take(120)}"
            }
        }
    }
    return [status:evidence ? 'POTENTIAL_GROUP_MEMBER_HINT' : 'NOT_ASSESSED',
            evidence:evidence.unique()]
}

private Map readCapabilities(dev) {
    List names = []
    String methodUsed = 'attribute/command inference'
    try {
        def raw = dev.getCapabilities()
        if (raw instanceof Collection) {
            raw.each { item ->
                String name = normalizeDefinitionName(item)
                if (name) names << name
            }
            if (names) methodUsed = 'getCapabilities()'
        }
    } catch (Exception ignored) { }

    if (!names) {
        Map attrs = readDefinitionNames(dev, 'getSupportedAttributes')
        Map cmds = readDefinitionNames(dev, 'getSupportedCommands')
        Map inferred = inferCapabilities(attrs.names as List, cmds.names as List)
        names = inferred.names
    }
    return [names: names.unique().sort(), method: methodUsed]
}

private Map inferCapabilities(List attrs, List cmds) {
    Set a = (attrs ?: []).collect { it.toString().toLowerCase() } as Set
    Set c = (cmds ?: []).collect { it.toString().toLowerCase() } as Set
    Map<String, Map> rules = [
        'Switch': [a:['switch'], c:['on','off']],
        'SwitchLevel': [a:['level'], c:['setlevel']],
        'ColorControl': [a:['hue','saturation','color'], c:['setcolor','sethue','setsaturation']],
        'ColorTemperature': [a:['colortemperature'], c:['setcolortemperature']],
        'TemperatureMeasurement': [a:['temperature'], c:[]],
        'Thermostat': [a:['thermostatmode','thermostatoperatingstate','thermostatsetpoint','heatingsetpoint','coolingsetpoint'], c:['setthermostatmode','setheatingsetpoint','setcoolingsetpoint']],
        'RelativeHumidityMeasurement': [a:['humidity'], c:[]],
        'MotionSensor': [a:['motion'], c:[]],
        'ContactSensor': [a:['contact'], c:[]],
        'PresenceSensor': [a:['presence'], c:[]],
        'IlluminanceMeasurement': [a:['illuminance'], c:[]],
        'PowerMeter': [a:['power'], c:[]],
        'EnergyMeter': [a:['energy'], c:[]],
        'Battery': [a:['battery'], c:[]],
        'Lock': [a:['lock'], c:['lock','unlock']],
        'GarageDoorControl': [a:['door'], c:['opendoor','closedoor']],
        'WindowShade': [a:['windowshade'], c:['open','close','setposition']],
        'WaterSensor': [a:['water'], c:[]],
        'SmokeDetector': [a:['smoke'], c:[]],
        'CarbonMonoxideDetector': [a:['carbonmonoxide'], c:[]],
        'Valve': [a:['valve'], c:['open','close']],
        'PushableButton': [a:['pushed'], c:[]],
        'HoldableButton': [a:['held'], c:[]],
        'DoubleTapableButton': [a:['doubleTapped'], c:[]],
        'AudioVolume': [a:['volume','mute'], c:['setvolume','mute','unmute']]
    ]
    List found = []
    rules.each { cap, rule ->
        boolean matchA = (rule.a ?: []).any { token -> token.contains(' ') ? a.any { it in token.split(' ') } : a.contains(token) }
        boolean matchC = (rule.c ?: []).any { c.contains(it.toLowerCase()) }
        if (matchA || matchC) found << cap
    }
    return [names: found]
}

private Map readDefinitionNames(dev, String methodName) {
    List names = []
    try {
        def defs = dev."${methodName}"()
        if (defs instanceof Collection) defs.each { item ->
            String name = normalizeDefinitionName(item)
            if (name) names << name
        }
    } catch (Exception ignored) { }
    return [names: names.unique().sort()]
}

private String normalizeDefinitionName(Object item) {
    if (item == null) return null
    String value = null
    try { value = item.name?.toString() } catch (Exception ignored) { }
    if (!value) {
        String raw = item.toString()
        value = raw.contains(' ') ? raw.substring(raw.lastIndexOf(' ') + 1) : raw
    }
    value = value?.trim()
    return value ? value : null
}

private Map readCurrentValues(dev, List attributeNames) {
    Map values = [:]
    (attributeNames ?: []).each { attr ->
        try {
            def value = dev.currentValue(attr.toString())
            if (value != null) values[attr.toString()] = value
        } catch (Exception ignored) { }
    }
    return values
}

private Map readDataValues(dev) {
    Map values = [:]
    /* Device Information Viewer pattern: preserve all driver-provided data values. */
    try {
        def rawData = dev.data
        if (rawData instanceof Map) {
            rawData.each { key, value ->
                if (value != null) values[key.toString()] = value.toString()
            }
        }
    } catch (Exception ignored) { }
    /* Also try commonly used keys individually for wrappers exposing getDataValue(). */
    ['manufacturer','model','firmwareVersion','firmware','hardwareVersion','protocol','deviceType','deviceClass','application','endpointId'].each { key ->
        try {
            def value = dev.getDataValue(key)
            if (value != null && value.toString().trim() && !values.containsKey(key)) values[key] = value.toString()
        } catch (Exception ignored) { }
    }
    return values
}

private Map readCurrentStates(dev) {
    Map values = [:]
    /* Device Information Viewer pattern: iterate the currentStates snapshot. */
    try {
        dev.currentStates?.each { stateItem ->
            String attrName = safeString(stateItem.name)
            if (attrName) values[attrName] = stateItem.value
        }
    } catch (Exception ignored) { }
    return values
}

private Object readProperty(dev, String propertyName) {
    try { return dev."${propertyName}" } catch (Exception ignored) { return null }
}


private String safeDeviceLabel(dev) {
    return safeString(dev.label) ?: safeString(dev.name) ?: "device ${dev.id}"
}

private String safeString(Object value) {
    if (value == null) return null
    String s = value.toString().trim()
    return s ? s : null
}

private String formatTimestamp(Long millis) {
    TimeZone tz = location?.timeZone ?: TimeZone.getDefault()
    return new Date(millis).format("yyyy-MM-dd HH:mm:ss", tz)
}


/*
 * Consolidated Parent APIs retained for Console/NAS compatibility.
 */
public Map getModuleStatus(Map inventoryStatus = null) {
    inventoryStatus = inventoryStatus ?: getInventoryStatus()
    Map operationsStatus = getNasParentOperationsStatus()
    return [
        parent:[name:'Alexa Manager Advanced', version:version(), architecture:'Consolidated Parent'],
        'AMA Candidate Selection':[installed:true, module:'NAS-owned Hubitat inventory; Parent device-I/O adapter',
            deviceCount:inventoryStatus.deviceCount ?: 0, presentCount:inventoryStatus.presentCount ?: 0,
            unverifiedCount:inventoryStatus.unverifiedCount ?: 0, lastScan:inventoryStatus.lastScan,
            lastResult:inventoryStatus.lastResult],
        'AMA Candidate Preparation':[installed:true, module:'NAS-owned preparation and approval records',
            recordCount:(operationsStatus.managementRecordCount ?: 0)],
        'AMA Exposure Management':[installed:true, module:'NAS-owned exposure history; Parent execution adapter',
            eventCount:(operationsStatus.exposureEventCount ?: 0)],
        'AMA Monitoring & Analytics':[installed:true, module:'NAS/InfluxDB-owned monitoring and telemetry',
            eventCount:(operationsStatus.monitoringEventCount ?: 0)],
        amazonInventory:getAmazonInventoryStatus(),
        amaSkillEndpointRegistry:getAmaSkillEndpointRegistryStatus(),
        amazonReconciliation:[:]
    ]
}

public void childInventoryUpdated(Map inventoryStatus = [:]) {
    state.lastInventoryUpdate = now()
    state.lastInventoryStatus = inventoryStatus ?: [:]
    recordParentMonitoringEvent('inventory.updated', [status:state.lastInventoryStatus])
}

private Map getNasParentOperations() {
    if (!isAmaConfigured()) return [:]
    Map result = [:]
    try {
        httpGet([uri:getAmaBaseUrl(), path:'/api/v1/parent/operations', headers:getAmaApiHeaders(), timeout:10]) { resp ->
            if (resp?.status >= 200 && resp?.status < 300) {
                result = resp.data instanceof Map ? resp.data : (resp.data ? (parseJson(resp.data.toString()) ?: [:]) : [:])
            }
        }
    } catch (Exception e) { logWarn "Could not retrieve NAS-owned Parent operations: ${e.message}" }
    return result
}

private Map getNasParentOperationsStatus() {
    if (!isAmaConfigured()) return [:]
    Map result = [:]
    try {
        httpGet([uri:getAmaBaseUrl(), path:'/api/v1/parent/operations/status', headers:getAmaApiHeaders(), timeout:8]) { resp ->
            if (resp?.status >= 200 && resp?.status < 300) result = resp.data instanceof Map ? resp.data : (resp.data ? (parseJson(resp.data.toString()) ?: [:]) : [:])
        }
    } catch (Exception e) { logWarn "Could not retrieve NAS Parent operations status: ${e.message}" }
    return result
}

private Boolean postNasParentOperation(String path, Map body, String method = 'POST') {
    if (!isAmaConfigured()) return false
    Boolean accepted = false
    try {
        def params = [uri:getAmaBaseUrl(), path:path, headers:getAmaApiHeaders(), body:(body ?: [:]), timeout:10]
        if (method == 'PUT') httpPutJson(params) { resp -> accepted = resp?.status >= 200 && resp?.status < 300 }
        else httpPostJson(params) { resp -> accepted = resp?.status >= 200 && resp?.status < 300 }
    } catch (Exception e) { logWarn "Could not write NAS-owned Parent operation (${path}): ${e.message}" }
    return accepted
}

private void migrateLegacyParentStateToNas() {
    Map legacy = [:]
    if (state.deviceInventory instanceof Map && state.deviceInventory) {
        Map metadata = [:]
        state.deviceInventory.each { id, entry ->
            Map row = entry instanceof Map ? entry as Map : [:]
            // Preserve every non-scanner field, including future Console-owned
            // classifications/exclusions, rather than guessing a short whitelist.
            Set scannerFields = ['deviceId','hubitatName','hubitatLabel','roomName','driverType','driverNamespace','driverVersion',
                'isGroupDevice','groupDeviceDriver','deviceNetworkId','manufacturer','model','firmwareVersion','serialNumber',
                'softwareVersion','hardwareVersion','dataValues','capabilities','capabilityDetectionMethod','supportedAttributes',
                'supportedCommands','currentValues','groupMembershipStatus','groupMembershipEvidence','hubitatPlatformVersion',
                'detectedAt','presentInHubitat','verificationStatus','lastSeenInScan','lastVerifiedAt','lastDiscovered'] as Set
            Map managed = new LinkedHashMap(row.findAll { key, value -> !scannerFields.contains(key.toString()) })
            if (managed) metadata[id.toString()] = managed
        }
        if (metadata) legacy.candidateMetadata = metadata
    }
    if (state.managementRecords instanceof Map && state.managementRecords) legacy.managementRecords = state.managementRecords
    if (state.voiceTestLibrary instanceof List && state.voiceTestLibrary) legacy.voiceTests = state.voiceTestLibrary
    if (state.exposureEvents instanceof List && state.exposureEvents) legacy.exposureEvents = state.exposureEvents
    if (state.monitoringEvents instanceof List && state.monitoringEvents) legacy.monitoringEvents = state.monitoringEvents
    if (legacy) {
        Boolean migrated = false
        try {
            httpPostJson([uri:getAmaBaseUrl(), path:'/api/v1/parent/operations/import', headers:getAmaApiHeaders(), body:legacy, timeout:20]) { resp ->
                if (resp?.status >= 200 && resp?.status < 300) migrated = true
            }
        } catch (Exception e) { logWarn "Legacy Parent state migration to NAS did not complete: ${e.message}" }
        if (migrated) {
            ['deviceInventory','managementRecords','voiceTestLibrary','exposureEvents','monitoringEvents'].each { key -> state.remove(key) }
            logInfo 'Migrated legacy management, voice-test, exposure and monitoring records to NAS; removed the Hubitat copies.'
        } else logWarn 'Legacy Parent records remain intact because NAS migration was not confirmed.'
    }
    // These datasets are authoritative on the NAS (direct Hubitat/Amazon APIs).
    // Remove only the Parent's duplicate snapshots after the NAS is reachable.
    ['deviceInventory','amazonInventorySnapshot','amaSkillEndpointRegistry','hubEnvironment','amaDeviceSubscriptionDetails','lastAmazonInventoryDistribution'].each { key -> state.remove(key) }
}

public Map getManagementRecords() {
    Map operations = getNasParentOperations()
    return operations.managementRecords instanceof Map ? operations.managementRecords as Map : [:]
}

public Map getManagementRecord(String deviceId) {
    if (!deviceId) return [:]
    Map records = getManagementRecords()
    return records[deviceId.toString()] instanceof Map ? records[deviceId.toString()] as Map : [:]
}

public void saveManagementRecord(String deviceId, Map record = [:]) {
    if (!deviceId) return
    if (!postNasParentOperation('/api/v1/parent/operations/management/' + deviceId.toString(), record ?: [:], 'PUT')) {
        logWarn "Management record for Hubitat device ${deviceId} was not saved; NAS remains the required persistence owner."
    }
}

public void recordVoiceTest(Map testRecord = [:]) {
    if (!postNasParentOperation('/api/v1/parent/operations/voice-tests', testRecord ?: [:])) logWarn 'Voice test record was not persisted to NAS.'
}

public List getVoiceTestLibrary(Integer limit = 50) {
    Map operations = getNasParentOperations()
    List tests = operations.voiceTests instanceof List ? operations.voiceTests as List : []
    return tests.takeRight(Math.max(1, Math.min(200, limit ?: 50)))
}

public Map getExposureManagementStatus() {
    Map status = getNasParentOperationsStatus()
    return [installed:true, eventCount:(status.exposureEventCount ?: 0) as Integer, lastEventAt:status.lastExposureEventAt]
}

public void reportExposureEvent(String eventName, Map payload = [:]) {
    if (!postNasParentOperation('/api/v1/parent/operations/exposure-events', [name:(eventName ?: 'exposure.event'), payload:(payload ?: [:])])) {
        logWarn 'Exposure event was not persisted to NAS.'
    }
    recordParentMonitoringEvent(eventName ?: 'exposure.event', payload ?: [:])
}

public void reportChildEvent(String eventName, Map payload = [:]) {
    recordParentMonitoringEvent(eventName ?: 'parent.event', payload ?: [:])
}

private void recordParentMonitoringEvent(String eventName, Map payload = [:]) {
    // Durable event history and telemetry belong on NAS/InfluxDB. Keep only a
    // single compact diagnostic pointer in Hubitat state.
    state.lastMonitoringEvent = [name:(eventName ?: 'parent.event').toString(), at:now()]
    if (!postNasParentOperation('/api/v1/parent/operations/monitoring-events', [name:(eventName ?: 'parent.event'), payload:(payload ?: [:])])) {
        logWarn 'Monitoring event was not persisted to NAS.'
    }
}


private void logMessage(String level, String message) {
    String normalized = (level ?: 'info').toLowerCase()
    String settingKey = "log${normalized.capitalize()}Enable"
    Boolean defaultEnabled = normalized in ['info', 'warn', 'error']
    Boolean enabled = getSettingBool(settingKey, defaultEnabled)
    if (enabled) {
        log."${normalized}" "Alexa Manager Advanced: ${message}"
    }
}

private void logInfo(String message)  { logMessage('info', message) }
private void logDebug(String message) { logMessage('debug', message) }
private void logTrace(String message) { logMessage('trace', message) }
private void logWarn(String message)  { logMessage('warn', message) }
private void logError(String message) { logMessage('error', message) }

private Boolean getSettingBool(String key, Boolean defaultValue = false) {
    def value = settings[key]
    if (value == null) return defaultValue
    if (value instanceof Boolean) return value
    return value.toString().toBoolean()
}
