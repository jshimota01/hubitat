/**
 * Third Reality Temperature & Humidity Sensor wo/Display (Custom)
 * Third Reality Zigbee 3.0 Device Model 3RTHS0224Z (No Display Model)
 * Device Driver for Hubitat Elevation
 *
 * Purpose:
 * Purpose-built custom driver for the Third Reality Temperature & Humidity Sensor (3RTHS0224Z).
 * Implements driver-side delta filtering and software offset calibration to eliminate
 * excessive log chatter and unsolicited Zigbee report spam while providing high-resolution
 * tile visualization attributes and standardized passive sleepy-device health monitoring and battery-report tracking.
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
  * v1.1.24   12/21/26    jshimota    Replaced legacy check-in watchdog with standardized sleepy-device health monitoring; separated valid communication from battery-report tracking.
  * v1.1.23   12/21/26    jshimota    Hardened temperature, humidity, and battery input validation; enforced integer humidity offsets; corrected offset-change event handling and temperature delta preference range.
  * v1.1.22   12/19/26    jshimota    Standardized event descriptions to prevent duplicate device labels; retained temperature/humidity delta filtering and info/trace separation.
 * v1.1.21   09/23/26   jshimota    Replaced active polling health check with passive activity watchdog in checkIn() and added lastActivity attribute.
 * v1.1.20   09/23/26   jshimota    Cleaned up event description phrasing to eliminate duplicate device name logging and changed log output text to 'temperature/humidity now <value>'.
 * v1.1.19   09/19/26   jshimota    Moved raw numeric temperature/humidity attribute event logs to trace level; preserved temp/humidity text logs as info level.
 * v1.18     09/14/26   jshimota    Optimized healthStatus emissions to use isStateChange: false to refresh lastActivity without event history log clutter.
 * v1.0.17   09/05/26   jshimota    Cleaned up updateFirmware log message to standard Hubitat API conventions.
 * v1.0.16   09/05/26   jshimota    Reordered humidity processing math (raw offset -> round), and replaced forceNextEvent state flags with last_ value state invalidation on preference updates to let standard delta processing handle offset changes seamlessly.
 * v1.0.15   09/05/26   jshimota    Hardened getSettingInteger with BigDecimal half-up rounding conversion and updated preference descriptions to clearly state integer enforcement for humidity fields.
 * v1.0.14   09/05/26   jshimota    Updated humidityOffset preference type to integer number input to align with standard Hubitat RelativeHumidityMeasurement conventions.
 * v1.0.13   09/05/26   jshimota    Fixed decimal range UI validation bug by changing endpoints to integers (-10..10 and 0..10), enforced minDelta >= 0.1 in code, added forced next event state flags on preference offset changes, restored COMMAND_TIMEOUT to 20s, and isolated initialize() unschedule logic.
 * v1.0.12   09/05/26   jshimota    Updated header comments, metadata name to wo/Display, and importUrl to third_reality_temp-humidity_sensor_wo-display_custom path.
 * v1.0.11   09/05/26   jshimota    Fixed NullPointerException in logMessage by replacing dynamic capitalize() with explicit string switch mapping for setting keys, resolving trace logging crashes in updated() and parse().
 * v1.0.10   09/05/26   jshimota    Expanded tempDelta range boundary (0.1 to 10.0) to fix input validation rejection and dynamically format description text according to hub location scale.
 * v1.0.09   09/05/26   jshimota    Restored COMMAND_TIMEOUT to 2 seconds for crisp health check timeout evaluations during normal scheduled execution.
 * v1.0.08   09/05/26   jshimota    Expanded health check command timeout guard to 30 seconds for stacked sleepy end device requests and ensured assertDeviceOnline() auto-recovers offline states on any valid sensor payload.
 * v1.0.07   09/05/26   jshimota    Updated naming and importUrl path from Sensor Lite to Third Reality Temperature & Humidity Sensor (Custom).
 * v1.0.06   09/05/26   jshimota    Fixed health check timeout cancellation bug by isolating unschedule to basic cluster 0x0000 response, allowed valid sensor traffic to assert online status for sleepy devices, corrected naming to Sensor Lite (3RTHS0224Z), and documented OTA as experimental.
 * v1.0.05   09/05/26   jshimota    Isolated cluster 0x0001 reporting configuration strictly to Battery Percentage (0x0021) to purge leftover 0x86 status traces, verified humidity parsing, space-separated temperatureText, and delta filtering.
 * v1.0.04   09/05/26   jshimota    Fixed MissingMethodException in parseHumidityCluster by enforcing explicit BigDecimal types on math operations, added space separator in temperatureText ("X °F"), and added timeout unschedule guard on all valid responses.
 * v1.0.03   09/05/26   jshimota    Removed unsupported battery voltage attribute (0x0020) reporting request to fix Zigbee 0x86 error and expanded health check timeout guard to 20s for sleepy end devices.
 * v1.0.02   09/05/26   jshimota    Synchronized driver naming and versioning baseline for Third Reality Temp & Humidity Sensor w/Display (Custom).
 * v1.0.01   09/05/26   jshimota    revamped naming device and driver
 * v1.0.00   09/05/26   jshimota    Initial purpose-built release for 3RTHS0224Z model featuring driver-side delta filtering, software offset calibration, custom tile formatting, and phase-anchored health monitoring.
**/

