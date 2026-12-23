/**
 * Tuya ZG-204ZL Motion & Lux (Custom)
 * Device Driver for Hubitat Elevation
 *
 * Purpose:
 * Standalone, lightweight driver for Tuya ZG-204ZL Mini PIR Motion & Illuminance Sensors 
 * (TS0601 / _TZE200_3towulqd and _TZE200_rhgsbacq). Bypasses heavy dynamic driver libraries
 * to eliminate lux-reporting race conditions and execution overhead, with advanced software 
 * lux delta filtering, calibration offset, and a passive battery-friendly health tracking engine.
 *
 * Notes:
 * - Uses passive sleepy-device health monitoring; no active polling or GUI health-check command.
 * - Valid device-originated communication restores health; a 24.5-hour silence marks offline.
 * - Battery measurement and battery-report occurrence are tracked independently.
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
 * v1.0.13   12/21/26    jshimota    Replaced legacy passive health checks with standardized sleepy-device monitoring; separated battery reports and hardened Tuya/ZCL parsing.
 * v1.0.12   10/14/26    jshimota    Fixed duplicate device name in log output and capitalized attribute names in log strings.
 * v1.0.11   09/24/26    jshimota    Purged obsolete lastDebugEnabled and lastTraceEnabled state/RAM tracking variables entirely.
 * v1.0.10   09/24/26    jshimota    Reverted updateAttribute() strictly to standard template pattern, eliminating duplicate state checks in favor of native currentValue comparison.
 * v1.0.9    09/24/26    jshimota    Purged all ephemeral last_* and lastTime_* state variable writes from updateAttribute() to protect database I/O, retaining only lastActivityTime for health tracking.
 * v1.0.8    09/24/26    jshimota    Suppressed unhandled warnings for DP 102/103 and added race-condition protection between DP 1 and IAS zone motion updates.
 * v1.0.7    09/24/26    jshimota    Decoupled passive Health Check executions from refresh()/configure() routines to eliminate rapid-fire log cascades during setting changes.
 * v1.0.6    09/24/26    jshimota    Added ZCL Cluster 0x0001 battery fallback parser and synchronized IAS Zone vs DP 1 motion state sequence.
 * v1.0.5    09/24/26    jshimota    Added catchall decoder for raw EF00 strings, added IAS zone status handler for motion events, and fixed string parsing checks.
 * v1.0.4    09/24/26    jshimota    Fixed SQL compilation error by updating controllerType from "ZIGBEE" to "ZGB" (3-char VARCHAR limit).
 * v1.0.3    09/24/26    jshimota    Patched hex formatting bugs in updated(), fixed keepTime DP type, converted Health Check to passive lastActivity tracking for sleepy battery nodes, and tuned intelligent lux/health defaults.
 * v1.0.2    09/24/26    jshimota    Integrated Third Reality Lux Management engine: software Lux delta guard, Lux offset, and 500ms in-memory event debounce buffer in updateAttribute().
 * v1.0.1    09/24/26    jshimota    Integrated Tuya ZG-204ZL motion & lux parsing engine into driver template architecture.
 * v1.0.0    08/30/26    jshimota    Initial version point / release of standardized template.
 **/

static String version() { return '1.0.13' }
def timeStamp() { return "2026/12/21 01:00 PM" }

import groovy.transform.Field

