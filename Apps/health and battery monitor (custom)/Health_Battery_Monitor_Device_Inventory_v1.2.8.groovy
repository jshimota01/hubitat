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
 *   v1.2.8  12/20/26  jshimota  Make Scan Actions & Diagnostics and Dashboard
 *                               Tile Integration independently collapsible;
 *                               default both sections to collapsed.
 *   v1.2.7  12/20/26  jshimota  Move Dashboard Tile Integration below the
 *                               inventory/report sections, immediately above
 *                               App Preferences & Logging Options.
 *   v1.2.6  12/20/26  jshimota  Combine health method configuration and
 *                               classification into one section. Group Scan Now
 *                               with the restored independent diagnostic scan
 *                               and report.
 *   v1.2.5  12/20/26  jshimota  Treat Hubitat HealthCheck/Ping declarations as
 *                               driver-remediation candidates, not proof that
 *                               ping works. Use genuine Last Activity as the
 *                               interim 30-hour health signal and expose a
 *                               dedicated remediation count and table note.
 *   v1.2.4  12/20/26  jshimota  Apply 30-hour Hubitat HealthCheck and 24-hour
 *                               third-party healthStatus/onlineStatus freshness
 *                               periods during actual health classification.
 *   v1.2.1  12/20/26  jshimota  Display the health-check evaluation periods
 *                               beside each exclusive classification count.
 *                               Hard-code the agreed 36-hour Last Activity
 *                               window and remove its user preference.
 *   v1.2.0  12/20/26  jshimota  Rebuild normal inventory scans as complete
 *                               device audits with exclusive priority-based
 *                               health-check assignment, independent third-party
 *                               status methods, reconciliation safeguards, and
 *                               consistent classification/report filtering.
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