static String version() { return '1.1.24' }
def timeStamp() { return "2026/12/21 01:00 PM" }

import groovy.transform.Field
import hubitat.zigbee.zcl.DataType
import java.math.RoundingMode

metadata {
    definition(
        name: "Third Reality Temperature & Humidity Sensor wo/Display (Custom)",
        namespace: "jshimota", 
        author: "James Shimota",
        importUrl: "https://raw.githubusercontent.com/jshimota01/hubitat/main/Drivers/third_reality_temp-humidity_sensor_wo-display_custom/third_reality_temp-humidity_sensor_wo-display_custom.groovy"
    ) {
        capability "Battery"
        capability "Configuration"
        capability "RelativeHumidityMeasurement"
        capability "Refresh"
        capability "Sensor"
        capability "TemperatureMeasurement"

        command "updateFirmware"
        command "resetDriver"

        attribute "lastBatteryReport", "string"
        attribute "healthStatus", "enum", ["unknown", "offline", "online"]
        attribute "temperatureText", "string"
        attribute "humidityText", "string"

        fingerprint profileId: "0104", endpointId: "01", inClusters: "0000,0001,0003,0020,0402,0405", outClusters: "0019", model: "3RTHS0224Z", manufacturer: "Third Reality", controllerType: "ZGB"
        fingerprint profileId: "0104", endpointId: "01", inClusters: "0000,0001,0003,0020,0402,0405", outClusters: "0019", model: "3RTHS0224Z", manufacturer: "Third Reality, Inc", controllerType: "ZGB"
    }

    preferences {
        String tempUnit = location.temperatureScale ?: "F"
        
        // Temperature Settings (Decimal)
        input name: "tempOffset", type: "decimal", title: "<b>Temperature Offset</b>", description: "<i>Adjust temperature reading (-10.0 to +10.0 °${tempUnit}).</i>", range: "-10..10", defaultValue: 0.0
        input name: "tempDelta", type: "decimal", title: "<b>Temperature Minimum Change Delta</b>", description: "<i>Minimum temperature change required to emit an event (0.1 to 10.0 °${tempUnit}). Evaluated on rounded 1-decimal value.</i>", range: "0.1..10", defaultValue: 0.2

        // Humidity Settings (Integer Enforced)
        input name: "humidityOffset", type: "number", title: "<b>Humidity Offset</b>", description: "<i>Adjust relative humidity reading (-20 to +20 %). Integers only; decimals will be rounded.</i>", range: "-20..20", defaultValue: 0
        input name: "humidityDelta", type: "number", title: "<b>Humidity Minimum Change Delta</b>", description: "<i>Minimum humidity % change required to emit an event (1 to 10 %). Integers only; decimals will be rounded.</i>", range: "1..10", defaultValue: 1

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
   STANDARDIZED SLEEPY-DEVICE HEALTH MONITOR
   ========================================================================================= */

private void initializeSleepyDeviceHealth(Boolean isInstall = false) {
    if (device.currentValue("healthStatus") == null) {
        sendEvent(name: "healthStatus", value: "unknown")
    }

    // Establish a baseline only when missing; normal updates preserve it.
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
            sendEvent(name: "healthStatus", value: "offline", type: "digital")
            logWarn "No valid device communication for 24.5 hours; healthStatus is offline."
        }
    } else {
        logTrace "Passive health watchdog: last communication ${String.format('%.2f', elapsedMs / 3600000.0)} hours ago; device remains ${device.currentValue('healthStatus') ?: 'unknown'}."
    }
}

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

