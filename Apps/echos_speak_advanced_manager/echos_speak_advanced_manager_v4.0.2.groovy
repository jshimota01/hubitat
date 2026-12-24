/**
 * Echos Speak Advanced Manager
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
 *  Parent Application for managing Echos Speak integration with local Node.js / Docker bridge running on Synology NAS.
 *  Maintains the authoritative registry of physical Echo child devices for downstream policy managers.
 *
 *  Changelog:
 *  v4.0.2 - 2026/12/23 - Standardized INFO/WARN Event Prefixes:
 *                          - Uses the fixed "Echos Speak Advanced Manager:" prefix for INFO and WARN events, independent of version-bearing app labels.
 *                          - Preserves existing message text, logging preferences, and other log levels.
 *  v4.0.1 (2026-11-24) - Standardized App Preferences & Lifecycle Routines:
 *                          - Replaced the limited Info/Debug preferences with the complete App Master Template logging controls: Info, Error, Warning, Debug, and Trace.
 *                          - Added the standardized Show Version in App Label preference and made version badging user-configurable.
 *                          - Added settings snapshot detection so unchanged saves do not unnecessarily reinitialize the parent app.
 *                          - Added standardized app-version demarcation logging and consolidated app version state into state.appVersion.
 *                          - Added the standardized 30-minute automatic Debug Logging shutoff routine.
 *                          - Expanded centralized logging wrappers to support all five standardized logging levels.
 *                          - Preserved the existing child-app delegation API and ecosystem status presentation.
 *  v4.0.0 (2026-09-30) - Version update to 4.0.0.
 *  v3.9.2 (2026-09-30) - Display dynamic version suffix in Hubitat Apps list GUI label.
 *  v3.9.1 (2026-09-30) - Delegation Expansion:
 *                          - Added public refreshManagedDeviceFleet() proxy method delegating to Echos Speak Device Manager.
 *  v3.0.1 (2026-09-28) - Basic update to cleanup interface and Child feed
 *  v3.0.0 (2026-09-26) - Application Renaming & Driver Standardization.
 *
 *                  [KEEP] Prior change history is found in changelog_parent.txt if any
 **/

static String version() { return '4.0.2' }
def timeStamp() { return "2026/12/23 11:00 AM" }

definition(
    name: "Echos Speak Advanced Manager",
    namespace: "jshimota",
    author: "James Shimota",
    description: "Top-level application container for Echos Speak Advanced devices, bridge management, and environmental policy engines.",
    category: "Convenience",
    iconUrl: "",
    iconX2Url: "",
    iconX3Url: "",
    singleInstance: true,
    importUrl: "https://raw.githubusercontent.com/jshimota01/hubitat/main/Apps/echos_speak_advanced_manager/echos_speak_advanced_manager.groovy"
)

preferences {
    page(name: "mainPage")
}

