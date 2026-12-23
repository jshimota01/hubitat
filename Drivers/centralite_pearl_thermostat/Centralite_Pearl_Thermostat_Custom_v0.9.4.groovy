/**
 * CentraLite Pearl Thermostat (Custom)
 * Device Driver for Hubitat Elevation
 *
 * Purpose:
 * Custom driver for CentraLite Pearl Zigbee Thermostat featuring heating/cooling setpoint 
 * controls, custom fan circulation cycle loop, battery/power source parsing, and custom health tracking.
 *
 * ARCHITECTURAL NOTE - AUTO MODE & THERMOSTAT CONTROLLER:
 * 'auto' mode is explicitly exposed in supportedThermostatModes to allow the driver to function 
 * as a full dual-setpoint thermostat controller. This enables Hubitat Dashboard tiles and external 
 * application controllers (such as MEM) to present and orchestrate dual heating/cooling setpoints, 
 * automatically issuing system commands across heating, cooling, and idle states as ambient 
 * conditions require.
 *
 * Temperature Calibration Architecture:
 * - Temperature offset adjustments are applied strictly at the driver layer via hardware calibration
 *   attribute 0x0201:0x0010. Downstream applications (such as MEM) consume the calibrated 'temperature' 
 *   attribute directly without applying secondary offsets.
 *
 * Notes:
 * Custom Health Check Implementation
 * - Intentionally NOT using Hubitat's native 'Health Check' capability.
 * - Externally powered operation uses active ZCL request/response checks.
 * - Battery-only operation uses genuine unsolicited Zigbee reports and an internal watchdog.
 * - Battery voltage and percentage reporting remain independent of power-source health strategy.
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
 * v0.9.4    12/22/26    jshimota    Debounced duplicate Refresh calls; decoded ZCL Configure Reporting and Write Attributes responses with status diagnostics; identified inbound On/Off cluster commands without changing thermostat behavior; improved handling of unrecognized ZCL commands and frame diagnostics.
 * v0.9.3    12/22/26    jshimota    Clarified Health Check Interval as externally-powered only; decoded ZDO Bind Responses (cluster 0x8021); implemented Centralite 3157100 voltage-derived battery percentage using the documented Zigbee2MQTT 3V_1500_2800 curve; removed unsupported percentage polling/configuration; decoded ZDO Bind Responses and corrected Basic-cluster power-source labels.
 * v0.9.2    12/22/26    jshimota    Operational logging improvements: added device-label-prefixed driver logs, lifecycle/command summaries, and Debug/Trace visibility for unchanged Zigbee reports while preserving event deduplication.
 * v0.9.1    12/22/26    jshimota    Reordered preferences so Health Check Interval appears second for a more compact preference layout.
 * v0.9.0    12/22/26    jshimota    Added power-source-aware health monitoring; separated continuous battery voltage/percentage reporting; added battery-only passive watchdog and corrected Zigbee battery attribute handling.
 * v0.8.9    10/14/26    jshimota    Log Deduplication Refactor: Removed redundant device.displayName prepending from descriptionText and logMessage to eliminate duplicate device name prefixes in Hubitat system event logs.
 * v0.8.8    10/10/26    jshimota    Narrow Setpoint Logging Fix: Suppressed individual setpoint info logs in parse() for Zigbee clusters 0x0011 and 0x0012 by passing emitLog = false while preserving Hubitat attribute events. Formatted consolidated setpoint logs to 'Heating setpoint is now XX °F and cooling setpoint is now YY °F' in processSetpoint() and initialize(). Bypassed log emission on no-op commands. Consolidated Setpoint Logging: Combined dual-setpoint processSetpoint logs into a single log entry to prevent log splitting and allow deduplication routines to catch redundant commands.
 * v0.8.7    10/10/26    jshimota    Setpoint Description Simplification: Streamlined thermostatSetpoint log descriptors to 'Cooling setpoint' and 'Heating setpoint' for clean descriptionText logs.
 * v0.8.6    10/10/26    jshimota    Setpoint Deduplication & Health Check Race Condition Fix: Added value-equivalence checks in processSetpoint() and auto() to eliminate duplicate commands/events when setpoints remain unchanged. Updated updateAttribute() phrasing to 'was updated to' for sensor metrics (temperature/battery/powerSource) vs 'was set to' for commands. Explicitly identified 'Heating active target' and 'Cooling active target' in thermostatSetpoint descriptors. Removed automatic executeHealthCheck() from configure() and increased COMMAND_TIMEOUT to 15s to prevent false offline transitions during preferences save.
 * v0.8.5    10/10/26    jshimota    Setpoint Log Deduplication & Disambiguation: Disambiguated thermostatSetpoint log descriptor to 'Thermostat setpoint (active target)' to eliminate duplicate 'Cooling/Heating setpoint was set to...' info entries during attribute updates.
 * v0.8.4    10/10/26    jshimota    Setpoint & Temperature Precision Refactor: Enforced whole-number integer values for setpoint attributes (heatingSetpoint, coolingSetpoint, thermostatSetpoint) while maintaining preference-driven fixed precision string formatting for ambient temperature attribute display (e.g., 70.00 for 2 decimals, 70.0 for 1 decimal). Re-evaluates ambient temperature precision on updated().
 * v0.8.3    10/10/26    jshimota    Opposing Setpoint Hardware Dispatch Correction: Refactored processSetpoint to dispatch a dedicated Zigbee write attribute command frame for the opposing setpoint whenever scale-aware separation enforcement (2.0 °F / 1.0 °C) forces a setpoint adjustment. Keeps physical hardware registers synchronized with Hubitat attributes.
 * v0.8.2    10/08/26    jshimota    Integer Log Formatting Refactor: Standardized driver log messages and descriptionText string outputs to present setpoint temperatures formatted as whole integers to eliminate event log clutter, while preserving underlying BigDecimal floating precision across state storage and Zigbee cluster messaging.
 * v0.8.1    10/08/26    jshimota    Setpoint Precision & Boundary Hardening Refactor: Decoupled setpoint parsing from tempPrecision by implementing getSetpointTemperature() (locked to 2 decimal places) to preserve exact setpoint reporting. Hardened processSetpoint to enforce 2.0°F setpoint separation after applying min/max hardware clamps.
 * v0.8.0    10/08/26    jshimota    Setpoint Precision Refactor: Preserved BigDecimal setpoint precision in processSetpoint without integer truncation. Converted setpoint commands to precise Zigbee 0.01°C raw integer writes to support decimal precision contracts with external controllers like MEM.
 * v0.7.9    09/25/26    jshimota    Setpoint Log Disambiguation Refactor: Updated all setpoint log messages, descriptionText entries, and processSetpoint dispatches to explicitly state 'Heating setpoint' and 'Cooling setpoint' instead of generic 'thermostatSetpoint' or camelCase attribute keys.
 * v0.7.8    09/14/26    jshimota    Optimized markHealthCheckSuccess to emit isStateChange: false to refresh lastActivity without event history log clutter.
 * v0.7.7    09/11/26    jshimota    Hardened Health Check state engine: isolated health validation to cluster 0x0000:0x0007, unscheduled stale command timeouts on initialize/execute, and updated getTemperature BigDecimal initialization.
 * v0.7.6    09/11/26    jshimota    Purged all internal ping nomenclature and fully synchronized Health Check architecture with Driver Template v1.0.11 / RGB Bulb driver standards.
 * v0.7.5    09/11/26    jshimota    Forced healthStatus sendEvent with isStateChange: true in parse() to ensure Hubitat updates platform lastActivity timestamp.
 * v0.7.4    09/08/26    jshimota    Refined lockDashboardToAuto execution path and updated attribute mapping for dual-setpoint MEM controller support.
 * v0.7.3    09/08/26    jshimota    Restructured setThermostatMode and auto() fallback handling to align with physicalThermostatMode tracking.
 * v0.7.2    09/01/26    jshimota    Updated header notice to accurately reflect auto mode implementation for Dashboard and MEM thermostat controller functionality.
 * v0.7.1    09/01/26    jshimota    Documented 'auto' mode architecture for external manager (MEM) orchestration in header comments and method stubs.
 * v0.7.0    09/01/26    jshimota    Exposed 'auto' mode in supportedThermostatModes and enabled physical auto() command for external manager (MEM) orchestration.
 * v0.6.9    08/31/26    jshimota    Added 'tempPrecision' preference strictly isolated to device ambient temperature parsing (0, 1, or 2 decimals). Setpoints remain locked to whole integers.
 * v0.6.8    08/31/26    jshimota    Standardized log and descriptionText unit formatting across temperature (°F/°C) and percentage (%) attributes to ' [Value] [Unit]'.
 * v0.6.7    08/31/26    jshimota    Fixed case-sensitive heatingSetpoint attribute check bug in changeSetpoint() fallback logic.
 * v0.6.6    08/31/26    jshimota    Separated physical thermostatFanMode (on/auto/off/circulate) from thermostatFanControlSource (local/external). Documented driver-level temperature calibration contract.
 * v0.6.5    08/31/26    jshimota    Hardened 'ext' fan control mode. Preserved 'ext' attribute state while permitting physical fanOn() and fanAuto() Zigbee frame execution from external applications.
 * v0.6.4    08/31/26    jshimota    Removed enableFanCommands preference switch and fanModeNote operational note. Streamlined fan mode bypass to check for 'ext' state.
 * v0.6.3    08/31/26    jshimota    Added 'ext' option to supportedThermostatFanModes JSON array and GUI command dropdown. Updated command execution logic and GUI notes.
 * v0.6.2    08/31/26    jshimota    Refined enableFanCommands preference description text.
 * v0.6.1    08/31/26    jshimota    Added explicit GUI parameter descriptions to Fan commands notifying user that fan mode commands are only functional when enabled in preferences.
 * v0.6.0    08/31/26    jshimota    Added enableFanCommands preference switch to bypass physical fan cluster execution when managed externally (e.g., via MEM app). Updated GUI preferences guidance text.
 * v0.5.0    08/31/26    jshimota    Applied Driver Template v1.0.10: Standardized logging engine, phase-anchored custom Health Check, single-shot version demarcation, master utility routines, and updated GUI controls.
 **/
 
