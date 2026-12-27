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
 *   Health is evaluated from recognized driver status and Last Activity. Meaningful
 *   event cadence is collected separately as informational device-reporting data.
 *   No device commands, pings, refreshes, radio checks, or connectivity probes.
 *
 * Setup:
 *   1. Install as a Hubitat User App and add an instance.
 *   2. Choose the scheduled inventory scan interval.
 *   3. Run Scan Now or allow the first scheduled scan to complete.
 *   4. Review Device Health Reports and Device Battery Reports independently.
 *
 * Changelog:
 * v1.7.4 12/25/26  jshimota  Use the stable 'Health & Battery Monitor' prefix for all app event log entries; retain the installed app label and version display unchanged.
 * v1.7.3 12/25/26  jshimota  Publish authoritative battery-condition counts and Weak/Failing device details with the finished tile snapshot; prevent supplemental JD notifications from changing tile battery totals.
 * v1.7.2 12/24/26  jshimota  Recognize descriptive powerSource values such as 'Mains (single phase, battery backup)' as AC evidence so dual-powered thermostats are classified correctly.
 * v1.7.1 12/25/26  jshimota  Arrange the three configurable battery condition waterlines in a three-column row to reduce vertical space; retain existing defaults and validation.
 * v1.7.0 12/24/26  jshimota  Restore Device Health Reports as the first section and expanded by default; keep Device Battery Reports immediately below it and collapsed by default. Preserve independent report selectors and all existing inventory behavior.
 * v1.6.6 12/25/26  jshimota  Default all collapsible report and configuration sections to collapsed so the app page opens in a clear top-level overview.
 * v1.6.5 12/25/26  jshimota  Replace per-device free-text battery type fields with a standardized grouped battery chemistry/format selector; retain quantity fields.
 * v1.6.4 12/25/26  jshimota  Move per-device Battery Type & Quantity inputs into their own top-level collapsible section beneath Device Battery Reports; default collapsed.
 * v1.6.3 12/24/26  jshimota  Give the Device Health and Device Battery report selectors distinct preference titles to prevent Hubitat UI collisions; retain unique setting names.
 * v1.6.2 12/24/26  jshimota  Base JAS battery power classification on the existing Device Health JAS Active / JAS Device Initiated interface detection, not driver namespace text.
 * v1.6.1 12/24/26  jshimota  Fix malformed escaping in the battery-change report table header onclick attribute.
 * v1.6.0 12/25/26  jshimota  Add independent Device Battery Reports section with battery summary, six power classifications, configurable condition waterlines, complete inventory and filtered reports, battery-change history, and per-device battery type/quantity metadata.
 * v1.5.15 12/24/26  jshimota  Extend clickable Hubitat device-detail links to the separate Diagnostic Health report table; all device-list report renderers now use the shared deviceLabelLink() helper.
 * v1.5.14 12/24/26  jshimota  Make device names/labels clickable links to the Hubitat device detail page (/device/edit/{deviceId}) in inventory, cadence, and problem reports; open in a new tab.
 * v1.5.13 12/24/26  jshimota  Force traffic-light status text colors at both Status cell and value levels with inline !important to override Hubitat page/table CSS; retain health-classification-based red/orange distinction in every report.
 * v1.5.12 12/24/26  jshimota  Apply consistent green/ orange/ red status text across every Display report, including the cadence report.
 * v1.5.11 12/22/26  jshimota  Audit every report renderer and remove the obsolete Ping-specific Driver Note field from report data; retain Ping declaration details in health results and remediation summary only.
 * v1.5.10 12/22/26  jshimota  Remove the Ping-specific Driver Note column from the complete inventory and all report views; retain Ping declaration details in the health result where relevant.
 * v1.5.9  12/22/26  jshimota  Separate informational reporting-cadence profiles from health evaluation; collect bounded event history for all devices during the existing scheduled scan and add a dedicated Display Cadence report.
 * v1.5.8  12/22/26  jshimota  Harden report-table sorting so ascending/descending toggles consistently reverse numeric, date, and text columns while keeping empty values at the bottom.
 * v1.5.7  12/22/26  jshimota  Simplify all Display report tables: show concise status values, shorten reporting headers, remove redundant Review column, combine review details into Health Result, and add zebra striping with distinct problem/review highlighting.
 * v1.5.6  12/22/26  jshimota  Exclude Ping-declaring devices from both JAS classifications; independently report every Hubitat HealthCheck capability or ping command declaration.
 * v1.5.3  12/22/26  jshimota  Redesign health summary block: uppercase table headers, clarify device counts and evaluation rules, integrate health totals with scan status, and de-emphasize priority information.
 * v1.5.2  12/22/26  jshimota  Fix Groovy compilation of report-table sorting script by using JavaScript trim() instead of regex backslashes in the Groovy multiline string.
 * v1.5.1  12/22/26  jshimota  Move Device Health Reports to the first collapsible section; make every table in health reports sortable by column; retain expanded-by-default report section for Hubitat 2.4.4.156.
 * v1.5.0  12/22/26  jshimota  Replace JAS Device Initiated driver-name detection with Battery + healthStatus and no Health Check command; remove health-method enable switches; consolidate app settings, tile integration, reports, inventory, and diagnostics into reordered collapsible sections with Complete Device Inventory as the default report.
 * v1.4.0  12/22/26  jshimota  Replace all JAS Active driver-name detection with the shared Health Check command + healthStatus attribute interface; apply consistently to normal and diagnostic inventory classification.
 * v1.3.9  12/21/26  jshimota  Recognize Tuya ZG-204ZL Motion & Lux (Custom) as JAS Device Initiated in normal classification and diagnostic health determination.
 * v1.3.8  12/21/26  jshimota  Make the diagnostic health inventory sortable by every column with ascending/descending header toggles; sort IDs numerically and other fields by their displayed values.
 * v1.3.7  12/20/26  jshimota  Tighten health summary spacing and margins while retaining readable 14px text.
 * v1.3.6  12/20/26    jshimota    Merge Hubitat HealthCheck and driver-remediation device reporting into one selector; improve summary readability with larger text, tighter spacing, and a distinct remediation line.
 * v1.3.5  12/20/26    jshimota    Replace oversized health-details panel with a compact single-table summary; combine scan metadata, method counts, evaluation windows, remediation note, and overall health into one tight layout while retaining native method switches.
 * v1.3.3  12/20/26    jshimota    Visually consolidate health-method enable switches, inventory scan settings, classification details, counts, and problem summary into one section. Move Learned Reporting Cadence configuration into its own section immediately below.
 * v1.3.2  12/20/26  jshimota  Reformat source header and changelog to match the established driver style; keep each changelog entry on one line without artificial 80-column wrapping.
 * v1.3.0  12/20/26  jshimota  Remove onlineStatus as a health indicator. Use healthStatus as the sole third-party status attribute across configuration, classification, diagnostics, and inventory.
 * v1.2.9  12/20/26  jshimota  Remove timestamp freshness requirements from third-party healthStatus/onlineStatus checks. Classify from the current recognized status value; fall back from unrecognized healthStatus to onlineStatus.
 * v1.2.8  12/20/26  jshimota  Make Scan Actions & Diagnostics and Dashboard Tile Integration independently collapsible; default both sections to collapsed.
 * v1.2.7  12/20/26  jshimota  Move Dashboard Tile Integration below the inventory/report sections, immediately above App Preferences & Logging Options.
 * v1.2.6  12/20/26  jshimota  Combine health method configuration and classification into one section. Group Scan Now with the restored independent diagnostic scan and report.
 * v1.2.5  12/20/26  jshimota  Treat Hubitat HealthCheck/Ping declarations as driver-remediation candidates, not proof that ping works. Use genuine Last Activity as the interim 30-hour health signal and expose a dedicated remediation count and table note.
 * v1.2.4  12/20/26  jshimota  Apply 30-hour Hubitat HealthCheck and 24-hour third-party healthStatus/onlineStatus freshness periods during actual health classification.
 * v1.2.1  12/20/26  jshimota  Display the health-check evaluation periods beside each exclusive classification count. Hard-code the agreed 36-hour Last Activity window and remove its user preference.
 * v1.2.0  12/20/26  jshimota  Rebuild normal inventory scans as complete device audits with exclusive priority-based health-check assignment, independent third-party status methods, reconciliation safeguards, and consistent classification/report filtering.
 * v1.1.9  12/20/26  jshimota  Add diagnostic health determination scan and all-device method report. Detect onlineStatus and healthStatus independently, including on JAS and Hubitat HealthCheck devices; do not alter normal health classification.
 * v1.1.8  12/20/26  jshimota  Reconcile genuine recent Last Activity before negative health-status results. Preserve learned cadence as the final fallback for devices without usable status or reliable Last Activity coverage.
 * v1.1.7  12/17/26  jshimota  Removed the rolling 30-day event-history limit. Cadence learning now uses the latest configured number of meaningful events available from Hubitat, regardless of their age.
 * v1.1.6  12/17/26  jshimota  Added configurable learned-cadence event sample size (default 16) and a dedicated Learned Cadence inventory report filter.
 * v1.1.5  12/17/26  jshimota  Apply learned cadence only when no enabled status method returns a usable result. Remove obsolete cadence history from status-covered devices. Increase the retained event sample to 16 events and use up to 15 intervals for cadence learning.
 * v1.1.4  12/17/26  jshimota  Reduce learned-cadence event history from 100 to 10 timestamps per device to limit persisted app state while preserving cadence evaluation.
 * v1.1.3  12/16/26  jshimota  Evaluate every enabled health method and apply priority order to the final result. A usable higher-priority status takes precedence over lower-priority statuses; Last Activity / learned cadence is used only when no status method returns a recognized result.
 * v1.1.2  12/16/26  jshimota  Removed sandbox-disallowed getClass() call from Maker API response error handling.
 * v1.1.1  12/16/26  jshimota  Fixed renamed tile-snapshot initialization callback and hardened Maker API response parsing.
 * v1.1.0  12/16/26  jshimota  Rebuilt health configuration and tile contract. Added app-owned enable/disable settings for all five health methods. App now evaluates and sends a finished display snapshot; tile no longer interprets health inventory or JD health reports.
 * v1.0.15 12/16/26  jshimota  Corrected filter semantics: Last Activity lists only devices actually evaluated by the fallback; Needs Review lists all Failed devices. Learned cadence and Last Activity fallback count as valid reporting evaluations, removing false review warnings.
 * v1.0.14 12/16/26  jshimota  Fixed Maker API response parsing: Hubitat's HttpResponseDecorator exposes parsed content as resp.data, not resp.getJson().
 * v1.0.13 12/16/26  jshimota  Standardized category lists: each method filter shows all devices in that category, with Failed and Review rows visibly highlighted. Needs Review now includes every device flagged for review, not only Last Activity fallback failures.
 * v1.0.12 12/16/26  jshimota  Defaulted Complete Device Inventory section to collapsed.
 * v1.0.11 12/16/26  jshimota  Corrected Last Activity and Needs Review filters: both now show only Failed devices using Last Activity fallback, excluding devices with another recognized health-check method. Both views use the same health classification that is published to the tile.
 * v1.0.10 12/16/26  jshimota  Scan Now now waits for the Maker API response so the app page redraws with the completed result. Last Activity and Needs Review filters now show only otherwise-unclassified devices, with review limited to devices that actually failed.
 * v1.0.9  12/15/26  jshimota  Added per-device reporting cadence learning from meaningful Hubitat event history. Last Activity remains the fallback when cadence is unavailable; driver health attributes are excluded from event history and cannot mask stale device reporting. Ignores sub-30-minute event bursts when learning cadence.
 * v1.0.8  12/16/26  jshimota  Publishes the complete evaluated inventory so the tile can honor authoritative app results (including healthy results) over JD health reports. healthStatus takes precedence over onlineStatus when both are present.
 * v1.0.7  12/15/26  jshimota  Added optional Notification-capable tile device and publishes completed problem-only inventory results to the dedicated tile driver.
 * v1.0.6  12/15/26  jshimota  Added configurable Last Activity cutoff and online/offline status evaluation. Explicit status results take precedence; Last Activity is fallback only when no usable status exists. Publishes problem classifications in app state.
 * v1.0.5  12/15/26  jshimota  Restored exact JAS method names throughout the UI. Renamed the device-initiated method and reads Hubitat DeviceWrapper.getLastActivity() for the platform Last Activity At timestamp.
 * v1.0.4  12/15/26  jshimota  Rebuilt inventory classification around the five agreed health-check types; added per-type status columns, overlapping classifications, category filter, and explicit review flags. Preserved all Maker API records in the master inventory.
 * v1.0.3  12/15/26  jshimota  Replaced Scan Now navigation link with a native Hubitat app button and appButtonHandler. Reduced HTTP request timeout to 10 seconds. Prevented overlapping inventory requests.
 * v1.0.2  12/15/26  jshimota  Replaced unsupported getAllDevices() with dedicated Maker API /devices/all retrieval. Parses returned device capabilities, commands, attributes, battery values, and status indicators.
 * v1.0.1  12/15/26  jshimota  Fixed dynamic-page registration and replaced unsupported runEvery24Hours scheduling with a self-rescheduling runIn scan cycle.
 * v1.0.0  12/15/26  jshimota  Initial release. Scheduled device inventory inspection and health-monitoring classification.
 **/

