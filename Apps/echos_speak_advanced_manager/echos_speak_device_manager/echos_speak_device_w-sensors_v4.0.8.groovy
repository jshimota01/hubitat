/**
 * Echos Speak Device W/Sensors Driver
 * Platform: Hubitat Elevation
 * Category: Convenient Architecture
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
 *
 **/
 /**
 *  Purpose:
 *  Child Device Driver for managing sensor and display-capable Amazon Echo devices bridged via Echos Speak Device Manager.
 *
 *  Changelog:
 * v4.0.8 - 2026/12/26 - Asynchronous Command Lifecycle Acknowledgement:
 *                           - Recognizes HTTP 202 as command accepted/pending rather than completed.
 *                           - Preserves existing command behavior and state handling.
 *  v4.0.7 - 2026/12/23 - Standardized Device Event Prefixes:
 *                          - Adds the current Hubitat device display name to INFO and WARN log messages.
 *                          - Keeps DEBUG, TRACE, and ERROR message formatting unchanged.
 *  v4.0.6 - 2026/12/23 - Standardized Device Event Logging:
 *                          - Keeps driver events identified by the Hubitat device name, without adding app/driver version text.
 *                          - Preserves existing message text, logging preferences, and other log levels.
 *  v4.0.5 - 2026/12/14 - Echo Dot with Clock Gen 5 Image Mapping Correction:
 *                          - Corrected device type A2DS1Q2TPDJ48U to use echo_dot_clock_gen5.
 *  v4.0.4 - 2026/11/22 - Capability and Live-State Separation:
 *                          - Added parseDeviceFeatureState() to apply live sensor/display values without replacing cached capabilities.
 *                          - Preserved temperature conversion, offsets, precision, motion normalization, and display state handling.
 *  v4.0.3 - 2026/11/22 - Targeted Device Refresh Scope:
 *                          - Removed the duplicate playback-state HTTP request from refresh().
 *                          - Delegated the complete targeted refresh to parent.refreshDeviceData(deviceNetworkId).
 *                          - Preserved all driver commands, capabilities, attributes, and behavior outside refresh scope.
 *  v4.0.2 - 2026/10/24 - Platform Last Activity At Timestamp Synchronization:
 *                          - Added recordActivity() and lastActivityCheck attribute to advance Hubitat platform Last Activity At timestamps during sync.
 *  v4.0.1 - 2026/10/17 - Log Formatting Cleanup:
 *                          - Refactored logMessage() helper and stripped explicit device.displayName prefixes from log statements to eliminate duplicate log label output.
 *  v4.0.0 - 2026/09/30 - Ecosystem Release Alignment:
 *                          - Promoted version baseline to 4.0.0 across the Echos Speak suite.
 *
 *                [KEEP] Prior change history is found in changelog_device.txt (v0.0.0 - v3.1.3)
 **/

import groovy.transform.Field
import java.math.RoundingMode

@Field static final List<String> alexaVoices = ["", "Ivy", "Joanna", "Joey", "Justin", "Kendra", "Kimberly", "Matthew", "Salli"]