metadata {
    definition (
        name: "Tuya ZG-204ZL Motion & Lux (Custom)", 
        namespace: "jshimota", 
        author: "James Shimota", 
        importUrl: "https://raw.githubusercontent.com/jshimota01/hubitat/main/Drivers/driver_directory/Tuya_ZG204ZL_Motion_Lux_Custom.groovy"
    ) {
        capability "Actuator"
        capability "Configuration"
        capability "Refresh"
        capability "MotionSensor"
        capability "IlluminanceMeasurement"
        capability "Battery"
        capability "Sensor"

        // Attributes
        attribute "healthStatus", "enum", ["unknown", "offline", "online"]
        attribute "lastBatteryReport", "string"

        // Custom Commands
        command "resetDriver"

        // Fingerprints
        fingerprint profileId: "0104", endpointId: "01", inClusters: "0000,0004,0005,EF00", outClusters: "0019,000A", model: "TS0601", manufacturer: "_TZE200_3towulqd", controllerType: "ZGB"
        fingerprint profileId: "0104", endpointId: "01", inClusters: "0000,0004,0005,EF00", outClusters: "0019,000A", model: "TS0601", manufacturer: "_TZE200_rhgsbacq", controllerType: "ZGB"
    }

    preferences {
        input name: "pirSensitivity", type: "enum", title: "<b>PIR Sensitivity</b>", options: ["0": "Low", "1": "Medium", "2": "High"], defaultValue: "1"
        input name: "pirKeepTime", type: "enum", title: "<b>PIR Keep Time</b>", options: ["0": "10 Seconds", "1": "30 Seconds", "2": "60 Seconds", "3": "120 Seconds"], defaultValue: "1"
        
        // Lux Management Preferences
        input name: "luxDelta", type: "enum", title: "<b>Lux Reporting Sensitivity</b>", options: LuxSensitivityOpts.options, defaultValue: LuxSensitivityOpts.defaultValue, description: "<i>Sets the minimum Lux change required before the driver commits an illuminance event.<br><b>Default: 15 units (Responsive for lighting automation).</b></i>"
        input name: "luxOffset", type: "number", title: "<b>Lux Calibration Offset</b>", description: "<i>Adjust reported lux value by adding (+) or subtracting (-) a fixed integer.</i>", defaultValue: 0

        // Independent Logging Switches
        input name: "logInfoEnable", type: "bool", title: "Logging - Enable Info Logging", description: "Enable to output normal activity to log<br>Default: <b>On</b>", defaultValue: true, required: true
        input name: "logErrorEnable", type: "bool", title: "Logging - Enable Error Logging", description: "Enable to output error activity to log<br>Default: <b>On</b>", defaultValue: true, required: true
        input name: "logWarnEnable", type: "bool", title: "Logging - Enable Warning Logging", description: "Enable to output warning activity to log<br>Default: <b>On</b>", defaultValue: true, required: true
        input name: "logDebugEnable", type: "bool", title: "Logging - Enable Debug Logging", description: "Enable to output debugging activity to log<br>Default: <b>Off</b><br>(Is turned on for 30 minutes after Initialized or first installed)", defaultValue: false, required: true
        input name: "logTraceEnable", type: "bool", title: "Logging - Enable Trace Logging", description: "Enable to output tracing activity to log<br>Default: <b>Off</b>", defaultValue: false, required: true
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

/* =========================================================================================
   ZIGBEE PARSING ENGINE
   ========================================================================================= */

void parse(String description) {
    logDebug "parse(): ${description}"
    if (!description) return

    if (description.startsWith("zone status")) {
        try {
            def zone = zigbee.parseZoneStatus(description)
            if (zone == null || zone.alarm1 == null) return
            markDeviceCommunication()
            if (zone.alarm1) {
                state.lastIasMotionActiveTime = now()
                updateAttribute("motion", "active", null, "physical")
            } else {
                updateAttribute("motion", "inactive", null, "physical")
            }
        } catch (Exception e) {
            logWarn "Rejected malformed IAS Zone status: ${e.message}"
        }
        return
    }

    if (description.contains("cluster: 0001") || description.contains("clusterInt: 1")) {
        Map descMap = zigbee.parseDescriptionAsMap(description)
        if (descMap?.attrInt == 0x0021 && descMap.value != null) {
            Integer commandId = getZclCommandId(descMap)
            Integer battRaw = parseHexInteger(descMap.value)
            if (battRaw == null || battRaw == 0xFF || battRaw < 0 || battRaw > 200) return
            int battPct = Math.max(0, Math.min(100, Math.round(battRaw / 2.0f)))
            updateAttribute("battery", battPct, "%", "physical")
            if (commandId == 0x0A) updateAttribute("lastBatteryReport", getTimestamp(), null, "digital")
            markDeviceCommunication()
        }
        return
    }

    if (description.contains("cluster: 0400") || description.contains("clusterInt: 1024")) {
        Map descMap = zigbee.parseDescriptionAsMap(description)
        if (descMap) {
            logDebug "Ignored duplicate ZCL 0x0400 report (processed via Tuya DP 12 instead)"
            markDeviceCommunication()
        }
        return
    }

    if (description.contains("EF00")) {
        List<String> dataList = null
        if (description.startsWith("catchall:")) {
            int dataIdx = description.indexOf("[")
            int endIdx = description.indexOf("]", dataIdx + 1)
            if (dataIdx >= 0 && endIdx > dataIdx) {
                dataList = description.substring(dataIdx + 1, endIdx).split(",").collect { it.trim() }
            }
        } else {
            Map descMap = zigbee.parseDescriptionAsMap(description)
            if (descMap?.data instanceof List) dataList = descMap.data.collect { it.toString() }
        }
        if (dataList != null) parseTuyaCluster(dataList)
    }
}

private Integer getZclCommandId(Map descMap) {
    if (descMap?.commandInt != null) {
        try { return descMap.commandInt as Integer } catch (Exception ignored) { }
    }
    String command = descMap?.command?.toString()
    if (!command) return null
    try { return Integer.parseInt(command, 16) } catch (Exception ignored) { return null }
}

private Integer parseHexInteger(Object value) {
    String raw = value?.toString()?.trim()
    if (!raw || !(raw ==~ /(?i)[0-9a-f]+/)) return null
    try { return Integer.parseInt(raw, 16) } catch (Exception ignored) { return null }
}

// Returns true only when a supported, structurally valid Tuya DP was accepted.
private boolean parseTuyaCluster(List<String> data) {
    if (data == null || data.size() < 6) return false
    if (data.any { !(it ==~ /(?i)[0-9a-f]{1,2}/) }) return false
    try {
        int dp = Integer.parseInt(data[2], 16)
        int type = Integer.parseInt(data[3], 16)
        int len = Integer.parseInt(data[4] + data[5], 16)
        if (len < 1 || len > 8 || data.size() < 6 + len) return false
        long rawVal = 0L
        for (int i = 0; i < len; i++) rawVal = (rawVal << 8) | Integer.parseInt(data[6 + i], 16)
        logTrace "Tuya DP Parsed: DP 0x${Integer.toHexString(dp)} (${dp}) | Type: ${type} | Value: ${rawVal}"

        switch (dp) {
            case 0x01:
                if (type != 0x01 || len != 1 || rawVal > 1) return false
                if (rawVal == 1) {
                    updateAttribute("motion", "active", null, "physical")
                } else {
                    Long lastIasActive = (state.lastIasMotionActiveTime ?: 0L) as Long
                    if ((now() - lastIasActive) > 1000) updateAttribute("motion", "inactive", null, "physical")
                    else logTrace "parseTuyaCluster(): Suppressed DP 1 inactive frame due to recent IAS Zone active trigger"
                }
                markDeviceCommunication(); return true
            case 0x04:
                if (type != 0x02 || len < 1 || len > 2 || rawVal > 100) return false
                updateAttribute("battery", (int)rawVal, "%", "physical")
                updateAttribute("lastBatteryReport", getTimestamp(), null, "digital")
                markDeviceCommunication(); return true
            case 0x0C:
                if (type != 0x02 || len < 1 || len > 4 || rawVal > 2147483647L) return false
                int reportedLux = (int)rawVal
                int offset = 0
                try { offset = (settings.luxOffset ?: 0).toString().toBigDecimal().intValue() } catch (Exception ignored) { logWarn "Invalid luxOffset preference; using zero." }
                int finalLux = Math.max(0, Math.min(2147483647, reportedLux + offset))
                int currentLux = (device.currentValue("illuminance") ?: 0) as int
                int minLuxDelta = 15
                try { minLuxDelta = Math.max(0, (settings.luxDelta ?: 15).toString().toInteger()) } catch (Exception ignored) { logWarn "Invalid luxDelta preference; using 15." }
                int luxChange = Math.abs(finalLux - currentLux)
                if (state.lastReportedLuxRaw == null || luxChange >= minLuxDelta) {
                    state.lastReportedLuxRaw = reportedLux
                    logDebug "parseTuyaCluster(): Lux report accepted -> Raw=${reportedLux}, Final=${finalLux} lx"
                    updateAttribute("illuminance", finalLux, "lx", "physical")
                } else {
                    logTrace "parseTuyaCluster(): Lux update suppressed (${finalLux} lx vs current ${currentLux} lx | Delta ${luxChange} < threshold ${minLuxDelta})"
                }
                markDeviceCommunication(); return true
            case 0x09:
            case 0x0A:
            case 0x66:
            case 0x67:
                markDeviceCommunication()
                logTrace "Tuya configuration parameter confirmed -> DP ${dp}: ${rawVal}"
                return true
            default:
                logDebug "Unhandled Tuya DP ID: ${dp} (Value: ${rawVal})"
                return false
        }
    } catch (Exception e) {
        logWarn "Rejected malformed Tuya EF00 payload: ${e.message}"
        return false
    }
}

def refresh() {
    logInfo "refresh() requested (Sleepy device will respond/sync on next wake)"
    return []
}

/* =========================================================================================
   HUBITAT LIFECYCLE ROUTINES
   ========================================================================================= */

void installed() {
    checkAndLogVersionDemarcation()
    logInfo "Installing driver v${version()} (${timeStamp()})..."
    
    sendEvent(name: "healthStatus", value: "unknown")
    sendEvent(name: "motion", value: "inactive")
    sendEvent(name: "illuminance", value: 0, unit: "lx")
    sendEvent(name: "battery", value: 100, unit: "%")

    initialize(true)
}

void updated() {
    checkAndLogVersionDemarcation()
    purgeObsoleteStates()
    logInfo "Preferences updated"

    initialize(false)

    List<String> cmds = []
    
    if (settings.pirSensitivity != null) {
        String hexVal = String.format("%02x", settings.pirSensitivity.toInteger())
        cmds += sendTuyaCommand("09", "04", "01", hexVal)
    }
    
    if (settings.pirKeepTime != null) {
        String hexVal = String.format("%02x", settings.pirKeepTime.toInteger())
        cmds += sendTuyaCommand("0A", "04", "01", hexVal)
    }

    if (cmds) {
        sendHubCommand(new hubitat.device.HubMultiAction(cmds, hubitat.device.Protocol.ZIGBEE))
    }
}

def configure() {
    checkAndLogVersionDemarcation()
    purgeObsoleteStates()
    logInfo "Configuring device..."
    initialize(false)
    
    List<String> cmds = []
    return cmds
}

private void initialize(Boolean isInstall = false) {
    checkAndLogVersionDemarcation()
    purgeObsoleteStates()
    unschedule("disableDebugLogging")

    if (device.currentValue("healthStatus") == null) {
        sendEvent(name: "healthStatus", value: "unknown")
    }

    initializeSleepyDeviceHealth(isInstall)

    if (isInstall) {
        device.updateSetting("logDebugEnable", [type: "bool", value: true])
        logInfo "Debug logging enabled for 30 minutes."
        runIn(1800, "disableDebugLogging")
    } else if (getSettingBool("logDebugEnable", false)) {
        logInfo "Debug logging enabled. Will automatically turn off in 30 minutes."
        runIn(1800, "disableDebugLogging", [overwrite: false])
    } else {
        unschedule("disableDebugLogging")
    }
}

// Routine to actively purge obsolete state variables from earlier builds
private void purgeObsoleteStates() {
    ["lastDebugEnabled", "lastTraceEnabled", "lastActivityTime", "healthCheckStartHour", "healthCheckStartMinute"].each { key ->
        if (state.containsKey(key)) {
            state.remove(key)
        }
    }
}

/* =========================================================================================
   SLEEPY ZIGBEE PASSIVE HEALTH MONITOR
   ========================================================================================= */

private void initializeSleepyDeviceHealth(Boolean isInstall = false) {
    if (device.currentValue("healthStatus") == null) sendEvent(name: "healthStatus", value: "unknown")
    if (state.lastDeviceCommunication == null) {
        state.lastDeviceCommunication = now()
        logDebug "Initial device communication baseline established."
    }
    scheduleSleepyDeviceHealthWatchdog()
}

private void markDeviceCommunication() {
    state.lastDeviceCommunication = now()
    if (device.currentValue("healthStatus") != "online") {
        sendEvent(name: "healthStatus", value: "online", isStateChange: false, type: "physical")
        logInfo "Device communication restored; healthStatus is online."
    }
}

private void scheduleSleepyDeviceHealthWatchdog() {
    if (state.healthCheckOffsetMinutes == null) state.healthCheckOffsetMinutes = new Random().nextInt(60)
    int offsetMinutes = Math.max(0, Math.min(59, state.healthCheckOffsetMinutes as Integer))
    unschedule("checkSleepyDeviceHealth")
    schedule("0 ${offsetMinutes} * * * ?", "checkSleepyDeviceHealth")
    logDebug "Passive health watchdog scheduled hourly at minute ${offsetMinutes}."
}

void checkSleepyDeviceHealth() {
    Long lastCommunication = state.lastDeviceCommunication as Long
    if (lastCommunication == null) {
        state.lastDeviceCommunication = now()
        logWarn "No communication baseline was present; starting the 24.5-hour window."
        return
    }
    long elapsedMs = now() - lastCommunication
    long timeoutMs = (24L * 60L * 60L * 1000L) + (30L * 60L * 1000L)
    if (elapsedMs >= timeoutMs) {
        if (device.currentValue("healthStatus") != "offline") {
            sendEvent(name: "healthStatus", value: "offline", type: "digital")
            logWarn "No valid device communication for 24.5 hours; healthStatus is offline."
        }
    }
}

private String getTimestamp() {
    TimeZone tz = location?.timeZone ?: TimeZone.getDefault()
    return new Date().format("yyyy-MM-dd HH:mm:ss", tz)
}

/* =========================================================================================
   MASTER UTILITY ROUTINES & LOGGING ENGINE
   ========================================================================================= */

void disableDebugLogging() {
    if (getSettingBool("logDebugEnable", false)) {
        logWarn "30 minutes have elapsed. Automatically disabling debug logging."
        device.updateSetting("logDebugEnable", [type: "bool", value: false])
        logInfo "Debug logging disabled"
    }
}

void resetDriver() {
    logInfo "Starting full driver reset..."
    
    clearAllSchedules()
    clearAllAttributes()
    clearAllDriverStates()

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
    device.properties.supportedAttributes.each { device.deleteCurrentState("$it") }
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

    final String capAttribute = attribute ? attribute.capitalize() : attribute
    final String logMsg = "${capAttribute} was set to ${value}${unit ?: ''}"
    
    logInfo logMsg
    
    final String descriptionText = "${device.displayName} - ${logMsg}"
    sendEvent(name: attribute, value: value, unit: unit, type: type, descriptionText: descriptionText)
}

private List<String> sendTuyaCommand(String dp, String dpType, String len, String data) {
    String command = "0001${dp}${dpType}${len}${data}"
    return zigbee.command(0xEF00, 0x00, command)
}

// Centralized Logging Engine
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

// Constants
@Field static final Map LuxSensitivityOpts = [
    defaultValue: 15,
    options: [ 5: "Very High (5 units - Sensitive)", 15: "High (15 units - Default)", 30: "Medium-High (30 units)", 50: "Medium (50 units)", 100: "Low (100 units)", 200: "Very Low (200 units)", 500: "Minimal (500 units)" ]
]

