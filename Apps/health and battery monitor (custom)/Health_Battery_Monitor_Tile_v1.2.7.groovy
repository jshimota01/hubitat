/**
 * Health & Battery Monitor - Tile (Custom)
 * Platform: Hubitat Elevation
 * Author: James Shimota
 *
 * Purpose:
 *   Presentation-only dashboard device. Device Inventory sends the finished
 *   health findings and authoritative battery-condition results selected by the
 *   Device Inventory app. JD Battery Monitor notifications are retained as
 *   supplemental state only and do not affect tile battery totals. This driver
 *   does not evaluate health or apply battery thresholds.
 *
 * Changelog:
 *   v1.2.7  12/25/26  jshimota  Increase dashboard-rendered tile typography by 17% when the tile viewport is taller; preserve the device GUI sizing.
 *   v1.2.6  12/25/26  jshimota  Render authoritative battery counts and Weak/Failing device details from Device Inventory snapshots; ignore JD notifications for tile totals and restore more readable row typography.
 *   v1.2.5  12/24/26  jshimota  Rebuilt battery tile as four condition-count rows with matching colored dots; show device details only under Weak and Failing.
 *   v1.2.4  12/20/26  jshimota  Reformatted the complete changelog so every version entry is kept on one continuous source line; no driver behavior changes.
 *   v1.2.3  12/20/26  jshimota  Add consistent traffic-light health and battery summaries; place status text and indicator dots at the right edge of each section heading; derive battery severity from the worst reported finding.
 *   v1.2.2  12/16/26  jshimota  Dashboard-fit presentation: full-height dark tile, consistent status colors and typography, fixed Last Updated footer, clipped overflow and single-line ellipsis for findings.
 *   v1.2.1  12/16/26  jshimota  Restored missing findingHtml renderer helper used by the tile's health and battery rows.
 *   v1.2.0  12/16/26  jshimota  Presentation-only tile. Receives finished health display snapshots from Device Inventory; removed JD health parsing and all health/battery filters. JD Battery Monitor findings remain supplemental.
 *   v1.1.0  12/16/26  jshimota  Rebuilt as one consolidated health view. Full inventory evaluations (healthy/problem/unresolved) take precedence over JD health reports; JD health fills only unresolved or absent app results. Battery Fair/Poor/Dead findings are rendered as concise, color-coded device rows. Removed source timestamp display and separate JD source lists.
 *   v1.0.0  12/15/26  jshimota  Initial dedicated tile implementation.
 **/

static String version() { return '1.2.7' }

metadata {
    definition(name: "Health & Battery Monitor - Tile (Custom)", namespace: "jshimota",
        author: "James Shimota", importUrl: "") {
        capability "Notification"
        capability "Initialize"
        attribute "tileHtml", "string"
        attribute "healthProblems", "string"
        attribute "batteryProblems", "string"
        attribute "inventoryUpdated", "string"
        attribute "batteryReportUpdated", "string"
        attribute "tileStatus", "string"
        command "setDisplaySnapshot", [[name:"Display Snapshot JSON*", type:"STRING", description:"Finished health display snapshot from Device Inventory app"]]
        command "refreshTile", []
    }
}

def installed() { initialize() }
def updated() { initialize() }

def initialize() {
    if (!(state.healthDisplay instanceof List)) state.healthDisplay = []
    if (!(state.batteryFindings instanceof List)) state.batteryFindings = []
    if (!(state.batteryInventoryFindings instanceof List)) state.batteryInventoryFindings = []
    if (!(state.batteryCounts instanceof Map)) state.batteryCounts = [healthy:0, fair:0, weak:0, failing:0, unknown:0]
    if (!state.sourceTimes) state.sourceTimes = [:]
    renderTile()
}

/** JD Battery Monitor remains the only supplemental notification source. */
def deviceNotification(String message) {
    if (!message?.trim()) return
    String body = message.trim()
    if (!body.contains("🔋 Battery Summary")) {
        logDebug "Ignored non-battery notification; health is supplied only by Device Inventory."
        return
    }
    List parsed = parseBatteryReport(body)
    if (parsed == null) {
        logWarn "Ignored unrecognized JD battery report; previous battery findings retained."
        return
    }
    state.batteryFindings = parsed
    state.sourceTimes.battery = stampNow()
    logDebug "Accepted supplemental JD battery report: ${parsed.size()} findings; tile totals remain sourced from Device Inventory."
}

