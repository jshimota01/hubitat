/**
 * Third Reality Motion Sensor (Custom)
 * Device Driver for Hubitat Elevation
 *
 * Purpose:
 * Custom driver for Third Reality 3RMS16BZ Zigbee motion sensor featuring IAS Zone status 
 * parsing, motion deduplication, battery voltage calculation, passive network health tracking,
 * and hardware-level cool-down (motion reset delay) attribute configuration.
 *
 * Notes:
 * Passive Health Monitoring Implementation
 * - As a battery-operated Sleepy End Device (SED), active ping polling is omitted 
 *   to preserve battery life and avoid false offline timeouts.
 * - Device health is determined passively upon successful processing of periodic 
 *   Zigbee battery reports and real-time IAS Zone motion events.
 *
 * Battery Percentage Policy
 * - Uses a linear voltage-span mapping algorithm between the user-configured minimum 
 *   operating voltage (default 2.1V) and 3.0V nominal max.
 *
 * Proprietary Cluster Configuration (Firmware 1.00.79+)
 * - Hardware Cool-Down Period: Cluster 0xFF01, Attr 0x0001 (UINT16, MfrCode 0x1233).
 *   Range: 5 to 3600 seconds. Default: 30 seconds.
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
  * v1.4.1 12/21/26    jshimota    Distinguishes unsolicited battery Report Attributes (0x0A) from requested Read Attributes Responses (0x01); extracts reusable sleepy-device passive health monitor template.
  * v1.3.8    12/21/26    jshimota    Added persisted randomized hourly watchdog offset and retained machine-readable last device communication timestamp in driver state.
  * v1.3.7    12/21/26    jshimota    Added passive sleepy-device health watchdog using genuine device communication and a 24.5-hour offline threshold.
  * v1.3.6    12/19/26    jshimota    Standardized event descriptions to prevent duplicate device labels; retained current-value deduplication and existing motion/battery logging levels.
 * v1.3.5  	 10/14/26	 jshimota 	 logging duplication and capitalization fixes
 * v1.3.4    09/19/26    jshimota    Promoted hardware-level Motion Cool-Down Time (Cluster 0xFF01, Attr 0x0001) implementation to production release.
 * v1.4.1-dev 09/19/26    jshimota    Updated coolDownTimeSetting preference description to note that hardware changes apply only on initialization or battery removal.
 * v1.4.0 09/19/26    jshimota    Added hardware-level Motion Cool-Down Time (Cluster 0xFF01, Attr 0x0001) configuration command and preferences.
 * v1.3.3    09/14/26    jshimota    Enforced lastActivity refresh in parse() on all incoming Zigbee messages (isStateChange: false).
 * v1.3.2    08/31/26    jshimota    Stripped legacy MFR state variables, DataUpdate flags, and HTML icon/donation routines.
 * v1.3.1    08/31/26    jshimota    Fixed 0% battery clamping floor bug, moved passive healthStatus updates into validated parser branches, and cleaned unused Field import.
 * v1.3.0    08/31/26    jshimota    Applied Template v1.0.10 for SED devices: Removed presence polling/ping scheduling overhead, added passive healthStatus tracking, standardized logging engine, and refactored battery calculation logic.
 * v1.2.7    06/20/26    jshimota    Further fix double activity reporting.
 * v1.2.6    06/12/26    jshimota    Added updateFirmware command routine.
 * v1.2.5    06/12/26    jshimota    Fixed double reporting issue by separating IAS Zone Status parsing from cluster 0500 parsing.
 * v1.2.4    06/12/26    jshimota    Optimized logic, fixed scoping, fixed bitwise operator bugs, cleaned up battery processing.
 * v1.2.3    03/25/23    tmaster     Added low bat setting.
 * v1.2.2    01/29/23    tmaster     Changed anti dupe routines to adding State change.
 * v1.2.1    01/23/23    tmaster     Power up init rewritten.
 * v1.2.0    12/14/22    tmaster     Battery code rewrite.
 * v1.1.0    12/11/22    tmaster     Working release.
 * v1.0.0    12/10/22    tmaster     Initial release for Third Reality 3RMS16BZ motion sensor.
 **/
// [KEEP-EXACT] See possible changelog.txt for past changelog history.

static String version() { return '1.4.1' }
def timeStamp() { return "2026/12/21 07:00 PM" }

import hubitat.zigbee.clusters.iaszone.ZoneStatus
import hubitat.zigbee.zcl.DataType
import java.math.RoundingMode

