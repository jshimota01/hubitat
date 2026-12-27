/**
 * Driver Name: Samjin Motion Sensor Enhanced (Custom)
 * Platform: Hubitat Elevation
 * Category: Motion / Environmental
 * Author: James Shimota
 * Namespace: jshimota
 * Supported Device:
 *   - Samjin / motion (SmartThings motion sensor)
 *
 * Device identity is intentionally restricted to the Samjin motion sensor.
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
 * Purpose:
 *   Dedicated Hubitat driver for the Samjin SmartThings motion sensor.
 *
 * Features:
 *   - Motion detection with configurable software inactive timeout.
 *   - Temperature reporting with optional offset and enable/disable control.
 *   - Samjin-specific battery percentage decoding from Power Configuration
 *     attribute 0x0021; no inferred voltage or generic voltage curve.
 *   - Separate unsolicited battery-report timestamp from requested read data.
 *   - JAS Sleepy passive health monitoring; no Ping or active health polling.
 *   - Template-standardized logging and duplicate-suppressed state events.
 *
 * Setup:
 *   1. Assign this driver to the Samjin / motion device.
 *   2. Save preferences; the driver configures supported reporting.
 *   3. Battery percentage is derived from the Samjin-reported raw percentage.
 *   4. Passive health changes to offline after 24.5 hours without valid
 *      incoming device communication, evaluated on a randomized hourly scan.
 *
 * Changelog:
 *   v1.9.3  12/24/26  jshimota  Standardize five independent logging controls and centralized logging; add template sendIfChanged() duplicate suppression to state events; keep battery-report timestamps quiet; add version demarcation.
 *   v1.9.2  12/24/26  jshimota  Remove LQI, RSSI, and derived routeHealth attributes and processing; retain only device functions and JAS Sleepy health.
 *   v1.9.1  12/24/26  jshimota  Add temperatureText attribute synchronized with temperature and expose Hubitat Zigbee OTA updateFirmware command.
 *   v1.9.0  12/24/26  jshimota  Restrict support to Samjin / motion; replace incorrect voltage-based battery handling with Samjin attribute 0x0021 percentage conversion; distinguish unsolicited battery reports from read responses; integrate JAS Sleepy passive health monitor; remove Health Check/Ping and battery interval preference; preserve motion, temperature, and signal reporting.
 *   Changes in 1.8.1:
 *   - Fixed missing Protocol import and corrected sendZigbeeCommands execution
 *   - Optimized temperature events to avoid database bloating (removed forced isStateChange on periodic reports)
 *   - Throttled redundant LQI/RSSI event emissions
 *
 *   Changes in 1.8.0:
 *   - Gemini bug fix on duplicate active trigger in logs
 *
 *   Changes in 1.7.9:
 *   - Gemini modernization caught errors abd bugs.
 *
 *   Changes in 1.7.8:
 *   - Updated battery voltage curve for CR2 lithium chemistry
 *     Previous curve was tuned for CR2450/CR2477 coin cells — incorrect for these devices
 *     New curve reflects CR2 discharge profile: 3.0V fresh, ~2.8V plateau, 2.0V cutoff
 *     Steeper end-of-life drop below 2.5V matches CR2 real-world behavior
 *   - Default battery reporting interval changed from 60 to 240 minutes
 *     Reduces overly frequent reporting that caused Battery Monitor drain outlier rejection
 *     Existing installs are unaffected — only applies on fresh install
 *
 *   Changes in 1.7.7:
 *   - configure() now only fires when enableTemp or batteryReportMinutes change —
 *     not on every updated() save, which could interrupt the device reporting cycle
 *   - Toggling enableTemp off sends a null temperature event with isStateChange: true
 *     so dashboards and apps see the attribute clear immediately
 *   - Toggling enableTemp on calls configure() + refresh() so temperature populates
 *     immediately without waiting for the next natural device report
 *   - batteryVoltage event now only fires on change, consistent with battery %
 *   - Removed presenceTimeoutCheck() stub — safe to drop now that all devices
 *     running v1.7.4 will have saved preferences and cleared the stale timer
 *
 *   Changes in 1.7.6:
 *   - Removed presence detection — was causing interference with device reporting
 *     due to aggressive runIn() scheduling on every parse event
 *   - Removed lastCheckin attribute — redundant with Hubitat built-in Last Activity
 *   - Removed zigbeeHealth and missedCheckins — were presence-driven, no data source
 *   - Tightened battery voltage curve to 5% increments for cleaner reporting
 *   - Temperature events fully suppressed (no log, no event) when enableTemp is off
 *   - Fixed driverVersion() returning "1.7.5" (was mismatched with header)
 *   - Added isStateChange: true to temperature sendEvent so repeated identical
 *     readings are still logged — prevents gaps in home page temperature graphs
 *
 *   Historical entries older than v1.7.6 were not present in the supplied
 *   v1.8.1 source and have therefore not been reconstructed or invented.
 **/

