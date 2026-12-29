/**
 * Echos Speak Server Status Tile Driver
 * Device Driver for Hubitat Elevation
 *
 * Purpose:
 * Custom driver for monitoring Echos Speak Node.js / Docker bridge authentication health, watchdog interval, 
 * session age, and generating compact HTML tile output for HD+ Dashboard display.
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
 * v4.3.2    12/14/26    jshimota    Last Sensor Query Identity: Consume liveFeatureState.lastSerialNumber from NAS diagnostics, expose it as liveStateLastSerialNumber, and display the last queried Echo alongside query status; relabel Live State to Last Sensor Query to distinguish an individual query result from overall server health.
 * v4.3.1    11/26/26    jshimota    Tile Focus & Live Query Metrics: Removed sensor-map and mapping-count rows from the visible tile; removed redundant map-update/state-completion row; normalized live-state status, elapsedMs, and completedAt result fields with legacy-name fallbacks; use explicit unavailable values rather than misleading defaults.
 * v4.3.0    11/23/26    jshimota    Expanded Operational Monitoring: Added sensor association cache counts, discovery timestamp, asynchronous live-state status, pending count, query duration, completion timestamp, and diagnostic error visibility.
 * v4.2.3    10/30/26    jshimota    Header & Row Order: Moved the authentication green status icon after the status text; moved Domain/Bridge row above Session Age/Next Check.
 * v4.2.2    10/30/26    jshimota    Tile Row Alignment: Watchdog shares the IP row; Bridge shares the Domain row; Updated and Last Validated are aligned on one footer line.
 * v4.2.1    10/30/26    jshimota    Tile Header & Status Layout: Fixed title at 1em; moved IP, Bridge, and Watchdog below header divider; placed Bridge and Watchdog on separate lines; standardized status/telemetry text to the Updated row size; increased Last Validated footer size to 0.80em.
 * v4.2.0    10/20/26    jshimota    Responsive Layout & Strict EM Refactor: Updated outer wrapper to flex column (min-height: 100%), purged all px/rem units, added strict sanitizeFontSize helper (0.1..3.0em range), and adjusted typography scales (Header: 1.35em, Body: 0.95em, Footer: 0.70em) for visual parity with MEM and Mode Status tiles.
 * v4.1.2    10/11/26    jshimota    Timestamp UTC Parsing Fix: Corrected parseIsoTimestamp ISO 8601 UTC parser to properly convert server Z timestamps into hub local time (PDT). Added instant local time stamp refresh to revalidateSession().
 * v4.1.1    10/11/26    jshimota    Tile Height & Row Stretch Refactor: Added full-height flex column wrapper (height:100%) and added 3rd telemetry row (Amazon Domain & Last Updated) to eliminate empty vertical space and fill the tile bounding box identically to adjacent tiles.
 * v4.1.0    10/11/26    jshimota    Tile Refactor & Borderless Flexbox Engine: Removed green left-border accent bar for a flush dark card design. Upgraded HTML tile layout using responsive flexbox and relative em units to optimal space usage on HD+ dashboards.
 * v4.0.0    09/30/26    jshimota    Version baseline alignment to 4.0.0 across suite. Updated parent method binding to public getBridgeIpAddress() to establish clean API boundary.
 * v3.8.1    09/30/26    jshimota    Dynamic amazonDomain parsing and log demotion tuning. Demoted routine refresh calls to debug.
 * v3.8.0    09/30/26    jshimota    Promoted version baseline to 3.8.0 across the Echos Speak suite. Aligned trace demarcation and logging formats.
 * v1.1.0    09/15/26    jshimota    Aligned versioning and updated parent callback hooks for refresh and session revalidation.
 * v1.0.9    09/12/26    jshimota    Centered Last Validated footer row in htmlTile and scaled text down by 10%.
 * v1.0.8    09/12/26    jshimota    Redesigned htmlTile to include Server IP sub-header, Bridge/Watchdog green dots, restored Last Validated footer, and updated labels to Session Age / Next Check: ~.
 * v1.0.7    09/12/26    jshimota    Re-architected htmlTile layout with relative em units, added tileFontSize preference input, and fixed HD+ tile wrapping overflow.
 * v1.0.6    09/12/26    jshimota    Aligned driver definition name to Echos Speak Server Status Tile Driver and updated version tracking.
 * v1.0.5    09/12/26    jshimota    Added lastUpdated attribute to track exact tile refresh timestamp and incorporated it into tile HTML outputs.
 * v1.0.4    09/12/26    jshimota    Removed unused htmlAlt attribute to streamline driver execution and reduce attribute overhead.
 * v1.0.3    09/12/26    jshimota    Restored full legacy attribute suite (csrf, cookieData, amazonDomain, etc.) and enhanced responsive minimal CSS HTML tile output for HD+ Dashboards.
 * v1.0.2    09/12/26    jshimota    Re-architected HTML table builder to match ES Tile Custom template styling, removed obsolete 127.0.0.1 app scraping routines, and bound metrics directly to Node.js Watchdog payload.
 * v1.0.1    09/12/26    jshimota    Renamed driver to Echos Speak Server Status Tile Driver, aligned version tracking, and added trace log version demarcation.
 * v1.0.0    09/12/26    jshimota    Initial release of dedicated server status child device driver.
 **/