metadata {
    definition (
        name: "Third Reality Motion Sensor (Custom)", 
        namespace: "jshimota", 
        author: "James Shimota", 
        importUrl: "https://raw.githubusercontent.com/jshimota01/hubitat/main/Drivers/third_reality_motion_sensor/third_reality_motion_sensor.groovy"
    ) {
        capability "Battery"
        capability "Configuration"
        capability "MotionSensor"
        capability "Refresh"
        capability "Sensor"

        // Attributes
        attribute "batteryVoltage", "number"
        attribute "healthStatus", "enum", ["unknown", "offline", "online"]
        attribute "lastBatteryReport", "string" // Updated only by ZCL Report Attributes (0x0A), never read responses.
        attribute "coolDownTime", "number"

        // Custom Commands
        command "resetDriver"
        command "updateFirmware"
        command "setCoolDownTime", [[name: "Seconds", type: "NUMBER", description: "Motion cool-down delay in seconds (5-3600)"]]

        fingerprint profileId: "0104", endpointId: "01", inClusters: "0000,0001,0500,FF01", outClusters: "0019", model: "3RMS16BZ", manufacturer: "Third Reality, Inc", deviceJoinName: "Third Reality Motion Sensor (Custom)"
    }

    preferences {
        input name: "coolDownTimeSetting", type: "number", title: "<b>Motion Cool-Down Period</b>", range: "5..3600", defaultValue: 30, required: true, description: "<i>Hardware motion delay before clearing active state (5 to 3600 seconds). Requires firmware 1.00.79+. Note: Setting changes will only update the physical device upon driver initialization or battery removal.</i>"
        input name: "minVolts", type: "enum", title: "<b>Minimum Operating Voltage</b>", options: ["1.8":"1.8 V", "2.0":"2.0 V", "2.1":"2.1 V", "2.2":"2.2 V", "2.3":"2.3 V", "2.4":"2.4 V"], defaultValue: "2.1", required: true, description: "<i>Sets the minimum threshold voltage used to calculate linear battery percentage (0-100%).</i>"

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
    sendEvent(name: "motion", value: "inactive")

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
    logInfo "Configuring device reporting and hardware parameters..."
    initialize(false)

    List<String> cmds = []
    
    // Configure reporting for Battery Voltage (Cluster 0x0001, Attr 0x0020) every 30s to 12h
    cmds += zigbee.configureReporting(0x0001, 0x0020, DataType.UINT8, 30, 43200, 0x01)
    
    // Configure IAS Zone Status reporting (Cluster 0x0500, Attr 0x0002)
    cmds += zigbee.configureReporting(0x0500, 0x0002, DataType.BITMAP16, 0, 3600, null)

    // Write Third Reality Cool-Down Period preference (Cluster 0xFF01, Attr 0x0001, MfrCode 0x1233, UINT16)
    int coolDownVal = settings.coolDownTimeSetting != null ? settings.coolDownTimeSetting as Integer : 30
    coolDownVal = Math.min(3600, Math.max(5, coolDownVal))
    logInfo "Setting hardware cool-down delay to ${coolDownVal} seconds"
    cmds += zigbee.writeAttribute(0xFF01, 0x0001, DataType.UINT16, coolDownVal, [mfrCode: 0x1233])
    
    // Request attribute reads to sync current device state
    cmds += zigbee.readAttribute(0x0001, 0x0020)
    cmds += zigbee.readAttribute(0x0000, 0x0004) // Manufacturer
    cmds += zigbee.readAttribute(0x0000, 0x0005) // Model
    cmds += zigbee.readAttribute(0xFF01, 0x0001, [mfrCode: 0x1233]) // Read back coolDownTime
    cmds += zigbee.enrollResponse()

    logDebug "configure() payload -> ${cmds}"
    return cmds
}

private void initialize(Boolean isInstall = false) {
    checkAndLogVersionDemarcation()
    unschedule("disableDebugLogging")

    // Ensure healthStatus attribute exists on initialize/reset.
    if (device.currentValue("healthStatus") == null) {
        sendEvent(name: "healthStatus", value: "unknown")
    }

    // Establish a baseline on first installation/reset only. Existing communication
    // timestamps are preserved across preference updates and normal initialization.
    if (state.lastDeviceCommunication == null) {
        state.lastDeviceCommunication = now()
        logDebug "Initial device communication baseline established; awaiting a valid device report."
    }
    scheduleDeviceHealthWatchdog()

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
   PASSIVE DEVICE HEALTH MONITOR
   ========================================================================================= */

private void markDeviceCommunication() {
    // Epoch milliseconds: kept in driver state for reliable elapsed-time calculations.
    // This is intentionally not exposed as a device attribute.
    state.lastDeviceCommunication = now()

    if (device.currentValue("healthStatus") != "online") {
        sendEvent(name: "healthStatus", value: "online", isStateChange: false, type: "physical")
        logInfo "Device communication restored; healthStatus is online."
    }
}

private void scheduleDeviceHealthWatchdog() {
    // Keep a stable per-device minute offset so battery-powered devices do not
    // all execute their hourly watchdog at the same time.
    if (state.healthCheckOffsetMinutes == null) {
        state.healthCheckOffsetMinutes = new Random().nextInt(60)
        logDebug "Assigned randomized hourly health-check offset: minute ${state.healthCheckOffsetMinutes}."
    }

    int offsetMinutes = (state.healthCheckOffsetMinutes as Integer)
    offsetMinutes = Math.max(0, Math.min(59, offsetMinutes))

    unschedule("checkDeviceHealth")
    schedule("0 ${offsetMinutes} * * * ?", "checkDeviceHealth")
    logDebug "Passive device health watchdog scheduled hourly at minute ${offsetMinutes} (24.5-hour offline threshold)."
}

void checkDeviceHealth() {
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
        logTrace "Device health watchdog: last communication ${String.format('%.2f', elapsedMs / 3600000.0)} hours ago; device remains ${device.currentValue('healthStatus') ?: 'unknown'}."
    }
}

/* =========================================================================================
   COMMAND IMPLEMENTATIONS
   ========================================================================================= */

List<String> refresh() {
    logDebug "Executing refresh()..."
    List<String> cmds = []
    cmds += zigbee.readAttribute(0x0001, 0x0020) // Battery Voltage
    cmds += zigbee.readAttribute(0x0500, 0x0002) // IAS Zone Status
    cmds += zigbee.readAttribute(0xFF01, 0x0001, [mfrCode: 0x1233]) // Cool-Down Period
    return cmds
}

List<String> updateFirmware() {
    logInfo "Checking for firmware updates..."
    return zigbee.updateFirmware()
}

List<String> setCoolDownTime(BigDecimal seconds) {
    int coolDownVal = seconds != null ? seconds.intValue() : 30
    coolDownVal = Math.min(3600, Math.max(5, coolDownVal))
    logInfo "Executing setCoolDownTime(${coolDownVal}s)..."
    device.updateSetting("coolDownTimeSetting", [type: "number", value: coolDownVal])
    
    List<String> cmds = []
    cmds += zigbee.writeAttribute(0xFF01, 0x0001, DataType.UINT16, coolDownVal, [mfrCode: 0x1233])
    cmds += zigbee.readAttribute(0xFF01, 0x0001, [mfrCode: 0x1233])
    return cmds
}

/* =========================================================================================
   ZIGBEE MESSAGE PARSING (PASSIVE HEALTH UPDATES)
   ========================================================================================= */

void parse(String description) {
    logDebug "Raw description -> ${description}"
    if (!description) return

    if (description.startsWith("zone status")) {
        if (parseIasZoneStatus(description)) markDeviceCommunication()
        return
    }

    if (description.startsWith("enroll request")) {
        markDeviceCommunication()
        logDebug "Handling IAS zone enrollment request"
        sendHubCommand(new hubitat.device.HubMultiAction(zigbee.enrollResponse(), hubitat.device.Protocol.ZIGBEE))
        return
    }

    Map descMap = zigbee.parseDescriptionAsMap(description)
    if (!descMap) return
    logTrace "Parsed description map -> ${descMap}"

    // Basic Cluster (0x0000)
    if (descMap.clusterInt == 0x0000) {
        if (descMap.attrInt == 0x0004 && descMap.value) {
            markDeviceCommunication()
            updateDataValue("manufacturer", descMap.value)
            logDebug "Manufacturer identified: ${descMap.value}"
        } else if (descMap.attrInt == 0x0005 && descMap.value) {
            markDeviceCommunication()
            updateDataValue("model", descMap.value)
            logDebug "Model identified: ${descMap.value}"
        }
        return
    }

    // Power Configuration Cluster (0x0001) - Battery Voltage
    // ZCL global command 0x0A = Report Attributes (device-originated report).
    // ZCL global command 0x01 = Read Attributes Response (response to a driver read).
    // Both carry a valid battery value, but only 0x0A is a battery-report occurrence.
    if (descMap.clusterInt == 0x0001 && descMap.attrInt == 0x0020 && descMap.value) {
        Integer commandId = getZclCommandId(descMap)
        boolean isBatteryReport = (commandId == 0x0A)

        if (commandId == 0x0A || commandId == 0x01) {
            if (parseBatteryVoltage(descMap.value, isBatteryReport)) {
                markDeviceCommunication()
            }
        } else {
            logTrace "Ignoring battery attribute in unexpected ZCL command ${descMap.command ?: commandId}: ${descMap}"
        }
        return
    }

    // IAS Zone Cluster (0x0500)
    if (descMap.clusterInt == 0x0500) {
        if (descMap.attrInt == 0x0002 && descMap.value != null) {
            logDebug "Processing IAS Zone attribute 0x0002 fallback: ${descMap.value}"
            int value = Integer.parseInt(descMap.value, 16)
            processMotionState((value & 0x01) != 0)
            markDeviceCommunication()
        }
        return
    }

    // Third Reality Proprietary Cluster (0xFF01)
    if (descMap.clusterInt == 0xFF01) {
        if (descMap.attrInt == 0x0001 && descMap.value != null) {
            int parsedSeconds = Integer.parseInt(descMap.value, 16)
            logDebug "Third Reality proprietary coolDownTime attribute reported: ${parsedSeconds}s"
            updateAttribute("coolDownTime", parsedSeconds, "s", "physical")
            markDeviceCommunication()
        }
        return
    }
}

private Boolean parseIasZoneStatus(String description) {
    logDebug "parseIasZoneStatus(): Processing IAS status string -> ${description}"
    ZoneStatus zoneStatus = zigbee.parseZoneStatus(description)
    if (zoneStatus == null) return false

    boolean isMotion = zoneStatus.isAlarm1Set() || zoneStatus.isAlarm2Set()
    processMotionState(isMotion)
    return true
}

private void processMotionState(boolean isActive) {
    String newState = isActive ? "active" : "inactive"
    updateAttribute("motion", newState, null, "physical")
}

/**
 * Resolve the ZCL command identifier from Hubitat's parsed description map.
 * Hubitat commonly supplies command as a two-character hexadecimal string;
 * commandInt is accepted when available.
 */
private Integer getZclCommandId(Map descMap) {
    if (descMap?.commandInt != null) {
        try {
            return (descMap.commandInt as Integer)
        } catch (Exception ignored) {
            // Fall through to the hexadecimal command string.
        }
    }

    String command = descMap?.command?.toString()
    if (!command) return null

    try {
        return Integer.parseInt(command, 16)
    } catch (Exception ignored) {
        return null
    }
}

private Boolean parseBatteryVoltage(String hexValue, Boolean isBatteryReport = false) {
    if (hexValue == null) return false
    logDebug "parseBatteryVoltage(): Raw hex -> ${hexValue}"

    int rawValue
    try {
        rawValue = Integer.parseInt(hexValue, 16)
    } catch (Exception e) {
        logWarn "Ignoring invalid battery voltage payload: ${hexValue}"
        return false
    }
    if (rawValue < 1 || rawValue > 0xFE) return false

    // Attribute 0x0020 is unsigned 8-bit in 100mV units (30 = 3.0V)
    BigDecimal batteryVoltage = (rawValue / 10.0).setScale(1, RoundingMode.HALF_UP)
    
    if (batteryVoltage > 3.6) {
        logWarn "Battery voltage report exceeds expected range: ${batteryVoltage}V (raw hex: 0x${hexValue})"
    }

    BigDecimal minV = settings.minVolts != null ? new BigDecimal(settings.minVolts.toString()) : new BigDecimal("2.1")
    BigDecimal maxV = new BigDecimal("3.0")

    BigDecimal pct = (batteryVoltage - minV) / (maxV - minV) * 100
    int roundedPct = Math.round(pct.doubleValue())
    int batteryPercentage = Math.min(100, Math.max(0, roundedPct))

    logDebug "parseBatteryVoltage(): Voltage=${batteryVoltage}V, Calculated=${batteryPercentage}% (MinV threshold=${minV}V)"

    // lastBatteryReport represents an actual unsolicited Report Attributes
    // message only. Requested reads still refresh the battery measurements.
    if (isBatteryReport) {
        updateAttribute("lastBatteryReport", getTimestamp(), null, "digital")
    }
    updateAttribute("batteryVoltage", batteryVoltage, "V", "physical")
    updateAttribute("battery", batteryPercentage, "%", "physical")
    return true
}

/* =========================================================================================
   MASTER UTILITY ROUTINES & LOGGING ENGINE
   ========================================================================================= */

void resetDriver() {
    logInfo "Starting full driver reset..."
    clearAllSchedules()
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
    final String logMsg = "${capAttribute} was set to ${value}${unit ? ' ' + unit : ''}"
    
    logInfo logMsg
    
    final String descriptionText = logMsg
    sendEvent(name: attribute, value: value, unit: unit, type: type, descriptionText: descriptionText)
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