// NPE-Safe BigDecimal Preference Conversion Helper
private BigDecimal getSettingBigDecimal(String key, BigDecimal defaultVal = 0.0G) {
    Object val = settings[key]
    if (val == null) return defaultVal
    try {
        return new BigDecimal(val.toString())
    } catch (Exception e) {
        logWarn "Failed to parse numerical preference [${key}]: ${val}"
        return defaultVal
    }
}

// NPE- and Decimal-Safe Integer Preference Conversion Helper
private Integer getSettingInteger(String key, Integer defaultVal = 0) {
    Object val = settings[key]
    if (val == null) return defaultVal
    try {
        return new BigDecimal(val.toString()).setScale(0, RoundingMode.HALF_UP).intValue()
    } catch (Exception e) {
        logWarn "Failed to parse integer preference [${key}]: ${val}"
        return defaultVal
    }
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
    logInfo "Preferences updated"

    BigDecimal currentTempOffset = getSettingBigDecimal("tempOffset", 0.0G)
    Integer currentHumidityOffset = getSettingInteger("humidityOffset", 0)

    if (state.lastTempOffset != currentTempOffset) {
        state.remove("last_temperature")
        state.remove("lastTime_temperature")
        state.forceNext_temperature = true
        state.lastTempOffset = currentTempOffset
    }

    if (state.lastHumidityOffset != currentHumidityOffset) {
        state.remove("last_humidity")
        state.remove("lastTime_humidity")
        state.forceNext_humidity = true
        state.lastHumidityOffset = currentHumidityOffset
    }

    initialize(false)
    runIn(1, "configure")
}

List<String> configure() {
    checkAndLogVersionDemarcation()
    logInfo "Configuring device reporting intervals..."

    initializeSleepyDeviceHealth(false)

    List<String> cmds = []
    cmds += zigbee.configureReporting(0x0402, 0x0000, DataType.INT16, 10, 3600, 10, [:], DELAY_MS)
    cmds += zigbee.configureReporting(0x0405, 0x0000, DataType.UINT16, 10, 3600, 100, [:], DELAY_MS)
    cmds += zigbee.configureReporting(0x0001, 0x0021, DataType.UINT8, 300, 21600, 2, [:], DELAY_MS)

    runIn(5, "refresh")
    return cmds
}

private void initialize(Boolean isInstall = false) {
    checkAndLogVersionDemarcation()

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
        runIn(1800, "disableDebugLogging", [overwrite: false])
    }
}

/* =========================================================================================
   ZIGBEE MESSAGE PARSING & SENSOR PROCESSING
   ========================================================================================= */

List<String> refresh() {
    logDebug "Executing refresh()..."
    List<String> cmds = []

    cmds += zigbee.readAttribute(0x0402, 0x0000, [:], DELAY_MS)
    cmds += zigbee.readAttribute(0x0405, 0x0000, [:], DELAY_MS)
    cmds += zigbee.readAttribute(0x0001, 0x0021, [:], DELAY_MS)
    cmds += zigbee.readAttribute(zigbee.BASIC_CLUSTER, FIRMWARE_VERSION_ID, [:], DELAY_MS)

    return cmds
}

List<String> updateFirmware() {
    logInfo "Checking for firmware updates..."
    return zigbee.updateFirmware()
}

void parse(final String description) {
    logDebug "Raw description -> ${description}"

    final Map descMap = zigbee.parseDescriptionAsMap(description)
    if (!descMap) return

    // Preserve the existing global-command handling. This sensor's established
    // unsolicited attribute-report path is handled below; do not infer general
    // read-response support from the existence of refresh().
    if (descMap.isClusterSpecific == false) {
        parseGeneralCommandResponse(descMap)
        return
    }

    if (descMap.clusterInt == null) return

    boolean accepted = false
    switch (descMap.clusterInt as Integer) {
        case zigbee.BASIC_CLUSTER:
            accepted = parseBasicCluster(descMap)
            break
        case 0x0001:
            accepted = parsePowerCluster(descMap)
            break
        case 0x0402:
            accepted = parseTemperatureCluster(descMap)
            break
        case 0x0405:
            accepted = parseHumidityCluster(descMap)
            break
        default:
            logDebug "Unhandled cluster message: ${descMap}"
            break
    }

    if (accepted) markDeviceCommunication()
}