import hubitat.zigbee.clusters.iaszone.ZoneStatus
import hubitat.zigbee.zcl.DataType
import hubitat.device.Protocol
import hubitat.device.HubMultiAction

static String version() { return '1.9.3' }
def driverVersion() { return version() }
def timeStamp() { return "2026/12/24" }

metadata {
    definition(
        name: "Samjin Motion Sensor Enhanced (Custom)",
        namespace: "jshimota",
        author: "James Shimota"
    ) {
        capability "Battery"
        capability "Configuration"
        capability "MotionSensor"
        capability "Initialize"
        capability "Refresh"
        capability "Sensor"
        capability "TemperatureMeasurement"

        attribute "healthStatus", "enum", ["unknown", "offline", "online"]
        attribute "driverVersion", "string"
        attribute "lastBatteryReport", "string"
        attribute "temperatureText", "string"

        command "updateFirmware"

        fingerprint inClusters: "0000,0001,0003,0020,0402,0500", model: "motion", manufacturer: "Samjin"
    }

    preferences {
        input name: "motionReset", type: "number", title: "Motion Reset Time (seconds)", defaultValue: 30
        input name: "enableTemp", type: "bool", title: "Enable Temperature Reporting", defaultValue: true
        input name: "tempAdj", type: "decimal", title: "Temperature Offset", defaultValue: 0
        // Independent Logging Switches — BASIC RAW DRIVER TEMPLATE v1.0.13
        input name: "logInfoEnable", type: "bool", title: "Logging - Enable Info Logging", description: "Enable to output normal activity to log<br>Default: <b>On</b>", defaultValue: true, required: true
        input name: "logErrorEnable", type: "bool", title: "Logging - Enable Error Logging", description: "Enable to output error activity to log<br>Default: <b>On</b>", defaultValue: true, required: true
        input name: "logWarnEnable", type: "bool", title: "Logging - Enable Warning Logging", description: "Enable to output warning activity to log<br>Default: <b>On</b>", defaultValue: true, required: true
        input name: "logDebugEnable", type: "bool", title: "Logging - Enable Debug Logging", description: "Enable to output debugging activity to log<br>Default: <b>Off</b><br>(Automatically disabled after 30 minutes when enabled at install)", defaultValue: false, required: true
        input name: "logTraceEnable", type: "bool", title: "Logging - Enable Trace Logging", description: "Enable to output tracing activity to log<br>Default: <b>Off</b>", defaultValue: false, required: true
    }
}

// ============================================================
// TEMPLATE VERSION DEMARCATION
// ============================================================

private void checkAndLogVersionDemarcation() {
    String currentVersion = version()
    if (state.driverVersion != currentVersion) {
        logTrace "=================== DRIVER VERSION UPDATE: v${currentVersion} (${timeStamp()}) ==================="
        state.driverVersion = currentVersion
        sendIfChanged("driverVersion", currentVersion, null, "debug")
    }
}

// ============================================================
// LIFECYCLE
// ============================================================

def installed() {
    checkAndLogVersionDemarcation()
    logInfo "Installing driver v${version()} (${timeStamp()})."
    device.updateSetting("logDebugEnable", [type: "bool", value: true])
    logInfo "Debug logging enabled for 30 minutes."
    runIn(1800, "disableDebugLogging")
    initialize()
}

def initialize() {
    initializeSleepyDeviceHealth(false)
    runIn(2, "configure")
    runIn(7, "refresh")
}

