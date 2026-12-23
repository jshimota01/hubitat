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
 *   Device reporting health is evaluated from learned, meaningful event cadence
 *   when sufficient event history exists; Hubitat Last Activity remains the
 *   universal fallback. Explicit driver-reported offline status is also honored.
 *   No device commands, pings, refreshes, radio checks, or connectivity probes.
 *
 * Setup:
 *   1. Install as a Hubitat User App and add an instance.
 *   2. Choose the scheduled inventory scan interval.
 *   3. Run Scan Now or allow the first scheduled scan to complete.
 *   4. Review the monitoring-method sections and complete device inventory.
 *
 * Changelog:
 *   v1.1.9  12/20/26  jshimota  Add diagnostic health determination scan and
 *                               all-device method report. Detect onlineStatus and
 *                               healthStatus independently, including on JAS and
 *                               Hubitat HealthCheck devices; do not alter normal
 *                               health classification.
 *   v1.1.8  12/20/26  jshimota  Reconcile genuine recent Last Activity before negative
 *                               health-status results. Preserve learned cadence as
 *                               the final fallback for devices without usable status
 *                               or reliable Last Activity coverage.
 *   v1.1.7  12/17/26  jshimota  Removed the rolling 30-day event-history limit.
 *                               Cadence learning now uses the latest configured
 *                               number of meaningful events available from Hubitat,
 *                               regardless of their age.
 *   v1.1.6  12/17/26  jshimota  Added configurable learned-cadence event sample
 *                               size (default 16) and a dedicated Learned
 *                               Cadence inventory report filter.
 *   v1.1.5  12/17/26  jshimota  Apply learned cadence only when no enabled status
 *                               method returns a usable result. Remove obsolete
 *                               cadence history from status-covered devices.
 *                               Increase the retained event sample to 16 events
 *                               and use up to 15 intervals for cadence learning.
 *   v1.1.4  12/17/26  jshimota  Reduce learned-cadence event history from 100
 *                               to 10 timestamps per device to limit persisted
 *                               app state while preserving cadence evaluation.
 *   v1.1.3  12/16/26  jshimota  Evaluate every enabled health method and apply
 *                               priority order to the final result. A usable
 *                               higher-priority status takes precedence over
 *                               lower-priority statuses; Last Activity / learned
 *                               cadence is used only when no status method
 *                               returns a recognized result.
 *   v1.1.2  12/16/26  jshimota  Removed sandbox-disallowed getClass() call from
 *                               Maker API response error handling.
 *   v1.1.1  12/16/26  jshimota  Fixed renamed tile-snapshot initialization
 *                               callback and hardened Maker API response parsing.
 *   v1.1.0  12/16/26  jshimota  Rebuilt health configuration and tile contract.
 *                               Added app-owned enable/disable settings for all
 *                               five health methods. App now evaluates and sends
 *                               a finished display snapshot; tile no longer
 *                               interprets health inventory or JD health reports.
 *   v1.0.15 12/16/26  jshimota  Corrected filter semantics: Last Activity lists
 *                               only devices actually evaluated by the fallback;
 *                               Needs Review lists all Failed devices. Learned
 *                               cadence and Last Activity fallback count as valid
 *                               reporting evaluations, removing false review warnings.
 *   v1.0.14 12/16/26  jshimota  Fixed Maker API response parsing: Hubitat's
 *                               HttpResponseDecorator exposes parsed content as
 *                               resp.data, not resp.getJson().
 *   v1.0.13 12/16/26  jshimota  Standardized category lists: each method filter shows
 *                               all devices in that category, with Failed and Review
 *                               rows visibly highlighted. Needs Review now includes
 *                               every device flagged for review, not only Last Activity
 *                               fallback failures.
 *   v1.0.12 12/16/26  jshimota  Defaulted Complete Device Inventory section to collapsed.
 *   v1.0.11 12/16/26  jshimota  Corrected Last Activity and Needs Review filters:
 *                               both now show only Failed devices using Last Activity
 *                               fallback, excluding devices with another recognized
 *                               health-check method. Both views use the same health
 *                               classification that is published to the tile.
 *   v1.0.10 12/16/26  jshimota  Scan Now now waits for the Maker API response so the
 *                               app page redraws with the completed result. Last
 *                               Activity and Needs Review filters now show only
 *                               otherwise-unclassified devices, with review limited
 *                               to devices that actually failed.
 *   v1.0.9  12/15/26  jshimota  Added per-device reporting cadence learning from
 *                               meaningful Hubitat event history. Last Activity
 *                               remains the fallback when cadence is unavailable;
 *                               driver health attributes are excluded from event
 *                               history and cannot mask stale device reporting. Ignores
 *                               sub-30-minute event bursts when learning cadence.
 *   v1.0.8  12/16/26  jshimota  Publishes the complete evaluated inventory so the tile
 *                               can honor authoritative app results (including healthy
 *                               results) over JD health reports. healthStatus takes
 *                               precedence over onlineStatus when both are present.
 *   v1.0.7  12/15/26  jshimota  Added optional Notification-capable tile device
 *                               and publishes completed problem-only inventory
 *                               results to the dedicated tile driver.
 *   v1.0.6  12/15/26  jshimota  Added configurable Last Activity cutoff and
 *                               online/offline status evaluation. Explicit
 *                               status results take precedence; Last Activity
 *                               is fallback only when no usable status exists.
 *                               Publishes problem classifications in app state.
 *   v1.0.5  12/15/26  jshimota  Restored exact JAS method names throughout the UI.
 *                               Renamed the device-initiated method and reads
 *                               Hubitat DeviceWrapper.getLastActivity() for
 *                               the platform Last Activity At timestamp.
 *   v1.0.4  12/15/26  jshimota  Rebuilt inventory classification around the five
 *                               agreed health-check types; added per-type status
 *                               columns, overlapping classifications, category
 *                               filter, and explicit review flags. Preserved all
 *                               Maker API records in the master inventory.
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

static String version() { return '1.1.9' }
def timeStamp() { return "2026/12/20" }