boolean parseBasicCluster(final Map descMap) {
    if (descMap.attrInt == null) return false
    switch (descMap.attrInt as Integer) {
        case FIRMWARE_VERSION_ID:
            if (descMap.value == null || !descMap.value.toString().trim()) return false
            final String versionStr = descMap.value.toString().trim()
            logDebug "Device firmware version is ${versionStr}"
            updateDataValue("softwareBuild", versionStr)
            return true
        default:
            return false
    }
}

boolean parsePowerCluster(final Map descMap) {
    if (descMap.attrInt == null || descMap.value == null) return false

    switch (descMap.attrInt as Integer) {
        case 0x0021:
            String rawHex = descMap.value.toString().trim()
            if (!(rawHex ==~ /(?i)[0-9a-f]{1,2}/)) {
                logWarn "Ignoring malformed battery percentage value: ${descMap.value}"
                return false
            }
            final long rawValue = hexStrToUnsignedInt(rawHex)
            if (rawValue > 200L) {
                logWarn "Ignoring out-of-range battery percentage value: ${descMap.value}"
                return false
            }
            int pct = (int)Math.round(rawValue / 2.0)
            updateAttribute("battery", pct, "%", "physical")

            // Only a confirmed ZCL Report Attributes command is a battery report.
            if (getZclCommandId(descMap) == 0x0A) {
                updateAttribute("lastBatteryReport", getTimestamp(), null, "digital")
            }
            return true
        default:
            return false
    }
}

boolean parseTemperatureCluster(final Map descMap) {
    if (descMap.attrInt != 0x0000 || descMap.value == null) return false

    String rawHex = descMap.value.toString().trim()
    if (!(rawHex ==~ /(?i)[0-9a-f]{1,4}/)) {
        logWarn "Ignoring malformed temperature value: ${descMap.value}"
        return false
    }
    if (rawHex.equalsIgnoreCase("FFFF") || rawHex.equalsIgnoreCase("8000")) return false

    int rawTemp = hexStrToSignedInt(rawHex)
    BigDecimal celsius = new BigDecimal(rawTemp).divide(100G, 2, RoundingMode.HALF_UP)
    
    Boolean isFahrenheit = location.temperatureScale == "F"
    BigDecimal scaleTemp = isFahrenheit ? ((celsius * 1.8G) + 32G) : celsius

    BigDecimal offset = getSettingBigDecimal("tempOffset", 0.0G)
    BigDecimal finalTemp = (scaleTemp + offset).setScale(1, RoundingMode.HALF_UP)

    BigDecimal currentVal = device.currentValue("temperature") as BigDecimal
    
    BigDecimal minDelta = getSettingBigDecimal("tempDelta", 0.2G)
    if (minDelta < 0.1G) minDelta = 0.1G

    Boolean forceNextEvent = state.forceNext_temperature == true
    if (forceNextEvent || isDelta(finalTemp, currentVal, minDelta)) {
        String unit = isFahrenheit ? "°F" : "°C"
        updateAttribute("temperature", finalTemp, unit, "physical", "trace")
        updateAttribute("temperatureText", "${finalTemp} ${unit}", null, "physical", "info", "temperature")
    }
    if (forceNextEvent) state.remove("forceNext_temperature")
    return true
}

boolean parseHumidityCluster(final Map descMap) {
    if (descMap.attrInt != 0x0000 || descMap.value == null) return false

    String rawHex = descMap.value.toString().trim()
    if (!(rawHex ==~ /(?i)[0-9a-f]{1,4}/)) {
        logWarn "Ignoring malformed humidity value: ${descMap.value}"
        return false
    }
    if (rawHex.equalsIgnoreCase("FFFF")) return false

    int rawHumidity = hexStrToUnsignedInt(rawHex)
    if (rawHumidity > 10000) {
        logWarn "Ignoring out-of-range humidity value: ${descMap.value}"
        return false
    }
    BigDecimal rawPct = new BigDecimal(rawHumidity).divide(100G, 2, RoundingMode.HALF_UP)

    BigDecimal offset = new BigDecimal(getSettingInteger("humidityOffset", 0))
    BigDecimal calculated = rawPct + offset
    
    if (calculated < 0G) calculated = 0G
    if (calculated > 100G) calculated = 100G

    BigDecimal finalHumidity = calculated.setScale(0, RoundingMode.HALF_UP)

    BigDecimal currentVal = device.currentValue("humidity") as BigDecimal
    
    Integer minDeltaInt = getSettingInteger("humidityDelta", 1)
    if (minDeltaInt < 1) minDeltaInt = 1
    BigDecimal minDelta = new BigDecimal(minDeltaInt)

    Boolean forceNextEvent = state.forceNext_humidity == true
    if (forceNextEvent || isDelta(finalHumidity, currentVal, minDelta)) {
        updateAttribute("humidity", finalHumidity, "%", "physical", "trace")
        updateAttribute("humidityText", "${finalHumidity}%", null, "physical", "info", "humidity")
    }
    if (forceNextEvent) state.remove("forceNext_humidity")
    return true
}