@Field static final List<Map> deviceModelTable = [
    [deviceType: "AB72C64C86AW2", family: "ECHO", generation: "1", modelName: "Echo", imageFilename: "echo_gen1", validated: true],
    [deviceType: "A7WXQPH584YP", family: "ECHO", generation: "2", modelName: "Echo", imageFilename: "echo_gen2", validated: true],
    [deviceType: "A3FX4UWTP28V1P", family: "ECHO", generation: "3", modelName: "Echo", imageFilename: "echo_gen3", validated: true],
    [deviceType: "A3RMGO6LYLH7YN", family: "ECHO", generation: "4", modelName: "Echo", imageFilename: "echo_gen4", validated: true],
    [deviceType: "A2M35JJZWCQOMZ", family: "ECHO", generation: "1", modelName: "Echo Plus", imageFilename: "echo_plus_gen1", validated: true],
    [deviceType: "A18O6U1UQFJ0XK", family: "ECHO", generation: "2", modelName: "Echo Plus", imageFilename: "echo_plus_gen2", validated: true],
    [deviceType: "ASQZWP4GPYUT7", family: "ECHO", generation: "Unspecified", modelName: "Echo Pop", imageFilename: "echo_pop", validated: true],
    [deviceType: "AKNO1N0KSFN8L", family: "ECHO", generation: "1", modelName: "Echo Dot", imageFilename: "echo_dot_gen1", validated: true],
    [deviceType: "A3S5BH2HU6VAYF", family: "ECHO", generation: "2", modelName: "Echo Dot", imageFilename: "echo_dot_gen2", validated: true],
    [deviceType: "A32DDESGESSHZA", family: "ECHO", generation: "3", modelName: "Echo Dot", imageFilename: "echo_dot_gen3", validated: true],
    [deviceType: "A32DOYMUN6DTXA", family: "ECHO", generation: "3", modelName: "Echo Dot", imageFilename: "echo_dot_gen3", validated: true],
    [deviceType: "A1RABVCI4QCIKC", family: "ECHO", generation: "3", modelName: "Echo Dot", imageFilename: "echo_dot_gen3", validated: true],
    [deviceType: "A2U21SRK4QGSE1", family: "ECHO", generation: "4", modelName: "Echo Dot", imageFilename: "echo_dot_gen4", validated: true],
    [deviceType: "A4ZXE0RM7LQ7A", family: "ECHO", generation: "5", modelName: "Echo Dot", imageFilename: "echo_dot_gen5", validated: true],
    [deviceType: "A30YDR2MK8HMRV", family: "ECHO", generation: "3", modelName: "Echo Dot with Clock", imageFilename: "echo_dot_clock_gen3", validated: true],
    [deviceType: "A2H4LV5GIZ1JFT", family: "ECHO", generation: "4", modelName: "Echo Dot with Clock", imageFilename: "echo_dot_clock_gen4", validated: true],
    [deviceType: "A2DS1Q2TPDJ48U", family: "ECHO", generation: "5", modelName: "Echo Dot with Clock", imageFilename: "echo_dot_clock_gen5", validated: true],
    [deviceType: "A10A33FOX2NUBK", family: "ROOK", generation: "1", modelName: "Echo Spot", imageFilename: "echo_spot_gen1", validated: true],
    [deviceType: "A3EH2E0YZ30OD6", family: "ROOK", generation: "2", modelName: "Echo Spot", imageFilename: "echo_spot_gen2", validated: true],
    [deviceType: "A1NL4BVLQ4L3N3", family: "KNIGHT", generation: "1", modelName: "Echo Show", imageFilename: "echo_show_gen1", validated: true],
    [deviceType: "AWZZ5CVHX2CD", family: "KNIGHT", generation: "2", modelName: "Echo Show", imageFilename: "echo_show_gen2", validated: true],
    [deviceType: "A4ZP7ZC4PI6TO", family: "KNIGHT", generation: "1", modelName: "Echo Show 5", imageFilename: "echo_show_5", validated: true],
    [deviceType: "A1XWJRHALS1REP", family: "KNIGHT", generation: "2", modelName: "Echo Show 5", imageFilename: "echo_show_5", validated: true],
    [deviceType: "A11QM4H9HGV71H", family: "KNIGHT", generation: "3", modelName: "Echo Show 5", imageFilename: "echo_show_5", validated: true],
    [deviceType: "A1Z88NGR2BK6A2", family: "KNIGHT", generation: "1", modelName: "Echo Show 8", imageFilename: "echo_show_8", validated: true],
    [deviceType: "A15996VY63BQ2D", family: "KNIGHT", generation: "2", modelName: "Echo Show 8", imageFilename: "echo_show_8", validated: true],
    [deviceType: "A2UONLFQW0PADH", family: "KNIGHT", generation: "3", modelName: "Echo Show 8", imageFilename: "echo_show_8", validated: true],
    [deviceType: "A345JHMQDGG1M5", family: "KNIGHT", generation: "4", modelName: "Echo Show 8", imageFilename: "echo_show_8", validated: true],
    [deviceType: "AIPK7MM90V7TB", family: "KNIGHT", generation: "3", modelName: "Echo Show 10", imageFilename: "echo_show_10_gen3", validated: true],
    [deviceType: "A1EIANJ7PNB0Q7", family: "KNIGHT", generation: "1", modelName: "Echo Show 15", imageFilename: "echo_show_15", validated: true],
    [deviceType: "AQ24620N8QD5Q", family: "KNIGHT", generation: "2", modelName: "Echo Show 15", imageFilename: "echo_show_15", validated: true],
    [deviceType: "AZANTNEUTYY6L", family: "KNIGHT", generation: "Unspecified", modelName: "Echo Show 21", imageFilename: "echo_show_21", validated: true],
    [deviceType: "A2LLN0UXRW4N50", family: "KNIGHT", generation: "1", modelName: "Echo Show 11", imageFilename: "echo_show_11_gen1", validated: true],
    [deviceType: "A3RBAYBE7VM004", family: "ECHO", generation: "Unspecified", modelName: "Echo Studio", imageFilename: "echo_studio", validated: true],
    [deviceType: "A3VRME03NAXFUB", family: "ECHO", generation: "Unspecified", modelName: "Echo Flex", imageFilename: "echo_flex", validated: true],
    [deviceType: "A3SSG6GR8UU7SN", family: "ECHO", generation: "1", modelName: "Echo Sub", imageFilename: "echo_sub_gen1", validated: true],
    [deviceType: "A27VEYGQBW3YR5", family: "ECHO", generation: "Unspecified", modelName: "Echo Link", imageFilename: "echo_link", validated: false],
    [deviceType: "A2RU4B77X9R9NZ", family: "ECHO", generation: "Unspecified", modelName: "Echo Link Amp", imageFilename: "echo_link_amp", validated: false],
    [deviceType: "A1JJ0KFC4ZPNJ3", family: "ECHO", generation: "Unspecified", modelName: "Echo Input", imageFilename: "echo_input", validated: true],
    [deviceType: "A38949IHXHRQ5P", family: "ECHO", generation: "Unspecified", modelName: "Echo Tap", imageFilename: "echo_tap", validated: true],
    [deviceType: "A3IYPH06PH1HRA", family: "ECHO", generation: "Unspecified", modelName: "Echo Frames", imageFilename: "echo_frames", validated: false],
    [deviceType: "A15QWUTQ6FSMYX", family: "ECHO", generation: "2", modelName: "Echo Buds", imageFilename: "echo_buds_gen2", validated: false],
    [deviceType: "A303PJF6ISQ7IC", family: "ALEXA_AUTO", generation: "Unspecified", modelName: "Echo Auto", imageFilename: "echo_auto", validated: true],
    [deviceType: "A195TXHV1M5D4A", family: "ALEXA_AUTO", generation: "Unspecified", modelName: "Echo Auto", imageFilename: "echo_auto", validated: false],
    [deviceType: "ALT9P69K6LORD", family: "ALEXA_AUTO", generation: "Unspecified", modelName: "Echo Auto", imageFilename: "echo_auto", validated: false],
    [deviceType: "A13W6HQIHKEN3Z", family: "ALEXA_AUTO", generation: "Unspecified", modelName: "Echo Auto", imageFilename: "echo_auto", validated: false],
    [deviceType: "ADMKNMEVNL158", family: "KNIGHT", generation: "Unspecified", modelName: "Echo Hub", imageFilename: "echo_hub", validated: true],
    [deviceType: "A12GXV8XMS007S", family: "FIRE_TV", generation: "1", modelName: "Fire TV", imageFilename: "firetv_gen1", validated: false],
    [deviceType: "A2E0SNTXJVT7WK", family: "FIRE_TV", generation: "2", modelName: "Fire TV", imageFilename: "firetv_gen2", validated: false],
    [deviceType: "A2GFL5ZMWNE0PX", family: "FIRE_TV", generation: "3", modelName: "Fire TV", imageFilename: "firetv_gen3", validated: false],
    [deviceType: "A1P7E7V3FCZKU6", family: "FIRE_TV", generation: "3", modelName: "Fire TV", imageFilename: "firetv_gen3", validated: false],
    [deviceType: "A3IKB0DFR7GKZW", family: "FIRE_TV", generation: "3", modelName: "Fire TV", imageFilename: "firetv_gen3", validated: false],
    [deviceType: "A265XOI9586NML", family: "FIRE_TV", generation: "Unspecified", modelName: "Fire TV Stick", imageFilename: "firetv_stick_gen1", validated: false],
    [deviceType: "ADVBD696BHNV5", family: "FIRE_TV", generation: "1", modelName: "Fire TV Stick", imageFilename: "firetv_stick_gen1", validated: false],
    [deviceType: "A2LWARUGJLBYEW", family: "FIRE_TV", generation: "2", modelName: "Fire TV Stick", imageFilename: "firetv_stick_gen1", validated: false],
    [deviceType: "AKPGW064GI9HE", family: "FIRE_TV", generation: "3", modelName: "Fire TV Stick 4K", imageFilename: "firetv_stick_gen1", validated: false],
    [deviceType: "A31DTMEEVDDOIV", family: "FIRE_TV", generation: "Unspecified", modelName: "Fire TV Stick Lite", imageFilename: "unknown", validated: false],
    [deviceType: "A1WZKXFLI43K86", family: "FIRE_TV", generation: "Unspecified", modelName: "Fire TV Stick 4K Max", imageFilename: "unknown", validated: false],
    [deviceType: "A3EVMLQTU6WL1W", family: "FIRE_TV", generation: "Unspecified", modelName: "Fire TV Stick 4K Max", imageFilename: "unknown", validated: false],
    [deviceType: "A2JKHJ0PX4J3L3", family: "FIRE_TV_CUBE", generation: "2", modelName: "Fire TV Cube", imageFilename: "firetv_cube", validated: false],
    [deviceType: "A3HF4YRA2L7XGC", family: "FIRE_TV_CUBE", generation: "Unspecified", modelName: "Fire TV Cube", imageFilename: "firetv_cube", validated: false],
    [deviceType: "A1VGB7MHSIEYFK", family: "FIRE_TV_CUBE", generation: "3", modelName: "Fire TV Cube", imageFilename: "firetv_cube", validated: false],
    [deviceType: "AN630UQPG2CA4", family: "FIRE_TV", generation: "Unspecified", modelName: "Fire TV Toshiba", imageFilename: "firetv_toshiba", validated: false],
    [deviceType: "A1F8D55J0FWDTN", family: "FIRE_TV", generation: "Unspecified", modelName: "Fire TV Toshiba", imageFilename: "toshiba_firetv", validated: false],
    [deviceType: "AP4RS91ZQ0OOI", family: "FIRE_TV", generation: "Unspecified", modelName: "Fire TV Toshiba", imageFilename: "toshiba_firetv", validated: false],
    [deviceType: "AFF5OAL5E3DIU", family: "FIRE_TV", generation: "Unspecified", modelName: "Fire TV", imageFilename: "firetv_toshiba", validated: false],
    [deviceType: "AFF50AL5E3DIU", family: "FIRE_TV", generation: "Unspecified", modelName: "Fire TV Insignia", imageFilename: "insignia_firetv", validated: false],
    [deviceType: "A1Q7QCGNMXAKYW", family: "TABLET", generation: "Unspecified", modelName: "Fire Tablet", imageFilename: "amazon_tablet", validated: false],
    [deviceType: "ATNLRCEBX3W4P", family: "TABLET", generation: "Unspecified", modelName: "Fire Tablet", imageFilename: "amazon_tablet", validated: false],
    [deviceType: "A1J16TEDOYCZTN", family: "TABLET", generation: "Unspecified", modelName: "Fire Tablet", imageFilename: "amazon_tablet", validated: false],
    [deviceType: "A2M4YX06LWP8WI", family: "TABLET", generation: "Unspecified", modelName: "Fire Tablet", imageFilename: "amazon_tablet", validated: false],
    [deviceType: "A1C66CX2XD756O", family: "TABLET", generation: "Unspecified", modelName: "Fire Tablet HD", imageFilename: "amazon_tablet", validated: false],
    [deviceType: "A2N49KXGVA18AR", family: "TABLET", generation: "Unspecified", modelName: "Fire Tablet HD 10 Plus", imageFilename: "tablet_hd10", validated: false],
    [deviceType: "A3L0T0VL9A921N", family: "TABLET", generation: "Unspecified", modelName: "Fire Tablet HD 8", imageFilename: "tablet_hd10", validated: false],
    [deviceType: "AVU7CPPF2ZRAS", family: "TABLET", generation: "Unspecified", modelName: "Fire Tablet HD 8 Plus", imageFilename: "tablet_hd10", validated: false],
    [deviceType: "A38EHHIB10L47V", family: "TABLET", generation: "Unspecified", modelName: "Fire Tablet HD 8", imageFilename: "tablet_hd10", validated: false],
    [deviceType: "A3R9S4ZZECZ6YL", family: "TABLET", generation: "Unspecified", modelName: "Fire Tablet HD 10", imageFilename: "tablet_hd10", validated: false],
    [deviceType: "A2V9UEGZ82H4KZ", family: "TABLET", generation: "Unspecified", modelName: "Fire Tablet HD 10", imageFilename: "tablet_hd10", validated: false],
    [deviceType: "A3C9PE6TNYLTCH", family: "WHA", generation: "N/A", modelName: "Multiroom", imageFilename: "echo_wha", validated: true]
]

static String version() { return '4.0.8' }
def timeStamp() { return "2026/12/23 11:00 AM" }

