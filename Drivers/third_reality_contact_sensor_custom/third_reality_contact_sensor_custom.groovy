/**
 * Third Reality Contact Sensor (Custom)
 * Device Driver for Hubitat Elevation
 *
 * Purpose:
 * Custom driver for Third Reality 3RDS17BZ contact sensor featuring state inversion, dynamic reporting 
 * interval sync, battery percentage parsing, and IAS Zone status parsing.
 *
 * Notes:
 * Passive Health Monitoring Implementation
 * - As a battery-operated Sleepy End Device (SED), active ping polling is omitted 
 *   to preserve battery life and avoid false offline timeouts.
 * - Device health is determined passively from validated incoming Zigbee
 *   communication, including contact messages and valid battery responses.
 * - Battery-report occurrence is tracked separately from requested read responses.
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
 * Changelog:
  * v1.6.8    12/21/26    jshimota    Applied sleepy-device passive health template; separated genuine battery reports from read responses; removed unsupported user control of reporting interval; hardened message validation.\n * v1.6.7    12/19/26    jshimota    Standardized event descriptions and state-change logging to prevent duplicate device labels; retained current-value deduplication and passive health reporting.
 * v1.6.6    09/14/26    jshimota    Enforced lastActivity refresh in parse() on all incoming Zigbee messages (isStateChange: false).
 * v1.6.5    09/12/26    jshimota    Added contactInverted boolean attribute to explicitly report state inversion status for Rule Machine and Dashboard tiles.
 * v1.6.4    09/12/26    jshimota    Merged invertContact preference option from reversible test fork into core production driver and fixed resetDriver to invoke clearAllAttributes.
 * v1.6.3    08/31/26    jshimota    Updated parseBattery to quietly update lastBatteryReport via sendEvent, eliminating redundant info log spam.
 * v1.6.2    08/31/26    jshimota    Removed Actuator capability, renamed preference to Battery Reporting Interval, added diagnostic logWarn for raw battery values > 200, corrected v1.3.7 changelog typo, and preserved device attributes on reset.
 * v1.6.1    08/31/26    jshimota    Stripped active ping/pong health check routines in favor of passive Sleepy End Device (SED) heartbeat monitoring.
 * v1.6.0    08/31/26    jshimota    Applied Template v1.0.10: Consolidated version state tracking and header Notes block.
 * v1.5.4    08/29/26    jshimota    Added setupSchedule call to updated() so preference changes immediately update schedule.
 * v1.5.3    08/29/26    jshimota    Removed redundant firmware attribute to clean up device UI.
 * v1.5.2    08/29/26    jshimota    Applied native zigbee.updateFirmware routine from Power Plug driver.
 * v1.5.1    08/29/26    jshimota    Corrected metadata capability string from FirmwareUpdate to Firmware.
 * v1.5.0    08/29/26    jshimota    Replaced getFirmware with FirmwareUpdate capability and updateFirmware routine.
 * v1.4.2    08/29/26    jshimota    Removed blank lines between header comment blocks.
 * v1.4.1    08/29/26    jshimota    Forced isStateChange on driverVersion events to guarantee GUI updates.
 * v1.4.0    08/29/26    jshimota    Applied template v1.0.1 fixes (safe preference casting, non-overwriting debug schedule, state cleanup).
 * v1.3.9    08/29/26    jshimota    Applied master template structure, standardized header block, and normalized lifecycle logging.
 * v1.3.8    08/29/26    jshimota    Synced configureReporting with checkInInterval preference and added getFirmware.
 * v1.3.7    08/28/26    jshimota    Standardized changelog format to tabbed MM/DD/YY columns without parentheses.
 * v1.3.6    08/28/26    jshimota    Applied master template v1.0.0 (def timeStamp(), return command signature updates, getTimestamp NPE safeguard).
 * v1.3.5    08/28/26    jshimota    Added lastBatteryReport timestamp attribute with NPE safeguards.
 * v1.3.4    08/28/26    jshimota    Aligned header comment formatting, metadata structure, and changelog layout with MS01 driver.
 * v1.3.3    08/28/26    jshimota    Refactored parse() to use sendIfChanged for state deduplication.
 * v1.3.2    08/28/26    jshimota    Added explicit debug logging inside battery parsing functions.
 * v1.3.1    08/27/26    jshimota    Updated default check-in interval to 12 hours and verified Hubitat 2.4 compatibility.
 * v1.3.0    08/27/26    jshimota    Improved log prefix formatting with device display name.
 * v1.2.0    08/27/26    jshimota    Added customizable activity check-in intervals (1, 3, 6, 12, 24 hours).
 * v1.1.0    08/27/26    jshimota    Added version tracking attribute and forced state updates.
 * v1.0.0    08/27/26    jshimota    Initial release for Third Reality 3RDS17BZ contact sensor.
 **/