void parseGeneralCommandResponse(final Map descMap) {
    if (!descMap.command) return
    logTrace "General command response cluster ${descMap.clusterInt}: ${descMap.command}"
}

/* =========================================================================================
   MASTER UTILITY ROUTINES & LOGGING ENGINE
   ========================================================================================= */

void resetDriver() {
    logInfo "Starting full driver reset..."

    clearAllSchedules()
    clearAllAttributes()
    clearAllDriverStates()

    initialize(false)
    logInfo "Driver reset completed."
}

void clearAllDriverStates() {
    logInfo "Clearing driver states..."
    state.clear()
}

void clearAllAttributes() {
    logInfo "Clearing attributes..."
    device.properties.supportedAttributes.each { device.deleteCurrentState("$it") }
}

void clearAllSchedules() {
    logInfo "Clearing scheduled jobs..."
    unschedule()
}

private void updateAttribute(final String attribute, final Object value, final String unit = null, final String type = null, final String logLevel = "info", final String customLabel = null) {
    final String valStr = value?.toString()
    final String currentVal = device.currentValue(attribute)?.toString()

    if (currentVal == valStr) return

    final String lastVal = state["last_${attribute}"]?.toString()
    final Long lastTime = state["lastTime_${attribute}"] as Long ?: 0L
    final Long now = now()

    if (lastVal == valStr && (now - lastTime) < 500) {
        logDebug "updateAttribute(): Suppressed duplicate ${attribute} event (${valStr}) within ${now - lastTime}ms"
        return
    }

    state["last_${attribute}"] = valStr
    state["lastTime_${attribute}"] = now

    final String label = customLabel ?: attribute
    final String logText = "${label} now ${value}${unit ? ' ' + unit : ''}"
    final String descriptionText = logText
    logMessage(logLevel, logText)
    sendEvent(name: attribute, value: value, unit: unit, type: type, isStateChange: true, descriptionText: descriptionText)
}

private boolean isDelta(final BigDecimal value, final BigDecimal previousValue, final BigDecimal minimumChange) {
    if (previousValue == null || minimumChange == null || minimumChange <= 0) return true
    boolean result = (value - previousValue).abs() >= minimumChange
    logDebug "isDelta(value: ${value}, prev: ${previousValue}, min: ${minimumChange}) = ${result}"
    return result
}

void disableDebugLogging() {
    if (getSettingBool("logDebugEnable", false)) {
        logWarn "30 minutes have elapsed. Disabling debug logging."
        device.updateSetting("logDebugEnable", [type: "bool", value: false])
    }
}

private void logMessage(String level, String msg) {
    String lowerLevel = level?.toLowerCase() ?: "info"
    String devName = device.displayName ?: "Device Driver"
    
    String settingKey
    switch (lowerLevel) {
        case "info":  settingKey = "logInfoEnable"; break
        case "error": settingKey = "logErrorEnable"; break
        case "warn":  settingKey = "logWarnEnable"; break
        case "debug": settingKey = "logDebugEnable"; break
        case "trace": settingKey = "logTraceEnable"; break
        default:      settingKey = "logInfoEnable"; break
    }

    Boolean defaultEnabled = (lowerLevel in ["info", "warn", "error"])

    if (getSettingBool(settingKey, defaultEnabled)) {
        log."${lowerLevel}" "${devName}: ${msg ?: ''}"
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

@Field static final int FIRMWARE_VERSION_ID = 0x4000
@Field static final int DELAY_MS = 200