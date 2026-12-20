/**
 * Third Reality Plug w/Power Meter Support (Custom)
 * Device Driver for Hubitat Elevation
 *
 * Purpose:
 * Unified driver supporting both Third Reality Power Meter Plugs (3RSP02028BZ) 
 * and standard non-power-metering Zigbee Plugs (3RSP019BZ). Intelligently detects the device 
 * model ID to adapt configuration parameters, attribute reads, reporting verification, and 
 * capability event emissions—ensuring non-power plugs operate cleanly without sending 
 * unsupported cluster commands.
 *
 * Notes:
 * Custom Health Check Implementation
 * - Intentionally NOT using Hubitat's native 'Health Check' capability.
 * - Hubitat's native capability exposes a redundant "Ping" UI control button
 *   and does not provide the phase-anchored scheduling, timeout guards, or trace 
 *   logging behavior required by this driver architecture.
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
 * v1.71    12/19/26    jshimota    Standardized human-readable logging; removed duplicate device-label prefixes; added preference-change visibility; promoted normal GUI actions and user-facing metering updates to Info while retaining diagnostic detail at Debug/Trace.
 * v1.70    10/01/26    jshimota    Coalesced electrical reporting configuration using deferred execution to prevent duplicate Zigbee reporting setup during refresh; added value equality guards on state multiplier/divisor assignments; streamlined configure().
 * v1.69    10/01/26    jshimota    Removed redundant supportsPowerMeter() check in updatePowerFactor(); verified frequency event suppression under updateAttribute() currentValue guard.
 * v1.68    10/01/26    jshimota    Implemented dynamic device-derived reportableChange scaling for Zigbee reporting configuration; deferred cluster report config until physical hardware multipliers/divisors are parsed to eliminate hardcoded raw reporting spam.
 * v1.67    10/01/26    jshimota    Cached supportsPowerMeter() state lookup to eliminate repeated DB writes during telemetry parsing; removed persistent last_* / lastTime_* state writes from updateAttribute() to eliminate unnecessary Hubitat database state traffic.
 * v1.66    09/27/26    jshimota    Removed artificial forced attribute zeroing in parseOnOffCluster on switch off; relying strictly on physical hardware ZCL cluster telemetry reporting.
 * v1.65    09/27/26    jshimota    Fixed parameter alignment in updateAttribute calls; removed ' Text' from display labels (Instantaneous Voltage, Cumulative Energy); updated log output wording to 'is now'.
 * v1.64    09/27/26    jshimota    Reassigned log levels (Amperage, Power, Energy, Power Factor -> debug; Amperage/Power Text -> info), dropped ' Text' from display labels (Instantaneous Current, Instantaneous Power), updated event description wording to 'is now'.
 * v1.63    09/24/26    jshimota    Decoupled configure() execution from updated() loop to prevent internal updateSetting calls from triggering full Zigbee configuration & health checks; demoted internal logging to logDebug and streamlined Health Check info output.
 * v1.62    09/14/26    jshimota    Enforced lastActivity refresh on all Health Check hits (isStateChange: false); added ZDO Match Descriptor (0x0006/0x8006) cluster handling.
 * v1.61    09/10/26    jshimota    Corrected Health Check ZCL target to Attribute 0x0000 (ZCL Version), promoted Health Check logs to logInfo, and standardized timeout warnings.
 * v1.60    09/06/26    jshimota    Synchronized powerText ("0.0 Watts"), energyText ("0.0 kWh"), and powerFactor (0.0G) zero formats across installed() and parseOnOffCluster() to match exact handler decimal scaling.
 * v1.59    09/06/26    jshimota    Backed out executeHardwareRefreshSync and delayed refresh logic on switch off to eliminate updated() logging loop; enforced clean deterministic zeroing for power and amperage (0.0G / 0.0 A).
 * v1.58    09/06/26    jshimota    Standardized amperageText zero string to '0.0 A' across installed() and parseOnOffCluster() to match handleRmsCurrentValue decimal formatting and eliminate '0 A' vs '0.0 A' state toggling.
 * v1.57    09/06/26    jshimota    Updated parseOnOffCluster off-state forced zero values to BigDecimal (0.0G) to match decimal scaling precision and eliminate 0 vs 0.0 state toggling.
 * v1.56    09/06/26    jshimota    Implemented hybrid power/amperage zeroing in parseOnOffCluster on switch off, added delayed refresh sync, and fixed clearAllAttributes attribute string mapping.
 * v1.55    09/05/26    jshimota    Added 1s windowed clearDigitalFlag helper and explicit isStateChange event parameters to eliminate duplicate GUI On/Off event logs.
 * v1.54    09/05/26    jshimota    Fixed clearAllSchedules() syntax compilation error by adding missing void return type keyword.
 * v1.53    09/05/26    jshimota    Migrated powerMeterCapable capability attribute into state.isPowerCapable driver state memory.
 * v1.52    09/05/26    jshimota    Added voltageText ("X V") custom attribute, updated handleRmsVoltageValue(), and expanded meteringInfoNote preference description to include Voltage tracking.
 * v1.51    09/05/26    jshimota    Added amperageText ("X A") custom attribute, fixed energyText initialization, and expanded meteringInfoNote preference description to include Current/Amperage tracking.
 * v1.50    09/05/26    jshimota    Added powerText ("X Watts") and energyText ("X kWh") custom attributes for dashboard tile visualization, added driver informational preference block for metering explanation, and implemented 500ms in-memory updateAttribute debounce guard.
**/
// [KEEP-EXACT] See possible changelog.txt for past changelog history versions v0 - v1.49

static String version() { return '1.71' }
def timeStamp() { return "2026/12/19 06:00 PM" }

import groovy.transform.Field
import hubitat.zigbee.zcl.DataType
import java.math.RoundingMode

