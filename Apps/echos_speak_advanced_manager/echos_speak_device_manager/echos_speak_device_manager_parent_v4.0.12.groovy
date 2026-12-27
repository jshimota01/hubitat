/**
 * Echos Speak Device Manager App
 * Platform: Hubitat Elevation
 * Category: Convenient Architecture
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
 *  Purpose:
 *  Core Child Application for managing Echos Speak integration with local Node.js / Docker bridge running on Synology NAS.
 *  Maintains the authoritative registry of physical Echo child devices for downstream policy managers.
 *
 *  Changelog:
 *  v4.0.12 - 2026/12/26 - Asynchronous Bridge Command Acknowledgements:
 *                           - Accepts HTTP 202 transaction acknowledgements from the Echos Speak bridge alongside legacy HTTP 200 responses.
 *                           - Logs the bridge transaction ID and accepted/pending state at DEBUG without treating HTTP acceptance as Amazon completion.
 *                           - Preserves existing command return values, playback refresh scheduling, and all device behavior.
 *  v4.0.11 - 2026/12/24 - Hubitat Device ID Inventory Exposure:
 *                           - Adds each managed child device's numeric Hubitat ID to the authoritative inventory and physical-device registry.
 *                           - Preserves existing registry keys, serial/DNI identity, discovery, and device behavior.
 *  v4.0.10 - 2026/12/23 - Capability Scan Log Clarity:
 *                           - Downgrades detailed capability-result diagnostics to DEBUG.
 *                           - Adds a concise INFO event when a device capability scan is successfully applied.
 *  v4.0.9 - 2026/12/23 - Standardized INFO/WARN Event Prefixes:
 *                          - Uses the fixed "Echos Speak Device Manager:" prefix for INFO and WARN events, independent of version-bearing app labels.
 *                          - Preserves existing message text, logging preferences, and other log levels.
 *  v4.0.8 (2026-11-23) - Asynchronous Live-State Completion and Honest Refresh Results:
 *                          - Starts live feature-state requests without holding Hubitat HTTP open for slow Amazon sensor callbacks.
 *                          - Retrieves the completed result once after the expected Amazon response window; no repeating polling or timeout increase.
 *                          - Separates playback success from live feature-state completion in logs and status telemetry.
 *                          - Moves initial capability bootstrap to the same asynchronous acknowledgement/result flow; retains the 60-second successful-result cooldown.
 *  v4.0.7 (2026-11-22) - Capability and Live-State Separation:
 *                          - Targeted W/Sensors refresh uses state-only endpoint after capability metadata is cached.
 *                          - Full capability fetch remains the fallback when metadata is absent; 60-second successful-fetch cooldown is unchanged.
 *  v4.0.6 (2026-11-22) - Targeted Refresh and Fleet Responsibility Separation:
 *                          - Split full inventory reconciliation into reconcileDeviceInventory() and per-child playback work into refreshFleetPlaybackStates().
 *                          - Preserve syncDeviceStates() as the compatibility/scheduled orchestration method, invoking the two independent operations in order.
 *                          - Preserve the existing 60-second successful-fetch cooldown and in-flight protection; failed HTTP attempts no longer consume the cooldown.
 *                          - No timer intervals, timeout values, command behavior, or discovery schedules changed.
 *  v4.0.5 (2026-11-22) - Refresh Path Diagnostics:
 *                          - Added explicit start/finish tracing for targeted, fleet playback, reconciliation, and trailing refresh paths.
 *                          - Added caller/source labels to every refreshDevicePlaybackState() invocation.
 *                          - Added per-device request/result tracing and clear fleet summary markers.
 *                          - No functional refresh behavior, schedules, timers, or HTTP timeouts changed.
 *  v4.0.4 (2026-11-22) - Explicit Device vs Fleet Playback Refresh Scope:
 *                          - Added refreshDevicePlaybackState(serialNumber) for one-device playback, volume, and mute state updates.
 *                          - Added refreshFleetPlaybackStates() as an explicit fleet-only playback refresh operation.
 *                          - Replaced the pending-command fleet reconciliation with a coalesced, per-device trailing playback refresh queue.
 *                          - Removed the full Amazon endpoint-map lookup from targeted refreshDeviceData(serialNumber); inventory validation remains in syncDeviceStates().
 *                          - Reused the targeted playback routine during authoritative fleet reconciliation.
 *                          - Preserved the existing full discovery, selected-device reconciliation, orphan cleanup, and scheduled fleet sync behavior.
 *  v4.0.3 (2026-11-03) - Scheduled Server Status Telemetry Refresh Integration:
 *                          - Added safeFetchAuthStatusData() to syncDeviceStates() to ensure server authentication and session telemetry refresh automatically during scheduled polling.
 *  v4.0.2 (2026-10-24) - Platform Last Activity At Timestamp Synchronization:
 *                          - Updated syncDeviceStates() and refreshDeviceData() to invoke recordActivity() on child devices during polling loops.
 *  v4.0.1 (2026-10-05) - Server IP Migration & GUI Button Lifecycle Repair:
 *                          - Updated default server IP from 192.168.1.12 to 192.168.1.22 across bridge defaults and icon repository URLs.
 *                          - Removed submitOnChange: true from btnTestBridge and btnTestWatchdog button declarations in mainPage() to allow native appButtonHandler() dispatch.
 *                          - Added safeFetchAuthStatusData() wrapper with 2s timeout during page rendering to prevent offline server timeouts from locking UI re-renders.
 *                          - Added explicit logging and 3s socket timeouts in appButtonHandler() to guarantee immediate proof of click and reliable test execution.
 *  v4.0.0 (2026-09-30) - Ecosystem Release Alignment, Cron Fix & API Boundary Fixes:
 *                          - Fixed Quartz CronExpression syntax for 60-minute polling interval in initialize() (converted "0 *slash60 *" to "0 0 *"), resolving java.lang.RuntimeException.
 *                          - Added public getBridgeIpAddress() and getBridgePortNumber() accessor methods to establish an explicit public API boundary for child status drivers.
 *                          - Fixed getRawAmazonEndpointMap() condition to properly validate Map structure and allow empty device lists ([]).
 *                          - Refactored syncDeviceStates() and refreshManagedDeviceFleet() to return authoritative execution Boolean/metrics based on actual HTTP completion.
 *                          - Guaranteed state.bridgeConnected is cleared on any HTTP or parsing failure in getRawAmazonEndpointMap().
 *                          - Promoted version baseline to 4.0.0 across the Echos Speak suite.
 *
 *                [KEEP] Prior change history is found in changelog_parent.txt (v0.0.0 - v3.1.4)
 **/

import groovy.transform.Field

@Field static Object txCounterLock = new Object()
@Field static Long txCounter = 0L

@Field static final Map<String, Map<String, String>> maskedAmazonEndpoints = [
    "abf36a9da0114483b860af9748b4b10b": [name: "EverywhereTwo", family: "WHA", reason: "Known Amazon Bug"],
    "95bdc5e229e245a88f82e2adddf694d3": [name: "Office Test",    family: "WHA", reason: "Known Amazon Bug"]
]

private static String getNextTxId() {
    synchronized(txCounterLock) {
        txCounter++
        return "tx_${new Date().getTime()}_${txCounter}"
    }
}

static String version() { return '4.0.12' }
def timeStamp() { return "2026/12/23 11:00 AM" }

definition(
    name: "Echos Speak Device Manager",
    namespace: "jshimota",
    author: "James Shimota",
    description: "Connects Hubitat Elevation to local Synology NAS EchosSpeak Node.js API bridge for device discovery, status monitoring, and hardware endpoint management.",
    category: "Convenience",
    parent: "jshimota:Echos Speak Advanced Manager",
    iconUrl: "",
    iconX2Url: "",
    iconX3Url: "",
    importUrl: "https://raw.githubusercontent.com/jshimota01/hubitat/main/Apps/echos_speak_device_manager/echos_speak_device_manager.groovy"
)

preferences {
    page(name: "mainPage")
}