metadata {
    definition (
        name: "Echos Speak Device W/Sensors",
        namespace: "jshimota",
        author: "James Shimota",
        importUrl: "https://raw.githubusercontent.com/jshimota01/hubitat/main/Drivers/echos_speak_device_sensors/echos_speak_device_sensors.groovy"
    ) {
        capability "SpeechSynthesis"
        capability "AudioVolume"
        capability "SwitchLevel"
        capability "TemperatureMeasurement"
        capability "MotionSensor"
        capability "Refresh"
        capability "Sensor"
        capability "Actuator"

        command "aRefresh"
        command "initialize"
        command "play"
        command "pause"
        command "stop"
        command "previousTrack"
        command "nextTrack"
        command "playText", [
            [name: "text*", type: "STRING", description: "Play text as speech"],
            [name: "voice", type: "ENUM", constraints: alexaVoices, description: "Optional Alexa SSML Voice Profile"],
            [name: "volume", type: "NUMBER", description: "Optional temporary speech volume (0-100)"]
        ]
        command "playTextAndRestore", [
            [name: "text*", type: "STRING", description: "Play text as speech"],
            [name: "voice", type: "ENUM", constraints: alexaVoices, description: "Optional Alexa SSML Voice Profile"],
            [name: "volume", type: "NUMBER", description: "Optional temporary speech volume (0-100)"]
        ]
        command "setVolume", [[name: "volumeLevel*", type: "NUMBER", description: "Set speaker volume level (0-100)"]]
        command "volumeUp"
        command "volumeDown"
        command "storeCurrentVolume"
        command "restoreLastVolume"
        command "mute"
        command "unmute"
        command "togglePlayback"
        command "replayLastSpokenText"
        command "speak", [
            [name: "text*", type: "STRING", description: "Text to speak out loud"],
            [name: "voice", type: "ENUM", constraints: alexaVoices, description: "Optional Alexa SSML Voice Profile"],
            [name: "volume", type: "NUMBER", description: "Optional temporary volume level (0-100)"],
            [name: "ignoreDnd", type: "ENUM", constraints: ["false", "true"], description: "Bypass Do Not Disturb mode"]
        ]
        command "playAnnouncement", [
            [name: "text*", type: "STRING", description: "Play text as an Alexa Announcement chime"],
            [name: "ignoreDnd", type: "ENUM", constraints: ["false", "true"], description: "Bypass Do Not Disturb mode"]
        ]
        command "playAnnouncementAndRestore", [
            [name: "text*", type: "STRING", description: "Announcement text to speak"],
            [name: "announceVolume", type: "NUMBER", description: "Temporary volume (0-100)"],
            [name: "ignoreDnd", type: "ENUM", constraints: ["false", "true"], description: "Bypass Do Not Disturb mode"]
        ]
        command "setDoNotDisturbOn"
        command "setDoNotDisturbOff"
        command "voiceCmdAsText", [[name: "text*", type: "STRING", description: "Execute Alexa voice command string as text"]]
        command "resetDriver"
        command "recordActivity"

        command "setDisplayBrightness", [[name: "level*", type: "NUMBER", description: "Display brightness level (0-100)"]]
        command "setDisplayPowerOn"
        command "setDisplayPowerOff"
        command "setAdaptiveBrightnessOn"
        command "setAdaptiveBrightnessOff"

        attribute "serialNumber", "string"
        attribute "family", "string"
        attribute "model", "string"
        attribute "generation", "string"
        attribute "modelNumber", "string"
        attribute "softwareVer", "string"
        attribute "amazonDeviceName", "string"

        attribute "onlineStatus", "string"
        attribute "doNotDisturb", "string"
        attribute "alexaWakeWord", "string"

        attribute "volume", "number"
        attribute "level", "number"
        attribute "mute", "string"
        attribute "status", "string"
        attribute "trackDescription", "string"
        attribute "trackData", "string"

        attribute "lastSpokenText", "string"
        attribute "lastAnnouncementText", "string"
        attribute "lastOutputType", "string"
        attribute "lastVoiceActivity", "string"
        attribute "lastActivityCheck", "string"

        attribute "iconFileName", "string"
        attribute "iconImage", "string"
        attribute "trackImage", "string"
        attribute "trackImageHtml", "string"

        attribute "displayBrightness", "number"
        attribute "displayPower", "string"
        attribute "adaptiveBrightness", "string"

        attribute "temperatureText", "string"
    }

    preferences {
        String tempUnit = location.temperatureScale ?: "F"

        input name: "tempOffset", type: "decimal", title: "<b>Temperature Offset</b>", description: "<i>Adjust temperature reading (-10.0 to +10.0 °${tempUnit}).</i>", range: "-10..10", defaultValue: 0.0
        input name: "tempPrecision", type: "enum", title: "<b>Display Decimal Precision - Temperature</b>", options: ["0": "0 Places", "1": "1 Place", "2": "2 Places"], description: "Choice of decimal precision for temperature readings<br>Default: <b>1 Place</b>", defaultValue: "1", required: true
        input name: "tempScale", type: "enum", title: "<b>Display Unit - Temperature</b>", options: ["LOC": "Location Default (°${tempUnit})", "F": "Fahrenheit (°F)", "C": "Celsius (°C)"], description: "Choice of temperature unit formatting used in events and attributes<br>Default: <b>Location Default</b>", defaultValue: "LOC", required: true

        input name: "logInfoEnable", type: "bool", title: "Logging - Enable Info Logging", description: "Enable to output normal activity to log<br>Default: <b>On</b>", defaultValue: true, required: true
        input name: "logErrorEnable", type: "bool", title: "Logging - Enable Error Logging", description: "Enable to output error activity to log<br>Default: <b>On</b>", defaultValue: true, required: true
        input name: "logWarnEnable", type: "bool", title: "Logging - Enable Warning Logging", description: "Enable to output warning activity to log<br>Default: <b>Off</b>", defaultValue: false, required: true
        input name: "logDebugEnable", type: "bool", title: "Logging - Enable Debug Logging", description: "Enable to output debugging activity to log<br>Default: <b>Off</b><br>(Is turned on for 30 minutes after Initialized or first installed)", defaultValue: false, required: true
        input name: "logTraceEnable", type: "bool", title: "Logging - Enable Detailed Trace Logging", description: "Enable to output tracing activity to log<br>Default: <b>Off</b>", defaultValue: false, required: true
    }
}

public void recordActivity() {
    String nowFormatted = new Date().format("yyyy/MM/dd hh:mm a", location.timeZone ?: TimeZone.getDefault())
    sendEvent(name: "lastActivityCheck", value: nowFormatted, isStateChange: true)
    logTrace "recordActivity() advanced Hubitat device Last Activity At timestamp -> ${nowFormatted}"
}

private void updateAttribute(String name, Object value, String unit = null) {
    if (value == null) return
    Object cur = device.currentValue(name)
    if (cur != value && cur?.toString() != value.toString()) {
        if (unit != null) {
            sendEvent(name: name, value: value, unit: unit)
        } else {
            sendEvent(name: name, value: value)
        }
    }
}

public Map getCapabilitiesMap() {
    return state.capabilitiesMap ?: [:]
}

private Boolean hasServerCapability(String capKey) {
    Map caps = getCapabilitiesMap()
    return (caps[capKey] == true)
}

private void checkAndLogVersionDemarcation() {
    String currentVer = version()
    if (state.driverVersion != currentVer) {
        logTrace "=================== DRIVER VERSION UPDATE: v${currentVer} (${timeStamp()}) ==================="
        state.driverVersion = currentVer
    }
}

def installed() {
    checkAndLogVersionDemarcation()
    logInfo "Installing device driver v${version()} (${timeStamp()})..."
    initializeDriverLifecycle(true)
}

def updated() {
    checkAndLogVersionDemarcation()
    logInfo "Preferences updated"
    
    // Clear state invalidation variables to ensure offset/precision/scale changes recalculate cleanly
    state.remove("last_temperature")
    state.remove("last_temperatureText")

    initializeDriverLifecycle(false)
}

void initialize() {
    logInfo "Initialize requested"
    refresh()
}

