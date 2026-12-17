/**
 * Health & Battery Monitor - Device Inventory (Custom)
 * Platform: Hubitat Elevation
 * Notes: Scheduled inventory inspection of existing Hubitat devices and their available health-monitoring indicators.
 * Category: Utility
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
 * Purpose:
 *   Inspect the Hubitat device inventory on a schedule and identify existing
 *   health-monitoring indicators exposed by each device and driver.
 *
 *   This app is an inventory and coverage-inspection tool. It does not issue
 *   ping, refresh, Health Check, radio, LAN, or other connectivity commands.
 *
 * Setup:
 *   1. Install as a Hubitat User App and add an instance.
 *   2. Choose the scheduled inventory scan interval.
 *   3. Run Scan Now or allow the first scheduled scan to complete.
 *   4. Review the monitoring-method sections and complete device inventory.
 *
 * Changelog:
 *   v1.0.3  12/15/26  jshimota  Replaced Scan Now navigation link with a
 *                               native Hubitat app button and appButtonHandler.
 *                               Reduced HTTP request timeout to 10 seconds.
 *                               Prevented overlapping inventory requests.
 *   v1.0.2  12/15/26  jshimota  Replaced unsupported getAllDevices() with
 *                               dedicated Maker API /devices/all retrieval.
 *                               Parses returned device capabilities, commands,
 *                               attributes, battery values, and status indicators.
 *   v1.0.1  12/15/26  jshimota  Fixed dynamic-page registration and replaced
 *                               unsupported runEvery24Hours scheduling with
 *                               a self-rescheduling runIn scan cycle.
 *   v1.0.0  12/15/26  jshimota  Initial release. Scheduled device inventory
 *                               inspection and health-monitoring classification.
 **/

static String version() { return '1.0.3' }
def timeStamp() { return "2026/12/15" }

definition(
    name: "Health & Battery Monitor - Device Inventory (Custom)",
    namespace: "jshimota",
    author: "James Shimota",
    description: "Inspects Hubitat devices and inventories their existing health-monitoring indicators.",
    category: "Utility",
    iconUrl: "",
    iconX2Url: "",
    iconX3Url: ""
)

preferences {
    page(name: "mainPage")
}

def mainPage() {
    dynamicPage(name: "mainPage", title: "", install: true, uninstall: true) {
        String currentVersion = version()

        section() {
            paragraph "<div style='background-color:#1A252F; color:#FFFFFF; padding:12px; border-radius:6px; text-align:center; margin-bottom:10px;'>" +
                      "<h2 style='color:#FFFFFF; margin:0; font-size:20px; font-weight:600;'>Health &amp; Battery Monitor</h2>" +
                      "<span style='font-size:12px; opacity:0.8;'>Device Inventory v${currentVersion} (${timeStamp()})</span></div>"
        }

        section("<b>Maker API Connection</b>") {
            input name: "makerApiUrl", type: "text", title: "Maker API Full Inventory URL",
                defaultValue: "http://192.168.1.36/apps/api/1038/devices/all", required: true
            input name: "makerApiToken", type: "password", title: "Maker API Access Token", required: true
            paragraph "<i>Use the dedicated Maker API instance created for this app. The access token is stored in this app's preferences and is not written to the logs.</i>"
        }

        section("<b>Inventory Scan</b>") {
            input name: "scanInterval", type: "enum", title: "Scheduled Scan Interval",
                options: ["6": "Every 6 hours", "12": "Every 12 hours", "24": "Every 24 hours"],
                defaultValue: "24", required: true
            paragraph "<i>Scans inspect Maker API device metadata and current attributes only. No device commands or connectivity tests are issued.</i>"
            if (state.lastScanAt) {
                paragraph "<b>Last scan:</b> ${escapeHtml(state.lastScanAt.toString())}"
                paragraph "<b>Devices discovered:</b> ${state.deviceCount ?: 0}"
                paragraph "<b>Scan result:</b> ${escapeHtml(state.lastScanResult ?: "Unknown")}"
            } else {
                paragraph "No inventory scan has completed yet."
            }
            input name: "btnScanNow", type: "button", title: "Scan Now"
        }

        section("<b>Monitoring Method Summary</b>") {
            Map counts = (state.methodCounts instanceof Map) ? state.methodCounts : [:]
            List methods = [
                ["driverStatus", "Driver-reported health status"],
                ["customCheck", "Custom Health Check command"],
                ["nativeHealth", "Native HealthCheck capability"],
                ["ping", "Ping command"],
                ["activity", "Last Activity information"],
                ["battery", "Battery reporting"]
            ]
            methods.each { item ->
                paragraph "${item[1]}: <b>${counts[item[0]] ?: 0}</b> devices"
            }
            paragraph "<i>These categories overlap. A device can appear in several sections.</i>"
        }

        renderMethodSection("driverStatus", "Driver-Reported Health Status")
        renderMethodSection("customCheck", "Custom Health Check Command")
        renderMethodSection("nativeHealth", "Native Hubitat HealthCheck Capability")
        renderMethodSection("ping", "Ping Command")
        renderMethodSection("activity", "Last Activity Available")
        renderMethodSection("battery", "Battery Reporting")
        renderMethodSection("noMethod", "No Recognized Health Method")

        section("<b>Complete Device Inventory</b>", hideable: true, hidden: false) {
            String table = buildInventoryTable()
            paragraph table
        }

        section("<b>App Preferences &amp; Logging Options</b>", hideable: true, hidden: true) {
            input name: "showVersionInLabel", type: "bool", title: "Show Version in App Label?", defaultValue: true
            paragraph "<hr style='border:0; border-top:1px solid #E0E0E0; margin:8px 0;'/>"
            input name: "logInfoEnable", type: "bool", title: "Logging - Enable Info Logging", defaultValue: true, required: true
            input name: "logErrorEnable", type: "bool", title: "Logging - Enable Error Logging", defaultValue: true, required: true
            input name: "logWarnEnable", type: "bool", title: "Logging - Enable Warning Logging", defaultValue: true, required: true
            input name: "logDebugEnable", type: "bool", title: "Logging - Enable Debug Logging", defaultValue: false, required: true
            input name: "logTraceEnable", type: "bool", title: "Logging - Enable Trace Logging", defaultValue: false, required: true
        }
    }
}