/** Store exactly the health findings selected by the Device Inventory app. */
def setDisplaySnapshot(String snapshotJson) {
    if (!snapshotJson?.trim()) {
        logWarn "Empty display snapshot ignored; previous display retained."
        return
    }
    try {
        def parsed = new groovy.json.JsonSlurper().parseText(snapshotJson)
        if (!(parsed instanceof Map) || !(parsed.healthFindings instanceof List)) {
            throw new IllegalArgumentException("Expected display snapshot with healthFindings array")
        }
        List clean = parsed.healthFindings.findAll { it instanceof Map && it.name }.collect { row ->
            [id:(row.id ?: "").toString(),
             name:row.name.toString(),
             status:(row.status ?: "").toString(),
             reason:(row.reason ?: "").toString(),
             lastActivity:(row.lastActivity ?: "").toString()]
        }
        state.healthDisplay = clean
        state.healthSummary = (parsed.healthSummary ?: (clean ? "PROBLEMS FOUND" : "ALL CLEAR")).toString()
        if (parsed.batteryCounts instanceof Map && parsed.batteryFindings instanceof List) {
            Map incomingCounts = parsed.batteryCounts
            state.batteryCounts = [
                healthy:(incomingCounts.healthy ?: 0) as Integer,
                fair:(incomingCounts.fair ?: 0) as Integer,
                weak:(incomingCounts.weak ?: 0) as Integer,
                failing:(incomingCounts.failing ?: 0) as Integer,
                unknown:(incomingCounts.unknown ?: 0) as Integer
            ]
            state.batteryInventoryFindings = parsed.batteryFindings.findAll { it instanceof Map && it.name && it.status in ["Weak", "Failing"] }.collect { row ->
                [id:(row.id ?: "").toString(), name:row.name.toString(), status:row.status.toString(), level:(row.level ?: "").toString()]
            }
        }
        state.sourceTimes.health = stampNow()
        sendEvent(name:"inventoryUpdated", value:state.sourceTimes.health, isStateChange:true)
        sendEvent(name:"tileStatus", value:"Finished display snapshot received", isStateChange:true)
        renderTile()
    } catch (Exception e) {
        logWarn "Invalid display snapshot ignored; previous display retained: ${e.message}"
    }
}

def refreshTile() { renderTile() }

private List parseBatteryReport(String body) {
    int headerAt = body.indexOf("🔋 Battery Summary")
    if (headerAt < 0) return null
    body = body.substring(headerAt)
    List findings = []
    String section = ""
    body.readLines().each { line ->
        String t = line.trim()
        if (t.startsWith("🔴 Poor:")) section = "Weak"
        else if (t.startsWith("🟠 Fair:")) section = "Fair"
        else if (t.startsWith("🟢 Good:") || t.startsWith("🟢 Excellent:")) section = "Healthy"
        else if (t.startsWith("⚠️ High Drain")) section = "Weak"
        else if (t.startsWith("⚠️ Stale Devices:")) section = "Weak"
        else if (t.startsWith("🪫 Dead Batteries:")) section = "Failing"
        else if (t.startsWith("• ") && section in ["Healthy", "Fair", "Weak", "Failing"]) {
            String detail = t.substring(2).trim()
            Integer level = null
            def pct = (detail =~ /^(\d{1,3})%\s+/)
            if (pct.find()) {
                level = pct.group(1).toInteger()
                detail = detail.substring(pct.group(0).length()).trim()
            }
            findings << [name:detail, status:section, level:level, detail:t.substring(2).trim()]
        }
    }
    return findings
}