definition(
    name: "Health & Battery Monitor - Device Inventory (Custom)",
    namespace: "jshimota",
    author: "James Shimota",
    description: "Inventories Hubitat devices, evaluates available health indicators, and publishes complete authoritative results to the Health & Battery Monitor tile.",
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

        section("<b>Dashboard Tile Integration</b>") {
            input name: "healthBatteryTile", type: "capability.notification", title: "Health & Battery Monitor Tile Device", required: false, multiple: false
            paragraph "<i>The app evaluates every device and sends the tile a finished display snapshot. The tile only renders the findings it receives. JD Battery Monitor continues supplying supplemental battery findings.</i>"
        }

        section("<b>Health Method Configuration</b>") {
            paragraph "<i>Enable the health methods this app should use. These settings control classification and tile findings. No device commands, pings, refreshes, or active connectivity tests are issued.</i>"
            input name: "enableJasActive", type: "bool", title: "Enable JAS Active Request/Response Check", defaultValue: true
            input name: "enableJasPassive", type: "bool", title: "Enable JAS Device Initiated Health Check", defaultValue: true
            input name: "enableHubitatHealthCheck", type: "bool", title: "Enable Hubitat HealthCheck classification (no Ping command is issued)", defaultValue: true
            input name: "enableThirdPartyStatus", type: "bool", title: "Enable 3rd Party Online/Health Status Check", defaultValue: true
            input name: "enableLastActivity", type: "bool", title: "Enable Last Activity / Learned Reporting Check", defaultValue: true
            input name: "lastActivityCutoffHours", type: "number", title: "Last Activity fallback cutoff (hours)",
                defaultValue: 24, range: "1..720", required: true
            paragraph "<i>Last Activity fallback is used when no enabled status method provides a usable result and learned event cadence is unavailable. When sufficient meaningful event history exists, the app uses the learned reporting window instead of this fallback cutoff.</i>"
            paragraph "<b>Current Last Activity fallback:</b> ${getLastActivityCutoffHours()} hours"
        }

        section("<b>Learned Cadence Configuration</b>") {
            paragraph "<i>Learned cadence is applied only to devices for which none of the enabled status methods returns a usable health result. The app uses the latest configured number of meaningful device events available from Hubitat, regardless of their age, and learns the typical reporting interval from the median of the observed gaps. At least three usable gaps are required; otherwise the device continues using the Last Activity fallback.</i>"
            input name: "cadenceHistorySize", type: "number", title: "Maximum event samples retained per device",
                defaultValue: 16, range: "4..100", required: true
            paragraph "<i>Default: 16 events (up to 15 reporting intervals). Increase this for a larger sample or reduce it to limit stored history and processing. The setting applies only to devices that need learned cadence.</i>"
            paragraph "<b>Current sample size:</b> ${getCadenceHistorySize()} events"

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

        section("<b>Diagnostic Health Check Determination Scan</b>") {
            paragraph "<i>Runs a separate all-device audit of the health indicators exposed by each device. It independently detects onlineStatus and healthStatus, including when a device is also identified as JAS or Hubitat HealthCheck. This is read-only: no device commands, pings, refreshes, or health-classification changes are made.</i>"
            input name: "btnDiagnosticHealthScan", type: "button", title: "Run Diagnostic Health Check Scan"
            if (state.diagnosticHealthScanAt) {
                paragraph "<b>Last diagnostic scan:</b> ${escapeHtml(state.diagnosticHealthScanAt.toString())}"
                paragraph "<b>Devices inspected:</b> ${state.diagnosticHealthDeviceCount ?: 0}"
                paragraph escapeHtml(state.diagnosticHealthSummary ?: "No summary available.")
                paragraph buildDiagnosticHealthTable((state.diagnosticHealthRows instanceof List) ? state.diagnosticHealthRows : [])
            } else {
                paragraph "No diagnostic health scan has been run yet."
            }
        }

        section("<b>Health Check Classification</b>") {
            Map counts = (state.methodCounts instanceof Map) ? state.methodCounts : [:]
            paragraph "<i>Categories overlap. A device may use more than one enabled method. The app applies the method settings below and determines all health results.</i>"
            paragraph "JAS Active Request/Response Check: <b>${counts.jasActive ?: 0}</b> devices (${counts.jasActiveValue ?: 0} returning status)"
            paragraph "JAS Device Initiated Health Check: <b>${counts.jasPassive ?: 0}</b> devices (${counts.jasPassiveValue ?: 0} returning status)"
            paragraph "Hubitat HealthCheck (Ping): <b>${counts.hubitatPing ?: 0}</b> devices (${counts.hubitatPingValue ?: 0} returning status)"
            paragraph "3rd Party Online/Health Status Check: <b>${counts.thirdParty ?: 0}</b> devices (${counts.thirdPartyValue ?: 0} returning status)"
            paragraph "Last Activity Check: <b>${counts.lastActivity ?: 0}</b> devices (${counts.lastActivityValue ?: 0} returning timestamp)"
            paragraph "Needs Review: <b>${counts.review ?: 0}</b> devices"
            Map healthCounts = (state.healthCounts instanceof Map) ? state.healthCounts : [:]
            paragraph "<b>Device health:</b> ${healthCounts.healthy ?: 0} Healthy; ${healthCounts.problem ?: 0} Failed. ${healthCounts.review ?: 0} requiring review."
            paragraph "<b>Last Activity fallback:</b> ${getLastActivityCutoffHours()} hours. Devices with sufficient event history use their learned reporting interval."
            if (state.problemDevices instanceof List && state.problemDevices) {
                paragraph "<b>Devices currently classified as problems</b>"
                paragraph buildProblemTable(state.problemDevices)
            } else {
                paragraph "<b>Problem devices:</b> None identified in the latest successful scan."
            }
        }

        section("<b>Show Devices by Health Check Type</b>") {
            input name: "methodFilter", type: "enum", title: "Show devices", defaultValue: "all", options: [
                "all": "All Devices",
                "jasActive": "Show JAS Active Request/Response Check",
                "jasPassive": "Show JAS Device Initiated Health Check",
                "hubitatPing": "Show Hubitat HealthCheck (Ping)",
                "thirdParty": "Show 3rd Party Online/Health Status",
                "lastActivity": "Show Last Activity Fallback",
                "cadence": "Show Learned Cadence Identified",
                "review": "Show Needs Review"
            ], submitOnChange: true
            List filtered = filterInventoryRows((state.inventory instanceof List) ? state.inventory : [], settings.methodFilter?.toString() ?: "all")
            paragraph "<b>Matching devices: ${filtered.size()}</b>"
            paragraph buildInventoryTable(filtered)
        }

        section("<b>Complete Device Inventory (${state.deviceCount ?: 0})</b>", hideable: true, hidden: true) {
            paragraph "<i>This is the complete Maker API result. Every returned device remains here, regardless of classification.</i>"
            paragraph buildInventoryTable((state.inventory instanceof List) ? state.inventory : [])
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

private List filterInventoryRows(List rows, String filterKey) {
    if (!filterKey || filterKey == "all") return rows

    List<String> otherHealthMethods = ["jasActive", "jasPassive", "hubitatPing", "thirdParty"]

    if (filterKey == "lastActivity") {
        // This is specifically the fallback-evaluated population, not every
        // device for which Hubitat exposes a Last Activity timestamp.
        return rows.findAll { row ->
            List methods = (row.methods instanceof List) ? row.methods : []
            row.reportingMethod == "Last Activity fallback" &&
                !methods.any { it in otherHealthMethods }
        }
    }

    if (filterKey == "cadence") {
        // Show only devices for which enough meaningful event history exists
        // to identify a learned reporting cadence.
        return rows.findAll { row -> row.reportingMethod == "Learned event cadence" }
    }

    if (filterKey == "review") {
        // The review queue is the actionable failure list. It includes every
        // device currently caught by the health evaluator, regardless of which
        // reporting method detected the failure.
        return rows.findAll { row -> row.healthClassification == "Problem" }
    }

    return rows.findAll { (it.methods ?: []).contains(filterKey) }
}

private String buildInventoryTable(List rows) {
    if (!rows) return "No devices match this view."
    String html = "<div style='overflow-x:auto;'><table style='width:100%;border-collapse:collapse;font-size:10px;'>" +
        "<tr style='background:#263746;color:#fff;'>" +
        "<th>ID</th><th>Device</th><th>Driver</th><th>JAS Active Request/Response Check</th><th>JAS Device Initiated Health Check</th>" +
        "<th>Hubitat HealthCheck (Ping)</th><th>3rd Party Online/Health</th><th>Last Activity</th><th>Reporting Method</th><th>Expected Window (h)</th><th>Health Result</th><th>Review</th></tr>"
    rows.each { row ->
        boolean failed = row.healthClassification == "Problem"
        boolean needsReview = row.needsReview == true
        String rowStyle = failed ? "background:#fde2e2;color:#7f1d1d;" :
                          (needsReview ? "background:#fff4cc;color:#713f12;" : "")
        String healthLabel = failed ? "<b style='color:#b91c1c;'>FAILED</b>" :
                             "<b style='color:#15803d;'>HEALTHY</b>"
        String reviewLabel = needsReview ?
            "<b style='color:#a16207;'>REVIEW: ${escapeHtml(row.reviewReason ?: 'Classification needs review')}</b>" :
            escapeHtml(row.reviewReason ?: "")
        html += "<tr style='${rowStyle}'>" +
            "<td>${escapeHtml(row.id)}</td><td>${escapeHtml(row.label ?: row.name)}</td><td>${escapeHtml(row.driver)}</td>" +
            "<td>${escapeHtml(row.values?.jasActive ?: (row.methods?.contains('jasActive') ? 'No value returned' : ''))}</td>" +
            "<td>${escapeHtml(row.values?.jasPassive ?: (row.methods?.contains('jasPassive') ? 'No value returned' : ''))}</td>" +
            "<td>${escapeHtml(row.values?.hubitatPing ?: (row.methods?.contains('hubitatPing') ? 'No value returned' : ''))}</td>" +
            "<td>${escapeHtml(row.values?.thirdParty ?: (row.methods?.contains('thirdParty') ? 'No value returned' : ''))}</td>" +
            "<td>${escapeHtml(row.values?.lastActivity ?: '')}</td><td>${escapeHtml(row.reportingMethod ?: '')}</td><td>${escapeHtml(row.reportingWindowHours ?: '')}</td><td>${healthLabel}${row.healthReason ? ' — ' + escapeHtml(row.healthReason) : ''}</td><td>${reviewLabel}</td></tr>"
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
    requestInventoryScan(false)
}

void appButtonHandler(String buttonName) {
    if (buttonName == "btnScanNow") {
        logInfo "Scan Now button pressed."
        requestInventoryScan(true)
    } else if (buttonName == "btnDiagnosticHealthScan") {
        if (state.scanInProgress == true) {
            logWarn "Diagnostic scan request ignored because an inventory scan is already in progress."
            return
        }
        logInfo "Diagnostic Health Check Determination Scan requested."
        requestDiagnosticHealthScan()
    }
}

private void requestInventoryScan(boolean waitForCompletion = false) {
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
        Map requestParams = [
            uri: requestUrl,
            contentType: "application/json",
            timeout: 10
        ]
        if (waitForCompletion) {
            // A Hubitat dynamic app page does not redraw when a later async
            // callback changes state. For a user-initiated Scan Now, perform
            // the LAN Maker API request synchronously so the page is rebuilt
            // after inventoryResponse has stored the completed result.
            httpGet(requestParams) { resp ->
                inventoryResponse(resp, [requestedAt: now()])
            }
        } else {
            asynchttpGet("inventoryResponse", requestParams, [requestedAt: now()])
        }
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

        // Hubitat response decorators expose parsed JSON through .data.
        // Depending on the Hubitat HTTP path/version, this may be a List,
        // a JSON String, or a Map wrapping the device list.
        def payload = resp.data
        if (payload instanceof String) {
            payload = new groovy.json.JsonSlurper().parseText(payload)
        }
        if (payload instanceof Map) {
            payload = payload.devices ?: payload.deviceList ?: payload.results ?: payload.data
        }
        if (!(payload instanceof List)) {
            String shape = payload == null ? "null" :
                (payload instanceof Map ? "object" : (payload instanceof String ? "text" : "unsupported value"))
            String keys = (resp.data instanceof Map) ? ((Map)resp.data).keySet().join(",") : ""
            state.lastScanResult = "Invalid response: expected device array (received ${shape})"
            logError "Maker API response was not a device array; response type=${shape}${keys ? ', keys=' + keys : ''}."
            scheduleNextInventoryScan()
            return
        }

        // Resolve the same device IDs from the Hubitat platform so we can read
        // Device Details > Last Activity At. This is metadata access only; no
        // device commands, refreshes, pings, or connectivity checks are issued.
        List<Long> deviceIds = payload.collect { rec ->
            try { rec?.id != null ? rec.id.toString().toLong() : null } catch (ignored) { null }
        }.findAll { it != null }.unique()
        Map<String, Object> platformDevices = [:]
        try {
            getDevicesByIds(deviceIds).each { dev ->
                if (dev?.id != null) platformDevices[dev.id.toString()] = dev
            }
            logDebug "Resolved ${platformDevices.size()} platform device objects for ${deviceIds.size()} Maker API IDs."
        } catch (Exception lookupError) {
            logWarn "Could not resolve platform device objects for Last Activity lookup: ${lookupError.message}"
        }

        List inventory = []
        Map counts = [jasActive:0, jasActiveValue:0, jasPassive:0, jasPassiveValue:0, hubitatPing:0, hubitatPingValue:0, thirdParty:0, thirdPartyValue:0, lastActivity:0, lastActivityValue:0, review:0]
        Map healthCounts = [problem:0, healthy:0, review:0]
        int errors = 0

        payload.each { deviceRecord ->
            try {
                def platformDevice = platformDevices[deviceRecord?.id?.toString()]
                Map row = inspectMakerApiRecord(deviceRecord as Map, platformDevice)
                // First resolve the authoritative status methods. Learned cadence
                // is only collected when none of those methods returns a usable result.
                classifyDeviceHealth(row)
                evaluateDeviceReporting(row, platformDevice)
                if (!row.authoritativeHealthMethod) classifyDeviceHealth(row)
                inventory << row
                if (row.healthClassification == "Problem") healthCounts.problem++
                else if (row.healthClassification == "Healthy") healthCounts.healthy++
                else healthCounts.review++
                (row.methods ?: []).each { methodKey ->
                    if (counts.containsKey(methodKey)) counts[methodKey] = (counts[methodKey] ?: 0) + 1
                    String valueKey = methodKey + "Value"
                    if (counts.containsKey(valueKey) && row.values?.get(methodKey)) counts[valueKey] = (counts[valueKey] ?: 0) + 1
                }
                if (row.needsReview) counts.review = (counts.review ?: 0) + 1
            } catch (Exception e) {
                errors++
                logWarn "Could not classify one Maker API device record: ${e.message}"
            }
        }

        inventory.sort { a, b ->
            (a.label ?: a.name ?: "").toString().compareToIgnoreCase((b.label ?: b.name ?: "").toString())
        }

        // Remove learned reporting history for devices no longer in the inventory.
        Map reportingHistory = (state.reportingHistory instanceof Map) ? state.reportingHistory : [:]
        Set activeDeviceIds = inventory.collect { it.id?.toString() } as Set
        reportingHistory.keySet().findAll { !(it.toString() in activeDeviceIds) }.each { reportingHistory.remove(it) }
        state.reportingHistory = reportingHistory

        state.inventory = inventory
        state.methodCounts = counts
        state.healthCounts = healthCounts
        state.problemDevices = inventory.findAll { it.healthClassification == "Problem" }.collect { row ->
            [id:row.id, name:(row.label ?: row.name), driver:row.driver, reason:row.healthReason,
             status:row.healthValue, lastActivity:row.lastActivity, battery:row.battery]
        }
        state.healthEvaluationAt = new Date().format("yyyy-MM-dd HH:mm:ss", location.timeZone)
        if (errors == 0 && inventory.size() == payload.size()) {
            publishTileSnapshot()
        } else {
            logWarn "Tile publication skipped because the inventory scan was incomplete; the tile retains its last complete findings."
        }
        state.deviceCount = inventory.size()
        if (inventory.size() != payload.size()) logWarn "Inventory row count (${inventory.size()}) differs from Maker API records (${payload.size()}); inspect record errors."
        state.lastScanResult = errors ? "Completed with ${errors} record errors" : "Completed successfully"
        state.lastApiRecordCount = payload.size()
        logInfo "Maker API inventory scan complete: ${inventory.size()} devices received; ${errors} record errors."
    } catch (Exception e) {
        state.lastScanResult = "Unable to parse Maker API response: ${e.message}"
        logError "Unable to parse Maker API inventory response: ${e.message}"
    }

    scheduleNextInventoryScan()
}

/** Request a diagnostic inventory independently of the scheduled health scan. */
private void requestDiagnosticHealthScan() {
    if (state.scanInProgress == true || state.diagnosticHealthScanInProgress == true) {
        logWarn "Diagnostic health scan ignored because another inventory request is in progress."
        return
    }
    String baseUrl = settings.makerApiUrl?.toString()?.trim()
    String token = settings.makerApiToken?.toString()?.trim()
    if (!baseUrl || !token) {
        logError "Diagnostic scan cannot run: Maker API URL or access token is missing."
        return
    }
    String separator = baseUrl.contains("?") ? "&" : "?"
    String encodedToken = java.net.URLEncoder.encode(token, "UTF-8")
    state.diagnosticHealthScanInProgress = true
    try {
        httpGet([uri:"${baseUrl}${separator}access_token=${encodedToken}", contentType:"application/json", timeout:10]) { resp ->
            diagnosticHealthInventoryResponse(resp)
        }
    } catch (Exception e) {
        state.diagnosticHealthScanInProgress = false
        logError "Diagnostic health scan request failed: ${e.message}"
    }
}

private void diagnosticHealthInventoryResponse(resp) {
    state.diagnosticHealthScanInProgress = false
    try {
        if (resp == null || resp.status != 200) {
            logError "Diagnostic Maker API request returned HTTP status ${resp?.status ?: 0}."
            return
        }
        def payload = resp.data
        if (payload instanceof String) payload = new groovy.json.JsonSlurper().parseText(payload)
        if (payload instanceof Map) payload = payload.devices ?: payload.deviceList ?: payload.results ?: payload.data
        if (!(payload instanceof List)) {
            logError "Diagnostic Maker API response was not a device array."
            return
        }
        List<Long> deviceIds = payload.collect { rec ->
            try { rec?.id != null ? rec.id.toString().toLong() : null } catch (ignored) { null }
        }.findAll { it != null }.unique()
        Map<String, Object> platformDevices = [:]
        getDevicesByIds(deviceIds).each { dev -> if (dev?.id != null) platformDevices[dev.id.toString()] = dev }
        List existingInventory = (state.inventory instanceof List) ? state.inventory : []
        state.diagnosticHealthRows = buildDiagnosticHealthRows(payload, platformDevices, existingInventory)
        state.diagnosticHealthDeviceCount = payload.size()
        state.diagnosticHealthScanAt = new Date().format("yyyy-MM-dd HH:mm:ss", location.timeZone)
        state.diagnosticHealthSummary = buildDiagnosticHealthSummary(state.diagnosticHealthRows as List)
        logInfo "Diagnostic health scan complete: ${payload.size()} devices inspected; third-party onlineStatus=${state.diagnosticHealthCounts?.thirdPartyOnline ?: 0}; healthStatus=${state.diagnosticHealthCounts?.thirdPartyHealth ?: 0}."
    } catch (Exception e) {
        logError "Diagnostic health scan could not process the Maker API response: ${e.message}"
    }
}

/** Build a diagnostic-only method inventory for every Maker API device. */
private List buildDiagnosticHealthRows(List payload, Map platformDevices, List inventory) {
    Map<String, Map> evaluated = [:]
    inventory.each { row -> evaluated[row.id?.toString()] = row as Map }
    List rows = []
    Map counts = [jasActive:0, jasPassive:0, hubitatPing:0, thirdPartyOnline:0,
                  thirdPartyHealth:0, lastActivity:0, learnedReporting:0]

    payload.each { rec ->
        String id = rec?.id?.toString() ?: ""
        Map attrs = (rec?.attributes instanceof Map) ? rec.attributes as Map : [:]
        Map row = evaluated[id] ?: [:]
        List<String> methods = []
        String driverLower = (rec?.type ?: "").toString().toLowerCase()
        List caps = (rec?.capabilities instanceof List) ? rec.capabilities as List : []
        List commandRecords = (rec?.commands instanceof List) ? rec.commands as List : []
        Set<String> capNames = caps.collect { it.toString().toLowerCase() } as Set
        Set<String> commandNames = commandRecords.collect { item ->
            (item instanceof Map ? item.command : item)?.toString()?.toLowerCase()
        }.findAll { it } as Set
        boolean hasBattery = capNames.contains("battery") || attrs.keySet().any { it.toString().equalsIgnoreCase("battery") }
        boolean jasActiveDriver = (driverLower.contains("jasco/ge") ||
            driverLower.contains("third reality plug") || driverLower.contains("third reality gen 3 outlet") ||
            driverLower.contains("third reality rgbw bulb") || driverLower.contains("third reality night light") ||
            driverLower.contains("kasa-tplink"))
        boolean jasPassiveDriver = (driverLower.contains("third reality motion sensor") ||
            driverLower.contains("third reality contact sensor") || driverLower.contains("third reality temperature & humidity") ||
            driverLower.contains("ewelink ms01") || (hasBattery && driverLower.contains("jshimota")))
        if (jasActiveDriver) methods << "JAS Active"
        if (jasPassiveDriver) methods << "JAS Device Initiated"
        if (capNames.contains("healthcheck") || commandNames.contains("ping")) methods << "Hubitat HealthCheck"

        def onlineKey = attrs.keySet().find { it.toString().equalsIgnoreCase("onlineStatus") }
        def healthKey = attrs.keySet().find { it.toString().equalsIgnoreCase("healthStatus") }
        def platformDevice = platformDevices[id]
        String onlineValue = diagnosticAttributeValue(onlineKey == null ? null : attrs[onlineKey])
        String healthValue = diagnosticAttributeValue(healthKey == null ? null : attrs[healthKey])
        String onlineAt = diagnosticAttributeDate(platformDevice, "onlineStatus")
        String healthAt = diagnosticAttributeDate(platformDevice, "healthStatus")
        if (onlineKey != null) methods << "3rd Party Online Status"
        if (healthKey != null) methods << "3rd Party Health Status"

        String lastActivity = row.lastActivity?.toString() ?: ""
        if (!lastActivity) {
            try {
                Date activityDate = platformDevice?.getLastActivity()
                if (activityDate != null) lastActivity = activityDate.format("yyyy-MM-dd HH:mm:ss", location.timeZone)
            } catch (ignored) {}
        }
        if (lastActivity) methods << "Last Activity"
        boolean learned = row.reportingMethod == "Learned event cadence"
        if (learned) methods << "Learned Reporting"

        methods.each { method ->
            if (method == "JAS Active") counts.jasActive++
            else if (method == "JAS Device Initiated") counts.jasPassive++
            else if (method == "Hubitat HealthCheck") counts.hubitatPing++
            else if (method == "3rd Party Online Status") counts.thirdPartyOnline++
            else if (method == "3rd Party Health Status") counts.thirdPartyHealth++
            else if (method == "Last Activity") counts.lastActivity++
            else if (method == "Learned Reporting") counts.learnedReporting++
        }

        rows << [id:id, name:(rec?.label ?: rec?.name ?: "Unknown").toString(),
                 driver:(rec?.type ?: "").toString(), methods:methods.unique(),
                 onlineStatus:onlineKey == null ? "" : onlineValue,
                 onlineStatusAt:onlineAt, healthStatus:healthKey == null ? "" : healthValue,
                 healthStatusAt:healthAt, lastActivity:lastActivity,
                 learned:learned ? "Yes (${row.reportingIntervalHours}h interval; ${row.reportingWindowHours}h window)" : ""]
    }
    rows.sort { a, b -> a.name.toString().compareToIgnoreCase(b.name.toString()) }
    state.diagnosticHealthCounts = counts
    return rows
}

private String diagnosticAttributeValue(def value) {
    if (value instanceof Map) return (value.value ?: value.currentValue ?: value.toString()).toString()
    return value == null ? "" : value.toString()
}

private String diagnosticAttributeDate(def device, String attributeName) {
    try {
        def current = device?.currentState(attributeName)
        if (current?.date instanceof Date) return current.date.format("yyyy-MM-dd HH:mm:ss", location.timeZone)
    } catch (ignored) {}
    return ""
}

private String buildDiagnosticHealthSummary(List rows) {
    Map c = (state.diagnosticHealthCounts instanceof Map) ? state.diagnosticHealthCounts : [:]
    return "JAS Active: ${c.jasActive ?: 0}; JAS Device Initiated: ${c.jasPassive ?: 0}; Hubitat HealthCheck: ${c.hubitatPing ?: 0}; Third-party onlineStatus: ${c.thirdPartyOnline ?: 0}; Third-party healthStatus: ${c.thirdPartyHealth ?: 0}; Last Activity available: ${c.lastActivity ?: 0}; Learned Reporting: ${c.learnedReporting ?: 0}. Counts overlap because a device can expose multiple methods."
}

private String buildDiagnosticHealthTable(List rows) {
    if (!rows) return "No devices were returned by the diagnostic scan."
    String html = "<div style='overflow-x:auto;'><table style='width:100%;border-collapse:collapse;font-size:10px;'><tr style='background:#263746;color:#fff;'><th>ID</th><th>Device</th><th>Driver</th><th>Detected Methods</th><th>onlineStatus</th><th>onlineStatus Updated</th><th>healthStatus</th><th>healthStatus Updated</th><th>Last Activity</th><th>Learned Reporting</th></tr>"
    rows.each { row ->
        html += "<tr><td>${escapeHtml(row.id)}</td><td>${escapeHtml(row.name)}</td><td>${escapeHtml(row.driver)}</td><td>${escapeHtml((row.methods ?: []).join(', '))}</td><td>${escapeHtml(row.onlineStatus)}</td><td>${escapeHtml(row.onlineStatusAt)}</td><td>${escapeHtml(row.healthStatus)}</td><td>${escapeHtml(row.healthStatusAt)}</td><td>${escapeHtml(row.lastActivity)}</td><td>${escapeHtml(row.learned)}</td></tr>"
    }
    return html + "</table></div>"
}

/** Send a finished display snapshot. The tile does not evaluate inventory,
 * choose problem devices, or merge another health-monitoring source. */
private void publishTileSnapshot() {
    def tile = settings.healthBatteryTile
    if (!tile) return
    try {
        List findings = (state.problemDevices instanceof List) ? state.problemDevices.collect { row ->
            [id:(row.id ?: "").toString(),
             name:(row.name ?: "Unknown").toString(),
             status:(row.status ?: "").toString(),
             reason:(row.reason ?: "Device health failure").toString(),
             lastActivity:(row.lastActivity ?: "").toString()]
        } : []
        Map snapshot = [
            generatedAt: new Date().format("yyyy-MM-dd HH:mm:ss", location.timeZone),
            healthSummary: findings ? "PROBLEMS FOUND" : "ALL CLEAR",
            healthFindings: findings
        ]
        String payload = groovy.json.JsonOutput.toJson(snapshot)
        tile.setDisplaySnapshot(payload)
        logInfo "Published finished tile snapshot: ${findings.size()} health findings."
    } catch (Exception e) {
        logWarn "Could not publish finished display snapshot to the selected tile: ${e.message}"
    }
}

private Map inspectMakerApiRecord(Map record, def platformDevice = null) {
    Map attrs = (record.attributes instanceof Map) ? record.attributes : [:]
    List caps = (record.capabilities instanceof List) ? record.capabilities : []
    List commandRecords = (record.commands instanceof List) ? record.commands : []
    Set<String> attributeNames = attrs.keySet().collect { it.toString().toLowerCase() } as Set
    Set<String> capabilityNames = caps.collect { it.toString().toLowerCase() } as Set
    Set<String> commandNames = commandRecords.collect { item ->
        (item instanceof Map ? item.command : item)?.toString()?.toLowerCase()
    }.findAll { it } as Set

    String driver = record.type?.toString() ?: ""
    String driverLower = driver.toLowerCase()
    boolean hasBattery = capabilityNames.contains("battery") || attributeNames.contains("battery")
    List<String> methods = []
    Map values = [:]
    String reviewReason = ""

    // The app's explicit healthStatus is authoritative. onlineStatus is only
    // a fallback when healthStatus is absent or not a recognized result.
    def healthKey = attrs.keySet().find { it.toString().equalsIgnoreCase("healthStatus") }
    def onlineKey = attrs.keySet().find { it.toString().equalsIgnoreCase("onlineStatus") }
    String healthCandidate = healthKey != null && attrs[healthKey] != null ? "healthStatus: ${attrs[healthKey]}" : ""
    String onlineCandidate = onlineKey != null && attrs[onlineKey] != null ? "onlineStatus: ${attrs[onlineKey]}" : ""
    String statusValue = normalizeHealthStatus(healthCandidate) ? healthCandidate :
                         (normalizeHealthStatus(onlineCandidate) ? onlineCandidate : (healthCandidate ?: onlineCandidate))

    // Driver-family rules are intentionally explicit. They are a first-pass map for
    // the user's known JAS driver families; unknown custom drivers are not guessed.
    boolean jasActiveDriver = (driverLower.contains("jasco/ge") ||
        driverLower.contains("third reality plug") ||
        driverLower.contains("third reality gen 3 outlet") ||
        driverLower.contains("third reality rgbw bulb") ||
        driverLower.contains("third reality night light") ||
        driverLower.contains("kasa-tplink"))

    boolean jasPassiveDriver = (driverLower.contains("third reality motion sensor") ||
        driverLower.contains("third reality contact sensor") ||
        driverLower.contains("third reality temperature & humidity") ||
        driverLower.contains("ewelink ms01") ||
        (hasBattery && driverLower.contains("jshimota")))

    if (jasActiveDriver) {
        methods << "jasActive"
        if (statusValue) values.jasActive = statusValue
    }
    if (jasPassiveDriver) {
        methods << "jasPassive"
        if (statusValue) values.jasPassive = statusValue
    }

    if (capabilityNames.contains("healthcheck") || commandNames.contains("ping")) {
        methods << "hubitatPing"
        if (statusValue) values.hubitatPing = statusValue
    }

    // Third-party status is assigned only when a status attribute exists and
    // the driver is not already identified as one of the JAS families.
    if (statusValue && !jasActiveDriver && !jasPassiveDriver && !capabilityNames.contains("healthcheck") && !commandNames.contains("ping")) {
        methods << "thirdParty"
        values.thirdParty = statusValue
    }

    // Last Activity At is platform device metadata, not a Maker API attribute.
    // Read the DeviceWrapper property directly; never substitute record.date.
    String lastActivity = ""
    Long lastActivityEpoch = null
    try {
        Date activityDate = platformDevice?.getLastActivity()
        if (activityDate != null) {
            lastActivityEpoch = activityDate.time
            lastActivity = activityDate.format("yyyy-MM-dd HH:mm:ss", location.timeZone)
            values.lastActivity = lastActivity
            if (methodEnabled("lastActivity")) methods << "lastActivity"
        }
    } catch (Exception activityError) {
        logDebug "Last Activity lookup failed for device ${record.id}: ${activityError.message}"
    }

    // Apply app-owned method enable/disable settings after detection.
    methods = methods.findAll { methodKey -> methodEnabled(methodKey) }
    values.keySet().toList().each { valueKey ->
        if (!methods.contains(valueKey)) values.remove(valueKey)
    }

    if (!methods.any { it in ["jasActive", "jasPassive", "hubitatPing", "thirdParty"] }) {
        reviewReason = statusValue ? "Status source not enabled or identified" : "No enabled status method"
    }
    if ((jasActiveDriver || jasPassiveDriver) && !statusValue) {
        reviewReason = "JAS method inferred from driver family; no status value returned in this scan"
    }

    String name = record.name?.toString() ?: ""
    String label = record.label?.toString() ?: name
    return [
        id: record.id?.toString() ?: "", name: name, label: label, driver: driver,
        methods: methods.unique(), values: values, healthValue: statusValue,
        lastActivity: lastActivity, lastActivityEpoch: lastActivityEpoch,
        needsReview: reviewReason ? true : false, reviewReason: reviewReason,
        hasBattery: hasBattery,
        battery: attrs.keySet().find { it.toString().equalsIgnoreCase("battery") } != null ? attrs[attrs.keySet().find { it.toString().equalsIgnoreCase("battery") }] : null
    ]
}

/** Normalize only unambiguous status values. Unknown values remain unresolved. */
private String normalizeHealthStatus(String raw) {
    if (raw == null) return ""
    String value = raw.toString().trim().toLowerCase()
    if (value.contains(":")) value = value.substring(value.indexOf(":") + 1).trim()
    value = value.replaceAll(/[._-]+/, " ").trim()
    if (value in ["online", "connected", "active", "reachable", "healthy", "good", "ok", "true", "1", "up", "responding"]) return "Healthy"
    if (value in ["offline", "disconnected", "inactive", "unreachable", "unhealthy", "poor", "dead", "failed", "failure", "error", "false", "0", "down", "not responding"]) return "Problem"
    return ""
}

private boolean methodEnabled(String key) {
    Map defaults = [
        jasActive:true, jasPassive:true, hubitatPing:true,
        thirdParty:true, lastActivity:true
    ]
    String settingName = [
        jasActive:"enableJasActive",
        jasPassive:"enableJasPassive",
        hubitatPing:"enableHubitatHealthCheck",
        thirdParty:"enableThirdPartyStatus",
        lastActivity:"enableLastActivity"
    ][key]
    if (!settingName) return false
    return settings[settingName] == null ? defaults[key] : settings[settingName] == true
}

/** Return true when an enabled status method has a recognized, usable value. */
private boolean hasUsableStatusHealthMethod(Map row) {
    List methods = (row.methods instanceof List) ? row.methods : []
    Map values = (row.values instanceof Map) ? row.values : [:]
    List<String> priority = ["jasActive", "jasPassive", "hubitatPing", "thirdParty"]
    return priority.any { String methodKey ->
        methodKey in methods && normalizeHealthStatus(values[methodKey]?.toString())
    }
}

private Integer getLastActivityCutoffHours() {
    try {
        Integer value = settings.lastActivityCutoffHours != null ? settings.lastActivityCutoffHours.toString().toInteger() : 24
        return Math.max(1, Math.min(720, value))
    } catch (ignored) { return 24 }
}

private Integer getCadenceHistorySize() {
    try {
        Integer value = settings.cadenceHistorySize != null ? settings.cadenceHistorySize.toString().toInteger() : 16
        return Math.max(4, Math.min(100, value))
    } catch (ignored) { return 16 }
}

/**
 * Learn and evaluate meaningful event cadence. Hubitat Last Activity is retained
 * as the universal fallback when event history is unavailable or insufficient.
 * Driver health attributes are never treated as genuine device reports.
 */
private void evaluateDeviceReporting(Map row, def platformDevice) {
    // A usable status method avoids cadence learning, but genuine Last Activity
    // must still be checked because recent activity can reconcile a stale/negative
    // driver status. Never count a driver-generated health event as device activity.
    if (hasUsableStatusHealthMethod(row)) {
        Long genuineLastActivity = row.lastActivityEpoch instanceof Number ? row.lastActivityEpoch as Long : null
        try {
            ["healthStatus", "onlineStatus"].each { String healthAttr ->
                def healthState = platformDevice?.currentState(healthAttr)
                if (healthState?.date instanceof Date && genuineLastActivity != null &&
                    Math.abs(genuineLastActivity - healthState.date.time) < 5000L) {
                    genuineLastActivity = null
                }
            }
        } catch (ignored) {}
        row.genuineLastActivityEpoch = genuineLastActivity
        row.reportingMethod = "Not required (usable status)"
        row.reportingIntervalHours = null
        row.reportingWindowHours = null
        row.reportingLastEvent = genuineLastActivity
        row.reportingHistoryCount = 0
        row.reportingHistoryAvailable = false
        return
    }

    if (!methodEnabled("lastActivity")) {
        String id = row.id?.toString() ?: ""
        Map allHistory = (state.reportingHistory instanceof Map) ? state.reportingHistory : [:]
        if (id && allHistory.containsKey(id)) {
            allHistory.remove(id)
            state.reportingHistory = allHistory
        }
        row.reportingMethod = "Disabled"
        row.reportingIntervalHours = null
        row.reportingWindowHours = null
        row.reportingLastEvent = null
        row.reportingHistoryCount = 0
        row.reportingHistoryAvailable = false
        return
    }

    final int MAX_EVENT_HISTORY = getCadenceHistorySize()
    final int MAX_GAPS = MAX_EVENT_HISTORY - 1
    final int MIN_GAPS = 3
    // Ignore tightly clustered event bursts when learning a normal reporting pace.
    // Match the conservative gate used by the reference health monitor: no gap
    // shorter than 30 minutes is allowed to define the expected cadence.
    final long MIN_GAP_MS = 30L * 60L * 1000L
    final long nowMs = now()
    String id = row.id?.toString() ?: ""
    Map allHistory = (state.reportingHistory instanceof Map) ? state.reportingHistory : [:]
    Map history = (allHistory[id] instanceof Map) ? allHistory[id] : [:]
    List<Long> eventTimes = []
    boolean historyRead = false

    if (platformDevice != null) {
        try {
            // Use the full available device event history; sample count, not age,
            // bounds the cadence-learning input. Hubitat returns the newest events.
            def events = platformDevice.eventsSince(new Date(0L), [max: MAX_EVENT_HISTORY])
            eventTimes = (events ?: []).findAll { ev ->
                ev?.name && !(ev.name.toString().equalsIgnoreCase("healthStatus") || ev.name.toString().equalsIgnoreCase("onlineStatus")) && ev.date != null
            }.collect { ev ->
                try { ev.date instanceof Date ? ev.date.time : Date.parse("yyyy-MM-dd'T'HH:mm:ssZ", ev.date.toString()).time }
                catch (ignored) { try { ev.date.toString().isNumber() ? ev.date.toString().toLong() : null } catch (ignored2) { null } }
            }.findAll { it != null && it <= nowMs }.unique().sort()
            historyRead = true
        } catch (Exception e) {
            logDebug "Meaningful event history unavailable for device ${id}: ${e.message}"
        }
    }

    // Persist a bounded event-gap history. Re-reading the latest available
    // events also seeds devices that were already active before this app update.
    List<Long> priorTimes = (history.lastEventTimes instanceof List) ? history.lastEventTimes.collect { it as Long } : []
    eventTimes = (priorTimes + eventTimes).findAll { it != null && it <= nowMs }.unique().sort().takeRight(MAX_EVENT_HISTORY)
    List<Long> gaps = []
    Long previous = null
    eventTimes.each { Long eventAt ->
        if (previous != null && eventAt > previous) {
            long gap = eventAt - previous
            if (gap >= MIN_GAP_MS) gaps << gap
        }
        previous = eventAt
    }
    if (gaps.size() > MAX_GAPS) gaps = gaps.takeRight(MAX_GAPS)

    // A meaningful event timestamp is authoritative for event-based monitoring.
    Long lastMeaningfulEvent = eventTimes ? eventTimes[-1] : null
    Long lastActivity = row.lastActivityEpoch instanceof Number ? row.lastActivityEpoch as Long : null

    // Hubitat Last Activity can be bumped by a driver publishing its own Offline
    // status. If that status event is effectively the Last Activity event, do not
    // let it masquerade as a device report.
    try {
        ["healthStatus", "onlineStatus"].each { String healthAttr ->
            def healthState = platformDevice?.currentState(healthAttr)
            if (healthState?.date instanceof Date && lastActivity != null && Math.abs(lastActivity - healthState.date.time) < 5000L) {
                lastActivity = (history.lastMeaningfulEvent ?: lastMeaningfulEvent) as Long
            }
        }
    } catch (ignored) {}

    Long effectiveLastReport = lastMeaningfulEvent
    if (lastActivity != null && (effectiveLastReport == null || lastActivity > effectiveLastReport)) effectiveLastReport = lastActivity
    // If a current driver health event is what advanced Last Activity, revert to
    // the last known genuine report rather than treating the health event as one.
    if (effectiveLastReport == null && history.lastMeaningfulEvent) effectiveLastReport = history.lastMeaningfulEvent as Long
    row.genuineLastActivityEpoch = effectiveLastReport

    if (lastMeaningfulEvent != null) history.lastMeaningfulEvent = lastMeaningfulEvent
    if (gaps.size() >= MIN_GAPS) {
        List<Long> sorted = gaps.sort()
        int mid = (int)(sorted.size() / 2)
        Long medianGap = sorted.size() % 2 ? sorted[mid] : ((sorted[mid - 1] + sorted[mid]) / 2L)
        // Three times the median interval allows normal variation while still
        // detecting a device that has stopped reporting.
        Long expectedWindow = Math.max(1L, medianGap * 3L)
        history.gaps = gaps
        history.medianGapMs = medianGap
        history.expectedWindowMs = expectedWindow
        history.lastLearnedAt = nowMs
        row.reportingMethod = "Learned event cadence"
        row.reportingIntervalHours = Math.round(medianGap / 3600000.0d * 100.0d) / 100.0d
        row.reportingWindowHours = Math.round(expectedWindow / 3600000.0d * 100.0d) / 100.0d
        row.reportingLastEvent = effectiveLastReport
        row.reportingHistoryCount = eventTimes.size()
        row.reportingHistoryAvailable = historyRead
    } else {
        row.reportingMethod = "Last Activity fallback"
        row.reportingIntervalHours = null
        row.reportingWindowHours = getLastActivityCutoffHours()
        row.reportingLastEvent = effectiveLastReport
        row.reportingHistoryCount = eventTimes.size()
        row.reportingHistoryAvailable = historyRead
    }

    // A learned cadence or the Last Activity fallback is a valid health
    // evaluation method. Do not leave the provisional "No recognized health
    // method" warning on a device that is successfully evaluated by either.
    if (row.reportingMethod in ["Learned event cadence", "Last Activity fallback"] &&
        row.reviewReason in ["No recognized health method", "Status source not identified",
                             "No enabled status method", "Status source not enabled or identified"]) {
        row.needsReview = false
        row.reviewReason = null
    }

    history.lastEventTimes = eventTimes.takeRight(MAX_EVENT_HISTORY)
    allHistory[id] = history
    state.reportingHistory = allHistory
}

/** Binary device-health result: explicit Offline fails; otherwise use learned
 * reporting cadence when available, and Last Activity as the universal fallback. */
private void classifyDeviceHealth(Map row) {
    List methods = (row.methods instanceof List) ? row.methods : []
    Map values = (row.values instanceof Map) ? row.values : [:]

    // Evaluate every enabled, applicable status method. Priority determines
    // which usable result controls the final classification; it does not stop
    // collection/evaluation of lower-priority methods.
    List<String> priority = ["jasActive", "jasPassive", "hubitatPing", "thirdParty"]
    Map methodResults = [:]
    String authoritativeMethod = null
    String authoritativeValue = null
    String authoritativeStatus = ""

    priority.each { String methodKey ->
        if (methodKey in methods) {
            String rawValue = values[methodKey]?.toString()
            String normalizedValue = normalizeHealthStatus(rawValue)
            methodResults[methodKey] = [
                enabled: true,
                value: rawValue,
                normalized: normalizedValue ?: "Unrecognized",
                usable: normalizedValue ? true : false
            ]

            // Keep evaluating subsequent methods, but retain the first usable
            // result because the list is ordered by the agreed authority.
            if (authoritativeMethod == null && normalizedValue) {
                authoritativeMethod = methodKey
                authoritativeValue = rawValue
                authoritativeStatus = normalizedValue
            }
        }
    }
    row.methodResults = methodResults
    row.authoritativeHealthMethod = authoritativeMethod
    row.authoritativeHealthValue = authoritativeValue

    // Recent genuine Hubitat activity is the first reconciliation gate. It
    // clears a negative driver status when activity occurred inside the user's
    // configured Last Activity window. Driver health events are excluded above.
    boolean lastActivityEnabled = methodEnabled("lastActivity")
    Long genuineActivity = row.genuineLastActivityEpoch instanceof Number ? row.genuineLastActivityEpoch as Long : null
    if (lastActivityEnabled && genuineActivity != null) {
        long activityAgeMs = Math.max(0L, now() - genuineActivity)
        long activityWindowMs = getLastActivityCutoffHours() * 3600000L
        if (activityAgeMs <= activityWindowMs) {
            row.healthClassification = "Healthy"
            row.healthReason = "Recent genuine Hubitat Last Activity within ${getLastActivityCutoffHours()}h window; overrides negative health status when present"
            return
        }
    }

    // If Last Activity is stale or unavailable, a recognized enabled status
    // method remains authoritative. Learned cadence is reserved for devices
    // without a usable status result.
    if (authoritativeMethod != null) {
        if (authoritativeStatus == "Problem") {
            row.healthClassification = "Problem"
            row.healthReason = "${authoritativeMethod} reports offline/unhealthy: ${authoritativeValue}"
        } else {
            row.healthClassification = "Healthy"
            row.healthReason = "${authoritativeMethod} reports healthy: ${authoritativeValue}"
        }
        return
    }

    // Last Activity / learned cadence is strictly the fallback when none of
    // the enabled status methods supplied a recognized result.
    if (lastActivityEnabled && row.reportingMethod in ["Learned event cadence", "Last Activity fallback"]) {
        Long lastReport = row.reportingLastEvent instanceof Number ? row.reportingLastEvent as Long : null
        Long allowedMs = row.reportingWindowHours != null ?
            (row.reportingWindowHours.toString().toBigDecimal() * 3600000L).toLong() : null

        if (lastReport != null && allowedMs != null) {
            long ageMs = Math.max(0L, now() - lastReport)
            if (ageMs > allowedMs) {
                long ageHours = Math.round(ageMs / 3600000.0d)
                row.healthClassification = "Problem"
                row.healthReason = "No device report for ${ageHours}h (allowed ${row.reportingWindowHours}h; ${row.reportingMethod})"
            } else {
                row.healthClassification = "Healthy"
                row.healthReason = "Device reported within its ${row.reportingWindowHours}h window (${row.reportingMethod})"
            }
            return
        }
    }

    row.healthClassification = "Problem"
    if (lastActivityEnabled) {
        row.healthReason = "No usable health status or Last Activity timestamp"
    } else {
        row.healthReason = methods.any { it in priority } ?
            "Enabled health methods did not return a recognized status" :
            "No health methods are enabled for this device"
    }
    row.needsReview = true
    row.reviewReason = row.healthReason
}

private String buildProblemTable(List rows) {
    if (!rows) return "None"
    String html = "<div style='overflow-x:auto;'><table style='width:100%;border-collapse:collapse;font-size:11px;'><tr style='background:#263746;color:#fff;'><th>Device</th><th>Finding</th><th>Last Activity</th><th>Battery</th></tr>"
    rows.each { row ->
        html += "<tr><td>${escapeHtml(row.label ?: row.name)}</td><td>${escapeHtml(row.healthReason)}</td><td>${escapeHtml(row.lastActivity)}</td><td>${escapeHtml(row.battery)}</td></tr>"
    }
    return html + "</table></div>"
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
    if (state.problemDevices instanceof List && settings.healthBatteryTile) {
        runIn(3, "publishTileSnapshot")
    }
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