private void renderMethodSection(String methodKey, String titleText) {
    List rows = (state.inventory instanceof List) ? state.inventory : []
    List matches = rows.findAll { row -> (row.methods ?: []).contains(methodKey) }
    if (methodKey == "noMethod") {
        matches = rows.findAll { row -> (row.methods ?: []).isEmpty() }
    }

    section("<b>${titleText} (${matches.size()})</b>", hideable: true, hidden: true) {
        if (!matches) {
            paragraph "No devices identified in this category."
        } else {
            paragraph buildSimpleTable(matches)
        }
    }
}

private String buildSimpleTable(List rows) {
    String html = "<table style='width:100%; border-collapse:collapse; font-size:12px;'>" +
                  "<tr style='background:#263746;color:#fff;'><th style='padding:6px;text-align:left;'>Device</th><th style='padding:6px;text-align:left;'>Driver</th><th style='padding:6px;text-align:left;'>Details</th></tr>"
    rows.each { row ->
        String details = (row.methodDetails ?: []).join(", ")
        html += "<tr><td style='border-bottom:1px solid #ccc;padding:5px;'>${escapeHtml(row.label ?: row.name)}</td>" +
                "<td style='border-bottom:1px solid #ccc;padding:5px;'>${escapeHtml(row.driver ?: "")}</td>" +
                "<td style='border-bottom:1px solid #ccc;padding:5px;'>${escapeHtml(details)}</td></tr>"
    }
    html += "</table>"
    return html
}