// [KEEP-EXACT] See possible changelog.txt for past changelog history.

static String version() { return '1.6.8' }
def timeStamp() { return "2026/12/21 12:00 PM" }

import groovy.transform.Field
import hubitat.zigbee.zcl.DataType

metadata {
    definition (
        name: "Third Reality Contact Sensor (Custom)", 
        namespace: "jshimota", 
        author: "James Shimota", 
        importUrl: "https://raw.githubusercontent.com/jshimota01/hubitat/main/Drivers/third_reality_contact_sensor/third_reality_contact_sensor.groovy"
    ) {
        capability "Battery"
        capability "Configuration"
        capability "ContactSensor"
        capability "Refresh"
        capability "Sensor"

        // Attributes
        attribute "contactInverted", "enum", ["true", "false"]
        attribute "healthStatus", "enum", ["unknown", "offline", "online"]
        attribute "lastBatteryReport", "string"

        // Custom Commands
        command "resetDriver"
        command "updateFirmware"

        // Fingerprint for Third Reality 3RDS17BZ
        fingerprint profileId: "0104", inClusters: "0000,0001,0500,0003", outClusters: "0019", manufacturer: "3Reality", model: "3RDS17BZ", deviceJoinName: "Third Reality Contact Sensor (Custom)"
    }

    preferences {
        // Battery reporting configuration is intentionally fixed internally.
        // The sleepy sensor's firmware controls actual reporting behavior; a
        // user preference would imply control the driver cannot guarantee.

        input name: "invertContact", type: "bool", title: "<b>Invert Contact Sensor State</b>", 
            description: "<i>Reverses logical reporting state of physical contact events.<br>" +
                         "• <b>Off (Default):</b> Physical magnet separation reports <b>Open</b>; physical magnet alignment reports <b>Closed</b>.<br>" +
                         "• <b>On (Inverted):</b> Physical magnet separation reports <b>Closed</b>; physical magnet alignment reports <b>Open</b>.<br>" +
                         "<span style='color: red; font-weight: bold;'>WARNING: Enabling state inversion will flip logic across all Rule Machine rules, dashboards, security monitors (e.g., HSM), and linked automation routines evaluating this contact sensor!</span></i>", 
            defaultValue: false, required: true

        // Independent Logging Switches
        input name: "logInfoEnable", type: "bool", title: "Logging - Enable Info Logging", description: "Enable to output normal activity to log<br>Default: <b>On</b>", defaultValue: true, required: true, width: 6
        input name: "logErrorEnable", type: "bool", title: "Logging - Enable Error Logging", description: "Enable to output error activity to log<br>Default: <b>On</b>", defaultValue: true, required: true, width: 6
        input name: "logWarnEnable", type: "bool", title: "Logging - Enable Warning Logging", description: "Enable to output warning activity to log<br>Default: <b>On</b>", defaultValue: true, required: true, width: 6
        input name: "logDebugEnable", type: "bool", title: "Logging - Enable Debug Logging", description: "Enable to output debugging activity to log<br>Default: <b>Off</b><br>(Is turned on for 30 minutes after Initialized or first installed)", defaultValue: false, required: true, width: 6
        input name: "logTraceEnable", type: "bool", title: "Logging - Enable Trace Logging", description: "Enable to output tracing activity to log<br>Default: <b>Off</b>", defaultValue: false, required: true, width: 6
    }
}

// Single-Shot Version Demarcation Trace Logging Helper Routine
private void checkAndLogVersionDemarcation() {
    String currentVer = version()
    if (state.driverVersion != currentVer) {
        logTrace "=================== DRIVER VERSION UPDATE: v${currentVer} (${timeStamp()}) ==================="
        state.driverVersion = currentVer
    }
}

// NPE-Safe Timestamp Helper Routine
private String getTimestamp() {
    TimeZone tz = location?.timeZone ?: TimeZone.getDefault()
    return new Date().format("yyyy-MM-dd HH:mm:ss", tz)
}

/* =========================================================================================
   HUBITAT LIFECYCLE ROUTINES
   ========================================================================================= */

void installed() {
    checkAndLogVersionDemarcation()
    logInfo "Installing driver v${version()} (${timeStamp()})..."
    
    sendEvent(name: "healthStatus", value: "unknown")
    sendEvent(name: "contact", value: "closed")

    initialize(true)
}