static String version() { return '4.3.2' }
def timeStamp() { return "2026/12/14 10:30 AM" }

import groovy.transform.Field

@Field static final String okSymFLD    = "\u2713"
@Field static final String notOkSymFLD = "<span style='color:red'>\u2715</span>"

metadata {
    definition (
        name: "Echos Speak Server Status Tile Driver",
        namespace: "jshimota",
        author: "James Shimota",
        importUrl: "https://raw.githubusercontent.com/jshimota01/hubitat/main/Drivers/echos_speak_server_status_tile_driver/echos_speak_server_status_tile_driver.groovy"
    ) {
        capability "Actuator"
        capability "Refresh"
        capability "Sensor"

        // Explicit Device Commands
        command "refresh"
        command "refreshHTML"
        command "revalidateSession"

        // Core Attributes (HD+ Dashboard & Rule Machine Integration)
        attribute "amazonDomain", "string"
        attribute "authStatus", "string"
        attribute "bridgeStatus", "string"
        attribute "cookieData", "string"
        attribute "csrf", "string"
        attribute "lastError", "string"
        attribute "lastUpdated", "string"
        attribute "lastValidated", "string"
        attribute "nextValidation", "string"
        attribute "serverIp", "string"
        attribute "serverLocation", "string"
        attribute "sessionAge", "string"
        attribute "nasServerVersion", "string"
        attribute "sensorCacheStatus", "string"
        attribute "sensorCacheUpdated", "string"
        attribute "sensorMappedEchoes", "string"
        attribute "sensorTemperatureEntities", "string"
        attribute "sensorMotionEntities", "string"
        attribute "liveStateStatus", "string"
        attribute "liveStateLastSerialNumber", "string"
        attribute "liveStatePending", "string"
        attribute "liveStateLastCompleted", "string"
        attribute "liveStateDuration", "string"
        attribute "liveStateError", "string"
        
        // Formatted HTML Tile Output Attributes
        attribute "html", "string"
        attribute "htmlTile", "string"
    }

    preferences {
        input name: "prefBodyFontSize", type: "text", title: "<b>Tile Telemetry Font Scale (EM / Base 1.0 = 100%)</b>", description: "Numeric relative EM scale for session age, domain, and checks (Default: 0.95 = 0.95em)", defaultValue: "0.95", required: true

        input name: "logInfoEnable", type: "bool", title: "Logging - Enable Info Logging", description: "Enable to output normal activity to log<br>Default: <b>On</b>", defaultValue: true, required: true
        input name: "logErrorEnable", type: "bool", title: "Logging - Enable Error Logging", description: "Enable to output error activity to log<br>Default: <b>On</b>", defaultValue: true, required: true
        input name: "logWarnEnable", type: "bool", title: "Logging - Enable Warning Logging", description: "Enable to output warning activity to log<br>Default: <b>On</b>", defaultValue: true, required: true
        input name: "logDebugEnable", type: "bool", title: "Logging - Enable Debug Logging", description: "Enable to output debugging activity to log<br>Default: <b>Off</b><br>(Is turned on for 30 minutes after Initialized or first installed)", defaultValue: false, required: true
        input name: "logTraceEnable", type: "bool", title: "Logging - Enable Detailed Trace Logging", description: "Enable to output tracing activity to log<br>Default: <b>Off</b>", defaultValue: false, required: true
    }
}

// Single-Shot Version Demarcation Trace Logging Helper Routine
private void checkAndLogVersionDemarcation() {
    String currentVer = version()
    if (state.driverVersion != currentVer) {
        logTrace "=================== DRIVER VERSION UPDATE: v${currentVer} (${timeStamp()}) ==================="
        state.driverVersion = currentVer
    }
}