def updated() {
    checkAndLogVersionDemarcation()
    logInfo "Preferences updated."
    unschedule("motionInactive")
    scheduleDebugAutoOff()

    // Remove obsolete attributes from earlier generalized/presence versions.
    ["presence", "lastCheckin", "checkinInterval", "presenceTimeout",
     "missedCheckins", "zigbeeHealth", "batteryVoltage"].each { attr ->
        device.deleteCurrentState(attr)
    }
    ["lastCheckin", "checkinHistory", "avgCheckin", "missed",
     "lastVolt", "prevBatteryReportMinutes"].each { key ->
        state.remove(key)
    }

    Boolean previousTemp = state.prevEnableTemp
    Boolean tempChanged = (previousTemp != null && previousTemp != (enableTemp == true))
    Boolean firstSave = (previousTemp == null)

    initializeSleepyDeviceHealth(false)

    if (firstSave || tempChanged) {
        configure()
    }

    if (tempChanged) {
        if (enableTemp) {
            logInfo "Temperature reporting enabled; refreshing temperature."
            runIn(2, "refresh")
        } else {
            logInfo "Temperature reporting disabled; clearing temperature attribute."
            sendIfChanged("temperature", null, null, "debug",
                          "temperature", "Temperature reporting disabled; temperature cleared.")
            sendIfChanged("temperatureText", null, null, "debug",
                          "temperatureText", "Temperature text cleared because reporting is disabled.")
        }
    }

    state.prevEnableTemp = (enableTemp == true)
}

def configure() {
    logInfo "Configuring Samjin motion sensor reporting."

    List cmds = []
    // Samjin reports battery percentage in attribute 0x0021, not voltage 0x0020.
    // Six-hour maximum is the established Samjin reporting configuration.
    cmds += zigbee.configureReporting(0x0001, 0x0021, DataType.UINT8, 30, 21600, 0x10)

    if (enableTemp) {
        cmds += zigbee.temperatureConfig(30, 1800)
    }

    cmds += zigbee.enrollResponse()
    sendZigbeeCommands(cmds)
}

def refresh() {
    List cmds = []
    cmds += zigbee.readAttribute(0x0001, 0x0021) // Samjin battery percentage
    cmds += zigbee.readAttribute(0x0500, 0x0002) // IAS Zone status
    if (enableTemp) {
        cmds += zigbee.readAttribute(0x0402, 0x0000)
    }
    sendZigbeeCommands(cmds)
}

// ============================================================
// JAS SLEEPY PASSIVE HEALTH MONITOR
// ============================================================

private void initializeSleepyDeviceHealth(Boolean isInstall = false) {
    if (device.currentValue("healthStatus") == null) {
        sendIfChanged("healthStatus", "unknown", null, "debug")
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
        // Quiet refresh: update Hubitat Last Activity without event-log noise.
        sendEvent(name: "healthStatus", value: "online", isStateChange: false,
                  type: "physical", descriptionText: "${device.displayName} healthStatus online")
        logDebug "Device communication restored; healthStatus is online."
    }
}

private void scheduleSleepyDeviceHealthWatchdog() {
    if (state.healthCheckOffsetMinutes == null) {
        state.healthCheckOffsetMinutes = new Random().nextInt(60)
        logDebug "Assigned randomized hourly health-check offset: minute ${state.healthCheckOffsetMinutes}."
    }

    int offsetMinutes = Math.max(0, Math.min(59, state.healthCheckOffsetMinutes as Integer))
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
            sendIfChanged("healthStatus", "offline", null, "warn",
                          "healthStatus", "No valid device communication for 24.5 hours; healthStatus is offline.")
        }
    } else {
        logTrace "Passive health watchdog: last communication ${String.format('%.2f', elapsedMs / 3600000.0)} hours ago; device remains ${device.currentValue('healthStatus') ?: 'unknown'}."
    }
}

// ============================================================
// TEMPLATE-STANDARDIZED LOGGING ENGINE
// ============================================================

private void scheduleDebugAutoOff() {
    unschedule("disableDebugLogging")
    if (getSettingBool("logDebugEnable", false)) {
        logWarn "Debug logging enabled; will automatically turn off in 30 minutes."
        runIn(1800, "disableDebugLogging")
    }
}

void disableDebugLogging() {
    if (getSettingBool("logDebugEnable", false)) {
        logWarn "30 minutes have elapsed. Automatically disabling debug logging."
        device.updateSetting("logDebugEnable", [type: "bool", value: false])
    }
}

private void logMessage(String level, String message) {
    String lowerLevel = level?.toLowerCase() ?: "info"
    String deviceName = device.displayName ?: "Device Driver"
    String settingKey = "log${lowerLevel.capitalize()}Enable"
    Boolean defaultEnabled = (lowerLevel in ["info", "warn", "error"])
    if (getSettingBool(settingKey, defaultEnabled)) {
        log."${lowerLevel}" "${deviceName}: ${message}"
    }
}