void updated() {
    checkAndLogVersionDemarcation()
    logInfo "Preferences updated"
    
    initialize(false)
    runIn(1, "configure")
}

List<String> configure() {
    checkAndLogVersionDemarcation()
    logInfo "Configuring device..."
    initialize(false)

    // Best-effort request only; device firmware controls actual report timing.
    final Integer maxIntervalSec = 43200 // 12 hours

    List<String> cmds = []
    cmds += zigbee.configureReporting(0x0001, 0x0021, DataType.UINT8, 30, maxIntervalSec, 0x01) // Best-effort battery percentage reporting
    cmds += zigbee.readAttribute(0x0001, 0x0021)
    cmds += zigbee.enrollResponse()

    logDebug "configure() payload -> ${cmds}"
    return cmds
}

private void initialize(Boolean isInstall = false) {
    checkAndLogVersionDemarcation()
    unschedule("disableDebugLogging")

    // Initialize passive sleepy-device health state without overwriting an
    // existing communication timestamp or randomized watchdog offset.
    initializeSleepyDeviceHealth(isInstall)

    Boolean isInverted = getSettingBool("invertContact", false)
    updateAttribute("contactInverted", isInverted ? "true" : "false")

    if (isInstall) {
        device.updateSetting("logDebugEnable", [type: "bool", value: true])
        logInfo "Debug logging enabled for 30 minutes."
        runIn(1800, "disableDebugLogging")
    } else if (getSettingBool("logDebugEnable", false)) {
        logInfo "Debug logging active. Automatic turn-off scheduled."
        runIn(1800, "disableDebugLogging", [overwrite: false])
    } else {
        unschedule("disableDebugLogging")
    }
}

/* =========================================================================================
   COMMAND IMPLEMENTATIONS
   ========================================================================================= */

List<String> refresh() {
    logDebug "Executing refresh()..."
    List<String> cmds = []
    cmds += zigbee.readAttribute(0x0001, 0x0021)
    return cmds
}

List<String> updateFirmware() {
    logInfo "Checking for firmware updates..."
    return zigbee.updateFirmware()
}

/* =========================================================================================
   ZIGBEE MESSAGE PARSING (PASSIVE HEALTH UPDATES)
   ========================================================================================= */

void parse(String description) {
    logDebug "Raw description -> ${description}"
    if (!description) {
        logWarn "Ignoring empty Zigbee description."
        return
    }

    if (description.startsWith("zone status")) {
        parseIasZoneStatus(description)
    } else if (description.startsWith("read attr -")) {
        Map descMap = zigbee.parseDescriptionAsMap(description)
        logDebug "Parsed description map -> ${descMap}"
        if (descMap?.clusterInt == 0x0001 && descMap?.attrInt == 0x0021) {
            Integer commandId = getZclCommandId(descMap)
            logDebug "Battery percentage message command -> ${commandId == null ? 'unknown' : String.format('0x%02x', commandId)}"
            if (commandId == 0x0A || commandId == 0x01) {
                if (parseBattery(descMap.value, commandId == 0x0A)) markDeviceCommunication()
            } else {
                logWarn "Ignoring battery attribute message with unrecognized ZCL command ID."
            }
        } else {
            logTrace "Ignoring unsupported read-attribute payload."
        }
    } else if (description.startsWith("enroll request")) {
        logDebug "Handling IAS zone enrollment request"
        sendHubCommand(new hubitat.device.HubMultiAction(zigbee.enrollResponse(), hubitat.device.Protocol.ZIGBEE))
        markDeviceCommunication()
    } else {
        logTrace "Ignoring unsupported Zigbee message."
    }
}

private void parseIasZoneStatus(String description) {
    logDebug "parseIasZoneStatus(): Processing IAS status string -> ${description}"
    def zoneStatus = zigbee.parseZoneStatus(description)
    Boolean isAlarm = zoneStatus?.alarm1
    if (isAlarm == null) {
        logWarn "Unable to decode IAS Zone status; message was not counted as valid communication."
        return
    }

    Boolean invert = getSettingBool("invertContact", false)
    String contactState = invert ? (isAlarm ? "closed" : "open") : (isAlarm ? "open" : "closed")
    updateAttribute("contactInverted", invert ? "true" : "false")
    updateAttribute("contact", contactState, null, "physical")
    markDeviceCommunication()
}

