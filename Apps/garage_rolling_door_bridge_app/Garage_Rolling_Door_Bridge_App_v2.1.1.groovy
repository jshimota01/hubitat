/**
 * Garage Rolling Door Bridge App
 * Platform: Hubitat Elevation
 * Notes: Bridge app connecting the Garage Rolling Door Controller to its motor trigger relay and open/closed position contact sensors
 * Category: Convenience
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
 *  Bridges the Garage Rolling Door Controller to its physical motor trigger relay and open/closed position contact sensors.
 *
 *  Instructions:
 *  1. Select the Garage Rolling Door Controller virtual device.
 *  2. Select the Garage Rolling Door Motor Trigger Relay.
 *  3. Select the Garage Rolling Door Closed Contact and Garage Rolling Door Open Contact sensors.
 *  
 *  Changelog:
 *  v2.1.1    12/27/26    jshimota    Finalized app identity as Garage Rolling Door Bridge App and aligned all active UI, help, and log terminology with the Garage Rolling Door component names.
 *  v2.1.0    12/27/26    jshimota    Renamed the bridge app and clarified controller, motor trigger relay, and position sensor terminology throughout the UI and logs.
 *  v2.0.1    12/26/26    jshimota    Removed version/status suffix from log prefixes while retaining versioned app label
 *  v2.0.0	  10/08/26    jshimota	  Renamed app
 *  v1.7.0    08/30/26    jshimota    Applied App Master Template v1.2.0 (styled banner, badging, collapsible prefs, settings hash + code version re-init)
 *  v1.6.1    08/29/26    jshimota    Updated contact sensor GUI labels to display explanatory position context
 *  v1.6.0    08/28/26    jshimota    Reverted app codebase to stable v1.4.0 baseline versioning
 *  v1.5.4    08/28/26    jshimota    Updated main page table to display exact child device name and explicit LOCKED/UNLOCKED status
 *  v1.5.3    08/28/26    jshimota    Aligned version references with Driver v1.5.4
 *  v1.5.2    08/28/26    jshimota    Fixed IllegalArgumentException on getChildDevice call inside app UI mainPage table
 *  v1.5.1    08/28/26    jshimota    Aligned version references with Driver v1.5.1
 *  v1.5.0    08/28/26    jshimota    Added dedicated Child Shadow Lock row in main status table displaying live sync status
 *  v1.4.2    08/28/26    jshimota    Added dedicated Bridge App Version row to main GUI status table under Driver Version
 *  v1.4.1    08/28/26    jshimota    Updated app live status table with Alexa Confirmation state attribute row
 *  v1.4.0    08/28/26    jshimota    Converted version marker to a single-shot trace demarcation logged strictly when version changes
 *  v1.3.9    08/28/26    jshimota    Added version and timestamp signature logInfo markers on lifecycle methods (installed/updated/initialize)
 *  v1.3.8    08/28/26    jshimota    Offloaded tile generation to driver to eliminate event-bus state race conditions
 *  v1.3.7    08/28/26    jshimota    Updated tile title to 'Garage Door Status', stacked sensor badges above buttonized color values
 *  v1.3.6    08/28/26    jshimota    Added manual 'Reset / Repair State' button with active relay safety guard and explicit logging
 *  v1.3.5    08/28/26    jshimota    Added comprehensive trace/debug logging across event subscriptions and relay pulse execution
 *  v1.3.4    08/28/26    jshimota    Reinstated garageControlHandler alias to catch orphaned subscriptions and fix MissingMethodException
 *  v1.3.3    08/28/26    jshimota    Replaced getSettings() call with native currentValue() attribute reads to resolve illegal method exceptions
 *  v1.3.2    08/28/26    jshimota    Subscribed strictly to relayTrigger to pulse physical motor switch, eliminating sensor feedback bouncing loops
 *  v1.3.1    08/28/26    jshimota    Added subscription to controller driverVersion updates to force instant HTML tile re-renders on driver save
 *  v1.3.0    08/28/26    jshimota    Cleaned up redundant HTML tags in notificationTile, standardized border-radius to 4px, and strictly applied EM font preference units
 *  v1.2.9    08/28/26    jshimota    Integrated driver typography preferences (font sizes, bold options) into HTML tile generator
 *  v1.2.8    08/28/26    jshimota    Made notificationTile responsive with flex layout, title truncation, and zero overflow for 1x1 dashboard tiles
 *  v1.2.7    08/28/26    jshimota    Added tileFormat preference toggle allowing choice between Plain Text and Colorized HTML for notificationTile
 *  v1.2.6    08/28/26    jshimota    Enhanced notificationTile HTML styling with full CSS color badges for sensors, states, and event reasons
 *  v1.2.5    08/28/26    jshimota    Added automated dashboard notificationTile generation pushed directly to controller device
 *  v1.2.4    08/28/26    jshimota    Added colorized live state badge header and dynamic app label formatting
 *  v1.2.3    08/28/26    jshimota    Added HTML status table displaying live states/attributes and integrated app.label for dynamic naming
 *  v1.2.2    08/28/26    jshimota    Added live status summary block pulling driverVersion, door state, and contact attributes from controller device
 *  v1.2.1    08/28/26    jshimota    Removed redundant switch-off and reversal timers; relied on Sonoff driver native pulseOn auto-off
 *  v1.2.0    08/28/26    jshimota    Refactored app to pipe contact sensor events into Virtual Driver commands; applied master template layout
 *  v1.1.1    06/21/26    jshimota    Fixed timeout sensor logic typo, corrected info logging behaviors
 *  v1.1.0    06/21/26    jshimota    Gemini recommendations update
 *  v1.0.0    01/01/20    muxa        Original Source Release
 **/
