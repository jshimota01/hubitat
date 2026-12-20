/**
 * Third Reality Night Light (Custom)
 * Device Driver for Hubitat Elevation
 * Third Reality Multifunction Night Light - model 3RSNL02043Z
 *
 * Purpose:
 * Custom multi-function driver for Third Reality 3RSNL02043Z Zigbee RGB Night Light, 
 * Motion Sensor, and Illuminance/Lux Sensor. Features standardized phase-anchored 
 * health tracking, color/level control, motion parsing via private cluster 0xFC00, 
 * decoupled integer lux attribute updates, dynamic operating-point ZCL illuminance 
 * reporting configuration, and noise-free cumulative software logging.
 *
 * Notes:
 * Custom Health Check Implementation
 * - Intentionally NOT using Hubitat's native 'Health Check' capability.
 * - Mains-powered router device: Uses active Basic Cluster attribute reading 
 *   to verify online presence with phase-anchored scheduling.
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
  * v1.0.23   12/19/26    jshimota    Standardized event description text to avoid repeating the device label; retained existing attribute deduplication and Lux logging thresholds.
 * v1.0.22   10/17/26    jshimota    Audited hardware threshold semantics: Replaced static lookup table in convertLuxDeltaToZclRaw() with dynamic operating-point logarithmic ZCL calculation based on last accepted illuminance. Updated preference titles and descriptions to explicitly document non-linear ZCL hardware sensitivity behavior.
 * v1.0.21   10/17/26    jshimota    Architectural Refactor: Decoupled illuminance processing, attribute updates, and informational logging. Replaced raw ZCL sensitivity preferences with explicit Lux options, implemented dedicated state.lastLoggedLux tracking for cumulative software threshold filtering, sanitized normal log messages to hide raw ZCL values, and implemented Lux-to-ZCL raw translation for hardware reporting configuration.
 * v1.0.20   10/15/26    jshimota    Synchronized state.lastAcceptedLux unconditionally inside recalculateLuxOffset() to maintain internal state consistency regardless of attribute event emission.
 * v1.0.19   10/15/26    jshimota    Audited byte-swapping logic (removed magnitude thresholding), set default softwareLuxDelta to 25 raw units (~0.58% relative change), implemented instant luxOffset recalculation on preference updates, and handled ZCL 0xFFFF invalid readings.
 * v1.0.18   10/15/26    jshimota    Architectural Refactor: Decoupled Lux filtering into raw-first pipeline. Implemented explicit software raw-delta filtering (softwareLuxDelta) before Lux conversion, decoupled baseline state advancement from updateAttribute() event emission, prevented duplicate event pollution when raw changes convert to identical integer Lux, and preserved Read Attributes normalization fix.
 * v1.0.17   10/14/26    jshimota    Fixed Read Attributes Response normalization to consistently populate descMap.attrInt from descMap.attrId or raw data payload when attrInt is null.
 * v1.0.16   10/14/26    jshimota    Completed ZCL Read Attributes Response (command 01) value extraction for raw data array payloads, ensured full value normalization before cluster routing, and refined hardwareLuxDelta preference text.
 * v1.0.15   10/14/26    jshimota    Synchronized state.lastAcceptedLux update to fire strictly inside updateAttribute() upon event emission, implemented robust ZCL Read Attributes Response (command 01) status decoding, and exposed hardwareLuxDelta user preference for hardware Zigbee reporting threshold control.
 * v1.0.14   10/14/26    jshimota    Fixed ZCL Read Attribute response early-return trap in parse(), decoupled hardware ZCL reporting threshold from software Lux delta filter, and corrected Lux baseline state tracking to use state.lastAcceptedLux.
 * v1.0.13   10/14/26    jshimota    Fixed duplicate device name in log output and capitalized attribute names in log strings.
 * v1.0.12   09/14/26    jshimota    Optimized markDeviceOnline to emit isStateChange: false to refresh lastActivity without event history log clutter.
 * v1.0.11   09/10/26    jshimota    Fixed platform 'Last Activity' timestamp refresh by forcing healthStatus state change on health check verification.
 * v1.0.10   09/10/26    jshimota    Promoted Health Check execution/response outputs to logInfo, updated timeout warning, and validated cluster 0x0000 ZCL read target.
 * v1.0.9    09/05/26    jshimota    Added driver-level software Lux delta guard to enforce sensitivity preferences independent of hardware report chattiness, and implemented 500ms in-memory event debounce buffer in updateAttribute().
 * v1.0.8    09/04/26    jshimota    Added explicit logInfo output when debug or trace logging switches are disabled during preference updates.
 * v1.0.7    09/04/26    jshimota    Added Lux Reporting Sensitivity preference to control device reporting chattiness, updated configureReporting with 30s minimum interval, and aligned Trace vs Debug log tiering.
 * v1.0.6    09/04/26    jshimota    Purged redundant IAS enrollResponse() from configure() to match private cluster 0xFC00 motion architecture.
 * v1.0.5    09/04/26    jshimota    Removed FC00 motion read from refresh() (report-only attribute), refactored setLevel() to native zigbee.setLevel(), and added general ZCL catchall status parsing.
 * v1.0.4    09/04/26    jshimota    Replaced IAS 0x0500 read in refresh() with private cluster 0xFC00 read, constrained Health Check timeout cancellation to verified packet handlers, and isolated 0xFC00 as primary motion path.
 * v1.0.3    09/04/26    jshimota    Refined Cluster 0x0400 illuminance parsing calculation to properly handle endianness conversion against firmware v1.00.86 raw reports.
 * v1.0.2    09/04/26    jshimota    Added colorName and colorMode attributes, along with automatic hue/saturation-to-colorName calculation engine.
 * v1.0.1    09/04/26    jshimota    Implemented private cluster 0xFC00 motion parsing, illuminance conversion, ColorControl, and standardized active Health Check architecture.
 * v1.0.0    09/04/26    jshimota    Initial baseline release for Third Reality 3RSNL02043Z night light driver development.
 **/