private void initializeDriverLifecycle(Boolean isInstall = false) {
    checkAndLogVersionDemarcation()
    unschedule("disableDebugLogging")

    if (state.containsKey("capabilities")) {
        logDebug "Removing legacy state.capabilities entry in favor of state.capabilitiesMap"
        state.remove("capabilities")
    }

    device.deleteCurrentState("deviceStatus")
    device.deleteCurrentState("transportStatus")

    if (device.currentValue("serialNumber") == null) updateAttribute("serialNumber", device.deviceNetworkId)
    if (device.currentValue("family") == null) updateAttribute("family", "ECHO")
    if (device.currentValue("model") == null) updateAttribute("model", "Echo")
    if (device.currentValue("generation") == null) updateAttribute("generation", "Unknown")
    if (device.currentValue("modelNumber") == null) updateAttribute("modelNumber", "Unknown")
    if (device.currentValue("softwareVer") == null) updateAttribute("softwareVer", "Unknown")
    if (device.currentValue("amazonDeviceName") == null) updateAttribute("amazonDeviceName", "None")

    if (device.currentValue("onlineStatus") == null) updateAttribute("onlineStatus", "online")
    if (device.currentValue("doNotDisturb") == null) updateAttribute("doNotDisturb", "disabled")
    if (device.currentValue("alexaWakeWord") == null) updateAttribute("alexaWakeWord", "ALEXA")

    if (device.currentValue("volume") == null) updateAttribute("volume", 50, "%")
    if (device.currentValue("level") == null) updateAttribute("level", 50, "%")
    if (device.currentValue("mute") == null) updateAttribute("mute", "unmuted")
    if (device.currentValue("status") == null) updateAttribute("status", "stopped")
    if (device.currentValue("trackDescription") == null) updateAttribute("trackDescription", "Stopped")
    if (device.currentValue("trackData") == null) updateAttribute("trackData", "{}")

    if (device.currentValue("lastSpokenText") == null) updateAttribute("lastSpokenText", "None")
    if (device.currentValue("lastAnnouncementText") == null) updateAttribute("lastAnnouncementText", "None")
    if (device.currentValue("lastOutputType") == null) updateAttribute("lastOutputType", "speak")
    if (device.currentValue("lastVoiceActivity") == null) updateAttribute("lastVoiceActivity", "None")

    if (device.currentValue("iconFileName") == null) updateAttribute("iconFileName", "None")
    if (device.currentValue("iconImage") == null) updateAttribute("iconImage", "None")
    if (device.currentValue("trackImage") == null) updateAttribute("trackImage", "None")
    if (device.currentValue("trackImageHtml") == null) updateAttribute("trackImageHtml", "None")

    if (state.storedVolume == null) state.storedVolume = 50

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

    refresh()
}

void aRefresh() {
    logInfo "GUI Action: [aRefresh] button clicked."
    refresh()
}

def refresh() {
    logInfo "GUI Action: [Refresh] button clicked."
    logTrace "--> refresh() Initiated -> Requesting device and media refresh..."
    if (parent) {
        // Parent owns the targeted refresh, including the single playback-state request.
        parent.refreshDeviceData(device.deviceNetworkId)
    } else {
        logError "Parent application reference missing."
    }
    logTrace "<-- refresh() Completed"
}

private Boolean processDndBypass(Object ignoreDnd) {
    logTrace "--> processDndBypass() Initiated -> Ignore DND: ${ignoreDnd}"
    Boolean bypassDnd = (ignoreDnd == true || ignoreDnd.toString() == "true")
    Boolean isDndActive = (device.currentValue("doNotDisturb") == "enabled")

    if (isDndActive && bypassDnd) {
        logInfo "Ignore DND active. Temporarily disabling Do Not Disturb for speech output."
        int currentCount = state.dndBypassActiveCount ?: 0
        state.dndBypassActiveCount = currentCount + 1
        state.lastDndBypassTime = now()
        setDoNotDisturbOff()
        logTrace "<-- processDndBypass() Bypassed DND"
        return true
    }
    logTrace "<-- processDndBypass() No Bypass Needed"
    return false
}

private void scheduleDndRestore(String text, Boolean didBypass) {
    if (didBypass) {
        int wordCount = text ? text.split("\\s+").size() : 10
        int dndRestoreDelay = Math.max(10, (int) Math.ceil(wordCount * 0.35) + 8)
        logDebug "scheduleDndRestore() Scheduling DND restore in ${dndRestoreDelay}s"
        runIn(dndRestoreDelay, "restoreDoNotDisturbAfterSpeech")
    }
}

void playText(String text, String voice = null, Object volume = null) {
    if (!text) return
    logInfo "GUI Action: [playText] triggered -> Routing text through speak(): \"${text}\"${voice ? " | Voice: ${voice}" : ""}${volume != null ? " | Volume: ${volume}%" : ""}"
    speak(text, voice, volume, false)
}

void playTextAndRestore(String text, String voice = null, Object volume = null) {
    if (!text) return
    logInfo "GUI Action: [playTextAndRestore] triggered -> Routing text through speak() with volume (${volume ?: 'current'}%): \"${text}\"${voice ? " | Voice: ${voice}" : ""}"
    speak(text, voice, volume, false)
}

void speak(String text, Object voiceOrVolume) {
    if (!text) return
    if (voiceOrVolume != null && voiceOrVolume.toString().isNumber()) {
        speak(text, null, voiceOrVolume, false)
    } else {
        speak(text, voiceOrVolume?.toString(), null, false)
    }
}

void speak(String text, String voice = null, Object volume = null, Object ignoreDnd = false) {
    if (!text) return

    Boolean isWha = isWhaDevice()
    Boolean speechSupported = hasServerCapability("speechSynthesis")

    if (!speechSupported && !isWha) {
        logWarn "speak() suppressed: Server capability contract indicates speechSynthesis is unsupported."
        return
    }

    if (isWha && !speechSupported) {
        logInfo "WHA speech override active: allowing speak() because the server can route WHA speech to physical cluster members despite speechSynthesis=false."
    }

    String selectedVoice = (voice && voice.trim() != "" && voice != "Default") ? voice.trim() : null
    logInfo "GUI Action: [speak] command triggered -> Text: \"${text}\"${selectedVoice ? " | Voice: ${selectedVoice}" : " | Voice: Default"}${volume != null ? " | Volume: ${volume}%" : ""}${ignoreDnd ? " | Ignore DND: true" : ""}"
    logTrace "--> speak() Initiated"
    
    Boolean didBypass = processDndBypass(ignoreDnd)

    if (volume != null && volume.toString().isNumber()) {
        int targetVol = Math.max(0, Math.min(100, volume.toBigDecimal().intValue()))
        int currentVol = device.currentValue("volume") != null ? device.currentValue("volume").toInteger() : 75
        if (targetVol != currentVol) {
            logDebug "speak() setting temporary speech volume to ${targetVol}%"
            storeCurrentVolume()
            setVolume(targetVol)
            int wordCount = text.split("\\s+").size()
            int restoreDelay = Math.max(6, (int) Math.ceil(wordCount * 0.35) + 5)
            runIn(restoreDelay, "restoreVolumeAfterSpeech")
        }
    }
    
    processOutputPayload(text, "speak", [text: text, voice: selectedVoice])
    scheduleDndRestore(text, didBypass)
    logTrace "<-- speak() Completed"
}

void playAnnouncement(String text, Object ignoreDnd = false) {
    if (!text) return
    if (!hasServerCapability("audioNotification")) {
        logWarn "playAnnouncement() suppressed: Server capability contract indicates audioNotification is unsupported."
        return
    }
    logInfo "GUI Action: [playAnnouncement] triggered -> Text: \"${text}\"${ignoreDnd ? " | Ignore DND: true" : ""}"
    logTrace "--> playAnnouncement() Initiated"
    Boolean didBypass = processDndBypass(ignoreDnd)
    processOutputPayload(text, "announce", [text: text])
    scheduleDndRestore(text, didBypass)
    logTrace "<-- playAnnouncement() Completed"
}

void playAnnouncementAndRestore(String text, Object announceVolume = null, Object ignoreDnd = false) {
    if (!text) return
    if (!hasServerCapability("audioNotification")) {
        logWarn "playAnnouncementAndRestore() suppressed: Server capability contract indicates audioNotification is unsupported."
        return
    }
    logInfo "GUI Action: [playAnnouncementAndRestore] triggered -> Text: \"${text}\" | Vol: ${announceVolume}%${ignoreDnd ? " | Ignore DND: true" : ""}"
    logTrace "--> playAnnouncementAndRestore() Initiated"

    int currentVol = device.currentValue("volume") != null ? device.currentValue("volume").toInteger() : 75
    int targetVol = (announceVolume != null && announceVolume.toString().isNumber()) ? Math.max(0, Math.min(100, announceVolume.toBigDecimal().intValue())) : currentVol

    if (targetVol != currentVol) {
        logDebug "playAnnouncementAndRestore() setting temporary volume to ${targetVol}%"
        storeCurrentVolume()
        setVolume(targetVol)
        int wordCount = text.split("\\s+").size()
        int restoreDelay = Math.max(7, (int) Math.ceil(wordCount * 0.35) + 6)
        runIn(restoreDelay, "restoreVolumeAfterSpeech")
    }

    playAnnouncement(text, ignoreDnd)
    logTrace "<-- playAnnouncementAndRestore() Completed"
}