/* =========================================================================================
   DRIVER LIFECYCLE ROUTINES
   ========================================================================================= */

void installed() {
    checkAndLogVersionDemarcation()
    logInfo "Installing driver v${version()} (${timeStamp()})..."
    initialize(true)
}

void updated() {
    checkAndLogVersionDemarcation()
    logInfo "Preferences updated"
    initialize(false)
    refresh()
}

private void initialize(Boolean isInstall = false) {
    checkAndLogVersionDemarcation()
    unschedule("disableDebugLogging")

    if (isInstall) {
        device.updateSetting("logDebugEnable", [type: "bool", value: true])
        logInfo "Debug logging enabled for 30 minutes."
        runIn(1800, "disableDebugLogging")
    } else if (getSettingBool("logDebugEnable", false)) {
        logInfo "Debug logging active. Automatic turn-off scheduled."
        runIn(1800, "disableDebugLogging", [overwrite: false])
    } else {
        unschedule("disableDebugLogging")
    }
}

/* =========================================================================================
   COMMAND IMPLEMENTATIONS
   ========================================================================================= */

void refresh() {
    logDebug "refresh() requested from Server Status Tile device"
    parent?.refreshServerStatusData()
}

void refreshHTML() {
    logDebug "Executing refreshHTML()..."
    refresh()
}

void revalidateSession() {
    logInfo "Manual session revalidation trigger requested..."
    TimeZone tz = location?.timeZone ?: TimeZone.getDefault()
    String nowLocal = new Date().format("MMM dd hh:mm a", tz)
    updateAttribute("lastValidated", nowLocal)
    parent?.forceServerSessionRevalidation()
}

/* =========================================================================================
   PARENT DATA PARSER & RESPONSIVE HTML TILE BUILDERS
   ========================================================================================= */

private String sanitizeFontSize(Object inputVal, String defaultVal) {
    if (!inputVal) return defaultVal
    String trimmed = inputVal.toString().trim().toLowerCase()
    
    // Strict Regex: Pure decimal or integer number with optional 'em' suffix
    def match = (trimmed =~ /^([0-9]+(?:\.[0-9]+)?)(?:em)?$/)
    if (match.matches()) {
        try {
            BigDecimal num = match[0][1].toBigDecimal()
            if (num >= 0.1g && num <= 3.0g) {
                // Strip trailing zeros cleanly (e.g., 1.20 -> 1.2em, 3.0 -> 3em)
                String formatted = num.stripTrailingZeros().toPlainString()
                return "${formatted}em"
            }
        } catch (Exception e) {
            // Fall back on parse failure
        }
    }
    return defaultVal
}