def mainPage() {
    logTrace "=== mainPage() Execution Started ==="
    
    Boolean startCollapsed = (state.pageOpened != true)
    state.pageOpened = true

    dynamicPage(name: "mainPage", title: "", install: true, uninstall: true) {
        String currentVersion = version()

        section() {
            paragraph "<div style='background-color:#1A252F; color:#FFFFFF; padding:12px; border-radius:6px; text-align:center; margin-bottom:10px;'>" +
                      "<h2 style='color:#FFFFFF; margin:0; font-size:20px; font-weight:600;'>Echos Speak Device Manager</h2>" +
                      "<span style='font-size:12px; opacity:0.8;'>Version ${currentVersion} (${timeStamp()})</span></div>"
            
            def authData = safeFetchAuthStatusData()
            renderHealthCard(authData)
        }

        section("🌐 <b>CATEGORY A: NETWORK, BRIDGE & DIAGNOSTICS</b>", hideable: true, hidden: startCollapsed) {
            paragraph "<div style='border-left:3px solid #34495E; padding-left:10px; margin-left:5px;'>" +
                      "<b>SECTION 1A: Synology NAS REST API Bridge Configuration</b>" +
                      "<div style='color:#555; font-size:12px; margin-top:4px; margin-bottom:8px;'>" +
                      "Enter the local IP address and REST API port of your containerized Node.js bridge server.</div></div>"

            input name: "bridgeIp", type: "string", title: "<b>Bridge Server IP Address*</b>", defaultValue: "192.168.1.22", required: true, submitOnChange: true, width: 6
            input name: "bridgePort", type: "number", title: "<b>REST API Port*</b>", defaultValue: 4000, required: true, submitOnChange: true, width: 6

            paragraph "<div style='background-color:#EBF5FB; border-left:4px solid #3498DB; padding:8px; border-radius:4px; font-size:12px; margin-top:6px; margin-bottom:10px;'>" +
                      "ℹ️ <b>Amazon Auth Proxy Link:</b> If Amazon cookie authentication expires, open your browser in an <b>Incognito Window</b> to " +
                      "<a href='http://${getBridgeIp()}:4001' target='_blank' style='color:#2980B9; font-weight:bold; text-decoration:underline;'>" +
                      "http://${getBridgeIp()}:4001</a> to renew your session.</div>"

            paragraph "<hr style='border:0; border-top:1px solid #E0E0E0; margin:10px 0;'/>"

            paragraph "<div style='border-left:3px solid #34495E; padding-left:10px; margin-left:5px;'>" +
                      "<b>SECTION 1B: Network & Amazon Session Diagnostic Suite</b>" +
                      "<div style='color:#555; font-size:12px; margin-top:4px; margin-bottom:8px;'>" +
                      "Run live diagnostic tests to verify local bridge connectivity and Amazon Watchdog authentication status.</div></div>"

            input name: "btnTestBridge", type: "button", title: "<b>Test REST API Bridge Network</b>", width: 6
            input name: "btnTestWatchdog", type: "button", title: "<b>Test Amazon Session & Watchdog Health</b>", width: 6

            String bridgeTestOutput = state.lastBridgeTestResult ?: "⚪ <b>Last Tested:</b> Not Run"
            String watchdogTestOutput = state.lastWatchdogTestResult ?: "⚪ <b>Last Tested:</b> Not Run"

            paragraph "<div style='background-color:#F2F4F4; border-left:4px solid #2980B9; padding:10px; border-radius:4px; font-size:12px; margin-top:8px;'>" +
                      "<div style='margin-bottom:6px;'><b>1. REST API Bridge Network:</b><br/>${bridgeTestOutput}</div>" +
                      "<hr style='border:0; border-top:1px solid #D5D8DC; margin:6px 0;'/>" +
                      "<div><b>2. Amazon Session Watchdog:</b><br/>${watchdogTestOutput}</div>" +
                      "</div>"
        }

        section("📱 <b>CATEGORY B: DEVICE DISCOVERY & FILTERING</b>", hideable: true, hidden: startCollapsed) {
            paragraph "<div style='border-left:3px solid #34495E; padding-left:10px; margin-left:5px;'>" +
                      "<b>SECTION 2: Device Family Filtering Matrix</b>" +
                      "<div style='color:#555; font-size:12px; margin-top:4px; margin-bottom:8px;'>" +
                      "Enable specific categories to expose their corresponding Amazon hardware or software family in Section 3 discovery.</div></div>"

            paragraph "<div style='background-color:#E8F8F5; border-left:4px solid #1ABC9C; padding:8px; border-radius:4px; font-size:12px; margin-bottom:10px;'>" +
                      "🛡 <b>Server Hardware Masking:</b> Devices in the <b>'VOX'</b> family are masked directly on the Synology NAS server layer and cannot be toggled.</div>"

            paragraph "<div style='background-color:#FDEDEC; border-left:4px solid #E74C3C; padding:8px; border-radius:4px; font-size:12px; margin-bottom:10px;'>" +
                      "⚠️ <b>Amazon API Bug Endpoint Masking:</b> The following devices are automatically hidden from discovery due to a known Amazon bug:<br/>" +
                      "• <b>EverywhereTwo</b> (Family: WHA | S/N: <code>abf36a9da0114483b860af9748b4b10b</code>)<br/>" +
                      "• <b>Office Test</b> (Family: WHA | S/N: <code>95bdc5e229e245a88f82e2adddf694d3</code>)</div>"

            input name: "catIncludeEchos", type: "bool", title: "<b>Category 1: Standard Echo & Dot Hardware (ECHO / ROOK)</b>", defaultValue: true, submitOnChange: true, width: 6
            input name: "catIncludeShows", type: "bool", title: "<b>Category 2: Echo Show & Screen Hardware (SHOW / KNIGHT)</b>", defaultValue: true, submitOnChange: true, width: 6
            input name: "catIncludeFireTV", type: "bool", title: "<b>Category 3: Fire TV & Media Streaming Devices (FIRE_TV / AFT)</b>", defaultValue: true, submitOnChange: true, width: 6
            input name: "catIncludeTablets", type: "bool", title: "<b>Category 4: Fire Tablets (TABLET)</b>", defaultValue: false, submitOnChange: true, width: 6
            input name: "catIncludeAuto", type: "bool", title: "<b>Category 5: Echo Auto & Mobile Accessories (AUTO)</b>", defaultValue: false, submitOnChange: true, width: 6
            input name: "catInclude3rdParty", type: "bool", title: "<b>Category 6: Third-Party Alexa Speakers (3RD_PARTY)</b>", defaultValue: false, submitOnChange: true, width: 6
            input name: "catIncludeWHA", type: "bool", title: "<b>Category 7: Multi-Room Audio Groups (WHA)</b>", defaultValue: false, submitOnChange: true, width: 6
            input name: "catIncludeApps", type: "bool", title: "<b>Category 8: Alexa Apps & Software Endpoints (APP / REAVER)</b>", defaultValue: false, submitOnChange: true, width: 6
            input name: "catIncludeVoxLocked", type: "bool", title: "<b>Category 9: VOX Family (Disabled at Server)</b>", defaultValue: false, disabled: true, width: 6

            paragraph "<hr style='border:0; border-top:1px solid #E0E0E0; margin:10px 0;'/>"

            paragraph "<div style='border-left:3px solid #34495E; padding-left:10px; margin-left:5px;'>" +
                      "<b>SECTION 3: Alexa Device & Endpoint Discovery</b>" +
                      "<div style='color:#555; font-size:12px; margin-top:4px; margin-bottom:8px;'>" +
                      "Select discovered Echo hardware or software endpoints to create child devices in Hubitat. Only categories enabled in Section 2 are displayed.</div></div>"

            Map devMap = getDiscoveredDeviceMap()
            if (devMap) {
                input name: "selectedEchoes", type: "enum", title: "<b>Discovered Alexa Endpoints (${devMap.size()} Available)</b>", options: devMap, multiple: true, required: false
            } else {
                paragraph "<div style='background-color:#FEF9E7; border-left:4px solid #F39C12; padding:8px; border-radius:4px; font-size:12px;'>" +
                          "⚠️ <b>No Matching Endpoints Found:</b> Verify server auth on port 4001 or check that relevant Category Toggles in Section 2 are enabled.</div>"
            }

            input name: "btnRefreshDevices", type: "button", title: "<b>Force Refresh Discovered Device Map</b>", width: 12
        }

        section("🎨 <b>CATEGORY C: SHARED DEVICE FEATURES</b>", hideable: true, hidden: startCollapsed) {
            paragraph "<div style='border-left:3px solid #34495E; padding-left:10px; margin-left:5px;'>" +
                      "<b>SECTION 4: Icon & Media Repository Settings</b>" +
                      "<div style='color:#555; font-size:12px; margin-top:4px; margin-bottom:8px;'>" +
                      "Specify the base URL directory containing device model artwork and icon resources shared across all child devices.</div></div>"

            input name: "altIconLoc", type: "text", title: "<b>Base Override - Icon Location Location</b>", 
                  description: "Enter URL for shared Echo hardware icons repository<br><b>Default: http://icons/myicons/echos_speak/</b>", 
                  defaultValue: "http://icons/myicons/echos_speak/", required: true, submitOnChange: true
        }

        section("⏱ <b>CATEGORY D: POLLING & REFRESH SCHEDULES</b>", hideable: true, hidden: startCollapsed) {
            paragraph "<div style='border-left:3px solid #34495E; padding-left:10px; margin-left:5px;'>" +
                      "<b>SECTION 5: Background Refresh & State Sync Engine</b>" +
                      "<div style='color:#555; font-size:12px; margin-top:4px; margin-bottom:8px;'>" +
                      "Configure background synchronization interval for pulling volume, media playback, capabilities, and availability states.</div></div>"

            input name: "refreshInterval", type: "enum", title: "<b>Device State Polling Interval</b>", 
                  options: ["1": "Every Minute", "5": "Every 5 Minutes", "10": "Every 10 Minutes", "15": "Every 15 Minutes", "30": "Every 30 Minutes", "60": "Every 60 Minutes", "0": "Disabled"], 
                  defaultValue: "5", required: true
        }

        section("⚙️ <b>CATEGORY E: DIAGNOSTICS & APP PREFERENCES</b>", hideable: true, hidden: startCollapsed) {
            paragraph "<div style='border-left:3px solid #34495E; padding-left:10px; margin-left:5px;'>" +
                      "<b>SECTION 6: System Diagnostics & Logging Options</b></div>"

            input name: "showVersionInLabel", type: "bool", title: "Show Version in App Label?", defaultValue: true
            input name: "showCountInLabel", type: "bool", title: "Show Active Device Count in App Label?", defaultValue: true

            paragraph "<hr style='border:0; border-top:1px solid #E0E0E0; margin:8px 0;'/>"

            input name: "logInfoEnable", type: "bool", title: "Logging - Enable Info Logging", defaultValue: true, required: true
            input name: "logErrorEnable", type: "bool", title: "Logging - Enable Error Logging", defaultValue: true, required: true
            input name: "logWarnEnable", type: "bool", title: "Logging - Enable Warning Logging", defaultValue: false, required: true
            input name: "logDebugEnable", type: "bool", title: "Logging - Enable Debug Logging", defaultValue: false, required: true
            input name: "logTraceEnable", type: "bool", title: "Logging - Enable Trace Logging", defaultValue: false, required: true
        }
    }
}

