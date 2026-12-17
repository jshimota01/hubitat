/**
 * Health & Battery Monitor - Tile (Custom)
 * Platform: Hubitat Elevation
 * Author: James Shimota
 *
 * Purpose:
 *   Dedicated dashboard tile that combines problem findings published by the
 *   Health & Battery Monitor Device Inventory app with notification reports
 *   from JD Device Health Monitor and JD Battery Monitor.
 *
 *   This driver does not inspect devices or evaluate device health. The
 *   inventory app owns its health classifications. JD apps remain unchanged
 *   and send their existing notification text through deviceNotification().
 *
 * Setup:
 *   1. Install this driver and create a virtual device using it.
 *   2. Select the virtual device in the JD apps' notification-device lists.
 *   3. Configure the inventory app's publishing connection when its bridge
 *      update is installed.
 *   4. Add the tile's `tileHtml` attribute to a Hubitat Dashboard tile.
 *
 * Changelog:
 *   v1.0.0  12/15/26  jshimota  Initial dedicated tile. Separate inventory,
 *                               JD health, and JD battery data; retain each
 *                               source independently; problem-only rendering.
 **/

static String version() { return '1.0.0' }

metadata {
    definition(name: "Health & Battery Monitor - Tile (Custom)", namespace: "jshimota",
        author: "James Shimota", importUrl: "") {
        capability "Notification"
        capability "Initialize"
        attribute "tileHtml", "string"
        attribute "healthProblems", "string"
        attribute "batteryProblems", "string"
        attribute "inventoryUpdated", "string"
        attribute "healthReportUpdated", "string"
        attribute "batteryReportUpdated", "string"
        attribute "tileStatus", "string"
        command "setInventoryProblems", [[name:"Problem JSON*", type:"STRING", description:"JSON array from Device Inventory app"]]
        command "clearInventoryProblems", []
        command "refreshTile", []
    }
}

preferences {
    input name: "showSourceTimestamps", type: "bool", title: "Show source update timestamps", defaultValue: true
    input name: "showBatteryStale", type: "bool", title: "Show stale-device findings from Battery Monitor", defaultValue: true
    input name: "showBatteryHighDrain", type: "bool", title: "Show high-drain findings from Battery Monitor", defaultValue: true
    input name: "debugLogging", type: "bool", title: "Enable debug logging", defaultValue: false
}

def installed() { initialize() }
def updated() { initialize() }

def initialize() {
    if (state.inventoryProblems == null) state.inventoryProblems = []
    if (state.healthFindings == null) state.healthFindings = []
    if (state.batteryFindings == null) state.batteryFindings = []
    if (state.inventoryUpdated == null) state.inventoryUpdated = ""
    if (state.healthReportUpdated == null) state.healthReportUpdated = ""
    if (state.batteryReportUpdated == null) state.batteryReportUpdated = ""
    renderTile()
}

/** Hubitat Notification capability entry point used by both JD apps. */
def deviceNotification(String message) {
    if (message == null || !message.trim()) return
    String body = message.trim()
    if (body.contains("📡 Device Health Summary")) {
        List parsed = parseHealthReport(body)
        if (parsed != null) {
            state.healthFindings = parsed
            state.healthReportUpdated = new Date().format("yyyy-MM-dd HH:mm:ss", location.timeZone)
            sendEvent(name:"healthProblems", value:parsed.size().toString(), isStateChange:true)
            sendEvent(name:"healthReportUpdated", value:state.healthReportUpdated, isStateChange:true)
            logDebug "Accepted JD Device Health Monitor report (${parsed.size()} problem findings)."
        } else {
            logWarn "Ignored unrecognized or incomplete JD health report; previous valid report retained."
        }
    } else if (body.contains("🔋 Battery Summary")) {
        List parsed = parseBatteryReport(body)
        if (parsed != null) {
            state.batteryFindings = parsed
            state.batteryReportUpdated = new Date().format("yyyy-MM-dd HH:mm:ss", location.timeZone)
            sendEvent(name:"batteryProblems", value:parsed.size().toString(), isStateChange:true)
            sendEvent(name:"batteryReportUpdated", value:state.batteryReportUpdated, isStateChange:true)
            logDebug "Accepted JD Battery Monitor report (${parsed.size()} problem findings)."
        } else {
            logWarn "Ignored unrecognized or incomplete JD battery report; previous valid report retained."
        }
    } else {
        logDebug "Ignored notification that did not match a supported JD report header."
    }
    renderTile()
}

/** Receives the inventory app's already-classified problem-only JSON array. */
def setInventoryProblems(String problemJson) {
    if (problemJson == null || !problemJson.trim()) {
        logWarn "Empty inventory payload ignored; previous inventory findings retained."
        return
    }
    try {
        def parsed = new groovy.json.JsonSlurper().parseText(problemJson)
        if (!(parsed instanceof List)) throw new IllegalArgumentException("Expected JSON array")
        List clean = parsed.findAll { it instanceof Map && (it.name ?: it.label) }.collect { row ->
            [id:(row.id ?: "").toString(), name:(row.name ?: row.label ?: "Unknown").toString(),
             reason:(row.reason ?: row.healthReason ?: "Problem reported by Device Inventory").toString(),
             status:(row.status ?: "").toString(), lastActivity:(row.lastActivity ?: "").toString(),
             battery:(row.battery == null ? "" : row.battery.toString())]
        }
        state.inventoryProblems = clean
        state.inventoryUpdated = new Date().format("yyyy-MM-dd HH:mm:ss", location.timeZone)
        sendEvent(name:"inventoryUpdated", value:state.inventoryUpdated, isStateChange:true)
        sendEvent(name:"tileStatus", value:"Inventory findings received", isStateChange:true)
        renderTile()
    } catch (Exception e) {
        logWarn "Invalid inventory problem payload ignored; previous findings retained: ${e.message}"
    }
}