private Integer getZclCommandId(Map descMap) {
    if (descMap?.commandInt != null) {
        try {
            return descMap.commandInt as Integer
        } catch (Exception ignored) {
            // Try the textual command representation below.
        }
    }
    String command = descMap?.command?.toString()?.trim()?.toLowerCase()
    if (!command) return null
    command = command.replace("0x", "")
    try {
        return Integer.parseInt(command, 16)
    } catch (Exception ignored) {
        return null
    }
}

private Boolean parseBattery(String hexValue, Boolean isBatteryReport) {
    if (hexValue == null) {
        logWarn "Battery attribute payload was empty."
        return false
    }
    String normalizedHex = hexValue.toString().trim().toLowerCase().replace("0x", "")
    if (!(normalizedHex ==~ /[0-9a-f]{1,2}/)) {
        logWarn "Invalid battery percentage payload: ${hexValue}"
        return false
    }

    logDebug "parseBattery(): Raw hex -> ${normalizedHex}"
    Integer rawValue = Integer.parseInt(normalizedHex, 16)
    if (rawValue > 200) {
        logWarn "Battery report exceeds expected range: raw=${rawValue} (0x${normalizedHex})"
    }

    Integer pct = Math.round(rawValue / 2.0f) as Integer
    pct = Math.min(100, Math.max(0, pct))
    logDebug "parseBattery(): Computed battery percentage -> ${pct}%"

    if (isBatteryReport) {
        String newTimestamp = getTimestamp()
        sendEvent(name: "lastBatteryReport", value: newTimestamp, type: "digital")
        logInfo "Actual battery attribute report received; lastBatteryReport updated to ${newTimestamp}."
    }
    updateAttribute("battery", pct, "%", "physical")
    return true
}

private void markDeviceCommunication() {
    state.lastDeviceCommunication = now()
    Boolean wasOnline = device.currentValue("healthStatus") == "online"
    // Preserve lastActivity refresh behavior on every valid incoming message.
    sendEvent(name: "healthStatus", value: "online", isStateChange: false, type: "physical")
    if (!wasOnline) logInfo "Valid device communication received; healthStatus is online."
}

private void initializeSleepyDeviceHealth(Boolean isInstall = false) {
    if (device.currentValue("healthStatus") == null) {
        sendEvent(name: "healthStatus", value: "unknown")
    }
    if (state.lastDeviceCommunication == null) {
        state.lastDeviceCommunication = now()
        logDebug "Initial device communication baseline established; awaiting valid device communication."
    }
    scheduleSleepyDeviceHealthWatchdog()
}

private void scheduleSleepyDeviceHealthWatchdog() {
    if (state.healthCheckOffsetMinutes == null) {
        state.healthCheckOffsetMinutes = new Random().nextInt(60)
        logDebug "Assigned randomized hourly health-check offset: minute ${state.healthCheckOffsetMinutes}."
    }
    Integer offsetMinutes = Math.max(0, Math.min(59, state.healthCheckOffsetMinutes as Integer))
    unschedule("checkSleepyDeviceHealth")
    schedule("0 ${offsetMinutes} * * * ?", "checkSleepyDeviceHealth")
    logDebug "Passive health watchdog scheduled hourly at minute ${offsetMinutes} (24.5-hour offline threshold)."
}

void checkSleepyDeviceHealth() {
    Long lastCommunication = state.lastDeviceCommunication as Long
    if (lastCommunication == null) {
        state.lastDeviceCommunication = now()
        logWarn "No device communication baseline was present; starting the 24.5-hour monitoring window."
        return
    }
    long elapsedMs = now() - lastCommunication
    final long timeoutMs = (24L * 60L * 60L * 1000L) + (30L * 60L * 1000L)
    if (elapsedMs >= timeoutMs) {
        if (device.currentValue("healthStatus") != "offline") {
            sendEvent(name: "healthStatus", value: "offline", type: "digital")
            logWarn "No valid device communication for 24.5 hours; healthStatus is offline."
        }
    } else {
        logTrace "Passive health watchdog: last communication ${String.format('%.2f', elapsedMs / 3600000.0)} hours ago; device remains ${device.currentValue('healthStatus') ?: 'unknown'}."
    }
}

/* =========================================================================================
   MASTER UTILITY ROUTINES & LOGGING ENGINE
   ========================================================================================= */

void resetDriver() {
    logInfo "Starting full driver reset..."
    clearAllSchedules()
    clearAllDriverStates()
    clearAllAttributes()
    sendEvent(name: "contact", value: "closed")
    initialize(false)
    logInfo "Driver reset process completed and re-initialized."
}

void clearAllDriverStates() {
    logInfo "Clearing all driver states..."
    state.clear()
    logInfo "All states have been cleared."
}

