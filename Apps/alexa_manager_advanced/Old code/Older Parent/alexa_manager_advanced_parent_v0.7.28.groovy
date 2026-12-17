/**
 * Alexa Manager Advanced (AMA) - Parent Application
 * Hubitat Elevation C-7 | Namespace: jshimota
 * Version: 0.7.28
 *
 * Purpose:
 * Local-first parent application that coordinates the Alexa Manager Advanced
 * modules and provides their shared Hubitat-to-NAS service boundary.
 *
 * The Parent owns the Hubitat-side inventory and candidate/preparation inputs,
 * coordinates the four application modules, and provides the Hubitat-to-NAS
 * integration boundary. NAS owns canonical Amazon household inventory, AMA
 * managed endpoint records, and cross-domain relationship reconciliation.
 * Parent-held Amazon observations are compatibility snapshots only; they are
 * not authoritative identity or inventory records.
 *
 * Design boundaries:
 * - The AMA NAS owns Alexa capability semantics, directive translation, endpoint registry, and state orchestration.
 * - The Parent is the generic Hubitat device I/O adapter; it resolves only devices explicitly authorized by its own capability.* selector.
 * - Hubitat remains authoritative for physical device state and execution.
 * - Remaining child applications communicate through Parent-owned APIs; child-to-child
 *   communication is not used.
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
 * v0.7.28 - 2026/11/28 - Moves Candidate Selection inventory and authorization ownership into Parent.
 *   - Parent now owns the explicit capability.* device selector, inventory scan, metadata collection, and device-I/O authorization.
 *   - Migrates existing Candidate Selection inventory into Parent state before removing its normal runtime dependency.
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
 * v0.5.0 - 2026/11/09 - Initial parent/child architecture foundation.
 *   - Replaces the single-page v0.4.x integration layout with a parent application.
 *   - Adds Device Handling, Device Management, and Monitoring & Analytics branches.
 *   - Retains the existing AMA NAS URL/API key preference names for transition compatibility.
 *   - Adds parent delegation methods for child coordination and a shared logging policy.
 *   - Does not automatically expose, register, or remove any device from Amazon.
 **/

String version() { return '0.7.28' }
String timeStamp() { return '2026/11/28' }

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
    path('/console/registry/refresh') { action: [POST: 'consoleRegistryRefreshHandler'] }
}