void replayLastSpokenText() {
    logInfo "GUI Action: [replayLastSpokenText] button clicked."
    logTrace "--> replayLastSpokenText() Initiated"
    String lastType = state.lastOutputType ?: device.currentValue("lastOutputType") ?: "speak"

    if (lastType == "announce") {
        String lastAnn = state.lastAnnouncementText ?: device.currentValue("lastAnnouncementText")
        if (lastAnn && lastAnn != "None") {
            logInfo "Replaying last announcement: \"${lastAnn}\""
            playAnnouncement(lastAnn)
        } else {
            logWarn "Replay requested for announcement, but no previous announcement text is stored."
        }
    } else {
        String lastSpoken = state.lastSpokenText ?: device.currentValue("lastSpokenText")
        if (lastSpoken && lastSpoken != "None") {
            logInfo "Replaying last spoken text: \"${lastSpoken}\""
            speak(lastSpoken)
        } else {
            logWarn "Replay requested, but no previous spoken text is stored."
        }
    }
    logTrace "<-- replayLastSpokenText() Completed"
}

private void processOutputPayload(String text, String commandType, Map payload) {
    if (!text) {
        logWarn "Suppressed empty ${commandType} request."
        return
    }

    logTrace "--> processOutputPayload() [${commandType}] -> Text: '${text}'"
    state.lastOutputType = commandType
    sendEvent(name: "lastOutputType", value: commandType, isStateChange: true)

    if (commandType == "announce") {
        state.lastAnnouncementText = text
        sendEvent(name: "lastAnnouncementText", value: text, isStateChange: true)
    } else {
        state.lastSpokenText = text
        sendEvent(name: "lastSpokenText", value: text, isStateChange: true)
    }

    if (parent) {
        logDebug "processOutputPayload() dispatching '${commandType}' payload to parent bridge"
        Boolean success = parent.sendBridgeCommand(device.deviceNetworkId, commandType, payload)
        if (!success) {
            logError "${commandType} payload dispatch failed on bridge server."
        }
    } else {
        logError "Parent application reference missing."
    }
    logTrace "<-- processOutputPayload() Submission Completed"
}

void restoreVolumeAfterSpeech() {
    logTrace "--> restoreVolumeAfterSpeech() Callback triggered"
    restoreLastVolume()
    logTrace "<-- restoreVolumeAfterSpeech() Completed"
}

void restoreDoNotDisturbAfterSpeech() {
    logTrace "--> restoreDoNotDisturbAfterSpeech() Callback triggered"
    long lastBypassTime = state.lastDndBypassTime ?: 0L
    long elapsedTime = now() - lastBypassTime

    if (elapsedTime < 8000) {
        logDebug "Skipping DND restoration; a newer Ignore DND transaction occurred recently (${elapsedTime}ms ago)."
        logTrace "<-- restoreDoNotDisturbAfterSpeech() Aborted due to race guard"
        return
    }

    int activeCount = state.dndBypassActiveCount ?: 0
    if (activeCount > 0) {
        state.dndBypassActiveCount = activeCount - 1
    }

    if ((state.dndBypassActiveCount ?: 0) == 0) {
        logInfo "Re-enabling Do Not Disturb following Ignore DND speech completion."
        setDoNotDisturbOn()
        state.remove("lastDndBypassTime")
        state.remove("dndBypassActiveCount")
    } else {
        logDebug "DND restoration deferred; ${state.dndBypassActiveCount} active bypass operations remain queued."
    }
    logTrace "<-- restoreDoNotDisturbAfterSpeech() Completed"
}

void voiceCmdAsText(String text) {
    if (!text) return
    logInfo "GUI Action: [voiceCmdAsText] triggered -> Text: \"${text}\""
    logTrace "--> voiceCmdAsText() Initiated"
    if (parent) {
        Boolean success = parent.sendBridgeCommand(device.deviceNetworkId, "voiceCmdAsText", [text: text])
        if (!success) {
            logError "voiceCmdAsText command failed on bridge server."
        }
    } else {
        logError "Parent application reference missing."
    }
    logTrace "<-- voiceCmdAsText() Submission Completed"
}

private Boolean isWhaDevice() {
    String familyVal = device.currentValue("family")?.toString()?.trim()?.toUpperCase()
    String dataFamily = device.getDataValue("family")?.toString()?.trim()?.toUpperCase()

    return (familyVal == "WHA" || dataFamily == "WHA")
}

private void updateCapabilityOverrideAudit(Map caps) {
    List<String> overriddenCaps = []

    if (isWhaDevice() && caps.speechSynthesis != true) {
        overriddenCaps.add("speechSynthesis false>true")
    }

    state.capabilityMapOverrides = overriddenCaps ? overriddenCaps.join(", ") : "None"
}

void setDisplayBrightness(level) {
    if (level == null) return
    if (!hasServerCapability("displayBrightness")) {
        logWarn "setDisplayBrightness() suppressed: Server capability contract indicates displayBrightness is unsupported."
        return
    }
    int targetVal = Math.max(0, Math.min(100, level.toBigDecimal().intValue()))
    logInfo "GUI Action: [setDisplayBrightness] -> Target: ${targetVal}%"
    
    if (parent) {
        Map acknowledgement = parent.sendBridgeCommandDetailed(device.deviceNetworkId, "setDisplayBrightness", [level: targetVal])
        if (acknowledgement?.completed == true) {
            updateAttribute("displayBrightness", targetVal, "%")
            if (hasServerCapability("displayBrightness")) {
                updateAttribute("level", targetVal, "%")
            }
        } else if (acknowledgement?.accepted == true) {
            logDebug "setDisplayBrightness accepted by bridge; awaiting Amazon completion | Transaction: ${acknowledgement.transactionId ?: 'not-provided'}"
        } else {
            logError "setDisplayBrightness command failed on bridge server."
        }
    } else {
        logError "Parent application reference missing."
    }
}

void setDisplayPowerOn() {
    if (!hasServerCapability("display")) {
        logWarn "setDisplayPowerOn() suppressed: Server capability contract indicates display is unsupported."
        return
    }
    logInfo "GUI Action: [setDisplayPowerOn]"
    if (parent) {
        Map acknowledgement = parent.sendBridgeCommandDetailed(device.deviceNetworkId, "setDisplayPowerOn", [:])
        if (acknowledgement?.completed == true) {
            updateAttribute("displayPower", "on")
        } else if (acknowledgement?.accepted == true) {
            logDebug "setDisplayPowerOn accepted by bridge; awaiting Amazon completion | Transaction: ${acknowledgement.transactionId ?: 'not-provided'}"
        } else {
            logError "setDisplayPowerOn command failed on bridge server."
        }
    } else {
        logError "Parent application reference missing."
    }
}

void setDisplayPowerOff() {
    if (!hasServerCapability("display")) {
        logWarn "setDisplayPowerOff() suppressed: Server capability contract indicates display is unsupported."
        return
    }
    logInfo "GUI Action: [setDisplayPowerOff]"
    if (parent) {
        Map acknowledgement = parent.sendBridgeCommandDetailed(device.deviceNetworkId, "setDisplayPowerOff", [:])
        if (acknowledgement?.completed == true) {
            updateAttribute("displayPower", "off")
        } else if (acknowledgement?.accepted == true) {
            logDebug "setDisplayPowerOff accepted by bridge; awaiting Amazon completion | Transaction: ${acknowledgement.transactionId ?: 'not-provided'}"
        } else {
            logError "setDisplayPowerOff command failed on bridge server."
        }
    } else {
        logError "Parent application reference missing."
    }
}

void setAdaptiveBrightnessOn() {
    if (!hasServerCapability("adaptiveBrightness")) {
        logWarn "setAdaptiveBrightnessOn() suppressed: Server capability contract indicates adaptiveBrightness is unsupported."
        return
    }
    logInfo "GUI Action: [setAdaptiveBrightnessOn]"
    if (parent) {
        Map acknowledgement = parent.sendBridgeCommandDetailed(device.deviceNetworkId, "setAdaptiveBrightnessOn", [:])
        if (acknowledgement?.completed == true) {
            updateAttribute("adaptiveBrightness", "on")
        } else if (acknowledgement?.accepted == true) {
            logDebug "setAdaptiveBrightnessOn accepted by bridge; awaiting Amazon completion | Transaction: ${acknowledgement.transactionId ?: 'not-provided'}"
        } else {
            logError "setAdaptiveBrightnessOn command failed on bridge server."
        }
    } else {
        logError "Parent application reference missing."
    }
}

void setAdaptiveBrightnessOff() {
    if (!hasServerCapability("adaptiveBrightness")) {
        logWarn "setAdaptiveBrightnessOff() suppressed: Server capability contract indicates adaptiveBrightness is unsupported."
        return
    }
    logInfo "GUI Action: [setAdaptiveBrightnessOff]"
    if (parent) {
        Map acknowledgement = parent.sendBridgeCommandDetailed(device.deviceNetworkId, "setAdaptiveBrightnessOff", [:])
        if (acknowledgement?.completed == true) {
            updateAttribute("adaptiveBrightness", "off")
        } else if (acknowledgement?.accepted == true) {
            logDebug "setAdaptiveBrightnessOff accepted by bridge; awaiting Amazon completion | Transaction: ${acknowledgement.transactionId ?: 'not-provided'}"
        } else {
            logError "setAdaptiveBrightnessOff command failed on bridge server."
        }
    } else {
        logError "Parent application reference missing."
    }
}