static String version() { return '1.2.8' }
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

        section("<b>Health Check Configuration &amp; Classification</b>") {
            paragraph "<i>Enable the health methods this app should use. These settings control classification and tile findings. No device commands, pings, refreshes, or active connectivity tests are issued.</i>"
            input name: "enableJasActive", type: "bool", title: "Enable JAS Active Request/Response Health Check", defaultValue: true
            input name: "enableJasPassive", type: "bool", title: "Enable JAS Device Initiated Health Check", defaultValue: true
            input name: "enableHubitatHealthCheck", type: "bool", title: "Enable Hubitat HealthCheck", defaultValue: true
            input name: "enableThirdPartyHealth", type: "bool", title: "Enable Third-Party Health Status Health Check", defaultValue: true
            input name: "enableThirdPartyOnline", type: "bool", title: "Enable Third-Party Online Status Health Check", defaultValue: true
            input name: "enableLastActivity", type: "bool", title: "Enable Last Activity Health Check", defaultValue: true
            input name: "enableLearnedCadence", type: "bool", title: "Enable Learned Reporting Cadence Health Check", defaultValue: true
            paragraph "<i>Health checks are assigned exclusively in priority order: JAS Active, JAS Device Initiated, Hubitat HealthCheck, Third-Party Health Status, Third-Party Online Status, Last Activity, then Learned Reporting Cadence.</i>"

        paragraph "<b>Learned Cadence Configuration</b>"
            paragraph "<i>Learned cadence is the final health-check method. It is considered only when no higher-priority enabled method applies and Last Activity cannot provide a usable timestamp. At least three meaningful event gaps are required.</i>"
            input name: "cadenceHistorySize", type: "number", title: "Maximum event samples retained per device",
                defaultValue: 16, range: "4..100", required: true
            paragraph "<i>Default: 16 events (up to 15 reporting intervals). Increase this for a larger sample or reduce it to limit stored history and processing. The setting applies only to devices that need learned cadence.</i>"
            paragraph "<b>Current sample size:</b> ${getCadenceHistorySize()} events"

        paragraph "<b>Inventory Scan</b>"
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

            Map counts = (state.methodCounts instanceof Map) ? state.methodCounts : [:]
            paragraph "<i>Each device is assigned to exactly one enabled health check, using the priority shown below. Devices are reassessed on every scheduled scan and Scan Now.</i>"
            paragraph "JAS Active Request/Response Health Check: <b>${counts.jasActive ?: 0}</b> devices — <b>Period:</b> Every scheduled app scan (${settings.scanInterval ?: 24} hours)"
            paragraph "JAS Device Initiated Health Check: <b>${counts.jasPassive ?: 0}</b> devices — <b>Period:</b> 30 hours (24-hour expected reporting interval + 6-hour grace; FAILED after 30 hours without a genuine device report)"
            paragraph "Hubitat HealthCheck: <b>${counts.hubitatPing ?: 0}</b> devices — <b>Period:</b> 30 hours (interim genuine Last Activity window; Ping implementation is not assumed functional)"
            Integer hubitatPingCandidates = (state.hubitatPingCandidateCount instanceof Number) ? state.hubitatPingCandidateCount as Integer : 0
            paragraph "<b>Hubitat Ping driver remediation candidates:</b> ${hubitatPingCandidates} devices. This includes every device declaring HealthCheck or ping, even when a higher-priority health check owns its exclusive classification. Driver command/capability declarations are inventoried for later replacement; the app does not execute Ping or treat healthStatus=online as proof that Ping works."
            paragraph "Third-Party Health Status Health Check: <b>${counts.thirdPartyHealth ?: 0}</b> devices — <b>Period:</b> 24 hours (FAILED when healthStatus has not updated within 24 hours)"
            paragraph "Third-Party Online Status Health Check: <b>${counts.thirdPartyOnline ?: 0}</b> devices — <b>Period:</b> 24 hours (FAILED when onlineStatus has not updated within 24 hours)"
            paragraph "Last Activity Health Check: <b>${counts.lastActivity ?: 0}</b> devices — <b>Period:</b> 36 hours"
            paragraph "Learned Reporting Cadence Health Check: <b>${counts.learnedCadence ?: 0}</b> devices — <b>Period:</b> 3 × learned median reporting interval"
            paragraph "Needs Review: <b>${counts.review ?: 0}</b> devices"
            Map healthCounts = (state.healthCounts instanceof Map) ? state.healthCounts : [:]
            paragraph "<b>Device health:</b> ${healthCounts.healthy ?: 0} Healthy; ${healthCounts.problem ?: 0} Failed; ${healthCounts.review ?: 0} requiring review."
            if (state.problemDevices instanceof List && state.problemDevices) {
                paragraph "<b>Devices currently classified as problems</b>"
                paragraph buildProblemTable(state.problemDevices)
            } else {
                paragraph "<b>Problem devices:</b> None identified in the latest successful scan."
            }
        }

        section("<b>Scan Actions &amp; Diagnostics</b>", hideable: true, hidden: true) {
            paragraph "<i>Scan Now performs the normal full inventory audit and updates health classifications. The diagnostic scan independently inventories every exposed health indicator without changing normal classifications or issuing device commands.</i>"
            input name: "btnScanNow", type: "button", title: "Scan Now"
            input name: "btnDiagnosticHealthScan", type: "button", title: "Run Diagnostic Health Check Scan"
            if (state.diagnosticHealthScanAt) {
                paragraph "<b>Last diagnostic scan:</b> ${escapeHtml(state.diagnosticHealthScanAt.toString())}"
                paragraph "<b>Devices inspected:</b> ${state.diagnosticHealthDeviceCount ?: 0}"
                paragraph escapeHtml(state.diagnosticHealthSummary ?: "No summary available.")
                paragraph buildDiagnosticHealthTable((state.diagnosticHealthRows instanceof List) ? state.diagnosticHealthRows : [])
            } else {
                paragraph "<i>No diagnostic health scan has been run yet.</i>"
            }
        }

        section("<b>Show Devices by Health Check Type</b>") {
            input name: "methodFilter", type: "enum", title: "Show devices", defaultValue: "", options: [
                "": "Select a health check report...",
                "jasActive": "JAS Active Request/Response Health Check",
                "jasPassive": "JAS Device Initiated Health Check",
                "hubitatPing": "Hubitat HealthCheck",
                "hubitatPingReview": "Hubitat Ping Driver Remediation Candidates",
                "thirdPartyHealth": "Third-Party Health Status Health Check",
                "thirdPartyOnline": "Third-Party Online Status Health Check",
                "lastActivity": "Last Activity Health Check",
                "learnedCadence": "Learned Reporting Cadence Health Check",
                "review": "Needs Review"
            ], submitOnChange: true
            String selectedReport = settings.methodFilter?.toString() ?: ""
            if (selectedReport) {
                List filtered = filterInventoryRows((state.inventory instanceof List) ? state.inventory : [], selectedReport)
                paragraph "<b>Matching devices: ${filtered.size()}</b>"
                paragraph buildInventoryTable(filtered)
            } else {
                paragraph "<i>Select a health check type to display its devices. No device list is shown by default.</i>"
            }
        }

        section("<b>Complete Device Inventory (${state.deviceCount ?: 0})</b>", hideable: true, hidden: true) {
            paragraph "<i>Complete audit detail for every discovered device, including all exposed health attributes and the single assigned health-check method.</i>"
            paragraph buildInventoryTable((state.inventory instanceof List) ? state.inventory : [])
        }

        section("<b>Dashboard Tile Integration</b>", hideable: true, hidden: true) {
            input name: "healthBatteryTile", type: "capability.notification", title: "Health & Battery Monitor Tile Device", required: false, multiple: false
            paragraph "<i>The app evaluates every device and sends the tile a finished display snapshot. The tile only renders the findings it receives. JD Battery Monitor continues supplying supplemental battery findings.</i>"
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
    if (!filterKey) return []
    if (filterKey == "review") return rows.findAll { it.needsReview == true || it.healthClassification == "Problem" && !it.assignedHealthCheck }
    if (filterKey == "hubitatPingReview") return rows.findAll { it.candidateHubitat == true }
    return rows.findAll { (it.assignedHealthCheck ?: "") == filterKey }
}