private void logInfo(String message)  { logMessage("info", message) }
private void logDebug(String message) { logMessage("debug", message) }
private void logTrace(String message) { logMessage("trace", message) }
private void logWarn(String message)  { logMessage("warn", message) }
private void logError(String message) { logMessage("error", message) }

private Boolean getSettingBool(String key, Boolean defaultValue = false) {
    return settings[key] != null ? settings[key] as Boolean : defaultValue
}

// ============================================================
// PARSE
// ============================================================

// PARSE
// ============================================================

def parse(String description) {
    if (!description) return

    Map descMap = zigbee.parseDescriptionAsMap(description)

    logDebug "parse description=${description}; descMap=${descMap}"

    // Battery percentage: accept Report Attributes (0x0A) and Read Attributes
    // Response (0x01). Both are real communication; only 0x0A updates the
    // lastBatteryReport occurrence attribute.
    if (descMap?.clusterInt == 0x0001 && descMap?.attrInt == 0x0021 && descMap?.value != null) {
        Integer commandId = getZclCommandId(descMap)
        if (commandId in [0x0A, 0x01]) {
            Integer rawValue = parseHexInteger(descMap.value)
            if (rawValue != null) {
                Integer percentage = calculateSamjinBattery(rawValue)
                markDeviceCommunication()
                sendIfChanged("battery", percentage, "%", "info", "Battery",
                              "Battery ${percentage}% (Samjin raw value ${rawValue}).")

                if (commandId == 0x0A) {
                    String reportAt = new Date().format("yyyy-MM-dd HH:mm:ss", location.timeZone)
                    // Occurrence timestamp: update on every unsolicited report,
                    // without ordinary event-log noise or duplicate suppression.
                    sendEvent(name: "lastBatteryReport", value: reportAt,
                              displayed: false, isStateChange: false,
                              descriptionText: "Unsolicited battery report received at ${reportAt}")
                    logDebug "Unsolicited battery Report Attributes received."
                } else {
                    logDebug "Battery Read Attributes Response received; measurement updated without changing lastBatteryReport."
                }
            } else {
                logWarn "Could not decode Samjin battery attribute 0x0021 value '${descMap.value}'."
            }
            return
        } else {
            logTrace "Ignoring Samjin battery attribute 0x0021 with unrecognized ZCL command ${commandId}."
        }
    }

    // IAS Zone motion status. Any valid Zone Status message is genuine
    // device communication, including the hardware inactive status.
    if (description.startsWith("zone status")) {
        ZoneStatus zoneStatus = zigbee.parseZoneStatus(description)
        if (zoneStatus != null) {
            markDeviceCommunication()
            processMotion(zoneStatus)
        }
        return
    }

    // Some Hubitat firmware versions expose IAS Zone status in descMap form.
    if (descMap?.clusterInt == 0x0500 && descMap?.attrInt == 0x0002 && descMap?.value != null) {
        try {
            ZoneStatus zoneStatus = new ZoneStatus(parseHexInteger(descMap.value) ?: 0)
            markDeviceCommunication()
            processMotion(zoneStatus)
        } catch (Exception e) {
            logDebug "Could not decode IAS Zone status: ${e.message}"
        }
        return
    }

    def event = zigbee.getEvent(description)
    if (!event) return

    if (event.name == "temperature") {
        if (!enableTemp) return

        Double offset = (tempAdj ?: 0) as Double
        BigDecimal adjusted = (event.value as BigDecimal) + offset
        Double temperatureValue = adjusted.setScale(2, BigDecimal.ROUND_HALF_UP).doubleValue()

        // A valid temperature packet is genuine communication even if the
        // numeric temperature is unchanged and no new state event is needed.
        markDeviceCommunication()

        String temperatureUnit = event.unit?.toString() ?: (location.temperatureScale ?: "F")
        String temperatureDisplay = String.format(java.util.Locale.US, "%.1f °%s",
                                                   temperatureValue, temperatureUnit)
        sendIfChanged("temperature", temperatureValue, temperatureUnit, "info",
                      "Temperature", "Temperature ${temperatureDisplay}.")
        sendIfChanged("temperatureText", temperatureDisplay, null, "debug",
                      "Temperature Text", "Temperature Text ${temperatureDisplay}.", false)
    }
}