private String buildInventoryTable() {
    List rows = (state.inventory instanceof List) ? state.inventory : []
    if (!rows) return "No inventory is available. Run a scan first."

    String html = "<div style='overflow-x:auto;'><table style='width:100%;border-collapse:collapse;font-size:11px;'>" +
        "<tr style='background:#263746;color:#fff;'>" +
        "<th style='padding:5px;text-align:left;'>ID</th><th style='padding:5px;text-align:left;'>Device</th>" +
        "<th style='padding:5px;text-align:left;'>Driver</th><th style='padding:5px;text-align:left;'>Health Methods</th>" +
        "<th style='padding:5px;text-align:left;'>Health Value</th><th style='padding:5px;text-align:left;'>Battery</th>" +
        "<th style='padding:5px;text-align:left;'>Last Activity</th></tr>"
    rows.each { row ->
        html += "<tr>" +
            "<td style='border-bottom:1px solid #ccc;padding:5px;'>${escapeHtml(row.id?.toString())}</td>" +
            "<td style='border-bottom:1px solid #ccc;padding:5px;'>${escapeHtml(row.label ?: row.name)}</td>" +
            "<td style='border-bottom:1px solid #ccc;padding:5px;'>${escapeHtml(row.driver ?: "")}</td>" +
            "<td style='border-bottom:1px solid #ccc;padding:5px;'>${escapeHtml((row.methodDetails ?: []).join(", "))}</td>" +
            "<td style='border-bottom:1px solid #ccc;padding:5px;'>${escapeHtml(row.healthValue ?: "")}</td>" +
            "<td style='border-bottom:1px solid #ccc;padding:5px;'>${escapeHtml(row.batteryValue ?: "")}</td>" +
            "<td style='border-bottom:1px solid #ccc;padding:5px;'>${escapeHtml(row.lastActivity ?: "")}</td></tr>"
    }
    html += "</table></div>"
    return html
}

private void scheduleNextInventoryScan() {
    String interval = settings.scanInterval?.toString() ?: "24"
    Integer hours = (interval in ["6", "12", "24"]) ? interval.toInteger() : 24
    Integer delaySeconds = hours * 3600
    runIn(delaySeconds, "scanDevices", [overwrite: true])
    logDebug "Next inventory scan scheduled in ${hours} hours."
}

private void scanDevices() {
    requestInventoryScan()
}

void appButtonHandler(String buttonName) {
    if (buttonName == "btnScanNow") {
        logInfo "Scan Now button pressed."
        requestInventoryScan()
    }
}

private void requestInventoryScan() {
    if (state.scanInProgress == true) {
        logWarn "Inventory scan request ignored because a scan is already in progress."
        return
    }

    String baseUrl = settings.makerApiUrl?.toString()?.trim()
    String token = settings.makerApiToken?.toString()?.trim()

    if (!baseUrl || !token) {
        state.lastScanAt = new Date().format("yyyy-MM-dd HH:mm:ss", location.timeZone)
        state.lastScanResult = "Not configured: Maker API URL or token is missing"
        logError "Maker API URL or access token is not configured."
        scheduleNextInventoryScan()
        return
    }

    String separator = baseUrl.contains("?") ? "&" : "?"
    String encodedToken = java.net.URLEncoder.encode(token, "UTF-8")
    String requestUrl = "${baseUrl}${separator}access_token=${encodedToken}"

    state.scanInProgress = true
    state.lastScanResult = "Requesting Maker API inventory"
    logInfo "Requesting device inventory from dedicated Maker API."

    try {
        asynchttpGet("inventoryResponse", [
            uri: requestUrl,
            contentType: "application/json",
            timeout: 10
        ], [requestedAt: now()])
    } catch (Exception e) {
        state.scanInProgress = false
        state.lastScanAt = new Date().format("yyyy-MM-dd HH:mm:ss", location.timeZone)
        state.lastScanResult = "Request failed: ${e.message}"
        logError "Maker API inventory request failed: ${e.message}"
        scheduleNextInventoryScan()
    }
}