static String version() { return '0.9.4' }
def timeStamp() { return "2026/10/14 10:45 AM" }

import hubitat.zigbee.zcl.DataType
import groovy.transform.Field
import java.math.RoundingMode

metadata {
    definition(
        name: "CentraLite Pearl Thermostat (Custom)",
        namespace: "jshimota",
        author: "James Shimota",
        importUrl: "https://raw.githubusercontent.com/jshimota01/hubitat/main/Drivers/centralite_pearl_thermostat/centralite_pearl_thermostat_custom.groovy"
    ) {
        capability "Actuator"
        capability "Battery"
        capability "Configuration"
        capability "Refresh"
        capability "Sensor"
        capability "TemperatureMeasurement"
        capability "Thermostat"

        // Commands
        command "Health Check"
        command "fanOff"
        command "initialize"
        command "lowerCoolingSetpointLevel"
        command "lowerHeatingSetpointLevel"
        command "raiseCoolingSetpointLevel"
        command "raiseHeatingSetpointLevel"
        command "resetDriver"
        command "toggleHoldMode"

        command "setCoolingSetpoint", [[name: "degrees", type: "NUMBER", description: "Cooling Setpoint in degrees"]]
        command "setHeatingSetpoint", [[name: "degrees", type: "NUMBER", description: "Heating Setpoint in degrees"]]
        command "setThermostatFanControlSource", [[name: "source*", type: "ENUM", description: "Select 'external' when fan circulation is managed by an external application like MEM.", constraints: ["local", "external"]]]

        // Attributes
        attribute "healthStatus", "enum", ["unknown", "offline", "online"]
        attribute "powerSource", "string"
        attribute "batteryVoltage", "number"
        attribute "supportedThermostatModes", "JSON_OBJECT"
        attribute "supportedThermostatFanModes", "JSON_OBJECT"
        attribute "thermostatFanCycleState", "enum", ["on", "off"]
        attribute "thermostatFanControlSource", "enum", ["local", "external"]
        attribute "thermostatFanModes", "JSON_OBJECT"
        attribute "thermostatHoldMode", "string"
        attribute "thermostatRunMode", "string"
        attribute "physicalThermostatMode", "string"

        fingerprint profileId: "0104", inClusters: "0000,0001,0003,0020,0201,0202,0204,0B05", outClusters: "000A,0019", manufacturer: "Centralite", model: "3157100", deviceJoinName: "CentraLite Pearl Thermostat (Custom)"
    }

    preferences {
        input name: "lockDashboardToAuto", type: "bool", title: "<b>Lock Dashboard Tile to 'Auto' Mode</b>", description: "<i><b>Note:</b> This setting strictly forces the 'thermostatMode' attribute to stay in 'auto' so Hubitat Dashboard tiles preserve the dual-setpoint view. Physical mode commands (heat, cool, off) are tracked independently via 'physicalThermostatMode'.</i>", defaultValue: true, required: true
        input name: "HealthCheckInterval", type: "enum", title: "<b>Health Check Interval</b>", options: HealthCheckIntervalOpts.options, defaultValue: HealthCheckIntervalOpts.defaultValue, description: "<i>Controls the active Health Check interval when externally powered (24VAC/DC). Battery-only operation uses device-initiated monitoring; this setting does not apply.</i>"
        input name: "tempOffset", type: "decimal", title: "<b>Temperature Offset</b>", description: "<i>Adjust temperature readings by -4.5 to +4.5 degrees. (Applied at driver layer).</i>", defaultValue: 0.0, range: "-4.5..4.5"
        input name: "tempPrecision", type: "enum", title: "<b>Device Temperature Display Precision</b>", options: ["0": "0 Decimals (Whole Number - e.g., 72)", "1": "1 Decimal (e.g., 71.8)", "2": "2 Decimals (e.g., 71.82)"], defaultValue: "1", description: "<i>Controls decimal precision for reported device ambient temperature attribute only.</i>"

        // Independent Logging Switches
        input name: "logInfoEnable", type: "bool", title: "Logging - Enable Info Logging", defaultValue: true, required: true
        input name: "logErrorEnable", type: "bool", title: "Logging - Enable Error Logging", defaultValue: true, required: true
        input name: "logWarnEnable", type: "bool", title: "Logging - Enable Warning Logging", defaultValue: true, required: true
        input name: "logDebugEnable", type: "bool", title: "Logging - Enable Debug Logging", defaultValue: false, required: true
        input name: "logTraceEnable", type: "bool", title: "Logging - Enable Trace Logging", defaultValue: false, required: true
    }
}