static String version() { return '1.7.4' }
def timeStamp() { return "2026/12/24" }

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

        section("<b>Device Health Reports</b>", hideable: true, hidden: false) {
            Map counts = (state.methodCounts instanceof Map) ? state.methodCounts : [:]
            Map healthCounts = (state.healthCounts instanceof Map) ? state.healthCounts : [:]
            Integer hubitatPingCandidates = (state.hubitatPingCandidateCount instanceof Number) ? state.hubitatPingCandidateCount as Integer : 0
            String scanStatus = state.lastScanAt ?
                "<b>LAST SCAN:</b> ${escapeHtml(state.lastScanAt.toString())} &nbsp; | &nbsp; <b>DEVICES SCANNED:</b> ${state.deviceCount ?: 0} &nbsp; | &nbsp; <b>RESULT:</b> ${escapeHtml(state.lastScanResult ?: 'Unknown')} &nbsp; | &nbsp; <b>SCHEDULE:</b> Every ${settings.scanInterval ?: 24} hours<br/>" +
                "<b>DEVICE HEALTH:</b> <span style='color:#15803d;font-weight:600;'>${healthCounts.healthy ?: 0} Healthy</span> &nbsp; | &nbsp; <span style='color:#b91c1c;font-weight:600;'>${healthCounts.problem ?: 0} Failed</span> &nbsp; | &nbsp; <span style='color:#a16207;font-weight:600;'>${healthCounts.review ?: 0} Requiring review</span>" :
                "No inventory scan has completed yet."
            String problemHtml = (state.problemDevices instanceof List && state.problemDevices) ?
                "<div style='padding:2px 4px; margin:0; line-height:1.25;'><b>Problem devices:</b>${buildProblemTable(state.problemDevices)}</div>" :
                "<div style='padding:2px 4px; margin:0; line-height:1.25;'><b>Problem devices:</b> None identified in the latest successful scan.</div>"
            String healthDetailsHtml = """
                <div style='border:1px solid #B8C5D1; border-radius:6px; background:#F8FAFC; padding:8px 10px; margin:0; color:#263746; font-size:14px; line-height:1.35;'>
                  <div style='padding:7px 9px; margin:0 0 8px 0; border-left:4px solid #3B647F; border-radius:3px; background:#EAF0F5;'>${scanStatus}</div>
                  <table style='width:100%; border-collapse:collapse; border-spacing:0; margin:0; font-size:13px; line-height:1.3; table-layout:fixed;'>
                    <colgroup><col style='width:42%;'/><col style='width:16%;'/><col style='width:42%;'/></colgroup>
                    <thead><tr style='background:#263746; color:#FFFFFF;'>
                      <th style='padding:8px 9px; border:1px solid #D5DEE6; text-align:left;'>HEALTH CHECK TYPE</th>
                      <th style='padding:8px 5px; border:1px solid #D5DEE6; white-space:nowrap; text-align:center;'>DEVICES EVALUATED</th>
                      <th style='padding:8px 9px; border:1px solid #D5DEE6; text-align:left;'>EVALUATION RULE</th>
                    </tr></thead>
                    <tbody>
                      <tr style='background:#FFFFFF;'><td style='padding:7px 9px; border:1px solid #D5DEE6;'><b>JAS Active Request/Response</b></td><td style='padding:7px 9px; border:1px solid #D5DEE6; text-align:center; font-weight:600;'>${counts.jasActive ?: 0}</td><td style='padding:7px 9px; border:1px solid #D5DEE6;'>Every scheduled scan</td></tr>
                      <tr style='background:#F1F5F8;'><td style='padding:7px 9px; border:1px solid #D5DEE6;'><b>JAS Device Initiated</b></td><td style='padding:7px 9px; border:1px solid #D5DEE6; text-align:center; font-weight:600;'>${counts.jasPassive ?: 0}</td><td style='padding:7px 9px; border:1px solid #D5DEE6;'>30 hours (24-hour interval + 6-hour grace)</td></tr>
                      <tr style='background:#FFFFFF;'><td style='padding:7px 9px; border:1px solid #D5DEE6;'><b>Hubitat HealthCheck (Ping)</b></td><td style='padding:7px 5px; border:1px solid #D5DEE6; text-align:center; font-weight:600;'>${hubitatPingCandidates}</td><td style='padding:7px 9px; border:1px solid #D5DEE6;'>30-hour interim Last Activity window</td></tr>
                      <tr style='background:#F1F5F8;'><td style='padding:7px 9px; border:1px solid #D5DEE6;'><b>Third-Party Health Status</b></td><td style='padding:7px 9px; border:1px solid #D5DEE6; text-align:center; font-weight:600;'>${counts.thirdPartyHealth ?: 0}</td><td style='padding:7px 9px; border:1px solid #D5DEE6;'>Current recognized healthStatus value</td></tr>
                      <tr style='background:#FFFFFF;'><td style='padding:7px 9px; border:1px solid #D5DEE6;'><b>Last Activity</b></td><td style='padding:7px 9px; border:1px solid #D5DEE6; text-align:center; font-weight:600;'>${counts.lastActivity ?: 0}</td><td style='padding:7px 9px; border:1px solid #D5DEE6;'>36 hours</td></tr>
                    </tbody>
                  </table>
                  <div style='padding:6px 8px; margin-top:7px; border-left:3px solid #B7791F; background:#FFF8E8; color:#604A20; font-size:12px;'><b>Hubitat driver remediation:</b> ${hubitatPingCandidates} devices declare HealthCheck or ping; ${hubitatPingAssigned} are assigned to this evaluation. Any device exposing either declaration is kept out of both JAS classifications and listed here for driver review. Ping is not executed or assumed functional.</div>
                  ${problemHtml}
                  <div style='margin-top:8px; padding-top:5px; border-top:1px solid #D8E0E8; color:#7A8792; font-size:11px;'><b>Evaluation priority:</b> JAS Active → JAS Device Initiated → Hubitat HealthCheck (Ping) → Third-Party Health Status → Last Activity.</div>
                </div>
            """
            paragraph healthDetailsHtml
            input name: "methodFilter", type: "enum", title: "Device Health report", defaultValue: "all", options: [
                "all": "Complete Device Inventory",
                "jasActive": "JAS Active Request/Response Health Check",
                "jasPassive": "JAS Device Initiated Health Check",
                "hubitatPing": "Hubitat HealthCheck (Ping)",
                "thirdPartyHealth": "Third-Party Health Status Health Check",
                "lastActivity": "Last Activity Health Check",
                "cadence": "Display Cadence",
                "review": "Needs Review"
            ], submitOnChange: true
            String selectedReport = settings.methodFilter?.toString() == "learnedCadence" ? "all" : (settings.methodFilter?.toString() ?: "all")
            List reportRows = (state.inventory instanceof List) ? state.inventory : []
            List filtered = selectedReport == "all" ? reportRows : (selectedReport == "cadence" ? reportRows : filterInventoryRows(reportRows, selectedReport))
            paragraph "<b>${selectedReport == 'all' ? 'Complete inventory' : (selectedReport == 'cadence' ? 'Devices with cadence profiles' : 'Matching devices')}: ${filtered.size()}</b>"
            paragraph selectedReport == "cadence" ? buildCadenceTable(filtered) : buildInventoryTable(filtered)
        }




        section("<b>Device Battery Reports</b>", hideable: true, hidden: true) {
            List batteryRows = (state.batteryInventory instanceof List) ? state.batteryInventory : []
            Map batteryCounts = (state.batteryCounts instanceof Map) ? state.batteryCounts : [healthy:0, fair:0, weak:0, failing:0, unknown:0]
            Map powerCounts = (state.batteryPowerCounts instanceof Map) ? state.batteryPowerCounts : [:]
            String batteryScan = state.batteryScanAt ?
                "<b>LAST SCAN:</b> ${escapeHtml(state.batteryScanAt)} &nbsp; | &nbsp; <b>DEVICES WITH BATTERY DATA:</b> ${state.batteryDeviceCount ?: 0} &nbsp; | &nbsp; <b>RESULT:</b> ${escapeHtml(state.batteryScanResult ?: 'Unknown')}<br/>" +
                "<b>BATTERY CONDITION:</b> <span style='color:#15803D;font-weight:600;'>${batteryCounts.healthy ?: 0} Healthy</span> &nbsp; | &nbsp; <span style='color:#2563EB;font-weight:600;'>${batteryCounts.fair ?: 0} Fair</span> &nbsp; | &nbsp; <span style='color:#D97706;font-weight:600;'>${batteryCounts.weak ?: 0} Weak</span> &nbsp; | &nbsp; <span style='color:#B91C1C;font-weight:600;'>${batteryCounts.failing ?: 0} Failing</span> &nbsp; | &nbsp; <span style='color:#64748B;font-weight:600;'>${batteryCounts.unknown ?: 0} Unknown</span>" :
                "Battery inventory will be populated by the next successful device inventory scan."
            String powerRows = [
                ["JAS AC Powered", powerCounts.jasAc ?: 0],
                ["JAS Sleepy Battery Powered", powerCounts.jasSleepyBattery ?: 0],
                ["JAS Dual Powered", powerCounts.jasDual ?: 0],
                ["Third-Party AC Powered", powerCounts.thirdPartyAc ?: 0],
                ["Third-Party Battery Powered", powerCounts.thirdPartyBattery ?: 0],
                ["Unknown Power", powerCounts.unknown ?: 0]
            ].collect { "<tr><td style='padding:5px 8px;border:1px solid #D5DEE6;'>${it[0]}</td><td style='padding:5px 8px;border:1px solid #D5DEE6;text-align:center;font-weight:600;'>${it[1]}</td></tr>" }.join("")
            paragraph "<div style='border:1px solid #B8C5D1;border-radius:6px;background:#F8FAFC;padding:9px 11px;color:#263746;font-size:13px;line-height:1.4;'><div style='padding:7px 9px;margin-bottom:7px;border-left:4px solid #3B647F;background:#EAF0F5;'>${batteryScan}</div><table style='width:100%;border-collapse:collapse;font-size:12px;'><thead><tr style='background:#263746;color:#fff;'><th style='padding:6px 8px;text-align:left;'>POWER CLASSIFICATION</th><th style='padding:6px 8px;text-align:center;'>DEVICES</th></tr></thead><tbody>${powerRows}</tbody></table></div>"
            paragraph "<b>Battery condition waterlines</b>"
            paragraph "<i>Defaults: Healthy ≥80%, Fair 60–79%, Weak 40–59%, Failing 0–39%. Missing or invalid measurements are Unknown.</i>"
            input name: "batteryHealthyMin", type: "number", title: "Healthy minimum (%)", defaultValue: 80, range: "1..100", required: true, width: 4
            input name: "batteryFairMin", type: "number", title: "Fair minimum (%)", defaultValue: 60, range: "1..99", required: true, width: 4
            input name: "batteryWeakMin", type: "number", title: "Weak minimum (%)", defaultValue: 40, range: "1..98", required: true, width: 4
            paragraph "<b>Display report</b>"
            input name: "batteryReportFilter", type: "enum", title: "Battery Health report", defaultValue: "all", options: [
                "all":"Complete Battery Inventory",
                "jasAc":"JAS AC Powered",
                "jasSleepyBattery":"JAS Sleepy Battery Powered",
                "jasDual":"JAS Dual Powered",
                "thirdPartyAc":"Third-Party AC Powered",
                "thirdPartyBattery":"Third-Party Battery Powered",
                "unknown":"Unknown Power",
                "healthy":"Healthy Battery",
                "fair":"Fair Battery",
                "weak":"Weak Battery",
                "failing":"Failing Battery",
                "unknownBattery":"Unknown Battery",
                "changes":"Battery Changes",
                "review":"Needs Review"
            ], submitOnChange: true
            List shownBatteryRows = filterBatteryRows(batteryRows, settings.batteryReportFilter?.toString() ?: "all")
            paragraph "<b>${batteryReportTitle(settings.batteryReportFilter?.toString() ?: 'all')}: ${shownBatteryRows.size()}</b>"
            paragraph (settings.batteryReportFilter?.toString() == "changes" ?
                buildBatteryChangesTable() : buildBatteryInventoryTable(shownBatteryRows))
        }



        section("<b>Battery Type &amp; Quantity</b>", hideable: true, hidden: true) {
            List batteryMetadataRows = (state.batteryInventory instanceof List) ? state.batteryInventory : []
            paragraph "<i>Enter the battery type and number of cells for each device. These are descriptive inventory fields; the app does not infer chemistry or quantity from voltage.</i>"
            if (batteryMetadataRows) {
                batteryMetadataRows.findAll { it.batteryAttributePresent == true || it.batteryVoltageAttributePresent == true }.each { row ->
                    String id = row.id.toString()
                    input name: "batteryType_${id}", type: "enum", title: "${row.label ?: row.name} — Battery Type", options: batteryTypeOptions(), defaultValue: getBatteryMetadata(id).type ?: "__not_set__", required: false
                    input name: "batteryQuantity_${id}", type: "number", title: "${row.label ?: row.name} — Battery Quantity", defaultValue: getBatteryMetadata(id).quantity?.toString() ?: "", range: "1..16", required: false
                }
            } else {
                paragraph "Battery type and quantity fields will appear after the first successful inventory scan."
            }
        }

        section("<b>App Configuration &amp; Integration</b>", hideable: true, hidden: true) {
            input name: "makerApiUrl", type: "text", title: "Maker API Full Inventory URL",
                defaultValue: "http://192.168.1.36/apps/api/1038/devices/all", required: true
            input name: "makerApiToken", type: "password", title: "Maker API Access Token", required: true
            paragraph "<i>Use the dedicated Maker API instance created for this app. The access token is stored in this app's preferences and is not written to the logs.</i>"
            paragraph "<hr style='border:0; border-top:1px solid #E0E0E0; margin:8px 0;'/>"
            input name: "healthBatteryTile", type: "capability.notification", title: "Health & Battery Monitor Tile Device", required: false, multiple: false
            paragraph "<i>The app sends the tile authoritative health findings, battery-condition counts, and Weak/Failing device details from the completed inventory scan. JD notifications do not override these inventory totals.</i>"
            paragraph "<hr style='border:0; border-top:1px solid #E0E0E0; margin:8px 0;'/>"
            paragraph "<b>Cadence Profile Collection</b>"
            paragraph "<i>Informational only. During each already-scheduled inventory scan, the app compares meaningful event timestamps and gradually learns each device's typical reporting interval. Cadence does not affect health classification. No subscriptions, extra scans, or device commands are used.</i>"
            input name: "cadenceHistorySize", type: "number", title: "Maximum event samples retained per device",
                defaultValue: 16, range: "4..100", required: true
            paragraph "<i>Default: 16 meaningful events (up to 15 reporting intervals). At least three usable event gaps are required before an interval can be estimated.</i>"
            paragraph "<b>Current sample size:</b> ${getCadenceHistorySize()} events"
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
    if (filterKey == "hubitatPing") return rows.findAll { it.candidateHubitat == true || (it.assignedHealthCheck ?: "") == "hubitatPing" }
    return rows.findAll { (it.assignedHealthCheck ?: "") == filterKey }
}