def clearInventoryProblems() {
    state.inventoryProblems = []
    state.inventoryUpdated = new Date().format("yyyy-MM-dd HH:mm:ss", location.timeZone)
    sendEvent(name:"inventoryUpdated", value:state.inventoryUpdated, isStateChange:true)
    renderTile()
}

def refreshTile() { renderTile() }

private List parseHealthReport(String body) {
    if (!body.startsWith("📡 Device Health Summary")) return null
    List findings = []
    String section = ""
    body.readLines().each { line ->
        String t = line.trim()
        if (t ==~ /[💀🔴🟠🟢]\s+(Offline|Poor|Fair|Good|Excellent):/) {
            section = (t =~ /(Offline|Poor|Fair|Good|Excellent):/)[0][1]
        } else if (t.startsWith("• ") && section in ["Offline", "Poor", "Fair"]) {
            findings << [name:t.substring(2).trim(), status:section]
        }
    }
    return findings
}

private List parseBatteryReport(String body) {
    if (!body.startsWith("🔋 Battery Summary")) return null
    List findings = []
    String section = ""
    body.readLines().each { line ->
        String t = line.trim()
        if (t.startsWith("🔴 Poor:")) section = "Poor"
        else if (t.startsWith("🟠 Fair:")) section = "Fair"
        else if (t.startsWith("🟢 Good:") || t.startsWith("🟢 Excellent:")) section = "Ignore"
        else if (t.startsWith("⚠️ High Drain")) section = (settings.showBatteryHighDrain != false ? "High Drain" : "Ignore")
        else if (t.startsWith("⚠️ Stale Devices:")) section = (settings.showBatteryStale != false ? "Stale" : "Ignore")
        else if (t.startsWith("🪫 Dead Batteries:")) section = "Dead"
        else if (t.startsWith("• ") && section in ["Poor", "Fair", "High Drain", "Stale", "Dead"]) {
            findings << [name:t.substring(2).trim(), status:section]
        }
    }
    return findings
}

private void renderTile() {
    List inventory = (state.inventoryProblems instanceof List) ? state.inventoryProblems : []
    List health = (state.healthFindings instanceof List) ? state.healthFindings : []
    List battery = (state.batteryFindings instanceof List) ? state.batteryFindings : []
    String html = "<div style='font-family:Arial,sans-serif;background:#17232e;color:#f2f5f7;padding:8px;border-radius:6px;'>"
    html += "<div style='text-align:center;font-size:16px;font-weight:bold;padding:4px 2px 8px;'>Health &amp; Battery Monitor</div>"
    html += "<div style='color:#ff9b9b;font-weight:bold;border-bottom:1px solid #52616d;padding:4px 0;'>📡 DEVICE HEALTH</div>"
    if (!inventory && !health) html += "<div style='padding:6px 2px;color:#8fe0a6;'>ALL CLEAR</div>"
    inventory.each { f -> html += findingHtml(f.name, f.reason ?: "Problem") }
    health.each { f -> html += findingHtml(f.name, f.status) }
    html += "<div style='color:#ffd27d;font-weight:bold;border-bottom:1px solid #52616d;padding:7px 0 4px;'>🔋 BATTERY STATUS</div>"
    if (!battery) html += "<div style='padding:6px 2px;color:#8fe0a6;'>ALL CLEAR</div>"
    battery.each { f -> html += findingHtml(f.name, f.status) }
    if (settings.showSourceTimestamps != false) {
        html += "<div style='border-top:1px solid #52616d;margin-top:7px;padding-top:5px;font-size:9px;color:#aebbc5;'>"
        html += "Inventory: ${esc(state.inventoryUpdated ?: '—')}<br>"
        html += "JD Health: ${esc(state.healthReportUpdated ?: '—')}<br>"
        html += "JD Battery: ${esc(state.batteryReportUpdated ?: '—')}"
        html += "</div>"
    }
    html += "</div>"
    sendEvent(name:"tileHtml", value:html, isStateChange:true)
    sendEvent(name:"tileStatus", value:"Updated", isStateChange:true)
}

private String findingHtml(String name, String status) {
    return "<div style='padding:4px 2px 4px 8px;border-bottom:1px solid #34434e;'><span style='font-size:12px;'>${esc(name)}</span><div style='font-size:10px;color:#ffbd8c;'>${esc(status)}</div></div>"
}

private String esc(def value) {
    String s = value == null ? "" : value.toString()
    return s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;").replace("'","&#39;")
}

private void logDebug(String msg) { if (settings.debugLogging == true) log.debug msg }