private void checkAndLogVersionDemarcation() {
    String currentVer = version()
    if (state.driverVersion != currentVer) {
        logTrace "=================== DRIVER VERSION UPDATE: v${currentVer} (${timeStamp()}) ==================="
        state.driverVersion = currentVer
    }
}

/* =========================================================================================
   HUBITAT LIFECYCLE ROUTINES
   ========================================================================================= */

void installed() {
    checkAndLogVersionDemarcation()
    logInfo "Installing CentraLite Pearl Thermostat (Custom) v${version()} (${timeStamp()})..."
    initializeHealthCheckPhase()
    sendEvent(name: "healthStatus", value: "unknown")
    initialize(true)
}

void updated() {
    checkAndLogVersionDemarcation()
    logInfo "Preferences updated"
    initialize(false)
    
    if (device.currentValue("temperature") != null) {
        try {
            BigDecimal rawTemp = state.lastRawTemperature as BigDecimal
            if (rawTemp != null) {
                updateAttribute("temperature", formatTemperaturePrecision(rawTemp), getTemperatureScale(), "physical")
            } else {
                BigDecimal currentTemp = new BigDecimal(device.currentValue("temperature").toString())
                updateAttribute("temperature", formatTemperaturePrecision(currentTemp), getTemperatureScale(), "physical")
            }
        } catch (Exception e) {
            logDebug "Could not re-format current ambient temperature on preference update: ${e.message}"
        }
    }

    runIn(1, "configure")
}

void initialize(Boolean isInstall = false) {
    logInfo "Initialize started${isInstall ? ' (installation)' : ''}..."
    checkAndLogVersionDemarcation()
    unschedule("disableDebugLogging")
    unschedule("deviceCommandTimeout")
    unschedule("batteryDeviceWatchdog")

    state.healthCheckPending = false

    if (device.currentValue("healthStatus") == null) sendEvent(name: "healthStatus", value: "unknown")

    def fanOptionsList = ["on", "auto", "off", "circulate"] 
    sendEvent(name: "thermostatFanModes", value: groovy.json.JsonOutput.toJson(fanOptionsList))
    sendEvent(name: "supportedThermostatFanModes", value: groovy.json.JsonOutput.toJson(fanOptionsList))
    
    def systemModesList = ["off", "heat", "cool", "auto", "emergencyHeat"] 
    sendEvent(name: "supportedThermostatModes", value: groovy.json.JsonOutput.toJson(systemModesList)) 

    if (device.currentValue("thermostatFanControlSource") == null) sendEvent(name: "thermostatFanControlSource", value: "local")
    if (device.currentValue("powerSource") == null) sendEvent(name: "powerSource", value: "unknown") 
    if (device.currentValue("thermostatOperatingState") == null) sendEvent(name: "thermostatOperatingState", value: "idle")
    if (device.currentValue("temperature") == null) updateAttribute("temperature", formatTemperaturePrecision(70.00g), getTemperatureScale(), "digital")
    
    // Suppress individual logs during initialization to emit a single consolidated summary log
    if (device.currentValue("heatingSetpoint") == null) updateAttribute("heatingSetpoint", 68, getTemperatureScale(), "digital", "Heating setpoint", false)
    if (device.currentValue("coolingSetpoint") == null) updateAttribute("coolingSetpoint", 74, getTemperatureScale(), "digital", "Cooling setpoint", false)
    if (device.currentValue("thermostatSetpoint") == null) updateAttribute("thermostatSetpoint", 68, getTemperatureScale(), "digital", "Heating setpoint", false)

    Object initHeat = device.currentValue("heatingSetpoint")
    Object initCool = device.currentValue("coolingSetpoint")
    String scale = getTemperatureScale()
    String heatStr = (initHeat != null) ? "${initHeat}" : "--"
    String coolStr = (initCool != null) ? "${initCool}" : "--"
    logInfo "Heating setpoint is now ${heatStr} °${scale} and cooling setpoint is now ${coolStr} °${scale}"

    if (getSettingBool("lockDashboardToAuto", true)) {
        updateAttribute("thermostatMode", "auto")
    } else if (device.currentValue("thermostatMode") == null) {
        sendEvent(name: "thermostatMode", value: "off")
    }

    // Power-source-aware health strategy. Unknown retains the established active
    // strategy until the first Basic-cluster power-source response is received.
    applyPowerSourceHealthStrategy(device.currentValue("powerSource")?.toString() ?: "unknown", true)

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

    logInfo "Initialize completed. Power source: ${device.currentValue('powerSource') ?: 'unknown'}; health strategy: ${isBatteryOnlyPowerSource(device.currentValue('powerSource')?.toString()) ? 'device-initiated' : 'active request/response'}."
    runIn(2, "refresh")
}

List<String> configure() {
    checkAndLogVersionDemarcation()
    logInfo "Configure started: preparing thermostat and battery attribute reporting..."

    List<String> cmds = zigbee.batteryConfig() +
               zigbee.configureReporting(0x0201, 0x0000, DataType.INT16, 10, 600, 50) +
               zigbee.configureReporting(0x0201, 0x0011, DataType.INT16, 5, 300, 50) +
               zigbee.configureReporting(0x0201, 0x0012, DataType.INT16, 5, 300, 50) +
               zigbee.configureReporting(0x0201, 0x001C, DataType.ENUM8, 5, 300, 1) +
               zigbee.configureReporting(0x0201, 0x0029, DataType.BITMAP16, 5, 300, 1) +
               zigbee.configureReporting(0x0201, 0x0023, DataType.ENUM8, 5, 300, 1) +
               zigbee.configureReporting(0x0202, 0x0000, DataType.ENUM8, 5, 300, 1) +
               zigbee.configureReporting(0x0001, 0x0020, DataType.UINT8, 3600, 21600, 1)

    if (settings?.tempOffset != null) {
        BigDecimal offset = settings.tempOffset as BigDecimal
        double celsiusOffset = (getTemperatureScale() == "C") ? offset.doubleValue() : (offset.doubleValue() / 1.8)
        int rawOffset = Math.round(celsiusOffset * 10).toInteger()
        cmds += zigbee.writeAttribute(0x0201, 0x0010, DataType.INT8, rawOffset)
    }

    logInfo "Configure prepared ${cmds?.size() ?: 0} Zigbee command(s), including battery voltage reporting (Pearl battery percentage is derived from voltage)."
    logDebug "Configure command payload: ${cmds}"
    return cmds
}