void clearAllAttributes() {
    logInfo "Clearing all attributes..."
    device.supportedAttributes.each { attr ->
        device.deleteCurrentState(attr.name)
    }
    logInfo "All attributes have been cleared."
}

void clearAllSchedules() {
    logInfo "Clearing all scheduled jobs (including orphaned schedules)..."
    unschedule()
    logInfo "All scheduled jobs have been successfully cleared."
}

private void updateAttribute(final String attribute, final Object value, final String unit = null, final String type = null) {
    final String currentVal = device.currentValue(attribute)?.toString()
    if (currentVal == value?.toString()) return

    final String logText = "${attribute.capitalize()} was set to ${value}${unit ? ' ' + unit : ''}"
    logInfo logText
    sendEvent(name: attribute, value: value, unit: unit, type: type, descriptionText: logText)
}

void disableDebugLogging() {
    if (getSettingBool("logDebugEnable", false)) {
        logWarn "30 minutes have elapsed. Automatically disabling debug logging."
        device.updateSetting("logDebugEnable", [type: "bool", value: false])
    }
}

private void logMessage(String level, String msg) {
    String lowerLevel = level?.toLowerCase() ?: "info"
    String devName = device.displayName ?: "Device Driver"
    String settingKey = "log${lowerLevel.capitalize()}Enable"
    Boolean defaultEnabled = (lowerLevel in ["info", "warn", "error"])

    if (getSettingBool(settingKey, defaultEnabled)) {
        log."${lowerLevel}" "${devName}: ${msg}"
    }
}

private void logInfo(String msg)  { logMessage("info", msg) }
private void logDebug(String msg) { logMessage("debug", msg) }
private void logTrace(String msg) { logMessage("trace", msg) }
private void logWarn(String msg)  { logMessage("warn", msg) }
private void logError(String msg) { logMessage("error", msg) }

private Boolean getSettingBool(String key, Boolean defaultVal = false) {
    return settings[key] != null ? settings[key] as Boolean : defaultVal
}/**
 * Third Reality Contact Sensor (Custom)
 * Device Driver for Hubitat Elevation
 *
 * Purpose:
 * Custom driver for Third Reality 3RDS17BZ contact sensor featuring state inversion, dynamic reporting 
 * interval sync, battery percentage parsing, and IAS Zone status parsing.
 *
 * Notes:
 * Passive Health Monitoring Implementation
 * - As a battery-operated Sleepy End Device (SED), active ping polling is omitted 
 *   to preserve battery life and avoid false offline timeouts.
 * - Device health is determined passively via periodic Zigbee battery reporting 
 *   and real-time contact state events.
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
 * Changelog:
  * v1.6.7    12/19/26    jshimota    Standardized event descriptions and state-change logging to prevent duplicate device labels; retained current-value deduplication and passive health reporting.
 * v1.6.6    09/14/26    jshimota    Enforced lastActivity refresh in parse() on all incoming Zigbee messages (isStateChange: false).
 * v1.6.5    09/12/26    jshimota    Added contactInverted boolean attribute to explicitly report state inversion status for Rule Machine and Dashboard tiles.
 * v1.6.4    09/12/26    jshimota    Merged invertContact preference option from reversible test fork into core production driver and fixed resetDriver to invoke clearAllAttributes.
 * v1.6.3    08/31/26    jshimota    Updated parseBattery to quietly update lastBatteryReport via sendEvent, eliminating redundant info log spam.
 * v1.6.2    08/31/26    jshimota    Removed Actuator capability, renamed preference to Battery Reporting Interval, added diagnostic logWarn for raw battery values > 200, corrected v1.3.7 changelog typo, and preserved device attributes on reset.
 * v1.6.1    08/31/26    jshimota    Stripped active ping/pong health check routines in favor of passive Sleepy End Device (SED) heartbeat monitoring.
 * v1.6.0    08/31/26    jshimota    Applied Template v1.0.10: Consolidated version state tracking and header Notes block.
 * v1.5.4    08/29/26    jshimota    Added setupSchedule call to updated() so preference changes immediately update schedule.
 * v1.5.3    08/29/26    jshimota    Removed redundant firmware attribute to clean up device UI.
 * v1.5.2    08/29/26    jshimota    Applied native zigbee.updateFirmware routine from Power Plug driver.
 * v1.5.1    08/29/26    jshimota    Corrected metadata capability string from FirmwareUpdate to Firmware.
 * v1.5.0    08/29/26    jshimota    Replaced getFirmware with FirmwareUpdate capability and updateFirmware routine.
 * v1.4.2    08/29/26    jshimota    Removed blank lines between header comment blocks.
 * v1.4.1    08/29/26    jshimota    Forced isStateChange on driverVersion events to guarantee GUI updates.
 * v1.4.0    08/29/26    jshimota    Applied template v1.0.1 fixes (safe preference casting, non-overwriting debug schedule, state cleanup).
 * v1.3.9    08/29/26    jshimota    Applied master template structure, standardized header block, and normalized lifecycle logging.
 * v1.3.8    08/29/26    jshimota    Synced configureReporting with checkInInterval preference and added getFirmware.
 * v1.3.7    08/28/26    jshimota    Standardized changelog format to tabbed MM/DD/YY columns without parentheses.
 * v1.3.6    08/28/26    jshimota    Applied master template v1.0.0 (def timeStamp(), return command signature updates, getTimestamp NPE safeguard).
 * v1.3.5    08/28/26    jshimota    Added lastBatteryReport timestamp attribute with NPE safeguards.
 * v1.3.4    08/28/26    jshimota    Aligned header comment formatting, metadata structure, and changelog layout with MS01 driver.
 * v1.3.3    08/28/26    jshimota    Refactored parse() to use sendIfChanged for state deduplication.
 * v1.3.2    08/28/26    jshimota    Added explicit debug logging inside battery parsing functions.
 * v1.3.1    08/27/26    jshimota    Updated default check-in interval to 12 hours and verified Hubitat 2.4 compatibility.
 * v1.3.0    08/27/26    jshimota    Improved log prefix formatting with device display name.
 * v1.2.0    08/27/26    jshimota    Added customizable activity check-in intervals (1, 3, 6, 12, 24 hours).
 * v1.1.0    08/27/26    jshimota    Added version tracking attribute and forced state updates.
 * v1.0.0    08/27/26    jshimota    Initial release for Third Reality 3RDS17BZ contact sensor.
 **/