void parseServerStatusData(Map statusData) {
    if (!statusData) return
    logTrace "--> parseServerStatusData() Processing server metrics"

    String rawState = statusData.state ?: "OFFLINE"
    Boolean isAuth = (statusData.authenticated == true)
    String bridgeState = isAuth ? "online" : "offline"
    String lastErr = statusData.lastError ?: "None"
    String lastValid = statusData.lastValidated ? parseIsoTimestamp(statusData.lastValidated) : "Never"
    String ageStr = formatDuration(statusData.sessionAgeSeconds)
    String nextValStr = statusData.nextValidationSeconds != null ? "~${Math.round(statusData.nextValidationSeconds / 60)}m" : "N/A"
    String domainVal = statusData.amazonDomain ?: statusData.domain ?: "amazon.com"

    Map diagnostics = (statusData.monitoringDiagnostics instanceof Map) ? statusData.monitoringDiagnostics : [:]
    Map liveState = (diagnostics.liveFeatureState instanceof Map) ? diagnostics.liveFeatureState :
                    ((statusData.liveFeatureState instanceof Map) ? statusData.liveFeatureState : [:])
    String nasVersion = diagnostics.serverVersion ?: "Unknown"

    // Accept both the diagnostic snapshot's last* names and the names returned
    // by the asynchronous feature-query result itself.
    String featureStatus = (liveState.lastStatus ?: liveState.status ?: "NO DATA").toString().toUpperCase()
    String featureSerialNumber = liveState.lastSerialNumber ? liveState.lastSerialNumber.toString() : "—"
    String featurePending = liveState.pendingCount != null ? liveState.pendingCount.toString() : "—"
    Object elapsedValue = liveState.lastElapsedMs != null ? liveState.lastElapsedMs : liveState.elapsedMs
    String featureDuration = elapsedValue != null ? formatElapsedMillis(elapsedValue) : "—"
    Object completedValue = liveState.lastCompletedAt ?: liveState.completedAt
    String featureCompleted = completedValue ? parseIsoTimestamp(completedValue.toString()) : "—"
    String featureError = liveState.lastError ?: liveState.error ?: (diagnostics.success == false ? (diagnostics.error ?: "Diagnostics unavailable") : "None")

    updateAttribute("nasServerVersion", nasVersion)
    updateAttribute("liveStateStatus", featureStatus)
    updateAttribute("liveStateLastSerialNumber", featureSerialNumber)
    updateAttribute("liveStatePending", featurePending)
    updateAttribute("liveStateLastCompleted", featureCompleted)
    updateAttribute("liveStateDuration", featureDuration)
    updateAttribute("liveStateError", featureError)
    
    // Explicit public method interface call on Parent App
    String serverIpVal = parent?.getBridgeIpAddress() ?: "192.168.1.12"
    
    // Format Current Refresh Timestamp
    TimeZone tz = location?.timeZone ?: TimeZone.getDefault()
    String nowFormatted = new Date().format("hh:mm a", tz)

    // Populate Core HD+ & Rule Machine Attributes
    updateAttribute("amazonDomain", domainVal)
    updateAttribute("authStatus", rawState)
    updateAttribute("bridgeStatus", bridgeState)
    updateAttribute("cookieData", isAuth ? "true" : "false")
    updateAttribute("csrf", isAuth ? "true" : "false")
    updateAttribute("lastError", lastErr)
    updateAttribute("lastUpdated", nowFormatted)
    updateAttribute("lastValidated", lastValid)
    updateAttribute("nextValidation", nextValStr)
    updateAttribute("serverIp", serverIpVal)
    updateAttribute("serverLocation", "Local Synology NAS")
    updateAttribute("sessionAge", ageStr)

    // Resolve EM Font Size Multipliers
    String hSize = "1em"
    String bSize = sanitizeFontSize(settings.prefBodyFontSize, "0.95em")
    String fSize = "0.80em"

    // Responsive Color & Dot Indicators
    String badgeColor = "#7F8C8D"
    String statusIcon = "🟢"
    String bridgeDot  = isAuth ? "🟢" : "🔴"
    String watchdogDot = (rawState == "AUTHENTICATED") ? "🟢" : (rawState == "DEGRADED" ? "🟡" : "🔴")

    switch (rawState) {
        case "AUTHENTICATED":
            badgeColor = "#27AE60"
            statusIcon = "🟢"
            break
        case "DEGRADED":
            badgeColor = "#F39C12"
            statusIcon = "🟡"
            break
        case "AUTH_REQUIRED":
            badgeColor = "#C0392B"
            statusIcon = "🔴"
            break
    }

    // Fully Responsive HD+ Dashboard HTML Tile Output (htmlTile)
    StringBuilder sb = new StringBuilder()

    // Outer Container: Flex column layout matching MEM and Mode Status tiles
    sb.append("<div style='background-color:#1e242a; color:#ffffff; padding:0.6em 0.8em; border-radius:0.4em; font-family:-apple-system,BlinkMacSystemFont,Segoe UI,Roboto,sans-serif; box-sizing:border-box; width:100%; min-height:100%; display:flex; flex-direction:column; justify-content:space-between; gap:0.4em; overflow:hidden;'>")

    // Inner Top Flex Group (Header + Status + Telemetry Rows)
    sb.append("<div style='display:flex; flex-direction:column; gap:0.4em; width:100%;'>")

    // Header Row: Device Title and Authentication Status
    sb.append("<div style='display:flex; justify-content:space-between; align-items:flex-start; border-bottom:0.05em solid rgba(255,255,255,0.12); padding-bottom:0.4em;'>")
    sb.append("<div style='font-size:").append(hSize).append("; font-weight:700; color:#3498DB; white-space:nowrap;'>Echos Speak Server</div>")
    sb.append("<div style='font-size:").append(bSize).append("; font-weight:700; color:").append(badgeColor).append("; white-space:nowrap; text-align:right;'>").append(rawState).append(" ").append(statusIcon).append("</div>")
    sb.append("</div>")

    // Proxy IP and Watchdog share one row below the header divider.
    sb.append("<div style='display:flex; justify-content:space-between; align-items:center; gap:0.4em; font-size:").append(bSize).append("; line-height:1.2em; color:#a0aab2; white-space:nowrap;'>")
    sb.append("<div>IP: <span style='color:#ffffff;'>").append(serverIpVal).append("</span> &nbsp; <span>NAS v").append(nasVersion).append("</span></div>")
    sb.append("<div>Watchdog: ").append(watchdogDot).append("</div>")
    sb.append("</div>")

    // Domain and Bridge share one row, positioned above Session Age.
    sb.append("<div style='display:flex; justify-content:space-between; align-items:center; gap:0.4em; color:#a0aab2; font-size:").append(bSize).append("; line-height:1.2em; white-space:nowrap;'>")
    sb.append("<div><b>Domain:</b> <span style='color:#ffffff;'>").append(domainVal).append("</span></div>")
    sb.append("<div>Bridge: ").append(bridgeDot).append("</div>")
    sb.append("</div>")

    // Session Age and Next Check share the row below Domain.
    sb.append("<div style='display:flex; justify-content:space-between; gap:0.4em; color:#a0aab2; font-size:").append(bSize).append("; line-height:1.2em;'>")
    sb.append("<div style='white-space:nowrap;'><b>Session Age:</b> <span style='color:#ffffff;'>").append(ageStr).append("</span></div>")
    sb.append("<div style='white-space:nowrap;'><b>Next Check:</b> <span style='color:#ffffff;'>").append(nextValStr).append("</span></div>")
    sb.append("</div>")

    // The latest individual sensor query is distinct from overall bridge/server health.
    String featureColor = (featureStatus == "COMPLETE") ? "#2ecc71" : ((featureStatus in ["PENDING", "PARTIAL"]) ? "#f39c12" : ((featureStatus == "FAILED") ? "#e74c3c" : "#a0aab2"))
    sb.append("<div style='display:flex; justify-content:space-between; gap:0.4em; color:#a0aab2; font-size:").append(bSize).append("; line-height:1.2em;'>")
    sb.append("<div><b>Last Sensor Query:</b> <span style='color:").append(featureColor).append(";'>").append(featureStatus).append("</span> &nbsp; <b>Echo:</b> <span style='color:#ffffff;'>").append(featureSerialNumber).append("</span></div>")
    sb.append("<div><b>Pending:</b> <span style='color:#ffffff;'>").append(featurePending).append("</span> &nbsp; <b>Query:</b> <span style='color:#ffffff;'>").append(featureDuration).append("</span></div>")
    sb.append("</div>")

    sb.append("</div>") // Close Inner Top Flex Group

    // Single-line footer: Updated and Last Validated.
    sb.append("<div style='display:flex; justify-content:space-between; align-items:center; gap:0.4em; border-top:0.05em solid rgba(255,255,255,0.05); padding-top:0.3em; font-size:").append(fSize).append("; color:#808c96; white-space:nowrap;'>")
    sb.append("<span><b>Updated:</b> ").append(nowFormatted).append("</span>")
    sb.append("<span><b>Last Validated:</b> ").append(lastValid).append("</span>")
    sb.append("</div>")
    if (lastErr != "None") {
        sb.append("<div style='color:#E74C3C; font-size:").append(fSize).append("; font-weight:600; white-space:nowrap; overflow:hidden; text-overflow:ellipsis; text-align:center;'>⚠️ ").append(lastErr).append("</div>")
    }
    if (featureError != "None" && featureError) {
        sb.append("<div style='color:#F39C12; font-size:").append(fSize).append("; font-weight:600; white-space:nowrap; overflow:hidden; text-overflow:ellipsis; text-align:center;'>Sensor: ").append(featureError).append("</div>")
    }

    sb.append("</div>") // Close Outer Flex Container

    updateAttribute("htmlTile", sb.toString())

    // Build Standard Table Output (html)
    String authSymbol = isAuth ? okSymFLD : notOkSymFLD
    String bridgeSymbol = isAuth ? okSymFLD : notOkSymFLD
    String watchdogSymbol = (rawState == "AUTHENTICATED") ? okSymFLD : notOkSymFLD

    String baseTable = "<table style='color:mediumblue;font-size:0.85em;border-collapse:collapse;'>" +
                       "<tr><th style='text-align:left;'>Auth Status: ${authSymbol}</th></tr>" +
                       "<tr><td>&nbsp;&nbsp;Bridge: ${bridgeSymbol}</td></tr>" +
                       "<tr><td>&nbsp;&nbsp;Watchdog: ${watchdogSymbol}</td></tr>" +
                       "<tr><th style='text-align:left;padding-top:0.2em;'>Session Metrics</th></tr>"

    String refreshRow = (rawState == "AUTHENTICATED") 
        ? "<tr><td>Next Check: ${nextValStr}</td></tr>" 
        : "<tr><td style='color:red;font-weight:bold;'>Attention: ${rawState}</td></tr>"

    String wkStr = baseTable + 
                   "<tr><td>Last Validated: ${lastValid}</td></tr>" + 
                   "<tr><td>Session Age: ${ageStr}</td></tr>" + 
                   refreshRow +
                   "<tr><th style='text-align:left;padding-top:0.2em;'>Server Data</th></tr>" +
                   "<tr><td>Server IP: ${serverIpVal}</td></tr>" +
                   "<tr><td>Status: ${rawState}</td></tr>" +
                   "<tr><td>Tile Refreshed: ${nowFormatted}</td></tr>" +
                   (lastErr != "None" ? "<tr><td style='color:red;font-size:0.75em;'>Error: ${lastErr}</td></tr>" : "") +
                   "</table>"
    updateAttribute("html", wkStr)

    logTrace "<-- parseServerStatusData() Exit"
}

