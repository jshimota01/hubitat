/**
 * Health & Battery Monitor - Tile (Custom)
 * Platform: Hubitat Elevation
 * Author: James Shimota
 *
 * Purpose:
 *   One consolidated dashboard presentation. The Device Inventory app is the
 *   authoritative health evaluator. JD Device Health Monitor supplements only
 *   devices for which the app has no usable evaluation. JD Battery Monitor
 *   supplies battery findings. JD apps remain unchanged.
 *
 * Changelog:
 *   v1.1.0  12/16/26  jshimota  Rebuilt as one consolidated health view. Full
 *                               inventory evaluations (healthy/problem/unresolved)
 *                               take precedence over JD health reports; JD health
 *                               fills only unresolved or absent app results. Battery
 *                               Fair/Poor/Dead findings are rendered as concise,
 *                               color-coded device rows. Removed source timestamp
 *                               display and separate JD source lists.
 *   v1.0.0  12/15/26  jshimota  Initial dedicated tile implementation.
 **/

static String version() { return '1.1.0' }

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
        command "setInventoryEvaluation", [[name:"Evaluation JSON*", type:"STRING", description:"Complete evaluated inventory JSON from Device Inventory app"]]
        command "refreshTile", []
    }
}

preferences {
    input name: "showBatteryStale", type: "bool", title: "Include stale battery-device findings", defaultValue: true
    input name: "showBatteryHighDrain", type: "bool", title: "Include high-drain battery findings", defaultValue: true
    input name: "debugLogging", type: "bool", title: "Enable debug logging", defaultValue: false
}

def installed() { initialize() }
def updated() { initialize() }

def initialize() {
    if (!(state.inventoryEvaluation instanceof List)) state.inventoryEvaluation = []
    if (!(state.jdHealthFindings instanceof List)) state.jdHealthFindings = []
    if (!(state.batteryFindings instanceof List)) state.batteryFindings = []
    if (!state.sourceTimes) state.sourceTimes = [:]
    renderTile()
}

/** JD apps continue to call the standard Hubitat Notification command. */
def deviceNotification(String message) {
    if (!message?.trim()) return
    String body = message.trim()
    if (body.contains("📡 Device Health Summary")) {
        List parsed = parseHealthReport(body)
        if (parsed == null) {
            logWarn "Ignored unrecognized JD health report; previous findings retained."
            return
        }
        state.jdHealthFindings = parsed
        state.sourceTimes.health = stampNow()
        logDebug "Accepted JD health report: ${parsed.size()} supplemental findings."
    } else if (body.contains("🔋 Battery Summary")) {
        List parsed = parseBatteryReport(body)
        if (parsed == null) {
            logWarn "Ignored unrecognized JD battery report; previous findings retained."
            return
        }
        state.batteryFindings = parsed
        state.sourceTimes.battery = stampNow()
        logDebug "Accepted JD battery report: ${parsed.size()} battery findings."
    } else {
        logDebug "Ignored notification with an unsupported report header."
        return
    }
    renderTile()
}

/** Receives the complete successful app evaluation, including healthy rows. */
def setInventoryEvaluation(String evaluationJson) {
    if (!evaluationJson?.trim()) {
        logWarn "Empty inventory evaluation ignored; last complete evaluation retained."
        return
    }
    try {
        def parsed = new groovy.json.JsonSlurper().parseText(evaluationJson)
        if (!(parsed instanceof List)) throw new IllegalArgumentException("Expected JSON array")
        List clean = parsed.findAll { it instanceof Map && (it.name ?: it.label) }.collect { row ->
            [id:(row.id ?: "").toString(), name:(row.name ?: row.label ?: "Unknown").toString(),
             driver:(row.driver ?: "").toString(), classification:(row.classification ?: "Unresolved").toString(),
             reason:(row.reason ?: "").toString(), status:(row.status ?: "").toString(),
             lastActivity:(row.lastActivity ?: "").toString(), battery:(row.battery ?: "").toString()]
        }
        state.inventoryEvaluation = clean
        state.sourceTimes.inventory = stampNow()
        sendEvent(name:"inventoryUpdated", value:state.sourceTimes.inventory, isStateChange:true)
        sendEvent(name:"tileStatus", value:"Complete inventory evaluation received", isStateChange:true)
        renderTile()
    } catch (Exception e) {
        logWarn "Invalid inventory evaluation ignored; previous evaluation retained: ${e.message}"
    }
}

def refreshTile() { renderTile() }