// [KEEP-EXACT] See possible changelog.txt for past changelog history.

static String version() { return '1.6.7' }
def timeStamp() { return "2026/09/14 09:50 AM" }

import groovy.transform.Field
import hubitat.zigbee.zcl.DataType

metadata {
    definition (
        name: "Third Reality Contact Sensor (Custom)", 
        namespace: "jshimota", 
        author: "James Shimota", 
        importUrl: "https://raw.githubusercontent.com/jshimota01/hubitat/main/Drivers/third_reality_contact_sensor/third_reality_contact_sensor.groovy"
    ) {
        capability "Battery"
        capability "Configuration"
        capability "ContactSensor"
        capability "Refresh"
        capability "Sensor"

        // Attributes
        attribute "contactInverted", "enum", ["true", "false"]
        attribute "healthStatus", "enum", ["unknown", "offline", "online"]
        attribute "lastBatteryReport", "string"

        // Custom Commands
        command "resetDriver"
        command "updateFirmware"

        // Fingerprint for Third Reality 3RDS17BZ
        fingerprint profileId: "0104", inClusters: "0000,0001,0500,0003", outClusters: "0019", manufacturer: "3Reality", model: "3RDS17BZ", deviceJoinName: "Third Reality Contact Sensor (Custom)"
    }

    preferences {
        input name: "checkInInterval", type: "enum", title: "<b>Battery Reporting Interval</b>", options: ["1":"Every Hour", "3":"Every 3 Hours", "6":"Every 6 Hours", "12":"Every 12 Hours", "24":"Every 24 Hours"], defaultValue: "12", required: true, description: "<i>Sets the requested maximum interval for Zigbee battery percentage reporting. Actual reporting frequency is controlled by device firmware.</i>"
        
        input name: "invertContact", type: "bool", title: "<b>Invert Contact Sensor State</b>", 
            description: "<i>Reverses logical reporting state of physical contact events.<br>" +
                         "• <b>Off (Default):</b> Physical magnet separation reports <b>Open</b>; physical magnet alignment reports <b>Closed</b>.<br>" +
                         "• <b>On (Inverted):</b> Physical magnet separation reports <b>Closed</b>; physical magnet alignment reports <b>Open</b>.<br>" +
                         "<span style='color: red; font-weight: bold;'>WARNING: Enabling state inversion will flip logic across all Rule Machine rules, dashboards, security monitors (e.g., HSM), and linked automation routines evaluating this contact sensor!</span></i>", 
            defaultValue: false, required: true

        // Independent Logging Switches
        input name: "logInfoEnable", type: "bool", title: "Logging - Enable Info Logging", description: "Enable to output normal activity to log<br>Default: <b>On</b>", defaultValue: true, required: true, width: 6
        input name: "logErrorEnable", type: "bool", title: "Logging - Enable Error Logging", description: "Enable to output error activity to log<br>Default: <b>On</b>", defaultValue: true, required: true, width: 6
        input name: "logWarnEnable", type: "bool", title: "Logging - Enable Warning Logging", description: "Enable to output warning activity to log<br>Default: <b>On</b>", defaultValue: true, required: true, width: 6
        input name: "logDebugEnable", type: "bool", title: "Logging - Enable Debug Logging", description: "Enable to output debugging activity to log<br>Default: <b>Off</b><br>(Is turned on for 30 minutes after Initialized or first installed)", defaultValue: false, required: true, width: 6
        input name: "logTraceEnable", type: "bool", title: "Logging - Enable Trace Logging", description: "Enable to output tracing activity to log<br>Default: <b>Off</b>", defaultValue: false, required: true, width: 6
    }
}