List<String> refresh() {
    // Hubitat can invoke refresh through closely-spaced lifecycle/UI paths.
    // Debounce only duplicate invocations; do not suppress later user refreshes.
    long refreshNow = now()
    Long lastRefresh = state.lastRefreshRequestEpoch instanceof Number ? state.lastRefreshRequestEpoch as Long : null
    if (lastRefresh != null && (refreshNow - lastRefresh) < 2000L) {
        logDebug "Duplicate Refresh invocation suppressed (${refreshNow - lastRefresh} ms after the previous request)."
        return []
    }
    state.lastRefreshRequestEpoch = refreshNow
    logInfo "Refresh started: requesting power source, thermostat state, setpoints, fan state, and battery readings..."
    List<String> cmds = zigbee.readAttribute(0x0000, 0x0007) + 
           zigbee.readAttribute(0x0201, 0x0000) + 
           zigbee.readAttribute(0x0201, 0x0010) + 
           zigbee.readAttribute(0x0201, 0x0011) + 
           zigbee.readAttribute(0x0201, 0x0012) + 
           zigbee.readAttribute(0x0201, 0x001C) + 
           zigbee.readAttribute(0x0201, 0x001E) + 
           zigbee.readAttribute(0x0201, 0x0023) + 
           zigbee.readAttribute(0x0201, 0x0029) + 
           zigbee.readAttribute(0x0001, 0x0020) + 
           zigbee.readAttribute(0x0202, 0x0000)
    logInfo "Refresh prepared ${cmds?.size() ?: 0} Zigbee read command(s)."
    logDebug "Refresh command payload: ${cmds}"
    return cmds
}

/* =========================================================================================
   COMMAND IMPLEMENTATIONS
   ========================================================================================= */

void setThermostatFanControlSource(String value) {
    if (value == null) return
    String norm = value.toLowerCase().trim()
    if (norm in ["local", "external"]) {
        logInfo "Thermostat Fan Control Source set to '${norm}'"
        updateAttribute("thermostatFanControlSource", norm)
        if (norm == "external") unschedule("runCirculateCycle")
    } else {
        logError "Invalid fan control source requested: ${value}"
    }
}

void raiseHeatingSetpointLevel() { changeSetpoint("heatingSetpoint", 1) }
void lowerHeatingSetpointLevel() { changeSetpoint("heatingSetpoint", -1) }
void raiseCoolingSetpointLevel() { changeSetpoint("coolingSetpoint", 1) }
void lowerCoolingSetpointLevel() { changeSetpoint("coolingSetpoint", -1) }

private void changeSetpoint(String attributeName, int delta) {
    def currentVal = device.currentValue(attributeName) ?: (attributeName == "heatingSetpoint" ? 68 : 74)
    BigDecimal nextLevel = (currentVal as BigDecimal) + delta
    if (attributeName == "heatingSetpoint") setHeatingSetpoint(nextLevel) else setCoolingSetpoint(nextLevel)
}

void toggleHoldMode() {
    String currentHoldMode = device.currentValue("thermostatHoldMode") ?: "holdOff"
    if (currentHoldMode == "holdOn") holdOff() else holdOn()
}

void setThermostatMode(String value) {
    if (value == null) return
    logDebug "setThermostatMode requested: ${value}"
    String normalizedValue = value.toLowerCase().replaceAll(/\s+(.)/) { match, group -> group.toUpperCase() }
    if (normalizedValue == "emergencyheat") normalizedValue = "emergencyHeat"
    
    switch(normalizedValue) {
        case "off": off(); break
        case "cool": cool(); break
        case "heat": heat(); break
        case "emergencyHeat": emergencyHeat(); break
        case "auto": auto(); break
        default:
            logError "Unsupported thermostat mode requested: ${value}"
            break
    }
}

void setThermostatFanMode(String value) { 
    if (value == null) return
    String normValue = value.toLowerCase().trim()
    if (normValue in ["fanon", "on"]) fanOn()
    else if (normValue in ["fanauto", "auto"]) fanAuto()
    else if (normValue in ["fanoff", "off"]) fanOff()
    else if (normValue in ["fancirculate", "circulate"]) fanCirculate()
    else logError "Unsupported fan mode requested: ${value}"
}

void setThermostatHoldMode(String value) {
    if (value == null) return
    String norm = value.toLowerCase().trim()
    if (norm in ["holdon", "on", "true"]) holdOn()
    else if (norm in ["holdoff", "off", "false"]) holdOff()
    else logError "Invalid hold mode requested: ${value}"
}

List<String> off() {
    logInfo "Setting physical thermostat mode to Off"
    updateModeState("off")
    return zigbee.writeAttribute(0x0201, 0x1C, DataType.ENUM8, 0)
}

List<String> cool() {
    logInfo "Setting physical thermostat mode to Cool"
    updateModeState("cool")
    return zigbee.writeAttribute(0x0201, 0x1C, DataType.ENUM8, 3)
}

List<String> heat() {
    logInfo "Setting physical thermostat mode to Heat"
    updateModeState("heat")
    return zigbee.writeAttribute(0x0201, 0x1C, DataType.ENUM8, 4)
}

List<String> emergencyHeat() {
    logInfo "Setting physical thermostat mode to Emergency Heat"
    updateModeState("emergencyHeat")
    return zigbee.writeAttribute(0x0201, 0x1C, DataType.ENUM8, 5)
}

List<String> auto() {
    logInfo "Setting thermostat mode to Auto"
    updateModeState("auto")
    
    def temp = device.currentValue("temperature") ?: 70.00g
    def hSp = device.currentValue("heatingSetpoint") ?: 68
    def cSp = device.currentValue("coolingSetpoint") ?: 74
    
    BigDecimal tempBd = (temp instanceof BigDecimal) ? (temp as BigDecimal) : new BigDecimal(temp.toString())
    BigDecimal cSpBd = new BigDecimal(cSp.toString())
    
    def targetSp = (tempBd >= cSpBd) ? Math.round(cSpBd) as Integer : Math.round(new BigDecimal(hSp.toString())) as Integer
    String spLabel = (tempBd >= cSpBd) ? "Cooling setpoint" : "Heating setpoint"
    updateAttribute("thermostatSetpoint", targetSp, getTemperatureScale(), "digital", spLabel)
    
    return zigbee.writeAttribute(0x0201, 0x1C, DataType.ENUM8, 1)
}

private void updateModeState(String newMode) {
    updateAttribute("physicalThermostatMode", newMode)
    if (getSettingBool("lockDashboardToAuto", true)) {
        updateAttribute("thermostatMode", "auto")
    } else {
        updateAttribute("thermostatMode", newMode)
    }
}

List<String> on() { return fanOn() }

List<String> fanOn() {
    logInfo "Executing physical fanOn command"
    unschedule("runCirculateCycle") 
    updateAttribute("thermostatFanMode", "on", null, "digital")
    return zigbee.writeAttribute(0x0202, 0x00, DataType.ENUM8, 4)
}

List<String> fanAuto() {
    logInfo "Executing physical fanAuto command"
    unschedule("runCirculateCycle") 
    updateAttribute("thermostatFanMode", "auto", null, "digital")
    return zigbee.writeAttribute(0x0202, 0x00, DataType.ENUM8, 5)
}

List<String> fanOff() {
    logInfo "Executing physical fanOff command"
    unschedule("runCirculateCycle") 
    updateAttribute("thermostatFanMode", "off", null, "digital")
    return zigbee.writeAttribute(0x0202, 0x00, DataType.ENUM8, 0)
}

void fanCirculate() {
    if (device.currentValue("thermostatFanControlSource") == "external") {
        logInfo "fanCirculate command ignored (Control Source is set to 'external')."
        return
    }
    logInfo "Setting thermostat fan mode to Circulate (30m Loop)"
    unschedule("runCirculateCycle")
    updateAttribute("thermostatFanMode", "circulate", null, "digital")
    runCirculateCycle([targetState: "on"])
}