private String healthCheckLabel(String key) {
    Map labels = [jasActive:"JAS Active Request/Response Health Check",
        jasPassive:"JAS Device Initiated Health Check", hubitatPing:"Hubitat HealthCheck (Ping)",
        thirdPartyHealth:"Third-Party Health Status Health Check",
        lastActivity:"Last Activity Health Check"]
    return labels[key] ?: "Needs Review"
}

/** Color the displayed device status without changing health evaluation. */
private String reportStatusTextColor(String rawStatus, String healthClassification) {
    String normalized = normalizeHealthStatus(rawStatus)
    if (normalized == "Healthy") return "#15803D" // green: online
    if (normalized == "Problem") {
        // Red only after the assigned health rule has declared the device failed.
        // Orange means the raw driver status is offline but the health rule has
        // not yet declared it dead.
        return healthClassification == "Problem" ? "#B91C1C" : "#D97706"
    }
    return "#263746"
}

/**
 * Hubitat's app-page/table styles can impose inherited or high-specificity
 * foreground colors. Apply the explicit color to both the Status cell and its
 * value, using !important so the intended traffic-light color wins.
 */
private String reportStatusCellStyle(String color) {
    return "color:${color} !important;-webkit-text-fill-color:${color} !important;font-weight:700 !important;"
}