private void checkAndLogVersionDemarcation() {
    String currentVer = version()
    if (state.appVersion != currentVer) {
        logTrace "=================== APP VERSION UPDATE: v${currentVer} (${timeStamp()}) ==================="
        state.appVersion = currentVer
    }
}

private String calcIconBasePath(String urlInput) {
    String base = (urlInput && urlInput.trim() != "") ? urlInput.trim() : "http://icons/myicons/echos_speak/"
    if (!base.endsWith("/")) base += "/"
    logDebug "Calculated Shared Icon Base Path resolved to: ${base}"
    return base
}

String getIconBasePath() {
    if (!state.iconBasePath) {
        state.iconBasePath = calcIconBasePath(settings.altIconLoc)
    }
    return state.iconBasePath
}

private int getActiveEchoDeviceCount() {
    return getChildDevices()?.count { child ->
        child.deviceNetworkId != "ECHOS_SPEAK_SERVER_STATUS" && 
        child.typeName != "Echos Speak Server Status Tile Driver"
    } ?: 0
}

private void updateAppLabel() {
    Boolean showVersion = getSettingBool("showVersionInLabel", true)
    Boolean showCount   = getSettingBool("showCountInLabel", true)

    String baseLabel = "Echos Speak Device Manager"
    if (showVersion) baseLabel += " v${version()}"

    if (showCount) {
        int count = getActiveEchoDeviceCount()
        baseLabel += " - [<span style='color:#27AE60; font-weight:bold;'>${count} Device(s)</span>]"
    }

    if (app.label != baseLabel) {
        logTrace "Updating App Label -> New: '${baseLabel}'"
        app.updateLabel(baseLabel)
    }
}

private String captureSettingsSnapshot() {
    Map snapshot = [:]
    List<String> sortedKeys = settings.keySet()
        .collect { it.toString() }
        .findAll { k -> !(k == "label" || k.startsWith("btn")) }
        .sort()

    sortedKeys.each { k ->
        def val = settings[k]
        if (val instanceof List) {
            snapshot[k] = val.collect { it.toString() }.sort()
        } else {
            snapshot[k] = val?.toString()
        }
    }
    
    String jsonString = groovy.json.JsonOutput.toJson(snapshot)
    state.currentSettingsJson = jsonString
    return java.security.MessageDigest.getInstance("MD5").digest(jsonString.bytes).encodeHex().toString()
}

private void checkLoggingChanges() {
    Boolean currentInfo  = getSettingBool("logInfoEnable", true)
    Boolean currentDebug = getSettingBool("logDebugEnable", false)
    Boolean currentTrace = getSettingBool("logTraceEnable", false)

    if (state.lastLogInfoEnable == null)  state.lastLogInfoEnable  = currentInfo
    if (state.lastLogDebugEnable == null) state.lastLogDebugEnable = currentDebug
    if (state.lastLogTraceEnable == null) state.lastLogTraceEnable = currentTrace

    if (currentInfo != state.lastLogInfoEnable)   logWarn "Info Logging changed: ${state.lastLogInfoEnable ? 'ENABLED' : 'DISABLED'} -> ${currentInfo ? 'ENABLED' : 'DISABLED'}"
    if (currentDebug != state.lastLogDebugEnable) logWarn "Debug Logging changed: ${state.lastLogDebugEnable ? 'ENABLED' : 'DISABLED'} -> ${currentDebug ? 'ENABLED' : 'DISABLED'}"
    if (currentTrace != state.lastLogTraceEnable) logWarn "Trace Logging changed: ${state.lastLogTraceEnable ? 'ENABLED' : 'DISABLED'} -> ${currentTrace ? 'ENABLED' : 'DISABLED'}"

    state.lastLogInfoEnable  = currentInfo
    state.lastLogDebugEnable = currentDebug
    state.lastLogTraceEnable = currentTrace
}

void installed() {
    checkAndLogVersionDemarcation()
    logInfo "Installing app v${version()} (${timeStamp()})..."
    state.iconBasePath = calcIconBasePath(settings.altIconLoc)
    state.lastSettingsSnapshot = captureSettingsSnapshot()
    state.lastSettingsJson = state.currentSettingsJson
    initialize(true)
}

void updated() {
    Boolean codeVersionChanged = (state.appVersion != version())
    checkAndLogVersionDemarcation()
    logInfo "Updating app configuration..."

    state.iconBasePath = calcIconBasePath(settings.altIconLoc)
    checkLoggingChanges()
    state.pageOpened = false

    String currentSnapshot = captureSettingsSnapshot()
    String previousSnapshot = state.lastSettingsSnapshot
    Boolean settingsChanged = (previousSnapshot == null || previousSnapshot != currentSnapshot)

    if (settingsChanged || codeVersionChanged) {
        logInfo "Settings or code version modification detected. Re-establishing schedules..."
        state.lastSettingsSnapshot = currentSnapshot
        state.lastSettingsJson = state.currentSettingsJson
        unschedule()
        initialize(false)
        ensureServerStatusChildDevice()
        syncChildDevices()
    }
    updateAppLabel()
}

void uninstalled() {
    logInfo "Uninstalling app..."
    unschedule()
}

private void initialize(Boolean isInstall = false) {
    checkAndLogVersionDemarcation()
    updateAppLabel()
    ensureServerStatusChildDevice()

    // A Hubitat app restart/update can discard scheduled callbacks while state persists.
    // Reset the in-memory queue marker so the next pending command can schedule cleanly.
    state.pendingTrailingPlaybackRefreshes = []
    state.trailingPlaybackRefreshScheduled = false
    state.inFlightFeatureStateFetches = [:]
    state.inFlightFetches = [:]

    testBridgeConnection()

    int interval = settings.refreshInterval ? settings.refreshInterval.toInteger() : 5
    if (interval > 0) {
        if (interval == 60) {
            schedule("0 0 * ? * * *", "syncDeviceStates")
            logInfo "Scheduled device state background sync hourly."
        } else {
            schedule("0 */${interval} * ? * * *", "syncDeviceStates")
            logInfo "Scheduled device state background sync every ${interval} minutes."
        }
    }

    if (isInstall) {
        app.updateSetting("logDebugEnable", [type: "bool", value: true])
        logInfo "Debug logging enabled for 30 minutes."
        runIn(1800, "disableDebugLogging")
    } else if (getSettingBool("logDebugEnable", false)) {
        logInfo "Debug logging active. Automatic turn-off scheduled."
        runIn(1800, "disableDebugLogging", [overwrite: false])
    } else {
        unschedule("disableDebugLogging")
    }
}

private String getBridgeIp() {
    return settings.bridgeIp ?: "192.168.1.22"
}

private int getBridgePort() {
    return settings.bridgePort ? settings.bridgePort.toInteger() : 4000
}

public String getBridgeIpAddress() {
    return getBridgeIp()
}

public int getBridgePortNumber() {
    return getBridgePort()
}

private void ensureServerStatusChildDevice() {
    String dni = "ECHOS_SPEAK_SERVER_STATUS"
    
    def statusDev = getChildDevice(dni) ?: getChildDevices()?.find { 
        it.deviceNetworkId == dni || it.typeName == "Echos Speak Server Status Tile Driver" 
    }
    
    if (!statusDev) {
        logInfo "Provisioning Echos Speak Server Status child device [${dni}]..."
        try {
            addChildDevice(
                "jshimota", 
                "Echos Speak Server Status Tile Driver", 
                dni, 
                [label: "Echos Speak Server Status Tile", isComponent: false]
            )
        } catch (com.hubitat.device.exception.DuplicateDNIException e) {
            logWarn "Server Status child device [${dni}] already exists on hub database. Skipping creation."
        } catch (Exception e) {
            logError "Failed to provision Server Status child device [${dni}]: ${e.message}"
        }
    } else {
        logTrace "Server Status child device [${dni}] verified."
    }
}

public Map refreshManagedDeviceFleet() {
    logInfo "Executing optimized single-request fleet refresh via syncDeviceStates()..."
    Boolean syncSuccess = syncDeviceStates()
    
    List currentChildren = getChildDevices().findAll { 
        it.deviceNetworkId != "ECHOS_SPEAK_SERVER_STATUS" && 
        it.typeName != "Echos Speak Server Status Tile Driver" 
    }
    
    int activeCount = currentChildren ? currentChildren.size() : 0
    
    return [
        requested: activeCount,
        issued: syncSuccess ? activeCount : 0,
        failed: syncSuccess ? 0 : activeCount
    ]
}

