/**
 * eWeLink MS01 Motion Sensor (Custom)
 * Device Driver for Hubitat Elevation
 *
 * Purpose:
 * Provides full device state management, configurable activity check-in intervals, motion reset timeouts, 
 * firmware querying, battery voltage monitoring, and passive activity watchdog monitoring for 
 * eWeLink MS01 and Sonoff SNZB-03 motion sensors.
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
 * Instructions: Install driver, pair device or change driver to eWeLink MS01 Motion Sensor (Custom), and click 'Configure' to sync reporting schedules.
 *  
 * Changelog:
 * v1.0.27   12/24/26    jshimota    Consolidated lifecycle version events; separated configure/refresh responsibilities; deduplicated paired battery-report timestamps.
 * v1.0.26   12/24/26    jshimota    Renamed the passive watchdog minute state with migration; silenced duplicate battery-report log entries while preserving timestamps.
 * v1.0.25   12/21/26    jshimota    Adopted sleepy-device passive health template; separated battery measurements from report tracking and hardened payload parsing.
 * v1.0.24   12/20/26    jshimota    Added fingerprint for eWeLink MS01 variant reporting inClusters 0000,0003,0500,0001 and outClusters 0003.
 * v1.0.23   09/23/26    jshimota    Replaced active polling health check with passive activity watchdog in checkIn() and added lastActivity attribute.
 * v1.0.22   09/14/26    jshimota    Applied Driver Master Template v1.0.12 (integrated markHealthCheckSuccess with isStateChange: false for lastActivity refreshes).
 * v1.0.21   09/04/26    jshimota    Integrated Master Driver Template v1.0.11 (custom Health Check architecture, healthStatus attribute, phase-anchored scheduling, and command timeout guards).
 * v1.0.20   09/04/26    jshimota    Deduplicated lastBatteryReport logging by updating timestamp silently via sendEvent in parseBatteryVoltage.
 * v1.0.19   08/30/26    jshimota    Decoupled battery percentage from voltage calculation; updated low voltage thresholds.
 * v1.0.18   08/30/26    jshimota    Applied Driver Master Template v1.0.6 (version demarcation trace helper, state.lastInitializedVersion code-version check, auto-reinit resetDriver).
 * v1.0.17   08/29/26    jshimota    Targeted watchdog unscheduling, raw ASCII string handling for attr 0x0009, and preference reset cleanup.
 * v1.0.16   08/29/26    jshimota    Expanded Basic cluster firmware queries (0x0001, 0x0002, 0x0009) for SNZB-03 compatibility.
 * v1.0.15   08/29/26    jshimota    Added Basic cluster firmware querying (0x0002) with softwareBuild Data fallback handling.
 * v1.0.14   08/29/26    jshimota    Applied template v1.0.3 fixes (setupSchedule in updated, safe preference parsing, updateFirmware, forced version events).
 * v1.0.13   08/28/26    jshimota    Standardized changelog format to tabbed MM/DD/YY columns without parentheses.
 * v1.0.12   08/28/26    jshimota    Applied master template v1.0.0 (def timeStamp(), return command signature updates, getTimestamp NPE safeguard).
 * v1.0.11   08/28/26    jshimota    Added lastBatteryReport timestamp attribute with NPE safeguards.
 * v1.0.10   08/28/26    jshimota    Fixed BigDecimal rounding compatibility, restored event return paths, and eliminated log doubling.
 * v1.0.9    08/28/26    jshimota    Applied master template, independent logging switches, and sendIfChanged deduplication.
 * v1.0.8    08/28/26    jshimota    Added comprehensive debug logging throughout parsing and battery calculation logic.
 * v1.0.7    08/28/26    jshimota    Enhanced cluster 0x0001 parsing to catch broader read attr formats and auto-calculate battery percentage from voltage.
 * v1.0.6    08/27/26    jshimota    Added battery voltage monitoring (0x0020) with low voltage warning logs at <= 2.9V.
 * v1.0.5    08/27/26    jshimota    Set software motion reset timer default to 0 (disabled).
 * v1.0.4    08/27/26    jshimota    Removed invalid IasZoneAttribute import class.
 * v1.0.3    08/27/26    jshimota    Set default check-in interval to 12 hours.
 * v1.0.2    08/27/26    jshimota    Updated check-in intervals to 1, 3, 6, 12, and 24 hours using Hubitat cron/native scheduling.
 * v1.0.1    08/27/26    jshimota    Fixed Hubitat 2.4 scheduler methods and enum type casting.
 * v1.0.0    08/27/26    jshimota    Initial release for eWeLink MS01 & Sonoff SNZB-03 motion sensors.
 **/