void play() {
    if (!hasServerCapability("musicPlayer")) {
        logWarn "play() suppressed: Server capability contract indicates musicPlayer is unsupported."
        return
    }
    logInfo "GUI Action: [play] command triggered."
    logTrace "--> play() Initiated"
    if (parent) {
        Boolean success = parent.sendBridgeCommand(device.deviceNetworkId, "play", [:])
        if (!success) {
            logError "play() command HTTP request failed to execute on bridge server."
        }
    } else {
        logError "Parent application reference missing."
    }
    logTrace "<-- play() Transport Dispatch Completed"
}

void pause() {
    if (!hasServerCapability("musicPlayer")) {
        logWarn "pause() suppressed: Server capability contract indicates musicPlayer is unsupported."
        return
    }
    logInfo "GUI Action: [pause] command triggered."
    logTrace "--> pause() Initiated"
    if (parent) {
        Boolean success = parent.sendBridgeCommand(device.deviceNetworkId, "pause", [:])
        if (!success) {
            logError "pause() command HTTP request failed to execute on bridge server."
        }
    } else {
        logError "Parent application reference missing."
    }
    logTrace "<-- pause() Transport Dispatch Completed"
}

void stop() {
    if (!hasServerCapability("musicPlayer")) {
        logWarn "stop() suppressed: Server capability contract indicates musicPlayer is unsupported."
        return
    }
    logInfo "GUI Action: [stop] command triggered."
    logTrace "--> stop() Initiated"
    if (parent) {
        Boolean success = parent.sendBridgeCommand(device.deviceNetworkId, "stop", [:])
        if (!success) {
            logError "stop() command HTTP request failed to execute on bridge server."
        }
    } else {
        logError "Parent application reference missing."
    }
    logTrace "<-- stop() Transport Dispatch Completed"
}

void previousTrack() {
    if (!hasServerCapability("musicPlayer")) {
        logWarn "previousTrack() suppressed: Server capability contract indicates musicPlayer is unsupported."
        return
    }
    logInfo "GUI Action: [previousTrack] command triggered."
    logTrace "--> previousTrack() Initiated"
    if (parent) {
        Boolean success = parent.sendBridgeCommand(device.deviceNetworkId, "previousTrack", [:])
        if (!success) {
            logError "previousTrack() command HTTP request failed to execute on bridge server."
        }
    } else {
        logError "Parent application reference missing."
    }
    logTrace "<-- previousTrack() Transport Dispatch Completed"
}

void nextTrack() {
    if (!hasServerCapability("musicPlayer")) {
        logWarn "nextTrack() suppressed: Server capability contract indicates musicPlayer is unsupported."
        return
    }
    logInfo "GUI Action: [nextTrack] command triggered."
    logTrace "--> nextTrack() Initiated"
    if (parent) {
        Boolean success = parent.sendBridgeCommand(device.deviceNetworkId, "nextTrack", [:])
        if (!success) {
            logError "nextTrack() command HTTP request failed to execute on bridge server."
        }
    } else {
        logError "Parent application reference missing."
    }
    logTrace "<-- nextTrack() Transport Dispatch Completed"
}

void togglePlayback() {
    if (!hasServerCapability("musicPlayer")) {
        logWarn "togglePlayback() suppressed: Server capability contract indicates musicPlayer is unsupported."
        return
    }
    logInfo "GUI Action: [togglePlayback] button clicked."
    logTrace "--> togglePlayback() Initiated -> Querying live server media endpoint..."
    if (parent) {
        Map mediaData = parent.fetchDeviceMediaState(device.deviceNetworkId)
        handleMediaStateAndToggle(mediaData)
    } else {
        logError "Parent application reference missing."
    }
    logTrace "<-- togglePlayback() Transport Dispatch Completed"
}

private void handleMediaStateAndToggle(Map mediaData) {
    logTrace "--> handleMediaStateAndToggle() Initiated"
    if (!mediaData || mediaData.success != true) {
        logError "togglePlayback() failed: Unable to fetch live media state from bridge server."
        return
    }

    Map res = mediaData.result ?: [:]
    Boolean isPlaying = (res.playing == true || res.state?.toString()?.toUpperCase() == "PLAYING")
    String serverStateStr = res.state ?: (isPlaying ? "PLAYING" : "PAUSED/IDLE")

    logInfo "togglePlayback() Authoritative Server State: [${serverStateStr}] (playing: ${isPlaying})"

    if (isPlaying) {
        logInfo "Active media detected on server. Dispatching pause."
        pause()
    } else {
        logInfo "Media inactive/paused on server. Dispatching play."
        play()
    }
    logTrace "<-- handleMediaStateAndToggle() Completed"
}

void setLevel(level, duration = null) {
    if (hasServerCapability("displayBrightness")) {
        logInfo "GUI Action: [setLevel] triggered -> Display Brightness Level: ${level}%"
        setDisplayBrightness(level)
    } else {
        logInfo "GUI Action: [setLevel] triggered -> Volume Level: ${level}%"
        setVolume(level)
    }
}

void setVolume(volumeLevel) {
    if (volumeLevel == null) return
    if (!hasServerCapability("audioVolume")) {
        logWarn "setVolume() suppressed: Server capability contract indicates audioVolume is unsupported."
        return
    }
    int vol = Math.max(0, Math.min(100, volumeLevel.toBigDecimal().intValue()))

    logInfo "GUI Action: [setVolume] triggered -> Target Level: ${vol}%"
    logTrace "--> setVolume() Initiated"
    updateAttribute("volume", vol, "%")
    if (!hasServerCapability("displayBrightness")) {
        updateAttribute("level", vol, "%")
    }
    
    if (parent) {
        Boolean success = parent.sendBridgeCommand(device.deviceNetworkId, "volume", [level: vol])
        if (!success) {
            logError "setVolume command failed on bridge server."
        }
    } else {
        logError "Parent application reference missing."
    }
    logTrace "<-- setVolume() Completed"
}

void volumeUp() {
    if (!hasServerCapability("audioVolume")) {
        logWarn "volumeUp() suppressed: Server capability contract indicates audioVolume is unsupported."
        return
    }
    logInfo "GUI Action: [volumeUp] button clicked."
    logTrace "--> volumeUp() Initiated"
    int currentVol = device.currentValue("volume") != null ? device.currentValue("volume").toInteger() : 75
    int targetVol = Math.min(100, currentVol + 5)
    logDebug "volumeUp() calculated target: ${targetVol}% (from ${currentVol}%)"
    setVolume(targetVol)
    logTrace "<-- volumeUp() Completed"
}

void volumeDown() {
    if (!hasServerCapability("audioVolume")) {
        logWarn "volumeDown() suppressed: Server capability contract indicates audioVolume is unsupported."
        return
    }
    logInfo "GUI Action: [volumeDown] button clicked."
    logTrace "--> volumeDown() Initiated"
    int currentVol = device.currentValue("volume") != null ? device.currentValue("volume").toInteger() : 75
    int targetVol = Math.max(0, currentVol - 5)
    logDebug "volumeDown() calculated target: ${targetVol}% (from ${currentVol}%)"
    setVolume(targetVol)
    logTrace "<-- volumeDown() Completed"
}

void storeCurrentVolume() {
    logInfo "GUI Action: [storeCurrentVolume] button clicked."
    logTrace "--> storeCurrentVolume() Initiated"
    int currentVol = device.currentValue("volume") != null ? device.currentValue("volume").toInteger() : 75
    state.storedVolume = currentVol
    logInfo "Stored current volume level: ${currentVol}%"
    logTrace "<-- storeCurrentVolume() Completed"
}

void restoreLastVolume() {
    logInfo "GUI Action: [restoreLastVolume] button clicked."
    logTrace "--> restoreLastVolume() Initiated"
    if (state.storedVolume != null) {
        int restoreVol = state.storedVolume.toInteger()
        logInfo "Restoring last stored volume level: ${restoreVol}%"
        setVolume(restoreVol)
    } else {
        logWarn "restoreLastVolume() called, but no saved volume exists in state.storedVolume!"
    }
    logTrace "<-- restoreLastVolume() Completed"
}