def refreshDeviceData(String deviceId = null) {
    if (deviceId) {
        logTrace "[REFRESH FLOW][APP] --> refreshDeviceData TARGETED START | Device: ${deviceId} | Caller: child driver"

        def child = getChildDevice(deviceId)
        if (!child) {
            logWarn "[REFRESH FLOW][APP] refreshDeviceData TARGETED ABORT | Device: ${deviceId} | Reason: child not found"
            return false
        }

        Map devData = state.discoveredDeviceCache?.get(deviceId) ?: [:]
        if (devData) {
            logTrace "[REFRESH FLOW][APP] Applying cached discovery data | Device: ${deviceId}"
            child.parseDeviceData(devData)
        } else {
            logTrace "[REFRESH FLOW][APP] No cached discovery data | Device: ${deviceId}"
        }

        Boolean playbackUpdated = refreshDevicePlaybackState(deviceId, "refreshDeviceData/child-driver")
        logTrace "[REFRESH FLOW][APP] Targeted playback result | Device: ${deviceId} | Success: ${playbackUpdated}"
        if (child.typeName == "Echos Speak Device W/Sensors" && child.getCapabilitiesMap()) {
            logTrace "[REFRESH FLOW][APP] Starting asynchronous live feature-state fetch | Device: ${deviceId} | Capability metadata: cached"
            fetchDeviceFeatureState(deviceId)
        } else {
            logTrace "[REFRESH FLOW][APP] Starting full feature fetch | Device: ${deviceId} | Reason: capability metadata unavailable or standard child"
            fetchDeviceFeatures(deviceId)
        }
        logTrace "[REFRESH FLOW][APP] <-- refreshDeviceData TARGETED END | Device: ${deviceId} | PlaybackSuccess: ${playbackUpdated} | FeatureState: independently tracked"
        return playbackUpdated
    }

    logTrace "[REFRESH FLOW][APP] --> refreshDeviceData FLEET START | Caller: no-argument compatibility path"
    Boolean result = syncDeviceStates()
    logTrace "[REFRESH FLOW][APP] <-- refreshDeviceData FLEET END | Success: ${result}"
    return result
}

/**
 * Refresh live playback, volume, and mute state for exactly one Echo.
 * caller identifies the upstream path so logs distinguish direct, fleet, and scheduled invocations.
 */
Boolean refreshDevicePlaybackState(String serialNumber, String caller = "unspecified") {
    logTrace "[REFRESH FLOW][APP] --> refreshDevicePlaybackState START | Scope: SINGLE | Device: ${serialNumber ?: '(missing)'} | Caller: ${caller}"
    if (!serialNumber) {
        logWarn "[REFRESH FLOW][APP] refreshDevicePlaybackState ABORT | Reason: serialNumber is required | Caller: ${caller}"
        return false
    }

    def child = getChildDevice(serialNumber)
    if (!child) {
        logWarn "[REFRESH FLOW][APP] refreshDevicePlaybackState ABORT | Device: ${serialNumber} | Reason: child not found | Caller: ${caller}"
        return false
    }

    logTrace "[REFRESH FLOW][APP] Issuing single-device media request | Device: ${serialNumber} | Caller: ${caller}"
    Map mediaData = fetchDeviceMediaState(serialNumber)
    if (mediaData?.success == true && mediaData?.result instanceof Map) {
        child.parseDeviceData(mediaData.result)
        logTrace "[REFRESH FLOW][APP] <-- refreshDevicePlaybackState SUCCESS | Scope: SINGLE | Device: ${serialNumber} | Caller: ${caller}"
        return true
    }

    logWarn "[REFRESH FLOW][APP] <-- refreshDevicePlaybackState FAILED | Scope: SINGLE | Device: ${serialNumber} | Caller: ${caller} | Result: no valid playback-state payload"
    return false
}

/**
 * Explicit fleet playback refresh. This updates playback state only; it does not
 * discover endpoints, reconcile selected devices, or delete orphaned children.
 */
Map refreshFleetPlaybackStates() {
    List<String> targets = getChildDevices()
        .findAll { it.deviceNetworkId != "ECHOS_SPEAK_SERVER_STATUS" && it.typeName != "Echos Speak Server Status Tile Driver" }
        .collect { it.deviceNetworkId?.toString() }
        .findAll { it }

    logTrace "[REFRESH FLOW][APP] --> refreshFleetPlaybackStates START | Scope: FLEET | DeviceCount: ${targets.size()} | Devices: ${targets}"
    int issued = 0
    int failed = 0
    targets.each { serial ->
        logTrace "[REFRESH FLOW][APP] Fleet dispatch -> single-device worker | Device: ${serial} | Caller: refreshFleetPlaybackStates"
        issued++
        if (!refreshDevicePlaybackState(serial, "refreshFleetPlaybackStates")) failed++
    }

    int succeeded = issued - failed
    logTrace "[REFRESH FLOW][APP] <-- refreshFleetPlaybackStates END | Scope: FLEET | Requested: ${targets.size()} | Issued: ${issued} | Succeeded: ${succeeded} | Failed: ${failed}"
    logInfo "Fleet playback refresh completed: ${succeeded} succeeded, ${failed} failed, ${targets.size()} requested."
    return [requested: targets.size(), issued: issued, succeeded: succeeded, failed: failed]
}

def refreshServerStatusData() {
    logTrace "refreshServerStatusData() requested from child status device"
    safeFetchAuthStatusData()
}

def forceServerSessionRevalidation() {
    logInfo "forceServerSessionRevalidation() triggered from child status device"
    safeFetchAuthStatusData()
}

Map fetchDeviceMediaState(String serialNumber) {
    if (!serialNumber) return [:]
    String url = "http://${getBridgeIp()}:${getBridgePort()}/api/media/${serialNumber}"
    logTrace "--> fetchDeviceMediaState() Initiated -> Targeting URL: [${url}]"

    Map params = [
        uri: url,
        timeout: 5,
        contentType: "application/json",
        ignoreSSLIssues: true
    ]

    Map mediaResult = [:]
    try {
        logTrace "[REFRESH FLOW][HTTP] --> GET /api/media START | Device: ${serialNumber} | Timeout: ${params.timeout}s"
        httpGet(params) { resp ->
            logTrace "[REFRESH FLOW][HTTP] <-- GET /api/media RESPONSE | Device: ${serialNumber} | HTTP: ${resp.status} | DataPresent: ${resp.data != null}"
            if (resp.status == 200 && resp.data) {
                mediaResult = resp.data
            } else {
                mediaResult = [success: false, error: "HTTP ${resp.status}"]
            }
        }
        logTrace "[REFRESH FLOW][HTTP] GET /api/media CALLBACK COMPLETE | Device: ${serialNumber} | Success: ${mediaResult?.success == true}"
    } catch (Exception e) {
        logError "[REFRESH FLOW][HTTP] GET /api/media EXCEPTION | Device: ${serialNumber} | ${e.class.simpleName}: ${e.message}"
        mediaResult = [success: false, error: e.message]
    }

    return mediaResult
}

private Map safeFetchAuthStatusData() {
    try {
        return fetchAuthStatusData(2)
    } catch (Exception e) {
        logDebug "safeFetchAuthStatusData() suppressed error during page rendering: ${e.message}"
        return [state: "OFFLINE", authenticated: false, lastError: "Bridge Unreachable (${e.message})"]
    }
}

private Map fetchAuthStatusData(int timeoutSecs = 5) {
    String url = "http://${getBridgeIp()}:${getBridgePort()}/auth/status"
    logTrace "--> fetchAuthStatusData() Initiated -> Targeting URL: [${url}]"

    Map params = [
        uri: url,
        timeout: timeoutSecs,
        contentType: "application/json",
        ignoreSSLIssues: true
    ]
    
    def authResult = [:]
    try {
        httpGet(params) { resp ->
            if (resp.status == 200 && resp.data) {
                authResult = resp.data
            }
        }
    } catch (Exception e) {
        logError "Bridge status check exception at ${url}: ${e.message}"
        authResult = [state: "OFFLINE", authenticated: false, lastError: e.message]
    }
    
    state.bridgeConnected = (authResult?.authenticated == true)

    // Monitoring diagnostics are a separate, fast local endpoint. They report
    // sensor association discovery and asynchronous live-state completion;
    // they do not trigger Amazon queries or alter device refresh schedules.
    try {
        String diagnosticsUrl = "http://${getBridgeIp()}:${getBridgePort()}/diagnostics"
        httpGet([uri: diagnosticsUrl, timeout: 2, contentType: "application/json", ignoreSSLIssues: true]) { diagResp ->
            if (diagResp.status == 200 && diagResp.data instanceof Map) {
                authResult.monitoringDiagnostics = diagResp.data
            } else {
                authResult.monitoringDiagnostics = [success: false, error: "HTTP ${diagResp.status}"]
            }
        }
    } catch (Exception diagError) {
        authResult.monitoringDiagnostics = [success: false, error: diagError.message]
        logDebug "Monitoring diagnostics endpoint unavailable: ${diagError.message}"
    }

    def statusDev = getChildDevice("ECHOS_SPEAK_SERVER_STATUS") ?: getChildDevices()?.find { it.typeName == "Echos Speak Server Status Tile Driver" }
    if (statusDev) {
        statusDev.parseServerStatusData(authResult)
    }

    return authResult
}

private Boolean testBridgeConnection() {
    def authData = safeFetchAuthStatusData()
    return (authData?.authenticated == true)
}