private String healthCheckLabel(String key) {
    Map labels = [jasActive:"JAS Active Request/Response Health Check",
        jasPassive:"JAS Device Initiated Health Check", hubitatPing:"Hubitat HealthCheck",
        thirdPartyHealth:"Third-Party Health Status Health Check",
        thirdPartyOnline:"Third-Party Online Status Health Check",
        lastActivity:"Last Activity Health Check", learnedCadence:"Learned Reporting Cadence Health Check"]
    return labels[key] ?: "Needs Review"
}

private String buildInventoryTable(List rows) {
    if (!rows) return "No devices match this view."
    String html = "<div style='overflow-x:auto;'><table style='width:100%;border-collapse:collapse;font-size:10px;'>" +
        "<tr style='background:#263746;color:#fff;'><th>ID</th><th>Device</th><th>Driver</th><th>Assigned Health Check</th><th>Driver Action</th><th>healthStatus</th><th>healthStatus Updated</th><th>onlineStatus</th><th>onlineStatus Updated</th><th>Last Activity</th><th>Reporting Interval (h)</th><th>Expected Window (h)</th><th>Health Result</th><th>Review</th></tr>"
    rows.each { row ->
        boolean failed = row.healthClassification == "Problem"
        boolean needsReview = row.needsReview == true
        String rowStyle = failed ? "background:#fde2e2;color:#7f1d1d;" : (needsReview ? "background:#fff4cc;color:#713f12;" : "")
        String healthLabel = failed ? "<b style='color:#b91c1c;'>FAILED</b>" : "<b style='color:#15803d;'>HEALTHY</b>"
        String reviewLabel = needsReview ? "<b style='color:#a16207;'>REVIEW: ${escapeHtml(row.reviewReason ?: 'Classification needs review')}</b>" : escapeHtml(row.reviewReason ?: "")
        html += "<tr style='${rowStyle}'><td>${escapeHtml(row.id)}</td><td>${escapeHtml(row.label ?: row.name)}</td><td>${escapeHtml(row.driver)}</td>" +
            "<td>${escapeHtml(healthCheckLabel(row.assignedHealthCheck?.toString()))}</td><td>${escapeHtml(row.hubitatDriverReview ? 'REMEDIATION PENDING — Ping implementation unverified' : '')}</td><td>${escapeHtml(row.values?.healthStatus ?: '')}</td><td>${escapeHtml(row.values?.healthStatusUpdated ?: '')}</td><td>${escapeHtml(row.values?.onlineStatus ?: '')}</td><td>${escapeHtml(row.values?.onlineStatusUpdated ?: '')}</td>" +
            "<td>${escapeHtml(row.lastActivity ?: '')}</td><td>${escapeHtml(row.reportingIntervalHours ?: '')}</td><td>${escapeHtml(row.reportingWindowHours ?: '')}</td>" +
            "<td>${healthLabel}${row.healthReason ? ' — ' + escapeHtml(row.healthReason) : ''}</td><td>${reviewLabel}</td></tr>"
    }
    return html + "</table></div>"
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
        Map counts = [jasActive:0, jasPassive:0, hubitatPing:0, thirdPartyHealth:0, thirdPartyOnline:0, lastActivity:0, learnedCadence:0, review:0]
        Map healthCounts = [problem:0, healthy:0, review:0]
        int errors = 0

        payload.each { deviceRecord ->
            try {
                def platformDevice = platformDevices[deviceRecord?.id?.toString()]
                Map row = inspectMakerApiRecord(deviceRecord as Map, platformDevice)
                // First resolve the authoritative status methods. Learned cadence
                // is only collected when none of those methods returns a usable result.
                assignExclusiveHealthCheck(row)
                evaluateDeviceReporting(row, platformDevice)
                if (!row.assignedHealthCheck) {
                    row.assignedHealthCheck = row.reportingMethod == "Learned event cadence" && methodEnabled("learnedCadence") ? "learnedCadence" :
                        (row.reportingMethod == "Last Activity fallback" && methodEnabled("lastActivity") ? "lastActivity" : "")
                    row.methods = row.assignedHealthCheck ? [row.assignedHealthCheck] : []
                }
                if (!row.assignedHealthCheck) {
                    row.needsReview = true
                    row.reviewReason = row.reviewReason ?: "No enabled health check could be assigned"
                }
                classifyDeviceHealth(row)
                inventory << row
                if (row.healthClassification == "Problem") healthCounts.problem++
                else if (row.healthClassification == "Healthy") healthCounts.healthy++
                if (row.needsReview) healthCounts.review++
                String assigned = row.assignedHealthCheck?.toString()
                if (assigned && counts.containsKey(assigned)) counts[assigned] = (counts[assigned] ?: 0) + 1
                if (row.needsReview || !row.assignedHealthCheck) counts.review = (counts.review ?: 0) + 1
            } catch (Exception e) {
                errors++
                logWarn "Could not classify one Maker API device record: ${e.message}"
            }
        }

        inventory.sort { a, b ->
            (a.label ?: a.name ?: "").toString().compareToIgnoreCase((b.label ?: b.name ?: "").toString())
        }

        if (errors > 0 || inventory.size() != payload.size()) {
            state.lastScanResult = "Audit incomplete: ${errors} record errors; previous complete inventory retained"
            logWarn "Inventory audit rejected: ${inventory.size()} of ${payload.size()} records classified. Previous complete inventory and tile snapshot retained."
            scheduleNextInventoryScan()
            return
        }

        // Remove learned reporting history for devices no longer in the inventory.
        Map reportingHistory = (state.reportingHistory instanceof Map) ? state.reportingHistory : [:]
        Set activeDeviceIds = inventory.collect { it.id?.toString() } as Set
        reportingHistory.keySet().findAll { !(it.toString() in activeDeviceIds) }.each { reportingHistory.remove(it) }
        state.reportingHistory = reportingHistory

        state.inventory = inventory
        state.methodCounts = counts
        state.hubitatPingCandidateCount = inventory.count { it.candidateHubitat == true }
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
    Set<String> commandNames = commandRecords.collect { item -> (item instanceof Map ? item.command : item)?.toString()?.toLowerCase() }.findAll { it } as Set
    String driver = record.type?.toString() ?: ""
    String driverLower = driver.toLowerCase()
    boolean hasBattery = capabilityNames.contains("battery") || attributeNames.contains("battery")
    boolean jasActiveDriver = (driverLower.contains("jasco/ge") || driverLower.contains("third reality plug") ||
        driverLower.contains("third reality gen 3 outlet") || driverLower.contains("third reality rgbw bulb") ||
        driverLower.contains("third reality night light") || driverLower.contains("kasa-tplink"))
    boolean jasPassiveDriver = (driverLower.contains("third reality motion sensor") || driverLower.contains("third reality contact sensor") ||
        driverLower.contains("third reality temperature & humidity") || driverLower.contains("ewelink ms01") ||
        (hasBattery && driverLower.contains("jshimota")))
    def healthKey = attrs.keySet().find { it.toString().equalsIgnoreCase("healthStatus") }
    def onlineKey = attrs.keySet().find { it.toString().equalsIgnoreCase("onlineStatus") }
    String healthValue = healthKey == null || attrs[healthKey] == null ? "" : "healthStatus: ${attrs[healthKey]}"
    String onlineValue = onlineKey == null || attrs[onlineKey] == null ? "" : "onlineStatus: ${attrs[onlineKey]}"
    String statusValue = normalizeHealthStatus(healthValue) ? healthValue : (normalizeHealthStatus(onlineValue) ? onlineValue : (healthValue ?: onlineValue))
    boolean hubitatHealth = capabilityNames.contains("healthcheck") || commandNames.contains("ping")
    String lastActivity = ""
    Long lastActivityEpoch = null
    try {
        Date activityDate = platformDevice?.getLastActivity()
        if (activityDate != null) {
            lastActivityEpoch = activityDate.time
            lastActivity = activityDate.format("yyyy-MM-dd HH:mm:ss", location.timeZone)
        }
    } catch (Exception activityError) { logDebug "Last Activity lookup failed for device ${record.id}: ${activityError.message}" }
    String healthStatusUpdated = ""
    String onlineStatusUpdated = ""
    Long healthStatusUpdatedEpoch = null
    Long onlineStatusUpdatedEpoch = null
    try {
        def healthState = platformDevice?.currentState("healthStatus")
        if (healthState?.date instanceof Date) {
            healthStatusUpdatedEpoch = healthState.date.time
            healthStatusUpdated = healthState.date.format("yyyy-MM-dd HH:mm:ss", location.timeZone)
        }
        def onlineState = platformDevice?.currentState("onlineStatus")
        if (onlineState?.date instanceof Date) {
            onlineStatusUpdatedEpoch = onlineState.date.time
            onlineStatusUpdated = onlineState.date.format("yyyy-MM-dd HH:mm:ss", location.timeZone)
        }
    } catch (ignored) {}
    Map values = [healthStatus:healthValue, onlineStatus:onlineValue,
                  healthStatusUpdated:healthStatusUpdated, onlineStatusUpdated:onlineStatusUpdated,
                  healthStatusUpdatedEpoch:healthStatusUpdatedEpoch, onlineStatusUpdatedEpoch:onlineStatusUpdatedEpoch]
    String name = record.name?.toString() ?: ""
    String label = record.label?.toString() ?: name
    return [id:record.id?.toString() ?: "", name:name, label:label, driver:driver,
        candidateJasActive:jasActiveDriver, candidateJasPassive:jasPassiveDriver, candidateHubitat:hubitatHealth,
        hubitatDriverReview:hubitatHealth,
        candidateThirdPartyHealth:(healthKey != null), candidateThirdPartyOnline:(onlineKey != null),
        methods:[], values:values, healthValue:statusValue, lastActivity:lastActivity,
        lastActivityEpoch:lastActivityEpoch, needsReview:false, reviewReason:"", hasBattery:hasBattery,
        battery:(attributeNames.contains("battery") ? attrs[attrs.keySet().find { it.toString().equalsIgnoreCase("battery") }] : null)]
}