/**
 * Render a device label as a direct link to its Hubitat device detail page.
 * Hubitat's device detail route is /device/edit/{deviceId}. Only numeric IDs
 * are accepted in the URL; label text is HTML-escaped independently.
 */
private String deviceLabelLink(Map row) {
    String label = escapeHtml(row?.label ?: row?.name ?: "")
    String deviceId = row?.id?.toString() ?: ""
    if (!(deviceId ==~ /\d+/)) return label
    return "<a href='/device/edit/${deviceId}' target='_blank' rel='noopener noreferrer' style='color:#1769AA !important;text-decoration:underline;'>${label}</a>"
}

private String buildInventoryTable(List rows) {
    if (!rows) return "No devices match this view."
    String tableId = "hbInventoryReportTable"
    String[] headers = ["ID", "Device", "Driver", "Assigned Health Check", "Status", "Status Updated", "Last Activity", "Health Result"]
    String[] types = ["number", "text", "text", "text", "text", "text", "text", "text"]
    String html = "<div style='overflow-x:auto;'><table id='${tableId}' style='width:100%;border-collapse:collapse;font-size:11px;line-height:1.3;'><thead><tr style='background:#263746;color:#fff;'>"
    headers.eachWithIndex { String label, int i ->
        html += "<th style='padding:7px 6px;text-align:left;white-space:nowrap;cursor:pointer;border:1px solid #53616d;' data-sort-type='${types[i]}' onclick=\"hbSortReportTable(this,${i},'${tableId}')\">${label} <span class='hb-sort-indicator'></span></th>"
    }
    html += "</tr></thead><tbody>"
    rows.eachWithIndex { row, int index ->
        boolean failed = row.healthClassification == "Problem"
        boolean needsReview = row.needsReview == true
        String baseBg = index % 2 == 0 ? "#FFFFFF" : "#EEF3F7"
        String rowStyle = failed ? "background:#FCE4E4;color:#7F1D1D;" : (needsReview ? "background:#FFF2CC;color:#713F12;" : "background:${baseBg};color:#263746;")
        String healthLabel = failed ? "<b style='color:#B91C1C;'>FAILED</b>" : "<b style='color:#15803D;'>HEALTHY</b>"
        String rawStatus = row.values?.healthStatus?.toString() ?: ""
        if (rawStatus.contains(":")) rawStatus = rawStatus.substring(rawStatus.indexOf(":") + 1).trim()
        String statusValue = rawStatus ? rawStatus.toLowerCase().capitalize() : ""
        String statusColor = reportStatusTextColor(rawStatus, row.healthClassification?.toString())
        String statusStyle = reportStatusCellStyle(statusColor)
        String statusHtml = statusValue ? "<span style='${statusStyle}'>${escapeHtml(statusValue)}</span>" : ""
        String resultText = row.healthReason ? " — " + escapeHtml(row.healthReason) : ""
        if (needsReview) resultText += " <span style='color:#A16207;font-weight:600;'>— REVIEW: ${escapeHtml(row.reviewReason ?: 'Classification needs review')}</span>"
        html += "<tr style='${rowStyle}'><td style='padding:6px;border:1px solid #D7E0E8;'>${escapeHtml(row.id)}</td><td style='padding:6px;border:1px solid #D7E0E8;'>${deviceLabelLink(row)}</td><td style='padding:6px;border:1px solid #D7E0E8;'>${escapeHtml(row.driver)}</td>" +
            "<td style='padding:6px;border:1px solid #D7E0E8;'>${escapeHtml(healthCheckLabel(row.assignedHealthCheck?.toString()))}</td><td style='padding:6px;border:1px solid #D7E0E8;${statusStyle}'>${statusHtml}</td><td style='padding:6px;border:1px solid #D7E0E8;'>${escapeHtml(row.values?.healthStatusUpdated ?: '')}</td>" +
            "<td style='padding:6px;border:1px solid #D7E0E8;'>${escapeHtml(row.lastActivity ?: '')}</td><td style='padding:6px;border:1px solid #D7E0E8;'>${healthLabel}${resultText}</td></tr>"
    }
    html += "</tbody></table></div>"
    return html + reportTableSortScript()
}