private void renderHealthCard(auth) {
    String stateStr = auth?.state ?: "OFFLINE"
    Boolean isAuth = auth?.authenticated == true

    String statusBadge = "⚪ UNKNOWN"
    String borderColor = "#7F8C8D"

    switch (stateStr) {
        case "AUTHENTICATED":
            statusBadge = "<span style='color:#27AE60; font-weight:bold;'>🟢 VALID</span>"
            borderColor = "#27AE60"
            break
        case "DEGRADED":
            statusBadge = "<span style='color:#F39C12; font-weight:bold;'>🟡 DEGRADED</span>"
            borderColor = "#F39C12"
            break
        case "AUTH_REQUIRED":
            statusBadge = "<span style='color:#C0392B; font-weight:bold;'>🔴 AUTH REQUIRED</span>"
            borderColor = "#C0392B"
            break
        default:
            statusBadge = "<span style='color:#7F8C8D; font-weight:bold;'>⚪ OFFLINE</span>"
            borderColor = "#7F8C8D"
            break
    }

    String lastValid = auth?.lastValidated ? parseIsoTimestamp(auth.lastValidated.toString()) : "Never"
    String ageStr = formatDuration(auth?.sessionAgeSeconds)
    String nextValStr = auth?.nextValidationSeconds != null ? "${Math.round(auth.nextValidationSeconds / 60)} min" : "N/A"
    String lastErr = auth?.lastError ?: "None"
    int activeChildCount = getActiveEchoDeviceCount()

    paragraph "<div style='background-color:#F8F9FA; border-left:5px solid ${borderColor}; padding:10px; border-radius:4px; font-size:12px; margin-bottom:10px;'>" +
              "<table style='width:100%; border-collapse:collapse; color:#333;'>" +
              "<tr><td style='padding:2px 0;'><b>Amazon Session Status:</b></td><td>${statusBadge}</td>" +
              "<td style='padding:2px 0;'><b>Session Age:</b></td><td>${ageStr}</td></tr>" +
              "<tr><td style='padding:2px 0;'><b>Last Amazon Check:</b></td><td>${lastValid}</td>" +
              "<td style='padding:2px 0;'><b>Next Check:</b></td><td>${nextValStr}</td></tr>" +
              "<tr><td style='padding:2px 0;'><b>Last Error:</b></td><td colspan='3' style='color:${auth?.lastError ? "#C0392B" : "#27AE60"};'>${lastErr}</td></tr>" +
              "</table>" +
              "<hr style='border:0; border-top:1px solid #E0E0E0; margin:6px 0;'/>" +
              "<b>Bridge:</b> <span style='color:${isAuth ? "#27AE60" : "#C0392B"}; font-weight:bold;'>${isAuth ? "ONLINE" : "OFFLINE"}</span> &nbsp;|&nbsp; " +
              "<b>Active Echo Devices:</b> <span style='color:#2980B9; font-weight:bold;'>${activeChildCount}</span>" +
              "</div>"
}

private String formatDuration(Object secondsObj) {
    if (secondsObj == null) return "Unknown"
    long sec = secondsObj.toString().toLong()
    long days = sec / 86400
    long hours = (sec % 86400) / 3600
    long mins = (sec % 3600) / 60

    if (days > 0) return "${days}d ${hours}h"
    if (hours > 0) return "${hours}h ${mins}m"
    return "${mins}m"
}

private String parseIsoTimestamp(String isoStr) {
    try {
        Date d = Date.parse("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", isoStr)
        TimeZone tz = location?.timeZone ?: TimeZone.getDefault()
        return d.format("MMM dd hh:mm a", tz)
    } catch (Exception e) {
        return isoStr
    }
}

Boolean sendBridgeCommand(String serialNumber, String command, Map payload = [:]) {
    Map acknowledgement = sendBridgeCommandDetailed(serialNumber, command, payload)
    return acknowledgement?.accepted == true
}

Map sendBridgeCommandDetailed(String serialNumber, String command, Map payload = [:]) {
    String url = "http://${getBridgeIp()}:${getBridgePort()}/api/command"
    logTrace "--> sendBridgeCommand() Initiated -> Serial: [${serialNumber}] | Cmd: [${command}] | Payload: ${payload}"

    Map bodyData = [
        serialNumber: serialNumber,
        command: command,
        payload: payload
    ]

    Map params = [
        uri: url,
        body: bodyData,
        timeout: 10,
        requestContentType: "application/json",
        contentType: "application/json",
        ignoreSSLIssues: true
    ]

    Map acknowledgement = [
        accepted: false,
        completed: false,
        statusCode: null,
        state: "not-sent",
        transactionId: null,
        error: null
    ]

    try {
        httpPostJson(params) { resp ->
            acknowledgement.statusCode = resp.status
            logDebug "<-- sendBridgeCommand() HTTP Acknowledgement Code: [${resp.status}]"

            if (resp.status in [200, 202]) {
                acknowledgement.accepted = true
                String cmdStatus = resp.data?.status ?: "completed"
                acknowledgement.state = cmdStatus
                acknowledgement.transactionId = resp.data?.transactionId ?: null
                acknowledgement.completed = !(cmdStatus in ["accepted", "pending"])

                if (!acknowledgement.completed) {
                    logDebug "[${serialNumber}] Command '${command}' accepted by bridge | Transaction: ${acknowledgement.transactionId ?: 'not-provided'} | State: ${cmdStatus.toUpperCase()}"

                    if (command in ["volume", "volumeUp", "volumeDown"]) {
                        // Volume remains asynchronous and its resulting state belongs to this Echo only.
                        queueTrailingDevicePlaybackRefresh(serialNumber)
                    }
                } else {
                    logDebug "Command '${command}' completed successfully for device [${serialNumber}] | Transaction: ${acknowledgement.transactionId ?: 'not-provided'}"
                }
            } else {
                acknowledgement.error = "HTTP ${resp.status}"
                logError "Command '${command}' failed for device [${serialNumber}] -> HTTP Status [${resp.status}]"
            }
        }
    } catch (Exception e) {
        acknowledgement.error = e.message
        logError "HTTP Post error sending command '${command}' to device [${serialNumber}]: ${e.message}"
    }

    logTrace "<-- sendBridgeCommand() Submission Exit | Accepted: ${acknowledgement.accepted} | State: ${acknowledgement.state} | Transaction: ${acknowledgement.transactionId ?: 'none'}"
    return acknowledgement
}

private void queueTrailingDevicePlaybackRefresh(String serialNumber) {
    if (!serialNumber) return

    List pending = state.pendingTrailingPlaybackRefreshes instanceof Collection
        ? state.pendingTrailingPlaybackRefreshes.collect { it.toString() }
        : []
    if (!pending.contains(serialNumber)) pending << serialNumber
    state.pendingTrailingPlaybackRefreshes = pending

    if (state.trailingPlaybackRefreshScheduled != true) {
        state.trailingPlaybackRefreshScheduled = true
        logDebug "Scheduling targeted trailing playback refresh in 5 seconds for [${serialNumber}]. Pending device count: ${pending.size()}"
        runIn(5, "scheduledTrailingDevicePlaybackRefresh", [overwrite: true])
    } else {
        logTrace "Coalesced trailing playback refresh for [${serialNumber}]. Pending device count: ${pending.size()}"
    }
}

void scheduledTrailingDevicePlaybackRefresh() {
    logTrace "[REFRESH FLOW][APP] --> scheduledTrailingDevicePlaybackRefresh START | Scope: QUEUED DEVICE(S)"
    List pending = state.pendingTrailingPlaybackRefreshes instanceof Collection
        ? state.pendingTrailingPlaybackRefreshes.collect { it.toString() }
        : []

    state.pendingTrailingPlaybackRefreshes = []
    state.trailingPlaybackRefreshScheduled = false

    if (!pending) {
        logTrace "[REFRESH FLOW][APP] <-- scheduledTrailingDevicePlaybackRefresh END | No pending device refreshes"
        return
    }

    logTrace "[REFRESH FLOW][APP] Scheduled trailing refresh dispatch | Scope: QUEUED DEVICE(S) | Count: ${pending.size()} | Devices: ${pending}"
    pending.each { serialNumber ->
        refreshDevicePlaybackState(serialNumber, "scheduledTrailingDevicePlaybackRefresh")
    }
    logTrace "[REFRESH FLOW][APP] <-- scheduledTrailingDevicePlaybackRefresh END | Processed: ${pending.size()}"
}

public void fetchDeviceFeatureState(String serialNumber) {
    if (!serialNumber) return

    if (state.inFlightFeatureStateFetches == null) state.inFlightFeatureStateFetches = [:]
    if (state.inFlightFeatureStateFetches[serialNumber]) {
        logTrace "fetchDeviceFeatureState(${serialNumber}) suppressed: Request/result cycle already in-flight."
        return
    }

    state.inFlightFeatureStateFetches[serialNumber] = true
    String url = "http://${getBridgeIp()}:${getBridgePort()}/api/command"
    Map bodyData = [serialNumber: serialNumber, command: "getDeviceFeatureState", payload: [serialNumber: serialNumber]]
    Map params = [uri: url, body: bodyData, timeout: 5, requestContentType: "application/json", contentType: "application/json", ignoreSSLIssues: true]

    logTrace "[REFRESH FLOW][HTTP] --> POST /api/command getDeviceFeatureState START | Device: ${serialNumber} | Timeout: ${params.timeout}s | Mode: asynchronous acknowledgement"
    try {
        httpPostJson(params) { resp ->
            logTrace "[REFRESH FLOW][HTTP] <-- POST /api/command getDeviceFeatureState ACK | Device: ${serialNumber} | HTTP: ${resp.status} | DataPresent: ${resp.data != null}"
            if (resp.status == 200 && resp.data) {
                Map ack = (resp.data.result instanceof Map) ? resp.data.result : resp.data
                if (ack.status == "pending") {
                    logInfo "Live feature-state request accepted by NAS; scheduling one completion retrieval | Device: ${serialNumber}"
                    runIn(45, "fetchDeviceFeatureStateResult", [data: [serialNumber: serialNumber], overwrite: true])
                } else if (ack.state instanceof Map) {
                    applyDeviceFeatureStateResult(serialNumber, ack)
                    state.inFlightFeatureStateFetches[serialNumber] = false
                } else {
                    logWarn "Live feature-state request returned unexpected acknowledgement | Device: ${serialNumber} | Status: ${ack.status}"
                    state.inFlightFeatureStateFetches[serialNumber] = false
                }
            } else {
                logWarn "Live feature-state request acknowledgement failed | Device: ${serialNumber} | HTTP: ${resp.status}"
                state.inFlightFeatureStateFetches[serialNumber] = false
            }
        }
    } catch (Exception e) {
        state.inFlightFeatureStateFetches[serialNumber] = false
        logError "POST /api/command getDeviceFeatureState ACK EXCEPTION | Device: ${serialNumber} | ${e.class.simpleName}: ${e.message}"
    }
}