void runCirculateCycle(Map data = [:]) {
    if (device.currentValue("thermostatFanControlSource") == "external" || device.currentValue("thermostatFanMode") != "circulate") return

    String targetState = data?.targetState
    if (targetState == null) {
        String lastCycleState = device.currentValue("thermostatFanCycleState") ?: "off"
        targetState = (lastCycleState == "on") ? "off" : "on"
    }

    sendEvent(name: "thermostatFanCycleState", value: targetState, isStateChange: true, displayed: false)

    if (targetState == "on") {
        logDebug "Circulation Loop: Turning Fan ON"
        sendHubCommand(new hubitat.device.HubAction(zigbee.writeAttribute(0x0202, 0x00, DataType.ENUM8, 4)[0], hubitat.device.Protocol.ZIGBEE))
        runIn(1800, "runCirculateCycle", [overwrite: true, data: [targetState: "off"]])
    } else {
        logDebug "Circulation Loop: Setting Fan to AUTO"
        sendHubCommand(new hubitat.device.HubAction(zigbee.writeAttribute(0x0202, 0x00, DataType.ENUM8, 5)[0], hubitat.device.Protocol.ZIGBEE))
        runIn(1800, "runCirculateCycle", [overwrite: true, data: [targetState: "on"]])
    }
}

List<String> holdOn() {
    logInfo "Setting Hold Mode to On"
    updateAttribute("thermostatHoldMode", "holdOn")
    return zigbee.writeAttribute(0x0201, 0x23, DataType.ENUM8, 1)
}

List<String> holdOff() {
    logInfo "Setting Hold Mode to Off"
    updateAttribute("thermostatHoldMode", "holdOff")
    return zigbee.writeAttribute(0x0201, 0x23, DataType.ENUM8, 0)
}

List<String> setHeatingSetpoint(degrees) {
    return processSetpoint(degrees, 0x12)
}

List<String> setCoolingSetpoint(degrees) {
    return processSetpoint(degrees, 0x11)
}

private List<String> processSetpoint(degrees, int attributeId) { 
    if (degrees == null || !degrees.toString().isNumber()) return []
    
    boolean isC = (getTemperatureScale() == "C") 
    BigDecimal maxTemp = isC ? 44.00g : 86.00g 
    BigDecimal minTemp = isC ? 7.00g : 30.00g 
    BigDecimal minSep = isC ? 1.00g : 2.00g
    
    BigDecimal numDegrees = new BigDecimal(degrees.toString()).setScale(2, RoundingMode.HALF_UP)
    if (numDegrees < minTemp) numDegrees = minTemp
    if (numDegrees > maxTemp) numDegrees = maxTemp
    
    Integer intDegrees = Math.round(numDegrees) as Integer
    String attrName = (attributeId == 0x12) ? "heatingSetpoint" : "coolingSetpoint" 
    String setpointLabel = (attributeId == 0x12) ? "Heating setpoint" : "Cooling setpoint"

    Object currentAttrVal = device.currentValue(attrName)
    if (currentAttrVal != null && currentAttrVal.toString().isNumber()) {
        Integer currentInt = Math.round(new BigDecimal(currentAttrVal.toString())) as Integer
        if (currentInt == intDegrees) {
            logDebug "${setpointLabel} already at target value (${intDegrees} °${getTemperatureScale()}). Skipping redundant Zigbee write frame."
            return []
        }
    }

    List<String> cmds = []

    BigDecimal currentCooling = (attrName == "heatingSetpoint" && device.currentValue("coolingSetpoint") != null) ? new BigDecimal(device.currentValue("coolingSetpoint").toString()) : null
    BigDecimal currentHeating = (attrName == "coolingSetpoint" && device.currentValue("heatingSetpoint") != null) ? new BigDecimal(device.currentValue("heatingSetpoint").toString()) : null

    Integer targetHeat = (attrName == "heatingSetpoint") ? intDegrees : (currentHeating != null ? Math.round(currentHeating) as Integer : null)
    Integer targetCool = (attrName == "coolingSetpoint") ? intDegrees : (currentCooling != null ? Math.round(currentCooling) as Integer : null)

    if (attrName == "heatingSetpoint" && currentCooling != null) {
        if (currentCooling - numDegrees < minSep) {
            BigDecimal adjCooling = numDegrees + minSep
            if (adjCooling <= maxTemp) {
                Integer adjCoolInt = Math.round(adjCooling) as Integer
                targetCool = adjCoolInt
                updateAttribute("coolingSetpoint", adjCoolInt, getTemperatureScale(), "digital", "Cooling setpoint", false)
                double adjCoolCelsius = isC ? adjCooling.doubleValue() : fahrenheitToCelsius(adjCooling.doubleValue())
                int adjCoolRaw = Math.round(adjCoolCelsius * 100).toInteger()
                cmds += zigbee.writeAttribute(0x0201, 0x11, DataType.INT16, adjCoolRaw)
            }
        }
    } else if (attrName == "coolingSetpoint" && currentHeating != null) {
        if (numDegrees - currentHeating < minSep) {
            BigDecimal adjHeating = numDegrees - minSep
            if (adjHeating >= minTemp) {
                Integer adjHeatInt = Math.round(adjHeating) as Integer
                targetHeat = adjHeatInt
                updateAttribute("heatingSetpoint", adjHeatInt, getTemperatureScale(), "digital", "Heating setpoint", false)
                double adjHeatCelsius = isC ? adjHeating.doubleValue() : fahrenheitToCelsius(adjHeating.doubleValue())
                int adjHeatRaw = Math.round(adjHeatCelsius * 100).toInteger()
                cmds += zigbee.writeAttribute(0x0201, 0x12, DataType.INT16, adjHeatRaw)
            }
        }
    }

    double celsius = isC ? numDegrees.doubleValue() : fahrenheitToCelsius(numDegrees.doubleValue()) 
    int finalValue = Math.round(celsius * 100).toInteger() 

    // Consolidated single log output for setpoint command execution
    String scale = getTemperatureScale()
    String heatStr = (targetHeat != null) ? "${targetHeat}" : "--"
    String coolStr = (targetCool != null) ? "${targetCool}" : "--"
    logInfo "Heating setpoint is now ${heatStr} °${scale} and cooling setpoint is now ${coolStr} °${scale}"
    
    updateAttribute(attrName, intDegrees, getTemperatureScale(), "digital", setpointLabel, false)
    updateAttribute("thermostatSetpoint", intDegrees, getTemperatureScale(), "digital", setpointLabel, false)
    
    cmds += zigbee.writeAttribute(0x0201, attributeId, DataType.INT16, finalValue)
    return cmds
}

/* =========================================================================================
   HEALTH CHECK ROUTINE TEMPLATE
   ========================================================================================= */

void "Health Check"() {
    logInfo "Manual Health Check command requested."
    List<String> cmds = executeHealthCheck()
    if (cmds) sendHubCommand(new hubitat.device.HubMultiAction(cmds, hubitat.device.Protocol.ZIGBEE))
}