metadata {
    definition(
        name: "Third Reality Plug w/Power Meter Support (Custom)",
        namespace: "jshimota", 
        author: "James Shimota",
        importUrl: "https://raw.githubusercontent.com/jshimota01/hubitat/main/Drivers/third_reality_plug_w-power-meter_custom/third_reality_plug_w-power-meter_custom.groovy"
    ) {
        capability "Actuator"
        capability "Configuration"
        capability "Current Meter"
        capability "Energy Meter"
        capability "Outlet"
        capability "Power Meter"
        capability "Refresh"
        capability "Sensor"
        capability "Switch"
        capability "Voltage Measurement"

        command "Health Check"
        command "toggle"
        command "updateFirmware"
        command "resetDriver"

        attribute "healthStatus", "enum", ["unknown", "offline", "online"]
        attribute "powerFactor", "number"
        attribute "amperageText", "string"
        attribute "energyText", "string"
        attribute "powerText", "string"
        attribute "voltageText", "string"

        fingerprint profileId: "0104", endpointId: "01", inClusters: "0000,FF03,0003,0004,0005,0006", outClusters: "0019", model: "3RSP019BZ", manufacturer: "Third Reality, Inc", controllerType: "ZGB"
        fingerprint profileId: "0104", endpointId: "01", inClusters: "0000,FF03,0003,0004,0005,0006,0B04,0702", outClusters: "0019", model: "3RSP02028BZ", manufacturer: "Third Reality, Inc", controllerType: "ZGB"
    }

    preferences {
        input name: "meteringInfoNote", type: "hidden", title: "<b>Power, Energy, Amperage & Voltage Metering Explanation</b>", description: "<i><b>Power (`power` in Watts):</b> Instantaneous real-time electrical draw currently consumed by the connected load.<br><b>Energy (`energy` in kWh):</b> Total cumulative electrical usage accrued by the plug over time.<br><b>Current (`amperage` in Amps):</b> Instantaneous electrical current drawn by the connected load.<br><b>Voltage (`voltage` in Volts):</b> Instantaneous line voltage supplied to the plug.<br><b>Formatted Attributes:</b> `powerText` (\"X Watts\"), `energyText` (\"X kWh\"), `amperageText` (\"X A\"), and `voltageText` (\"X V\") are available for tile visualization.</i>"

        input name: "powerRestore", type: "enum", title: "<b>Power Restore Mode</b>", options: PowerRestoreOpts.options, defaultValue: PowerRestoreOpts.defaultValue, description: "<i>Changes what happens when power is restored to outlet.</i>"
        input name: "HealthCheckInterval", type: "enum", title: "<b>Health Check Interval</b>", options: HealthCheckIntervalOpts.options, defaultValue: HealthCheckIntervalOpts.defaultValue, description: "<i>Changes how often the driver sends a Health Check request to verify device online status.<br><b>Note:</b> This is a custom driver implementation and is NOT the native Hubitat Elevation platform Health Check service.</i>"

        input name: "powerDelta", type: "number", title: "<b>Power Minimum Change </b><i>(Power Meter Capable Models Only)</i>", description: "<i>The minimum Power (watts) change that will be recorded (3RSP02028BZ model only).</i>", range: "0.1..1500"
        input name: "energyDelta", type: "number", title: "<b>Energy Minimum Change </b><i>(Power Meter Capable Models Only)</i>", description: "<i>The minimum energy kWh change that will be recorded (3RSP02028BZ model only).</i>", range: "0.1..100"
        input name: "amperageDelta", type: "number", title: "<b>Amperage Minimum Change </b><i>(Power Meter Capable Models Only)</i>", description: "<i>The minimum amperage change that will be recorded (3RSP02028BZ model only).</i>", range: "0.1..15"
        input name: "voltageDelta", type: "number", title: "<b>Voltage Minimum Change </b><i>(Power Meter Capable Models Only)</i>", description: "<i>The minimum voltage change that will be recorded (3RSP02028BZ model only).</i>", range: "1..100"

        input name: "logInfoEnable", type: "bool", title: "Logging - Enable Info Logging", description: "Enable to output normal activity to log<br>Default: <b>On</b>", defaultValue: true, required: true
        input name: "logErrorEnable", type: "bool", title: "Logging - Enable Error Logging", description: "Enable to output error activity to log<br>Default: <b>On</b>", defaultValue: true, required: true
        input name: "logWarnEnable", type: "bool", title: "Logging - Enable Warning Logging", description: "Enable to output warning activity to log<br>Default: <b>On</b>", defaultValue: true, required: true
        input name: "logDebugEnable", type: "bool", title: "Logging - Enable Debug Logging", description: "Enable to output debugging activity to log<br>Default: <b>Off</b><br>(Is turned on for 30 minutes after Initialized or first installed)", defaultValue: false, required: true
        input name: "logTraceEnable", type: "bool", title: "Logging - Enable Trace Logging", description: "Enable to output tracing activity to log<br>Default: <b>Off</b>", defaultValue: false, required: true
    }
}

private boolean supportsPowerMeter() {
    if (state.isPowerCapable != null) {
        return state.isPowerCapable as Boolean
    }

    String devModel = device.getDataValue("model")?.trim()
    Boolean isPowerCapable = POWER_METER_MODEL.equalsIgnoreCase(devModel)
    
    state.isPowerCapable = isPowerCapable
    return isPowerCapable
}

private void checkAndLogVersionDemarcation() {
    String currentVer = version()
    if (state.driverVersion != currentVer) {
        logTrace "=================== DRIVER VERSION UPDATE: v${currentVer} (${timeStamp()}) ==================="
        state.driverVersion = currentVer
    }
}

private BigDecimal getSettingBigDecimal(String key) {
    Object val = settings[key]
    if (val == null) return null
    try {
        return new BigDecimal(val.toString())
    } catch (Exception e) {
        logWarn "Failed to parse numerical preference [${key}]: ${val}"
        return null
    }
}

/* =========================================================================================
   HUBITAT LIFECYCLE ROUTINES
   ========================================================================================= */

void installed() {
    checkAndLogVersionDemarcation()
    logInfo "Installing driver v${version()} (${timeStamp()})..."
    
    initializeHealthCheckPhase()

    sendEvent(name: "healthStatus", value: "unknown")
    sendEvent(name: "switch", value: "off")

    if (supportsPowerMeter()) {
        logInfo "Device model [${POWER_METER_MODEL}] detected: Power metering capabilities enabled."
        sendEvent(name: "amperage", value: 0.0G, unit: "A")
        sendEvent(name: "amperageText", value: "0.0 A")
        sendEvent(name: "energy", value: 0.0G, unit: "kWh")
        sendEvent(name: "energyText", value: "0.0 kWh")
        sendEvent(name: "frequency", value: 0, unit: "Hz")
        sendEvent(name: "power", value: 0.0G, unit: "W")
        sendEvent(name: "powerText", value: "0.0 Watts")
        sendEvent(name: "voltage", value: 0, unit: "V")
        sendEvent(name: "voltageText", value: "0 V")
        sendEvent(name: "powerFactor", value: 0.0G)
    } else {
        logInfo "Device model [${device.getDataValue('model') ?: 'Standard'}] detected: Operating in standard plug mode (no power metering)."
    }

    initialize(true)
}