private void updateAttribute(String name, Object value) {
    if (device.currentValue(name)?.toString() != value?.toString()) {
        sendEvent(name: name, value: value)
    }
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

private String formatElapsedMillis(Object millisObj) {
    try {
        BigDecimal millis = millisObj.toString().toBigDecimal()
        if (millis < 1000G) return "${millis.setScale(0, BigDecimal.ROUND_HALF_UP).toPlainString()}ms"
        BigDecimal seconds = millis / 1000G
        return "${seconds.setScale(1, BigDecimal.ROUND_HALF_UP).stripTrailingZeros().toPlainString()}s"
    } catch (Exception e) {
        logWarn "formatElapsedMillis could not parse '${millisObj}': ${e.message}"
        return "—"
    }
}

private String parseIsoTimestamp(String isoStr) {
    if (!isoStr || isoStr == "Never") return "Never"
    try {
        TimeZone tz = location?.timeZone ?: TimeZone.getDefault()
        java.text.SimpleDateFormat sdf
        
        if (isoStr.contains("T")) {
            // Standard ISO 8601 UTC string format (e.g. 2026-10-11T19:16:00.000Z)
            String cleanIso = isoStr.replace("Z", "+0000")
            String pattern = cleanIso.contains(".") ? "yyyy-MM-dd'T'HH:mm:ss.SSSZ" : "yyyy-MM-dd'T'HH:mm:ssZ"
            sdf = new java.text.SimpleDateFormat(pattern)
            sdf.setLenient(false)
            sdf.setTimeZone(TimeZone.getTimeZone("UTC"))
            Date parsedDate = sdf.parse(cleanIso)
            
            java.text.SimpleDateFormat localSdf = new java.text.SimpleDateFormat("MMM dd hh:mm a")
            localSdf.setTimeZone(tz)
            return localSdf.format(parsedDate)
        } else {
            return isoStr
        }
    } catch (Exception e) {
        logWarn "parseIsoTimestamp parsing exception for '${isoStr}': ${e.message}"
        return isoStr
    }
}

/* =========================================================================================
   MASTER UTILITY ROUTINES & LOGGING ENGINE
   ========================================================================================= */

void disableDebugLogging() {
    if (getSettingBool("logDebugEnable", false)) {
        logWarn "30 minutes have elapsed. Automatically disabling debug logging."
        device.updateSetting("logDebugEnable", [type: "bool", value: false])
    }
}

private void logMessage(String level, String msg) {
    String lowerLevel = level?.toLowerCase() ?: "info"
    String devName = device.displayName ?: "Server Status Tile Device"
    String settingKey = "log${lowerLevel.capitalize()}Enable"
    Boolean defaultEnabled = (lowerLevel in ["info", "warn", "error"])

    if (getSettingBool(settingKey, defaultEnabled)) {
        log."${lowerLevel}" "${devName}: ${msg}"
    }
}

private void logInfo(String msg)  { logMessage("info", msg) }
private void logDebug(String msg) { logMessage("debug", msg) }
private void logTrace(String msg) { logMessage("trace", msg) }
private void logWarn(String msg)  { logMessage("warn", msg) }
private void logError(String msg) { logMessage("error", msg) }

private Boolean getSettingBool(String key, Boolean defaultVal = false) {
    return settings[key] != null ? settings[key] as Boolean : defaultVal
}