void mute() {
    if (!hasServerCapability("audioVolume")) {
        logWarn "mute() suppressed: Server capability contract indicates audioVolume is unsupported."
        return
    }
    logInfo "GUI Action: [mute] button clicked."
    logTrace "--> mute() Initiated"
    String currentMuteState = device.currentValue("mute")
    
    if (currentMuteState != "muted") {
        int activeVol = device.currentValue("volume") != null ? device.currentValue("volume").toInteger() : 75
        state.muteVolume = activeVol
        logInfo "Muting output. Saved active volume (${activeVol}%) to state.muteVolume"
    } else {
        logDebug "mute() called, but device is already muted. Preserving state.muteVolume (${state.muteVolume}%)."
    }

    updateAttribute("mute", "muted")
    updateAttribute("volume", 0, "%")
    if (!hasServerCapability("displayBrightness")) {
        updateAttribute("level", 0, "%")
    }
    
    if (parent) {
        Boolean success = parent.sendBridgeCommand(device.deviceNetworkId, "volume", [level: 0])
        if (!success) {
            logError "mute command failed on bridge server."
        }
    } else {
        logError "Parent application reference missing."
    }
    logTrace "<-- mute() Completed"
}

void unmute() {
    if (!hasServerCapability("audioVolume")) {
        logWarn "unmute() suppressed: Server capability contract indicates audioVolume is unsupported."
        return
    }
    logInfo "GUI Action: [unmute] button clicked."
    logTrace "--> unmute() Initiated"
    
    int targetRestoreVol = (state.muteVolume != null && state.muteVolume.toInteger() > 0) ? state.muteVolume.toInteger() : 30
    logInfo "Unmuting output. Restoring target volume to ${targetRestoreVol}%"

    updateAttribute("mute", "unmuted")
    setVolume(targetRestoreVol)
    state.remove("muteVolume")
    logTrace "<-- unmute() Completed"
}

void setDoNotDisturbOn() {
    logInfo "GUI Action: [setDoNotDisturbOn] button clicked."
    logTrace "--> setDoNotDisturbOn() Initiated"
    if (parent) {
        Map acknowledgement = parent.sendBridgeCommandDetailed(device.deviceNetworkId, "dnd", [state: true])
        if (acknowledgement?.completed == true) {
            updateAttribute("doNotDisturb", "enabled")
        } else if (acknowledgement?.accepted == true) {
            logDebug "setDoNotDisturbOn accepted by bridge; awaiting Amazon completion | Transaction: ${acknowledgement.transactionId ?: 'not-provided'}"
        } else {
            logError "setDoNotDisturbOn command failed on bridge server."
        }
    } else {
        logError "Parent application reference missing."
    }
    logTrace "<-- setDoNotDisturbOn() Submission Completed"
}

void setDoNotDisturbOff() {
    logInfo "GUI Action: [setDoNotDisturbOff] button clicked."
    logTrace "--> setDoNotDisturbOff() Initiated"
    if (parent) {
        Map acknowledgement = parent.sendBridgeCommandDetailed(device.deviceNetworkId, "dnd", [state: false])
        if (acknowledgement?.completed == true) {
            updateAttribute("doNotDisturb", "disabled")
        } else if (acknowledgement?.accepted == true) {
            logDebug "setDoNotDisturbOff accepted by bridge; awaiting Amazon completion | Transaction: ${acknowledgement.transactionId ?: 'not-provided'}"
        } else {
            logError "setDoNotDisturbOff command failed on bridge server."
        }
    } else {
        logError "Parent application reference missing."
    }
    logTrace "<-- setDoNotDisturbOff() Submission Completed"
}

void parseDeviceFeatures(Map resp) {
    if (!resp) return
    Map payload = (resp.result instanceof Map) ? resp.result : resp
    
    if (!(payload.capabilities instanceof Map)) {
        logWarn "parseDeviceFeatures() received invalid or missing capabilities payload. Preserving existing capabilities map."
        return
    }

    long now = new Date().getTime()
    long lastUpdate = (state.lastCapabilityTimestamp ?: 0L) as Long
    
    if (now < lastUpdate) {
        logWarn "parseDeviceFeatures() received out-of-order capability response. Preserving current state."
        return
    }

    logTrace "--> parseDeviceFeatures() Processing server feature payload: ${payload}"

    Map caps = payload.capabilities as Map
    Map errs = (payload.errors instanceof Map) ? payload.errors : [:]

    state.capabilitiesMap = [
        temperatureMeasurement: (caps.temperatureMeasurement == true || caps.temperature == true),
        motionSensor:          (caps.motionSensor == true || caps.motion == true),
        displayBrightness:     (caps.displayBrightness == true || caps.brightness == true),
        musicPlayer:           (caps.musicPlayer == true),
        audioVolume:           (caps.audioVolume == true),
        speechSynthesis:       (caps.speechSynthesis == true),
        audioNotification:     (caps.audioNotification == true),
        notification:          (caps.notification == true),
        display:               (caps.display == true || caps.displayPower == true),
        adaptiveBrightness:    (caps.adaptiveBrightness == true)
    ]

    state.lastCapabilityTimestamp = now
    updateCapabilityOverrideAudit(caps)

    if (payload.state instanceof Map) {
        parseFeatureState(payload.state as Map)
    }

    if (errs && errs.size() > 0) {
        logWarn "Server reported feature query errors: ${errs}"
    }
}

void parseDeviceFeatureState(Map resp) {
    if (!resp) return
    Map payload = (resp.result instanceof Map) ? resp.result : resp

    if (!(payload.state instanceof Map)) {
        logWarn "parseDeviceFeatureState() received invalid or missing state payload. Preserving current sensor/display values."
        return
    }

    logTrace "--> parseDeviceFeatureState() Applying live state without capability metadata"
    parseFeatureState(payload.state as Map)

    Map errs = (payload.errors instanceof Map) ? payload.errors : [:]
    if (errs && errs.size() > 0) {
        logWarn "Server reported live feature-state query errors: ${errs}"
    }
}

private void parseFeatureState(Map st) {
    if (!st) return

    if (st.temperature != null && st.temperature.toString().isNumber()) {
        BigDecimal rawTemp = st.temperature.toBigDecimal()
        String rawScale = st.temperatureScale?.toString()?.toUpperCase() ?: "CELSIUS"
        
        // 1. Determine Target Scale Preference
        String prefScale = settings.tempScale ?: "LOC"
        String targetScale = (prefScale == "LOC") ? (location?.temperatureScale ?: "F") : prefScale

        // 2. Perform Scale Conversion
        BigDecimal scaleTemp = rawTemp
        if (rawScale in ["CELSIUS", "C"] && targetScale == "F") {
            scaleTemp = (rawTemp * 1.8 + 32)
        } else if (rawScale in ["FAHRENHEIT", "F"] && targetScale == "C") {
            scaleTemp = ((rawTemp - 32) / 1.8)
        }

        // 3. Apply Temperature Calibration Offset
        BigDecimal offset = getSettingBigDecimal("tempOffset", 0.0G)
        BigDecimal adjustedTemp = scaleTemp + offset

        // 4. Apply Decimal Precision Selection
        int precision = getSettingInteger("tempPrecision", 1)
        BigDecimal finalTemp = adjustedTemp.setScale(precision, RoundingMode.HALF_UP)

        // 5. Format Unit and Display Text
        String unitStr = "°${targetScale}"
        
        updateAttribute("temperature", finalTemp, unitStr)
        updateAttribute("temperatureText", "${finalTemp} ${unitStr}")
    }

    if (st.motion != null) {
        String rawMot = st.motion.toString().trim().toUpperCase()
        String cleanMotion = (rawMot in ["DETECTED", "ACTIVE", "TRUE", "MOTION"]) ? "active" : "inactive"
        updateAttribute("motion", cleanMotion)
    }

    if (st.displayBrightness != null && st.displayBrightness.toString().isNumber()) {
        int brightVal = Math.max(0, Math.min(100, st.displayBrightness.toInteger()))
        updateAttribute("displayBrightness", brightVal, "%")
        if (hasServerCapability("displayBrightness")) {
            updateAttribute("level", brightVal, "%")
        }
    }

    if (st.displayPower != null) {
        Boolean pwr = st.displayPower.toBoolean()
        String switchState = pwr ? "on" : "off"
        updateAttribute("displayPower", switchState)
    }

    if (st.adaptiveBrightness != null || st.adaptiveDisplay != null) {
        def adaptVal = st.adaptiveBrightness != null ? st.adaptiveBrightness : st.adaptiveDisplay
        Boolean adapt = (adaptVal == true || adaptVal.toString().toLowerCase() in ["on", "enabled", "true"])
        updateAttribute("adaptiveBrightness", adapt ? "on" : "off")
    }
}