private String reportTableSortScript() {
    return """<script>
function hbSortReportTable(header, columnIndex, tableId) {
    var table = document.getElementById(tableId);
    if (!table) return;
    var body = table.getElementsByTagName('tbody')[0];
    if (!body) return;

    var headers = table.getElementsByTagName('th');
    var currentDirection = header.getAttribute('data-sort-direction') || '';
    var direction = currentDirection === 'asc' ? 'desc' : 'asc';
    var sortType = header.getAttribute('data-sort-type') || 'text';
    var rows = Array.prototype.slice.call(body.getElementsByTagName('tr'));

    function cellValue(row) {
        var cell = row.cells[columnIndex];
        return cell ? (cell.textContent || cell.innerText || '').trim() : '';
    }

    function compareValues(aText, bText) {
        if (sortType === 'number') {
            var aNumber = Number(aText.replace(/,/g, ''));
            var bNumber = Number(bText.replace(/,/g, ''));
            if (!isFinite(aNumber)) aNumber = null;
            if (!isFinite(bNumber)) bNumber = null;
            if (aNumber === null && bNumber === null) return 0;
            if (aNumber === null) return 1;
            if (bNumber === null) return -1;
            return aNumber - bNumber;
        }
        if (sortType === 'date') {
            var aDate = Date.parse(aText);
            var bDate = Date.parse(bText);
            if (!isNaN(aDate) && !isNaN(bDate)) return aDate - bDate;
        }
        return aText.localeCompare(bText, undefined, {numeric:true, sensitivity:'base'});
    }

    rows.sort(function(a, b) {
        var aText = cellValue(a);
        var bText = cellValue(b);
        // Keep empty cells at the bottom in both directions.
        if (aText === '' && bText !== '') return 1;
        if (bText === '' && aText !== '') return -1;
        if (aText === '' && bText === '') return 0;
        var comparison = compareValues(aText, bText);
        return direction === 'desc' ? -comparison : comparison;
    });

    rows.forEach(function(row) { body.appendChild(row); });
    Array.prototype.forEach.call(headers, function(item) {
        item.removeAttribute('data-sort-direction');
        var indicator = item.getElementsByClassName('hb-sort-indicator')[0];
        if (indicator) indicator.textContent = '';
    });
    header.setAttribute('data-sort-direction', direction);
    var active = header.getElementsByClassName('hb-sort-indicator')[0];
    if (active) active.textContent = direction === 'asc' ? ' ▲' : ' ▼';
}
</script>"""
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
        Map counts = [jasActive:0, jasPassive:0, hubitatPing:0, thirdPartyHealth:0, lastActivity:0, review:0]
        Map healthCounts = [problem:0, healthy:0, review:0]
        int errors = 0

        payload.each { deviceRecord ->
            try {
                def platformDevice = platformDevices[deviceRecord?.id?.toString()]
                Map row = inspectMakerApiRecord(deviceRecord as Map, platformDevice)
                // Resolve the existing Device Health method first so battery
                // classification reuses the same authoritative JAS detection.
                assignExclusiveHealthCheck(row)
                enrichBatteryRow(row, platformDevice)
                evaluateDeviceReporting(row, platformDevice)
                if (!row.assignedHealthCheck && row.reportingMethod == "Last Activity fallback") {
                    row.assignedHealthCheck = "lastActivity"
                    row.methods = ["lastActivity"]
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
        updateBatteryInventory(inventory)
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

// ============================================================
// DEVICE BATTERY INVENTORY AND REPORTING
// ============================================================


private Map batteryTypeOptions() {
    return [
        "__not_set__":"— Not Set —",
        "__group_standard__":"──────── Standard ────────",
        "AA":"AA",
        "AAA":"AAA",
        "CR2":"CR2",
        "CR1632":"CR1632",
        "CR2016":"CR2016",
        "CR2025":"CR2025",
        "CR2032":"CR2032",
        "CR2430":"CR2430",
        "CR2450":"CR2450",
        "CR2477":"CR2477",
        "CR123A":"CR123A",
        "9V":"9V",
        "ER14250":"ER14250",
        "LS14250":"LS14250",
        "Integrated":"Integrated",
        "__group_rechargeable__":"──────── Rechargeable ────────",
        "Rechargeable AA":"Rechargeable AA",
        "Rechargeable AAA":"Rechargeable AAA",
        "LIR2016":"LIR2016",
        "LIR2032":"LIR2032",
        "LIR2430":"LIR2430",
        "LIR2450":"LIR2450",
        "18650":"18650",
        "RCR123A":"RCR123A",
        "RCR2":"RCR2",
        "__group_other__":"──────── Other ────────",
        "Other":"Other"
    ]
}

private Map getBatteryMetadata(String deviceId) {
    Map all = (state.batteryMetadata instanceof Map) ? state.batteryMetadata : [:]
    Map stored = (all[deviceId] instanceof Map) ? all[deviceId] as Map : [:]
    String type = settings["batteryType_${deviceId}"]?.toString()?.trim()
    if (type in ["__not_set__", "__group_standard__", "__group_rechargeable__", "__group_other__"]) type = ""
    String quantity = settings["batteryQuantity_${deviceId}"]?.toString()?.trim()
    return [type:(type ?: stored.type ?: ""), quantity:(quantity ?: stored.quantity ?: "")]
}

private void enrichBatteryRow(Map row, def platformDevice) {
    String id = row.id?.toString() ?: ""
    Object rawBattery = row.battery
    BigDecimal pct = null
    try {
        if (rawBattery != null && rawBattery.toString().trim() != "") {
            BigDecimal parsed = new BigDecimal(rawBattery.toString().replace("%","").trim())
            if (parsed >= 0 && parsed <= 100) pct = parsed
        }
    } catch (ignored) {}
    row.batteryPercent = pct
    row.batteryStatus = row.batteryAttributePresent == true ? batteryCondition(pct) : "N/A"
    row.batteryStatusColor = batteryConditionColor(row.batteryStatus)
    row.batteryVoltageValue = null
    try {
        if (row.batteryVoltage != null) row.batteryVoltageValue = new BigDecimal(row.batteryVoltage.toString())
    } catch (ignored) {}
    row.batteryReportAt = ""
    row.batteryReportSource = "Unknown"
    try {
        def reportState = platformDevice?.currentState("lastBatteryReport")
        if (reportState?.value) {
            row.batteryReportAt = reportState.value.toString()
            row.batteryReportSource = "Driver-reported"
        } else {
            def batteryState = platformDevice?.currentState("battery")
            if (batteryState?.date instanceof Date) {
                row.batteryReportAt = batteryState.date.format("yyyy-MM-dd HH:mm:ss", location.timeZone)
                row.batteryReportSource = "Battery attribute update"
            }
        }
    } catch (ignored) {}
    row.batteryReportingMethod = row.batteryReportSource == "Driver-reported" ? "Driver-tracked report" :
        (row.batteryReportSource == "Battery attribute update" ? "Battery attribute update" : "No report timestamp exposed")
    // JAS identity comes from the same interface checks used by Device Health.
    // Do not infer authorship from a driver namespace string.
    boolean jasDriver = row.candidateJasActive == true || row.candidateJasPassive == true ||
        row.assignedHealthCheck in ["jasActive", "jasPassive"]
    String powerSource = ""
    try {
        def ps = platformDevice?.currentValue("powerSource")
        if (ps != null) powerSource = ps.toString().toLowerCase()
    } catch (ignored) {}
    if (!powerSource) {
        def key = (row.attributes instanceof Map) ? row.attributes.keySet().find { it.toString().equalsIgnoreCase("powerSource") } : null
        if (key != null) powerSource = row.attributes[key]?.toString()?.toLowerCase() ?: ""
    }
    // Hubitat drivers may publish descriptive values, not just a single token,
    // e.g. "Mains (single phase, battery backup)". Match recognized power
    // terms as whole words so the descriptive suffix does not hide AC evidence.
    boolean acEvidence = (powerSource =~ /(?i)(^|[^a-z])(mains?|ac|line|usb|wired|external|dc|wall)([^a-z]|$)/).find()
    boolean batteryEvidence = row.batteryAttributePresent == true || row.batteryVoltageAttributePresent == true
    if (jasDriver && acEvidence && batteryEvidence) row.powerClassification = "jasDual"
    else if (jasDriver && !batteryEvidence) row.powerClassification = "jasAc"
    else if (jasDriver && batteryEvidence && !acEvidence) row.powerClassification = "jasSleepyBattery"
    else if (!jasDriver && !batteryEvidence) row.powerClassification = "thirdPartyAc"
    else if (!jasDriver && batteryEvidence && !acEvidence) row.powerClassification = "thirdPartyBattery"
    else row.powerClassification = "unknown"
    row.powerClassificationLabel = batteryPowerLabel(row.powerClassification)
    row.needsBatteryReview = row.powerClassification == "unknown" || (batteryEvidence && pct == null)
    row.batteryReviewReason = row.powerClassification == "unknown" ? "Power source could not be established from available device evidence" :
        (batteryEvidence && pct == null ? "Battery capability is present but no valid 0–100% measurement is available" : "")
    Map meta = getBatteryMetadata(id)
    row.batteryType = meta.type
    row.batteryQuantity = meta.quantity
    row.batteryChangedAt = ""
    Map history = (state.batteryHistory instanceof Map) ? state.batteryHistory : [:]
    Map prior = (history[id] instanceof Map) ? history[id] as Map : [:]
    if (pct != null) {
        if (prior.percent != null && prior.percent.toString() != pct.toPlainString()) {
            row.batteryChangedAt = new Date().format("yyyy-MM-dd HH:mm:ss", location.timeZone)
            List changes = (state.batteryChanges instanceof List) ? state.batteryChanges : []
            changes.add(0, [id:id, label:row.label, oldValue:prior.percent, newValue:pct.toPlainString(), changedAt:row.batteryChangedAt])
            state.batteryChanges = changes.take(250)
        } else {
            row.batteryChangedAt = prior.changedAt?.toString() ?: ""
        }
        history[id] = [percent:pct.toPlainString(), changedAt:row.batteryChangedAt]
        state.batteryHistory = history
    }
}

private void updateBatteryInventory(List inventory) {
    List rows = inventory.collect { it }
    rows.sort { a,b -> (a.label ?: a.name ?: "").toString().compareToIgnoreCase((b.label ?: b.name ?: "").toString()) }
    Map counts = [healthy:0, fair:0, weak:0, failing:0, unknown:0]
    Map power = [jasAc:0, jasSleepyBattery:0, jasDual:0, thirdPartyAc:0, thirdPartyBattery:0, unknown:0]
    rows.each { row ->
        if (row.batteryAttributePresent == true || row.batteryVoltageAttributePresent == true) {
            String condition = row.batteryStatus ?: "Unknown"
            String conditionKey = condition.toLowerCase()
            if (counts.containsKey(conditionKey)) counts[conditionKey]++
        }
        String powerKey = row.powerClassification ?: "unknown"
        if (power.containsKey(powerKey)) power[powerKey]++
    }
    state.batteryInventory = rows
    state.batteryCounts = counts
    state.batteryPowerCounts = power
    state.batteryDeviceCount = rows.count { it.batteryAttributePresent == true || it.batteryVoltageAttributePresent == true }
    state.batteryScanAt = new Date().format("yyyy-MM-dd HH:mm:ss", location.timeZone)
    state.batteryScanResult = "Completed successfully"
}

private String batteryCondition(BigDecimal pct) {
    if (pct == null) return "Unknown"
    int healthy = getBatteryThreshold("batteryHealthyMin", 80)
    int fair = getBatteryThreshold("batteryFairMin", 60)
    int weak = getBatteryThreshold("batteryWeakMin", 40)
    if (!(healthy > fair && fair > weak && healthy <= 100 && weak >= 1)) {
        healthy = 80; fair = 60; weak = 40
    }
    if (pct >= healthy) return "Healthy"
    if (pct >= fair) return "Fair"
    if (pct >= weak) return "Weak"
    return "Failing"
}

private Integer getBatteryThreshold(String key, Integer fallback) {
    try { return settings[key] != null ? settings[key].toString().toInteger() : fallback }
    catch (ignored) { return fallback }
}

private String batteryConditionColor(String status) {
    return status == "Healthy" ? "#15803D" :
        status == "Fair" ? "#2563EB" :
        status == "Weak" ? "#D97706" :
        status == "Failing" ? "#B91C1C" : "#64748B"
}

private String batteryPowerLabel(String key) {
    Map labels = [jasAc:"JAS AC Powered", jasSleepyBattery:"JAS Sleepy Battery Powered",
        jasDual:"JAS Dual Powered", thirdPartyAc:"Third-Party AC Powered",
        thirdPartyBattery:"Third-Party Battery Powered", unknown:"Unknown Power"]
    return labels[key] ?: "Unknown Power"
}

private String batteryReportTitle(String key) {
    Map labels = [all:"Complete Battery Inventory", jasAc:"JAS AC Powered",
        jasSleepyBattery:"JAS Sleepy Battery Powered", jasDual:"JAS Dual Powered",
        thirdPartyAc:"Third-Party AC Powered", thirdPartyBattery:"Third-Party Battery Powered",
        unknown:"Unknown Power", healthy:"Healthy Battery", fair:"Fair Battery", weak:"Weak Battery",
        failing:"Failing Battery", unknownBattery:"Unknown Battery", changes:"Battery Changes", review:"Needs Review"]
    return labels[key] ?: "Complete Battery Inventory"
}

private List filterBatteryRows(List rows, String key) {
    if (key == "review") return rows.findAll { it.needsBatteryReview == true }
    if (key in ["jasAc","jasSleepyBattery","jasDual","thirdPartyAc","thirdPartyBattery","unknown"]) return rows.findAll { it.powerClassification == key }
    if (key in ["healthy","fair","weak","failing"]) return rows.findAll { (it.batteryStatus ?: "Unknown").toLowerCase() == key }
    if (key == "unknownBattery") return rows.findAll { (it.batteryAttributePresent == true || it.batteryVoltageAttributePresent == true) && (it.batteryStatus ?: "Unknown") == "Unknown" }
    return rows
}

private String buildBatteryChangesTable() {
    List changes = (state.batteryChanges instanceof List) ? state.batteryChanges : []
    if (!changes) return "No battery percentage changes have been recorded yet. Changes are captured when a completed inventory scan observes a different value."
    String id = "hbBatteryChangesTable"
    String[] headers = ["ID","Device","Previous %","New %","Changed At"]
    String[] types = ["number","text","number","number","text"]
    String html = "<div style='overflow-x:auto;'><table id='${id}' style='width:100%;border-collapse:collapse;font-size:11px;'><thead><tr style='background:#263746;color:#fff;'>"
    headers.eachWithIndex { h,i -> html += "<th style='padding:7px 6px;text-align:left;white-space:nowrap;cursor:pointer;border:1px solid #53616d;' data-sort-type='${types[i]}' onclick=\"hbSortReportTable(this,${i},'${id}')\">${h} <span class='hb-sort-indicator'></span></th>" }
    html += "</tr></thead><tbody>"
    changes.eachWithIndex { row,i ->
        String bg = i % 2 == 0 ? "#FFFFFF" : "#EEF3F7"
        html += "<tr style='background:${bg};'><td style='padding:6px;border:1px solid #D7E0E8;'>${escapeHtml(row.id)}</td><td style='padding:6px;border:1px solid #D7E0E8;'>${deviceLabelLink(row)}</td><td style='padding:6px;border:1px solid #D7E0E8;'>${escapeHtml(row.oldValue)}</td><td style='padding:6px;border:1px solid #D7E0E8;'>${escapeHtml(row.newValue)}</td><td style='padding:6px;border:1px solid #D7E0E8;'>${escapeHtml(row.changedAt)}</td></tr>"
    }
    return html + "</tbody></table></div>" + reportTableSortScript()
}

private String buildBatteryInventoryTable(List rows) {
    if (!rows) return "No devices match this battery report."
    String id = "hbBatteryInventoryTable"
    String[] headers = ["ID","Device","Battery","Status","Power Classification","Reporting Evidence","Voltage","Battery Type","Qty","Last Report","Last Change"]
    String[] types = ["number","text","number","text","text","text","number","text","number","text","text"]
    String html = "<div style='overflow-x:auto;'><table id='${id}' style='width:100%;border-collapse:collapse;font-size:11px;line-height:1.3;'><thead><tr style='background:#263746;color:#fff;'>"
    headers.eachWithIndex { h,i -> html += "<th style='padding:7px 6px;text-align:left;white-space:nowrap;cursor:pointer;border:1px solid #53616d;' data-sort-type='${types[i]}' onclick=\"hbSortReportTable(this,${i},'${id}')\">${h} <span class='hb-sort-indicator'></span></th>" }
    html += "</tr></thead><tbody>"
    rows.eachWithIndex { row, i ->
        String bg = i % 2 == 0 ? "#FFFFFF" : "#EEF3F7"
        String pct = row.batteryPercent == null ? "" : "${row.batteryPercent}%"
        String voltage = row.batteryVoltageValue == null ? "" : row.batteryVoltageValue.toString()
        String status = row.batteryStatus ?: "Unknown"
        String color = batteryConditionColor(status)
        String statusHtml = "<span style='color:${color} !important;-webkit-text-fill-color:${color} !important;font-weight:700 !important;'>${escapeHtml(status)}</span>"
        String device = deviceLabelLink(row)
        String reportAt = row.batteryReportAt ?: ""
        String changedAt = row.batteryChangedAt ?: ""
        html += "<tr style='background:${bg};color:#263746;'><td style='padding:6px;border:1px solid #D7E0E8;'>${escapeHtml(row.id)}</td><td style='padding:6px;border:1px solid #D7E0E8;'>${device}</td><td style='padding:6px;border:1px solid #D7E0E8;'>${escapeHtml(pct)}</td><td style='padding:6px;border:1px solid #D7E0E8;color:${color} !important;-webkit-text-fill-color:${color} !important;'>${statusHtml}</td><td style='padding:6px;border:1px solid #D7E0E8;'>${escapeHtml(row.powerClassificationLabel)}</td><td style='padding:6px;border:1px solid #D7E0E8;'>${escapeHtml(row.batteryReportingMethod)}</td><td style='padding:6px;border:1px solid #D7E0E8;'>${escapeHtml(voltage)}</td><td style='padding:6px;border:1px solid #D7E0E8;'>${escapeHtml(row.batteryType)}</td><td style='padding:6px;border:1px solid #D7E0E8;'>${escapeHtml(row.batteryQuantity)}</td><td style='padding:6px;border:1px solid #D7E0E8;'>${escapeHtml(reportAt)}</td><td style='padding:6px;border:1px solid #D7E0E8;'>${escapeHtml(changedAt)}</td></tr>"
    }
    return html + "</tbody></table></div>" + reportTableSortScript()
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
        logInfo "Diagnostic health scan complete: ${payload.size()} devices inspected; healthStatus=${state.diagnosticHealthCounts?.thirdPartyHealth ?: 0}."
    } catch (Exception e) {
        logError "Diagnostic health scan could not process the Maker API response: ${e.message}"
    }
}

/** Build a diagnostic-only method inventory for every Maker API device. */
private List buildDiagnosticHealthRows(List payload, Map platformDevices, List inventory) {
    Map<String, Map> evaluated = [:]
    inventory.each { row -> evaluated[row.id?.toString()] = row as Map }
    List rows = []
    Map counts = [jasActive:0, jasPassive:0, hubitatPing:0, thirdPartyHealth:0, lastActivity:0]

    payload.each { rec ->
        String id = rec?.id?.toString() ?: ""
        Map attrs = (rec?.attributes instanceof Map) ? rec.attributes as Map : [:]
        Map row = evaluated[id] ?: [:]
        List<String> methods = []
        List caps = (rec?.capabilities instanceof List) ? rec.capabilities as List : []
        List commandRecords = (rec?.commands instanceof List) ? rec.commands as List : []
        Set<String> capNames = caps.collect { it.toString().toLowerCase() } as Set
        Set<String> commandNames = commandRecords.collect { item ->
            (item instanceof Map ? item.command : item)?.toString()?.toLowerCase()
        }.findAll { it } as Set
        Set<String> attributeNames = attrs.keySet().collect { it.toString().toLowerCase() } as Set
        boolean hasHealthStatus = attributeNames.contains("healthstatus")
        boolean hasBattery = capNames.contains("battery")
        boolean declaresHubitatPing = capNames.contains("healthcheck") || commandNames.contains("ping")
        boolean jasActiveInterface = commandNames.contains("health check") && hasHealthStatus && !declaresHubitatPing
        boolean jasPassiveInterface = hasBattery && hasHealthStatus && !commandNames.contains("health check") && !declaresHubitatPing
        if (jasActiveInterface) methods << "JAS Active"
        else if (jasPassiveInterface) methods << "JAS Device Initiated"
        if (declaresHubitatPing) methods << "Hubitat HealthCheck (Ping)"

        def healthKey = attrs.keySet().find { it.toString().equalsIgnoreCase("healthStatus") }
        def platformDevice = platformDevices[id]
        String healthValue = diagnosticAttributeValue(healthKey == null ? null : attrs[healthKey])
        String healthAt = diagnosticAttributeDate(platformDevice, "healthStatus")
        if (healthKey != null) methods << "3rd Party Health Status"

        String lastActivity = row.lastActivity?.toString() ?: ""
        if (!lastActivity) {
            try {
                Date activityDate = platformDevice?.getLastActivity()
                if (activityDate != null) lastActivity = activityDate.format("yyyy-MM-dd HH:mm:ss", location.timeZone)
            } catch (ignored) {}
        }
        if (lastActivity) methods << "Last Activity"

        methods.each { method ->
            if (method == "JAS Active") counts.jasActive++
            else if (method == "JAS Device Initiated") counts.jasPassive++
            else if (method == "Hubitat HealthCheck (Ping)") counts.hubitatPing++
            else if (method == "3rd Party Health Status") counts.thirdPartyHealth++
            else if (method == "Last Activity") counts.lastActivity++
        }

        rows << [id:id, name:(rec?.label ?: rec?.name ?: "Unknown").toString(),
                 driver:(rec?.type ?: "").toString(), methods:methods.unique(),
                 healthStatus:healthKey == null ? "" : healthValue,
                 healthStatusAt:healthAt, lastActivity:lastActivity]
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
    return "JAS Active: ${c.jasActive ?: 0}; JAS Device Initiated: ${c.jasPassive ?: 0}; Hubitat HealthCheck (Ping): ${c.hubitatPing ?: 0}; Third-party healthStatus: ${c.thirdPartyHealth ?: 0}; Last Activity available: ${c.lastActivity ?: 0}. Counts overlap because a device can expose multiple methods. Cadence is informational and is not a health-check method."
}

private String buildDiagnosticHealthTable(List rows) {
    if (!rows) return "No devices were returned by the diagnostic scan."

    String headerStyle = "padding:5px 6px;text-align:left;white-space:nowrap;cursor:pointer;user-select:none;border-bottom:1px solid #53616d;"
    String html = "<div style='overflow-x:auto;'><table id='hbDiagnosticHealthTable' style='width:100%;border-collapse:collapse;font-size:10px;'>" +
        "<thead><tr style='background:#263746;color:#fff;'>" +
        "<th style='${headerStyle}' data-sort-type='number' onclick='hbSortDiagnosticHealth(this,0)'>ID <span class='hb-sort-indicator'></span></th>" +
        "<th style='${headerStyle}' data-sort-type='text' onclick='hbSortDiagnosticHealth(this,1)'>Device <span class='hb-sort-indicator'></span></th>" +
        "<th style='${headerStyle}' data-sort-type='text' onclick='hbSortDiagnosticHealth(this,2)'>Driver <span class='hb-sort-indicator'></span></th>" +
        "<th style='${headerStyle}' data-sort-type='text' onclick='hbSortDiagnosticHealth(this,3)'>Detected Methods <span class='hb-sort-indicator'></span></th>" +
        "<th style='${headerStyle}' data-sort-type='text' onclick='hbSortDiagnosticHealth(this,4)'>healthStatus <span class='hb-sort-indicator'></span></th>" +
        "<th style='${headerStyle}' data-sort-type='text' onclick='hbSortDiagnosticHealth(this,5)'>healthStatus Updated <span class='hb-sort-indicator'></span></th>" +
        "<th style='${headerStyle}' data-sort-type='text' onclick='hbSortDiagnosticHealth(this,6)'>Last Activity <span class='hb-sort-indicator'></span></th>" +
        "</tr></thead><tbody>"

    rows.each { row ->
        html += "<tr><td>${escapeHtml(row.id)}</td><td>${deviceLabelLink(row)}</td><td>${escapeHtml(row.driver)}</td>" +
            "<td>${escapeHtml((row.methods ?: []).join(', '))}</td><td>${escapeHtml(row.healthStatus)}</td>" +
            "<td>${escapeHtml(row.healthStatusAt)}</td><td>${escapeHtml(row.lastActivity)}</td></tr>"
    }

    html += "</tbody></table></div>"
    html += """<script>
function hbSortDiagnosticHealth(header, columnIndex) {
    var table = document.getElementById('hbDiagnosticHealthTable');
    if (!table) return;
    var body = table.getElementsByTagName('tbody')[0];
    if (!body) return;

    var headers = table.getElementsByTagName('th');
    var currentDirection = header.getAttribute('data-sort-direction') || '';
    var direction = currentDirection === 'asc' ? 'desc' : 'asc';
    var sortType = header.getAttribute('data-sort-type') || 'text';
    var rows = Array.prototype.slice.call(body.getElementsByTagName('tr'));

    rows.sort(function(a, b) {
        var aText = (a.cells[columnIndex] ? a.cells[columnIndex].textContent : '').trim();
        var bText = (b.cells[columnIndex] ? b.cells[columnIndex].textContent : '').trim();
        if (aText === '' && bText !== '') return 1;
        if (bText === '' && aText !== '') return -1;

        var comparison = 0;
        if (sortType === 'number') {
            var aNumber = parseFloat(aText);
            var bNumber = parseFloat(bText);
            aNumber = isNaN(aNumber) ? 0 : aNumber;
            bNumber = isNaN(bNumber) ? 0 : bNumber;
            comparison = aNumber - bNumber;
        } else {
            comparison = aText.localeCompare(bText, undefined, {numeric:true, sensitivity:'base'});
        }
        return direction === 'asc' ? comparison : -comparison;
    });

    rows.forEach(function(row) { body.appendChild(row); });
    Array.prototype.forEach.call(headers, function(item) {
        item.removeAttribute('data-sort-direction');
        var indicator = item.getElementsByClassName('hb-sort-indicator')[0];
        if (indicator) indicator.textContent = '';
    });
    header.setAttribute('data-sort-direction', direction);
    var activeIndicator = header.getElementsByClassName('hb-sort-indicator')[0];
    if (activeIndicator) activeIndicator.textContent = direction === 'asc' ? ' ▲' : ' ▼';
}
</script>"""
    return html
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
        Map batteryCounts = (state.batteryCounts instanceof Map) ? state.batteryCounts :
            [healthy:0, fair:0, weak:0, failing:0, unknown:0]
        List batteryFindings = (state.batteryInventory instanceof List) ?
            state.batteryInventory.findAll { row -> (row.batteryStatus ?: "Unknown") in ["Weak", "Failing"] }.collect { row ->
                [id:(row.id ?: "").toString(),
                 name:(row.label ?: row.name ?: "Unknown").toString(),
                 status:(row.batteryStatus ?: "").toString(),
                 level:row.batteryPercent != null ? row.batteryPercent.toString() : ""]
            } : []
        Map snapshot = [
            generatedAt: new Date().format("yyyy-MM-dd HH:mm:ss", location.timeZone),
            healthSummary: findings ? "PROBLEMS FOUND" : "ALL CLEAR",
            healthFindings: findings,
            batteryCounts: [healthy:(batteryCounts.healthy ?: 0) as Integer,
                            fair:(batteryCounts.fair ?: 0) as Integer,
                            weak:(batteryCounts.weak ?: 0) as Integer,
                            failing:(batteryCounts.failing ?: 0) as Integer,
                            unknown:(batteryCounts.unknown ?: 0) as Integer],
            batteryFindings: batteryFindings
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
    boolean hasBattery = capabilityNames.contains("battery")
    boolean hasHealthStatus = attributeNames.contains("healthstatus")
    boolean declaresHubitatPing = capabilityNames.contains("healthcheck") || commandNames.contains("ping")
    boolean jasActiveInterface = commandNames.contains("health check") && hasHealthStatus && !declaresHubitatPing
    boolean jasPassiveInterface = hasBattery && hasHealthStatus && !commandNames.contains("health check") && !declaresHubitatPing
    def healthKey = attrs.keySet().find { it.toString().equalsIgnoreCase("healthStatus") }
    String healthValue = healthKey == null || attrs[healthKey] == null ? "" : "healthStatus: ${attrs[healthKey]}"
    String statusValue = healthValue
    boolean hubitatHealth = declaresHubitatPing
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
    Long healthStatusUpdatedEpoch = null
    try {
        def healthState = platformDevice?.currentState("healthStatus")
        if (healthState?.date instanceof Date) {
            healthStatusUpdatedEpoch = healthState.date.time
            healthStatusUpdated = healthState.date.format("yyyy-MM-dd HH:mm:ss", location.timeZone)
        }
    } catch (ignored) {}
    Map values = [healthStatus:healthValue, healthStatusUpdated:healthStatusUpdated,
                  healthStatusUpdatedEpoch:healthStatusUpdatedEpoch]
    String name = record.name?.toString() ?: ""
    String label = record.label?.toString() ?: name
    return [id:record.id?.toString() ?: "", name:name, label:label, driver:driver,
        candidateJasActive:jasActiveInterface, candidateJasPassive:jasPassiveInterface, candidateHubitat:hubitatHealth,
        candidateThirdPartyHealth:(healthKey != null),
        methods:[], values:values, healthValue:statusValue, lastActivity:lastActivity,
        lastActivityEpoch:lastActivityEpoch, needsReview:false, reviewReason:"", hasBattery:hasBattery,
        battery:(attributeNames.contains("battery") ? attrs[attrs.keySet().find { it.toString().equalsIgnoreCase("battery") }] : null),
        batteryVoltage:(attributeNames.contains("batteryvoltage") ? attrs[attrs.keySet().find { it.toString().equalsIgnoreCase("batteryvoltage") }] : null),
        batteryAttributePresent:attributeNames.contains("battery"),
        batteryVoltageAttributePresent:attributeNames.contains("batteryvoltage"),
        capabilities:caps.collect { it.toString() },
        attributes:attrs]
}

/** Assign exactly one enabled health check in the agreed priority order. */
private void assignExclusiveHealthCheck(Map row) {
    List priority = [
        [key:"jasActive", candidate:"candidateJasActive"],
        [key:"jasPassive", candidate:"candidateJasPassive"],
        [key:"hubitatPing", candidate:"candidateHubitat"],
        [key:"thirdPartyHealth", candidate:"candidateThirdPartyHealth"]
    ]
    Map selected = priority.find { item ->
        if (row[item.candidate] != true || !methodEnabled(item.key)) return false
        if (item.key == "thirdPartyHealth") return normalizeHealthStatus(row.values?.healthStatus?.toString()) != ""
        return true
    }
    if (selected) {
        row.assignedHealthCheck = selected.key
        row.methods = [selected.key]
        String raw = selected.key == "thirdPartyHealth" ? row.values?.healthStatus : row.healthValue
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
    // Health methods are no longer user-disableable. Retain this helper so
    // existing evaluation paths remain stable; every recognized method is enabled.
    return key in ["jasActive", "jasPassive", "hubitatPing", "thirdPartyHealth", "lastActivity"]
}
/** Return true when an enabled status method has a recognized, usable value. */
private boolean hasUsableStatusHealthMethod(Map row) {
    if (!(row.assignedHealthCheck in ["jasActive", "jasPassive", "hubitatPing", "thirdPartyHealth"])) return false
    String raw = row.assignedHealthCheck == "thirdPartyHealth" ? row.values?.healthStatus?.toString() : row.healthValue?.toString()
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
    // Informational cadence profile: collect from the existing inventory scan only.
    // This runs for every device, including those with usable JAS/third-party status.
    final int MAX_EVENT_HISTORY = getCadenceHistorySize()
    final int MIN_GAPS = 3
    final long MIN_GAP_MS = 30L * 60L * 1000L
    final long nowMs = now()
    String id = row.id?.toString() ?: ""
    Map allHistory = (state.reportingHistory instanceof Map) ? state.reportingHistory : [:]
    Map history = (allHistory[id] instanceof Map) ? allHistory[id] : [:]
    List<Long> eventTimes = []
    boolean historyRead = false

    if (platformDevice != null) {
        try {
            def events = platformDevice.eventsSince(new Date(0L), [max: MAX_EVENT_HISTORY])
            eventTimes = (events ?: []).findAll { ev ->
                ev?.name && !ev.name.toString().equalsIgnoreCase("healthStatus") && ev.date != null
            }.collect { ev ->
                try { ev.date instanceof Date ? ev.date.time : Date.parse("yyyy-MM-dd'T'HH:mm:ssZ", ev.date.toString()).time }
                catch (ignored) { try { ev.date.toString().isNumber() ? ev.date.toString().toLong() : null } catch (ignored2) { null } }
            }.findAll { it != null && it <= nowMs }.unique().sort()
            historyRead = true
        } catch (Exception e) {
            logDebug "Meaningful event history unavailable for cadence profile ${id}: ${e.message}"
        }
    }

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
    if (gaps.size() > MAX_EVENT_HISTORY - 1) gaps = gaps.takeRight(MAX_EVENT_HISTORY - 1)

    Long lastMeaningfulEvent = eventTimes ? eventTimes[-1] : null
    Long lastActivity = row.lastActivityEpoch instanceof Number ? row.lastActivityEpoch as Long : null
    try {
        def healthState = platformDevice?.currentState("healthStatus")
        if (healthState?.date instanceof Date && lastActivity != null && Math.abs(lastActivity - healthState.date.time) < 5000L) {
            lastActivity = history.lastMeaningfulEvent ? history.lastMeaningfulEvent as Long : lastMeaningfulEvent
        }
    } catch (ignored) {}

    Long effectiveLastReport = lastMeaningfulEvent
    if (lastActivity != null && (effectiveLastReport == null || lastActivity > effectiveLastReport)) effectiveLastReport = lastActivity
    if (effectiveLastReport == null && history.lastMeaningfulEvent) effectiveLastReport = history.lastMeaningfulEvent as Long
    row.genuineLastActivityEpoch = effectiveLastReport

    // Store the profile independently of the health-check assignment.
    row.reportingHistoryCount = eventTimes.size()
    row.reportingGapCount = gaps.size()
    row.reportingHistoryAvailable = historyRead
    row.reportingProfileLastEvent = lastMeaningfulEvent
    row.reportingLastEvent = effectiveLastReport
    row.reportingIntervalHours = null
    row.reportingLearningStatus = historyRead ? "Learning" : "History unavailable"
    if (gaps.size() >= MIN_GAPS) {
        List<Long> sorted = gaps.sort()
        int mid = (int)(sorted.size() / 2)
        Long medianGap = sorted.size() % 2 ? sorted[mid] : ((sorted[mid - 1] + sorted[mid]) / 2L)
        history.gaps = gaps
        history.medianGapMs = medianGap
        history.lastLearnedAt = nowMs
        row.reportingIntervalHours = Math.round(medianGap / 3600000.0d * 100.0d) / 100.0d
        row.reportingLearningStatus = "Learned"
    } else if (history.medianGapMs instanceof Number) {
        row.reportingIntervalHours = Math.round((history.medianGapMs as Long) / 3600000.0d * 100.0d) / 100.0d
        row.reportingLearningStatus = "Learned (retained)"
    } else if (historyRead) {
        row.reportingLearningStatus = "Learning (${gaps.size()}/${MIN_GAPS} gaps)"
    }
    if (lastMeaningfulEvent != null) history.lastMeaningfulEvent = lastMeaningfulEvent
    history.lastEventTimes = eventTimes.takeRight(MAX_EVENT_HISTORY)
    allHistory[id] = history
    state.reportingHistory = allHistory

    // Health evaluation remains independent: status methods take precedence;
    // Last Activity is the sole reporting-time fallback and retains its 36h window.
    boolean usableStatus = hasUsableStatusHealthMethod(row)
    row.reportingMethod = usableStatus ? "Not required (usable status)" : "Last Activity fallback"
    row.reportingWindowHours = usableStatus ? null : getLastActivityCutoffHours()
}

private String buildCadenceTable(List rows) {
    if (!rows) return "No devices are available in the current inventory."
    String id = "hbCadenceProfileTable"
    String[] headers = ["ID", "Device", "Driver", "Status", "Learned Interval (h)", "Meaningful Events", "Usable Gaps", "Most Recent Event", "Learning Status"]
    String[] types = ["number", "text", "text", "text", "number", "number", "number", "text", "text"]
    String html = "<div style='padding:7px 9px;margin:0 0 8px 0;background:#EAF0F5;border-left:4px solid #3B647F;'><i>Informational profile only. Each scheduled inventory scan compares available event timestamps. Estimates become more useful as additional reporting events are observed; no health result is derived from this table.</i></div>"
    html += "<div style='overflow-x:auto;'><table id='${id}' style='width:100%;border-collapse:collapse;font-size:11px;line-height:1.3;'><thead><tr style='background:#263746;color:#fff;'>"
    headers.eachWithIndex { String label, int i ->
        html += "<th style='padding:7px 6px;text-align:left;white-space:nowrap;cursor:pointer;border:1px solid #53616d;' data-sort-type='${types[i]}' onclick=\"hbSortReportTable(this,${i},'${id}')\">${label} <span class='hb-sort-indicator'></span></th>"
    }
    html += "</tr></thead><tbody>"
    rows.eachWithIndex { row, int index ->
        String bg = index % 2 == 0 ? "#FFFFFF" : "#EEF3F7"
        String lastEvent = row.reportingProfileLastEvent instanceof Number ? new Date(row.reportingProfileLastEvent as Long).format("yyyy-MM-dd HH:mm:ss", location.timeZone) : ""
        String rawStatus = row.values?.healthStatus?.toString() ?: ""
        if (rawStatus.contains(":")) rawStatus = rawStatus.substring(rawStatus.indexOf(":") + 1).trim()
        String statusValue = rawStatus ? rawStatus.toLowerCase().capitalize() : ""
        String statusColor = reportStatusTextColor(rawStatus, row.healthClassification?.toString())
        String statusStyle = reportStatusCellStyle(statusColor)
        String statusHtml = statusValue ? "<span style='${statusStyle}'>${escapeHtml(statusValue)}</span>" : ""
        html += "<tr style='background:${bg};color:#263746;'><td style='padding:6px;border:1px solid #D7E0E8;'>${escapeHtml(row.id)}</td><td style='padding:6px;border:1px solid #D7E0E8;'>${deviceLabelLink(row)}</td><td style='padding:6px;border:1px solid #D7E0E8;'>${escapeHtml(row.driver)}</td><td style='padding:6px;border:1px solid #D7E0E8;${statusStyle}'>${statusHtml}</td><td style='padding:6px;border:1px solid #D7E0E8;text-align:center;'>${escapeHtml(row.reportingIntervalHours ?: '')}</td><td style='padding:6px;border:1px solid #D7E0E8;text-align:center;'>${row.reportingHistoryCount ?: 0}</td><td style='padding:6px;border:1px solid #D7E0E8;text-align:center;'>${row.reportingGapCount ?: 0}</td><td style='padding:6px;border:1px solid #D7E0E8;'>${escapeHtml(lastEvent)}</td><td style='padding:6px;border:1px solid #D7E0E8;'>${escapeHtml(row.reportingLearningStatus ?: 'Learning')}</td></tr>"
    }
    html += "</tbody></table></div>"
    return html + reportTableSortScript()
}

/** Binary device-health result: explicit Offline fails; otherwise use recognized
 * health status or genuine Last Activity. Cadence is informational only. */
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

    // Third-party status is evaluated from its current value at scan time.
    // The driver/vendor owns status aging; this app does not impose a timestamp
    // freshness window. healthStatus is the sole third-party status attribute.
    if (row.assignedHealthCheck == "thirdPartyHealth") {
        String statusAttribute = "healthStatus"
        String raw = values.healthStatus?.toString()
        String normalized = normalizeHealthStatus(raw)
        if (normalized == "Problem") {
            row.healthClassification = "Problem"
            row.healthReason = "${statusAttribute} currently reports offline/unhealthy: ${raw}"
            return
        }
        if (normalized == "Healthy") {
            row.healthClassification = "Healthy"
            row.healthReason = "${statusAttribute} currently reports healthy: ${raw}"
            return
        }
        // Normally an unrecognized value is excluded during assignment. Keep
        // this defensive branch in case the value changes during processing.
        row.healthClassification = "Problem"
        row.healthReason = "${statusAttribute} value is not recognized: ${raw ?: 'empty'}"
        row.needsReview = true
        row.reviewReason = row.healthReason
        return
    }

    // Evaluate every enabled, applicable status method. Priority determines
    // which usable result controls the final classification; it does not stop
    // collection/evaluation of lower-priority methods.
    List<String> priority = ["jasActive", "jasPassive", "hubitatPing", "thirdPartyHealth"]
    Map methodResults = [:]
    String authoritativeMethod = null
    String authoritativeValue = null
    String authoritativeStatus = ""

    priority.each { String methodKey ->
        if (methodKey in methods) {
            String rawValue = (methodKey == "thirdPartyHealth" ? values.healthStatus : row.healthValue)?.toString()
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

    // Last Activity is strictly the fallback when none of
    // the enabled status methods supplied a recognized result.
    boolean reportingFallbackEnabled = (row.reportingMethod == "Last Activity fallback" && methodEnabled("lastActivity"))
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
    String id = "hbProblemReportTable"
    String[] headers = ["Device", "Finding", "Last Activity", "Battery"]
    String html = "<div style='overflow-x:auto;'><table id='${id}' style='width:100%;border-collapse:collapse;font-size:11px;'><thead><tr style='background:#263746;color:#fff;'>"
    headers.eachWithIndex { String label, int i ->
        html += "<th style='cursor:pointer;' data-sort-type='text' onclick=\"hbSortReportTable(this,${i},'${id}')\">${label} <span class='hb-sort-indicator'></span></th>"
    }
    html += "</tr></thead><tbody>"
    rows.eachWithIndex { row, int index ->
        String bg = index % 2 == 0 ? "#FFFFFF" : "#EEF3F7"
        html += "<tr style='background:${bg};color:#263746;'><td style='padding:6px;border:1px solid #D7E0E8;'>${deviceLabelLink(row)}</td><td style='padding:6px;border:1px solid #D7E0E8;'>${escapeHtml(row.healthReason)}</td><td style='padding:6px;border:1px solid #D7E0E8;'>${escapeHtml(row.lastActivity)}</td><td style='padding:6px;border:1px solid #D7E0E8;'>${escapeHtml(row.battery)}</td></tr>"
    }
    return html + "</tbody></table></div>" + reportTableSortScript()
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
    String previousAppVersion = state.appVersion?.toString()
    checkAndLogVersionDemarcation()
    logInfo "Updating app configuration..."
    if (previousAppVersion != version()) {
        app.updateSetting("methodFilter", [value: "all", type: "enum"])
        app.updateSetting("batteryReportFilter", [value: "all", type: "enum"])
        logInfo "Health and battery Display reports reset to their complete inventory views for this app version."
    }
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
    String appLabel = "Health & Battery Monitor"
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