void inventoryResponse(resp, data) {
    state.scanInProgress = false
    state.lastScanAt = new Date().format("yyyy-MM-dd HH:mm:ss", location.timeZone)

    try {
        if (resp == null || resp.status != 200) {
            Integer statusCode = resp?.status ?: 0
            String responseMessage = ""
            try { responseMessage = resp?.getErrorMessage()?.toString() ?: "" } catch (ignored) {}
            state.lastScanResult = "Maker API HTTP error (${statusCode})"
            logError "Maker API returned HTTP status ${statusCode}${responseMessage ? ': ' + responseMessage : ''}."
            scheduleNextInventoryScan()
            return
        }

        def payload = resp.getJson()
        if (!(payload instanceof List)) {
            state.lastScanResult = "Invalid response: expected a JSON device array"
            logError "Maker API response was not a JSON array."
            scheduleNextInventoryScan()
            return
        }

        List inventory = []
        Map counts = [driverStatus: 0, customCheck: 0, nativeHealth: 0, ping: 0, activity: 0, battery: 0]
        int errors = 0

        payload.each { deviceRecord ->
            try {
                Map row = inspectMakerApiRecord(deviceRecord as Map)
                inventory << row
                (row.methods ?: []).each { methodKey ->
                    if (counts.containsKey(methodKey)) counts[methodKey] = (counts[methodKey] ?: 0) + 1
                }
            } catch (Exception e) {
                errors++
                logWarn "Could not classify one Maker API device record: ${e.message}"
            }
        }

        inventory.sort { a, b ->
            (a.label ?: a.name ?: "").toString().compareToIgnoreCase((b.label ?: b.name ?: "").toString())
        }

        state.inventory = inventory
        state.methodCounts = counts
        state.deviceCount = inventory.size()
        state.lastScanResult = errors ? "Completed with ${errors} record errors" : "Completed successfully"
        state.lastApiRecordCount = payload.size()
        logInfo "Maker API inventory scan complete: ${inventory.size()} devices received; ${errors} record errors."
    } catch (Exception e) {
        state.lastScanResult = "Unable to parse Maker API response: ${e.message}"
        logError "Unable to parse Maker API inventory response: ${e.message}"
    }

    scheduleNextInventoryScan()
}

private Map inspectMakerApiRecord(Map record) {
    Map attrs = (record.attributes instanceof Map) ? record.attributes : [:]
    List caps = (record.capabilities instanceof List) ? record.capabilities : []
    List commandRecords = (record.commands instanceof List) ? record.commands : []

    Set<String> attributeNames = attrs.keySet().collect { it.toString().toLowerCase() } as Set
    Set<String> capabilityNames = caps.collect { it.toString().toLowerCase() } as Set
    Set<String> commandNames = commandRecords.collect { item ->
        (item instanceof Map ? item.command : item)?.toString()?.toLowerCase()
    }.findAll { it } as Set

    List<String> methods = []
    List<String> details = []

    List<String> statusNames = ["healthstatus", "health status", "onlinestatus", "online status"]
    List<String> statusFound = statusNames.findAll { attributeNames.contains(it) }
    if (statusFound) {
        methods << "driverStatus"
        details.addAll(statusFound.collect { "Attribute: ${it}" })
    }

    if (commandNames.contains("health check")) {
        methods << "customCheck"
        details << "Command: Health Check"
    }

    if (capabilityNames.contains("healthcheck")) {
        methods << "nativeHealth"
        details << "Capability: HealthCheck"
    }

    if (commandNames.contains("ping")) {
        methods << "ping"
        details << "Command: ping"
    }

    // Maker API record.date is a device record timestamp, not necessarily Last Activity.
    // Only classify activity when an explicit activity-related attribute is present.
    List<String> activityNames = ["lastactivity", "last activity", "lastseen", "last seen"]
    List<String> activityFound = activityNames.findAll { attributeNames.contains(it) }
    String lastActivity = ""
    if (activityFound) {
        methods << "activity"
        String actualKey = attrs.keySet().find { activityFound.contains(it.toString().toLowerCase()) }
        lastActivity = attrs[actualKey]?.toString() ?: ""
        details << "Attribute: ${actualKey}"
    }

    String batteryValue = ""
    if (capabilityNames.contains("battery") || attributeNames.contains("battery")) {
        methods << "battery"
        batteryValue = attrs.find { k, v -> k.toString().equalsIgnoreCase("battery") }?.value?.toString() ?: ""
        details << "Battery"
    }

    String healthValue = ""
    statusFound.each { attrName ->
        def entry = attrs.find { k, v -> k.toString().equalsIgnoreCase(attrName) }
        if (entry != null && entry.value != null) {
            healthValue = "${entry.key}: ${entry.value}"
        }
    }

    String name = record.name?.toString() ?: ""
    String label = record.label?.toString() ?: name
    String driver = record.type?.toString() ?: ""
    String room = record.room?.toString() ?: ""

    return [
        id: record.id?.toString() ?: "",
        name: name,
        label: label,
        driver: driver,
        room: room,
        methods: methods.unique(),
        methodDetails: details.unique(),
        healthValue: healthValue,
        batteryValue: batteryValue,
        lastActivity: lastActivity
    ]
}