void parseDeviceData(Map devData) {
    if (!devData) return
    logTrace "--> parseDeviceData() Processing payload for ${device.displayName}"

    String sNum = devData.serialNumber?.toString() ?: device.deviceNetworkId
    if (sNum) updateAttribute("serialNumber", sNum)

    String devType = (devData.modelNumber ?: devData.deviceType ?: "").toString()
    Map matchedTypeInfo = devType ? deviceModelTable.find { it.deviceType == devType } : null

    String famVal = devData.family ?: devData.deviceFamily ?: matchedTypeInfo?.family ?: "ECHO"
    String normalizedFamily = famVal.toString().toUpperCase()
    updateAttribute("family", normalizedFamily)

    if (state.capabilitiesMap) {
        updateCapabilityOverrideAudit(state.capabilitiesMap)
    }

    String modelVal = matchedTypeInfo?.modelName ?: devData.model ?: devData.deviceStyle ?: "Echo"
    updateAttribute("model", modelVal.toString())

    String genVal = matchedTypeInfo?.generation != null ? matchedTypeInfo.generation.toString() : (devData.generation?.toString() ?: "Unknown")
    updateAttribute("generation", genVal.toString())

    updateAttribute("modelNumber", devType ?: "Unknown")

    if (devData.softwareVer || devData.softwareVersion || devData.firmwareVer) {
        updateAttribute("softwareVer", (devData.softwareVer ?: devData.softwareVersion ?: devData.firmwareVer).toString())
    }

    String accountDevName = devData.accountName ?: devData.deviceName ?: devData.label
    if (accountDevName) {
        updateAttribute("amazonDeviceName", accountDevName.toString())
    }

    if (devData.onlineStatus != null || devData.online != null) {
        Boolean isOnline = (devData.onlineStatus == "online" || devData.online == true)
        String onlineStr = isOnline ? "online" : "offline"
        updateAttribute("onlineStatus", onlineStr)
    }

    if (devData.doNotDisturb != null || devData.dnd != null) {
        Boolean isDnd = (devData.doNotDisturb == true || devData.doNotDisturb == "enabled" || devData.dnd == true)
        updateAttribute("doNotDisturb", isDnd ? "enabled" : "disabled")
    }

    if (devData.alexaWakeWord || devData.wakeWord) {
        updateAttribute("alexaWakeWord", (devData.alexaWakeWord ?: devData.wakeWord).toString().toUpperCase())
    }

    // AUTHORITATIVE VOLUME STATE SYNC
    if (devData.currentVolume != null || devData.volume != null) {
        int vol = (devData.currentVolume != null ? devData.currentVolume : devData.volume).toInteger()
        updateAttribute("volume", vol, "%")
        if (!hasServerCapability("displayBrightness")) {
            updateAttribute("level", vol, "%")
        }
    }

    // ADAPTIVE BRIGHTNESS DISPLAY STATE SYNC
    if (devData.adaptiveBrightness != null || devData.adaptiveDisplay != null) {
        def adaptVal = devData.adaptiveBrightness != null ? devData.adaptiveBrightness : devData.adaptiveDisplay
        Boolean isAdapt = (adaptVal == true || adaptVal.toString().toLowerCase() in ["on", "enabled", "true"])
        updateAttribute("adaptiveBrightness", isAdapt ? "on" : "off")
    }

    // TRANSIENT SERVER TRANSACTION PROTOCOL & EXPLICIT DEBUG LOGGING
    if (devData.volumeCommandId != null) {
        String cmdId = devData.volumeCommandId.toString()
        String cmdState = devData.volumeCommandState?.toString()?.toLowerCase() ?: "unknown"
        String cmdError = devData.volumeCommandError?.toString() ?: ""
        String lastKnownId = state.lastVolumeCommandId?.toString() ?: ""

        if (cmdState == "failed") {
            if (cmdId != lastKnownId) {
                logWarn "Volume transaction [${cmdId}] reported failure from server: ${cmdError}"
                state.lastVolumeCommandId = cmdId
            }
        } else if (cmdState == "success") {
            if (cmdId != lastKnownId) {
                state.lastVolumeCommandId = cmdId
                String successTarget = devData.volumeCommandTarget?.toString() ?: "N/A"
                logDebug "Volume transaction [${cmdId}] verified SUCCESS by server -> Target: ${successTarget}%"
            }
        } else if (cmdState == "pending") {
            state.lastVolumeCommandId = cmdId
        }
    }

    if (devData.muted != null) {
        Boolean isMuted = devData.muted.toBoolean()
        updateAttribute("mute", isMuted ? "muted" : "unmuted")
    }

    if (devData.state != null || devData.playing != null) {
        Boolean isPlaying = (devData.playing == true || devData.state?.toString()?.toUpperCase() == "PLAYING")
        String transport = isPlaying ? "playing" : (devData.state?.toString()?.toLowerCase() ?: "stopped")
        if (devData.state?.toString()?.toUpperCase() in ["PAUSED", "IDLE"]) transport = "stopped"
        updateAttribute("status", transport)
    }

    String title  = devData.title?.toString() ?: ""
    String artist = devData.artist?.toString() ?: ""
    String album  = devData.album?.toString() ?: ""

    if (title || artist) {
        String desc = (artist && title) ? "${artist} - ${title}" : (title ?: artist)
        updateAttribute("trackDescription", desc)
        Map trackMap = [title: title, artist: artist, album: album]
        updateAttribute("trackData", groovy.json.JsonOutput.toJson(trackMap))
    } else if (devData.playing == false || devData.state == "PAUSED" || devData.state == "IDLE" || devData.state == "STOPPED") {
        updateAttribute("status", "stopped")
        updateAttribute("trackDescription", "Stopped")
    }

    if (devData.lastVoiceActivity || devData.phraseSpoken) {
        updateAttribute("lastVoiceActivity", (devData.lastVoiceActivity ?: devData.phraseSpoken).toString())
    }

    String rawFilename = matchedTypeInfo?.imageFilename ?: devData.icon ?: devData.deviceIcon
    if (rawFilename) {
        String cleanBaseFilename = rawFilename.replaceAll(/\.(png|jpg|svg)$/, "")
        String iconFileNameVal = "${cleanBaseFilename}.png"
        updateAttribute("iconFileName", iconFileNameVal)

        String basePath = parent ? parent.getIconBasePath() : "http://192.168.1.12/myicons/echos_speak/"
        String fullIconUrl = rawFilename.startsWith("http") ? rawFilename : "${basePath}${iconFileNameVal}"
        updateAttribute("iconImage", "<img src='${fullIconUrl}' style='max-height:100px; max-width:100px;'/>")
    } else {
        if (device.currentValue("iconFileName") == null) updateAttribute("iconFileName", "None")
        if (device.currentValue("iconImage") == null) updateAttribute("iconImage", "None")
    }

    if (devData.trackImage != null) {
        updateAttribute("trackImage", devData.trackImage.toString())
    }

    if (devData.trackImageHtml != null) {
        updateAttribute("trackImageHtml", devData.trackImageHtml.toString())
    } else if (devData.trackImage || devData.albumArtUrl) {
        String imgUrl = (devData.trackImage ?: devData.albumArtUrl).toString()
        updateAttribute("trackImageHtml", "<img src='${imgUrl}' style='max-height:100px; max-width:100px;'/>")
    }

    recordActivity()
    logTrace "<-- parseDeviceData() Completed"
}

void disableDebugLogging() {
    if (getSettingBool("logDebugEnable", false)) {
        logWarn "30 minutes have elapsed. Automatically disabling debug logging."
        device.updateSetting("logDebugEnable", [type: "bool", value: false])
    }
}

void resetDriver() {
    logInfo "GUI Action: [resetDriver] triggered -> Starting full driver reset..."
    logTrace "--> resetDriver() Initiated"
    clearAllSchedules()
    clearAllAttributes()
    clearAllDriverStates()
    initializeDriverLifecycle(false)
    logInfo "Driver reset process completed and re-initialized."
    logTrace "<-- resetDriver() Completed"
}

void clearAllDriverStates() {
    logInfo "GUI Action: [clearAllDriverStates] triggered -> Clearing driver state variables..."
    logTrace "--> clearAllDriverStates() Initiated"
    state.clear()
    logInfo "All driver state variables have been cleared."
    logTrace "<-- clearAllDriverStates() Completed"
}

void clearAllAttributes() {
    logInfo "GUI Action: [clearAllAttributes] triggered -> Clearing current attribute states..."
    logTrace "--> clearAllAttributes() Initiated"
    device.properties.supportedAttributes.each { device.deleteCurrentState("$it") }
    logInfo "All attributes have been cleared."
    logTrace "<-- clearAllAttributes() Completed"
}

void clearAllSchedules() {
    logInfo "GUI Action: [clearAllSchedules] triggered -> Unscheduling all background jobs..."
    logTrace "--> clearAllSchedules() Initiated"
    unschedule()
    logInfo "All scheduled jobs have been successfully cleared."
    logTrace "<-- clearAllSchedules() Completed"
}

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

private void logMessage(String level, String msg) {
    String lowerLevel = level?.toLowerCase() ?: "info"
    String settingKey = "log${lowerLevel.capitalize()}Enable"
    Boolean defaultEnabled = (lowerLevel in ["info", "warn", "error"])

    if (getSettingBool(settingKey, defaultEnabled)) {
        String eventPrefix = (lowerLevel in ["info", "warn"]) ? "${device.displayName ?: device.name ?: 'Echo Device'}: " : ""
        log."${lowerLevel}" "${eventPrefix}${msg}"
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