void updated() {
    checkAndLogVersionDemarcation()
    logPreferenceChanges()
    
    state.remove("energyInKwh")
    state.remove("lastPowerUpdate")
    state.remove("supportsPowerMeter")
    state.remove("attributes")
    state.remove("scheduleSegment")
    state.remove("scheduleMinuteOffset")

    // Clean up lingering legacy debounce state keys from earlier versions
    state.keySet().removeAll { it.startsWith("last_") || it.startsWith("lastTime_") }

    initialize(false)

    if (supportsPowerMeter()) {
        scheduleCoalescedElectricalReportingConfig()
        scheduleCoalescedMeteringReportingConfig()
    }
}

List<String> configure() {
    checkAndLogVersionDemarcation()
    logInfo "Configuring device (Power Meter Capable: ${supportsPowerMeter()})..."

    List<String> cmds = []

    if (settings.powerRestore != null) {
        cmds += zigbee.writeAttribute(zigbee.ON_OFF_CLUSTER, POWER_RESTORE_ID, DataType.ENUM8, settings.powerRestore as Integer, [:], DELAY_MS)
    }

    cmds += zigbee.configureReporting(zigbee.ON_OFF_CLUSTER, POWER_ON_OFF_ID, DataType.BOOLEAN, 0, 3600, null, [:], DELAY_MS)

    if (supportsPowerMeter()) {
        logDebug "Requesting electrical and metering multipliers/divisors for dynamic reporting configuration..."
        cmds += zigbee.readAttribute(zigbee.ELECTRICAL_MEASUREMENT_CLUSTER, [
            AC_CURRENT_MULTIPLIER_ID, AC_CURRENT_DIVISOR_ID, AC_VOLTAGE_MULTIPLIER_ID,
            AC_VOLTAGE_DIVISOR_ID, AC_POWER_MULTIPLIER_ID, AC_POWER_DIVISOR_ID
        ], [:], DELAY_MS)

        cmds += zigbee.readAttribute(zigbee.METERING_CLUSTER, [
            METERING_DIVISOR_ID, METERING_UNIT_OF_MEASURE_ID, METERING_SUMMATION_FORMATTING_ID
        ], [:], DELAY_MS)
    }

    runIn(5, "refresh")
    return cmds
}

private void scheduleCoalescedElectricalReportingConfig() {
    runIn(1, "deferredElectricalReportingConfig", [overwrite: true])
}

private void scheduleCoalescedMeteringReportingConfig() {
    runIn(1, "deferredMeteringReportingConfig", [overwrite: true])
}

void deferredElectricalReportingConfig() {
    List<String> cmds = checkAndConfigureElectricalReporting()
    if (cmds) {
        logDebug "Executing coalesced electrical reporting configuration pass."
        sendHubCommand(new hubitat.device.HubMultiAction(cmds, hubitat.device.Protocol.ZIGBEE))
    }
}

void deferredMeteringReportingConfig() {
    List<String> cmds = checkAndConfigureMeteringReporting()
    if (cmds) {
        logDebug "Executing coalesced metering reporting configuration pass."
        sendHubCommand(new hubitat.device.HubMultiAction(cmds, hubitat.device.Protocol.ZIGBEE))
    }
}

private List<String> checkAndConfigureElectricalReporting() {
    List<String> cmds = []
    
    final Long powerMult = state.powerMultiplier as Long
    final Long powerDiv = state.powerDivisor as Long
    final Long currMult = state.currentMultiplier as Long
    final Long currDiv = state.currentDivisor as Long
    final Long voltMult = state.voltageMultiplier as Long
    final Long voltDiv = state.voltageDivisor as Long

    // Require all six scaling values to be present before configuring
    if (powerMult == null || powerDiv == null || currMult == null || currDiv == null || voltMult == null || voltDiv == null) {
        logDebug "Deferred electrical reporting config skipped: Incomplete multiplier/divisor set."
        return []
    }

    if (powerMult > 0 && powerDiv > 0) {
        BigDecimal deltaVal = getSettingBigDecimal("powerDelta")
        if (deltaVal != null && deltaVal > 0) {
            int rawDelta = (deltaVal * powerDiv / powerMult).setScale(0, RoundingMode.HALF_UP).toInteger()
            if (rawDelta < 1) rawDelta = 1
            logDebug "Configuring Active Power reporting: delta=${deltaVal} W -> rawDelta=${rawDelta}"
            cmds += zigbee.configureReporting(zigbee.ELECTRICAL_MEASUREMENT_CLUSTER, ACTIVE_POWER_ID, DataType.INT16, 10, 300, rawDelta, [:], DELAY_MS)
        }
    }

    if (currMult > 0 && currDiv > 0) {
        BigDecimal deltaVal = getSettingBigDecimal("amperageDelta")
        if (deltaVal != null && deltaVal > 0) {
            int rawDelta = (deltaVal * currDiv / currMult).setScale(0, RoundingMode.HALF_UP).toInteger()
            if (rawDelta < 1) rawDelta = 1
            logDebug "Configuring RMS Current reporting: delta=${deltaVal} A -> rawDelta=${rawDelta}"
            cmds += zigbee.configureReporting(zigbee.ELECTRICAL_MEASUREMENT_CLUSTER, RMS_CURRENT_ID, DataType.UINT16, 10, 300, rawDelta, [:], DELAY_MS)
        }
    }

    if (voltMult > 0 && voltDiv > 0) {
        BigDecimal deltaVal = getSettingBigDecimal("voltageDelta")
        if (deltaVal != null && deltaVal > 0) {
            int rawDelta = (deltaVal * voltDiv / voltMult).setScale(0, RoundingMode.HALF_UP).toInteger()
            if (rawDelta < 1) rawDelta = 1
            logDebug "Configuring RMS Voltage reporting: delta=${deltaVal} V -> rawDelta=${rawDelta}"
            cmds += zigbee.configureReporting(zigbee.ELECTRICAL_MEASUREMENT_CLUSTER, RMS_VOLTAGE_ID, DataType.UINT16, 10, 300, rawDelta, [:], DELAY_MS)
        }
    }

    cmds += zigbee.configureReporting(zigbee.ELECTRICAL_MEASUREMENT_CLUSTER, AC_FREQUENCY_ID, DataType.UINT16, 10, 300, 1, [:], DELAY_MS)

    return cmds
}