private Integer getZclCommandId(Map descMap) {
    if (descMap?.commandInt != null) {
        try { return descMap.commandInt as Integer } catch (ignored) {}
    }
    String command = descMap?.command?.toString()
    if (!command) return null
    try { return Integer.parseInt(command, 16) } catch (ignored) { return null }
}

private Integer parseHexInteger(Object value) {
    if (value == null) return null
    String text = value.toString().trim()
    if (!text) return null
    try {
        if (text ==~ /(?i)[0-9a-f]+/) return Integer.parseInt(text, 16)
        return text.toInteger()
    } catch (ignored) {
        return null
    }
}

/**
 * Samjin's SmartThings motion sensor reports battery percentage remaining in
 * Power Configuration attribute 0x0021. Samjin's published/stock conversion:
 *
 * rawPercentage = rawValue - (200 - rawValue) / 2
 * percentage = round(rawPercentage / 2), clamped to 0..100.
 *
 * This is a manufacturer-specific correction, not a voltage estimate.
 */
private Integer calculateSamjinBattery(Integer rawValue) {
    BigDecimal rawPercentage = rawValue - (200 - rawValue) / 2.0G
    Integer percentage = Math.round(rawPercentage / 2.0G) as Integer
    return Math.max(0, Math.min(100, percentage))
}

// ============================================================
// MOTION
// ============================================================

def processMotion(ZoneStatus status) {
    if (status.isAlarm1Set()) {
        unschedule("motionInactive")

        if (device.currentValue("motion") != "active") {
            sendIfChanged("motion", "active", null, "info", "Motion", "Motion active.")
        } else {
            logDebug "Motion is already active; suppressing duplicate event."
        }

        Integer resetTime = (motionReset ?: 30).toString().toInteger()
        if (resetTime > 0) runIn(resetTime, "motionInactive")
    } else {
        if (getSettingBool("logDebugEnable", false)) {
            logDebug "Hardware inactive received; honoring motionReset timer (${motionReset ?: 30}s)."
        }
    }
}

def motionInactive() {
    sendIfChanged("motion", "inactive", null, "info", "Motion", "Motion inactive.")
}

// ============================================================
// TEMPLATE-STANDARDIZED EVENT UTILITIES
// ============================================================

private void sendIfChanged(final String attribute, final Object value,
                           final String unit = null, final String logLevel = "info",
                           final String customLabel = null,
                           final String customLogMessage = null,
                           final Boolean displayed = true) {
    final String valueString = value?.toString()
    final String currentValue = device.currentValue(attribute)?.toString()
    if (currentValue == valueString) {
        logDebug "sendIfChanged(): Suppressed duplicate ${attribute} event (${valueString})"
        return
    }
    final String lastValue = state["last_${attribute}"]?.toString()
    if (lastValue == valueString) {
        logDebug "sendIfChanged(): Suppressed identical state ${attribute} (${valueString})"
        return
    }
    state["last_${attribute}"] = valueString
    final String label = customLabel ?: attribute
    final String logText = customLogMessage ?: "${label} now ${value}${unit ? ' ' + unit : ''}"
    logMessage(logLevel, logText)
    sendEvent(name: attribute, value: value, unit: unit, displayed: displayed,
              isStateChange: true, descriptionText: "${device.displayName} ${logText}")
}

private void updateAttribute(final String attribute, final Object value,
                             final String unit = null, final String type = null) {
    final String currentValue = device.currentValue(attribute)?.toString()
    if (currentValue == value?.toString()) return
    String descriptionText = "${device.displayName} - ${attribute} was set to ${value}${unit ?: ''}"
    logInfo descriptionText
    sendEvent(name: attribute, value: value, unit: unit, type: type,
              descriptionText: descriptionText)
}

// ============================================================
// ZIGBEE OTA FIRMWARE UPDATE
// ============================================================

/**
 * Requests a Hubitat-hosted Zigbee OTA image check for this device.
 * The device must be awake to receive/respond; Hubitat only offers an update
 * when a matching firmware image is available in its OTA repository.
 */
List updateFirmware() {
    logInfo "Checking for available Zigbee firmware updates."
    return zigbee.updateFirmware()
}

// ============================================================
// ZIGBEE SEND
// ============================================================

void sendZigbeeCommands(List cmds) {
    if (!cmds) return
    sendHubCommand(new HubMultiAction(delayBetween(cmds, 200), Protocol.ZIGBEE))
}