// [KEEP-EXACT] See possible changelog.txt for past changelog history.

static String version() { return '2.1.1' }
def timeStamp() { return "2026/12/27" }

definition(
    name: "Garage Rolling Door Bridge App",
    namespace: "jshimota",
    author: "James Shimota",
    description: "Bridge the Garage Rolling Door Controller to its motor trigger relay and open/closed position contact sensors",
    category: "Convenience",
    iconUrl: "",
    iconX2Url: "",
    iconX3Url: "",
    importUrl: "https://raw.githubusercontent.com/jshimota01/hubitat/main/Apps/garage_door_controller/garage_door_controller.groovy"
)

preferences {
    page(name: "mainPage")
}

def mainPage() {
    dynamicPage(name: "mainPage", title: "", install: true, uninstall: true) {
        String currentVersion = version()

        /* Styled App Header Banner */
        section() {
            paragraph "<div style='background-color:#1A252F; color:#FFFFFF; padding:12px; border-radius:6px; text-align:center; margin-bottom:10px;'>" +
                      "<h2 style='color:#FFFFFF; margin:0; font-size:20px; font-weight:600;'>Garage Rolling Door Bridge App</h2>" +
                      "<span style='font-size:12px; opacity:0.8;'>Version ${currentVersion} (${timeStamp()})</span></div>"
        }

        String doorState = garageControl ? (garageControl.currentValue("door")?.toUpperCase() ?: "UNKNOWN") : "NOT CONFIGURED"
        
        // Color mapping for state badge
        String badgeBgColor = "#757575"
        switch(doorState) {
            case "CLOSED":  badgeBgColor = "#2e7d32"; break // Dark Green
            case "OPEN":    badgeBgColor = "#c62828"; break // Dark Red
            case "OPENING": 
            case "CLOSING": badgeBgColor = "#ef6c00"; break // Amber / Gold
            case "UNKNOWN": badgeBgColor = "#6a1b9a"; break // Purple (Stuck/Stalled)
        }

        section("<b>Live Controller Overview</b>") {
            if (garageControl) {
                String rawClosedSensor = garageControl.currentValue("closedContact") ?: (closedContact ? closedContact.currentValue("contact") : "Not Configured")
                String rawOpenSensor = garageControl.currentValue("openContact") ?: (openContact ? openContact.currentValue("contact") : "Not Configured")
                
                String closedSensorState = formatClosedContactState(rawClosedSensor)
                String openSensorState = formatOpenContactState(rawOpenSensor)
                
                String relayState = garageSwitch ? garageSwitch.currentValue("switch") : "Not Configured"
                String driverVer = garageControl.currentValue("driverVersion") ?: "v1.7.0"

                paragraph """
                <table style='width:100%; border-collapse: collapse; border: 1px solid #ddd; font-family: sans-serif; font-size: 13px;'>
                    <tr style='background-color: #f2f2f2; text-align: left;'>
                        <th style='padding: 8px; border: 1px solid #ddd;'>Component / Attribute</th>
                        <th style='padding: 8px; border: 1px solid #ddd;'>Device Name</th>
                        <th style='padding: 8px; border: 1px solid #ddd;'>Current Value</th>
                    </tr>
                    <tr>
                        <td style='padding: 8px; border: 1px solid #ddd;'><b>Garage Rolling Door Controller State</b></td>
                        <td style='padding: 8px; border: 1px solid #ddd;'>${garageControl.displayName}</td>
                        <td style='padding: 8px; border: 1px solid #ddd; color: ${badgeBgColor}; font-weight: bold;'>${doorState}</td>
                    </tr>
                    <tr>
                        <td style='padding: 8px; border: 1px solid #ddd;'><b>Closed Position Contact</b></td>
                        <td style='padding: 8px; border: 1px solid #ddd;'>${closedContact ? closedContact.displayName : 'None'}</td>
                        <td style='padding: 8px; border: 1px solid #ddd;'>${closedSensorState}</td>
                    </tr>
                    <tr>
                        <td style='padding: 8px; border: 1px solid #ddd;'><b>Open Position Contact</b></td>
                        <td style='padding: 8px; border: 1px solid #ddd;'>${openContact ? openContact.displayName : 'None'}</td>
                        <td style='padding: 8px; border: 1px solid #ddd;'>${openSensorState}</td>
                    </tr>
                    <tr>
                        <td style='padding: 8px; border: 1px solid #ddd;'><b>Motor Trigger Relay</b></td>
                        <td style='padding: 8px; border: 1px solid #ddd;'>${garageSwitch ? garageSwitch.displayName : 'None'}</td>
                        <td style='padding: 8px; border: 1px solid #ddd;'>${relayState}</td>
                    </tr>
                    <tr style='background-color: #fafafa;'>
                        <td style='padding: 6px 8px; border: 1px solid #ddd; font-size: 11px; color: #666;' colspan='2'>Virtual Controller Driver Version</td>
                        <td style='padding: 6px 8px; border: 1px solid #ddd; font-size: 11px; color: #666;'>${driverVer}</td>
                    </tr>
                </table>
                """
            } else {
                paragraph "<div style='background-color:#FADBD8; border-left:4px solid #CB4335; padding:10px; border-radius:4px; font-size:12px;'>" +
                          "⚠️ <b>Garage Rolling Door Controller Not Assigned:</b> Please select your Garage Rolling Door Controller device in the Controls section below.</div>"
            }
        }

        // State Recovery / Repair Utilities
        section("<b>State Maintenance & Manual Recovery</b>") {
            paragraph "If the garage door state becomes out of sync due to mid-travel stopping or network dropouts, click below to evaluate the contact sensors and repair the driver state."
            input name: "btnResetState", type: "button", title: "Reset / Repair State", submitOnChange: true
            
            if (state.lastRecoveryMsg) {
                paragraph "<div style='color: #1565c0; font-weight: bold; padding: 4px; background: #e3f2fd; border-radius: 4px;'>${state.lastRecoveryMsg}</div>"
            }
        }

        section("<b>Controls</b>") {
            input name: "garageControl", type: "capability.garageDoorControl", title: "Garage Rolling Door Controller", description: "Select Garage Rolling Door Controller device", required: true, submitOnChange: true
            input name: "garageSwitch", type: "capability.switch", title: "Garage Rolling Door Motor Trigger Relay", description: "Physical relay that triggers the Garage Rolling Door motor", required: true, submitOnChange: true
        }
        
        section("<b>Contacts</b>") {
            input name: "closedContact", type: "capability.contactSensor", title: "Garage Rolling Door Closed Contact", required: false, submitOnChange: true
            input name: "openContact", type: "capability.contactSensor", title: "Garage Rolling Door Open Contact", required: false, submitOnChange: true
        }
        
        /* Collapsible App Preferences & Logging Options */
        section("<b>App Preferences & Logging Options</b>", hideable: true, hidden: true) {
            input name: "showVersionInLabel", type: "bool", title: "Show Version in App Label?", defaultValue: true
            input name: "showStatusInLabel", type: "bool", title: "Show Active Door Status in App Label?", defaultValue: true

            paragraph "<hr style='border:0; border-top:1px solid #E0E0E0; margin:8px 0;'/>"

            input name: "logInfoEnable", type: "bool", title: "Logging - Enable Info Logging", defaultValue: true, required: true
            input name: "logErrorEnable", type: "bool", title: "Logging - Enable Error Logging", defaultValue: true, required: true
            input name: "logWarnEnable", type: "bool", title: "Logging - Enable Warning Logging", defaultValue: true, required: true
            input name: "logDebugEnable", type: "bool", title: "Logging - Enable Debug Logging", defaultValue: false, required: true
            input name: "logTraceEnable", type: "bool", title: "Logging - Enable Trace Logging", defaultValue: false, required: true
        }
    }
}