/** Assign exactly one enabled health check in the agreed priority order. */
private void assignExclusiveHealthCheck(Map row) {
    List priority = [
        [key:"jasActive", candidate:"candidateJasActive"],
        [key:"jasPassive", candidate:"candidateJasPassive"],
        [key:"hubitatPing", candidate:"candidateHubitat"],
        [key:"thirdPartyHealth", candidate:"candidateThirdPartyHealth"],
        [key:"thirdPartyOnline", candidate:"candidateThirdPartyOnline"]
    ]
    Map selected = priority.find { item -> row[item.candidate] == true && methodEnabled(item.key) }
    if (selected) {
        row.assignedHealthCheck = selected.key
        row.methods = [selected.key]
        String raw = selected.key == "thirdPartyHealth" ? row.values?.healthStatus :
                     (selected.key == "thirdPartyOnline" ? row.values?.onlineStatus : row.healthValue)
        row.values[selected.key] = raw
        row.healthValue = raw
    } else {
        row.assignedHealthCheck = ""
        row.methods = []
    }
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
    Map defaults = [jasActive:true, jasPassive:true, hubitatPing:true, thirdPartyHealth:true,
                    thirdPartyOnline:true, lastActivity:true, learnedCadence:true]
    Map settingNames = [jasActive:"enableJasActive", jasPassive:"enableJasPassive",
        hubitatPing:"enableHubitatHealthCheck", thirdPartyHealth:"enableThirdPartyHealth",
        thirdPartyOnline:"enableThirdPartyOnline", lastActivity:"enableLastActivity",
        learnedCadence:"enableLearnedCadence"]
    String settingName = settingNames[key]
    if (!settingName) return false
    if (key == "thirdPartyHealth" && settings.enableThirdPartyHealth == null && settings.enableThirdPartyStatus != null) return settings.enableThirdPartyStatus == true
    if (key == "thirdPartyOnline" && settings.enableThirdPartyOnline == null && settings.enableThirdPartyStatus != null) return settings.enableThirdPartyStatus == true
    return settings[settingName] == null ? defaults[key] : settings[settingName] == true
}

