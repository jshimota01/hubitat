/**
 * Health & Battery Monitor - Tile (Custom)
 * Platform: Hubitat Elevation
 * Author: James Shimota
 *
 * Purpose:
 *   Presentation-only dashboard device. Device Inventory sends the finished
 *   health findings selected by the app. JD Battery Monitor supplies supplemental
 *   battery findings through Notification. This driver does not evaluate health,
 *   apply thresholds, or merge JD health findings.
 *
 * Changelog:
 *   v1.2.1  12/16/26  jshimota  Restored missing findingHtml renderer helper
 *                               used by the tile's health and battery rows.
 *   v1.2.0  12/16/26  jshimota  Presentation-only tile. Receives finished health
 *                               display snapshots from Device Inventory; removed
 *                               JD health parsing and all health/battery filters.
 *                               JD Battery Monitor findings remain supplemental.
 *   v1.1.0  12/16/26  jshimota  Rebuilt as one consolidated health view. Full
 *                               inventory evaluations (healthy/problem/unresolved)
 *                               take precedence over JD health reports; JD health
 *                               fills only unresolved or absent app results. Battery
 *                               Fair/Poor/Dead findings are rendered as concise,
 *                               color-coded device rows. Removed source timestamp
 *                               display and separate JD source lists.
 *   v1.0.0  12/15/26  jshimota  Initial dedicated tile implementation.
 **/

static String version() { return '1.2.1' }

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
    logDebug "Accepted JD battery report: ${parsed.size()} battery findings."
    renderTile()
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
        if (t.startsWith("🔴 Poor:")) section = "Poor"
        else if (t.startsWith("🟠 Fair:")) section = "Fair"
        else if (t.startsWith("🟢 Good:") || t.startsWith("🟢 Excellent:")) section = "Ignore"
        else if (t.startsWith("⚠️ High Drain")) section = "High Drain"
        else if (t.startsWith("⚠️ Stale Devices:")) section = "Stale"
        else if (t.startsWith("🪫 Dead Batteries:")) section = "Dead"
        else if (t.startsWith("• ") && section in ["Poor", "Fair", "High Drain", "Stale", "Dead"]) {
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
    List batteryDisplay = (state.batteryFindings instanceof List) ? state.batteryFindings : []

    String html = "<div style='font-family:Arial,sans-serif;background:#17232e;color:#f2f5f7;padding:8px;border-radius:6px;'>"
    html += "<div style='text-align:center;font-size:16px;font-weight:bold;padding:4px 2px 8px;'>Health &amp; Battery Monitor</div>"
    html += "<div style='color:#ff9b9b;font-weight:bold;border-bottom:1px solid #52616d;padding:4px 0;'>📡 DEVICE HEALTH</div>"
    if (!healthDisplay) html += "<div style='padding:6px 2px;color:#8fe0a6;'>${esc(state.healthSummary ?: 'ALL CLEAR')}</div>"
    healthDisplay.each { f ->
        String detail = f.reason ?: f.status ?: "Device health failure"
        html += findingHtml(f.name, detail, "#ff7777")
    }

    html += "<div style='color:#ffd27d;font-weight:bold;border-bottom:1px solid #52616d;padding:7px 0 4px;'>🔋 BATTERY STATUS</div>"
    if (!batteryDisplay) html += "<div style='padding:6px 2px;color:#8fe0a6;'>ALL CLEAR</div>"
    batteryDisplay.each { f ->
        String prefix = f.status == "Fair" ? "Fair - " : (f.status == "Poor" ? "Poor - " : (f.status == "Dead" ? "Dead - " : f.status + " - "))
        String color = f.status == "Fair" ? "#ffad32" : "#ff7777"
        String value = f.level != null ? "${f.level}% " : ""
        html += findingHtml("${prefix}${value}${f.name}", "", color)
    }
    html += "</div>"
    sendEvent(name:"tileHtml", value:html, isStateChange:true)
    sendEvent(name:"healthProblems", value:healthDisplay.size().toString(), isStateChange:true)
    sendEvent(name:"batteryProblems", value:batteryDisplay.size().toString(), isStateChange:true)
    sendEvent(name:"tileStatus", value:"Updated", isStateChange:true)
}

private String findingHtml(String name, String status, String color) {
    String detail = status ? "<div style='font-size:10px;color:${color};'>${esc(status)}</div>" : ""
    return "<div style='padding:4px 2px 4px 8px;border-bottom:1px solid #34434e;'><span style='font-size:12px;color:${color};'>${esc(name)}</span>${detail}</div>"
}

private String stampNow() { return new Date().format("yyyy-MM-dd HH:mm:ss", location.timeZone) }
private String esc(def value) {
    String s = value == null ? "" : value.toString()
    return s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;").replace("'","&#39;")
}
private void logDebug(String msg) { /* presentation driver intentionally keeps no configurable logic */ }
private void logWarn(String msg) { log.warn msg }