// Single-Shot Version Demarcation Trace Logging Helper Routine
private void checkAndLogVersionDemarcation() {
    String currentVer = version()
    if (state.driverVersion != currentVer) {
        logTrace "=================== DRIVER VERSION UPDATE: v${currentVer} (${timeStamp()}) ==================="
        state.driverVersion = currentVer
    }
}

// NPE-Safe Timestamp Helper Routine
private String getTimestamp() {
    TimeZone tz = location?.timeZone ?: TimeZone.getDefault()
    return new Date().format("yyyy-MM-dd HH:mm:ss", tz)
}

/* =========================================================================================
   HUBITAT LIFECYCLE ROUTINES
   ========================================================================================= */

void installed() {
    checkAndLogVersionDemarcation()
    logInfo "Installing driver v${version()} (${timeStamp()})..."
    
    sendEvent(name: "healthStatus", value: "unknown")
    sendEvent(name: "contact", value: "closed")

    initialize(true)
}

void updated() {
    checkAndLogVersionDemarcation()
    logInfo "Preferences updated"
    
    initialize(false)
    runIn(1, "configure")
}

List<String> configure() {
    checkAndLogVersionDemarcation()
    logInfo "Configuring device..."
    initialize(false)

    // Safely parse checkInInterval to avoid casting NPEs
    Integer checkInHours = (checkInInterval ?: "12").toString().toInteger()
    Integer maxIntervalSec = checkInHours * 3600

    List<String> cmds = []
    cmds += zigbee.configureReporting(0x0001, 0x0021, DataType.UINT8, 30, maxIntervalSec, 0x01) // Passive Battery Heartbeat Reporting
    cmds += zigbee.readAttribute(0x0001, 0x0021)
    cmds += zigbee.enrollResponse()

    logDebug "configure() payload -> ${cmds}"
    return cmds
}

private void initialize(Boolean isInstall = false) {
    checkAndLogVersionDemarcation()
    unschedule("disableDebugLogging")

    // Synchronize healthStatus and contactInverted attributes
    if (device.currentValue("healthStatus") == null) {
        sendEvent(name: "healthStatus", value: "unknown")
    }

    Boolean isInverted = getSettingBool("invertContact", false)
    updateAttribute("contactInverted", isInverted ? "true" : "false")

    if (isInstall) {
        device.updateSetting("logDebugEnable", [type: "bool", value: true])
        logInfo "Debug logging enabled for 30 minutes."
        runIn(1800, "disableDebugLogging")
    } else if (getSettingBool("logDebugEnable", false)) {
        logInfo "Debug logging active. Automatic turn-off scheduled."
        runIn(1800, "disableDebugLogging", [overwrite: false])
    } else {
        unschedule("disableDebugLogging")
    }
}

/* =========================================================================================
   COMMAND IMPLEMENTATIONS
   ========================================================================================= */

List<String> refresh() {
    logDebug "Executing refresh()..."
    List<String> cmds = []
    cmds += zigbee.readAttribute(0x0001, 0x0021)
    return cmds
}

List<String> updateFirmware() {
    logInfo "Checking for firmware updates..."
    return zigbee.updateFirmware()
}

/* =========================================================================================
   ZIGBEE MESSAGE PARSING (PASSIVE HEALTH UPDATES)
   ========================================================================================= */