// Helpers for Explanatory Contact Sensor GUI Display Labels
private String formatClosedContactState(String rawVal) {
    switch (rawVal?.toLowerCase()) {
        case "closed": return "closed (means door is fully down)"
        case "open":   return "open (means door is not down)"
        default:       return rawVal
    }
}

private String formatOpenContactState(String rawVal) {
    switch (rawVal?.toLowerCase()) {
        case "open":   return "open (means door is not up)"
        case "closed": return "closed (means door is fully up)"
        default:       return rawVal
    }
}

// Single-Shot Version Demarcation Trace Logging Helper
private void checkAndLogVersionDemarcation() {
    String currentVer = version()
    if (state.lastLoggedVersion != currentVer) {
        logTrace "=================== APP VERSION UPDATE: v${currentVer} (${timeStamp()}) ==================="
        state.lastLoggedVersion = currentVer
    }
}

// Dynamic App Label Badging Helper
private void updateAppLabel() {
    Boolean showVersion = getSettingBool("showVersionInLabel", true)
    Boolean showStatus  = getSettingBool("showStatusInLabel", true)

    String baseLabel = "Garage Rolling Door Bridge App"
    if (showVersion) baseLabel += " v${version()}"

    if (showStatus) {
        String doorState = garageControl ? (garageControl.currentValue("door")?.toUpperCase() ?: "UNKNOWN") : "NOT CONFIGURED"
        baseLabel += " - [${doorState}]"
    }

    if (app.label != baseLabel) {
        app.updateLabel(baseLabel)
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

// Hubitat UI Button Click Handler
def appButtonHandler(btn) {
    if (btn == "btnResetState") {
        repairAndResetState()
    }
}

// State Repair Engine
private void repairAndResetState() {
    logInfo "Manual 'Reset / Repair State' requested..."

    String relayState = garageSwitch ? garageSwitch.currentValue("switch") : "off"
    if (relayState == "on") {
        String warnMsg = "State repair aborted! Physical Garage Rolling Door Motor Trigger Relay '${garageSwitch?.displayName}' is currently ACTIVE (ON). Wait for relay to turn off."
        logWarn warnMsg
        state.lastRecoveryMsg = warnMsg
        return
    }

    if (!garageControl) {
        logWarn "State repair aborted! Garage Rolling Door Controller is not assigned."
        return
    }

    String closedState = closedContact ? closedContact.currentValue("contact") : "open"
    String openState = openContact ? openContact.currentValue("contact") : "open"

    logInfo "Evaluating physical contacts for repair -> ClosedContact: '${closedState}', OpenContact: '${openState}'"

    if (garageControl.hasCommand("updateContactStatus")) {
        garageControl.updateContactStatus(closedState, openState)
    }

    String recoveryLog = "State reset/repaired manually (Relay: ${relayState.toUpperCase()} | ClosedSensor: ${closedState.toUpperCase()} | OpenSensor: ${openState.toUpperCase()})"
    logInfo recoveryLog
    state.lastRecoveryMsg = recoveryLog
    updateAppLabel()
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
    Boolean codeVersionChanged = (state.lastInitializedVersion != version())

    if (settingsChanged || codeVersionChanged) {
        logInfo "Settings or code version modification detected. Re-establishing subscriptions and sync..."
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
    logInfo "Uninstalling Garage Rolling Door Bridge App..."
    unsubscribe()
    unschedule()
}

private void initialize(Boolean isInstall = false) {
    state.lastInitializedVersion = version()
    setupSubscriptions()
    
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
    
    syncContactStates()
    updateAppLabel()
}

def setupSubscriptions() {
    logDebug "Subscribing to Garage Rolling Door Controller and position contact events..."
    if (garageControl) {
        subscribe(garageControl, "relayTrigger", relayTriggerHandler)
        subscribe(garageControl, "door", doorStateHandler)
    }
    if (closedContact) subscribe(closedContact, "contact", garageClosedContactHandler)    
    if (openContact) subscribe(openContact, "contact", garageOpenContactHandler)
}

def doorStateHandler(evt) {
    logDebug "Garage Rolling Door Controller state changed to: ${evt.value}"
    updateAppLabel()
}

// Explicit Relay Trigger Handler
def relayTriggerHandler(evt) {
    logDebug "relayTrigger event received: ${evt.value}"
    if (evt.value == "pulse") {
        if (garageSwitch) {
            logInfo "Explicit command received from Virtual Controller. Pulsing physical relay '${garageSwitch.displayName}'..."
            garageSwitch.on()
        } else {
            logError "relayTrigger received, but physical garage switch is not configured!"
        }
    }
}

// Initial State Sync Helper
private void syncContactStates() {
    if (!garageControl) return
    String closedState = closedContact ? closedContact.currentValue("contact") : "open"
    String openState = openContact ? openContact.currentValue("contact") : "open"
    
    logDebug "Syncing initial contact states -> ClosedContact: ${closedState}, OpenContact: ${openState}"
    if (garageControl.hasCommand("updateContactStatus")) {
        garageControl.updateContactStatus(closedState, openState)
    }
}

// Physical Open Contact Sensor Handler
def garageOpenContactHandler(evt) {    
    logInfo "Garage Rolling Door Open Contact sensor '${evt.device.displayName}' changed to '${evt.value}'"
    if (garageControl && garageControl.hasCommand("setOpenContact")) {
        logDebug "Forwarding setOpenContact(${evt.value}) to Garage Rolling Door Controller..."
        garageControl.setOpenContact(evt.value)
    }
}

// Physical Closed Contact Sensor Handler
def garageClosedContactHandler(evt) {    
    logInfo "Garage Rolling Door Closed Contact sensor '${evt.device.displayName}' changed to '${evt.value}'"
    if (garageControl && garageControl.hasCommand("setClosedContact")) {
        logDebug "Forwarding setClosedContact(${evt.value}) to Garage Rolling Door Controller..."
        garageControl.setClosedContact(evt.value)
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
    // Keep event/log prefixes stable; app.label intentionally includes version and door status.
    String logLabel = "Garage Rolling Door Bridge App"

    String settingKey = "log${lowerLevel.capitalize()}Enable"
    Boolean defaultEnabled = (lowerLevel in ["info", "warn", "error"])

    if (getSettingBool(settingKey, defaultEnabled)) {
        log."${lowerLevel}" "${logLabel}: ${msg}"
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