void executeHealthCheckScheduled() {
    logDebug "Scheduled Health Check triggered."
    List<String> cmds = executeHealthCheck()
    if (cmds) sendHubCommand(new hubitat.device.HubMultiAction(cmds, hubitat.device.Protocol.ZIGBEE))
}

private List<String> executeHealthCheck() {
    // Active requests are only appropriate for externally powered operation.
    if (isBatteryOnlyPowerSource(device.currentValue("powerSource")?.toString())) {
        logDebug "Active Health Check skipped because power source is battery-only."
        return []
    }
    logInfo "Health Check started: reading Basic cluster attribute 0x0007 (power source)."
    unschedule("deviceCommandTimeout")
    state.healthCheckPending = true
    scheduleCommandTimeoutCheck()
    return zigbee.readAttribute(0x0000, 0x0007)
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
    logInfo "Scheduling active Health Check every ${intervalMin} minutes anchored at ${String.format('%02d:%02d', h, m)} daily"
    switch (intervalMin) {
        case 60: schedule("0 ${m} * ? * * *", methodToSchedule); break
        case 240: schedule("0 ${m} ${[0,4,8,12,16,20].collect{(it+h)%24}.sort().join(',')} ? * * *", methodToSchedule); break
        case 480: schedule("0 ${m} ${[0,8,16].collect{(it+h)%24}.sort().join(',')} ? * * *", methodToSchedule); break
        case 720: schedule("0 ${m} ${[0,12].collect{(it+h)%24}.sort().join(',')} ? * * *", methodToSchedule); break
        case 1440: schedule("0 ${m} ${h} ? * * *", methodToSchedule); break
        default: schedule("0 */${intervalMin} * ? * * *", methodToSchedule); break
    }
}

private boolean isBatteryOnlyPowerSource(String source) {
    return source?.equalsIgnoreCase("Battery") || source?.equalsIgnoreCase("Battery-only")
}

private void applyPowerSourceHealthStrategy(String source, boolean initializing = false) {
    String normalized = source ?: "unknown"
    unschedule("executeHealthCheckScheduled")
    unschedule("deviceCommandTimeout")
    state.healthCheckPending = false

    if (isBatteryOnlyPowerSource(normalized)) {
        logInfo "Power source is battery-only; switching to device-initiated health monitoring."
        unschedule("batteryDeviceWatchdog")
        Long lastReport = state.lastDeviceReportEpoch instanceof Number ? state.lastDeviceReportEpoch as Long : null
        if (lastReport != null) {
            long elapsed = Math.max(0L, now() - lastReport)
            long remaining = Math.max(1L, BATTERY_DEVICE_TIMEOUT_MS - elapsed)
            runIn(Math.max(1, (int)Math.ceil(remaining / 1000.0d)), "batteryDeviceWatchdog", [overwrite: true])
        } else {
            // Give a newly installed/updated battery-only device one full grace window.
            runIn((int)(BATTERY_DEVICE_TIMEOUT_MS / 1000L), "batteryDeviceWatchdog", [overwrite: true])
        }
    } else {
        unschedule("batteryDeviceWatchdog")
        final int interval = settings?.HealthCheckInterval != null ? settings.HealthCheckInterval.toInteger() : 480
        if (interval > 0) scheduleHealthCheck("executeHealthCheckScheduled", interval)
        else unschedule("executeHealthCheckScheduled")
        if (!initializing) logInfo "Power source is externally powered or not yet identified; using active Health Check strategy."
    }
}

private void scheduleCommandTimeoutCheck(final int delay = COMMAND_TIMEOUT) {
    runIn(delay, "deviceCommandTimeout", [overwrite: true])
}

void deviceCommandTimeout() {
    if (isBatteryOnlyPowerSource(device.currentValue("powerSource")?.toString())) return
    logWarn "Health Check failed: No response received within ${COMMAND_TIMEOUT} seconds (device offline?)"
    state.healthCheckPending = false
    updateAttribute("healthStatus", "offline")
}

void batteryDeviceWatchdog() {
    if (!isBatteryOnlyPowerSource(device.currentValue("powerSource")?.toString())) return
    Long lastReport = state.lastDeviceReportEpoch instanceof Number ? state.lastDeviceReportEpoch as Long : null
    long elapsed = lastReport == null ? BATTERY_DEVICE_TIMEOUT_MS : Math.max(0L, now() - lastReport)
    if (elapsed >= BATTERY_DEVICE_TIMEOUT_MS) {
        logWarn "Battery-only device has not sent a genuine report within ${BATTERY_DEVICE_TIMEOUT_HOURS} hours; marking offline."
        updateAttribute("healthStatus", "offline")
    } else {
        long remaining = BATTERY_DEVICE_TIMEOUT_MS - elapsed
        runIn(Math.max(1, (int)Math.ceil(remaining / 1000.0d)), "batteryDeviceWatchdog", [overwrite: true])
    }
}

/* =========================================================================================
   ZIGBEE MESSAGE PARSING
   ========================================================================================= */