static String version() { return '1.0.27' }
def timeStamp() { return "2026/12/24 11:15 AM" }

import hubitat.zigbee.zcl.DataType

metadata {
    definition (
        name: "eWeLink MS01 Motion Sensor (Custom)", 
        namespace: "jshimota", 
        author: "James Shimota",
        importUrl: "https://raw.githubusercontent.com/jshimota/Hubitat/Drivers/ewelink_ms01_motion_sensor.groovy"
    ) {
        capability "MotionSensor"
        capability "Battery"
        capability "Configuration"
        capability "Refresh"
        capability "Sensor"

        // Attributes
        attribute "driverVersion", "string"
        attribute "batteryVoltage", "number"
        attribute "lastBatteryReport", "string"
        attribute "healthStatus", "enum", ["unknown", "offline", "online"]

        // Custom Commands
        command "resetDriver"
        command "updateFirmware"

        // Fingerprints for eWeLink MS01 & Sonoff variants
        fingerprint profileId: "0104", inClusters: "0000,0003,0001,0500,0020", outClusters: "0019", manufacturer: "eWeLink", model: "MS01", deviceJoinName: "eWeLink MS01 Motion Sensor (Custom)"
        fingerprint profileId: "0104", inClusters: "0000,0003,0500,0001", outClusters: "0003", manufacturer: "eWeLink", model: "MS01", deviceJoinName: "eWeLink MS01 Motion Sensor (Custom)"
        fingerprint profileId: "0104", inClusters: "0000,0003,0001,0500,0020", outClusters: "0019", manufacturer: "eWeLink", model: "MSO1", deviceJoinName: "eWeLink MS01 Motion Sensor (Custom)"
        fingerprint profileId: "0104", inClusters: "0000,0003,0001,0500,0020", outClusters: "0019", manufacturer: "Sonoff", model: "SNZB-03", deviceJoinName: "Sonoff SNZB-03 Motion Sensor"
    }

    preferences {
        input name: "motionResetTimer", type: "number", title: "Software Motion Reset (seconds)", description: "Auto-reset motion to inactive if sensor misses clear (0 to disable)", defaultValue: 0, required: true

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

// Standardized passive health monitoring for sleepy Zigbee end devices.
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

private void markDeviceCommunication() {
    state.lastDeviceCommunication = now()
    if (device.currentValue("healthStatus") != "online") {
        sendEvent(name: "healthStatus", value: "online", isStateChange: false, type: "physical")
        logInfo "Device communication restored; healthStatus is online."
    }
}

private void scheduleSleepyDeviceHealthWatchdog() {
    if (state.healthWatchdogMinute == null) {
        // Migrate the previous state name without changing this device's assigned minute.
        state.healthWatchdogMinute = state.healthCheckOffsetMinutes != null
            ? (state.healthCheckOffsetMinutes as Integer)
            : new Random().nextInt(60)
        state.remove("healthCheckOffsetMinutes")
        logDebug "Assigned randomized hourly watchdog minute: ${state.healthWatchdogMinute}."
    }
    int offsetMinutes = Math.max(0, Math.min(59, state.healthWatchdogMinute as Integer))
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
    } else {
        logTrace "Passive health watchdog: last communication ${String.format('%.2f', elapsedMs / 3600000.0)} hours ago; device remains ${device.currentValue('healthStatus') ?: 'unknown'}."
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

// Parse incoming Zigbee messages. Health is refreshed only after accepted payloads.
def parse(String description) {
    logDebug "Raw description -> ${description}"
    boolean accepted = false
    Map eventMap = [:]

    if (description?.startsWith("zone status")) {
        eventMap = parseIasZoneStatus(description)
        accepted = (eventMap != null)
    } else if (description?.startsWith("read attr") || description?.contains("cluster: 0001") || description?.contains("cluster: 0000")) {
        Map descMap = zigbee.parseDescriptionAsMap(description)
        logDebug "Parsed description map -> ${descMap}"
        if (descMap?.cluster == "0001") {
            if (descMap.attrId == "0021" && descMap.value != null) {
                logDebug "Processing battery percentage attribute (0x0021)"
                eventMap = parseBattery(descMap.value.toString(), getZclCommandId(descMap) == 0x0A)
                accepted = (eventMap != null)
            } else if (descMap.attrId == "0020" && descMap.value != null) {
                logDebug "Processing battery voltage attribute (0x0020)"
                eventMap = parseBatteryVoltage(descMap.value.toString(), getZclCommandId(descMap) == 0x0A)
                accepted = (eventMap != null)
            } else {
                logDebug "Cluster 0001 attribute ${descMap.attrId} ignored"
            }
        } else if (descMap?.cluster == "0000") {
            if (descMap.attrId in ["0001", "0002", "0009"] && descMap.value != null && descMap.value.toString().trim()) {
                unschedule("checkFirmwareResponseTimeout")
                logDebug "Processing Basic cluster firmware attribute (0x${descMap.attrId})"
                String fwVersion = descMap.value.toString()
                if (descMap.attrId in ["0001", "0002"] && fwVersion.matches("-?[0-9a-fA-F]+")) {
                    try { fwVersion = Integer.parseInt(fwVersion, 16).toString() } catch (Exception ignored) { }
                }
                logInfo "Device software build reported: ${fwVersion}"
                updateDataValue("softwareBuild", fwVersion)
                accepted = true
            }
        }
    } else if (description?.startsWith("enroll request")) {
        logDebug "Handling IAS enrollment request"
        List cmds = zigbee.enrollResponse()
        logDebug "Sending enroll response -> ${cmds}"
        return cmds
    } else {
        logDebug "Unhandled description pattern"
    }

    if (eventMap) sendIfChanged(eventMap)
    if (accepted) markDeviceCommunication()
    return []
}

// Handle IAS Zone Status (Motion events)
private Map parseIasZoneStatus(String description) {
    logDebug "parseIasZoneStatus(): Processing IAS status string -> ${description}"
    def zoneStatus = zigbee.parseZoneStatus(description)
    if (zoneStatus == null || zoneStatus.alarm1 == null) {
        logWarn "parseIasZoneStatus(): Unable to decode zone status; ignoring message."
        return null
    }
    boolean active = (zoneStatus.alarm1 as Boolean)
    Integer resetTimer = 0
    try { resetTimer = (motionResetTimer != null) ? Math.max(0, motionResetTimer as Integer) : 0 }
    catch (Exception ignored) { resetTimer = 0 }

    if (active) {
        if (resetTimer > 0) {
            logDebug "parseIasZoneStatus(): Motion active. Scheduling software reset in ${resetTimer} seconds"
            runIn(resetTimer, "resetMotionToInactive", [overwrite: true])
        }
        return [name: "motion", value: "active", descriptionText: "is active"]
    }
    logDebug "parseIasZoneStatus(): Motion inactive. Clearing software reset timers"
    unschedule("resetMotionToInactive")
    return [name: "motion", value: "inactive", descriptionText: "is inactive"]
}

// Update the shared battery-report timestamp once per short paired-report burst.
// The MS01 may report voltage and percentage as separate ZCL messages about one second apart.
private void markBatteryReport() {
    long currentTime = now()
    Long previousReport = state.lastBatteryReportUpdateMs as Long
    if (previousReport != null && (currentTime - previousReport) < 5000L) {
        logDebug "Battery report timestamp already updated for this report burst; suppressing duplicate timestamp event."
        return
    }

    state.lastBatteryReportUpdateMs = currentTime
    sendEvent(name: "lastBatteryReport", value: getTimestamp(), isStateChange: false)
}

// Parse Battery Percentage (0x0001 / 0x0021)
private Map parseBattery(String hexValue, Boolean isBatteryReport = false) {
    logDebug "parseBattery(): Raw hex -> ${hexValue}"
    Integer rawValue
    try {
        String raw = hexValue?.trim()
        if (!raw || !(raw ==~ /[0-9a-fA-F]{1,2}/)) throw new IllegalArgumentException("Invalid battery percentage payload")
        rawValue = Integer.parseInt(raw, 16)
    } catch (Exception e) {
        logWarn "parseBattery(): Ignoring invalid battery percentage '${hexValue}'."
        return null
    }
    // ZCL 0xFF is the invalid/unknown percentage sentinel; valid values are 0-200 half-percent units.
    if (rawValue == 0xFF || rawValue > 200) {
        logWarn "parseBattery(): Ignoring invalid battery percentage raw value 0x${hexValue}."
        return null
    }
    Integer pct = Math.round(rawValue / 2.0f)
    logDebug "parseBattery(): Computed battery percentage -> ${pct}%"
    if (isBatteryReport) {
        markBatteryReport()
    }
    return [name: "battery", value: pct, unit: "%", descriptionText: "battery is ${pct}%"]
}

// Parse Battery Raw Voltage (0x0001 / 0x0020)
private Map parseBatteryVoltage(String hexValue, Boolean isBatteryReport = false) {
    logDebug "parseBatteryVoltage(): Raw hex -> ${hexValue}"
    Integer rawValue
    try {
        String raw = hexValue?.trim()
        if (!raw || !(raw ==~ /[0-9a-fA-F]{1,2}/)) throw new IllegalArgumentException("Invalid battery voltage payload")
        rawValue = Integer.parseInt(raw, 16)
    } catch (Exception e) {
        logWarn "parseBatteryVoltage(): Ignoring invalid battery voltage '${hexValue}'."
        return null
    }
    if (rawValue == 0xFF) {
        logWarn "parseBatteryVoltage(): Ignoring invalid battery voltage raw value 0xFF."
        return null
    }
    BigDecimal voltage = BigDecimal.valueOf(rawValue / 10.0d).setScale(1, BigDecimal.ROUND_HALF_UP)
    logDebug "parseBatteryVoltage(): Measured voltage -> ${voltage}V"
    if (isBatteryReport) {
        markBatteryReport()
    }
    if (voltage <= 2.5) {
        logError "CRITICAL: Battery voltage severely low! Current voltage: ${voltage}V"
    } else if (voltage <= 2.6) {
        logWarn "Low battery voltage detected! Current voltage: ${voltage}V (Threshold: 2.6V)"
    }
    return [name: "batteryVoltage", value: voltage, unit: "V", descriptionText: "battery voltage is ${voltage}V"]
}

// Software motion reset timer callback
def resetMotionToInactive() {
    logInfo "Motion reset to inactive (timeout)"
    logDebug "resetMotionToInactive(): Timeout elapsed, emitting inactive event"
    sendIfChanged([name: "motion", value: "inactive", descriptionText: "motion set to inactive via timeout"])
}

/* =========================================================================================
   HUBITAT LIFECYCLE ROUTINES
   ========================================================================================= */

void installed() {
    checkAndLogVersionDemarcation()
    logInfo "Installing driver v${version()} (${timeStamp()})..."
    sendEvent(name: "healthStatus", value: "unknown")

    initialize(true)
}

void updated() {
    checkAndLogVersionDemarcation()
    logInfo "Updating preferences..."
    initialize(false)

    if ((motionResetTimer ?: 0).toInteger() <= 0) {
        logDebug "Software motion reset timer disabled. Unscheduling existing reset jobs."
        unschedule("resetMotionToInactive")
    }
}

def configure() {
    checkAndLogVersionDemarcation()
    logInfo "Configuring device..."

    // Ensure local driver state/watchdog are initialized, then configure the
    // device's supported battery reporting and retrieve its current attributes.
    initialize(false)

    List<String> cmds = []
    cmds += zigbee.configureReporting(0x0001, 0x0020, DataType.UINT8, 30, 86400, 0x01)
    cmds += zigbee.configureReporting(0x0001, 0x0021, DataType.UINT8, 30, 86400, 0x01)
    cmds += zigbee.readAttribute(0x0001, 0x0020)
    cmds += zigbee.readAttribute(0x0001, 0x0021)
    cmds += zigbee.readAttribute(0x0000, 0x0001)
    cmds += zigbee.readAttribute(0x0000, 0x0002)
    cmds += zigbee.readAttribute(0x0000, 0x0009)

    logDebug "configure() sending Zigbee configuration and initial attribute reads -> ${cmds}"
    return cmds
}

def refresh() {
    // Refresh is intentionally read-only: request all current attributes without
    // rebuilding schedules, reconfiguring reporting, or changing lifecycle state.
    logDebug "Executing refresh(): requesting current battery and firmware attributes."
    List<String> cmds = []
    cmds += zigbee.readAttribute(0x0001, 0x0020)
    cmds += zigbee.readAttribute(0x0001, 0x0021)
    cmds += zigbee.readAttribute(0x0000, 0x0001)
    cmds += zigbee.readAttribute(0x0000, 0x0002)
    cmds += zigbee.readAttribute(0x0000, 0x0009)
    logDebug "refresh(): Generated Zigbee read commands -> ${cmds}"
    return cmds
}

List<String> updateFirmware() {
    logInfo "Checking for firmware updates..."
    runIn(10, "checkFirmwareResponseTimeout")

    List<String> cmds = []
    cmds += zigbee.readAttribute(0x0000, 0x0001)
    cmds += zigbee.readAttribute(0x0000, 0x0002)
    cmds += zigbee.readAttribute(0x0000, 0x0009)
    cmds += zigbee.updateFirmware()
    return cmds
}

void checkFirmwareResponseTimeout() {
    if (!device.getDataValue("softwareBuild")) {
        logWarn "No firmware response received from device (device sleeping or OTA image unavailable)."
    } else {
        logInfo "Firmware check complete. Current recorded build: ${device.getDataValue('softwareBuild')}"
    }
}

private void initialize(Boolean isInstall = false) {
    state.lastInitializedVersion = version()

    // initialize() is the single owner of the driverVersion event. Its callers
    // must not emit a second copy.
    sendEvent(name: "driverVersion", value: version(), isStateChange: true)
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
        logInfo "Debug logging active. Automatic turn-off scheduled."
        runIn(1800, "disableDebugLogging")
    }
}

/* =========================================================================================
   MASTER UTILITY ROUTINES & LOGGING ENGINE
   ========================================================================================= */

void disableDebugLogging() {
    if (getSettingBool("logDebugEnable", false)) {
        logWarn "30 minutes have elapsed. Automatically disabling debug logging."
        device.updateSetting("logDebugEnable", [type: "bool", value: false])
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

    final String descriptionText = "${device.displayName} - ${attribute} was set to ${value}${unit ?: ''}"
    logInfo descriptionText
    sendEvent(name: attribute, value: value, unit: unit, type: type, descriptionText: descriptionText)
}

private void sendIfChanged(Map args) {
    if (!args || !args.name) return

    String nameStr = args.name as String
    String oldVal = device.currentValue(nameStr)?.toString()
    String newVal = args.value != null ? args.value.toString() : ""

    if (oldVal != newVal) {
        String desc = args.descriptionText ?: "${nameStr} set to ${args.value}"
        Map eventMap = [
            name: nameStr, 
            value: args.value, 
            descriptionText: desc
        ]
        if (args.unit) eventMap.unit = args.unit
        if (args.type) eventMap.type = args.type
        if (args.isStateChange != null) eventMap.isStateChange = args.isStateChange

        sendEvent(eventMap)
        logInfo "${desc}"
        logDebug "Event triggered: ${nameStr} -> ${args.value}"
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