public void fetchDeviceFeatureStateResult(Map data = [:]) {
    String serialNumber = data?.serialNumber?.toString()
    if (!serialNumber) return

    String url = "http://${getBridgeIp()}:${getBridgePort()}/api/command"
    Map bodyData = [serialNumber: serialNumber, command: "getDeviceFeatureStateResult", payload: [serialNumber: serialNumber]]
    Map params = [uri: url, body: bodyData, timeout: 5, requestContentType: "application/json", contentType: "application/json", ignoreSSLIssues: true]

    logTrace "[REFRESH FLOW][HTTP] --> POST /api/command getDeviceFeatureStateResult START | Device: ${serialNumber} | Timeout: ${params.timeout}s"
    try {
        httpPostJson(params) { resp ->
            if (resp.status == 200 && resp.data) {
                Map result = (resp.data.result instanceof Map) ? resp.data.result : resp.data
                if (result.status == "pending") {
                    logWarn "Live feature-state query remains pending at completion check; preserving current values | Device: ${serialNumber}"
                    state.inFlightFeatureStateFetches[serialNumber] = false
                } else if (result.state instanceof Map) {
                    applyDeviceFeatureStateResult(serialNumber, result)
                    state.inFlightFeatureStateFetches[serialNumber] = false
                } else {
                    logWarn "No completed live feature-state result available | Device: ${serialNumber} | Status: ${result.status}"
                    state.inFlightFeatureStateFetches[serialNumber] = false
                }
            } else {
                logWarn "Live feature-state result retrieval failed | Device: ${serialNumber} | HTTP: ${resp.status}"
                state.inFlightFeatureStateFetches[serialNumber] = false
            }
        }
    } catch (Exception e) {
        state.inFlightFeatureStateFetches[serialNumber] = false
        logError "POST /api/command getDeviceFeatureStateResult EXCEPTION | Device: ${serialNumber} | ${e.class.simpleName}: ${e.message}"
    }
}

private void applyDeviceFeatureStateResult(String serialNumber, Map result) {
    def child = getChildDevice(serialNumber)
    if (child && child.typeName == "Echos Speak Device W/Sensors") {
        child.parseDeviceFeatureState(result)
        String status = result.status ?: "COMPLETE"
        logInfo "Live feature-state result applied | Device: ${serialNumber} | Status: ${status} | Elapsed: ${result.elapsedMs ?: 'n/a'}ms | StateKeys: ${(result.state ?: [:]).keySet()} | ErrorKeys: ${(result.errors ?: [:]).keySet()}"
    } else {
        logWarn "Live feature-state result received but W/Sensors child no longer exists | Device: ${serialNumber}"
    }
}

public void fetchDeviceFeatures(String serialNumber) {
    if (!serialNumber) return

    if (state.inFlightFetches == null) state.inFlightFetches = [:]
    if (state.lastFeatureFetches == null) state.lastFeatureFetches = [:]

    long now = new Date().getTime()
    long lastFetch = (state.lastFeatureFetches[serialNumber] ?: 0L) as Long
    Boolean isInFlight = state.inFlightFetches[serialNumber] ?: false
    if (isInFlight) {
        logTrace "fetchDeviceFeatures(${serialNumber}) suppressed: Request already in-flight."
        return
    }
    if (now - lastFetch < 60000) {
        logTrace "fetchDeviceFeatures(${serialNumber}) suppressed: Last successful feature result was less than 60s ago."
        return
    }

    state.inFlightFetches[serialNumber] = true
    String url = "http://${getBridgeIp()}:${getBridgePort()}/api/command"
    Map bodyData = [serialNumber: serialNumber, command: "getDeviceFeaturesAsync", payload: [serialNumber: serialNumber]]
    Map params = [uri: url, body: bodyData, timeout: 5, requestContentType: "application/json", contentType: "application/json", ignoreSSLIssues: true]

    logTrace "[REFRESH FLOW][HTTP] --> POST /api/command getDeviceFeaturesAsync START | Device: ${serialNumber} | Timeout: ${params.timeout}s | Mode: asynchronous acknowledgement"
    try {
        httpPostJson(params) { resp ->
            if (resp.status == 200 && resp.data) {
                Map ack = (resp.data.result instanceof Map) ? resp.data.result : resp.data
                if (ack.status == "pending") {
                    logInfo "Full feature/capability request accepted by NAS; scheduling one completion retrieval | Device: ${serialNumber}"
                    runIn(45, "fetchDeviceFeaturesResult", [data: [serialNumber: serialNumber], overwrite: true])
                } else {
                    logWarn "Full feature request returned unexpected acknowledgement | Device: ${serialNumber} | Status: ${ack.status}"
                    state.inFlightFetches[serialNumber] = false
                }
            } else {
                logWarn "Full feature request acknowledgement failed | Device: ${serialNumber} | HTTP: ${resp.status}"
                state.inFlightFetches[serialNumber] = false
            }
        }
    } catch (Exception e) {
        state.inFlightFetches[serialNumber] = false
        logError "POST /api/command getDeviceFeaturesAsync EXCEPTION | Device: ${serialNumber} | ${e.class.simpleName}: ${e.message}"
    }
}

public void fetchDeviceFeaturesResult(Map data = [:]) {
    String serialNumber = data?.serialNumber?.toString()
    if (!serialNumber) return

    String url = "http://${getBridgeIp()}:${getBridgePort()}/api/command"
    Map bodyData = [serialNumber: serialNumber, command: "getDeviceFeaturesResult", payload: [serialNumber: serialNumber]]
    Map params = [uri: url, body: bodyData, timeout: 5, requestContentType: "application/json", contentType: "application/json", ignoreSSLIssues: true]

    logTrace "[REFRESH FLOW][HTTP] --> POST /api/command getDeviceFeaturesResult START | Device: ${serialNumber} | Timeout: ${params.timeout}s"
    try {
        httpPostJson(params) { resp ->
            state.inFlightFetches[serialNumber] = false
            if (resp.status == 200 && resp.data) {
                Map result = (resp.data.result instanceof Map) ? resp.data.result : resp.data
                if (result.status == "pending") {
                    logWarn "Full feature query still pending at one-shot result check; preserving existing capabilities and values | Device: ${serialNumber}"
                } else if (result.capabilities instanceof Map) {
                    state.lastFeatureFetches[serialNumber] = new Date().getTime()
                    def child = getChildDevice(serialNumber)
                    if (child) {
                        child.parseDeviceFeatures(result)
                        logDebug "Full feature/capability result applied | Device: ${serialNumber} | Status: ${result.status} | Elapsed: ${result.elapsedMs ?: 'n/a'}ms | CapabilityKeys: ${result.capabilities.keySet()} | ErrorKeys: ${(result.errors ?: [:]).keySet()}"
                        logInfo "Device scan complete | Device: ${child.displayName ?: serialNumber}"
                    } else {
                        logWarn "Full feature result received but child no longer exists | Device: ${serialNumber}"
                    }
                } else {
                    logWarn "Full feature result unavailable or invalid | Device: ${serialNumber} | Status: ${result.status}"
                }
            } else {
                logWarn "Full feature result retrieval failed | Device: ${serialNumber} | HTTP: ${resp.status}"
            }
        }
    } catch (Exception e) {
        state.inFlightFetches[serialNumber] = false
        logError "POST /api/command getDeviceFeaturesResult EXCEPTION | Device: ${serialNumber} | ${e.class.simpleName}: ${e.message}"
    }
}

public Map getManagedPhysicalEchoDevices() {
    updatePhysicalDevicesRegistryCache()
    return state.echosSpeakPhysicalDevices ?: [:]
}

public Map getManagedEchoDeviceInventory() {
    Map inventory = [:]

    List currentChildren = getChildDevices().findAll { 
        it.deviceNetworkId != "ECHOS_SPEAK_SERVER_STATUS" && 
        it.typeName != "Echos Speak Server Status Tile Driver" 
    }

    currentChildren.each { child ->
        Map cacheEntry = state.discoveredDeviceCache?.get(child.deviceNetworkId) ?: [:]
        String authoritativeFamily = cacheEntry.deviceFamily ?: child.currentValue("family") ?: child.getDataValue("family") ?: "ECHO"

        inventory[child.deviceNetworkId] = [
            dni: child.deviceNetworkId,
            hubitatId: child.id,
            displayName: child.displayName,
            driverType: child.typeName,
            family: authoritativeFamily?.toString()?.trim()?.toUpperCase()
        ]
    }

    return inventory
}

private void updatePhysicalDevicesRegistryCache() {
    Map physicalRegistry = [:]

    List currentChildren = getChildDevices().findAll { 
        it.deviceNetworkId != "ECHOS_SPEAK_SERVER_STATUS" && 
        it.typeName != "Echos Speak Server Status Tile Driver" 
    }

    currentChildren.each { child ->
        Map cacheEntry = state.discoveredDeviceCache?.get(child.deviceNetworkId) ?: [:]
        String authoritativeFamily = cacheEntry.deviceFamily ?: child.currentValue("family") ?: child.getDataValue("family") ?: "ECHO"
        String normalizedFamily = authoritativeFamily?.toString()?.trim()?.toUpperCase()

        if (normalizedFamily != "WHA") {
            physicalRegistry[child.deviceNetworkId] = [
                hubitatId: child.id,
                displayName: child.displayName,
                driverType: child.typeName,
                family: normalizedFamily
            ]
        }
    }

    state.echosSpeakPhysicalDevices = physicalRegistry
    logTrace "Updated state.echosSpeakPhysicalDevices registry cache -> ${physicalRegistry.size()} physical device(s) registered."
}