void parse(String description) {
    logTrace "Received Zigbee frame: ${description}"
    logDebug "Parsing Zigbee description..."
    if (!description) return

    try {
        if (description.startsWith("read attr -") || description.startsWith("catchall:")) {
            Map descMap = zigbee.parseDescriptionAsMap(description)
            if (!descMap) {
                logDebug "Zigbee description could not be parsed; no attribute processing performed."
                return
            }

            Integer clusterInt = descMap.cluster ? Integer.parseInt(descMap.cluster, 16) : descMap.clusterInt
            Integer attrInt = descMap.attrId ? Integer.parseInt(descMap.attrId, 16) : descMap.attrInt
            String clusterHex = descMap.cluster ?: (clusterInt != null ? zigbee.convertToHexString(clusterInt, 4) : "unknown")

            // ZDO Bind_rsp is cluster 0x8021, not an application attribute report.
            // Its payload is transaction sequence followed by a one-byte status.
            if (clusterInt == 0x8021) {
                def tailMatch = (description =~ /([0-9A-Fa-f]{4})\s*$/)
                if (tailMatch.find()) {
                    String responseBytes = tailMatch.group(1)
                    String status = responseBytes.substring(2, 4).toUpperCase()
                    if (status == "00") {
                        logTrace "Decoded ZDO Bind Response (0x8021): transaction 0x${responseBytes.substring(0, 2)}, success (status 0x00)."
                    } else {
                        logWarn "ZDO Bind Response (0x8021) returned status 0x${status} (transaction 0x${responseBytes.substring(0, 2)})."
                    }
                } else {
                    logTrace "Received ZDO Bind Response (0x8021); payload could not be decoded: ${description}"
                }
                return
            }

            String commandHex = descMap.command?.toString()?.replace("0x", "")?.toUpperCase()
            logTrace "Decoded Zigbee frame: cluster=0x${clusterHex}, attribute=${descMap.attrId ?: attrInt}, value=${descMap.value}, command=${commandHex ?: 'unknown'}"

            if (isUnsolicitedAttributeReport(descMap, description)) markDeviceActivity()

            // ZCL global response commands. These acknowledge configuration/writes;
            // they are not attribute reports and must not update device activity.
            if (commandHex == "07") {
                logZclStatusResponse("Configure Reporting Response", clusterHex, description)
                return
            }
            if (commandHex == "04") {
                logZclStatusResponse("Write Attributes Response", clusterHex, description)
                return
            }

            // Standard On/Off cluster commands are recognized for diagnostics only.
            // This thermostat driver does not control HVAC state from these frames.
            if (clusterInt == 0x0006 && commandHex in ["00", "01", "02"]) {
                String action = ["00":"Off", "01":"On", "02":"Toggle"][commandHex]
                logTrace "Received standard On/Off cluster command '${action}' (0x${commandHex}); diagnostic only, no thermostat action taken. Frame: ${description}"
                return
            }

            switch(clusterInt) {
                case 0x0201: // Thermostat Cluster
                    if (attrInt == 0x0000) {
                        BigDecimal temp = getTemperature(descMap.value)
                        updateAttribute("temperature", formatTemperaturePrecision(temp), getTemperatureScale(), "physical")
                    } else if (attrInt == 0x0011) {
                        BigDecimal temp = getSetpointTemperature(descMap.value)
                        Integer intTemp = Math.round(temp) as Integer
                        // Pass emitLog = false to suppress duplicate individual log output while retaining Hubitat event dispatching
                        updateAttribute("coolingSetpoint", intTemp, getTemperatureScale(), "physical", "Cooling setpoint", false)
                        updateAttribute("thermostatSetpoint", intTemp, getTemperatureScale(), "physical", "Cooling setpoint", false)
                    } else if (attrInt == 0x0012) {
                        BigDecimal temp = getSetpointTemperature(descMap.value)
                        Integer intTemp = Math.round(temp) as Integer
                        // Pass emitLog = false to suppress duplicate individual log output while retaining Hubitat event dispatching
                        updateAttribute("heatingSetpoint", intTemp, getTemperatureScale(), "physical", "Heating setpoint", false)
                        updateAttribute("thermostatSetpoint", intTemp, getTemperatureScale(), "physical", "Heating setpoint", false)
                    } else if (attrInt == 0x001C) {
                        String mode = getModeMap()[descMap.value] ?: "off"
                        updateAttribute("physicalThermostatMode", mode, null, "physical")
                        if (!getSettingBool("lockDashboardToAuto", true)) {
                            updateAttribute("thermostatMode", mode, null, "physical")
                        }
                    } else if (attrInt == 0x001E) {
                        String runMode = getModeMap()[descMap.value] ?: "off"
                        updateAttribute("thermostatRunMode", runMode, null, "physical")
                    } else if (attrInt == 0x0023) {
                        String holdMode = getHoldModeMap()[descMap.value] ?: "holdOff"
                        updateAttribute("thermostatHoldMode", holdMode, null, "physical")
                    } else if (attrInt == 0x0029) {
                        String opState = getThermostatOperatingStateMap()[descMap.value] ?: "idle"
                        updateAttribute("thermostatOperatingState", opState, null, "physical")
                    }
                    break
                    
                case 0x0202: // Fan Control Cluster
                    if (attrInt == 0x0000) {
                        if (device.currentValue("thermostatFanMode") != "circulate") {
                            String fanMode = getFanModeMap()[descMap.value] ?: "auto"
                            updateAttribute("thermostatFanMode", fanMode, null, "physical")
                        }
                    }
                    break
                    
                case 0x0001: // Power Configuration Cluster
                    if (attrInt == 0x0020) {
                        BigDecimal voltage = getBatteryVoltage(descMap.value)
                        if (voltage != null) {
                            updateAttribute("batteryVoltage", voltage, "V", "physical")
                            Integer estimatedPercent = getBatteryPercentageFromVoltage(voltage)
                            if (estimatedPercent != null) {
                                updateAttribute("battery", estimatedPercent, "%", "physical", "Battery (voltage estimate)")
                            }
                        }
                    } else if (attrInt == 0x0021) {
                        Integer batteryPercent = getBatteryPercentage(descMap.value)
                        if (batteryPercent != null) updateAttribute("battery", batteryPercent, "%", "physical")
                    }
                    break
                    
                case 0x0000: // Basic Cluster
                    if (attrInt == 0x0007) {
                        String rawPowerSource = descMap.value?.toString()?.toUpperCase()
                        String source = getPowerSource()[rawPowerSource] ?: "unknown"
                        if (source != device.currentValue("powerSource")) {
                            updateAttribute("powerSource", source, null, "physical")
                            applyPowerSourceHealthStrategy(source)
                        }
                        if (!isBatteryOnlyPowerSource(source)) markHealthCheckSuccess(clusterHex)
                    }
                    break
            }
        }
    } catch (Exception e) {
        logError "Error parsing description frame [${description}]: ${e.message}"
    }
}

/** Decode ZCL global Configure Reporting / Write Attributes response status. */
private void logZclStatusResponse(String responseName, String clusterHex, String description) {
    // Hubitat catchall descriptions end with transaction sequence + status for
    // these one-record global responses (e.g. ... 07 01 00). Preserve raw frame
    // in Trace because multi-record failure payloads can vary by implementation.
    def match = (description =~ /(?:^|\s)(?:04|07)\s+([0-9A-Fa-f]{2})\s+([0-9A-Fa-f]{2})\s*$/)
    if (match.find()) {
        String sequence = match.group(1).toUpperCase()
        String status = match.group(2).toUpperCase()
        if (status == "00") {
            logTrace "${responseName} succeeded on cluster 0x${clusterHex} (transaction 0x${sequence}, status 0x00)."
        } else {
            logWarn "${responseName} failed on cluster 0x${clusterHex} (transaction 0x${sequence}, status 0x${status}). Raw frame: ${description}"
        }
    } else {
        logTrace "${responseName} received on cluster 0x${clusterHex}; response payload requires further decoding. Raw frame: ${description}"
    }
}

private void markHealthCheckSuccess(String clusterHex = "0000") {
    if (state.healthCheckPending == true) {
        logInfo "Valid Health Check response verified on cluster 0x${clusterHex}"
        state.healthCheckPending = false
        unschedule("deviceCommandTimeout")
    }
    sendEvent(name: "healthStatus", value: "online", isStateChange: false, descriptionText: "health check verified online")
}

private boolean isUnsolicitedAttributeReport(Map descMap, String description) {
    // Zigbee ZCL Report Attributes is command 0x0A. Read Attributes Response
    // (0x01) is deliberately excluded so requested reads cannot refresh the
    // battery-only device watchdog.
    String command = descMap?.command?.toString()?.replace("0x", "")?.toUpperCase()
    if (command in ["0A", "0X0A"]) return true
    return description?.toLowerCase()?.contains("cluster: 0001, command: 0a") ||
           description?.toLowerCase()?.contains("cluster: 0201, command: 0a") ||
           description?.toLowerCase()?.contains("cluster: 0202, command: 0a")
}

private void markDeviceActivity() {
    if (!isBatteryOnlyPowerSource(device.currentValue("powerSource")?.toString())) return
    state.lastDeviceReportEpoch = now()
    unschedule("batteryDeviceWatchdog")
    runIn((int)(BATTERY_DEVICE_TIMEOUT_MS / 1000L), "batteryDeviceWatchdog", [overwrite: true])
    if (device.currentValue("healthStatus") != "online") {
        sendEvent(name: "healthStatus", value: "online", isStateChange: true, descriptionText: "Device-initiated report received; healthStatus restored to online")
    }
}