/** Return true when an enabled status method has a recognized, usable value. */
private boolean hasUsableStatusHealthMethod(Map row) {
    if (!(row.assignedHealthCheck in ["jasActive", "jasPassive", "hubitatPing", "thirdPartyHealth", "thirdPartyOnline"])) return false
    String raw = row.assignedHealthCheck == "thirdPartyHealth" ? row.values?.healthStatus?.toString() :
        (row.assignedHealthCheck == "thirdPartyOnline" ? row.values?.onlineStatus?.toString() : row.healthValue?.toString())
    return normalizeHealthStatus(raw) != ""
}

/** Fixed JAS Device Initiated reporting timeout: 24-hour expected report plus 6-hour grace. */
private Integer getJasPassiveCutoffHours() {
    return 30
}

/** Fixed Last Activity fallback period agreed for health evaluation. */
private Integer getLastActivityCutoffHours() {
    return 36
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

    if (!methodEnabled("lastActivity") && !methodEnabled("learnedCadence")) {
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

    // Last Activity is higher priority than learned cadence. Use cadence only
    // when Hubitat has no usable Last Activity timestamp for this device.
    if (methodEnabled("lastActivity") && lastActivity != null) {
        row.reportingMethod = "Last Activity fallback"
        row.reportingIntervalHours = null
        row.reportingWindowHours = getLastActivityCutoffHours()
        row.reportingLastEvent = effectiveLastReport
        row.reportingHistoryCount = eventTimes.size()
        row.reportingHistoryAvailable = historyRead
        history.lastEventTimes = eventTimes.takeRight(MAX_EVENT_HISTORY)
        allHistory[id] = history
        state.reportingHistory = allHistory
        return
    }

    if (methodEnabled("learnedCadence") && gaps.size() >= MIN_GAPS) {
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
    } else if (methodEnabled("lastActivity")) {
        row.reportingMethod = "Last Activity fallback"
        row.reportingIntervalHours = null
        row.reportingWindowHours = getLastActivityCutoffHours()
        row.reportingLastEvent = effectiveLastReport
        row.reportingHistoryCount = eventTimes.size()
        row.reportingHistoryAvailable = historyRead
    } else {
        row.reportingMethod = "Disabled"
        row.reportingIntervalHours = null
        row.reportingWindowHours = null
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

    // JAS Device Initiated devices are expected to report within 24 hours.
    // Allow six additional hours, then fail once the last genuine device report
    // is older than 30 hours. Driver-generated health events are excluded from
    // genuineLastActivityEpoch by evaluateDeviceReporting().
    if (row.assignedHealthCheck == "jasPassive") {
        Long lastReport = row.genuineLastActivityEpoch instanceof Number ? row.genuineLastActivityEpoch as Long : null
        if (lastReport != null) {
            long ageMs = Math.max(0L, now() - lastReport)
            long allowedMs = getJasPassiveCutoffHours() * 3600000L
            if (ageMs > allowedMs) {
                long ageHours = Math.round(ageMs / 3600000.0d)
                row.healthClassification = "Problem"
                row.healthReason = "No JAS Device Initiated report for ${ageHours}h (allowed ${getJasPassiveCutoffHours()}h; expected within 24h plus 6h grace)"
            } else {
                row.healthClassification = "Healthy"
                row.healthReason = "JAS Device Initiated report received within ${getJasPassiveCutoffHours()}h window (24h expected plus 6h grace)"
            }
        } else {
            row.healthClassification = "Problem"
            row.healthReason = "No genuine device-initiated report timestamp available to evaluate the 30h period"
            row.needsReview = true
            row.reviewReason = row.healthReason
        }
        return
    }

    // Hubitat HealthCheck/Ping declarations are retained as a remediation
    // inventory only. A declared command/capability does not prove that ping()
    // is implemented or functional. Until the drivers are repaired, use genuine
    // Last Activity as an interim 30-hour signal and do not trust healthStatus
    // as evidence that Hubitat Ping itself succeeded. The app never invokes ping.
    if (row.assignedHealthCheck == "hubitatPing") {
        Long lastReport = row.genuineLastActivityEpoch instanceof Number ? row.genuineLastActivityEpoch as Long : null
        long allowedMs = 30L * 3600000L
        if (lastReport == null) {
            row.healthClassification = "Problem"
            row.healthReason = "Hubitat Ping is declared but unverified; no genuine Last Activity timestamp is available for the interim 30h check"
            row.needsReview = true
            row.reviewReason = "Hubitat Ping driver remediation pending; Ping implementation is unverified"
        } else {
            long ageMs = Math.max(0L, now() - lastReport)
            if (ageMs > allowedMs) {
                long ageHours = Math.round(ageMs / 3600000.0d)
                row.healthClassification = "Problem"
                row.healthReason = "Hubitat Ping is declared but unverified; genuine Last Activity is ${ageHours}h old (interim limit 30h)"
            } else {
                row.healthClassification = "Healthy"
                row.healthReason = "Genuine Last Activity is within the interim 30h window; Hubitat Ping implementation remains unverified and requires driver remediation"
            }
        }
        return
    }

    // Third-party status methods require a recent update to their exact attribute.
    if (row.assignedHealthCheck in ["thirdPartyHealth", "thirdPartyOnline"]) {
        String methodKey = row.assignedHealthCheck.toString()
        String statusAttribute = methodKey == "thirdPartyOnline" ? "onlineStatus" : "healthStatus"
        Long updatedAt = methodKey == "thirdPartyOnline" ?
            (values.onlineStatusUpdatedEpoch instanceof Number ? values.onlineStatusUpdatedEpoch as Long : null) :
            (values.healthStatusUpdatedEpoch instanceof Number ? values.healthStatusUpdatedEpoch as Long : null)
        Integer allowedHours = 24
        String raw = methodKey == "thirdPartyOnline" ? values.onlineStatus?.toString() : values.healthStatus?.toString()
        String normalized = normalizeHealthStatus(raw)
        if (updatedAt == null) {
            row.healthClassification = "Problem"
            row.healthReason = "${methodKey} has no usable ${statusAttribute} update timestamp to evaluate the ${allowedHours}h period"
            row.needsReview = true
            row.reviewReason = row.healthReason
            return
        }
        long ageMs = Math.max(0L, now() - updatedAt)
        long allowedMs = allowedHours * 3600000L
        if (ageMs > allowedMs) {
            long ageHours = Math.round(ageMs / 3600000.0d)
            row.healthClassification = "Problem"
            row.healthReason = "${statusAttribute} has not updated for ${ageHours}h (allowed ${allowedHours}h)"
            return
        }
        if (normalized == "Problem") {
            row.healthClassification = "Problem"
            row.healthReason = "${statusAttribute} reports offline/unhealthy: ${raw} (updated within ${allowedHours}h)"
            return
        }
        if (normalized == "Healthy") {
            row.healthClassification = "Healthy"
            row.healthReason = "${statusAttribute} reports healthy: ${raw} (updated within ${allowedHours}h)"
            return
        }
        row.healthClassification = "Problem"
        row.healthReason = "${statusAttribute} value is not recognized: ${raw ?: 'empty'}"
        row.needsReview = true
        row.reviewReason = row.healthReason
        return
    }

    // Evaluate every enabled, applicable status method. Priority determines
    // which usable result controls the final classification; it does not stop
    // collection/evaluation of lower-priority methods.
    List<String> priority = ["jasActive", "jasPassive", "hubitatPing", "thirdPartyHealth", "thirdPartyOnline"]
    Map methodResults = [:]
    String authoritativeMethod = null
    String authoritativeValue = null
    String authoritativeStatus = ""

    priority.each { String methodKey ->
        if (methodKey in methods) {
            String rawValue = (methodKey == "thirdPartyHealth" ? values.healthStatus :
                (methodKey == "thirdPartyOnline" ? values.onlineStatus : row.healthValue))?.toString()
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

    // Last Activity is evaluated only after all higher-priority status checks.
    boolean lastActivityEnabled = methodEnabled("lastActivity")
    Long genuineActivity = row.genuineLastActivityEpoch instanceof Number ? row.genuineLastActivityEpoch as Long : null
    if (lastActivityEnabled && genuineActivity != null) {
        long activityAgeMs = Math.max(0L, now() - genuineActivity)
        long activityWindowMs = getLastActivityCutoffHours() * 3600000L
        if (activityAgeMs <= activityWindowMs) {
            row.healthClassification = "Healthy"
            row.healthReason = "Recent genuine Hubitat Last Activity within ${getLastActivityCutoffHours()}h window"
            return
        }
    }

    // Last Activity / learned cadence is strictly the fallback when none of
    // the enabled status methods supplied a recognized result.
    boolean reportingFallbackEnabled = (row.reportingMethod == "Last Activity fallback" && methodEnabled("lastActivity")) ||
        (row.reportingMethod == "Learned event cadence" && methodEnabled("learnedCadence"))
    if (reportingFallbackEnabled) {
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