def appButtonHandler(btn) {
    String txId = getNextTxId()
    TimeZone tz = location?.timeZone ?: TimeZone.getDefault()
    String nowTime = new Date().format("hh:mm:ss a", tz)

    logInfo "=================== APP BUTTON CLICKED: [${btn}] (Tx: #${txId}) ==================="

    if (btn == "btnRefreshDevices") {
        logInfo "Clearing local cache and executing full sync with bridge..."
        state.discoveredDeviceCache = [:]
        state.lastFeatureFetches = [:]
        getRawAmazonEndpointMap(true)
        syncDeviceStates()

        def rawSelected = settings.selectedEchoes
        List<String> currentSelected = rawSelected
            ? (rawSelected instanceof Collection ? rawSelected.collect { it.toString() } : [rawSelected.toString()])
            : []
        currentSelected.each { dni -> fetchDeviceFeatures(dni) }

    } else if (btn == "btnTestBridge") {
        logInfo "Executing Bridge REST API ping test..."
        String targetIp = getBridgeIp()
        int targetPort = getBridgePort()
        String url = "http://${targetIp}:${targetPort}/api/devices"
        
        Map params = [
            uri: url,
            timeout: 3,
            contentType: "application/json",
            ignoreSSLIssues: true
        ]
        
        try {
            httpGet(params) { resp ->
                if (resp.status == 200) {
                    state.lastBridgeTestResult = "🟢 <b>Last Tested: ${nowTime}</b> — PASSED: Connected successfully to <code>http://${targetIp}:${targetPort}</code> (HTTP 200 OK)."
                    logInfo "Bridge REST API ping test PASSED (HTTP 200 OK)."
                } else {
                    state.lastBridgeTestResult = "🔴 <b>Last Tested: ${nowTime}</b> — FAILED: Server responded with HTTP ${resp.status}."
                    logWarn "Bridge REST API ping test FAILED (HTTP ${resp.status})."
                }
            }
        } catch (java.net.SocketTimeoutException e) {
            state.lastBridgeTestResult = "🔴 <b>Last Tested: ${nowTime}</b> — FAILED: Connection timed out attempting to reach <code>${targetIp}:${targetPort}</code>."
            logError "Bridge REST API ping test TIMEOUT: ${e.message}"
        } catch (Exception e) {
            state.lastBridgeTestResult = "🔴 <b>Last Tested: ${nowTime}</b> — FAILED: Unable to reach host <code>${targetIp}:${targetPort}</code> (${e.message})."
            logError "Bridge REST API ping test EXCEPTION: ${e.message}"
        }

    } else if (btn == "btnTestWatchdog") {
        logInfo "Executing Amazon Session & Watchdog status test..."
        String targetIp = getBridgeIp()
        int targetPort = getBridgePort()
        String url = "http://${targetIp}:${targetPort}/auth/status"
        
        Map params = [
            uri: url,
            timeout: 3,
            contentType: "application/json",
            ignoreSSLIssues: true
        ]
        
        try {
            httpGet(params) { resp ->
                if (resp.status == 200 && resp.data) {
                    Map authData = resp.data
                    Boolean isAuth = (authData?.authenticated == true)
                    String authState = authData?.state ?: "OFFLINE"
                    String lastErr = authData?.lastError ?: "None"

                    if (isAuth) {
                        state.lastWatchdogTestResult = "🟢 <b>Last Tested: ${nowTime}</b> — PASSED: Session State: <b>${authState}</b> | Last Verified: ${authData.lastValidated ? parseIsoTimestamp(authData.lastValidated.toString()) : 'Just Now'}."
                        logInfo "Amazon Session Watchdog test PASSED. State: ${authState}"
                    } else {
                        state.lastWatchdogTestResult = "🔴 <b>Last Tested: ${nowTime}</b> — FAILED: Session State: <b>${authState}</b> | Error: ${lastErr}."
                        logWarn "Amazon Session Watchdog test FAILED. State: ${authState} | Error: ${lastErr}"
                    }
                } else {
                    state.lastWatchdogTestResult = "🔴 <b>Last Tested: ${nowTime}</b> — FAILED: Server responded with HTTP ${resp.status}."
                    logWarn "Amazon Session Watchdog test FAILED (HTTP ${resp.status})."
                }
            }
        } catch (java.net.SocketTimeoutException e) {
            state.lastWatchdogTestResult = "🔴 <b>Last Tested: ${nowTime}</b> — FAILED: Connection timed out attempting to reach <code>${targetIp}:${targetPort}</code>."
            logError "Amazon Session Watchdog test TIMEOUT: ${e.message}"
        } catch (Exception e) {
            state.lastWatchdogTestResult = "🔴 <b>Last Tested: ${nowTime}</b> — FAILED: Exception reaching <code>${targetIp}:${targetPort}</code> (${e.message})."
            logError "Amazon Session Watchdog test EXCEPTION: ${e.message}"
        }
    }

    return mainPage()
}

private Boolean isFamilyAllowed(String family) {
    String fam = family?.toUpperCase() ?: "UNKNOWN"
    if (fam == "VOX") return false

    Boolean incEcho       = getSettingBool("catIncludeEchos", true)
    Boolean incShow       = getSettingBool("catIncludeShows", true)
    Boolean incFireTV     = getSettingBool("catIncludeFireTV", true)
    Boolean incTablets    = getSettingBool("catIncludeTablets", false)
    Boolean incAuto       = getSettingBool("catIncludeAuto", false)
    Boolean inc3rdParty   = getSettingBool("catInclude3rdParty", false)
    Boolean incWHA        = getSettingBool("catIncludeWHA", false)
    Boolean incApps       = getSettingBool("catIncludeApps", false)

    if (fam in ["ECHO", "ROOK"]) return incEcho
    if (fam in ["KNIGHT", "SHOW"]) return incShow
    if (fam in ["FIRE_TV", "AFT"]) return incFireTV
    if (fam in ["TABLET"]) return incTablets
    if (fam in ["AUTO"]) return incAuto
    if (fam in ["3RD_PARTY", "THIRD_PARTY"]) return inc3rdParty
    if (fam in ["WHA"]) return incWHA
    if (fam in ["REAVER", "APP", "SOFTWARE", "EVERYWHERE"]) return incApps

    return false
}

private Map getRawAmazonEndpointMap(Boolean isExplicitRefresh = false) {
    String url = "http://${getBridgeIp()}:${getBridgePort()}/api/devices"
    logTrace "--> getRawAmazonEndpointMap() Initiated -> Targeting URL: [${url}]"

    Map rawEndpoints = [:]
    Map cache = [:]
    Map params = [
        uri: url,
        timeout: 10,
        contentType: "application/json",
        ignoreSSLIssues: true
    ]

    Boolean fetchSuccess = false
    try {
        httpGet(params) { resp ->
            if (resp.status == 200 && resp.data instanceof Map && resp.data.containsKey("devices")) {
                fetchSuccess = true
                state.bridgeConnected = true
                
                List deviceList = (resp.data.devices instanceof List) ? resp.data.devices : []
                deviceList.each { dev ->
                    String sNum = dev.serialNumber?.toString()
                    String fam = dev.deviceFamily?.toString()?.toUpperCase() ?: "UNKNOWN"
                    String name = dev.accountName ?: dev.deviceName ?: dev.label ?: "Echo Device (${sNum})"
                    List caps = (dev.capabilities instanceof List) ? dev.capabilities.collect { it.toString() } : []

                    if (sNum) {
                        if (fam == "VOX") return

                        if (maskedAmazonEndpoints.containsKey(sNum)) {
                            String maskMsg = "Masking Amazon bug endpoint: ${name} [${sNum}] (${fam})"
                            if (isExplicitRefresh) {
                                logWarn maskMsg
                            } else {
                                logTrace maskMsg
                            }
                            return
                        }

                        if (fam == "WHA") {
                            def members = dev.clusterMembers
                            int count = (members instanceof List) ? members.size() : (members != null ? 1 : 0)
                            logDebug "WHA Device Cached [${name} | S/N: ${sNum}]: clusterMembers received = ${members != null} (${count} member(s) cached)"
                        }

                        cache[sNum] = [
                            accountName: name,
                            deviceFamily: fam,
                            deviceType: dev.deviceType?.toString() ?: "UNKNOWN",
                            deviceStyle: dev.deviceStyle?.toString() ?: "UNKNOWN",
                            generation: dev.generation?.toString() ?: "",
                            softwareVer: dev.softwareVersion?.toString() ?: "",
                            capabilities: caps,
                            clusterMembers: dev.clusterMembers,

                            currentVolume: dev.currentVolume,
                            volume: dev.volume,

                            volumeCommandId: dev.volumeCommandId,
                            volumeCommandState: dev.volumeCommandState,
                            volumeCommandTarget: dev.volumeCommandTarget,
                            volumeCommandError: dev.volumeCommandError
                        ]

                        rawEndpoints[sNum] = [
                            accountName: name,
                            deviceFamily: fam,
                            capabilities: caps
                        ]
                    }
                }
                state.discoveredDeviceCache = cache
            }
        }
    } catch (Exception e) {
        logError "Failed to fetch raw device map from bridge: ${e.message}"
        state.bridgeConnected = false
        return null
    }

    if (!fetchSuccess) {
        logWarn "getRawAmazonEndpointMap() HTTP request failed or yielded non-200 status."
        state.bridgeConnected = false
        return null
    }

    return rawEndpoints
}