void parse(String description) {
    logDebug "Raw description -> ${description}"
    
    // Any incoming valid packet confirms network presence and drives Hubitat lastActivity update
    sendEvent(name: "healthStatus", value: "online", isStateChange: false, type: "physical")

    if (description?.startsWith("zone status")) {
        parseIasZoneStatus(description)
    } else if (description?.startsWith("read attr -")) {
        Map descMap = zigbee.parseDescriptionAsMap(description)
        logDebug "Parsed description map -> ${descMap}"
        
        if (descMap.clusterInt == 0x0001 && descMap.attrInt == 0x0021) {
            logDebug "Processing battery percentage attribute (0x0021)"
            parseBattery(descMap.value)
        }
    } else if (description?.startsWith("enroll request")) {
        logDebug "Handling IAS zone enrollment request"
        sendHubCommand(new hubitat.device.HubMultiAction(zigbee.enrollResponse(), hubitat.device.Protocol.ZIGBEE))
    }
}

private void parseIasZoneStatus(String description) {
    logDebug "parseIasZoneStatus(): Processing IAS status string -> ${description}"
    Boolean isAlarm = zigbee.parseZoneStatus(description)?.alarm1
    Boolean invert = getSettingBool("invertContact", false)

    String contactState
    if (invert) {
        contactState = isAlarm ? "closed" : "open"
    } else {
        contactState = isAlarm ? "open" : "closed"
    }

    updateAttribute("contactInverted", invert ? "true" : "false")
    updateAttribute("contact", contactState, null, "physical")
}

private void parseBattery(String hexValue) {
    if (hexValue == null) return
    logDebug "parseBattery(): Raw hex -> ${hexValue}"
    Integer rawValue = Integer.parseInt(hexValue, 16)
    
    if (rawValue > 200) {
        logWarn "Battery report exceeds expected range: raw=${rawValue} (0x${hexValue})"
    }

    Integer pct = Math.round(rawValue / 2)
    pct = Math.min(100, Math.max(0, pct))
    logDebug "parseBattery(): Computed battery percentage -> ${pct}%"
    
    // Quietly update timestamp state without triggering info log output
    String newTimestamp = getTimestamp()
    if (device.currentValue("lastBatteryReport") != newTimestamp) {
        sendEvent(name: "lastBatteryReport", value: newTimestamp, type: "digital")
    }

    // Standard deduplicated battery attribute update (logs only on % change)
    updateAttribute("battery", pct, "%", "physical")
}

/* =========================================================================================
   MASTER UTILITY ROUTINES & LOGGING ENGINE
   ========================================================================================= */

void resetDriver() {
    logInfo "Starting full driver reset..."
    clearAllSchedules()
    clearAllDriverStates()
    clearAllAttributes()
    initialize(false)
    logInfo "Driver reset process completed and re-initialized."
}

void clearAllDriverStates() {
    logInfo "Clearing all driver states..."
    state.clear()
    logInfo "All states have been cleared."
}

void clearAllAttributes() {
    logInfo "Clearing all attributes..."
    device.supportedAttributes.each { attr ->
        device.deleteCurrentState(attr.name)
    }
    logInfo "All attributes have been cleared."
}

void clearAllSchedules() {
    logInfo "Clearing all scheduled jobs (including orphaned schedules)..."
    unschedule()
    logInfo "All scheduled jobs have been successfully cleared."
}

private void updateAttribute(final String attribute, final Object value, final String unit = null, final String type = null) {
    final String currentVal = device.currentValue(attribute)?.toString()
    if (currentVal == value?.toString()) return

    final String logText = "${attribute.capitalize()} was set to ${value}${unit ? ' ' + unit : ''}"
    logInfo logText
    sendEvent(name: attribute, value: value, unit: unit, type: type, descriptionText: logText)
}

void disableDebugLogging() {
    if (getSettingBool("logDebugEnable", false)) {
        logWarn "30 minutes have elapsed. Automatically disabling debug logging."
        device.updateSetting("logDebugEnable", [type: "bool", value: false])
    }
}

private void logMessage(String level, String msg) {
    String lowerLevel = level?.toLowerCase() ?: "info"
    String devName = device.displayName ?: "Device Driver"
    String settingKey = "log${lowerLevel.capitalize()}Enable"
    Boolean defaultEnabled = (lowerLevel in ["info", "warn", "error"])

    if (getSettingBool(settingKey, defaultEnabled)) {
        log."${lowerLevel}" "${devName}: ${msg}"
    }
}

private void logInfo(String msg)  { logMessage("info", msg) }
private void logDebug(String msg) { logMessage("debug", msg) }
private void logTrace(String msg) { logMessage("trace", msg) }
private void logWarn(String msg)  { logMessage("warn", msg) }
private void logError(String msg) { logMessage("error", msg) }

private Boolean getSettingBool(String key, Boolean defaultVal = false) {
    return settings[key] != null ? settings[key] as Boolean : defaultVal
}