def mainPage() {
    updateAppLabel()
    dynamicPage(name: 'mainPage', title: '', install: true, uninstall: true) {
        section() {
            paragraph "<div style='background-color:#1A252F;color:#FFFFFF;padding:12px;border-radius:6px;text-align:center;margin-bottom:10px;'>" +
                      "<h2 style='color:#FFFFFF;margin:0;font-size:22px;font-weight:600;'>Alexa Manager Advanced</h2>" +
                      "<span style='font-size:12px;opacity:0.85;'>Hubitat Parent Application v${version()} (${timeStamp()})</span></div>"
            paragraph "Hubitat remains authoritative for device state and commands. The Parent provides the shared NAS connection and coordinates the AMA application modules."
            paragraph "<div style='margin:12px 0 16px;'><a href='http://myama' target='_blank' rel='noopener' style='display:inline-block !important;background:#218838 !important;border:1px solid #1e7e34;border-radius:7px;padding:11px 18px;text-decoration:none !important;font-weight:700 !important;color:#ffffff !important;-webkit-text-fill-color:#ffffff;box-shadow:0 2px 5px rgba(0,0,0,0.18);'><span style='color:#ffffff !important;-webkit-text-fill-color:#ffffff;font-weight:700 !important;'>Open AMA Control Center &#8599;</span></a></div>"
        }

        section('AMA NAS SERVICE') {
            input name: 'amaUrl', type: 'text', title: 'AMA NAS Base URL', description: 'Local URL for the AMA service, for example http://192.168.1.23:4100', required: true, submitOnChange: true
            input name: 'amaApiKey', type: 'password', title: 'AMA API Key', required: true
            paragraph "<div style='font-size:12px;color:#666;'>The Parent owns the Hubitat-to-NAS connection settings. Child applications request service operations through the Parent.</div>"

            String nasStatus = state.nasStatus?.toString() ?: 'Not tested'
            String nasColor = nasStatus == 'Connected' ? '#218838' : (nasStatus == 'Testing' ? '#B9770E' : '#B03A2E')
            paragraph "<b>NAS service:</b> <span style='color:${nasColor};font-weight:600;'>${nasStatus}</span>" +
                      (state.nasVersion ? " &nbsp; <b>Version:</b> ${state.nasVersion}" : '')
            if (state.nasLastTestAt) paragraph "<b>Last connection test:</b> ${formatLocalDateTime(state.nasLastTestAt)}"
            if (state.nasLastError) paragraph "<div style='color:#B03A2E;'><b>Connection error:</b> ${state.nasLastError}</div>"
            input name: 'btnTestNasService', type: 'button', title: state.nasStatus == 'Testing' ? 'Testing NAS Service…' : 'Test NAS Connection'

            paragraph "<hr style='border:0;border-top:1px solid #E0E0E0;margin:10px 0;'/>"
            Map amazonStatus = getAmazonInventoryStatus()
            Map amazonCounts = amazonStatus.counts instanceof Map ? amazonStatus.counts : [:]
            int totalEndpoints = (amazonStatus.endpointCount ?: 0) as Integer
            int amaEndpoints = (amazonCounts.AMA ?: 0) as Integer
            int legacyEndpoints = (amazonCounts.LEGACY_HUBITAT ?: 0) as Integer
            int otherAmazonEndpoints = totalEndpoints - amaEndpoints - legacyEndpoints
            if (otherAmazonEndpoints < 0) otherAmazonEndpoints = 0
            String inventoryState = amazonStatus.fresh == true ? 'CURRENT' : (amazonStatus.available == true ? 'STALE' : 'NOT CHECKED')
            paragraph "<b>Amazon Endpoint Inventory:</b> ${totalEndpoints} endpoints &nbsp; <b>${inventoryState}</b>"
            paragraph "<b>AMA:</b> ${amaEndpoints} &nbsp; | &nbsp; <b>Legacy Hubitat:</b> ${legacyEndpoints} &nbsp; | &nbsp; <b>Other:</b> ${otherAmazonEndpoints}"
            if (amazonStatus.retrievedAt) paragraph "<b>Last successful refresh:</b> ${formatLocalDateTime(amazonStatus.retrievedAt)}"
            if (state.amazonInventoryRefreshPending == true) {
                paragraph "<div style='background:#FFF3CD;color:#856404;padding:10px;border-radius:4px;font-weight:600;'>Refresh in progress. Please wait…</div>"
            } else if (state.amazonInventoryLastResult?.toString()?.startsWith('SUCCESS:')) {
                paragraph "<div style='background:#D4EDDA;color:#155724;padding:10px;border-radius:4px;font-weight:600;'>${state.amazonInventoryLastResult.toString().substring(8)}</div>"
                if (state.amazonInventoryLastCompletedAt) paragraph "<b>Completed:</b> ${formatLocalDateTime(state.amazonInventoryLastCompletedAt)}"
            } else if (state.amazonInventoryLastResult?.toString()?.startsWith('ERROR:')) {
                paragraph "<div style='background:#F8D7DA;color:#721C24;padding:10px;border-radius:4px;font-weight:600;'>${state.amazonInventoryLastResult.toString().substring(6)}</div>"
                if (state.amazonInventoryLastCompletedAt) paragraph "<b>Failed:</b> ${formatLocalDateTime(state.amazonInventoryLastCompletedAt)}"
            }
            if (amazonStatus.lastError && state.amazonInventoryRefreshPending != true) paragraph "<div style='color:#B03A2E;'><b>Inventory detail:</b> ${amazonStatus.lastError}</div>"
            input name: 'btnRefreshAmazonInventory', type: 'button', title: state.amazonInventoryRefreshPending == true ? 'Amazon Inventory Refresh Running…' : 'Refresh Amazon Endpoint Inventory'

            paragraph "<hr style='border:0;border-top:1px solid #E0E0E0;margin:12px 0;'/>"
            paragraph "<b>DATA SYNCHRONIZATION</b><br/><span style='font-size:12px;color:#666;'>Manually request fresh source data. The NAS performs the retrieval and retains the resulting cache.</span>"
            ['hubitat':'Hubitat Inventory', 'groups':'Alexa Groups'].each { key, label ->
                String suffix = key.capitalize()
                String result = state["sync${suffix}Result"]?.toString() ?: 'Not requested this session'
                boolean pending = state["sync${suffix}Pending"] == true
                paragraph "<b>${label}:</b> ${result}"
                input name: "btnRefresh${suffix}", type: 'button', title: pending ? "${label} Refresh Running…" : "Refresh ${label}"
            }
            input name: 'btnRefreshAllData', type: 'button', title: state.syncAllPending == true ? 'Refresh All Running…' : 'Refresh All Data Sources'
        }

        section('HUBITAT DEVICE INVENTORY') {
            paragraph 'The Parent owns the Hubitat inventory scan and the explicit device authorization list used by NAS commands and state subscriptions. Select the devices whose capabilities AMA may inspect and operate.'
            input name: 'devicesToScan', type: 'capability.*', title: 'Hubitat Devices Authorized for AMA', multiple: true, required: false, submitOnChange: true
            input name: 'includeVirtualDevices', type: 'bool', title: 'Include Virtual Devices in Inventory', defaultValue: true, submitOnChange: true
            Map localInventoryStatus = getInventoryStatus()
            paragraph "<b>Inventory records:</b> ${localInventoryStatus.deviceCount ?: 0} &nbsp; <b>Verified present:</b> ${localInventoryStatus.presentCount ?: 0} &nbsp; <b>Last scan:</b> ${localInventoryStatus.lastScan ?: 'Never'}"
            if (localInventoryStatus.lastResult) paragraph "<b>Last scan result:</b> ${localInventoryStatus.lastResult}"
            input name: 'btnScanHubitatInventory', type: 'button', title: 'Scan Authorized Hubitat Devices'
        }

        section('ALEXA DISCOVERY TEST') {
            paragraph "Select the existing Office Left Echo device. This test runs locally through its existing device commands; it does not modify Echos Speak or call the NAS discovery API."
            input name: 'officeLeftEcho', type: 'capability.speechSynthesis', title: 'Select Echo Device', required: false, multiple: false, submitOnChange: true
            paragraph "<b>Expected device serial:</b> G6G22N063482007T"
            if (settings.officeLeftEcho) {
                String selectedSerial = settings.officeLeftEcho.deviceNetworkId?.toString() ?: 'Unavailable'
                String serialColor = selectedSerial == 'G6G22N063482007T' ? '#218838' : '#B03A2E'
                paragraph "<b>Selected device:</b> ${settings.officeLeftEcho.displayName} &nbsp; <b>Serial:</b> <span style='color:${serialColor};font-weight:600;'>${selectedSerial}</span>"
            } else {
                paragraph "<b>Selected device:</b> Not selected"
            }
            if (state.officeLeftDiscoveryRunning == true) {
                paragraph "<div style='background:#FFF3CD;color:#856404;padding:10px;border-radius:4px;font-weight:600;'>${state.officeLeftDiscoveryStatus ?: 'Discovery test running'} </div>"
            } else if (state.officeLeftDiscoveryStatus) {
                paragraph "<b>Last test:</b> ${state.officeLeftDiscoveryStatus}"
            }
            input name: 'btnOfficeLeftDiscover', type: 'button', title: state.officeLeftDiscoveryRunning == true ? 'Office Left Discovery Test Running…' : 'Run Office Left Discovery Test'
            paragraph "<div style='font-size:12px;color:#666;'>Sequence: mute → 3-second delay → voice command &quot;discover&quot; → 55-second delay → unmute/restore saved volume.</div>"
        }

        section('APPLICATION MODULES', hideable: true, hidden: true) {
            paragraph "<div style='color:#555;font-size:12px;margin-bottom:8px;'>Application modules are shown here for installation and migration maintenance.</div>"
            app(name: 'amaDeviceManagement', appName: 'AMA Candidate Preparation', namespace: 'jshimota', title: '<b>2. Candidate Preparation</b>', multiple: false)
            app(name: 'amaExposureManagement', appName: 'AMA Exposure Management', namespace: 'jshimota', title: '<b>3. Exposure Management</b>', multiple: false)
            app(name: 'amaMonitoringAnalytics', appName: 'AMA Monitoring & Analytics', namespace: 'jshimota', title: '<b>4. Monitoring & Analytics</b>', multiple: false)
        }

        section('<b>App Preferences & Logging Options</b>', hideable: true, hidden: true) {
            input name: 'showVersionInLabel', type: 'bool', title: 'Show Version in App Label?', defaultValue: true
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
    logInfo "Installing Alexa Manager Advanced v${version()} (${timeStamp()})..."
    state.lastSettingsSnapshot = captureSettingsSnapshot()
    initialize(true)
}

void updated() {
    boolean codeVersionChanged = state.appVersion?.toString() != version()
    checkAndLogVersionDemarcation()
    logInfo 'Updating Alexa Manager Advanced parent application.'
    migrateCandidateSelectionInventoryOnce()
    String currentSnapshot = captureSettingsSnapshot()
    boolean settingsChanged = state.lastSettingsSnapshot == null || state.lastSettingsSnapshot != currentSnapshot
    if (settingsChanged || codeVersionChanged) {
        logInfo 'Settings or code version modification detected. Re-establishing Parent connections and callbacks.'
        state.lastSettingsSnapshot = currentSnapshot
        unsubscribe()
        unschedule()
        initialize(false)
    } else {
        logDebug 'Parent app closed without setting or version changes; initialization skipped.'
    }
    updateAppLabel()
}

void appButtonHandler(String buttonName) {
    if (buttonName == 'btnScanHubitatInventory') {
        requestDeviceInventoryScan('Manual Parent scan')
    } else if (buttonName == 'btnTestNasService') {
        testAmaNasService()
    } else if (buttonName == 'btnRefreshAmazonInventory') {
        state.amazonInventoryLastResult = null
        requestAmazonInventoryRefresh('Manual Parent refresh')
    } else if (buttonName == 'btnRefreshHubitat') {
        requestDataDomainRefresh('hubitat', '/api/v1/hubitat/inventory/refresh')
    } else if (buttonName == 'btnRefreshAmazon') {
        requestAmazonInventoryRefresh('Manual Parent synchronization')
    } else if (buttonName == 'btnRefreshGroups') {
        requestDataDomainRefresh('groups', '/api/v1/amazon/groups/refresh')
    } else if (buttonName == 'btnRefreshAllData') {
        requestAmazonInventoryRefresh('Manual Refresh All')
        requestDataDomainRefresh('hubitat', '/api/v1/hubitat/inventory/refresh')
        requestDataDomainRefresh('groups', '/api/v1/amazon/groups/refresh')
        state.syncAllRequestedAt = now()
        state.syncAllPending = true
    } else if (buttonName == 'btnOfficeLeftDiscover') {
        startOfficeLeftDiscoveryTest()
    }
}

/** Run the disposable Office Left discovery test through the selected Echo child device. */
private void startOfficeLeftDiscoveryTest() {
    if (state.officeLeftDiscoveryRunning == true) {
        logWarn 'Office Left discovery test is already running; duplicate request ignored.'
        return
    }
    def echo = settings.officeLeftEcho
    if (!echo) {
        state.officeLeftDiscoveryStatus = 'Not started: select the Office Left Echo device first.'
        logWarn state.officeLeftDiscoveryStatus
        return
    }
    String serial = echo.deviceNetworkId?.toString()
    if (serial != 'G6G22N063482007T') {
        state.officeLeftDiscoveryStatus = "Not started: selected device serial '${serial ?: 'unknown'}' does not match Office Left (G6G22N063482007T)."
        logWarn state.officeLeftDiscoveryStatus
        return
    }
    try {
        state.officeLeftDiscoveryRunning = true
        state.officeLeftDiscoveryStartedAt = now()
        state.officeLeftDiscoveryStatus = 'Muting Office Left; discovery command scheduled in 3 seconds.'
        echo.mute()
        runIn(3, 'runOfficeLeftDiscoveryCommand')
        logInfo 'Office Left discovery test started: mute issued; discover scheduled after 3 seconds.'
    } catch (Exception e) {
        state.officeLeftDiscoveryRunning = false
        state.officeLeftDiscoveryStatus = "Failed while muting Office Left: ${e.message}"
        logError state.officeLeftDiscoveryStatus
    }
}

void runOfficeLeftDiscoveryCommand() {
    def echo = settings.officeLeftEcho
    if (!echo || echo.deviceNetworkId?.toString() != 'G6G22N063482007T') {
        state.officeLeftDiscoveryStatus = 'Device selection changed or no longer matches Office Left; attempting restore is not possible.'
        state.officeLeftDiscoveryRunning = false
        logError state.officeLeftDiscoveryStatus
        return
    }
    try {
        echo.voiceCmdAsText('discover')
        state.officeLeftDiscoveryStatus = 'Discover command issued; restoring volume in 55 seconds.'
        logInfo 'Office Left discover voice command issued; unmute scheduled in 55 seconds.'
    } catch (Exception e) {
        state.officeLeftDiscoveryStatus = "Discover command failed: ${e.message}; volume restore remains scheduled."
        logError state.officeLeftDiscoveryStatus
    } finally {
        runIn(55, 'restoreOfficeLeftAfterDiscovery')
    }
}

void restoreOfficeLeftAfterDiscovery() {
    def echo = settings.officeLeftEcho
    try {
        if (!echo || echo.deviceNetworkId?.toString() != 'G6G22N063482007T') {
            state.officeLeftDiscoveryStatus = 'Test ended, but Office Left selection no longer matches; volume was not restored.'
            logError state.officeLeftDiscoveryStatus
            return
        }
        echo.unmute()
        state.officeLeftDiscoveryStatus = 'Test sequence complete; unmute/volume restore command issued.'
        logInfo 'Office Left discovery test sequence complete; unmute/restore command issued.'
    } catch (Exception e) {
        state.officeLeftDiscoveryStatus = "Test ended, but unmute/volume restore failed: ${e.message}"
        logError state.officeLeftDiscoveryStatus
    } finally {
        state.officeLeftDiscoveryRunning = false
        state.officeLeftDiscoveryCompletedAt = now()
    }
}

void uninstalled() {
    logInfo 'Uninstalling Alexa Manager Advanced parent application.'
    unsubscribe()
    unschedule()
}

private void initialize(Boolean isInstall = false) {
    checkAndLogVersionDemarcation()
    updateAppLabel()
    state.installationVersion = version()
    state.initializedAt = now()
    state.moduleCommunicationModel = 'PARENT_HUB_AND_SPOKE'
    ensureLegacyCommandEndpoint()
    registerConsoleEndpointWithNas()
    if (isAmaConfigured()) testAmaNasService()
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
    logInfo "Parent initialized. Child applications: ${getChildApps()?.size() ?: 0}. NAS-managed Hubitat subscriptions will refresh from the endpoint registry."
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

private String captureSettingsSnapshot() {
    Map snapshot = [:]
    List keys = settings.keySet().collect { it.toString() }.findAll { key -> !(key == 'label' || key.startsWith('btn')) }.sort()
    keys.each { key -> snapshot[key] = settings[key]?.toString() }
    return java.security.MessageDigest.getInstance('MD5').digest(groovy.json.JsonOutput.toJson(snapshot).bytes).encodeHex().toString()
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

/** Resolve only a device explicitly authorized by the Parent selector. */
private Object getAuthorizedHubitatDevice(String deviceId) {
    String id = deviceId?.toString()?.trim()
    if (!id) return null
    Collection authorized = settings.devicesToScan instanceof Collection ? settings.devicesToScan : []
    return authorized.find { candidate ->
        try { candidate != null && candidate.id?.toString() == id }
        catch (Exception ignored) { false }
    }
}

private List normalizeEndpointCapabilities(Map endpoint) {
    List raw = endpoint.capabilities instanceof Collection ? endpoint.capabilities.collect { it.toString() } : []
    if (!raw) raw = ['switch'] // v0.8.7 Switch endpoint compatibility
    Map aliases = [contact:'contactSensor', motion:'motionSensor', temperature:'temperatureSensor', humidity:'humiditySensor']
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
    unsubscribe()
    Map subscriptions = [:]
    int subscribedCount = 0
    (endpointRecords ?: []).each { row ->
        Map endpoint = row instanceof Map ? row as Map : [:]
        if (endpoint.enabled == false || endpoint.backend?.toString() != 'hubitat') return
        String deviceId = endpoint.hubitatDeviceId?.toString()
        String endpointId = endpoint.endpointId?.toString()
        if (!deviceId || !endpointId) return
        def dev = getAuthorizedHubitatDevice(deviceId)
        if (!dev) {
            logWarn "NAS endpoint ${endpointId} references Hubitat device ${deviceId}, but the Parent authorization selector does not include that device. No command or state subscription was created."
            return
        }
        List capabilities = normalizeEndpointCapabilities(endpoint)
        List attributes = []
        if (capabilities.contains('switch')) attributes << 'switch'
        if (capabilities.contains('contactSensor')) attributes << 'contact'
        if (capabilities.contains('motionSensor')) attributes << 'motion'
        if (capabilities.contains('temperatureSensor')) attributes << 'temperature'
        if (capabilities.contains('humiditySensor')) attributes << 'humidity'
        // Contact Sensor health is optional at the Hubitat driver level. When the
        // driver declares healthStatus, forward it for Alexa.EndpointHealth.
        if (capabilities.contains('contactSensor') && amaDeviceSupportsAttribute(dev, 'healthStatus')) attributes << 'healthStatus'
        attributes.unique().each { attributeName ->
            subscribe(dev, attributeName, amaDeviceEventHandler)
            subscribedCount++
            syncCurrentAmaAttribute(dev, endpoint, attributeName)
        }
        subscriptions[deviceId] = [endpointId:endpointId, hubitatDeviceId:deviceId,
            friendlyName:(endpoint.friendlyName ?: dev.displayName ?: dev.name ?: "Device ${deviceId}").toString(),
            capabilities:capabilities, attributes:attributes.unique()]
    }
    state.amaDeviceEndpointsByHubitatId = subscriptions
    state.amaDeviceSubscriptionRefreshedAt = now()
    state.amaDeviceSubscriptionCount = subscribedCount
    logInfo "Refreshed NAS-managed Hubitat subscriptions: ${subscriptions.size()} endpoint(s), ${subscribedCount} attribute subscription(s)."
}

/** Hubitat event adapter: normalize only Hubitat-native values. Alexa semantics
 * remain in the NAS capability adapters.
 */
private Map normalizeHubitatAttributeState(def dev, String attributeName, Object rawValue, Object rawUnit = null) {
    String value = rawValue?.toString()?.trim()?.toLowerCase()
    if (attributeName == 'switch' && value in ['on', 'off']) return [powerState:value.toUpperCase()]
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
    Map body = new LinkedHashMap(normalized)
    body._event = [
        source:eventSource ?: 'hubitat_device_event',
        timeOfSample:formatAmaEventTimestamp(sampledAt),
        cause:(eventCause ?: (normalized.contactSensor ? 'PHYSICAL_INTERACTION' : 'PERIODIC_POLL'))
    ]
    try {
        httpPutJson([uri:getAmaBaseUrl(), path:"/api/v1/devices/${endpointId}/state",
            headers:getAmaApiHeaders(), body:body, timeout:20]) { resp ->
            if (resp?.status >= 200 && resp?.status < 300) { state.lastSync = now(); state.remove('lastError') }
            else { state.lastError = "NAS state sync HTTP ${resp?.status ?: 'unknown'} for ${endpointId}"; logWarn state.lastError }
        }
    } catch (Exception e) {
        state.lastError = "NAS state sync failed for ${endpointId}: ${e.message}"
        logWarn state.lastError
    }
}

void amaDeviceEventHandler(evt) {
    Map registry = state.amaDeviceEndpointsByHubitatId instanceof Map ? state.amaDeviceEndpointsByHubitatId as Map : [:]
    Map endpoint = registry[evt?.deviceId?.toString()] instanceof Map ? registry[evt.deviceId.toString()] as Map : [:]
    if (!endpoint) return
    String attributeName = evt?.name?.toString()
    Map capabilities = [switch:'switch', contact:'contactSensor', motion:'motionSensor', temperature:'temperatureSensor', humidity:'humiditySensor', healthStatus:'contactSensor']
    String capability = capabilities[attributeName]
    if (!capability || !(endpoint.capabilities instanceof Collection) || !endpoint.capabilities.contains(capability)) return
    def dev = getAuthorizedHubitatDevice(evt.deviceId?.toString())
    Map normalized = normalizeHubitatAttributeState(dev, attributeName, evt.value, evt.unit)
    if (!normalized) return
    Map telemetry = [hubitatDeviceId:endpoint.hubitatDeviceId, endpointId:endpoint.endpointId,
        deviceName:endpoint.friendlyName, capability:capability, attribute:attributeName,
        value:evt.value?.toString(), eventSource:'hubitat_device_event'] + normalized
    try { reportChildEvent('device.state.updated', telemetry) }
    catch (Exception e) { logWarn "Could not forward ${capability} event to Monitoring & Analytics for ${endpoint.endpointId}: ${e.message}" }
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
    if (!isAmaConfigured() || !state.accessToken) return
    // Use the LAN DNS name so the NAS/Docker host does not depend on Hubitat's current IP.
    String base = getFullLocalApiServerUrl().replaceFirst(/https?:\/\/[^\/]+/, 'http://hubitat.e-wiz.world')
    Map registration = [
        snapshotUrl: "${base}/console/snapshot?access_token=${state.accessToken}",
        scanUrl: "${base}/console/scan?access_token=${state.accessToken}",
        commandUrl: "${base}/command?access_token=${state.accessToken}",
        registryRefreshUrl: "${base}/console/registry/refresh?access_token=${state.accessToken}",
        registeredAt: new Date().format("yyyy-MM-dd'T'HH:mm:ss.SSSXXX", location?.timeZone ?: TimeZone.getDefault()),
        parentVersion: version()
    ]
    try {
        httpPostJson([uri:getAmaBaseUrl(), path:'/api/v1/console/parent/register',
                      headers:getAmaApiHeaders(), body:registration, timeout:8]) { resp ->
            if (resp?.status >= 200 && resp?.status < 300) {
                state.consoleRegistrationAt = now()
                state.remove('consoleRegistrationError')
                logInfo 'Registered Hubitat Parent Console endpoints with AMA NAS.'
            } else {
                state.consoleRegistrationError = "Console registration HTTP ${resp?.status ?: 'unknown'}"
                logWarn state.consoleRegistrationError
            }
        }
    } catch (Exception e) {
        state.consoleRegistrationError = "Console registration failed: ${e.message}"
        logWarn state.consoleRegistrationError
    }
}

def consoleSnapshotHandler() {
    Map inventoryStatus = getInventoryStatus()
    Map snapshot = [
        generatedAt: new Date().format("yyyy-MM-dd'T'HH:mm:ss.SSSXXX", location?.timeZone ?: TimeZone.getDefault()),
        inventoryOwnership: [hubitat:'HUBITAT_PARENT', amazonHousehold:'AMA_NAS', amaManaged:'AMA_NAS', relationships:'AMA_NAS'],
        parent: [name:'Alexa Manager Advanced', version:version(), initializedAt:state.initializedAt,
                 lastError:state.lastError, nasStatus:state.nasStatus],
        inventoryStatus: inventoryStatus,
        deviceInventory: getDeviceInventory(),
        authorizedHubitatDeviceIds: getAuthorizedHubitatDeviceIds(),
        moduleStatus: getModuleStatus(),
        managementRecords: getManagementRecords(),
        voiceTestLibrary: getVoiceTestLibrary(50),
        exposureStatus: getExposureManagementStatus(),
        amazonInventoryStatus: getAmazonInventoryStatus(),
        amazonInventory: getAmazonInventorySnapshot(),
        amaSkillEndpointRegistryStatus: getAmaSkillEndpointRegistryStatus(),
        amaSkillEndpointRegistry: getAmaSkillEndpointRegistrySnapshot(),
        amazonReconciliation: buildAmazonReconciliationSummary()
    ]
    render contentType:'application/json', data: groovy.json.JsonOutput.toJson(snapshot)
}

def consoleScanHandler() {
    requestDeviceInventoryScan('AMA Console request')
    render status:202, contentType:'application/json', data: groovy.json.JsonOutput.toJson([accepted:true, requestedAt:new Date().format("yyyy-MM-dd'T'HH:mm:ss.SSSXXX", location?.timeZone ?: TimeZone.getDefault())])
}

def consoleRegistryRefreshHandler() {
    requestAmaSkillEndpointRegistryRefresh('NAS endpoint registry changed')
    render status:202, contentType:'application/json', data:groovy.json.JsonOutput.toJson([accepted:true, requestedAt:new Date().format("yyyy-MM-dd'T'HH:mm:ss.SSSXXX", location?.timeZone ?: TimeZone.getDefault())])
}

def commandHandler() {
    Map body = request.JSON instanceof Map ? request.JSON as Map : [:]
    String deviceId = body.hubitatDeviceId?.toString()
    String endpointId = body.endpointId?.toString()
    String capability = body.capability?.toString() ?: 'switch'
    String command = body.command?.toString()?.toUpperCase()
    def dev = getAuthorizedHubitatDevice(deviceId)
    if (!dev || endpointId != endpointIdFor(dev)) {
        render status:404, contentType:'application/json', data:'{"error":"unknown_or_unauthorized_device"}'
        return
    }
    // Parent command handling is deliberately generic in shape, while this
    // iteration implements only the existing Switch command adapter. Passive
    // sensor capabilities accept state events, never commands.
    if (capability != 'switch') {
        render status:400, contentType:'application/json', data:'{"error":"unsupported_capability_command"}'
        return
    }
    if (!(command in ['ON','OFF'])) {
        render status:400, contentType:'application/json', data:'{"error":"unsupported_command"}'
        return
    }
    try {
        if (command == 'ON') dev.on() else dev.off()
        render status:202, contentType:'application/json', data:groovy.json.JsonOutput.toJson([accepted:true, endpointId:endpointId, hubitatDeviceId:deviceId, capability:capability, command:command])
    } catch (Exception e) {
        logWarn "Hubitat ${capability} command failed for ${dev.displayName}: ${e.message}"
        render status:500, contentType:'application/json', data:'{"error":"command_failed"}'
    }
}

private void updateAppLabel() {
    Boolean showVersion = getSettingBool('showVersionInLabel', true)
    String expected = 'Alexa Manager Advanced' + (showVersion ? " v${version()}" : '')
    if (app.label != expected) app.updateLabel(expected)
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
                        logInfo "AMA NAS connection and API key verified${state.nasVersion ? ' (v' + state.nasVersion + ')' : ''}."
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
        def monitoring = getAmaChild('AMA Monitoring & Analytics')
        if (monitoring) monitoring.recordNasMonitoringError(detail)
        logWarn detail
        return false
    }
    try {
        httpGet([uri: getAmaBaseUrl(), path: '/api/v1/monitoring/status',
                 headers: getAmaApiHeaders(), timeout: 8]) { resp ->
            def monitoring = getAmaChild('AMA Monitoring & Analytics')
            if (resp.status >= 200 && resp.status < 300) {
                Map body = resp.data instanceof Map ? resp.data : (resp.data ? (parseJson(resp.data.toString()) ?: [:]) : [:])
                state.remove('lastMonitoringStatusError')
                if (monitoring) monitoring.updateNasMonitoringStatus(body)
                logDebug 'Retrieved AMA NAS monitoring status.'
            } else {
                String detail = "AMA NAS monitoring status returned HTTP ${resp.status}."
                state.lastMonitoringStatusError = detail
                if (monitoring) monitoring.recordNasMonitoringError(detail)
                logWarn detail
            }
        }
        return true
    } catch (Exception e) {
        String detail = "AMA NAS monitoring request failed: ${e.message}"
        state.lastMonitoringStatusError = detail
        def monitoring = getAmaChild('AMA Monitoring & Analytics')
        if (monitoring) monitoring.recordNasMonitoringError(detail)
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
        state.amazonInventoryRefreshPending = false
        state.amazonInventoryLastCompletedAt = now()
        state.amazonInventoryLastResult = 'ERROR:Amazon inventory refresh unavailable: Parent NAS connection is not configured.'
        state.amazonInventoryLastError = 'Amazon inventory refresh unavailable: Parent NAS connection is not configured.'
        logError state.amazonInventoryLastError
        return false
    }
    if (state.amazonInventoryRefreshPending == true && state.amazonInventoryRefreshStartedAt &&
        (now() - (state.amazonInventoryRefreshStartedAt as Long)) < 300000L) {
        logDebug 'Amazon inventory refresh already in progress; duplicate request suppressed.'
        return true
    }

    state.amazonInventoryRefreshPending = true
    state.amazonInventoryLastResult = null
    state.amazonInventoryRefreshStartedAt = now()
    state.amazonInventoryRefreshReason = reason ?: 'Parent request'
    try {
        httpPostJson([uri:getAmaBaseUrl(), path:'/api/v1/amazon/inventory/refresh',
                      headers:getAmaApiHeaders(), body:[:], timeout:30]) { resp ->
            state.amazonInventoryRefreshPending = false
            if (resp?.status >= 200 && resp?.status < 300) {
                Map body = resp.data instanceof Map ? resp.data :
                    (resp.data ? (parseJson(resp.data.toString()) ?: [:]) : [:])
                if (!(body.devices instanceof Collection)) {
                    state.amazonInventoryLastError = 'Amazon inventory response did not contain a devices collection; previous snapshot retained.'
                    state.amazonInventoryLastCompletedAt = now()
                    state.amazonInventoryLastResult = 'ERROR:' + state.amazonInventoryLastError
                    logError state.amazonInventoryLastError
                    notifyAmazonInventoryFailure(state.amazonInventoryLastError.toString())
                    return
                }
                Map snapshot = normalizeAmazonInventory(body)
                if ((body.count != null) && (body.count as Integer) != (snapshot.endpointCount as Integer)) {
                    state.amazonInventoryLastError = "Amazon inventory count mismatch (response ${body.count}, normalized ${snapshot.endpointCount}); previous snapshot retained."
                    state.amazonInventoryLastCompletedAt = now()
                    state.amazonInventoryLastResult = 'ERROR:' + state.amazonInventoryLastError
                    logError state.amazonInventoryLastError
                    notifyAmazonInventoryFailure(state.amazonInventoryLastError.toString())
                    return
                }
                state.amazonInventorySnapshot = snapshot
                state.amazonInventoryRetrievedAt = snapshot.retrievedAt
                state.amazonInventoryLastError = null
                state.amazonInventoryLastReason = state.amazonInventoryRefreshReason
                state.amazonInventoryLastCompletedAt = now()
                state.amazonInventoryLastResult = "SUCCESS:Amazon inventory refreshed successfully — ${snapshot.endpointCount} endpoints (${snapshot.counts.AMA ?: 0} AMA, ${snapshot.counts.LEGACY_HUBITAT ?: 0} Legacy Hubitat)."
                /* Set success time before status is calculated so the new snapshot is CURRENT. */
                state.amazonInventoryLastSuccessAt = now() as Long
                Map status = getAmazonInventoryStatus()
                Map reconciliation = buildAmazonReconciliationSummary()
                distributeAmazonInventoryUpdate(status, reconciliation)
                requestAmaSkillEndpointRegistryRefresh('After Amazon inventory refresh')
                logInfo "Amazon inventory refreshed: ${snapshot.endpointCount} endpoints; ${snapshot.counts.AMA ?: 0} AMA, ${snapshot.counts.LEGACY_HUBITAT ?: 0} legacy Hubitat."
            } else {
                state.amazonInventoryLastError = "Amazon inventory refresh returned HTTP ${resp?.status ?: 'unknown'}; previous snapshot retained."
                state.amazonInventoryLastCompletedAt = now()
                state.amazonInventoryLastResult = 'ERROR:' + state.amazonInventoryLastError
                logError state.amazonInventoryLastError
                notifyAmazonInventoryFailure(state.amazonInventoryLastError.toString())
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
        state.amazonInventoryLastError = "Amazon inventory refresh failed: ${e.message}"
        state.amazonInventoryLastResult = 'ERROR:' + state.amazonInventoryLastError
        logError state.amazonInventoryLastError
        notifyAmazonInventoryFailure(state.amazonInventoryLastError.toString())
        return false
    }
}

/** Read the NAS Smart Home skill's own discovery observations. These are
 * evidence that Alexa invoked AMA discovery and received the endpoint list;
 * they do not replace the independent Alexa household inventory check.
 */
public Boolean requestAmaSkillEndpointRegistryRefresh(String reason = 'Parent request') {
    if (!isAmaConfigured()) return false
    try {
        httpGet([uri:getAmaBaseUrl(), path:'/api/v1/devices', headers:getAmaApiHeaders(), timeout:12]) { resp ->
            if (resp?.status >= 200 && resp?.status < 300) {
                Map body = resp.data instanceof Map ? resp.data : (resp.data ? (parseJson(resp.data.toString()) ?: [:]) : [:])
                if (!(body.devices instanceof Collection)) {
                    state.amaSkillRegistryLastError = 'NAS AMA endpoint registry response did not contain a devices collection; previous snapshot retained.'
                    logWarn state.amaSkillRegistryLastError
                    return
                }
                Map byDevice = [:]
                (body.devices as Collection).each { item ->
                    Map endpoint = item instanceof Map ? item as Map : [:]
                    String id = endpoint.hubitatDeviceId?.toString()
                    if (id) byDevice[id] = [endpointId:endpoint.endpointId?.toString(), friendlyName:endpoint.friendlyName?.toString(),
                        enabled:endpoint.enabled == true, lastAlexaDiscoveryAt:endpoint.lastAlexaDiscoveryAt?.toString(),
                        discoveryResponseCount:(endpoint.alexaDiscoveryResponseCount ?: 0) as Integer]
                }
                state.amaSkillEndpointRegistry = [retrievedAt:new Date().format("yyyy-MM-dd'T'HH:mm:ss.SSSXXX", location?.timeZone ?: TimeZone.getDefault()),
                    endpointCount:(body.devices as Collection).size(), byDevice:byDevice]
                state.amaSkillRegistryLastSuccessAt = now() as Long
                state.amaSkillRegistryLastReason = reason ?: 'Parent request'
                state.remove('amaSkillRegistryLastError')
                refreshAmaDeviceSubscriptionsFromRecords(body.devices as Collection)
                logInfo "Retrieved AMA Alexa skill endpoint registry: ${(body.devices as Collection).size()} endpoints."
            } else {
                state.amaSkillRegistryLastError = "NAS AMA endpoint registry returned HTTP ${resp?.status ?: 'unknown'}; previous snapshot retained."
                logWarn state.amaSkillRegistryLastError
            }
        }
        return true
    } catch (Exception e) {
        state.amaSkillRegistryLastError = "NAS AMA endpoint registry refresh failed: ${e.message}"
        logWarn state.amaSkillRegistryLastError
        return false
    }
}

public Map getAmaSkillEndpointRegistrySnapshot() {
    return state.amaSkillEndpointRegistry instanceof Map ? state.amaSkillEndpointRegistry as Map : [endpointCount:0, byDevice:[:]]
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
    return state.amazonInventorySnapshot instanceof Map ? state.amazonInventorySnapshot as Map : [:]
}

public Map getAmazonInventoryStatus() {
    Map snapshot = getAmazonInventorySnapshot()
    String retrievedAt = snapshot.retrievedAt?.toString()
    long ageMinutes = -1L
    long lastSuccessAt = 0L
    try { lastSuccessAt = (state.amazonInventoryLastSuccessAt ?: 0L) as Long }
    catch (Exception ignored) { lastSuccessAt = 0L }
    if (lastSuccessAt > 0L) {
        long elapsedMillis = (now() as Long) - lastSuccessAt
        long calculatedAgeMinutes = (elapsedMillis / 60000L).longValue()
        ageMinutes = calculatedAgeMinutes < 0L ? 0L : calculatedAgeMinutes
    }
    boolean available = snapshot.endpointCount != null
    boolean fresh = available && lastSuccessAt > 0L && ageMinutes <= 120L
    return [available:available, fresh:fresh, stale:(available && !fresh),
            endpointCount:(snapshot.endpointCount ?: 0) as Integer,
            counts:snapshot.counts instanceof Map ? snapshot.counts : [:],
            retrievedAt:retrievedAt, ageMinutes:ageMinutes,
            refreshPending:state.amazonInventoryRefreshPending == true,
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
    try {
        def preparation = getAmaChild('AMA Candidate Preparation')
        if (preparation) preparation.updateAmazonInventoryStatus(status)
    } catch (Exception e) { logWarn "Candidate Preparation Amazon inventory update failed: ${e.message}" }
    try {
        def exposure = getAmaChild('AMA Exposure Management')
        if (exposure) exposure.updateAmazonInventoryStatus(status, reconciliation)
    } catch (Exception e) { logWarn "Exposure Management Amazon inventory update failed: ${e.message}" }
    try {
        def monitoring = getAmaChild('AMA Monitoring & Analytics')
        if (monitoring) monitoring.updateAmazonInventoryStatus(status, reconciliation)
    } catch (Exception e) { logWarn "Monitoring Amazon inventory update failed: ${e.message}" }
}

private void notifyAmazonInventoryFailure(String detail) {
    try {
        def monitoring = getAmaChild('AMA Monitoring & Analytics')
        if (monitoring) monitoring.recordAmazonInventoryError(detail)
    } catch (Exception ignored) { }
}

public Map getInventoryStatus() {
    Map inventory = getDeviceInventory()
    Map env = getHubEnvironment()
    return [deviceCount:inventory.size(),
            presentCount:inventory.values().count { it.presentInHubitat == true },
            unverifiedCount:inventory.values().count { it.presentInHubitat != true },
            lastScan:state.lastScan, lastResult:state.lastScanResult,
            lastScanReason:state.lastScanReason, durationMs:state.lastScanDurationMs,
            hubitatPlatformVersion:env.platformVersion, installedDriverCount:env.installedDriverCount]
}

public Map getDeviceInventory() {
    return state.deviceInventory instanceof Map ? state.deviceInventory : [:]
}

public Map getDeviceInventoryEntry(String deviceId) {
    if (!deviceId) return [:]
    Map inventory = getDeviceInventory()
    return inventory[deviceId.toString()] instanceof Map ? inventory[deviceId.toString()] : [:]
}

public List getAuthorizedHubitatDeviceIds() {
    Collection authorized = settings.devicesToScan instanceof Collection ? settings.devicesToScan : []
    return authorized.collect { dev ->
        try { dev?.id?.toString() } catch (Exception ignored) { null }
    }.findAll { it }.unique().sort()
}

public Boolean isHubitatDeviceAuthorizedForIo(String deviceId) {
    return getAuthorizedHubitatDevice(deviceId) != null
}

public void requestDeviceInventoryScan(String reason = 'Parent request') {
    scanDeviceInventory(reason ?: 'Parent request')
}

/**
 * One-time transition only: copy existing child inventory into Parent state before
 * the child is removed. Thereafter no operational path reads or calls that child.
 */
private void migrateCandidateSelectionInventoryOnce() {
    if (state.candidateSelectionInventoryMigratedAt) return
    Map parentInventory = state.deviceInventory instanceof Map ? new LinkedHashMap(state.deviceInventory) : [:]
    boolean selectorMigrationFailed = false
    try {
        def legacy = getChildApps()?.find { child ->
            child.name == 'AMA Candidate Selection' || child.typeName == 'AMA Candidate Selection' ||
            child.name == 'AMA Device Handling Child' || child.typeName == 'AMA Device Handling Child' ||
            child.label?.toString()?.startsWith('AMA Candidate Selection') ||
            child.label?.toString()?.startsWith('AMA Device Handling Child')
        }
        Map childInventory = legacy ? (legacy.getDeviceInventory() ?: [:]) : [:]
        if (legacy && (!(settings.devicesToScan instanceof Collection) || !settings.devicesToScan)) {
            try {
                def legacySelection = legacy.settings?.devicesToScan
                if (legacySelection instanceof Collection && legacySelection) {
                    app.updateSetting('devicesToScan', [type:'capability.*', value:legacySelection])
                    logInfo "Migrated ${legacySelection.size()} authorized Hubitat device selections from Candidate Selection into Parent settings."
                }
            } catch (Exception e) { selectorMigrationFailed = true; logWarn "Could not migrate Candidate Selection device selector: ${e.message}" }
        }
        if (legacy && settings.includeVirtualDevices == null) {
            try { app.updateSetting('includeVirtualDevices', [type:'bool', value:legacy.settings?.includeVirtualDevices != false]) }
            catch (Exception ignored) { }
        }
        childInventory.each { id, record ->
            String key = id.toString()
            Map incoming = record instanceof Map ? new LinkedHashMap(record) : [:]
            Map existing = parentInventory[key] instanceof Map ? new LinkedHashMap(parentInventory[key]) : [:]
            incoming.each { field, value -> if (!existing.containsKey(field) || existing[field] == null) existing[field] = value }
            parentInventory[key] = existing ?: incoming
        }
        if (parentInventory) state.deviceInventory = parentInventory
        if (legacy) {
            try {
                Map legacyStatus = legacy.getInventoryStatus() ?: [:]
                if (!state.lastScan && legacyStatus.lastScan) state.lastScan = legacyStatus.lastScan
                if (!state.lastScanResult && legacyStatus.lastResult) state.lastScanResult = legacyStatus.lastResult
                if (!state.lastScanReason && legacyStatus.lastScanReason) state.lastScanReason = legacyStatus.lastScanReason
                if (!state.lastScanDurationMs && legacyStatus.durationMs != null) state.lastScanDurationMs = legacyStatus.durationMs
            } catch (Exception ignored) { }
        }
        if (selectorMigrationFailed) {
            state.candidateSelectionInventoryMigrationError = 'Inventory copied, but Parent device selector migration failed. Keep Candidate Selection installed and retry after resolving selector migration.'
            logWarn state.candidateSelectionInventoryMigrationError
            return
        }
        state.candidateSelectionInventoryMigratedAt = now()
        state.candidateSelectionInventoryMigrationCount = parentInventory.size()
        logInfo "Candidate Selection inventory migration complete: ${parentInventory.size()} records copied/retained. Parent now owns inventory state."
    } catch (Exception e) {
        logError "Candidate Selection inventory migration failed; existing child has NOT been removed. ${e.message}"
        state.candidateSelectionInventoryMigrationError = e.message?.toString()
    }
}

public void scanDeviceInventory(String reason = 'Requested scan') {
    long started = now()
    Map oldInventory = (state.deviceInventory instanceof Map) ? state.deviceInventory : [:]
    Map newInventory = [:]
    int scanned = 0
    int changed = 0
    int failed = 0
    Set<String> fleetIds = [] as Set
    Set<String> filteredIds = [] as Set
    Set<String> inspectedIds = [] as Set
    Set<String> failedIds = [] as Set

    List fleet = []
    try {
        fleet = (settings.devicesToScan instanceof Collection) ? settings.devicesToScan.findAll { it != null } : []
        if (!fleet) {
            state.lastScanResult = 'NOT RUN: Select one or more Hubitat devices in the Parent inventory authorization selector before scanning.'
            logWarn state.lastScanResult
            return
        }
    } catch (Exception e) {
        state.lastScanResult = "FAILED: Unable to enumerate Hubitat devices (${e.message})"
        logError state.lastScanResult
        return
    }

    fleet.each { dev ->
        String fleetId = null
        try {
            fleetId = dev.id?.toString()
            if (fleetId) fleetIds << fleetId
            if (settings.includeVirtualDevices == false && isVirtualDevice(dev)) {
                if (fleetId) filteredIds << fleetId
                return
            }
            Map detected = inspectDevice(dev)
            String id = detected.deviceId
            if (!id) {
                failed++
                if (fleetId) failedIds << fleetId
                return
            }
            inspectedIds << id

            Map previous = oldInventory[id] instanceof Map ? oldInventory[id] : [:]
            Map merged = mergeDetectedMetadata(previous, detected)
            newInventory[id] = merged
            scanned++
            if (hasDetectedMetadataChanged(previous, detected)) changed++
        } catch (Exception e) {
            failed++
            if (fleetId) failedIds << fleetId
            logWarn "Could not inspect device ${safeDeviceLabel(dev)}: ${e.message}"
        }
    }

    /* Preserve records, but never describe an uninspected device as verified present. */
    oldInventory.each { id, entry ->
        String key = id.toString()
        if (!newInventory.containsKey(key)) {
            Map retained = new LinkedHashMap(entry as Map)
            if (fleetIds.contains(key)) {
                if (filteredIds.contains(key)) {
                    retained.verificationStatus = 'FILTERED_BY_SETTINGS'
                    retained.presentInHubitat = false
                } else if (failedIds.contains(key)) {
                    retained.verificationStatus = 'SCAN_FAILED'
                    retained.presentInHubitat = false
                } else {
                    retained.verificationStatus = 'SCAN_NOT_COMPLETED'
                    retained.presentInHubitat = false
                }
            } else {
                retained.verificationStatus = 'NOT_CHECKED_IN_THIS_SCAN'
                retained.presentInHubitat = false
            }
            newInventory[key] = retained
        }
    }

    String completed = formatTimestamp(now())
    newInventory.each { id, entry ->
        String key = id.toString()
        if (inspectedIds.contains(key)) {
            entry.presentInHubitat = true
            entry.verificationStatus = 'VERIFIED_PRESENT'
            entry.lastSeenInScan = completed
            entry.lastVerifiedAt = completed
        } else if (fleetIds.contains(key) && filteredIds.contains(key)) {
            entry.verificationStatus = 'FILTERED_BY_SETTINGS'
            entry.presentInHubitat = false
        } else if (fleetIds.contains(key) && failedIds.contains(key)) {
            entry.verificationStatus = 'SCAN_FAILED'
            entry.presentInHubitat = false
        }
    }

    state.deviceInventory = newInventory
    state.lastScan = completed
    state.lastScanDurationMs = now() - started
    state.lastScanResult = "Completed: ${scanned} inspected, ${changed} metadata changes, ${failed} errors."
    state.lastScanReason = reason
    logInfo "Device inventory scan complete (${reason}): ${scanned} inspected, ${changed} changed, ${failed} errors, ${newInventory.size()} library records."
    state.lastInventoryUpdate = now()
    state.lastInventoryStatus = getInventoryStatus()
    try { childInventoryUpdated(state.lastInventoryStatus as Map) }
    catch (Exception e) { logWarn "Parent inventory update fan-out failed: ${e.message}" }
}

private Map getHubEnvironment() {
    Map cached = state.hubEnvironment instanceof Map ? state.hubEnvironment : [:]
    if (cached && cached.checkedAt && (now() - (cached.checkedAt as Long)) < 300000L) return cached
    String platform = null
    try { platform = getPlatformVersion()?.toString() } catch (Exception ignored) { }
    List drivers = []
    try {
        def installed = getInstalledDrivers()
        if (installed instanceof Collection) {
            drivers = installed.collect { item ->
                [name:item.name?.toString(), namespace:item.namespace?.toString()]
            }.findAll { it.name || it.namespace }
        }
    } catch (Exception ignored) { }
    Map result = [platformVersion:platform, installedDriverCount:drivers.size(),
                  installedDrivers:drivers, checkedAt:now()]
    state.hubEnvironment = result
    return result
}

private Map resolveDriverInfo(String driverType, Map dataValues) {
    String namespace = null
    String version = null
    try {
        List drivers = getHubEnvironment().installedDrivers ?: []
        List matches = drivers.findAll { it.name?.toString() == driverType }
        if (matches.size() == 1) namespace = matches[0].namespace?.toString()
    } catch (Exception ignored) { }
    ['driverVersion','driver_version','Driver Version'].each { key ->
        if (!version && dataValues?.get(key)?.toString()?.trim()) version = dataValues.get(key).toString().trim()
    }
    return [namespace:namespace, version:version]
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
        'PushableButton': [a:['pushed','held','doubleTapped'], c:[]],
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

private Boolean isVirtualDevice(dev) {
    String type = safeString(dev.typeName)?.toLowerCase() ?: ''
    String driver = safeString(dev.getDataValue('driver'))?.toLowerCase() ?: ''
    return type.contains('virtual') || driver.contains('virtual')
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
 * Public parent communication contract. Children call these methods; the parent is
 * the ONLY route between branches. No child receives or calls another child reference.
 */
public Map getModuleStatus() {
    Map result = [parent:[name:'Alexa Manager Advanced', version:version()]]
    ['AMA Candidate Preparation','AMA Exposure Management','AMA Monitoring & Analytics'].each { childName ->
        def child = getAmaChild(childName)
        result[childName] = child ? (child.getModuleStatus() ?: [installed:true]) : [installed:false]
    }
    Map inventoryStatus = getInventoryStatus()
    result['AMA Candidate Selection'] = [installed:true, module:'Parent-owned Hubitat Inventory',
        deviceCount:inventoryStatus.deviceCount ?: 0, presentCount:inventoryStatus.presentCount ?: 0,
        unverifiedCount:inventoryStatus.unverifiedCount ?: 0, lastScan:inventoryStatus.lastScan,
        lastResult:inventoryStatus.lastResult]
    result.amazonInventory = getAmazonInventoryStatus()
    result.amaSkillEndpointRegistry = getAmaSkillEndpointRegistryStatus()
    result.amazonReconciliation = buildAmazonReconciliationSummary()
    return result
}

public void childInventoryUpdated(Map inventoryStatus = [:]) {
    Map safeStatus = inventoryStatus ?: [:]
    state.lastInventoryUpdate = now()
    state.lastInventoryStatus = safeStatus
    logInfo "Received inventory update from Device Handling (${safeStatus.deviceCount ?: 0} records)."

    /* Each branch is isolated: one child failure must not block another child. */
    try {
        def management = getAmaChild('AMA Candidate Preparation')
        if (management) management.onInventoryUpdated(safeStatus)
        state.remove('lastManagementNotificationError')
    } catch (Exception e) {
        logWarn "Could not notify Device Management child: ${e.message}"
        state.lastManagementNotificationError = e.message?.toString()
    }

    try {
        def monitoring = getAmaChild('AMA Monitoring & Analytics')
        if (monitoring) monitoring.recordParentEvent('inventory.updated', [status:safeStatus])
        state.remove('lastMonitoringNotificationError')
    } catch (Exception e) {
        logWarn "Could not notify Monitoring & Analytics child: ${e.message}"
        state.lastMonitoringNotificationError = e.message?.toString()
    }
}

public Map getManagementRecords() {
    def management = getAmaChild('AMA Candidate Preparation')
    return management ? (management.getManagementRecords() ?: [:]) : [:]
}

public Map getManagementRecord(String deviceId) {
    if (!deviceId) return [:]
    def management = getAmaChild('AMA Candidate Preparation')
    return management ? (management.getManagementRecord(deviceId.toString()) ?: [:]) : [:]
}

public void saveManagementRecord(String deviceId, Map record = [:]) {
    if (!deviceId) return
    def management = getAmaChild('AMA Candidate Preparation')
    if (management) management.saveManagementRecord(deviceId.toString(), record ?: [:])
}

public void recordVoiceTest(Map testRecord = [:]) {
    def management = getAmaChild('AMA Candidate Preparation')
    if (management) management.recordVoiceTest(testRecord ?: [:])
    else logWarn 'Candidate Preparation child is not installed; voice test record was not stored.'
}

public List getVoiceTestLibrary(Integer limit = 50) {
    def management = getAmaChild('AMA Candidate Preparation')
    return management ? (management.getVoiceTestLibrary(limit) ?: []) : []
}

public Map getExposureManagementStatus() {
    def exposure = getAmaChild('AMA Exposure Management')
    return exposure ? (exposure.getModuleStatus() ?: [:]) : [installed:false]
}

public void reportExposureEvent(String eventName, Map payload = [:]) {
    def exposure = getAmaChild('AMA Exposure Management')
    if (exposure) exposure.recordParentEvent(eventName ?: 'exposure.event', payload ?: [:])
}

public void reportChildEvent(String eventName, Map payload = [:]) {
    def monitoring = getAmaChild('AMA Monitoring & Analytics')
    if (monitoring) monitoring.recordParentEvent(eventName ?: 'child.event', payload ?: [:])
}

private Object getAmaChild(String appName) {
    Map legacyNames = [
        'AMA Candidate Preparation':'AMA Device Management Child',
        'AMA Exposure Management':'AMA Exposure Management Child',
        'AMA Monitoring & Analytics':'AMA Monitoring & Analytics Child'
    ]
    String legacyName = legacyNames[appName]
    return getChildApps()?.find { child ->
        child.name == appName ||
        child.typeName == appName ||
        (legacyName && (child.name == legacyName || child.typeName == legacyName)) ||
        child.label?.toString()?.startsWith(appName) ||
        (legacyName && child.label?.toString()?.startsWith(legacyName))
    }
}

private void logMessage(String level, String message) {
    String normalized = (level ?: 'info').toLowerCase()
    String settingKey = "log${normalized.capitalize()}Enable"
    Boolean defaultEnabled = normalized in ['info', 'warn', 'error']
    if (getSettingBool(settingKey, defaultEnabled)) {
        String appLabel = app.label ?: app.name ?: 'Alexa Manager Advanced'
        log."${normalized}" "${appLabel}: ${message}"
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