private Map getDiscoveredDeviceMap() {
    Map rawMap = getRawAmazonEndpointMap()
    if (rawMap == null) return [:]
    Map devices = [:]

    rawMap.each { sNum, dev ->
        String fam = dev.deviceFamily?.toString()?.toUpperCase() ?: "UNKNOWN"
        String name = dev.accountName ?: "Echo Device (${sNum})"
        List caps = dev.capabilities ?: []

        if (isFamilyAllowed(fam)) {
            Boolean hasTemperature = caps.contains("TEMPERATURE_SENSOR") || caps.contains("TEMPERATURE")
            Boolean hasMotion      = caps.contains("MOTION_DETECTION") || caps.contains("MOTION")
            Boolean hasDisplay     = caps.contains("DISPLAY") || caps.contains("DISPLAY_POWER") || caps.contains("DISPLAY_BRIGHTNESS") || caps.contains("ADAPTIVE_BRIGHTNESS")
            Boolean hasExtended    = hasTemperature || hasMotion || hasDisplay

            devices[sNum] = "${name} (${fam}) ${hasExtended ? '[Sensors/Display]' : '[Standard]'}"
            logDebug "Discovered Device Endpoint (Filtered UI): ${name} [${sNum}] | Family: ${fam} | Extended: ${hasExtended}"
        }
    }

    return devices
}

private void syncChildDevices() {
    def rawSelected = settings.selectedEchoes
    List<String> selected = rawSelected
        ? (rawSelected instanceof Collection 
            ? rawSelected.collect { it.toString() } 
            : [rawSelected.toString()])
        : []

    List currentChildren = getChildDevices().findAll { 
        it.deviceNetworkId != "ECHOS_SPEAK_SERVER_STATUS" && 
        it.typeName != "Echos Speak Server Status Tile Driver" 
    }

    currentChildren.each { child ->
        if (!selected.contains(child.deviceNetworkId)) {
            logWarn "Removing unselected child device: ${child.displayName} [${child.deviceNetworkId}]"
            deleteChildDevice(child.deviceNetworkId)
        }
    }

    selected.each { dni ->
        def existing = getChildDevice(dni)
        Map devData = state.discoveredDeviceCache?.get(dni) ?: [:]
        List rawCapabilities = (devData.capabilities instanceof List) ? devData.capabilities : []

        Boolean hasTemperature = rawCapabilities.contains("TEMPERATURE_SENSOR") || rawCapabilities.contains("TEMPERATURE")
        Boolean hasMotion      = rawCapabilities.contains("MOTION_DETECTION") || rawCapabilities.contains("MOTION")
        Boolean hasDisplay     = rawCapabilities.contains("DISPLAY") || rawCapabilities.contains("DISPLAY_POWER") || rawCapabilities.contains("DISPLAY_BRIGHTNESS") || rawCapabilities.contains("ADAPTIVE_BRIGHTNESS")
        Boolean useSensorDriver = hasTemperature || hasMotion || hasDisplay

        if (existing) {
            Boolean isStandardDriver = existing.typeName in ["Echos Speak Device Standard", "Echos Speak Advanced Standard Device"]
            if (isStandardDriver && useSensorDriver) {
                logWarn "MISMATCH DETECTED: Child device '${existing.displayName}' [${dni}] is assigned 'Standard' driver but possesses extended display/sensor capabilities on bridge!"
            }
        } else {
            String devName = devData.accountName ?: "Echo Device (${dni})"
            String driverName = useSensorDriver
                ? "Echos Speak Device W/Sensors"
                : "Echos Speak Device Standard"

            logInfo "Creating child device [${devName}] (${dni}) using driver: ${driverName} (Extended Capabilities: ${useSensorDriver})"
            
            try {
                addChildDevice(
                    "jshimota",
                    driverName,
                    dni,
                    [label: devName, isComponent: false]
                )
                fetchDeviceFeatures(dni)
            } catch (Exception e) {
                logError "Failed to create child device [${dni}] with driver '${driverName}': ${e.message}"
            }
        }
    }

    syncDeviceStates()
}

public Boolean syncDeviceStates() {
    logTrace "[REFRESH FLOW][APP] --> syncDeviceStates START | Scope: INVENTORY RECONCILIATION + TARGETED FLEET PLAYBACK"
    Boolean inventorySuccess = reconcileDeviceInventory()
    if (!inventorySuccess) {
        logError "[REFRESH FLOW][APP] syncDeviceStates ABORT | Inventory reconciliation failed; fleet playback refresh skipped"
        return false
    }

    Map playbackResult = refreshFleetPlaybackStates()
    logTrace "[REFRESH FLOW][APP] <-- syncDeviceStates END | InventorySuccess: ${inventorySuccess} | PlaybackRequested: ${playbackResult.requested} | PlaybackIssued: ${playbackResult.issued} | PlaybackFailed: ${playbackResult.failed}"
    // Preserve the established syncDeviceStates() return contract: a successful
    // inventory reconciliation remains successful even if an individual
    // playback request fails. Per-device failures remain visible in logs.
    return true
}

/**
 * Fleet-wide inventory operation only. This method performs Amazon endpoint
 * discovery and Hubitat child reconciliation, but does not retrieve playback
 * state. It is intentionally separate from refreshFleetPlaybackStates().
 */
public Boolean reconcileDeviceInventory() {
    logTrace "[REFRESH FLOW][APP] --> reconcileDeviceInventory START | Scope: FULL FLEET INVENTORY ONLY"

    // Refresh server authentication telemetry independently of device reconciliation.
    safeFetchAuthStatusData()
    
    Map rawAmazonEndpointMap = getRawAmazonEndpointMap()
    
    if (rawAmazonEndpointMap == null) {
        logError "[REFRESH FLOW][APP] reconcileDeviceInventory ABORT | Scope: FULL FLEET INVENTORY | Reason: endpoint discovery failed; children preserved"
        return false
    }

    Set<String> validAmazonDnis = rawAmazonEndpointMap.keySet()

    def rawSelected = settings.selectedEchoes
    List<String> currentSelected = rawSelected
        ? (rawSelected instanceof Collection ? rawSelected.collect { it.toString() } : [rawSelected.toString()])
        : []

    List<String> reconciledSelected = currentSelected.findAll { dni -> validAmazonDnis.contains(dni) }
    
    if (currentSelected.size() != reconciledSelected.size()) {
        List<String> removedDnis = currentSelected - reconciledSelected
        logWarn "Amazon Endpoint Reconciliation: Stripping deleted, invalid, or masked device DNIs from settings.selectedEchoes: ${removedDnis}"
        app.updateSetting("selectedEchoes", [type: "enum", value: reconciledSelected])
    }

    List currentChildren = getChildDevices().findAll { 
        it.deviceNetworkId != "ECHOS_SPEAK_SERVER_STATUS" && 
        it.typeName != "Echos Speak Server Status Tile Driver" 
    }

    currentChildren.each { child ->
        if (!validAmazonDnis.contains(child.deviceNetworkId) || !reconciledSelected.contains(child.deviceNetworkId)) {
            logWarn "Deleting orphaned Hubitat child device no longer on Amazon server: ${child.displayName} [${child.deviceNetworkId}]"
            deleteChildDevice(child.deviceNetworkId)
        }
    }

    reconciledSelected.each { dni ->
        def child = getChildDevice(dni)
        Map devData = state.discoveredDeviceCache?.get(dni) ?: [:]

        if (child && devData) {
            logTrace "[REFRESH FLOW][APP] reconcileDeviceInventory applying cached metadata only | Device: ${dni}"
            child.parseDeviceData(devData)
        }
    }

    updatePhysicalDevicesRegistryCache()
    updateAppLabel()
    logTrace "[REFRESH FLOW][APP] <-- reconcileDeviceInventory END | Scope: FULL FLEET INVENTORY ONLY | DevicesProcessed: ${reconciledSelected.size()} | Success: true"
    return true
}


void disableDebugLogging() {
    if (getSettingBool("logDebugEnable", false)) {
        logWarn "30 minutes have elapsed. Automatically disabling debug logging."
        app.updateSetting("logDebugEnable", [type: "bool", value: false])
    }
}

private void logMessage(String level, String msg) {
    String lowerLevel = level?.toLowerCase() ?: "info"
    String appLabel = (lowerLevel in ["info", "warn"]) ? "Echos Speak Device Manager" : (app.label ?: app.name ?: "Echos Speak Device Manager")

    String settingKey = "log${lowerLevel.capitalize()}Enable"
    Boolean defaultEnabled = (lowerLevel in ["info", "warn", "error"])

    if (getSettingBool(settingKey, defaultEnabled)) {
        log."${lowerLevel}" "${appLabel}: ${msg}"
    }
}

private void logInfo(String msg)  { logMessage("info", msg) }
private void logDebug(String msg) { logMessage("debug", msg) }
private void logTrace(String msg) { logMessage("trace", msg) }
private void logWarn(String msg)  { logMessage("warn", msg) }
private void logError(String msg) { logMessage("error", msg) }

private Boolean getSettingBool(String key, Boolean defaultVal = false) {
    def val = settings[key]
    if (val == null) return defaultVal
    if (val instanceof Boolean) return val
    return val.toString().toBoolean()
}