def mainPage() {
    updateAppLabel()
    dynamicPage(name: "mainPage", title: "", install: true, uninstall: true) {
        String currentVersion = version()

        section() {
            paragraph "<div style='background-color:#1A252F; color:#FFFFFF; padding:12px; border-radius:6px; text-align:center; margin-bottom:10px;'>" +
                      "<h2 style='color:#FFFFFF; margin:0; font-size:22px; font-weight:600;'>Echos Speak Advanced Manager</h2>" +
                      "<span style='font-size:12px; opacity:0.8;'>Ecosystem Container Parent v${currentVersion} (${timeStamp()})</span></div>"
        }

        section("📱 <b>ECOSYSTEM APPLICATION BRANCHES</b>") {
            paragraph "<div style='color:#555; font-size:12px; margin-bottom:10px;'>" +
                      "Manage device discovery, Synology REST bridge connectivity, and environmental policy engines from this central container.</div>"

            app(name: "echosSpeakDeviceManagerApp", appName: "Echos Speak Device Manager", namespace: "jshimota", title: "<b>Configure Echos Speak Device Manager (Bridge & Devices)</b>", multiple: false)
            app(name: "echosSpeakEnvironmentApp", appName: "Echos Speak Environment Manager", namespace: "jshimota", title: "<b>Configure Echos Speak Environment Manager (Policies & Rules)</b>", multiple: true)
        }

        section("📊 <b>ECOSYSTEM STATUS & REGISTRY HEALTH</b>") {
            Map physReg = getManagedPhysicalEchoDevices()
            int childCount = physReg ? physReg.size() : 0

            paragraph "<div style='background-color:#F8F9FA; border-left:4px solid #2980B9; padding:10px; border-radius:4px; font-size:12px;'>" +
                      "<b>Authoritative Physical Echoes Registered:</b> <span style='color:#27AE60; font-weight:bold;'>${childCount} Device(s)</span><br/>" +
                      "<span style='color:#7F8C8D; font-size:11px;'>WHA audio groups are automatically excluded from the physical registry.</span>" +
                      "</div>"
        }

        section("⚙️ <b>APP PREFERENCES & LOGGING OPTIONS</b>", hideable: true, hidden: true) {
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

/* =========================================================================================
   STANDARDIZED APP VERSION, LABEL & SETTINGS ROUTINES
   ========================================================================================= */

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
    String expectedLabel = "Echos Speak Advanced Manager"
    if (showVersion) expectedLabel += " v${version()}"

    if (app.label != expectedLabel) {
        app.updateLabel(expectedLabel)
    }
}

// Settings Hash Snapshot Helper
private String captureSettingsSnapshot() {
    Map snapshot = [:]
    List<String> sortedKeys = settings.keySet()
        .collect { it.toString() }
        .findAll { k -> !(k == "label" || k.startsWith("btn")) }
        .sort()

    sortedKeys.each { k -> snapshot[k] = settings[k]?.toString() }
    String jsonString = groovy.json.JsonOutput.toJson(snapshot)
    return java.security.MessageDigest.getInstance("MD5").digest(jsonString.bytes).encodeHex().toString()
}

/* =========================================================================================
   PUBLIC DELEGATION PROXY API FOR CHILD APPLICATIONS
   ========================================================================================= */

private Object getDeviceManagerApp() {
    return getChildApps().find {
        it.name == "Echos Speak Device Manager" || it.typeName == "Echos Speak Device Manager" ||
        it.name == "Echos Speak Advanced" || it.typeName == "Echos Speak Advanced"
    }
}

public Map refreshManagedDeviceFleet() {
    def coreApp = getDeviceManagerApp()
    if (coreApp) {
        return coreApp.refreshManagedDeviceFleet() ?: [requested: 0, issued: 0, failed: 0]
    }
    logWarn "refreshManagedDeviceFleet(): 'Echos Speak Device Manager' child app instance not found!"
    return [requested: 0, issued: 0, failed: 0]
}

public Map getManagedPhysicalEchoDevices() {
    def coreApp = getDeviceManagerApp()
    if (coreApp) {
        return coreApp.getManagedPhysicalEchoDevices() ?: [:]
    }
    logWarn "getManagedPhysicalEchoDevices(): 'Echos Speak Device Manager' child app instance not found!"
    return [:]
}

public Map getManagedEchoDeviceInventory() {
    def coreApp = getDeviceManagerApp()
    if (coreApp) {
        return coreApp.getManagedEchoDeviceInventory() ?: [:]
    }
    logWarn "getManagedEchoDeviceInventory(): 'Echos Speak Device Manager' child app instance not found!"
    return [:]
}

public Object getManagedChildDevice(String dni) {
    if (!dni) return null
    def coreApp = getDeviceManagerApp()
    if (coreApp) {
        return coreApp.getChildDevice(dni)
    }
    logWarn "getManagedChildDevice(${dni}): 'Echos Speak Device Manager' child app instance not found!"
    return null
}

/* =========================================================================================
   HUBITAT APP LIFECYCLE ROUTINES
   ========================================================================================= */

void installed() {
    checkAndLogVersionDemarcation()
    logInfo "Installing Echos Speak Advanced Manager v${version()} (${timeStamp()})..."
    state.lastSettingsSnapshot = captureSettingsSnapshot()
    initialize(true)
}

void updated() {
    Boolean codeVersionChanged = (state.appVersion != version())
    checkAndLogVersionDemarcation()
    logInfo "Updating Echos Speak Advanced Manager..."

    String currentSnapshot = captureSettingsSnapshot()
    Boolean settingsChanged = (state.lastSettingsSnapshot == null || state.lastSettingsSnapshot != currentSnapshot)

    if (settingsChanged || codeVersionChanged) {
        logInfo "Settings or code version modification detected. Re-establishing app initialization..."
        state.lastSettingsSnapshot = currentSnapshot
        initialize(false)
    } else {
        logDebug "App saved without setting or version changes. Skipping re-initialization."
    }

    updateAppLabel()
}

void uninstalled() {
    logInfo "Uninstalling Echos Speak Advanced Manager..."
    unschedule()
}

/* =========================================================================================
   INITIALIZATION & AUTOMATIC DEBUG LOGGING CONTROL
   ========================================================================================= */

private void initialize(Boolean isInstall = false) {
    checkAndLogVersionDemarcation()
    updateAppLabel()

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

    logInfo "Echos Speak Advanced Manager initialized."
}

// Auto-Disable Debug Routine
void disableDebugLogging() {
    if (getSettingBool("logDebugEnable", false)) {
        logWarn "30 minutes have elapsed. Automatically disabling debug logging."
        app.updateSetting("logDebugEnable", [type: "bool", value: false])
    }
}

/* =========================================================================================
   CENTRALIZED LOGGING ENGINE
   ========================================================================================= */

private void logMessage(String level, String msg) {
    String lowerLevel = level?.toLowerCase() ?: "info"
    String appLabel = (lowerLevel in ["info", "warn"]) ? "Echos Speak Advanced Manager" : (app.label ?: app.name ?: "Echos Speak Advanced Manager")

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