static String version() { return '1.0.23' }
def timeStamp() { return "2026/10/17 9:00 AM" }

import groovy.transform.Field
import hubitat.zigbee.clusters.iaszone.ZoneStatus
import hubitat.zigbee.zcl.DataType

metadata {
    definition (
        name: "Third Reality Night Light (Custom)", 
        namespace: "jshimota", 
        author: "James Shimota", 
        importUrl: "https://raw.githubusercontent.com/jshimota01/hubitat/main/Drivers/third_reality_night_light/third_reality_night_light.groovy"
    ) {
        capability "Actuator"
        capability "ColorControl"
        capability "Configuration"
        capability "IlluminanceMeasurement"
        capability "Light"
        capability "MotionSensor"
        capability "Refresh"
        capability "Sensor"
        capability "Switch"
        capability "SwitchLevel"

        // Attributes
        attribute "colorMode", "string"
        attribute "colorName", "string"
        attribute "healthStatus", "enum", ["unknown", "offline", "online"]

        // Custom Commands
        command "Health Check"
        command "resetDriver"
        command "toggle"

        // Device Fingerprints for 3RSNL02043Z
        fingerprint profileId: "0104", endpointId: "01", inClusters: "0000,0003,0004,0005,0006,0008,0012,0300,0400,1000,FC00", outClusters: "0019", model: "3RSNL02043Z", manufacturer: "Third Reality, Inc", controllerType: "ZGB"
        fingerprint profileId: "0104", endpointId: "01", inClusters: "0000,0003,0004,0005,0006,0008,0012,0300,0400,1000,FC00", outClusters: "0019", model: "3Reality", controllerType: "ZGB"
    }

    preferences {
        input name: "softwareLuxDelta", type: "enum", title: "<b>Lux Logging Threshold (Software Filter)</b>", options: SoftwareLuxSensitivityOpts.options, defaultValue: SoftwareLuxSensitivityOpts.defaultValue, description: "<i>Minimum illuminance change (in lux) required to write an informational log entry.<br><b>Note:</b> Does not delay or block device attribute updates.</i>"
        input name: "hardwareLuxDelta", type: "enum", title: "<b>Hardware Reporting Threshold (Approximate Delta)</b>", options: HardwareLuxSensitivityOpts.options, defaultValue: HardwareLuxSensitivityOpts.defaultValue, description: "<i>Target illuminance change required before the physical device transmits across Zigbee.<br><b>Note:</b> Calculated dynamically at current light level. Due to Zigbee ZCL logarithmic scaling, reporting sensitivity increases in bright light.</i>"
        input name: "luxOffset", type: "number", title: "<b>Lux Calibration Offset</b>", description: "<i>Adjust reported lux value by adding (+) or subtracting (-) a fixed integer.</i>", defaultValue: 0
        input name: "HealthCheckInterval", type: "enum", title: "<b>Health Check Interval</b>", options: HealthCheckIntervalOpts.options, defaultValue: HealthCheckIntervalOpts.defaultValue, description: "<i>Changes how often the driver executes a Health Check to verify device online status.<br><b>Note:</b> Custom routine independent of Hubitat system Health Check.</i>"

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
   HUBITAT LIFECYCLE ROUTINES
   ========================================================================================= */

void installed() {
    checkAndLogVersionDemarcation()
    logInfo "Installing driver v${version()} (${timeStamp()})..."
    
    initializeHealthCheckPhase()
    sendEvent(name: "healthStatus", value: "unknown")
    sendEvent(name: "switch", value: "off")
    sendEvent(name: "motion", value: "inactive")
    sendEvent(name: "illuminance", value: 0, unit: "lx")
    sendEvent(name: "colorMode", value: "RGB")

    initialize(true)
}

void updated() {
    checkAndLogVersionDemarcation()
    logInfo "Preferences updated"
    
    if (!getSettingBool("logDebugEnable", false) && state.lastDebugEnabled == true) {
        logInfo "Debug logging disabled"
    }
    if (!getSettingBool("logTraceEnable", false) && state.lastTraceEnabled == true) {
        logInfo "Trace logging disabled"
    }
    
    state.lastDebugEnabled = getSettingBool("logDebugEnable", false)
    state.lastTraceEnabled = getSettingBool("logTraceEnable", false)

    initialize(false)
    recalculateLuxOffset()
    runIn(1, "configure")
}

List<String> configure() {
    checkAndLogVersionDemarcation()
    logTrace "configure(): Configuring reporting thresholds..."
    
    initialize(false)
    List<String> cmds = []
    
    int hwLuxChoice = settings.hardwareLuxDelta != null ? settings.hardwareLuxDelta.toInteger() : 5
    int hwZclDelta = calculateOperatingPointZclDelta(hwLuxChoice)
    
    logDebug "configure(): Setting Illuminance reporting (Min: 30s, Max: 3600s, Target Lux Delta: ${hwLuxChoice} lx -> Dynamic ZCL Delta: ${hwZclDelta} units)"

    // On/Off Cluster (0x0006)
    cmds += zigbee.configureReporting(0x0006, 0x0000, DataType.BOOLEAN, 0, 3600, null)
    
    // Level Control Cluster (0x0008)
    cmds += zigbee.configureReporting(0x0008, 0x0000, DataType.UINT8, 1, 3600, 1)
    
    // Illuminance Measurement Cluster (0x0400) - Configured via dynamic operating-point ZCL delta
    cmds += zigbee.configureReporting(0x0400, 0x0000, DataType.UINT16, 30, 3600, hwZclDelta)
    
    // Immediately execute Health Check to verify online state
    cmds += executeHealthCheck()
    
    runIn(2, "refresh")
    return cmds
}

/**
 * Calculates raw ZCL reportableChange dynamically using the last known operating point.
 * Mathematical Basis: ZCL Raw = 10000 * log10(Lux) + 1
 * Delta Raw = 10000 * log10((CurrentLux + TargetDelta) / CurrentLux)
 **/
private int calculateOperatingPointZclDelta(int targetLuxDelta) {
    int currentLux = (state.lastAcceptedLux != null) ? (state.lastAcceptedLux as int) : 10
    currentLux = Math.max(1, currentLux) // Guard against 0 lx logarithmic singularity
    
    int targetLux = currentLux + targetLuxDelta
    
    double rawCurrent = 10000.0 * Math.log10(currentLux) + 1.0
    double rawTarget = 10000.0 * Math.log10(targetLux) + 1.0
    
    int zclDelta = Math.round(rawTarget - rawCurrent) as int
    
    // Clamp output within safe 16-bit unsigned ZCL reporting bounds (1 to 65534)
    return Math.max(1, Math.min(65534, zclDelta))
}

private void initialize(Boolean isInstall = false) {
    checkAndLogVersionDemarcation()
    unschedule("disableDebugLogging")

    state.healthCheckPending = false

    if (device.currentValue("healthStatus") == null) {
        sendEvent(name: "healthStatus", value: "unknown")
    }

    final int interval = settings.HealthCheckInterval != null ? settings.HealthCheckInterval.toInteger() : 480
    if (interval > 0) {
        scheduleHealthCheck("executeHealthCheckScheduled", interval)
    } else {
        unschedule("executeHealthCheckScheduled")
    }

    if (isInstall) {
        device.updateSetting("logDebugEnable", [type: "bool", value: true])
        state.lastDebugEnabled = true
        logInfo "Debug logging enabled for 30 minutes."
        runIn(1800, "disableDebugLogging")
    } else if (getSettingBool("logDebugEnable", false)) {
        logInfo "Debug logging enabled. Will automatically turn off in 30 minutes."
        runIn(1800, "disableDebugLogging", [overwrite: false])
    } else {
        unschedule("disableDebugLogging")
    }
}

/* =========================================================================================
   COMMAND IMPLEMENTATIONS
   ========================================================================================= */

List<String> on() {
    logTrace "on(): Turning light on..."
    state.isDigital = true
    return zigbee.on()
}

List<String> off() {
    logTrace "off(): Turning light off..."
    state.isDigital = true
    return zigbee.off()
}

List<String> toggle() {
    logTrace "toggle(): Toggling light state..."
    state.isDigital = true
    return zigbee.command(0x0006, 0x02)
}

List<String> setLevel(value, rate = null) {
    logTrace "setLevel(): Setting level to ${value}% (rate: ${rate})"
    state.isDigital = true
    int levelVal = Math.max(1, Math.min(100, value as int))
    int durationSec = rate != null ? (rate as int) : 1
    return zigbee.setLevel(levelVal, durationSec)
}

List<String> setColor(Map colorMap) {
    logTrace "setColor(): Setting color with map ${colorMap}"
    state.isDigital = true
    List<String> cmds = []
    
    if (colorMap.hue != null && colorMap.saturation != null) {
        int scaledHue = Math.round((colorMap.hue as int) * 2.54)
        int scaledSat = Math.round((colorMap.saturation as int) * 2.54)
        cmds += zigbee.command(0x0300, 0x06, zigbee.convertToHexString(scaledHue, 2), zigbee.convertToHexString(scaledSat, 2), "0A00")
        
        updateColorName(colorMap.hue as int, colorMap.saturation as int)
        updateAttribute("colorMode", "RGB")
    }
    if (colorMap.level != null) {
        cmds += setLevel(colorMap.level)
    }
    return cmds
}

List<String> setHue(hue) {
    logTrace "setHue(): Setting hue to ${hue}"
    state.isDigital = true
    int scaledHue = Math.round((hue as int) * 2.54)
    int currentSatVal = (device.currentValue("saturation") ?: 100) as int
    int scaledSat = Math.round(currentSatVal * 2.54)
    
    updateColorName(hue as int, currentSatVal)
    updateAttribute("colorMode", "RGB")
    return zigbee.command(0x0300, 0x06, zigbee.convertToHexString(scaledHue, 2), zigbee.convertToHexString(scaledSat, 2), "0A00")
}

List<String> setSaturation(saturation) {
    logTrace "setSaturation(): Setting saturation to ${saturation}"
    state.isDigital = true
    int currentHueVal = (device.currentValue("hue") ?: 0) as int
    int scaledHue = Math.round(currentHueVal * 2.54)
    int scaledSat = Math.round((saturation as int) * 2.54)
    
    updateColorName(currentHueVal, saturation as int)
    updateAttribute("colorMode", "RGB")
    return zigbee.command(0x0300, 0x06, zigbee.convertToHexString(scaledHue, 2), zigbee.convertToHexString(scaledSat, 2), "0A00")
}

List<String> refresh() {
    logTrace "refresh(): Requesting attribute reads..."
    List<String> cmds = []
    cmds += zigbee.readAttribute(0x0006, 0x0000) // Switch State
    cmds += zigbee.readAttribute(0x0008, 0x0000) // Level
    cmds += zigbee.readAttribute(0x0300, 0x0000) // Hue
    cmds += zigbee.readAttribute(0x0300, 0x0001) // Saturation
    cmds += zigbee.readAttribute(0x0400, 0x0000) // Lux
    return cmds
}

/* =========================================================================================
   COLOR NAME HELPER ENGINE
   ========================================================================================= */

private void updateColorName(int hue, int saturation) {
    String name
    if (saturation < 15) {
        name = "White"
    } else {
        switch (hue) {
            case 0..3:     name = "Red"; break
            case 4..12:    name = "Orange"; break
            case 13..18:   name = "Yellow"; break
            case 19..28:   name = "Chartreuse"; break
            case 29..39:   name = "Green"; break
            case 40..49:   name = "Spring"; break
            case 50..58:   name = "Cyan"; break
            case 59..67:   name = "Azure"; break
            case 68..77:   name = "Blue"; break
            case 78..85:   name = "Violet"; break
            case 86..93:   name = "Magenta"; break
            case 94..98:   name = "Pink"; break
            case 99..100:  name = "Red"; break
            default:       name = "Custom"; break
        }
    }
    updateAttribute("colorMode", "RGB")
    updateAttribute("colorName", name)
}

/* =========================================================================================
   HEALTH CHECK ROUTINE TEMPLATE
   ========================================================================================= */

void "Health Check"() {
    List<String> cmds = executeHealthCheck()
    if (cmds) sendHubCommand(new hubitat.device.HubMultiAction(cmds, hubitat.device.Protocol.ZIGBEE))
}

void executeHealthCheckScheduled() {
    logTrace "executeHealthCheckScheduled(): Triggering scheduled health check..."
    List<String> cmds = executeHealthCheck()
    if (cmds) sendHubCommand(new hubitat.device.HubMultiAction(cmds, hubitat.device.Protocol.ZIGBEE))
}

private List<String> executeHealthCheck() {
    logInfo "Executing Health Check..."
    state.healthCheckPending = true
    scheduleCommandTimeoutCheck()
    return zigbee.readAttribute(0x0000, 0x0000) // Read Basic Cluster ZCL Version (0x0000)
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

    logInfo "Scheduling Health Check every ${intervalMin} minutes anchored at ${String.format('%02d:%02d', h, m)} daily"

    switch (intervalMin) {
        case 60:  schedule("0 ${m} * ? * * *", methodToSchedule); break
        case 240: schedule("0 ${m} ${[0,4,8,12,16,20].collect{(it+h)%24}.sort().join(',')} ? * * *", methodToSchedule); break
        case 480: schedule("0 ${m} ${[0,8,16].collect{(it+h)%24}.sort().join(',')} ? * * *", methodToSchedule); break
        case 720: schedule("0 ${m} ${[0,12].collect{(it+h)%24}.sort().join(',')} ? * * *", methodToSchedule); break
        case 1440: schedule("0 ${m} ${h} ? * * *", methodToSchedule); break
        default:  schedule("0 */${intervalMin} * ? * * *", methodToSchedule); break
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

void parse(String description) {
    logTrace "parse(): Inbound message received"
    logDebug "parse(): Raw description -> ${description}"
    if (!description) return

    if (description.startsWith("zone status")) {
        markDeviceOnline("0x0500")
        parseIasZoneStatus(description)
        return
    }

    if (description.startsWith("enroll request")) {
        markDeviceOnline("0x0500")
        logDebug "parse(): Handling IAS zone enrollment request"
        sendHubCommand(new hubitat.device.HubMultiAction(zigbee.enrollResponse(), hubitat.device.Protocol.ZIGBEE))
        return
    }

    Map descMap = zigbee.parseDescriptionAsMap(description)
    if (!descMap) return
    logDebug "parse(): Parsed description map -> ${descMap}"

    String clusterHex = descMap.cluster ?: (descMap.clusterInt != null ? zigbee.convertToHexString(descMap.clusterInt as Integer, 4) : "unknown")

    if (descMap.isClusterSpecific == false && descMap.command == "01") {
        markDeviceOnline(clusterHex)
        logDebug "parse(): Read attribute response received for cluster 0x${clusterHex}: status=${descMap.status}"
        
        if (descMap.status != null && descMap.status != "00") {
            logDebug "parse(): ZCL Read Attributes Response for cluster 0x${clusterHex} returned status 0x${descMap.status} (ignored)"
            return
        }

        if (descMap.attrInt == null) {
            if (descMap.attrId != null) {
                try {
                    descMap.attrInt = Integer.parseInt(descMap.attrId.toString(), 16)
                } catch (Exception e) {
                    descMap.attrInt = descMap.attrId as Integer
                }
            } else if (descMap.data instanceof List && descMap.data.size() >= 2) {
                descMap.attrInt = Integer.parseInt(descMap.data[1] + descMap.data[0], 16)
            }
        }

        if (descMap.value == null && descMap.data instanceof List && descMap.data.size() >= 4) {
            if (descMap.data[2] == "00") {
                descMap.value = descMap.data.subList(4, descMap.data.size()).reverse().join("")
            }
        }
    }

    switch (descMap.clusterInt as Integer) {
        case 0x0000: // Basic Cluster (Health Check target)
            markDeviceOnline(clusterHex)
            logDebug "parse(): Basic cluster packet processed"
            break
            
        case 0x0006: // On/Off Cluster
            markDeviceOnline(clusterHex)
            if (descMap.attrInt == 0x0000 && descMap.value != null) {
                String switchVal = descMap.value == "01" ? "on" : "off"
                String typeVal = state.isDigital == true ? "digital" : "physical"
                state.remove("isDigital")
                updateAttribute("switch", switchVal, null, typeVal)
            }
            break

        case 0x0008: // Level Control Cluster
            markDeviceOnline(clusterHex)
            if (descMap.attrInt == 0x0000 && descMap.value != null) {
                int levelVal = Math.round(Integer.parseInt(descMap.value, 16) / 2.55)
                String typeVal = state.isDigital == true ? "digital" : "physical"
                state.remove("isDigital")
                updateAttribute("level", levelVal, "%", typeVal)
            }
            break

        case 0x0300: // Color Control Cluster
            markDeviceOnline(clusterHex)
            if (descMap.attrInt == 0x0000 && descMap.value != null) { // Hue
                int hueVal = Math.round(Integer.parseInt(descMap.value, 16) / 2.54)
                updateAttribute("hue", hueVal, null, "physical")
                int currentSat = (device.currentValue("saturation") ?: 100) as int
                updateColorName(hueVal, currentSat)
            } else if (descMap.attrInt == 0x0001 && descMap.value != null) { // Saturation
                int satVal = Math.round(Integer.parseInt(descMap.value, 16) / 2.54)
                updateAttribute("saturation", satVal, null, "physical")
                int currentHue = (device.currentValue("hue") ?: 0) as int
                updateColorName(currentHue, satVal)
            }
            break

        case 0x0400: // Illuminance Measurement Cluster
            markDeviceOnline(clusterHex)
            if (descMap.attrInt == 0x0000 && descMap.value != null) {
                processIlluminanceReport(descMap.value)
            }
            break

        case 0x0500: // IAS Zone Cluster (Fallback Path)
            markDeviceOnline(clusterHex)
            if (descMap.attrInt == 0x0002 && descMap.value != null) {
                int val = Integer.parseInt(descMap.value, 16)
                updateAttribute("motion", (val & 0x01) != 0 ? "active" : "inactive", null, "physical")
            }
            break

        case 0xFC00: // Third Reality Private Cluster (Primary Motion Path)
            markDeviceOnline(clusterHex)
            if (descMap.attrInt == 0x0002 && descMap.value != null) {
                String motionState = (descMap.value == "0001" || descMap.value == "01") ? "active" : "inactive"
                updateAttribute("motion", motionState, null, "physical")
            } else {
                logDebug "parse(): Private Cluster 0xFC00 attr 0x${descMap.attrId} payload -> ${descMap.value}"
            }
            break

        default:
            logDebug "parse(): Unhandled cluster 0x${descMap.clusterId} message -> ${descMap}"
            break
    }
}

/* =========================================================================================
   DEDICATED LUX PROCESSING PIPELINE
   ========================================================================================= */

private void processIlluminanceReport(String rawHex) {
    if (!rawHex) return
    
    int rawValue
    try {
        rawValue = Integer.parseInt(rawHex, 16)
    } catch (Exception e) {
        logError "processIlluminanceReport(): Failed to parse raw Hex payload '${rawHex}': ${e.message}"
        return
    }

    // 1. Validate payload & reject ZCL invalid measurement code (0xFFFF)
    if (rawValue == 0xFFFF) {
        logDebug "processIlluminanceReport(): Sensor reported ZCL invalid measurement (0xFFFF). Ignored."
        return
    }

    // 2. Perform non-linear ZCL conversion & apply calibration offset
    int calculatedLux = (rawValue > 0) ? Math.round(Math.pow(10, (rawValue - 1) / 10000.0)) : 0
    int finalLux = Math.max(0, calculatedLux + (settings.luxOffset ?: 0))

    // 3. Update internal baseline state tracking
    state.lastAcceptedRawLux = rawValue
    state.lastAcceptedLux = finalLux

    logDebug "processIlluminanceReport(): Incoming ZCL Raw=${rawValue} -> Calculated=${calculatedLux} lx -> Final=${finalLux} lx"

    // 4. Update Hubitat Illuminance Attribute whenever calculated integer lux differs
    String currentAttrVal = device.currentValue("illuminance")?.toString()
    String newAttrVal = finalLux.toString()

    if (currentAttrVal != newAttrVal) {
        sendEvent(
            name: "illuminance", 
            value: finalLux, 
            unit: "lx", 
            type: "physical", 
            descriptionText: "illuminance was set to ${finalLux} lx"
        )
    } else {
        logDebug "processIlluminanceReport(): Integer Lux attribute unchanged (${finalLux} lx). Event emission skipped."
    }

    // 5. Decoupled Informational Logging Path (softwareLuxDelta threshold comparison against state.lastLoggedLux)
    int minLogDelta = settings.softwareLuxDelta != null ? settings.softwareLuxDelta.toInteger() : 5

    if (state.lastLoggedLux == null) {
        state.lastLoggedLux = finalLux
        logInfo "Illuminance baseline established: ${finalLux} lx"
    } else {
        int logLuxChange = Math.abs(finalLux - (state.lastLoggedLux as int))
        if (logLuxChange >= minLogDelta) {
            logInfo "Illuminance changed: ${state.lastLoggedLux} lx → ${finalLux} lx"
            state.lastLoggedLux = finalLux
        } else {
            logTrace "processIlluminanceReport(): Informational log suppressed (${finalLux} lx vs Baseline=${state.lastLoggedLux} lx | Delta ${logLuxChange} lx < Threshold ${minLogDelta} lx)"
        }
    }
}

private void recalculateLuxOffset() {
    if (state.lastAcceptedRawLux != null) {
        int rawValue = state.lastAcceptedRawLux as int
        int calculatedLux = (rawValue > 0) ? Math.round(Math.pow(10, (rawValue - 1) / 10000.0)) : 0
        int finalLux = Math.max(0, calculatedLux + (settings.luxOffset ?: 0))
        
        state.lastAcceptedLux = finalLux
        
        String currentAttrVal = device.currentValue("illuminance")?.toString()
        if (currentAttrVal != finalLux.toString()) {
            sendEvent(
                name: "illuminance", 
                value: finalLux, 
                unit: "lx", 
                type: "digital", 
                descriptionText: "illuminance recalibrated to ${finalLux} lx"
            )
        }
        
        if (state.lastLoggedLux != null) {
            int logLuxChange = Math.abs(finalLux - (state.lastLoggedLux as int))
            int minLogDelta = settings.softwareLuxDelta != null ? settings.softwareLuxDelta.toInteger() : 5
            if (logLuxChange >= minLogDelta) {
                logInfo "Illuminance recalibrated: ${state.lastLoggedLux} lx → ${finalLux} lx"
                state.lastLoggedLux = finalLux
            }
        } else {
            state.lastLoggedLux = finalLux
            logInfo "Illuminance baseline established: ${finalLux} lx"
        }
    }
}

private void markDeviceOnline(String clusterHex = "unknown") {
    if (state.healthCheckPending == true) {
        logInfo "Valid Health Check response verified on cluster 0x${clusterHex}"
        state.healthCheckPending = false
        unschedule("deviceCommandTimeout")
    }
    
    sendEvent(
        name: "healthStatus", 
        value: "online", 
        isStateChange: false, 
        descriptionText: "Health check verified online"
    )
}

private void parseIasZoneStatus(String description) {
    logDebug "parseIasZoneStatus(): Processing Zone Status -> ${description}"
    ZoneStatus zoneStatus = zigbee.parseZoneStatus(description)
    if (zoneStatus != null) {
        boolean isActive = zoneStatus.isAlarm1Set() || zoneStatus.isAlarm2Set()
        updateAttribute("motion", isActive ? "active" : "inactive", null, "physical")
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
    device.properties.supportedAttributes.each { device.deleteCurrentState("$it") }
    logInfo "All attributes have been cleared."
}

void clearAllSchedules() {
    logInfo "Clearing all scheduled jobs (including orphaned schedules)..."
    unschedule()
    logInfo "All scheduled jobs have been successfully cleared."
}

private void updateAttribute(final String attribute, final Object value, final String unit = null, final String type = null) {
    final String valStr = value?.toString()
    final String currentVal = device.currentValue(attribute)?.toString()

    if (currentVal == valStr) return

    final String lastVal = state["last_${attribute}"]?.toString()
    final Long lastTime = state["lastTime_${attribute}"] as Long ?: 0L
    final Long now = now()

    if (lastVal == valStr && (now - lastTime) < 500) {
        logDebug "updateAttribute(): Suppressed rapid-fire duplicate ${attribute} event (${valStr}) received within ${now - lastTime}ms"
        return
    }

    state["last_${attribute}"] = valStr
    state["lastTime_${attribute}"] = now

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
        state.lastDebugEnabled = false
        logInfo "Debug logging disabled"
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

@Field static final Map SoftwareLuxSensitivityOpts = [
    defaultValue: 5,
    options: [ 1: "1 lx (Very High)", 2: "2 lx (High)", 5: "5 lx (Balanced - Default)", 10: "10 lx (Low)", 20: "20 lx (Minimal)", 50: "50 lx (Coarse)" ]
]

@Field static final Map HardwareLuxSensitivityOpts = [
    defaultValue: 5,
    options: [ 1: "1 lx Target Delta", 2: "2 lx Target Delta", 5: "5 lx Target Delta (Default)", 10: "10 lx Target Delta", 20: "20 lx Target Delta", 50: "50 lx Target Delta" ]
]

@Field static final Map HealthCheckIntervalOpts = [
    defaultValue: 480,
    options: [ 60: "Every Hour", 240: "Every 4 Hours", 480: "Every 8 Hours", 720: "Every 12 Hours", 1440: "Every 24 Hours", 0: "Disabled" ]
]

@Field static final int COMMAND_TIMEOUT = 10