private String escapeHtml(Object value) {
    String s = value == null ? "" : value.toString()
    return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
            .replace("\"", "&quot;").replace("'", "&#39;")
}

private void scheduleInventoryScan(Boolean initialDelay = false) {
    unschedule("scanDevices")
    if (initialDelay) {
        runIn(10, "scanDevices", [overwrite: true])
    }
    logDebug "Inventory scan will repeat every ${settings.scanInterval ?: '24'} hours after each completed scan."
}

// Single-Shot Version Demarcation Trace Logging Helper
private void checkAndLogVersionDemarcation() {
    String currentVer = version()
    if (state.appVersion != currentVer) {
        logTrace "=================== APP VERSION UPDATE: v${currentVer} (${timeStamp()}) ==================="
        state.appVersion = currentVer
    }
}

// Dynamic App Label Badging Helper
private void updateAppLabel() {
    Boolean showVersion = getSettingBool("showVersionInLabel", true)
    String baseLabel = "Health & Battery Monitor - Device Inventory"
    if (showVersion) baseLabel += " v${version()}"
    if (app.label != baseLabel) app.updateLabel(baseLabel)
}

// Settings Hash Snapshot Helper
private String captureSettingsSnapshot() {
    Map snapshot = [:]
    List<String> sortedKeys = settings.keySet().collect { it.toString() }
        .findAll { k -> !(k == "label" || k.startsWith("btn")) }.sort()
    sortedKeys.each { k ->
        snapshot[k] = (k == "makerApiToken") ? (settings[k] ? "configured" : "") : settings[k]?.toString()
    }
    String jsonString = groovy.json.JsonOutput.toJson(snapshot)
    return java.security.MessageDigest.getInstance("MD5").digest(jsonString.bytes).encodeHex().toString()
}

// Hubitat App Lifecycle Routines
void installed() {
    checkAndLogVersionDemarcation()
    logInfo "Installing app v${version()} (${timeStamp()})..."
    state.lastSettingsSnapshot = captureSettingsSnapshot()
    initialize(true)
}

void updated() {
    checkAndLogVersionDemarcation()
    logInfo "Updating app configuration..."
    String currentSnapshot = captureSettingsSnapshot()
    Boolean settingsChanged = (state.lastSettingsSnapshot == null || state.lastSettingsSnapshot != currentSnapshot)
    Boolean codeVersionChanged = (state.appVersion != version())
    if (settingsChanged || codeVersionChanged) {
        logInfo "Settings or code version modification detected. Re-establishing schedules..."
        state.lastSettingsSnapshot = currentSnapshot
        unsubscribe()
        unschedule()
        initialize(false)
    } else {
        logDebug "App closed without setting or version changes. Skipping re-initialization."
    }
    updateAppLabel()
}

void uninstalled() {
    logInfo "Uninstalling app..."
    unsubscribe()
    unschedule()
}

private void initialize(Boolean isInstall = false) {
    checkAndLogVersionDemarcation()
    updateAppLabel()
    scheduleInventoryScan()
    if (isInstall) {
        app.updateSetting("logDebugEnable", [type: "bool", value: true])
        logInfo "Debug logging enabled for 30 minutes."
        runIn(1800, "disableDebugLogging")
        runIn(10, "scanDevices")
    } else {
        if (getSettingBool("logDebugEnable", false)) {
            logInfo "Debug logging active. Automatic turn-off scheduled."
            runIn(1800, "disableDebugLogging", [overwrite: false])
        } else {
            unschedule("disableDebugLogging")
        }
        runIn(5, "scanDevices")
    }
}

// Auto-Disable Debug Routine
void disableDebugLogging() {
    if (getSettingBool("logDebugEnable", false)) {
        logWarn "30 minutes have elapsed. Automatically disabling debug logging."
        app.updateSetting("logDebugEnable", [type: "bool", value: false])
    }
}

// Centralized Logging Engine
private void logMessage(String level, String msg) {
    String lowerLevel = level?.toLowerCase() ?: "info"
    String appLabel = app.label ?: app.name ?: "App"
    String settingKey = "log${lowerLevel.capitalize()}Enable"
    Boolean defaultEnabled = (lowerLevel in ["info", "warn", "error"])
    if (getSettingBool(settingKey, defaultEnabled)) log."${lowerLevel}" "${appLabel}: ${msg}"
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