private Map getModeMap() { ["00":"off", "01":"auto", "03":"cool", "04":"heat", "05":"emergencyHeat", "06":"precooling", "07":"fan only", "08":"dry", "09":"sleep"] }
private Map getHoldModeMap() { ["00":"holdOff", "01":"holdOn"] }
private Map getPowerSource() { ["00":"unknown", "01":"Mains (single phase)", "02":"Mains 3-phase", "03":"Battery", "04":"DC Power", "05":"Emergency mains", "06":"Emergency mains transfer", "81":"Mains (single phase, battery backup)", "82":"Mains 3-phase (battery backup)", "84":"DC Power (battery backup)"] }
private Map getFanModeMap() { ["00":"off", "04":"on", "05":"auto"] }
private Map getThermostatOperatingStateMap() {
    ["0000":"idle", "0001":"heating", "0002":"cooling", "0004":"fan only", "0005":"heating", "0006":"cooling", "0008":"heating", "0009":"heating", "000A":"heating", "000D":"heating", "0010":"cooling", "0012":"cooling", "0014":"cooling", "0015":"cooling"]
}

private BigDecimal getTemperature(String value) {
    if (value == null) return null
    int raw = Integer.parseInt(value, 16)
    if (raw > 0x7FFF) raw -= 0x10000
    double celsius = raw / 100.0
    double tempVal = (getTemperatureScale() == "C") ? celsius : celsiusToFahrenheit(celsius)
    
    BigDecimal bdVal = BigDecimal.valueOf(tempVal)
    state.lastRawTemperature = bdVal
    return bdVal
}

private Object formatTemperaturePrecision(BigDecimal tempVal) {
    if (tempVal == null) return null
    int precision = settings?.tempPrecision != null ? settings.tempPrecision.toInteger() : 1
    
    if (precision == 0) {
        return Math.round(tempVal) as Integer
    } else {
        return String.format("%.${precision}f", tempVal.setScale(precision, RoundingMode.HALF_UP).doubleValue())
    }
}

/**
 * Isolated setpoint temperature parser.
 * Always preserves 2 decimal places regardless of ambient display precision preferences.
 */
private BigDecimal getSetpointTemperature(String value) {
    if (value == null) return null
    int raw = Integer.parseInt(value, 16)
    if (raw > 0x7FFF) raw -= 0x10000
    double celsius = raw / 100.0
    double tempVal = (getTemperatureScale() == "C") ? celsius : celsiusToFahrenheit(celsius)
    
    return BigDecimal.valueOf(tempVal).setScale(2, RoundingMode.HALF_UP)
}

/** Zigbee Power Configuration BatteryVoltage is expressed in 100 mV units. */
private BigDecimal getBatteryVoltage(String rawValue) {
    if (rawValue == null) return null
    try {
        int raw = Integer.parseInt(rawValue, 16)
        return BigDecimal.valueOf(raw / 10.0d).setScale(1, RoundingMode.HALF_UP)
    } catch (Exception ignored) { return null }
}

/** Zigbee BatteryPercentageRemaining is expressed in half-percent units. */
private Integer getBatteryPercentage(String rawValue) {
    if (rawValue == null) return null
    try {
        int raw = Integer.parseInt(rawValue, 16)
        if (raw == 0xFF) return null // Unknown/not available per Zigbee specification.
        return Math.max(0, Math.min(100, Math.round(raw / 2.0d) as int))
    } catch (Exception ignored) { return null }
}

/**
 * Centralite Pearl 3157100 battery percentage is derived from BatteryVoltage.
 * This matches Zigbee2MQTT's device-specific "3V_1500_2800" conversion:
 * percentage = 235 - 370000 / (voltage_mV + 1), clamped to 0..100.
 * The device's BatteryPercentageRemaining (0x0021) is not reliably readable;
 * retain parser support if a genuine report is ever received, but do not poll it.
 */
private Integer getBatteryPercentageFromVoltage(BigDecimal voltage) {
    if (voltage == null) return null
    try {
        double millivolts = voltage.doubleValue() * 1000.0d
        if (millivolts <= 0.0d) return null
        double percentage = 235.0d - (370000.0d / (millivolts + 1.0d))
        return Math.max(0, Math.min(100, Math.round(percentage) as int))
    } catch (Exception ignored) { return null }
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
    device.properties.supportedAttributes.each { device.deleteCurrentState("$it") }
    logInfo "All attributes have been cleared."
}

void clearAllSchedules() {
    logInfo "Clearing all scheduled jobs (including orphaned schedules)..."
    unschedule()
    logInfo "All scheduled jobs have been successfully cleared."
}

private void updateAttribute(final String attribute, Object value, final String unit = null, final String type = null, final String customLabel = null, Boolean emitLog = true) {
    if (value instanceof BigDecimal && attribute in ["heatingSetpoint", "coolingSetpoint", "thermostatSetpoint"]) {
        value = Math.round(value as BigDecimal) as Integer
    }

    final String currentVal = device.currentValue(attribute)?.toString()
    if (currentVal == value?.toString()) {
        logTrace "${attribute} report unchanged (${value}); Hubitat event and Info log suppressed."
        logDebug "${attribute} received unchanged value ${value}; no attribute event generated."
        return
    }
    logTrace "${attribute} changing from ${currentVal} to ${value}."

    String formattedUnit = ""
    if (unit) {
        if (unit in ["F", "C"]) formattedUnit = " °${unit}"
        else if (unit.startsWith("°")) formattedUnit = " ${unit}"
        else formattedUnit = " ${unit}"
    }

    String labelText = customLabel ?: attribute
    
    Boolean isSensorMetric = attribute in ["temperature", "battery", "batteryVoltage", "powerSource", "healthStatus"]
    String actionVerb = isSensorMetric ? "was updated to" : "was set to"
    
    final String descriptionText = "${labelText} ${actionVerb} ${value}${formattedUnit}"
    if (emitLog) logInfo descriptionText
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
        String label = device?.label?.toString()?.trim()
        if (!label) label = device?.name?.toString()?.trim()
        String prefixedMessage = label ? "${label}: ${msg}" : msg
        log."${lowerLevel}" "${prefixedMessage}"
    }
}

private void logInfo(String msg)  { logMessage("info", msg) }
private void logDebug(String msg) { logMessage("debug", msg) }
private void logTrace(String msg) { logMessage("trace", msg) }
private void logWarn(String msg)  { logMessage("warn", msg) }
private void logError(String msg) { logMessage("error", msg) }

private Boolean getSettingBool(String key, Boolean defaultVal = false) {
    return (settings && settings[key] != null) ? settings[key] as Boolean : defaultVal
}

@Field static final Map HealthCheckIntervalOpts = [
    defaultValue: 480,
    options: [ 60: "Every Hour", 240: "Every 4 Hours", 480: "Every 8 Hours", 720: "Every 12 Hours", 1440: "Every 24 Hours", 0: "Disabled" ]
]

@Field static final int COMMAND_TIMEOUT = 15
@Field static final String BATTERY_DEVICE_TIMEOUT_HOURS = "24.5"
@Field static final long BATTERY_DEVICE_TIMEOUT_MS = (24L * 60L * 60L * 1000L) + (30L * 60L * 1000L)