private void renderTile() {
    List healthDisplay = (state.healthDisplay instanceof List) ? state.healthDisplay : []
    List batteryDisplay = (state.batteryInventoryFindings instanceof List) ? state.batteryInventoryFindings : []
    Map batteryCounts = (state.batteryCounts instanceof Map) ? state.batteryCounts : [healthy:0, fair:0, weak:0, failing:0, unknown:0]

    String updatedAt = stampNow()
    String healthLabel = healthDisplay ? "ATTENTION" : "ALL CLEAR"
    String healthColor = healthDisplay ? "#ef5350" : "#36c879"


    String html = "<style>.hbm-tile-root { --hbm-text-scale:1; } @media (min-height:300px) { .hbm-tile-root { --hbm-text-scale:1.17; } }</style><div class='hbm-tile-root' style='width:100%;height:100%;min-height:100%;box-sizing:border-box;display:flex;flex-direction:column;overflow:hidden;background:#1e252d;color:#e5e9ed;padding:8px 10px 6px;border-radius:6px;font-family:Arial,Helvetica,sans-serif;'>"

    html += "<div style='flex:0 0 auto;text-align:center;font-size:calc(15px * var(--hbm-text-scale, 1));font-weight:bold;line-height:calc(19px * var(--hbm-text-scale, 1));color:#e5e9ed;padding:1px 0 5px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;'>Health &amp; Battery Monitor</div>"
    html += "<div style='flex:1 1 auto;min-height:0;overflow:hidden;'>"

    html += statusHeaderHtml("📡 DEVICE HEALTH", healthLabel, healthColor)
    if (healthDisplay) {
        healthDisplay.each { f ->
            String detail = f.reason ?: f.status ?: "Device health failure"
            html += findingHtml(f.name, detail, "#ef858d")
        }
    }

    html += "<div style='color:#e5e9ed;font-size:calc(14px * var(--hbm-text-scale, 1));font-weight:bold;line-height:calc(19px * var(--hbm-text-scale, 1));border-bottom:1px solid #46515b;padding:2px 1px 3px;'>🔋 BATTERY STATUS</div>"
    List batteryConditions = [
        [key:"Healthy", label:"Healthy", color:"#15803D"],
        [key:"Fair", label:"Fair", color:"#2563EB"],
        [key:"Weak", label:"Weak", color:"#D97706"],
        [key:"Failing", label:"Failing", color:"#B91C1C"]
    ]
    batteryConditions.each { condition ->
        Integer count = (batteryCounts[condition.key.toLowerCase()] ?: 0) as Integer
        html += batteryConditionHtml(count, condition.label, condition.color)
        if (condition.key in ["Weak", "Failing"]) {
            List matches = batteryDisplay.findAll { f -> (f.status ?: "").toString() == condition.key }
            matches.each { f ->
                String value = f.level != null && f.level.toString() != "" ? "${f.level}% " : ""
                html += findingHtml("${value}${f.name}", "", condition.color)
            }
        }
    }

    html += "</div>"
    html += "<div style='flex:0 0 auto;border-top:1px solid #46515b;padding-top:4px;margin-top:3px;color:#89939c;font-size:calc(10px * var(--hbm-text-scale, 1));line-height:calc(12px * var(--hbm-text-scale, 1));white-space:nowrap;overflow:hidden;text-overflow:ellipsis;'>Last Updated: ${esc(updatedAt)}</div>"
    html += "</div>"

    sendEvent(name:"tileHtml", value:html, isStateChange:true)
    sendEvent(name:"healthProblems", value:healthDisplay.size().toString(), isStateChange:true)
    sendEvent(name:"batteryProblems", value:(((batteryCounts.weak ?: 0) as Integer) + ((batteryCounts.failing ?: 0) as Integer)).toString(), isStateChange:true)
    sendEvent(name:"tileStatus", value:"Updated", isStateChange:true)
}

private String statusHeaderHtml(String title, String label, String color) {
    return "<div style='display:flex;align-items:center;justify-content:space-between;gap:6px;color:#e5e9ed;font-size:calc(14px * var(--hbm-text-scale, 1));font-weight:bold;line-height:calc(19px * var(--hbm-text-scale, 1));border-bottom:1px solid #46515b;padding:2px 1px 3px;'>" +
           "<span style='min-width:0;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;'>${title}</span>" +
           "<span style='display:flex;align-items:center;gap:5px;flex:0 0 auto;color:${color};font-size:calc(11px * var(--hbm-text-scale, 1));white-space:nowrap;'>${label}<span style='font-size:calc(15px * var(--hbm-text-scale, 1));line-height:calc(15px * var(--hbm-text-scale, 1));color:${color};'>●</span></span></div>"
}

private String batteryConditionHtml(Integer count, String label, String color) {
    return "<div style='display:flex;align-items:center;justify-content:flex-start;gap:7px;padding:2px 2px 2px 7px;border-bottom:1px solid #303b45;font-size:calc(13px * var(--hbm-text-scale, 1));line-height:calc(18px * var(--hbm-text-scale, 1));white-space:nowrap;'>" +
           "<span style='color:#e5e9ed;font-weight:bold;'>${count}</span>" +
           "<span style='color:#cbd3da;'>${label}</span>" +
           "<span style='font-size:calc(14px * var(--hbm-text-scale, 1));line-height:calc(14px * var(--hbm-text-scale, 1));color:${color};'>●</span></div>"
}

private String findingHtml(String name, String status, String color) {
    String detail = status ? "<div style='font-size:calc(10px * var(--hbm-text-scale, 1));line-height:calc(12px * var(--hbm-text-scale, 1));color:#aab3bb;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;'>${esc(status)}</div>" : ""
    return "<div style='flex:0 0 auto;min-width:0;padding:3px 2px 3px 7px;border-bottom:1px solid #303b45;overflow:hidden;'><div style='font-size:calc(13px * var(--hbm-text-scale, 1));line-height:calc(17px * var(--hbm-text-scale, 1));color:${color};white-space:nowrap;overflow:hidden;text-overflow:ellipsis;'>${esc(name)}</div>${detail}</div>"
}

private String stampNow() { return new Date().format("yyyy-MM-dd HH:mm:ss", location.timeZone) }
private String esc(def value) {
    String s = value == null ? "" : value.toString()
    return s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;").replace("'","&#39;")
}
private void logDebug(String msg) { /* presentation driver intentionally keeps no configurable logic */ }
private void logWarn(String msg) { log.warn msg }