private List parseHealthReport(String body) {
    int headerAt = body.indexOf("📡 Device Health Summary")
    if (headerAt < 0) return null
    body = body.substring(headerAt)
    List findings = []
    String section = ""
    body.readLines().each { line ->
        String t = line.trim()
        def header = (t =~ /^[💀🔴🟠🟢]\s+(Offline|Poor|Fair|Good|Excellent):/)
        if (header.find()) {
            section = header.group(1)
        } else if (t.startsWith("• ") && section in ["Offline", "Poor", "Fair"]) {
            String detail = t.substring(2).trim()
            String name = detail.replaceFirst(/\s+\[[^\]]*\].*$/, "").replaceFirst(/,\s*(last seen|battery |driver reports offline|radio seen).*/, "").trim()
            findings << [name:name, status:section, detail:detail]
        }
    }
    return findings
}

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
        else if (t.startsWith("⚠️ High Drain")) section = (settings.showBatteryHighDrain != false ? "High Drain" : "Ignore")
        else if (t.startsWith("⚠️ Stale Devices:")) section = (settings.showBatteryStale != false ? "Stale" : "Ignore")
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
    List appRows = (state.inventoryEvaluation instanceof List) ? state.inventoryEvaluation : []
    List jdHealth = (state.jdHealthFindings instanceof List) ? state.jdHealthFindings : []
    List battery = (state.batteryFindings instanceof List) ? state.batteryFindings : []

    Map appByName = [:]
    appRows.each { row -> appByName[normalizeName(row.name)] = row }

    // App classifications are authoritative. JD can contribute only when the
    // app has no row or its row is Unresolved; Healthy explicitly suppresses JD.
    List healthDisplay = []
    appRows.each { row ->
        if (row.classification == "Problem") {
            String label = isExplicitOffline(row) ? "Not Connected" : (row.reason ?: "Device Health Problem")
            healthDisplay << [name:row.name, status:label, source:"app"]
        }
    }
    jdHealth.each { jd ->
        String key = normalizeName(jd.name)
        Map app = appByName[key]
        if (app == null || app.classification == "Unresolved") {
            if (!healthDisplay.any { normalizeName(it.name) == key }) {
                String label = jd.status == "Offline" ? "Not Connected" : jd.status
                healthDisplay << [name:jd.name, status:label, source:"jd"]
            }
        }
    }

    healthDisplay = healthDisplay.sort { a, b -> a.name.compareToIgnoreCase(b.name) }
    List batteryDisplay = consolidateBattery(battery)

    String html = "<div style='font-family:Arial,sans-serif;background:#17232e;color:#f2f5f7;padding:8px;border-radius:6px;'>"
    html += "<div style='text-align:center;font-size:16px;font-weight:bold;padding:4px 2px 8px;'>Health &amp; Battery Monitor</div>"
    html += "<div style='color:#ff9b9b;font-weight:bold;border-bottom:1px solid #52616d;padding:4px 0;'>📡 DEVICE HEALTH</div>"
    if (!healthDisplay) html += "<div style='padding:6px 2px;color:#8fe0a6;'>ALL CLEAR</div>"
    healthDisplay.each { f ->
        String color = f.status == "Not Connected" ? "#ff7777" : (f.status == "Poor" ? "#ff8d8d" : "#ffbd8c")
        html += findingHtml(f.name, f.status, color)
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

private List consolidateBattery(List findings) {
    Map byName = [:]
    Map rank = [Dead:5, Poor:4, Fair:3, "High Drain":2, Stale:1]
    findings.each { f ->
        String key = normalizeName(f.name)
        if (!key) return
        Map prior = byName[key]
        if (prior == null || (rank[f.status] ?: 0) > (rank[prior.status] ?: 0)) {
            byName[key] = [name:f.name, status:f.status, level:f.level]
        } else if (prior.level == null && f.level != null) {
            prior.level = f.level
        }
    }
    return byName.values().toList().sort { a, b -> a.name.compareToIgnoreCase(b.name) }
}

private boolean isExplicitOffline(Map row) {
    String raw = (row.status ?: "").toString().toLowerCase()
    String reason = (row.reason ?: "").toString().toLowerCase()
    return raw.contains("offline") || raw.contains("disconnected") || raw.contains("unreachable") ||
           reason.contains("reports offline") || reason.contains("offline/unhealthy") || reason.contains("disconnected")
}

private String normalizeName(Object value) {
    return (value == null ? "" : value.toString()).toLowerCase().replaceAll(/[^a-z0-9]+/, " ").trim().replaceAll(/\s+/, " ")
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
private void logDebug(String msg) { if (settings.debugLogging == true) log.debug msg }
private void logWarn(String msg) { log.warn msg }