private List<String> checkAndConfigureMeteringReporting() {
    List<String> cmds = []
    final Long meteringDiv = state.meteringDivisor as Long

    if (meteringDiv != null && meteringDiv > 0) {
        BigDecimal deltaVal = getSettingBigDecimal("energyDelta")
        if (deltaVal != null && deltaVal > 0) {
            int rawDelta = (deltaVal * meteringDiv).setScale(0, RoundingMode.HALF_UP).toInteger()
            if (rawDelta < 1) rawDelta = 1
            logDebug "Configuring Energy reporting: delta=${deltaVal} kWh -> rawDelta=${rawDelta}"
            cmds += zigbee.configureReporting(zigbee.METERING_CLUSTER, ATTRIBUTE_READING_INFO_SET, DataType.UINT48, 10, 300, rawDelta, [:], DELAY_MS)
        }
    }

    return cmds
}

private void initialize(Boolean isInstall = false) {
    checkAndLogVersionDemarcation()
    
    unschedule()
    state.healthCheckPending = false

    if (device.currentValue("healthStatus") == null) {
        sendEvent(name: "healthStatus", value: "unknown")
    }

    final int interval = settings.HealthCheckInterval != null ? settings.HealthCheckInterval.toInteger() : 480
    if (interval > 0) {
        scheduleHealthCheck("executeHealthCheckScheduled", interval)
    }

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
   COMMAND IMPLEMENTATIONS
   ========================================================================================= */

List<String> off() {
    logInfo "Turning off..."
    state.isDigital = true
    return zigbee.off()
}

List<String> on() {
    logInfo "Turning on..."
    state.isDigital = true
    return zigbee.on()
}

List<String> toggle() {
    logInfo "Toggling switch..."
    state.isDigital = true
    return zigbee.command(zigbee.ON_OFF_CLUSTER, 0x02, [:], 0)
}

void clearDigitalFlag() {
    state.remove("isDigital")
}

/* =========================================================================================
   HEALTH CHECK ROUTINE TEMPLATE
   ========================================================================================= */

List<String> "Health Check"() {
    logInfo "Health Check requested."
    return executeHealthCheck()
}

void executeHealthCheckScheduled() {
    List<String> cmds = executeHealthCheck()
    if (cmds) sendHubCommand(new hubitat.device.HubMultiAction(cmds, hubitat.device.Protocol.ZIGBEE))
}

private List<String> executeHealthCheck() {
    logDebug "Executing Health Check..."
    state.healthCheckPending = true
    scheduleCommandTimeoutCheck()
    return zigbee.readAttribute(zigbee.BASIC_CLUSTER, HEALTH_CHECK_ATTR_ID, [:], 0)
}

private void initializeHealthCheckPhase() {
    if (state.healthCheckStartHour == null) state.healthCheckStartHour = new Random().nextInt(24)
    if (state.healthCheckStartMinute == null) state.healthCheckStartMinute = new Random().nextInt(60)
}

private void scheduleHealthCheck(String methodToSchedule, int intervalMin) {
    unschedule(methodToSchedule)
    initializeHealthCheckPhase()

    final int h = state.healthCheckStartHour as Integer
    final int m = state.healthCheckStartMinute as Integer

    logDebug "Scheduling Health Check every ${intervalMin} minutes anchored at ${String.format('%02d:%02d', h, m)} daily"

    switch (intervalMin) {
        case 60:
            schedule("0 ${m} * ? * * *", methodToSchedule)
            break
        case 240:
            String h4 = [0, 4, 8, 12, 16, 20].collect { (it + h) % 24 }.sort().join(",")
            schedule("0 ${m} ${h4} ? * * *", methodToSchedule)
            break
        case 480:
            String h8 = [0, 8, 16].collect { (it + h) % 24 }.sort().join(",")
            schedule("0 ${m} ${h8} ? * * *", methodToSchedule)
            break
        case 720:
            String h12 = [0, 12].collect { (it + h) % 24 }.sort().join(",")
            schedule("0 ${m} ${h12} ? * * *", methodToSchedule)
            break
        case 1440:
            schedule("0 ${m} ${h} ? * * *", methodToSchedule)
            break
        default:
            if (intervalMin >= 60) {
                int hours = intervalMin / 60
                schedule("0 ${m} */${hours} ? * * *", methodToSchedule)
            } else {
                schedule("0 */${intervalMin} * ? * * *", methodToSchedule)
            }
            break
    }
}

private void scheduleCommandTimeoutCheck(final int delay = COMMAND_TIMEOUT) {
    runIn(delay, "deviceCommandTimeout", [overwrite: true])
}

void deviceCommandTimeout() {
    logWarn "Health Check failed: No response received within ${COMMAND_TIMEOUT} seconds (device offline?)"
    state.healthCheckPending = false
    updateAttribute("healthStatus", "offline")
}

/* =========================================================================================
   ZIGBEE MESSAGE PARSING
   ========================================================================================= */

List<String> refresh() {
    logInfo "Refreshing device status and metering values..."
    List<String> cmds = []

    cmds += zigbee.readAttribute(zigbee.BASIC_CLUSTER, FIRMWARE_VERSION_ID, [:], DELAY_MS)
    cmds += zigbee.readAttribute(zigbee.ON_OFF_CLUSTER, POWER_RESTORE_ID, [:], DELAY_MS)
    cmds += zigbee.readAttribute(zigbee.ON_OFF_CLUSTER, POWER_ON_OFF_ID, [:], DELAY_MS)

    if (supportsPowerMeter()) {
        logDebug "Requesting electrical measurement and metering cluster attributes..."
        cmds += zigbee.readAttribute(zigbee.ELECTRICAL_MEASUREMENT_CLUSTER, [
            AC_CURRENT_MULTIPLIER_ID, AC_CURRENT_DIVISOR_ID, AC_VOLTAGE_MULTIPLIER_ID,
            AC_VOLTAGE_DIVISOR_ID, AC_POWER_MULTIPLIER_ID, AC_POWER_DIVISOR_ID
        ], [:], DELAY_MS)

        cmds += zigbee.readAttribute(zigbee.METERING_CLUSTER, [
            METERING_DIVISOR_ID, METERING_UNIT_OF_MEASURE_ID, METERING_SUMMATION_FORMATTING_ID
        ], [:], DELAY_MS)

        cmds += zigbee.readAttribute(zigbee.ELECTRICAL_MEASUREMENT_CLUSTER, [
            AC_FREQUENCY_ID, RMS_CURRENT_ID, RMS_VOLTAGE_ID, ACTIVE_POWER_ID
        ], [:], DELAY_MS)

        cmds += zigbee.readAttribute(zigbee.METERING_CLUSTER, ATTRIBUTE_READING_INFO_SET, [:], DELAY_MS)
    } else {
        logDebug "Non-power meter model detected: Skipping power and metering cluster reads."
    }

    if (getSettingBool("logDebugEnable", false)) {
        cmds += zigbee.reportingConfiguration(zigbee.ON_OFF_CLUSTER, POWER_ON_OFF_ID, [:], DELAY_MS)

        if (supportsPowerMeter()) {
            cmds += zigbee.reportingConfiguration(zigbee.ELECTRICAL_MEASUREMENT_CLUSTER, ACTIVE_POWER_ID, [:], DELAY_MS)
            cmds += zigbee.reportingConfiguration(zigbee.ELECTRICAL_MEASUREMENT_CLUSTER, RMS_CURRENT_ID, [:], DELAY_MS)
            cmds += zigbee.reportingConfiguration(zigbee.ELECTRICAL_MEASUREMENT_CLUSTER, RMS_VOLTAGE_ID, [:], DELAY_MS)
            cmds += zigbee.reportingConfiguration(zigbee.ELECTRICAL_MEASUREMENT_CLUSTER, AC_FREQUENCY_ID, [:], DELAY_MS)
            cmds += zigbee.reportingConfiguration(zigbee.METERING_CLUSTER, ATTRIBUTE_READING_INFO_SET, [:], DELAY_MS)
        }
    }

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

    if (descMap.profileId == "0000") {
        parseZdoClusters(descMap)
        return
    }

    if (descMap.isClusterSpecific == false) {
        parseGeneralCommandResponse(descMap)
        return
    }

    if (descMap.clusterInt == null) return
    logTrace "Zigbee cluster message: ${clusterLookup(descMap.clusterInt)}${descMap.attrId ? " attr 0x${descMap.attrId} (val ${descMap.value})" : ''}"

    switch (descMap.clusterInt as Integer) {
        case zigbee.BASIC_CLUSTER:
            parseBasicCluster(descMap)
            descMap.remove("additionalAttrs")?.each { final Map map -> parseBasicCluster(descMap + map) }
            break
        case zigbee.ELECTRICAL_MEASUREMENT_CLUSTER:
            if (!supportsPowerMeter()) {
                logTrace "Ignoring Electrical Measurement cluster message for non-power meter device model."
                break
            }
            parseElectricalMeasureCluster(descMap)
            descMap.remove("additionalAttrs")?.each { final Map map -> parseElectricalMeasureCluster(descMap + map) }
            break
        case zigbee.METERING_CLUSTER:
            if (!supportsPowerMeter()) {
                logTrace "Ignoring Metering cluster message for non-power meter device model."
                break
            }
            parseMeteringCluster(descMap)
            descMap.remove("additionalAttrs")?.each { final Map map -> parseMeteringCluster(descMap + map) }
            break
        case zigbee.ON_OFF_CLUSTER:
            parseOnOffCluster(descMap)
            descMap.remove("additionalAttrs")?.each { final Map map -> parseOnOffCluster(descMap + map) }
            break
        default:
            logDebug "Unknown cluster message: ${descMap}"
            break
    }
}

void parseBasicCluster(final Map descMap) {
    if (descMap.attrInt == null) return
    switch (descMap.attrInt as Integer) {
        case HEALTH_CHECK_ATTR_ID:
            if (state.healthCheckPending == true) {
                logInfo "Health Check complete (online)"
                state.healthCheckPending = false
                unschedule("deviceCommandTimeout")
            } else {
                logTrace "Health Check response received from cluster 0x0000"
            }
            sendEvent(name: "healthStatus", value: "online", isStateChange: false)
            break
        case FIRMWARE_VERSION_ID:
            final String versionStr = descMap.value ?: "unknown"
            logDebug "Device firmware version is ${versionStr}"
            updateDataValue("softwareBuild", versionStr)
            break
        default:
            logWarn "Unknown Basic cluster attribute 0x${descMap.attrId} (val ${descMap.value})"
            break
    }
}

private boolean updateStateIfChanged(String key, Object newValue) {
    if (state[key] != newValue) {
        state[key] = newValue
        return true
    }
    return false
}

void parseElectricalMeasureCluster(final Map descMap) {
    if (descMap.attrInt == null || descMap.value == null || descMap.value == "FFFF") return
    final long value = hexStrToUnsignedInt(descMap.value)
    boolean valueChanged = false

    switch (descMap.attrInt as Integer) {
        case AC_CURRENT_MULTIPLIER_ID: valueChanged = updateStateIfChanged("currentMultiplier", value); break
        case AC_CURRENT_DIVISOR_ID:    valueChanged = updateStateIfChanged("currentDivisor", value); break
        case AC_POWER_MULTIPLIER_ID:   valueChanged = updateStateIfChanged("powerMultiplier", value); break
        case AC_POWER_DIVISOR_ID:      valueChanged = updateStateIfChanged("powerDivisor", value); break
        case AC_VOLTAGE_MULTIPLIER_ID: valueChanged = updateStateIfChanged("voltageMultiplier", value); break
        case AC_VOLTAGE_DIVISOR_ID:    valueChanged = updateStateIfChanged("voltageDivisor", value); break
        case AC_FREQUENCY_ID:
            updateAttribute("frequency", value, "Hz", "physical", "debug")
            break
        case RMS_CURRENT_ID:
            handleRmsCurrentValue(value)
            break
        case ACTIVE_POWER_ID:
            handleActivePowerValue(value)
            break
        case RMS_VOLTAGE_ID:
            handleRmsVoltageValue(value)
            break
        case POWER_OVERLOAD_STATUS_ID:
            logDebug "Electrical Measurement status flag (0x0510) received: ${descMap.value}"
            break
        default:
            logWarn "Unknown Electrical Measurement cluster attribute 0x${descMap.attrId} (val ${descMap.value})"
            break
    }

    if (valueChanged) {
        scheduleCoalescedElectricalReportingConfig()
    }
}

void handleRmsCurrentValue(final long value) {
    final Long multiplier = state.currentMultiplier as Long
    final Long divisor = state.currentDivisor as Long
    
    if (multiplier != null && divisor != null && multiplier > 0 && divisor > 0) {
        final BigDecimal currentValue = device.currentValue("amperage") as BigDecimal
        BigDecimal result = value * multiplier / divisor
        result = result.setScale(1, RoundingMode.HALF_UP)
        
        final BigDecimal inputDelta = getSettingBigDecimal("amperageDelta")
        if (isDelta(result, currentValue, inputDelta)) {
            updateAttribute("amperage", result, "A", "physical", "debug")
            updateAttribute("amperageText", "${result} A", null, "physical", "info", "Instantaneous Current")
            updatePowerFactor() 
        }
    }
}

void handleActivePowerValue(final long value) {
    final Long multiplier = state.powerMultiplier as Long
    final Long divisor = state.powerDivisor as Long
    
    if (multiplier != null && divisor != null && multiplier > 0 && divisor > 0) {
        final BigDecimal currentValue = device.currentValue("power") as BigDecimal
        BigDecimal result = (int)value * multiplier / divisor
        result = result.setScale(1, RoundingMode.HALF_UP)
        
        final BigDecimal inputDelta = getSettingBigDecimal("powerDelta")
        if (isDelta(result, currentValue, inputDelta)) {
            updateAttribute("power", result, "W", "physical", "debug")
            updateAttribute("powerText", "${result} Watts", null, "physical", "info", "Instantaneous Power")
            updatePowerFactor()
        }
    }
}

void handleRmsVoltageValue(final long value) {
    final Long multiplier = state.voltageMultiplier as Long
    final Long divisor = state.voltageDivisor as Long
    
    if (multiplier != null && divisor != null && multiplier > 0 && divisor > 0) {
        final BigDecimal currentValue = device.currentValue("voltage") as BigDecimal
        BigDecimal result = value * multiplier / divisor
        result = result.setScale(0, RoundingMode.HALF_UP)
        
        final BigDecimal inputDelta = getSettingBigDecimal("voltageDelta")
        if (isDelta(result, currentValue, inputDelta)) {
            updateAttribute("voltage", result, "V", "physical", "debug")
            updateAttribute("voltageText", "${result} V", null, "physical", "info", "Instantaneous Voltage")
            updatePowerFactor()
        }
    }
}

void parseGeneralCommandResponse(final Map descMap) {
    if (!descMap.command) return
    final int commandId = hexStrToUnsignedInt(descMap.command)
    switch (commandId) {
        case 0x01: parseReadAttributeResponse(descMap); break
        case 0x04: parseWriteAttributeResponse(descMap); break
        case 0x07:
            if (!(descMap.data instanceof List) || descMap.data.isEmpty()) return
            final String status = ((List)descMap.data).first()
            final int statusCode = hexStrToUnsignedInt(status)
            final String statusName = ZigbeeStatusEnum[statusCode] ?: "0x${status}"
            if (statusCode > 0x00) logWarn "Configure reporting error: ${statusName}${descMap.data}"
            else logTrace "Configure reporting response: ${statusName}${descMap.data}"
            break
        case 0x09: parseReadReportingConfigResponse(descMap); break
        case 0x0B: parseDefaultCommandResponse(descMap); break
        default:
            final String commandName = ZigbeeGeneralCommandEnum[commandId] ?: "UNKNOWN_COMMAND (0x${descMap.command})"
            final String status = descMap.data instanceof List ? ((List)descMap.data).last() : descMap.data
            final int statusCode = hexStrToUnsignedInt(status)
            final String statusName = ZigbeeStatusEnum[statusCode] ?: "0x${status}"
            if (statusCode > 0x00) logWarn "${commandName} ${clusterLookup(descMap.clusterInt)} error:${statusName}"
            else logTrace "${commandName} ${clusterLookup(descMap.clusterInt)}:${descMap.data}"
            break
    }
}

void parseDefaultCommandResponse(final Map descMap) {
    if (!(descMap.data instanceof List) || ((List)descMap.data).size() < 2) return
    final List<String> data = descMap.data as List<String>
    final String commandId = data[0]
    final int statusCode = hexStrToUnsignedInt(data[1])
    final String status = ZigbeeStatusEnum[statusCode] ?: "0x${data[1]}"
    if (statusCode > 0x00) logWarn "${clusterLookup(descMap.clusterInt)} command 0x${commandId} error:${status}"
    else logTrace "${clusterLookup(descMap.clusterInt)} command 0x${commandId} response:${status}"
}

void parseMeteringCluster(final Map descMap) {
    if (descMap.attrInt == null || descMap.value == null || descMap.value == "FFFF") return
    final long value = hexStrToUnsignedInt(descMap.value)
    boolean valueChanged = false

    switch (descMap.attrInt as Integer) {
        case ATTRIBUTE_READING_INFO_SET:
            final Long divisor = state.meteringDivisor as Long
            final BigDecimal currentValue = device.currentValue("energy") as BigDecimal
            
            if (divisor != null && divisor > 0) {
                BigDecimal result = value / divisor
                result = result.setScale(1, RoundingMode.HALF_UP)
                final String unit = state.meteringUnit == 0 ? "kWh" : ""
                final BigDecimal inputDelta = getSettingBigDecimal("energyDelta")
                if (isDelta(result, currentValue, inputDelta)) {
                    updateAttribute("energy", result, unit, "physical", "debug")
                    updateAttribute("energyText", "${result}${unit ? ' ' + unit : ''}", null, "physical", "info", "Cumulative Energy")
                }
            }
            break
        case METERING_DIVISOR_ID:          valueChanged = updateStateIfChanged("meteringDivisor", value); break
        case METERING_UNIT_OF_MEASURE_ID:  updateStateIfChanged("meteringUnit", value); break
        case METERING_SUMMATION_FORMATTING_ID: break
        default:
            logWarn "Unknown Metering cluster attribute 0x${descMap.attrId} (val${descMap.value})"
            break
    }

    if (valueChanged) {
        scheduleCoalescedMeteringReportingConfig()
    }
}

void parseReadAttributeResponse(final Map descMap) {
    if (!(descMap.data instanceof List) || ((List)descMap.data).size() < 3) return
    final List<String> data = descMap.data as List<String>
    final String attribute = data[1] + data[0]
    final int statusCode = hexStrToUnsignedInt(data[2])
    final String status = ZigbeeStatusEnum[statusCode] ?: "0x${data}"
    if (statusCode > 0x00) logWarn "Read ${clusterLookup(descMap.clusterInt)} attr 0x${attribute} error:${status}"
    else logTrace "Read ${clusterLookup(descMap.clusterInt)} attr 0x${attribute} response:${status}"
}

void parseReadReportingConfigResponse(final Map descMap) {
    if (!(descMap.data instanceof List) || ((List)descMap.data).size() < 9) return
    final List<String> data = descMap.data as List<String>
    final String status = data.first()
    final int statusCode = hexStrToUnsignedInt(status)
    final String statusName = ZigbeeStatusEnum[statusCode] ?: "0x${status}"
    if (statusCode > 0x00) {
        logWarn "Read reporting config error: ${statusName}${descMap.data}"
        return
    }
    if (data[1] != "00") return

    final String attribute = "0x" + data[3] + data[2]
    final int dataType = hexStrToUnsignedInt(data[4])
    final int minReportingInterval = hexStrToUnsignedInt(data[6] + data[5])
    final int maxReportingInterval = hexStrToUnsignedInt(data[8] + data[7])
    Integer reportableChange = null
    
    if (!DataType.isDiscrete(dataType)) {
        final int start = DataType.getLength(dataType) + 8
        final int dataLen = DataType.getLength(dataType)
        final int end = start + (dataLen * 2) - 1
        if (data.size() > end) {
            reportableChange = hexStrToUnsignedInt(data[start..end].join())
        }
    }
    logDebug "Zigbee reporting config verified [attr: ${attribute}, dataType: ${dataType}, min:${minReportingInterval}s, max: ${maxReportingInterval}s, change:${reportableChange}]"
}

void parseWriteAttributeResponse(final Map descMap) {
    final String data = descMap.data instanceof List ? ((List)descMap.data).first() : descMap.data
    if (data == null) return
    final int statusCode = hexStrToUnsignedInt(data)
    final String statusName = ZigbeeStatusEnum[statusCode] ?: "0x${data}"
    if (statusCode > 0x00) logWarn "Write ${clusterLookup(descMap.clusterInt)} attribute error:${statusName}"
    else logTrace "Write ${clusterLookup(descMap.clusterInt)} attribute response:${statusName}"
}

void parseOnOffCluster(final Map descMap) {
    if (descMap.attrInt == null) return
    switch (descMap.attrInt as Integer) {
        case POWER_ON_OFF_ID:
            final String type = (state.isDigital == true) ? "digital" : "physical"
            if (state.isDigital == true) {
                runIn(1, "clearDigitalFlag", [overwrite: true])
            }
            
            final Boolean isOn = (descMap.value == "01")
            updateAttribute("switch", isOn ? "on" : "off", null, type, "info")
            break
            
        case POWER_RESTORE_ID:
            final Map<Integer, String> options = PowerRestoreOpts.options as Map<Integer, String>
            final Integer value = hexStrToUnsignedInt(descMap.value)
            final String valStr = value.toString()
            
            logDebug "Power restore mode is '${options[value]}' (0x${descMap.value})"
            
            if (settings.powerRestore?.toString() != valStr) {
                device.updateSetting("powerRestore", valStr)
            }
            break
            
        default:
            logWarn "Unknown On/Off cluster attribute: ${descMap}"
            break
    }
}

void parseZdoClusters(final Map descMap) {
    if (!(descMap.data instanceof List) || ((List)descMap.data).isEmpty()) return
    final Integer clusterId = descMap.clusterInt as Integer
    final String clusterName = ZdoClusterEnum[clusterId] ?: "UNKNOWN_CLUSTER (0x${descMap.clusterId})"

    if (clusterId >= 0x8000 && descMap.data.size() >= 2) {
        final String statusHex = ((List)descMap.data)[1]
        final Integer statusCode = hexStrToUnsignedInt(statusHex)
        final String statusName = ZigbeeStatusEnum[statusCode] ?: "0x${statusHex}"
        if (statusCode > 0x00) logWarn "ZDO ${clusterName} error:${statusName}"
        else logTrace "ZDO ${clusterName} success:${descMap.data}"
    } else {
        logTrace "ZDO ${clusterName} received:${descMap.data}"
    }
}

/* =========================================================================================
   MASTER UTILITY ROUTINES & LOGGING ENGINE
   ========================================================================================= */

void resetDriver() {
    logInfo "Starting full driver reset..."
    
    Object savedHour = state.healthCheckStartHour
    Object savedMinute = state.healthCheckStartMinute

    clearAllSchedules()
    clearAllAttributes()
    clearAllDriverStates()

    if (savedHour != null) state.healthCheckStartHour = savedHour
    if (savedMinute != null) state.healthCheckStartMinute = savedMinute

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
    device.supportedAttributes*.name.each { String attrName -> 
        if (attrName) device.deleteCurrentState(attrName) 
    }
    logInfo "All attributes have been cleared."
}

void clearAllSchedules() {
    logInfo "Clearing all scheduled jobs (including orphaned schedules)..."
    unschedule()
    logInfo "All scheduled jobs have been successfully cleared."
}

private void logPreferenceChanges() {
    final Map<String, String> labels = [
        powerRestore: "Power Restore Mode",
        HealthCheckInterval: "Health Check Interval",
        powerDelta: "Power Minimum Change",
        energyDelta: "Energy Minimum Change",
        amperageDelta: "Amperage Minimum Change",
        voltageDelta: "Voltage Minimum Change",
        logInfoEnable: "Info Logging",
        logErrorEnable: "Error Logging",
        logWarnEnable: "Warning Logging",
        logDebugEnable: "Debug Logging",
        logTraceEnable: "Trace Logging"
    ]

    final Map<String, String> current = [:]
    labels.each { String key, String label ->
        Object value = settings[key]
        current[key] = value == null ? "(default)" : value.toString()
    }

    final Map previous = state.preferenceSnapshot instanceof Map ? state.preferenceSnapshot as Map : null
    if (previous == null) {
        logInfo "Preferences saved."
    } else {
        final List<String> changes = []
        labels.each { String key, String label ->
            if (previous[key]?.toString() != current[key]) {
                changes << "${label}: ${current[key]}"
            }
        }
        if (changes) {
            changes.each { String change -> logInfo "Preference changed: ${change}." }
        } else {
            logDebug "Preferences saved; no values changed."
        }
    }
    state.preferenceSnapshot = current
}

private void updateAttribute(final String attribute, final Object value, final String unit = null, final String type = null, final String logLevel = "info", final String customLabel = null) {
    final String valStr = value?.toString()
    final String currentVal = device.currentValue(attribute)?.toString()

    if (currentVal == valStr) return

    final String label = customLabel ?: attribute
    final String descriptionText = "${label} is now ${value}${unit ? ' ' + unit : ''}"
    logMessage(logLevel, descriptionText)
    sendEvent(name: attribute, value: value, unit: unit, type: type, isStateChange: true, descriptionText: descriptionText)
}

private void updatePowerFactor() {
    final Object rawVoltage = device.currentValue("voltage")
    final Object rawCurrent = device.currentValue("amperage")
    final Object rawPower = device.currentValue("power")

    if (rawVoltage != null && rawCurrent != null && rawPower != null) {
        final BigDecimal rmsVoltage = rawVoltage as BigDecimal
        final BigDecimal rmsCurrent = rawCurrent as BigDecimal
        final BigDecimal activePower = rawPower as BigDecimal
        
        if (rmsVoltage > 0 && rmsCurrent > 0) { 
            BigDecimal powerFactor = calculatePowerFactor(rmsVoltage, rmsCurrent, activePower)
            if (powerFactor < -1) powerFactor = -1
            if (powerFactor > 1) powerFactor = 1
            updateAttribute("powerFactor", powerFactor.setScale(1, RoundingMode.HALF_UP), null, "digital", "debug")
        }
    }
}

private static BigDecimal calculatePowerFactor(final BigDecimal rmsVoltage, final BigDecimal rmsCurrent, final BigDecimal activePower) {
    return activePower / (rmsVoltage * rmsCurrent)
}

private boolean isDelta(final BigDecimal value, final BigDecimal previousValue, final BigDecimal minimumChange) {
    if (previousValue == null || minimumChange == null || minimumChange <= 0) return true
    boolean result = (value - previousValue).abs() >= minimumChange
    logDebug "isDelta(value: ${value}, prev:${previousValue}, min: ${minimumChange}) =${result}"
    return result
}

private String clusterLookup(final Object cluster) {
    return zigbee.clusterLookup(cluster.toInteger()) ?: "private cluster 0x${intToHexStr(cluster.toInteger())}"
}

void disableDebugLogging() {
    if (getSettingBool("logDebugEnable", false)) {
        logWarn "30 minutes have elapsed. Automatically disabling debug logging."
        device.updateSetting("logDebugEnable", [type: "bool", value: false])
    }
}

private void logMessage(String level, String msg) {
    String lowerLevel = level?.toLowerCase() ?: "info"
    String settingKey = "log${lowerLevel.capitalize()}Enable"
    Boolean defaultEnabled = (lowerLevel in ["info", "warn", "error"])

    if (getSettingBool(settingKey, defaultEnabled)) {
        log."${lowerLevel}" msg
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

// Device Model & Attribute Constants
@Field static final String POWER_METER_MODEL = "3RSP02028BZ"

@Field static final int AC_CURRENT_DIVISOR_ID = 0x0603
@Field static final int AC_CURRENT_MULTIPLIER_ID = 0x0602
@Field static final int AC_FREQUENCY_ID = 0x0300
@Field static final int AC_POWER_DIVISOR_ID = 0x0605
@Field static final int AC_POWER_MULTIPLIER_ID = 0x0604
@Field static final int AC_VOLTAGE_DIVISOR_ID = 0x0601
@Field static final int AC_VOLTAGE_MULTIPLIER_ID = 0x0600
@Field static final int ACTIVE_POWER_ID = 0x050B
@Field static final int ATTRIBUTE_READING_INFO_SET = 0x0000
@Field static final int FIRMWARE_VERSION_ID = 0x4000
@Field static final int HEALTH_CHECK_ATTR_ID = 0x0000
@Field static final int POWER_ON_OFF_ID = 0x0000
@Field static final int POWER_OVERLOAD_STATUS_ID = 0x0510
@Field static final int POWER_RESTORE_ID = 0x4003
@Field static final int RMS_CURRENT_ID = 0x0508
@Field static final int RMS_VOLTAGE_ID = 0x0505
@Field static final int METERING_UNIT_OF_MEASURE_ID = 0x0300
@Field static final int METERING_DIVISOR_ID = 0x0302
@Field static final int METERING_SUMMATION_FORMATTING_ID = 0x0303

@Field static final Map PowerRestoreOpts = [
    defaultValue: 0xFF,
    options: [ 0x00: "Off", 0x01: "On", 0xFF: "Last State" ]
]

@Field static final Map HealthCheckIntervalOpts = [
    defaultValue: 480,
    options: [ 60: "Every Hour", 240: "Every 4 Hours", 480: "Every 8 Hours", 720: "Every 12 Hours", 1440: "Every 24 Hours", 0: "Disabled" ]
]

@Field static final int COMMAND_TIMEOUT = 10
@Field static final int DELAY_MS = 200

@Field static final Map<Integer, String> ZigbeeStatusEnum = [
    0x00: "Success", 0x01: "Failure", 0x02: "Not Authorized", 0x80: "Malformed Command",
    0x81: "Unsupported COMMAND", 0x85: "Invalid Field", 0x86: "Unsupported Attribute",
    0x87: "Invalid Value", 0x88: "Read Only", 0x89: "Insufficient Space", 0x8A: "Duplicate Exists",
    0x8B: "Not Found", 0x8C: "Unreportable Attribute", 0x8D: "Invalid Data Type",
    0x8E: "Invalid Selector", 0x94: "Time out", 0x9A: "Notification Pending", 0xC3: "Unsupported Cluster"
]

@Field static final Map<Integer, String> ZdoClusterEnum = [
    0x0006: "Match Descriptor Request", 0x0013: "Device announce", 
    0x8004: "Simple Descriptor Response", 0x8005: "Active Endpoints Response", 0x8006: "Match Descriptor Response",
    0x801D: "Extended Simple Descriptor Response", 0x801E: "Extended Active Endpoint Response",
    0x8021: "Bind Response", 0x8022: "Unbind Response", 0x8023: "Bind Register Response"
]

@Field static final Map<Integer, String> ZigbeeGeneralCommandEnum = [
    0x00: "Read Attributes", 0x01: "Read Attributes Response", 0x02: "Write Attributes",
    0x03: "Write Attributes Undivided", 0x04: "Write Attributes Response", 0x05: "Write Attributes No Response",
    0x06: "Configure Reporting", 0x07: "Configure Reporting Response", 0x08: "Read Reporting Configuration",
    0x09: "Read Reporting Configuration Response", 0x0A: "Report Attributes", 0x0B: "Default Response",
    0x0C: "Discover Attributes", 0x0D: "Discover Attributes Response", 0x0E: "Read Attributes Structured",
    0x0F: "Write Attributes Structured", 0x10: "Write Attributes Structured Response",
    0x11: "Discover Commands Received", 0x12: "Discover Commands Received Response",
    0x13: "Discover Commands Generated", 0x14: "Discover Commands Generated Response",
    0x15: "Discover Attributes Extended", 0x16: "Discover Attributes Extended Response"
]