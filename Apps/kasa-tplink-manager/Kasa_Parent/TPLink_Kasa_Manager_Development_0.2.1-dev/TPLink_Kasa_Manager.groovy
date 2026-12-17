/**
 * TPLink Kasa Manager
 * Platform: Hubitat Elevation
 * Category: Convenience / Local Device Management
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
 * Discover and manage supported TP-Link Kasa devices on the local LAN.
 * Uses legacy XOR/UDP and KLAP communications only. Creates child devices
 * owned by this application. It does not migrate, adopt, replace, or delete
 * devices created by another integration or application.
 *
 * Instructions:
 * 1. Set the LAN subnet and inclusive Low/High host-address boundaries.
 * 2. Enter the Kasa account credentials used by KLAP devices.
 * 3. Open Discovery & Inventory and run a scan.
 * 4. Select supported discovered devices for addition.
 *
 * Changelog:
 * v0.2.1-dev  2026-12-03  Restored missing XOR and secure/KLAP discovery command builders;
 *             no discovery workflow or UI changes.
 * v0.2.0-dev  2026-12-03  jshimota  Rebuilt app UI on the app_master_template;
 *             bounded discovery with Low/High host octets; removed legacy
 *             generic setup/help and credential-character validation UI; local-only
 *             legacy XOR/UDP and KLAP discovery; non-destructive ownership.
 * v0.1.2-dev  2026-12-03  Preliminary packaging experiment; superseded.
 **/

import groovy.json.JsonOutput
import groovy.json.JsonSlurper
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

static String version() { return '0.2.1-dev' }
def timeStamp() { return '2026/12/03' }
String nameSpace() { return 'jshimota' }

definition(
    name: 'TPLink Kasa Manager',
    namespace: nameSpace(),
    author: 'James Shimota',
    description: 'Local LAN discovery and management for supported TP-Link Kasa switches and dimmers.',
    category: 'Convenience',
    iconUrl: '',
    iconX2Url: '',
    iconX3Url: '',
    singleInstance: true
)

preferences {
    page(name: 'mainPage')
    page(name: 'discoveryPage')
    page(name: 'deviceManagementPage')
}

// -----------------------------------------------------------------------------
// Main application UI — based on app_master_template_v1.2.2
// -----------------------------------------------------------------------------
def mainPage() {
    return dynamicPage(name: 'mainPage', title: '', install: true, uninstall: true) {
        section() {
            paragraph "<div style='background-color:#1A252F;color:#FFFFFF;padding:12px;border-radius:6px;text-align:center;margin-bottom:10px;'>" +
                "<h2 style='color:#FFFFFF;margin:0;font-size:20px;font-weight:600;'>TPLink Kasa Manager</h2>" +
                "<span style='font-size:12px;opacity:0.85;'>Version ${version()} (${timeStamp()})</span></div>"
        }
        section('<b>Configuration</b>') {
            input name: 'lanSegment', type: 'string', title: 'LAN Subnet', defaultValue: getDefaultSubnet(), required: true
            input name: 'lowIP', type: 'number', title: 'Low IP', defaultValue: 20, required: true
            input name: 'highIP', type: 'number', title: 'High IP', defaultValue: 69, required: true
            input name: 'ports', type: 'string', title: 'Legacy Kasa UDP Port',
                defaultValue: '9999', required: true
            paragraph "<div style='padding:8px;background:#F3F5F7;border-radius:4px;'>Scan scope: <b>${scanRangeLabel()}</b></div>"
        }
        section('<b>Kasa Device Credentials (KLAP)</b>') {
            input name: 'userName', type: 'text', title: 'Kasa Account Email', required: false
            input name: 'userPassword', type: 'password', title: 'Kasa Account Password', required: false
        }
        section('<b>Discovery & Inventory</b>') {
            href 'discoveryPage', title: '<b>Scan and Review Devices</b>'
        }
        section('<b>Device Management</b>') {
            href 'deviceManagementPage', title: '<b>Manage Kasa Manager Devices</b>'
        }
        section('<b>App Preferences & Logging Options</b>', hideable: true, hidden: true) {
            input name: 'showVersionInLabel', type: 'bool', title: 'Show Version in App Label?', defaultValue: true
            paragraph "<hr style='border:0;border-top:1px solid #E0E0E0;margin:8px 0;'/>"
            input name: 'logInfoEnable', type: 'bool', title: 'Logging - Enable Info Logging', defaultValue: true, required: true
            input name: 'logErrorEnable', type: 'bool', title: 'Logging - Enable Error Logging', defaultValue: true, required: true
            input name: 'logWarnEnable', type: 'bool', title: 'Logging - Enable Warning Logging', defaultValue: true, required: true
            input name: 'logDebugEnable', type: 'bool', title: 'Logging - Enable Debug Logging', defaultValue: false, required: true
            input name: 'logTraceEnable', type: 'bool', title: 'Logging - Enable Detailed Trace Logging', defaultValue: false, required: true
        }
    }
}

private String getDefaultSubnet() {
    try {
        String[] octets = location.hubs[0].localIP.split('\\.')
        return octets[0..2].join('.')
    } catch (ignored) { return '192.168.1' }
}

private String scanRangeLabel() {
    String subnet = (settings.lanSegment ?: getDefaultSubnet()).trim()
    Integer low = 20
    Integer high = 69
    try { if (settings.lowIP != null && settings.lowIP.toString().trim()) low = settings.lowIP.toString().toInteger() } catch (ignored) { }
    try { if (settings.highIP != null && settings.highIP.toString().trim()) high = settings.highIP.toString().toInteger() } catch (ignored) { }
    return "${subnet}.${low} - ${subnet}.${high} (inclusive)"
}

private Boolean validateScanRange() {
    String subnet = (settings.lanSegment ?: '').trim()
    Integer low
    Integer high
    try {
        low = settings.lowIP == null ? 20 : settings.lowIP.toString().toInteger()
        high = settings.highIP == null ? 69 : settings.highIP.toString().toInteger()
    } catch (ignored) { return false }
    if (!(subnet ==~ /\d{1,3}\.\d{1,3}\.\d{1,3}/)) return false
    if (subnet.split('\\.').any { it.toInteger() < 0 || it.toInteger() > 255 }) return false
    return low >= 1 && high <= 254 && low <= high
}

// -----------------------------------------------------------------------------
// Template lifecycle, label, settings snapshot, and centralized logging
// -----------------------------------------------------------------------------
private void checkAndLogVersionDemarcation() {
    String currentVer = version()
    if (state.appVersion != currentVer) {
        logTrace "=================== APP VERSION UPDATE: v${currentVer} (${timeStamp()}) ==================="
        state.appVersion = currentVer
    }
}

private void updateAppLabel() {
    Boolean showVersion = getSettingBool('showVersionInLabel', true)
    String target = 'TPLink Kasa Manager'
    if (showVersion) target += " v${version()}"
    if (app.label != target) app.updateLabel(target)
}

private String captureSettingsSnapshot() {
    Map snapshot = [:]
    settings.keySet().collect { it.toString() }.findAll { !(it == 'label' || it.startsWith('btn')) }.sort().each {
        snapshot[it] = settings[it]?.toString()
    }
    String jsonString = groovy.json.JsonOutput.toJson(snapshot)
    return java.security.MessageDigest.getInstance('MD5').digest(jsonString.bytes).encodeHex().toString()
}

void installed() {
    checkAndLogVersionDemarcation()
    logInfo "Installing TPLink Kasa Manager v${version()} (${timeStamp()})"
    if (!settings.lanSegment) app.updateSetting('lanSegment', [type: 'string', value: getDefaultSubnet()])
    if (settings.lowIP == null) app.updateSetting('lowIP', [type: 'number', value: 20])
    if (settings.highIP == null) app.updateSetting('highIP', [type: 'number', value: 69])
    if (!settings.ports) app.updateSetting('ports', [type: 'string', value: '9999'])
    state.lastSettingsSnapshot = captureSettingsSnapshot()
    initialize(true)
}

void updated() {
    checkAndLogVersionDemarcation()
    logInfo 'Updating application configuration'
    String snapshot = captureSettingsSnapshot()
    Boolean changed = (state.lastSettingsSnapshot == null || state.lastSettingsSnapshot != snapshot)
    Boolean versionChanged = (state.appVersion != version())
    if (changed || versionChanged) {
        unsubscribe()
        unschedule()
        state.lastSettingsSnapshot = snapshot
        initialize(false)
    }
    updateAppLabel()
}

void uninstalled() {
    logInfo 'TPLink Kasa Manager uninstalled; manager-owned child devices are retained.'
    unsubscribe()
    unschedule()
}

private void initialize(Boolean isInstall = false) {
    checkAndLogVersionDemarcation()
    updateAppLabel()
    atomicState.iotDevices = atomicState.iotDevices ?: [:]
    atomicState.smartDevices = atomicState.smartDevices ?: [:]
    atomicState.findingSecure = false
    atomicState.findingXor = false
    atomicState.deviceWait = false
    if (settings.userName && settings.userPassword) createSecureCreds()
    if (isInstall) {
        app.updateSetting('logDebugEnable', [type: 'bool', value: true])
        logInfo 'Debug logging enabled for 30 minutes after installation.'
        runIn(1800, 'disableDebugLogging')
    } else if (getSettingBool('logDebugEnable', false)) {
        runIn(1800, 'disableDebugLogging', [overwrite: false])
    } else {
        unschedule('disableDebugLogging')
    }
}

void disableDebugLogging() {
    if (getSettingBool('logDebugEnable', false)) {
        logWarn 'Debug logging automatically disabled after 30 minutes.'
        app.updateSetting('logDebugEnable', [type: 'bool', value: false])
    }
}

private void logMessage(String level, String msg) {
    String key = "log${level.capitalize()}Enable"
    Boolean defaultEnabled = level in ['info', 'error', 'warn']
    if (getSettingBool(key, defaultEnabled)) log."${level}" "TPLink Kasa Manager: ${msg}"
}
private void logInfo(String msg) { logMessage('info', msg) }
private void logError(String msg) { logMessage('error', msg) }
private void logWarn(String msg) { logMessage('warn', msg) }
private void logDebug(String msg) { logMessage('debug', msg) }
private void logTrace(String msg) { logMessage('trace', msg) }
private Boolean getSettingBool(String key, Boolean fallback = false) {
    def value = settings[key]
    if (value == null) return fallback
    if (value instanceof Boolean) return value
    return value.toString().toBoolean()
}

// KLAP credential hash. No credential-character filtering is applied.
void createSecureCreds() {
    String encUsername = mdEncode('SHA-1', userName.bytes).encodeHex().encodeAsBase64().toString()
    app.updateSetting('encUsername', [type: 'string', value: encUsername])
    String encPassword = userPassword.trim().bytes.encodeBase64().toString()
    app.updateSetting('encPassword', [type: 'string', value: encPassword])
    app.updateSetting('localHash', [type: 'string', value: genKlapLocalHash(userName, userPassword)])
    app.updateSetting('altLocalHash', [type: 'string', value: genKlapLocalHash('test@tp-link.net', 'test')])
}
String genKlapLocalHash(name, password) {
    byte[] userHashByte = mdEncode('SHA-1', encodeUtf8(name).getBytes())
    byte[] passwordHashByte = mdEncode('SHA-1', encodeUtf8(password.trim()).getBytes())
    return mdEncode('SHA-256', [userHashByte, passwordHashByte].flatten()).encodeBase64().toString()
}

// -----------------------------------------------------------------------------
// Discovery results and child-device management
// -----------------------------------------------------------------------------
def discoveryPage() {
    if (!validateScanRange()) {
        return dynamicPage(name: 'discoveryPage', title: 'Discovery & Inventory', nextPage: 'mainPage', install: false) {
            section('<b>Invalid Scan Range</b>') { paragraph 'Check the subnet and ensure Low IP is 1–254, High IP is 1–254, and Low IP is not greater than High IP.' }
        }
    }
    atomicState.iotDevices = [:]
    atomicState.smartDevices = [:]
    state.segArray = [settings.lanSegment.toString().trim()]
    state.portArray = (settings.ports ?: '9999').toString().split(',').collect { it.trim() }.findAll { it }
    Map scanResult = pollForDevices('find', 10)
    Map allFound = [:]
    allFound.putAll(atomicState.iotDevices ?: [:])
    allFound.putAll(atomicState.smartDevices ?: [:])
    Map supportedFound = [:]
    Map available = [:]
    allFound.each { dni, data ->
        if (isSupportedForManager(data)) {
            String display = "${data.alias ?: data.model ?: 'Kasa device'} | ${data.model ?: data.type} | ${data.protocol} | ${data.baseUrl ?: ''}"
            supportedFound[dni] = "${display} | ${getChildDevice(childDniFor(dni)) ? 'Managed here' : 'Not yet added'}"
            if (!getChildDevice(childDniFor(dni))) available[dni] = display
        }
    }
    app.removeSetting('selectedAddDevices')
    return dynamicPage(name: 'discoveryPage', title: 'Discovery & Inventory', nextPage: 'mainPage', install: false) {
        section('<b>Scan Scope</b>') {
            paragraph "${scanRangeLabel()}"
            paragraph "Scan complete. ${supportedFound.size()} supported devices discovered; ${available.size()} available to add."
        }
        section('<b>Discovered Devices</b>') {
            supportedFound.sort { it.value }.each { dni, label -> paragraph label }
            if (available) {
                input name: 'selectedAddDevices', type: 'enum', title: 'Select devices to add',
                    options: available.sort { it.value }, multiple: true, required: false
                input name: 'btnAddSelected', type: 'button', title: 'Add Selected Devices'
            } else {
                paragraph 'No uninstalled supported devices are available to add.'
            }
            href 'discoveryPage', title: '<b>Scan Again</b>'
        }
    }
}

def deviceManagementPage() {
    Map children = [:]
    getChildDevices().each { child -> children[child.deviceNetworkId] = "${child.displayName} | ${child.deviceNetworkId}" }
    return dynamicPage(name: 'deviceManagementPage', title: 'Device Management', nextPage: 'mainPage', install: false) {
        section('<b>TPLink Kasa Manager Child Devices</b>') {
            paragraph "${children.size()} child device(s) currently owned by this app."
            if (children) {
                input name: 'selectedRemoveDevices', type: 'enum', title: 'Select manager-owned child devices to remove',
                    options: children.sort { it.value }, multiple: true, required: false
                input name: 'btnRemoveSelected', type: 'button', title: 'Remove Selected Manager Devices'
            } else { paragraph 'No child devices are currently managed by this app.' }
        }
    }
}

void appButtonHandler(String buttonName) {
    if (buttonName == 'btnAddSelected') addDevices()
    if (buttonName == 'btnRemoveSelected') removeDevices()
}

def addDevices() {
    List selected = settings.selectedAddDevices instanceof List ? settings.selectedAddDevices : (settings.selectedAddDevices ? [settings.selectedAddDevices] : [])
    Map devicesData = [:]
    devicesData.putAll(atomicState.iotDevices ?: [:])
    devicesData.putAll(atomicState.smartDevices ?: [:])
    selected.each { dni ->
        if (!getChildDevice(childDniFor(dni))) {
            Map deviceData = devicesData[dni]
            if (deviceData && isSupportedForManager(deviceData)) addDevice(deviceData, dni)
        }
    }
    app.removeSetting('selectedAddDevices')
}

private String childDniFor(String sourceDni) { return "TPKASA-${sourceDni}" }

private Boolean isSupportedForManager(Map data) {
    String protocol = (data.protocol ?: '').toString().toLowerCase()
    String model = (data.model ?: '').toString().toUpperCase()
    if (protocol == 'xor') return model.contains('KS200')
    if (protocol == 'klap') return model.contains('HS220') || model.contains('KS220') || model.contains('SMART.KASASWITCH')
    return false
}

// Public parent APIs consumed by the supplied KLAP child driver.
Map getDeviceData(String dni) {
    String sourceDni = dni?.toString()?.replaceFirst(/^TPKASA-/, '')
    Map found = (atomicState.iotDevices ?: [:])[sourceDni] ?: (atomicState.smartDevices ?: [:])[sourceDni]
    if (!found) return null
    Map result = new LinkedHashMap(found)
    if ((result.protocol ?: '').toString().equalsIgnoreCase('klap')) {
        result.protocol = 'KLAP'
        result.devIp = result.baseUrl?.toString()?.replaceFirst(/^https?:\/\//, '')?.split(':')?.first()?.replace('/app', '')
    } else if ((result.protocol ?: '').toString().equalsIgnoreCase('xor')) {
        String endpoint = result.baseUrl?.toString() ?: ''
        result.deviceIP = endpoint.contains(':') ? endpoint.substring(0, endpoint.lastIndexOf(':')) : endpoint
        result.devicePort = endpoint.contains(':') ? endpoint.substring(endpoint.lastIndexOf(':') + 1) : '9999'
    }
    return result
}

Map updateConfigurations() {
    // Compatibility endpoint for the inherited legacy driver's Configure command.
    // This manager has no cloud configuration and uses the discovered LAN endpoint.
    return [status: 'local-only configuration; no cloud settings required', managedChildren: getChildDevices().size()]
}

Map tpLinkCheckForDevices(Integer timeout = 5) {
    state.segArray = [(settings.lanSegment ?: getDefaultSubnet()).toString().trim()]
    state.portArray = (settings.ports ?: '9999').toString().split(',').collect { it.trim() }.findAll { it }
    if (!validateScanRange()) return [status: 'invalidScanRange']
    pollForDevices('find', timeout)
    return [status: 'scanComplete', legacyDevices: (atomicState.iotDevices ?: [:]).size(), klapDevices: (atomicState.smartDevices ?: [:]).size(), range: scanRangeLabel()]
}

void addDevice(Map device, String dni) {
    String protocol = (device.protocol ?: '').toString().toLowerCase()
    String model = (device.model ?: '').toString().toUpperCase()
    String driverName = null
    if (protocol == 'xor' && model.contains('KS200')) driverName = 'Kasa KS200'
    else if (protocol == 'klap' && (model.contains('HS220') || model.contains('KS220') || model.contains('SMART.KASASWITCH'))) driverName = 'Kasa HS220-KS220'
    if (!driverName) { logWarn "Unsupported device not added: ${dni}, model=${model}, protocol=${protocol}"; return }
    String label = (device.alias ?: model ?: dni).replaceAll('[^\\p{ASCII}]', '')
    Map childData = new LinkedHashMap(device)
    if (protocol == 'klap') {
        childData.protocol = 'KLAP'
        childData.devIp = childData.baseUrl?.toString()?.replaceFirst(/^https?:\/\//, '')?.split(':')?.first()?.replace('/app', '')
    } else if (protocol == 'xor') {
        String endpoint = childData.baseUrl?.toString() ?: ''
        childData.deviceIP = endpoint.contains(':') ? endpoint.substring(0, endpoint.lastIndexOf(':')) : endpoint
        childData.devicePort = endpoint.contains(':') ? endpoint.substring(endpoint.lastIndexOf(':') + 1) : '9999'
    }
    ['alias', 'driver'].each { childData.remove(it) }
    try {
        String childDni = childDniFor(dni)
        addChildDevice(nameSpace(), driverName, childDni, [label: label, name: model ?: driverName, data: childData])
        logInfo "Added ${label} (${dni}) using ${driverName}"
    } catch (err) { logError "Failed adding ${dni}: ${err}" }
}

void removeDevices() {
    List selected = settings.selectedRemoveDevices instanceof List ? settings.selectedRemoveDevices : (settings.selectedRemoveDevices ? [settings.selectedRemoveDevices] : [])
    selected.each { dni ->
        if (getChildDevice(dni)) {
            deleteChildDevice(dni)
            logWarn "Removed manager-owned child device ${dni}"
        }
    }
    app.removeSetting('selectedRemoveDevices')
}

Map pollForDevices(type, timeout = 5) {
	//	type = find (add devices), poll (quick poll for limited data).
	Map logData = [method: "pollForDevices", type: type, timeout: "${timeout}", xorPortArray: state.portArray]
	def xorAction = "getXorLanData"
	def secureAction = "getSecureLanData"
	if (type == "poll") {
		xorAction = "quickFindXorData"
		secureAction = "quickFindSecureData"
	}
	//	XOR/UDP devices 
	state.portArray.each { port ->
		atomicState.findingXor = true
		findDevices(xorAction, xorDiscCmd(), port, timeout)
		if (type == "poll") {
			def await = waitForXorFind(20)
		} else {
			def await = waitForXorFind(45)
		}			
	}
    // KLAP devices
	if (userName && userPassword) {
        atomicState.findingSecure = true
        findDevices(secureAction, secureDiscCmd(), 20002, timeout)
		if (type == "poll") {
			def await = waitForSecureFind(20)
		} else {
			def await = waitForSecureFind(60)
		}
		pauseExecution(2000)
        atomicState.findingSecure = true
        findDevices(secureAction, secureDiscCmd(), 20004, timeout)
		if (type == "poll") {
			def await = waitForSecureFind(20)
		} else {
			def await = waitForSecureFind(60)
		}
		pauseExecution(2000)
	}
	logDebug(logData)
	return logData
}

def waitForXorFind(secs) {
	//	Optimizes timing between the IOT/Smart find as well as reduces state concurrence issues.
	Map logData = [method: "waitForIotFind"]
	int i = 0
	for(i = 0; i < secs; i += 1) {
		if (atomicState.findingXor == false) {
			logData << [seconds: i]
			if(i == secs - 1) {
				logData << [ERROR: "Find took excessive time."]
				log.warn logData
			}
			i = secs
		} else {
			pauseExecution(1000)
		}
	}
	logDebug(logData)
	return
}

def waitForSecureFind(secs) {
	//	Optimizes timing between the IOT/Smart find as well as reduces state concurrence issues.
	Map logData = [method: "waitForSecureFind"]
	int i = 0
	for(i = 0; i < secs; i += 1) {
		if (atomicState.findingSecure == false) {
			logData << [seconds: i]
			if(i == secs - 1) {
				logData << [ERROR: "Find took excessive time."]
				log.warn logData
			}
			i = secs
		} else {
			pauseExecution(1000)
		}
	}
	logDebug(logData)
	return
}

void findDevices(action, cmdData, port, timeout) {
	Map logData = [method: "findDevices", action: action, port: port, timeout: timeout]
	state.segArray.each {
		def pollSegment = it.trim()
		List deviceIPs = []
        Integer low = settings.lowIP == null ? 20 : settings.lowIP.toString().toInteger()
        Integer high = settings.highIP == null ? 69 : settings.highIP.toString().toInteger()
        for (int i = low; i <= high; i++) {
            deviceIPs.add("${pollSegment}.${i}")
        }
		logInfo("findDevices: executing findDevice poll to port ${port} (takes up to 40 seconds).")
		//	Pre-poll to exercise interface, waking deep-sleeping devices.
		sendUdp(cmdData, "nullParse", "${deviceIPs.join(',')}:${port}", 3)
		pauseExecution(4000)
		//	Required since Hubitat does not currently return parseWarning message.
		runIn(timeout + 6, udpTimeout, [data: action])
		sendUdp(cmdData, action, "${deviceIPs.join(',')}:${port}", timeout)
	}
	logDebug(logData)
}
 
void addDeviceData(dni, devData) {
    Map updatedData = new LinkedHashMap(devData ?: [:])
    updatedData.version = version()
    String protocol = (updatedData.protocol ?: '').toString().toLowerCase()
    if (protocol == 'xor') {
        Map inventory = new LinkedHashMap(atomicState.iotDevices ?: [:])
        inventory[dni.toString()] = updatedData
        atomicState.iotDevices = inventory
    } else {
        Map inventory = new LinkedHashMap(atomicState.smartDevices ?: [:])
        inventory[dni.toString()] = updatedData
        atomicState.smartDevices = inventory
    }
    def childDev = getChildDevice(childDniFor(dni.toString()))
    if (childDev && protocol == 'klap') {
        try { childDev.updateDeviceData() } catch (err) { logWarn("Child data refresh deferred for ${dni}: ${err}") }
    }
    atomicState.deviceWait = false
    logInfo("Discovery data stored for ${updatedData.alias ?: updatedData.model ?: dni} (${dni}) using ${protocol}")
}

def nullParse(resp) { }

def waitForDevData(secs) {
	//	Assures one device processed at a time during async methods.
	int i = 0
	def intervals = 2 * secs
	for(i = 0; i < intervals; i += 1) {
		if (atomicState.deviceWait == false) {
				i = intervals
		} else {
			pauseExecution(500)
		}
	}
	return
}









// ~~~~~ start include (1068) tpLink.tpl_app_xor ~~~~~
library (  // library marker tpLink.tpl_app_xor, line 1
	name: "tpl_app_xor", // library marker tpLink.tpl_app_xor, line 2
	namespace: "tpLink", // library marker tpLink.tpl_app_xor, line 3
	author: "Dave Gutheinz", // library marker tpLink.tpl_app_xor, line 4
	description: "Legacy Kasa XOR/UDP discovery and device data", // library marker tpLink.tpl_app_xor, line 5
	category: "utilities", // library marker tpLink.tpl_app_xor, line 6
	documentationLink: "" // library marker tpLink.tpl_app_xor, line 7
) // library marker tpLink.tpl_app_xor, line 8

void getXorLanData(response) { // library marker tpLink.tpl_app_xor, line 10
	unschedule("udpTimeout") // library marker tpLink.tpl_app_xor, line 11
	Map logData = [method: "getXorLanData"] // library marker tpLink.tpl_app_xor, line 12
	if (response == "udpTimeout") { // library marker tpLink.tpl_app_xor, line 13
		logData << [response: "udpTimeout", warning: "No devices found"] // library marker tpLink.tpl_app_xor, line 14
	} else { // library marker tpLink.tpl_app_xor, line 15
		logData << [responses: response.size()] // library marker tpLink.tpl_app_xor, line 16
		if (response instanceof Map) { // library marker tpLink.tpl_app_xor, line 17
			atomicState.deviceWait = true // library marker tpLink.tpl_app_xor, line 18
			getXorDiscData(response) // library marker tpLink.tpl_app_xor, line 19
			waitForDevData(5) // library marker tpLink.tpl_app_xor, line 20
		} else { // library marker tpLink.tpl_app_xor, line 21
			response.each { // library marker tpLink.tpl_app_xor, line 22
				atomicState.deviceWait = true // library marker tpLink.tpl_app_xor, line 23
				getXorDiscData(it) // library marker tpLink.tpl_app_xor, line 24
				waitForDevData(5) // library marker tpLink.tpl_app_xor, line 25
			} // library marker tpLink.tpl_app_xor, line 26
		} // library marker tpLink.tpl_app_xor, line 27
	} // library marker tpLink.tpl_app_xor, line 28
	atomicState.findingXor = false // library marker tpLink.tpl_app_xor, line 29
	logInfo(logData) // library marker tpLink.tpl_app_xor, line 30
} // library marker tpLink.tpl_app_xor, line 31

void getXorDiscData(response) { // library marker tpLink.tpl_app_xor, line 33
	Map discData = parseUdp(response, "xor") // library marker tpLink.tpl_app_xor, line 34
	if (discData.status == "ok") { // library marker tpLink.tpl_app_xor, line 35
		String baseUrl = "${discData.ip}:${discData.port}" // library marker tpLink.tpl_app_xor, line 36
		getIotDeviceData(discData.cmdResp, baseUrl, "xor") // library marker tpLink.tpl_app_xor, line 37
	} else { // library marker tpLink.tpl_app_xor, line 38
		atomicState.deviceWait = false // library marker tpLink.tpl_app_xor, line 39
		Map logData = [ method  : "getXorDiscData", status  : "errorInParseUDP", // library marker tpLink.tpl_app_xor, line 40
					   discData: discData] // library marker tpLink.tpl_app_xor, line 41
        logDebug(logData) // library marker tpLink.tpl_app_xor, line 42
    } // library marker tpLink.tpl_app_xor, line 43
} // library marker tpLink.tpl_app_xor, line 44

void getIotDeviceData(cmdResp, baseUrl, protocol) { // library marker tpLink.tpl_app_xor, line 46
	Map sysInfo = cmdResp?.system?.get_sysinfo // library marker tpLink.tpl_app_xor, line 47
	if (!sysInfo) { // library marker tpLink.tpl_app_xor, line 48
		atomicState.deviceWait = false // library marker tpLink.tpl_app_xor, line 49
		logDebug("getIotDeviceData: [status: missingSysInfo]") // library marker tpLink.tpl_app_xor, line 50
		return // library marker tpLink.tpl_app_xor, line 51
	} // library marker tpLink.tpl_app_xor, line 52
	cmdResp = sysInfo	 // library marker tpLink.tpl_app_xor, line 53
	def dni // library marker tpLink.tpl_app_xor, line 54
	Map logData = [method: "getIotDeviceData", protocol: protocol] // library marker tpLink.tpl_app_xor, line 55
	if (cmdResp.mic_mac) { // library marker tpLink.tpl_app_xor, line 56
		dni = cmdResp.mic_mac // library marker tpLink.tpl_app_xor, line 57
	} else if (cmdResp.mac) { // library marker tpLink.tpl_app_xor, line 58
		dni = cmdResp.mac.replace(/:/, "") // library marker tpLink.tpl_app_xor, line 59
	} else { // library marker tpLink.tpl_app_xor, line 60
		logData << [alias: cmdResp.alias, cmdResp: cmdResp, // library marker tpLink.tpl_app_xor, line 61
					status: "Failed to add. DNI Not found in response"] // library marker tpLink.tpl_app_xor, line 62
		logDebug(logData) // library marker tpLink.tpl_app_xor, line 63
		atomicState.deviceWait = false // library marker tpLink.tpl_app_xor, line 64
		return // library marker tpLink.tpl_app_xor, line 65
	} // library marker tpLink.tpl_app_xor, line 66
	//	Design to preclude unnecessary processing and also device protocol // library marker tpLink.tpl_app_xor, line 67
	//	ping-pong. For IOT devices, if it has already been found on this  // library marker tpLink.tpl_app_xor, line 68
	//	application session, do not add. // library marker tpLink.tpl_app_xor, line 69
	if (atomicState.iotDevices?.containsKey(dni) && getChildDevice(childDniFor(dni))) { // manager-owned child
		logData << [alias: cmdResp.alias, status: "aready in state.iotDevices. Ignored."] // library marker tpLink.tpl_app_xor, line 71
		logInfo(logData) // library marker tpLink.tpl_app_xor, line 72
		atomicState.deviceWait = false // library marker tpLink.tpl_app_xor, line 73
		return // library marker tpLink.tpl_app_xor, line 74
	} // library marker tpLink.tpl_app_xor, line 75
	def kasaType = cmdResp.type // library marker tpLink.tpl_app_xor, line 76
	if (cmdResp.mic_type) { kasaType = cmdResp.mic_type } // library marker tpLink.tpl_app_xor, line 77
	Map device = [api: "iot", baseUrl: baseUrl, model: cmdResp.model, protocol: protocol, // library marker tpLink.tpl_app_xor, line 78
				 manufacturer: "kasa"] // library marker tpLink.tpl_app_xor, line 79
	switch(kasaType) { // library marker tpLink.tpl_app_xor, line 80
		case "IOT.SMARTPLUGSWITCH": // library marker tpLink.tpl_app_xor, line 81
			def type = "Plug Switch" // library marker tpLink.tpl_app_xor, line 82
			if (cmdResp.children) { // library marker tpLink.tpl_app_xor, line 83
				//	if any of the children are installed as legacy, children are added // library marker tpLink.tpl_app_xor, line 84
				//	to devices as devices (vice not installed except the parent) // library marker tpLink.tpl_app_xor, line 85
				def isInstalled = false // library marker tpLink.tpl_app_xor, line 86
				cmdResp.children.each { // library marker tpLink.tpl_app_xor, line 87
					def id = it.id[-2..-1] // library marker tpLink.tpl_app_xor, line 88
					def child = getChildDevice(childDniFor(dni + id)) // manager-owned child
					if (getChildDevice(childDniFor(dni + id))) { isInstalled = true } // manager-owned child
				} // library marker tpLink.tpl_app_xor, line 91
				if (!isInstalled) { // library marker tpLink.tpl_app_xor, line 92
					device << [type: "Parent", alias: cmdResp.alias, deviceId: cmdResp.deviceId] // library marker tpLink.tpl_app_xor, line 93
					device << [hasLed: true] // library marker tpLink.tpl_app_xor, line 94
					addDeviceData(dni, device) // library marker tpLink.tpl_app_xor, line 95
				} else { // library marker tpLink.tpl_app_xor, line 96
					//	In case not all children for the installed device are installed. // library marker tpLink.tpl_app_xor, line 97
					//	plus updated child data for those installed. // library marker tpLink.tpl_app_xor, line 98
					if(cmdResp.led_off) { device << [hasLed: true] } // library marker tpLink.tpl_app_xor, line 99
					if (cmdResp.feature == "TIM:ENE") { device << [isEm : true] } // library marker tpLink.tpl_app_xor, line 100
					cmdResp.children.each { // library marker tpLink.tpl_app_xor, line 101
						Map childDevice = [:] // library marker tpLink.tpl_app_xor, line 102
						childDevice.putAll(device ?: [:]) // library marker tpLink.tpl_app_xor, line 103
						def id = it.id[-2..-1] // library marker tpLink.tpl_app_xor, line 104
						def deviceId = cmdResp.deviceId + id // library marker tpLink.tpl_app_xor, line 105
						def alias = it.alias // library marker tpLink.tpl_app_xor, line 106
						def childDni = dni + id // library marker tpLink.tpl_app_xor, line 107
						childDevice << [plugNo: id, deviceId: deviceId, alias: alias, type: type] // library marker tpLink.tpl_app_xor, line 108
						addDeviceData(childDni, childDevice) // library marker tpLink.tpl_app_xor, line 109
					} // library marker tpLink.tpl_app_xor, line 110
				} // library marker tpLink.tpl_app_xor, line 111
			} else { // library marker tpLink.tpl_app_xor, line 112
				if(cmdResp.led_off) { device << [hasLed: true] } // library marker tpLink.tpl_app_xor, line 113
				if (cmdResp.feature == "TIM:ENE") { device << [isEm : true] } // library marker tpLink.tpl_app_xor, line 114
				if (cmdResp.brightness) { // library marker tpLink.tpl_app_xor, line 115
					type = "Dimming Switch" // library marker tpLink.tpl_app_xor, line 116
				} // library marker tpLink.tpl_app_xor, line 117
				device << [type: type, alias: cmdResp.alias, deviceId: cmdResp.deviceId] // library marker tpLink.tpl_app_xor, line 118
				addDeviceData(dni, device) // library marker tpLink.tpl_app_xor, line 119
			} // library marker tpLink.tpl_app_xor, line 120
			break // library marker tpLink.tpl_app_xor, line 121
		case "IOT.SMARTBULB": // library marker tpLink.tpl_app_xor, line 122
			def descr = cmdResp.description // library marker tpLink.tpl_app_xor, line 123
			def isCt = cmdResp.is_variable_color_temp // library marker tpLink.tpl_app_xor, line 124
			def isColor = cmdResp.is_color // library marker tpLink.tpl_app_xor, line 125
			if (descr.contains("Light Strip")) { // library marker tpLink.tpl_app_xor, line 126
				type = "Light Strip" // library marker tpLink.tpl_app_xor, line 127
				device << [ctLow: 2700, ctHigh: 6500] // library marker tpLink.tpl_app_xor, line 128
			} else { // library marker tpLink.tpl_app_xor, line 129
				if (isCt == 0 && isColor == 0) { // library marker tpLink.tpl_app_xor, line 130
					type = "Mono Bulb" // library marker tpLink.tpl_app_xor, line 131
				} else if (isCt == 1 && isColor == 0) { // library marker tpLink.tpl_app_xor, line 132
						device << [ctLow: 2700, ctHigh: 6500] // library marker tpLink.tpl_app_xor, line 133
					type = "CT Bulb" // library marker tpLink.tpl_app_xor, line 134
				} else if (isCt ==1 && isColor == 1) { // library marker tpLink.tpl_app_xor, line 135
					device << [ctLow: 2700, ctHigh: 6500] // library marker tpLink.tpl_app_xor, line 136
					type = "Color Bulb" // library marker tpLink.tpl_app_xor, line 137
				} // library marker tpLink.tpl_app_xor, line 138
			} // library marker tpLink.tpl_app_xor, line 139
			device << [isEm: true, type: type, alias: cmdResp.alias,  // library marker tpLink.tpl_app_xor, line 140
					   deviceId: cmdResp.deviceId] // library marker tpLink.tpl_app_xor, line 141
				addDeviceData(dni, device) // library marker tpLink.tpl_app_xor, line 142
			break // library marker tpLink.tpl_app_xor, line 143
		default:  // library marker tpLink.tpl_app_xor, line 144
			atomicState.deviceWait = false  // library marker tpLink.tpl_app_xor, line 145
			logData << [ "${cmdResp.alias}": "kasaType ${kasaType} is not supported" ]  // library marker tpLink.tpl_app_xor, line 146
			logDebug(logData) // library marker tpLink.tpl_app_xor, line 147
			break // library marker tpLink.tpl_app_xor, line 148
	} // library marker tpLink.tpl_app_xor, line 149
	logDebug(logData) // library marker tpLink.tpl_app_xor, line 150
} // library marker tpLink.tpl_app_xor, line 151

void quickFindXorData(response) { // library marker tpLink.tpl_app_xor, line 153
	unschedule("udpTimeout") // library marker tpLink.tpl_app_xor, line 154
	atomicState.findingXor = false // library marker tpLink.tpl_app_xor, line 155
	Map logData = [method: "quickFindXorData"] // library marker tpLink.tpl_app_xor, line 156
	if (response == "udpTimeout") { // library marker tpLink.tpl_app_xor, line 157
		logData << [response: "udpTimeout", status: "No devices found"] // library marker tpLink.tpl_app_xor, line 158
	} else { // library marker tpLink.tpl_app_xor, line 159
		def foundDevs = 0 // library marker tpLink.tpl_app_xor, line 160
		if (response instanceof Map) { // library marker tpLink.tpl_app_xor, line 161
			foundDevs += 1 // library marker tpLink.tpl_app_xor, line 162
			def respData = parseUdp(response, "xor") // library marker tpLink.tpl_app_xor, line 163
			updateXorChild(respData) // library marker tpLink.tpl_app_xor, line 164
		} else { // library marker tpLink.tpl_app_xor, line 165
   			 response.each { // library marker tpLink.tpl_app_xor, line 166
        		foundDevs += 1 // library marker tpLink.tpl_app_xor, line 167
        		Map respData = parseUdp(it, "xor") // library marker tpLink.tpl_app_xor, line 168
        		updateXorChild(respData) // library marker tpLink.tpl_app_xor, line 169
    		} // library marker tpLink.tpl_app_xor, line 170
		} // library marker tpLink.tpl_app_xor, line 171
		logData << [devicesFound: foundDevs, status: "allSentToParse"] // library marker tpLink.tpl_app_xor, line 172
	} // library marker tpLink.tpl_app_xor, line 173
	logInfo(logData)	 // library marker tpLink.tpl_app_xor, line 174
} // library marker tpLink.tpl_app_xor, line 175

void updateXorChild(respData) { // library marker tpLink.tpl_app_xor, line 177
	if (respData.status == "ok") { // library marker tpLink.tpl_app_xor, line 178
		Map sysInfo = respData?.cmdResp?.system?.get_sysinfo // library marker tpLink.tpl_app_xor, line 179
		if (!sysInfo) { // library marker tpLink.tpl_app_xor, line 180
			logDebug("updateXorChild: [status: missingSysInfo]") // library marker tpLink.tpl_app_xor, line 181
			return // library marker tpLink.tpl_app_xor, line 182
		} // library marker tpLink.tpl_app_xor, line 183
		String dni = sysInfo.mic_mac // library marker tpLink.tpl_app_xor, line 184
		if (sysInfo.mac) { dni = sysInfo.mac.replace(/:/, "") } // library marker tpLink.tpl_app_xor, line 185
		String baseUrl = "${respData.ip}:${respData.port}" // library marker tpLink.tpl_app_xor, line 186
		Map devData = [protocol: "xor", baseUrl: baseUrl, version: version()] // library marker tpLink.tpl_app_xor, line 187
		def child = getChildDevice(childDniFor(dni)) // manager-owned child
		if (child) { child.updateDeviceData(devData) } // library marker tpLink.tpl_app_xor, line 189
	} else { // library marker tpLink.tpl_app_xor, line 190
		logDebug("updateXorChild: [error: not LAN_TYPE_UDPCLIENT]") // library marker tpLink.tpl_app_xor, line 191
	} // library marker tpLink.tpl_app_xor, line 192
} // library marker tpLink.tpl_app_xor, line 193

// ~~~~~ end include (1068) tpLink.tpl_app_xor ~~~~~

// ~~~~~ start include (1069) tpLink.tpl_app_secure ~~~~~
library (  // library marker tpLink.tpl_app_secure, line 1
	name: "tpl_app_secure", // library marker tpLink.tpl_app_secure, line 2
	namespace: "tpLink", // library marker tpLink.tpl_app_secure, line 3
	author: "Dave Gutheinz", // library marker tpLink.tpl_app_secure, line 4
	description: "Kasa KLAP discovery and device data", // library marker tpLink.tpl_app_secure, line 5
	category: "utilities", // library marker tpLink.tpl_app_secure, line 6
	documentationLink: "" // library marker tpLink.tpl_app_secure, line 7
) // library marker tpLink.tpl_app_secure, line 8

void getSecureLanData(response) { // library marker tpLink.tpl_app_secure, line 10
	unschedule("udpTimeout") // library marker tpLink.tpl_app_secure, line 11
	Map logData = [method: "getSecureLanData"] // library marker tpLink.tpl_app_secure, line 12
	if (response == "udpTimeout") { // library marker tpLink.tpl_app_secure, line 13
		logData << [response: "udpTimeout", warning: "No devices found"] // library marker tpLink.tpl_app_secure, line 14
	} else { // library marker tpLink.tpl_app_secure, line 15
		logData << [responses: response.size()] // library marker tpLink.tpl_app_secure, line 16
		if (response instanceof Map) { // library marker tpLink.tpl_app_secure, line 17
    		atomicState.deviceWait = true // library marker tpLink.tpl_app_secure, line 18
    		getSecureDiscData(response) // library marker tpLink.tpl_app_secure, line 19
    		def wait = waitForDevData(5) // library marker tpLink.tpl_app_secure, line 20
		} else { // library marker tpLink.tpl_app_secure, line 21
			response.each { // library marker tpLink.tpl_app_secure, line 22
				atomicState.deviceWait = true // library marker tpLink.tpl_app_secure, line 23
				getSecureDiscData(it) // library marker tpLink.tpl_app_secure, line 24
				def wait = waitForDevData(5) // library marker tpLink.tpl_app_secure, line 25
			} // library marker tpLink.tpl_app_secure, line 26
		} // library marker tpLink.tpl_app_secure, line 27
	} // library marker tpLink.tpl_app_secure, line 28
	atomicState.findingSecure = false // library marker tpLink.tpl_app_secure, line 29
	logInfo(logData) // library marker tpLink.tpl_app_secure, line 30
} // library marker tpLink.tpl_app_secure, line 31

void getSecureDiscData(response) { // library marker tpLink.tpl_app_secure, line 33
	Map discData = parseUdp(response, "secure") // library marker tpLink.tpl_app_secure, line 34
	logDebug "getSecureDiscData(discData): $discData" // library marker tpLink.tpl_app_secure, line 35
	if (discData.status == "ok") { // library marker tpLink.tpl_app_secure, line 36
		Map payload = discData?.cmdResp?.result // library marker tpLink.tpl_app_secure, line 37
		Map encryptScheme = payload?.mgt_encrypt_schm // library marker tpLink.tpl_app_secure, line 38
		if (!payload?.mac || !payload?.device_type  // library marker tpLink.tpl_app_secure, line 39
			|| !encryptScheme?.encrypt_type || !encryptScheme?.http_port) { // library marker tpLink.tpl_app_secure, line 40
			atomicState.deviceWait = false // library marker tpLink.tpl_app_secure, line 41
			logDebug("getSecureDiscData: " +  // library marker tpLink.tpl_app_secure, line 42
				"[status: invalidDiscoveryPayload, " +  // library marker tpLink.tpl_app_secure, line 43
				"ip: ${discData?.ip}, payload: ${payload}]") // library marker tpLink.tpl_app_secure, line 44
			return // library marker tpLink.tpl_app_secure, line 45
		}		 // library marker tpLink.tpl_app_secure, line 46
		String model = payload.device_model // library marker tpLink.tpl_app_secure, line 47
		String protocol = payload.mgt_encrypt_schm.encrypt_type.toLowerCase() // library marker tpLink.tpl_app_secure, line 48
		String devType = payload.device_type // library marker tpLink.tpl_app_secure, line 49
		String dni = payload.mac.replaceAll("-", "") // library marker tpLink.tpl_app_secure, line 50

        // Only KLAP is accepted. Other secure protocol identifiers are ignored.

		Map logData =[method: "getSecureDiscData", devType: devType, model: model,  // library marker tpLink.tpl_app_secure, line 59
					  dni: dni, protocol: protocol] // library marker tpLink.tpl_app_secure, line 60
        List supTypes = ["SMART.KASAPLUG", "SMART.KASASWITCH", "SMART.KASABULB"]
		if (!supTypes.contains(devType)) { // library marker tpLink.tpl_app_secure, line 64
			logData << [status: "Ignored. Unsupported device."] // library marker tpLink.tpl_app_secure, line 65
			logInfo(logData) // library marker tpLink.tpl_app_secure, line 66
			atomicState.deviceWait = false // library marker tpLink.tpl_app_secure, line 67
		} else if (atomicState.iotDevices?.containsKey(dni)  // library marker tpLink.tpl_app_secure, line 68
				   && getChildDevice(childDniFor(dni))) { // manager-owned child
			//	Design to preclude unnecessary processing and also device protocol // library marker tpLink.tpl_app_secure, line 70
			//	ping-pong. For Smart devices, if it has already been found on this  // library marker tpLink.tpl_app_secure, line 71
			//	application session, do not add. // library marker tpLink.tpl_app_secure, line 72
			logData << [status: "Ignored! Found in iotDevices and already installed."] // library marker tpLink.tpl_app_secure, line 73
			logInfo(logData) // library marker tpLink.tpl_app_secure, line 74
			atomicState.deviceWait = false // library marker tpLink.tpl_app_secure, line 75
		} else if (atomicState.smartDevices?.containsKey(dni)) { // library marker tpLink.tpl_app_secure, line 76
			logData << [status: "Ignored. Aready in state.smartDevices."] // library marker tpLink.tpl_app_secure, line 77
			logInfo(logData) // library marker tpLink.tpl_app_secure, line 78
			atomicState.deviceWait = false // library marker tpLink.tpl_app_secure, line 79
		} else { // library marker tpLink.tpl_app_secure, line 80
			Map devData = [:] // library marker tpLink.tpl_app_secure, line 81
			def api = "smart" // library marker tpLink.tpl_app_secure, line 82
			if (devType.contains("IOT")) { api = "iot" } // library marker tpLink.tpl_app_secure, line 83
			String httpPort = payload.mgt_encrypt_schm.http_port // library marker tpLink.tpl_app_secure, line 84
			String httpStr = "http://" // library marker tpLink.tpl_app_secure, line 85
			String httpPath = "/app" // library marker tpLink.tpl_app_secure, line 86
			if (payload.mgt_encrypt_schm.is_support_https) { httpStr = "https://" } // library marker tpLink.tpl_app_secure, line 87
			String baseUrl = httpStr + discData.ip + ":" + httpPort + httpPath // library marker tpLink.tpl_app_secure, line 88
			devData << [type: devType, model: model, baseUrl: baseUrl, dni: dni, // library marker tpLink.tpl_app_secure, line 89
						api: api, protocol: protocol] // library marker tpLink.tpl_app_secure, line 90
//	CHANGE devData.protocol to simply protocol.  See protocol def above. // library marker tpLink.tpl_app_secure, line 91
//			if (devData.protocol == "klap") { // library marker tpLink.tpl_app_secure, line 92
            if (protocol == "klap") {
                klapHandshake(baseUrl, localHash, devData)
            } else {
                atomicState.deviceWait = false
                logInfo("Ignoring unsupported secure protocol ${protocol}; this manager supports KLAP only.")
            }
		} // library marker tpLink.tpl_app_secure, line 103
	} else { // library marker tpLink.tpl_app_secure, line 104
		atomicState.deviceWait = false // library marker tpLink.tpl_app_secure, line 105
		Map logData = [method: "getSecureDiscData", status: "errorInParseUDP", discData: discData] // library marker tpLink.tpl_app_secure, line 106
		logDebug(logData) // library marker tpLink.tpl_app_secure, line 107
	} // library marker tpLink.tpl_app_secure, line 108
} // library marker tpLink.tpl_app_secure, line 109

void getSmartDeviceData(devData, cmdData) {
    Map logData = [method: 'getSmartDeviceData']
    Map device = [api: 'smart', protocol: devData.protocol, baseUrl: "${devData.baseUrl}", model: devData.model]
    Map componentResponse = cmdData?.find { it.method == 'component_nego' }
    Map deviceInfoResponse = cmdData?.find { it.method == 'get_device_info' }
    List comps = componentResponse?.result?.component_list ?: []
    Map cmdResp = deviceInfoResponse?.result
    if (!cmdResp) {
        atomicState.deviceWait = false
        logDebug('getSmartDeviceData: missing device info response')
        return
    }
    String typeName = (devData.type ?: '').toString().toUpperCase()
    if (!typeName.contains('KASA')) {
        atomicState.deviceWait = false
        logInfo("Ignoring non-Kasa secure device type ${typeName}")
        return
    }
    String alias = ''
    try { alias = new String((cmdResp.nickname ?: '').decodeBase64()) } catch (ignored) { alias = '' }
    if (!alias) alias = devData.model ?: 'Kasa Device'
    device << [alias: alias, manufacturer: 'kasa', deviceId: cmdResp.device_id]
    String type = 'Unsupported'
    if (typeName.contains('PLUG') || typeName.contains('SWITCH')) {
        type = (comps.find { it.id == 'dimmer' } || comps.find { it.id == 'brightness' }) ? 'Dimming Switch' : 'Plug Switch'
        if (comps.find { it.id == 'control_child' }) type = 'Parent'
    }
    if (type == 'Dimming Switch') {
        device << [type: type, alias: alias, hasLed: comps.any { it.id == 'led' }, gradOnOff: comps.any { it.id == 'on_off_gradually' }]
        addDeviceData(devData.dni, device)
    } else {
        atomicState.deviceWait = false
        logInfo("Ignoring unsupported Kasa secure capability set: ${devData.model}, type=${type}")
    }
    logDebug(logData + [model: devData.model, alias: alias, protocol: devData.protocol, type: type])
}

void quickFindSecureData(response) { // library marker tpLink.tpl_app_secure, line 176
	unschedule("udpTimeout") // library marker tpLink.tpl_app_secure, line 177
	atomicState.findingSecure = false // library marker tpLink.tpl_app_secure, line 178
	Map logData = [method: "quickFindSecureData"] // library marker tpLink.tpl_app_secure, line 179
	if (response == "udpTimeout") { // library marker tpLink.tpl_app_secure, line 180
		logData << [response: "udpTimeout", status: "No devices found"] // library marker tpLink.tpl_app_secure, line 181
	} else { // library marker tpLink.tpl_app_secure, line 182
		def foundDevs = 0 // library marker tpLink.tpl_app_secure, line 183
		if (response instanceof Map) { // library marker tpLink.tpl_app_secure, line 184
			foundDevs += 1 // library marker tpLink.tpl_app_secure, line 185
			def respData = parseUdp(response, "smart") // library marker tpLink.tpl_app_secure, line 186
			updateSecureChild(respData) // library marker tpLink.tpl_app_secure, line 187
		} else { // library marker tpLink.tpl_app_secure, line 188
			response.each { // library marker tpLink.tpl_app_secure, line 189
				foundDevs +=1 // library marker tpLink.tpl_app_secure, line 190
				def respData = parseUdp(it, "smart") // library marker tpLink.tpl_app_secure, line 191
				updateSecureChild(respData) // library marker tpLink.tpl_app_secure, line 192
			} // library marker tpLink.tpl_app_secure, line 193
		} // library marker tpLink.tpl_app_secure, line 194
		logData << [devicesFound: foundDevs, status: "allSentToParse"] // library marker tpLink.tpl_app_secure, line 195
	} // library marker tpLink.tpl_app_secure, line 196
	logInfo(logData) // library marker tpLink.tpl_app_secure, line 197
} // library marker tpLink.tpl_app_secure, line 198

void updateSecureChild(respData) { // library marker tpLink.tpl_app_secure, line 200
	if (respData.status == "ok") { // library marker tpLink.tpl_app_secure, line 201
		if (respData.status != "ok") { // library marker tpLink.tpl_app_secure, line 202
			logDebug("updateSecureChild: [error: not LAN_TYPE_UDPCLIENT]") // library marker tpLink.tpl_app_secure, line 203
			return  // library marker tpLink.tpl_app_secure, line 204
		}  // library marker tpLink.tpl_app_secure, line 205
		Map payload = respData?.cmdResp?.result  // library marker tpLink.tpl_app_secure, line 206
		Map encryptScheme = payload?.mgt_encrypt_schm  // library marker tpLink.tpl_app_secure, line 207
		if (!payload?.mac || !encryptScheme?.encrypt_type  // library marker tpLink.tpl_app_secure, line 208
			|| !encryptScheme?.http_port) {  // library marker tpLink.tpl_app_secure, line 209
			logDebug("updateSecureChild: [status: invalidDiscoveryPayload]") // library marker tpLink.tpl_app_secure, line 210
			return // library marker tpLink.tpl_app_secure, line 211
		}  // library marker tpLink.tpl_app_secure, line 212
		String protocol = encryptScheme.encrypt_type.toLowerCase()  // library marker tpLink.tpl_app_secure, line 213
		String httpPort = payload.mgt_encrypt_schm.http_port // library marker tpLink.tpl_app_secure, line 215
		String httpStr = "http://" // library marker tpLink.tpl_app_secure, line 216
		String httpPath = "/app" // library marker tpLink.tpl_app_secure, line 217
		if (payload.mgt_encrypt_schm.is_support_https) { httpStr = "https://" } // library marker tpLink.tpl_app_secure, line 218
		String baseUrl = httpStr + respData.ip + ":" + httpPort + httpPath // library marker tpLink.tpl_app_secure, line 219
		Map deviceData = [protocol: protocol, baseUrl: baseUrl] // library marker tpLink.tpl_app_secure, line 220
		String dni = payload.mac.replaceAll("-", "") // library marker tpLink.tpl_app_secure, line 221
		def child = getChildDevice(childDniFor(dni)) // manager-owned child DNI
		if (child) { child.updateDeviceData() } // manager parent inventory remains authoritative
	} else { // library marker tpLink.tpl_app_secure, line 224
		logDebug("updateSecureChild: [error: not LAN_TYPE_UDPCLIENT]") // library marker tpLink.tpl_app_secure, line 225
	} // library marker tpLink.tpl_app_secure, line 226
} // library marker tpLink.tpl_app_secure, line 227

Map getDataCmd(api) { // library marker tpLink.tpl_app_secure, line 229
	Map cmdBody = [:] // library marker tpLink.tpl_app_secure, line 230
	if (api == "iot") { // library marker tpLink.tpl_app_secure, line 231
		cmdBody = [system: [get_sysinfo:[]]] // library marker tpLink.tpl_app_secure, line 232
	} else { // library marker tpLink.tpl_app_secure, line 233
		List requests = [[method: "get_device_info"], [method: "component_nego"]] // library marker tpLink.tpl_app_secure, line 234
		cmdBody = [method: "multipleRequest", params: [requests: requests]] // library marker tpLink.tpl_app_secure, line 235
	} // library marker tpLink.tpl_app_secure, line 236
	return cmdBody // library marker tpLink.tpl_app_secure, line 237
} // library marker tpLink.tpl_app_secure, line 238

//	===== get KLAP Protocol Data ===== // library marker tpLink.tpl_app_secure, line 240
void sendKlapDataCmd(devData) { // library marker tpLink.tpl_app_secure, line 241
	Map reqParams = [timeout: 10, headers: ["Cookie": devData.cookie]] // library marker tpLink.tpl_app_secure, line 242
	def seqNo = devData.seqNo + 1 // library marker tpLink.tpl_app_secure, line 243
	String cmdBodyJson = new groovy.json.JsonBuilder(getDataCmd(devData.api)).toString() // library marker tpLink.tpl_app_secure, line 244
	Map encryptedData = klapEncrypt(cmdBodyJson.getBytes(), devData.encKey, // library marker tpLink.tpl_app_secure, line 245
									devData.encIv, devData.encSig, seqNo) // library marker tpLink.tpl_app_secure, line 246
	reqParams << [ // library marker tpLink.tpl_app_secure, line 247
		uri: "${devData.baseUrl}/request?seq=${encryptedData.seqNumber}", // library marker tpLink.tpl_app_secure, line 248
		body: encryptedData.cipherData, // library marker tpLink.tpl_app_secure, line 249
		timeout:10, // library marker tpLink.tpl_app_secure, line 250
		contentType: "application/octet-stream", // library marker tpLink.tpl_app_secure, line 251
		requestContentType: "application/octet-stream"] // library marker tpLink.tpl_app_secure, line 252
	asynchttpPost("parseKlapResp", reqParams, devData) // library marker tpLink.tpl_app_secure, line 253
} // library marker tpLink.tpl_app_secure, line 254

void parseKlapResp(resp, devData) { // library marker tpLink.tpl_app_secure, line 256
	Map logData = [method: "parseKlapResp", ip: devData.baseUrl, model: devData.model] // library marker tpLink.tpl_app_secure, line 257
	if (resp.status == 200) { // library marker tpLink.tpl_app_secure, line 258
		Map cmdResp = [:] // library marker tpLink.tpl_app_secure, line 259
		try { // library marker tpLink.tpl_app_secure, line 260
			byte[] cipherResponse = resp.data.decodeBase64()[32..-1] // library marker tpLink.tpl_app_secure, line 261
			def clearResp = klapDecrypt(cipherResponse,devData.encKey, // library marker tpLink.tpl_app_secure, line 262
									devData.encIv, devData.seqNo + 1) // library marker tpLink.tpl_app_secure, line 263
			cmdResp =  new JsonSlurper().parseText(clearResp) // library marker tpLink.tpl_app_secure, line 264
			logData << [status: "OK"] // library marker tpLink.tpl_app_secure, line 265
		} catch (err) { // library marker tpLink.tpl_app_secure, line 266
			atomicState.deviceWait = false // library marker tpLink.tpl_app_secure, line 267
			logData << [error: err, errTxt: "error decyphering response"] // library marker tpLink.tpl_app_secure, line 268
			logDebug(logData) // library marker tpLink.tpl_app_secure, line 269
			return // library marker tpLink.tpl_app_secure, line 270
		} // library marker tpLink.tpl_app_secure, line 271
		if (cmdResp?.error_code == 0 && cmdResp?.result?.responses) { // library marker tpLink.tpl_app_secure, line 272
			getSmartDeviceData(devData, cmdResp.result.responses) // library marker tpLink.tpl_app_secure, line 273
		} else if (cmdResp?.system?.get_sysinfo?.err_code == 0) { // library marker tpLink.tpl_app_secure, line 274
			getIotDeviceData(cmdResp, devData.baseUrl, devData.protocol) // library marker tpLink.tpl_app_secure, line 275
		} else { // library marker tpLink.tpl_app_secure, line 276
			atomicState.deviceWait = false // library marker tpLink.tpl_app_secure, line 277
			logData << [status: "errorInCmdResp", cmdResp: cmdResp] // library marker tpLink.tpl_app_secure, line 278
			logDebug(logData) // library marker tpLink.tpl_app_secure, line 279
		}		 // library marker tpLink.tpl_app_secure, line 280
	} else { // library marker tpLink.tpl_app_secure, line 281
		atomicState.deviceWait = false // library marker tpLink.tpl_app_secure, line 282
		logData << [status: "httpFailure", data: resp.properties] // library marker tpLink.tpl_app_secure, line 283
		logDebug(logData) // library marker tpLink.tpl_app_secure, line 284
	} // library marker tpLink.tpl_app_secure, line 285
} // library marker tpLink.tpl_app_secure, line 286

void sendKlapSyncCmd(cmdBody, retry = false, parseMeth = "parseSmartResp", dni = null) { // library marker tpLink.tpl_prot_klap, line 24
	if (retry == true) { // library marker tpLink.tpl_prot_klap, line 25
		Map cmdData = [cmdBody: cmdBody, action: parseMeth, retryMeth: "sendKlapSyncCmd"] // library marker tpLink.tpl_prot_klap, line 26
		state.cmdData = cmdData // library marker tpLink.tpl_prot_klap, line 27
	} // library marker tpLink.tpl_prot_klap, line 28
	String cmd = new groovy.json.JsonBuilder(cmdBody).toString() // library marker tpLink.tpl_prot_klap, line 29
	byte[] keyByte = new JsonSlurper().parseText(encKey) // library marker tpLink.tpl_prot_klap, line 30
	byte[] ivByte = new JsonSlurper().parseText(encIv) // library marker tpLink.tpl_prot_klap, line 31
	byte[] sigByte = new JsonSlurper().parseText(encSig) // library marker tpLink.tpl_prot_klap, line 32
	String uri = "${getDataValue("baseUrl")}/request?seq=${state.seqNo + 1}" // library marker tpLink.tpl_prot_klap, line 33
	Map reqParams = getKlapParams(cmd, keyByte, ivByte, sigByte, state.seqNo, uri, cookie) // library marker tpLink.tpl_prot_klap, line 34
	httpPost(reqParams) { resp -> // library marker tpLink.tpl_prot_klap, line 35
		if (resp.status == 200 && resp.data != null) { // library marker tpLink.tpl_prot_klap, line 36
			byte[] keyBytes = new JsonSlurper().parseText(encKey) // library marker tpLink.tpl_prot_klap, line 37
			byte[] ivBytes = new JsonSlurper().parseText(encIv) // library marker tpLink.tpl_prot_klap, line 38
			int seqNo = state.seqNo // library marker tpLink.tpl_prot_klap, line 39
			byte[] encoded = resp.data.readAllBytes()[32..-1] // library marker tpLink.tpl_prot_klap, line 40
			String decoded // library marker tpLink.tpl_prot_klap, line 41
			try { // library marker tpLink.tpl_prot_klap, line 42
				decoded = klapDecrypt(encoded, keyBytes, ivBytes, seqNo) // library marker tpLink.tpl_prot_klap, line 43
			} catch (err) { // library marker tpLink.tpl_prot_klap, line 44
				logDebug("sendKlapSyncCmd: [cryptoError: ${err}]") // library marker tpLink.tpl_prot_klap, line 45
				runInMillis(200, handleCommsError, [data:"cryptoDecodeError"]) // library marker tpLink.tpl_prot_klap, line 46
			} // library marker tpLink.tpl_prot_klap, line 47
			Map cmdResp = new JsonSlurper().parseText(decoded) // library marker tpLink.tpl_prot_klap, line 48
			if (parseMeth == "parseSmartInstData") { // library marker tpLink.tpl_prot_klap, line 49
				parseSmartInstData(cmdResp, "httpSync") // library marker tpLink.tpl_prot_klap, line 50
			} // library marker tpLink.tpl_prot_klap, line 51
		} else { // library marker tpLink.tpl_prot_klap, line 52
			logDebug("sendKlapSyncCmd: [httpReturnData: resp.properties]") // library marker tpLink.tpl_prot_klap, line 53
			runInMillis(200, handleCommsError, [data: "httpRespError"]) // library marker tpLink.tpl_prot_klap, line 54
		} // library marker tpLink.tpl_prot_klap, line 55
	} // library marker tpLink.tpl_prot_klap, line 56
} // library marker tpLink.tpl_prot_klap, line 57

//	===== KLAP Smart Support ===== // library marker tpLink.tpl_prot_klap, line 59
def klapHandshake(baseUrl, localHash, devData = [:]) { // library marker tpLink.tpl_prot_klap, line 60
	byte[] localSeed = getSeed(16) // library marker tpLink.tpl_prot_klap, line 61
	devData << [localSeed: localSeed, localHash: localHash] // library marker tpLink.tpl_prot_klap, line 62
	Map reqParams = [uri: "${baseUrl}/handshake1", // library marker tpLink.tpl_prot_klap, line 63
					 headers: ["Connection": "close"], // library marker tpLink.tpl_prot_klap, line 64
					 body: localSeed, // library marker tpLink.tpl_prot_klap, line 65
					 contentType: "application/octet-stream", // library marker tpLink.tpl_prot_klap, line 66
					 requestContentType: "application/octet-stream", // library marker tpLink.tpl_prot_klap, line 67
					 timeout: 5 // library marker tpLink.tpl_prot_klap, line 68
					] // library marker tpLink.tpl_prot_klap, line 69
	asynchttpPost("parseKlapHandshake", reqParams, devData) // library marker tpLink.tpl_prot_klap, line 70
} // library marker tpLink.tpl_prot_klap, line 71

def parseKlapHandshake(resp, devData) { // library marker tpLink.tpl_prot_klap, line 73
	String hs1Status = devData.hs1Status // library marker tpLink.tpl_prot_klap, line 74
	def tryStatus // library marker tpLink.tpl_prot_klap, line 75
	if (resp.status == 200 && resp.data != null) { // library marker tpLink.tpl_prot_klap, line 76
		byte[] localSeed = devData.localSeed // library marker tpLink.tpl_prot_klap, line 77
		byte[] seedData = resp.data.decodeBase64() // library marker tpLink.tpl_prot_klap, line 78

		if (!seedData || seedData.size() < 48) { // library marker tpLink.tpl_prot_klap, line 80
			devData << [respStatus: "ERROR", // library marker tpLink.tpl_prot_klap, line 81
						failNote: "KLAP handshake response too short", // library marker tpLink.tpl_prot_klap, line 82
						hs1Status: "failed handshake response"] // library marker tpLink.tpl_prot_klap, line 83
		} else { // library marker tpLink.tpl_prot_klap, line 84
			byte[] remoteSeed = seedData[0 .. 15] // library marker tpLink.tpl_prot_klap, line 85
			byte[] serverHash = seedData[16 .. 47] // library marker tpLink.tpl_prot_klap, line 86
			byte[] localHash = devData.localHash.decodeBase64() // library marker tpLink.tpl_prot_klap, line 87
			byte[] authHash = [localSeed, remoteSeed, localHash].flatten() // library marker tpLink.tpl_prot_klap, line 88
			byte[] localAuthHash = mdEncode("SHA-256", authHash) // library marker tpLink.tpl_prot_klap, line 89
			if (localAuthHash == serverHash) { // library marker tpLink.tpl_prot_klap, line 90
				//	cookie // library marker tpLink.tpl_prot_klap, line 91
				def cookieHeader = resp.headers["Set-Cookie"].toString() // library marker tpLink.tpl_prot_klap, line 92
				def cookie = cookieHeader.substring(cookieHeader.indexOf(":") +1, cookieHeader.indexOf(";")) // library marker tpLink.tpl_prot_klap, line 93
				//	seqNo and encIv // library marker tpLink.tpl_prot_klap, line 94
				byte[] payload = ["iv".getBytes(), localSeed, remoteSeed, localHash].flatten()	 // library marker tpLink.tpl_prot_klap, line 95
				byte[] fullIv = mdEncode("SHA-256", payload) // library marker tpLink.tpl_prot_klap, line 96
				byte[] byteSeqNo = fullIv[-4..-1] // library marker tpLink.tpl_prot_klap, line 97
				int seqNo = byteArrayToInteger(byteSeqNo) // library marker tpLink.tpl_prot_klap, line 98
				if (device) { // library marker tpLink.tpl_prot_klap, line 99
					state.seqNo = seqNo // library marker tpLink.tpl_prot_klap, line 100
				} // library marker tpLink.tpl_prot_klap, line 101
				//	encKey // library marker tpLink.tpl_prot_klap, line 102
				payload = ["lsk".getBytes(), localSeed, remoteSeed, localHash].flatten() // library marker tpLink.tpl_prot_klap, line 103
				byte[] encKey = mdEncode("SHA-256", payload)[0..15] // library marker tpLink.tpl_prot_klap, line 104
				//	encSig // library marker tpLink.tpl_prot_klap, line 105
				payload = ["ldk".getBytes(), localSeed, remoteSeed, localHash].flatten() // library marker tpLink.tpl_prot_klap, line 106
				byte[] encSig = mdEncode("SHA-256", payload)[0..27] // library marker tpLink.tpl_prot_klap, line 107
				if (device) { // library marker tpLink.tpl_prot_klap, line 108
					device.updateSetting("cookie",[type:"password", value: cookie])  // library marker tpLink.tpl_prot_klap, line 109
					device.updateSetting("encKey",[type:"password", value: JsonOutput.toJson(encKey)])  // library marker tpLink.tpl_prot_klap, line 110
					device.updateSetting("encIv",[type:"password", value: JsonOutput.toJson(fullIv[0..11])])  // library marker tpLink.tpl_prot_klap, line 111
					device.updateSetting("encSig",[type:"password", value: JsonOutput.toJson(encSig)])  // library marker tpLink.tpl_prot_klap, line 112
				} else { // library marker tpLink.tpl_prot_klap, line 113
					devData << [cookie: cookie, seqNo: seqNo, encIv: fullIv[0..11],  // library marker tpLink.tpl_prot_klap, line 114
								encSig: encSig, encKey: encKey] // library marker tpLink.tpl_prot_klap, line 115
					} // library marker tpLink.tpl_prot_klap, line 116
				byte[] loginHash = [remoteSeed, localSeed, localHash].flatten() // library marker tpLink.tpl_prot_klap, line 117
				def hs2CmdStatus = klapHandshake2(loginHash, cookie, devData) // library marker tpLink.tpl_prot_klap, line 118
				if (hs2CmdStatus == "OK") { // library marker tpLink.tpl_prot_klap, line 119
					tryStatus = "OK" // library marker tpLink.tpl_prot_klap, line 120
				} else { // library marker tpLink.tpl_prot_klap, line 121
					devData << [failNote: "failed in klapHandshake2"] // library marker tpLink.tpl_prot_klap, line 122
					tryStatus = "failure" // library marker tpLink.tpl_prot_klap, line 123
				} // library marker tpLink.tpl_prot_klap, line 124
			} // library marker tpLink.tpl_prot_klap, line 125
		} // library marker tpLink.tpl_prot_klap, line 126
	} else { // library marker tpLink.tpl_prot_klap, line 127
		devData << [respStatus: resp.status, message: resp.errorMessage, // library marker tpLink.tpl_prot_klap, line 128
					failNote: "failed in parseKlapHandshake"] // library marker tpLink.tpl_prot_klap, line 129
			tryStatus = "failure" // library marker tpLink.tpl_prot_klap, line 130
	} // library marker tpLink.tpl_prot_klap, line 131
	if (tryStatus == "failure") { // library marker tpLink.tpl_prot_klap, line 132
		if (hs1Status == "tryAltHash") { // library marker tpLink.tpl_prot_klap, line 133
			hs1Status = "failed altHash attempt" // library marker tpLink.tpl_prot_klap, line 134
		} else { // library marker tpLink.tpl_prot_klap, line 135
			hs1Status = "tryAltHash" // library marker tpLink.tpl_prot_klap, line 136
		} // library marker tpLink.tpl_prot_klap, line 137
	} else { // library marker tpLink.tpl_prot_klap, line 138
		hs1Status = "complete" // library marker tpLink.tpl_prot_klap, line 139
	} // library marker tpLink.tpl_prot_klap, line 140
	devData << [hs1Status: hs1Status] // library marker tpLink.tpl_prot_klap, line 141
	if (hs1Status == "tryAltHash") { // library marker tpLink.tpl_prot_klap, line 142
		String altHash = altLocalHash // library marker tpLink.tpl_prot_klap, line 143
		String baseUrl = devData.baseUrl // library marker tpLink.tpl_prot_klap, line 144
		if (device) { // library marker tpLink.tpl_prot_klap, line 145
			altHash = parent.altLocalHash // library marker tpLink.tpl_prot_klap, line 146
			baseUrl = getDataValue("baseUrl") // library marker tpLink.tpl_prot_klap, line 147
		} // library marker tpLink.tpl_prot_klap, line 148
		klapHandshake(baseUrl, altHash, devData) // library marker tpLink.tpl_prot_klap, line 149
	} else if (hs1Status.contains("fail")) { // library marker tpLink.tpl_prot_klap, line 150
		log.warn "parseKlapHandshake: [hs1Status: ${hs1Status}]" // library marker tpLink.tpl_prot_klap, line 151
//		if (app) { atomicState.deviceWait = false } // library marker tpLink.tpl_prot_klap, line 152
	} // library marker tpLink.tpl_prot_klap, line 153
} // library marker tpLink.tpl_prot_klap, line 154

def klapHandshake2(loginHash, cookie, devData) { // library marker tpLink.tpl_prot_klap, line 156
	def uri = "${devData.baseUrl}/handshake2" // library marker tpLink.tpl_prot_klap, line 157
	String status = "OK" // library marker tpLink.tpl_prot_klap, line 158
	if (device) { uri = "${getDataValue("baseUrl")}/handshake2" } // library marker tpLink.tpl_prot_klap, line 159
	byte[] body = mdEncode("SHA-256", loginHash) // library marker tpLink.tpl_prot_klap, line 160
	try { // library marker tpLink.tpl_prot_klap, line 161
		Map reqParams = [uri: uri, // library marker tpLink.tpl_prot_klap, line 162
						 body: body, // library marker tpLink.tpl_prot_klap, line 163
						 timeout: 10, // library marker tpLink.tpl_prot_klap, line 164
						 headers: ["Cookie": cookie, "Connection": "close"], // library marker tpLink.tpl_prot_klap, line 165
						 contentType: "application/octet-stream", // library marker tpLink.tpl_prot_klap, line 166
						 requestContentType: "application/octet-stream"] // library marker tpLink.tpl_prot_klap, line 167
		asynchttpPost("parseKlapHandshake2", reqParams, devData) // library marker tpLink.tpl_prot_klap, line 168
	} catch (err) { // library marker tpLink.tpl_prot_klap, line 169
		status = "klapHandshake2Error" // library marker tpLink.tpl_prot_klap, line 170
		Map logData = [method: "klapHandshake2", status: status, error: err] // library marker tpLink.tpl_prot_klap, line 171
		log.warn logData // library marker tpLink.tpl_prot_klap, line 172
	} // library marker tpLink.tpl_prot_klap, line 173
	return status // library marker tpLink.tpl_prot_klap, line 174
} // library marker tpLink.tpl_prot_klap, line 175

def parseKlapHandshake2(resp, devData) { // library marker tpLink.tpl_prot_klap, line 177
//	CHANGE: remove most of devData from base logging. 	 // library marker tpLink.tpl_prot_klap, line 178
//	Map logData = [method: "parseKlapHandshake2", devData: devData] // library marker tpLink.tpl_prot_klap, line 179
	Map logData = [method: "parseKlapHandshake2", alias: devData.alias] // library marker tpLink.tpl_prot_klap, line 180
	if (resp.status == 200) { // library marker tpLink.tpl_prot_klap, line 181
		logData << [respStatus: "Login OK"] // library marker tpLink.tpl_prot_klap, line 182
		if (device) { // library marker tpLink.tpl_prot_klap, line 183
			setCommsError("OK") // library marker tpLink.tpl_prot_klap, line 184
			runIn(1, refresh) // library marker tpLink.tpl_prot_klap, line 185
		} else { // library marker tpLink.tpl_prot_klap, line 186
			sendKlapDataCmd(devData) // library marker tpLink.tpl_prot_klap, line 187
		} // library marker tpLink.tpl_prot_klap, line 188
		logDebug(logData) // library marker tpLink.tpl_prot_klap, line 189
	} else { // library marker tpLink.tpl_prot_klap, line 190
//	CHANGE - Added dev data to log.warn. // library marker tpLink.tpl_prot_klap, line 191
		logData << [respStatus: "LOGIN FAILED", devData: devData, reason: "ERROR in HTTP response", // library marker tpLink.tpl_prot_klap, line 192
					resp: resp.properties] // library marker tpLink.tpl_prot_klap, line 193
		log.warn logData  // library marker tpLink.tpl_prot_klap, line 194
	} // library marker tpLink.tpl_prot_klap, line 195
} // library marker tpLink.tpl_prot_klap, line 196

def getKlapParams(cmd, encKey, encIv, encSig, seqNo, uri, cookie) { // library marker tpLink.tpl_prot_klap, line 198
	seqNo = seqNo + 1 // library marker tpLink.tpl_prot_klap, line 199
	if (device) { state.seqNo = seqNo } // library marker tpLink.tpl_prot_klap, line 200
	Map encryptedData = klapEncrypt(cmd.getBytes(), encKey,  // library marker tpLink.tpl_prot_klap, line 201
									encIv, encSig, seqNo) // library marker tpLink.tpl_prot_klap, line 202
	Map reqParams = [ // library marker tpLink.tpl_prot_klap, line 203
		uri: uri, // library marker tpLink.tpl_prot_klap, line 204
		body: encryptedData.cipherData, // library marker tpLink.tpl_prot_klap, line 205
		headers: ["Cookie": cookie, "Connection": "close"], // library marker tpLink.tpl_prot_klap, line 206
		contentType: "application/octet-stream", // library marker tpLink.tpl_prot_klap, line 207
		requestContentType: "application/octet-stream", // library marker tpLink.tpl_prot_klap, line 208
		timeout: 5, // library marker tpLink.tpl_prot_klap, line 209
		ignoreSSLIssues: true] // library marker tpLink.tpl_prot_klap, line 210
	return reqParams // library marker tpLink.tpl_prot_klap, line 211
} // library marker tpLink.tpl_prot_klap, line 212

def parseKlapData(resp) { // library marker tpLink.tpl_prot_klap, line 214
	Map parseData = [parseMethod: "parseKlapData"] // library marker tpLink.tpl_prot_klap, line 215
	try { // library marker tpLink.tpl_prot_klap, line 216
		byte[] keyBytes = new JsonSlurper().parseText(encKey) // library marker tpLink.tpl_prot_klap, line 217
		byte[] ivBytes = new JsonSlurper().parseText(encIv) // library marker tpLink.tpl_prot_klap, line 218
		int seqNo = state.seqNo // library marker tpLink.tpl_prot_klap, line 219
		byte[] cipherResponse = resp.data.decodeBase64()[32..-1] // library marker tpLink.tpl_prot_klap, line 220
		Map cmdResp =  new JsonSlurper().parseText( // library marker tpLink.tpl_prot_klap, line 221
			klapDecrypt(cipherResponse, keyBytes, ivBytes, seqNo)) // library marker tpLink.tpl_prot_klap, line 222
		parseData << [cryptoStatus: "OK", cmdResp: cmdResp] // library marker tpLink.tpl_prot_klap, line 223
	} catch (err) { // library marker tpLink.tpl_prot_klap, line 224
		parseData << [cryptoStatus: "decryptDataError", error: err] // library marker tpLink.tpl_prot_klap, line 225
	} // library marker tpLink.tpl_prot_klap, line 226
	return parseData // library marker tpLink.tpl_prot_klap, line 227
} // library marker tpLink.tpl_prot_klap, line 228

//	===== Encryption ===== // library marker tpLink.tpl_prot_klap, line 230
def klapEncrypt(byte[] request, encKey, encIv, encSig, seqNo) { // library marker tpLink.tpl_prot_klap, line 231
	byte[] encSeqNo = integerToByteArray(seqNo) // library marker tpLink.tpl_prot_klap, line 232
	byte[] ivEnc = [encIv, encSeqNo].flatten() // library marker tpLink.tpl_prot_klap, line 233
	def cipher = Cipher.getInstance("AES/CBC/PKCS5Padding") // library marker tpLink.tpl_prot_klap, line 234
	SecretKeySpec key = new SecretKeySpec(encKey, "AES") // library marker tpLink.tpl_prot_klap, line 235
	IvParameterSpec iv = new IvParameterSpec(ivEnc) // library marker tpLink.tpl_prot_klap, line 236
	cipher.init(Cipher.ENCRYPT_MODE, key, iv) // library marker tpLink.tpl_prot_klap, line 237
	byte[] cipherRequest = cipher.doFinal(request) // library marker tpLink.tpl_prot_klap, line 238

	byte[] payload = [encSig, encSeqNo, cipherRequest].flatten() // library marker tpLink.tpl_prot_klap, line 240
	byte[] signature = mdEncode("SHA-256", payload) // library marker tpLink.tpl_prot_klap, line 241
	cipherRequest = [signature, cipherRequest].flatten() // library marker tpLink.tpl_prot_klap, line 242
	return [cipherData: cipherRequest, seqNumber: seqNo] // library marker tpLink.tpl_prot_klap, line 243
} // library marker tpLink.tpl_prot_klap, line 244

def klapDecrypt(cipherResponse, encKey, encIv, seqNo) { // library marker tpLink.tpl_prot_klap, line 246
	byte[] encSeqNo = integerToByteArray(seqNo) // library marker tpLink.tpl_prot_klap, line 247
	byte[] ivEnc = [encIv, encSeqNo].flatten() // library marker tpLink.tpl_prot_klap, line 248
	def cipher = Cipher.getInstance("AES/CBC/PKCS5Padding") // library marker tpLink.tpl_prot_klap, line 249
    SecretKeySpec key = new SecretKeySpec(encKey, "AES") // library marker tpLink.tpl_prot_klap, line 250
	IvParameterSpec iv = new IvParameterSpec(ivEnc) // library marker tpLink.tpl_prot_klap, line 251
    cipher.init(Cipher.DECRYPT_MODE, key, iv) // library marker tpLink.tpl_prot_klap, line 252
	byte[] byteResponse = cipher.doFinal(cipherResponse) // library marker tpLink.tpl_prot_klap, line 253
	return new String(byteResponse, "UTF-8") // library marker tpLink.tpl_prot_klap, line 254
} // library marker tpLink.tpl_prot_klap, line 255

// ~~~~~ end include (1081) tpLink.tpl_prot_klap ~~~~~

// Legacy XOR/UDP transport follows.
def sendUdp(command, action, baseUrl, timeout = 5) { // library marker tpLink.tpl_prot_xor_udp, line 11
	def myHubAction = new hubitat.device.HubAction( // library marker tpLink.tpl_prot_xor_udp, line 12
		command, // library marker tpLink.tpl_prot_xor_udp, line 13
		hubitat.device.Protocol.LAN, [ // library marker tpLink.tpl_prot_xor_udp, line 14
			type: hubitat.device.HubAction.Type.LAN_TYPE_UDPCLIENT, // library marker tpLink.tpl_prot_xor_udp, line 15
			destinationAddress: baseUrl, // library marker tpLink.tpl_prot_xor_udp, line 16
			encoding: hubitat.device.HubAction.Encoding.HEX_STRING, // library marker tpLink.tpl_prot_xor_udp, line 17
			ignoreResponse: false, // library marker tpLink.tpl_prot_xor_udp, line 18
			parseWarning: true, // library marker tpLink.tpl_prot_xor_udp, line 19
			timeout: timeout, // library marker tpLink.tpl_prot_xor_udp, line 20
			callback: action]) // library marker tpLink.tpl_prot_xor_udp, line 21
	try { // library marker tpLink.tpl_prot_xor_udp, line 22
		sendHubCommand(myHubAction) // library marker tpLink.tpl_prot_xor_udp, line 23
	} catch (error) { // library marker tpLink.tpl_prot_xor_udp, line 24
		log.warn "sendLanCmd: command to ${baseUrl} failed. Error = ${error}" // library marker tpLink.tpl_prot_xor_udp, line 25
		unschedule("udpTimeout") // library marker tpLink.tpl_prot_xor_udp, line 26
	} // library marker tpLink.tpl_prot_xor_udp, line 27
} // library marker tpLink.tpl_prot_xor_udp, line 28

/*	UDP Timeout is required since the parameter parseWarning does not // library marker tpLink.tpl_prot_xor_udp, line 30
	currently work for single polls. */ // library marker tpLink.tpl_prot_xor_udp, line 31
def udpTimeout(String action = "parseXorResp") { // library marker tpLink.tpl_prot_xor_udp, line 32
    switch (action) { // library marker tpLink.tpl_prot_xor_udp, line 33
        case "getXorLanData": // library marker tpLink.tpl_prot_xor_udp, line 34
            getXorLanData("udpTimeout") // library marker tpLink.tpl_prot_xor_udp, line 35
            break // library marker tpLink.tpl_prot_xor_udp, line 36

        case "quickFindXorData": // library marker tpLink.tpl_prot_xor_udp, line 38
            quickFindXorData("udpTimeout") // library marker tpLink.tpl_prot_xor_udp, line 39
            break // library marker tpLink.tpl_prot_xor_udp, line 40

        case "getSecureLanData": // library marker tpLink.tpl_prot_xor_udp, line 42
            getSecureLanData("udpTimeout") // library marker tpLink.tpl_prot_xor_udp, line 43
            break // library marker tpLink.tpl_prot_xor_udp, line 44

        case "quickFindSecureData": // library marker tpLink.tpl_prot_xor_udp, line 46
            quickFindSecureData("udpTimeout") // library marker tpLink.tpl_prot_xor_udp, line 47
            break // library marker tpLink.tpl_prot_xor_udp, line 48

        case "parseXorResp": // library marker tpLink.tpl_prot_xor_udp, line 50
            parseIotXorResp("udpTimeout") // library marker tpLink.tpl_prot_xor_udp, line 51
            break // library marker tpLink.tpl_prot_xor_udp, line 52

        case "parseIotXorChildResp": // library marker tpLink.tpl_prot_xor_udp, line 54
            parseIotXorChildResp("udpTimeout") // library marker tpLink.tpl_prot_xor_udp, line 55
            break // library marker tpLink.tpl_prot_xor_udp, line 56

        default: // library marker tpLink.tpl_prot_xor_udp, line 58
            logDebug("udpTimeout: [unsupportedAction: ${action}]") // library marker tpLink.tpl_prot_xor_udp, line 59
            atomicState.findingXor = false // library marker tpLink.tpl_prot_xor_udp, line 60
            atomicState.findingSecure = false // library marker tpLink.tpl_prot_xor_udp, line 61
            atomicState.deviceWait = false // library marker tpLink.tpl_prot_xor_udp, line 62
    } // library marker tpLink.tpl_prot_xor_udp, line 63
} // library marker tpLink.tpl_prot_xor_udp, line 64

def parseUdp(message, type) { // library marker tpLink.tpl_prot_xor_udp, line 66
	if (message.toString().contains("description")) { message = message.description } // library marker tpLink.tpl_prot_xor_udp, line 67
	def resp = parseLanMessage(message) // library marker tpLink.tpl_prot_xor_udp, line 68
	if (resp.type == "LAN_TYPE_UDPCLIENT") { // library marker tpLink.tpl_prot_xor_udp, line 69
		unschedule("udpTimeout") // library marker tpLink.tpl_prot_xor_udp, line 70
		if (device) { // library marker tpLink.tpl_prot_xor_udp, line 71
			setCommsError("OK") // library marker tpLink.tpl_prot_xor_udp, line 72
		} // library marker tpLink.tpl_prot_xor_udp, line 73
		String ip = convertHexToIP(resp.ip) // library marker tpLink.tpl_prot_xor_udp, line 74
		String port = convertHexToInt(resp.port) // library marker tpLink.tpl_prot_xor_udp, line 75
		String payload = "" // library marker tpLink.tpl_prot_xor_udp, line 76
		if (type == "xor") { // library marker tpLink.tpl_prot_xor_udp, line 77
			payload = inputXOR(resp.payload) // library marker tpLink.tpl_prot_xor_udp, line 78
			if (payload.length() >= 1023) {  // library marker tpLink.tpl_prot_xor_udp, line 79
				payload = udpStringCorrect(payload)  // library marker tpLink.tpl_prot_xor_udp, line 80
			} // library marker tpLink.tpl_prot_xor_udp, line 81
		} else { // library marker tpLink.tpl_prot_xor_udp, line 82
			byte[] payloadByte = hubitat.helper.HexUtils.hexStringToByteArray(resp.payload.drop(32)) // library marker tpLink.tpl_prot_xor_udp, line 83
			payload = new String(payloadByte) // library marker tpLink.tpl_prot_xor_udp, line 84
			if (payload.length() >= 1007) { // library marker tpLink.tpl_prot_xor_udp, line 85
				payload = udpStringCorrect(payload) // library marker tpLink.tpl_prot_xor_udp, line 86
			} // library marker tpLink.tpl_prot_xor_udp, line 87
		} // library marker tpLink.tpl_prot_xor_udp, line 88
		try { // library marker tpLink.tpl_prot_xor_udp, line 89
			Map cmdResp = new JsonSlurper().parseText(payload) // library marker tpLink.tpl_prot_xor_udp, line 90
			return [cmdResp: cmdResp, ip: ip, port:port, status: "ok"] // library marker tpLink.tpl_prot_xor_udp, line 91
		} catch (err) { // library marker tpLink.tpl_prot_xor_udp, line 92
			logWarn("parseUdp: ${err}") // library marker tpLink.tpl_prot_xor_udp, line 93
			return [status: "JsonSlurper parse error"] // library marker tpLink.tpl_prot_xor_udp, line 94
		} // library marker tpLink.tpl_prot_xor_udp, line 95
	} else { // library marker tpLink.tpl_prot_xor_udp, line 96
		logDebug("parseUdp: [error: not LAN_TYPE_UDPCLIENT, respType: ${resp.type}]") // library marker tpLink.tpl_prot_xor_udp, line 97
		return [status: "Not LAN_TYPE_UDPCLIENT"] // library marker tpLink.tpl_prot_xor_udp, line 98
	} // library marker tpLink.tpl_prot_xor_udp, line 99
} // library marker tpLink.tpl_prot_xor_udp, line 100

/*	Hubitat truncates the UDP return messages at the first response, ignoring // library marker tpLink.tpl_prot_xor_udp, line 102
	any additional responses. This attempts to recover the packet so that it // library marker tpLink.tpl_prot_xor_udp, line 103
	can be read/parsed by the system. Critical for some IOT devices. */ // library marker tpLink.tpl_prot_xor_udp, line 104
def udpStringCorrect(payloadString) { // library marker tpLink.tpl_prot_xor_udp, line 105
	if (payloadString.count("[") == payloadString.count("]")) { // library marker tpLink.tpl_prot_xor_udp, line 106
		payloadString = payloadString.substring(0, payloadString.lastIndexOf("]") + 1) // library marker tpLink.tpl_prot_xor_udp, line 107
	} else { // library marker tpLink.tpl_prot_xor_udp, line 108
		payloadString = payloadString.substring(0, payloadString.lastIndexOf("[")) // library marker tpLink.tpl_prot_xor_udp, line 109
		payloadString = payloadString.substring(0, payloadString.lastIndexOf(",")) // library marker tpLink.tpl_prot_xor_udp, line 110
	} // library marker tpLink.tpl_prot_xor_udp, line 111
	def addString = "}" * (1 + payloadString.count("{") - payloadString.count("}")) // library marker tpLink.tpl_prot_xor_udp, line 112
	payloadString += addString // library marker tpLink.tpl_prot_xor_udp, line 113
	return payloadString // library marker tpLink.tpl_prot_xor_udp, line 114
} // library marker tpLink.tpl_prot_xor_udp, line 115

private String outputXOR(String command) { // library marker tpLink.tpl_prot_xor_udp, line 117
    int key = 0xAB // library marker tpLink.tpl_prot_xor_udp, line 118
    StringBuilder encrypted = new StringBuilder() // library marker tpLink.tpl_prot_xor_udp, line 119
    command.bytes.each { byte b -> // library marker tpLink.tpl_prot_xor_udp, line 120
        int value = (b & 0xFF) ^ key // library marker tpLink.tpl_prot_xor_udp, line 121
        key = value // library marker tpLink.tpl_prot_xor_udp, line 122
        encrypted.append(String.format('%02x', value)) // library marker tpLink.tpl_prot_xor_udp, line 123
    } // library marker tpLink.tpl_prot_xor_udp, line 124
	return encrypted.toString() // library marker tpLink.tpl_prot_xor_udp, line 125
} // library marker tpLink.tpl_prot_xor_udp, line 126

private String inputXOR(String encryptedResponse) { // library marker tpLink.tpl_prot_xor_udp, line 128
    int key = 0xAB // library marker tpLink.tpl_prot_xor_udp, line 129
    StringBuilder decrypted = new StringBuilder() // library marker tpLink.tpl_prot_xor_udp, line 130

    encryptedResponse.findAll(/../).each { hexByte -> // library marker tpLink.tpl_prot_xor_udp, line 132
        int nextKey = Integer.parseInt(hexByte, 16) // library marker tpLink.tpl_prot_xor_udp, line 133
        int value = nextKey ^ key // library marker tpLink.tpl_prot_xor_udp, line 134
        key = nextKey // library marker tpLink.tpl_prot_xor_udp, line 135
        decrypted.append((char) value) // library marker tpLink.tpl_prot_xor_udp, line 136
    } // library marker tpLink.tpl_prot_xor_udp, line 137

    return decrypted.toString() // library marker tpLink.tpl_prot_xor_udp, line 139
} // library marker tpLink.tpl_prot_xor_udp, line 140

// ~~~~~ end include (1082) tpLink.tpl_prot_xor_udp ~~~~~



// -----------------------------------------------------------------------------
// Protocol discovery command builders (legacy XOR and KLAP only)
// Restored from the supplied Kasa integration communication implementation.
// -----------------------------------------------------------------------------
String xorDiscCmd() { // library marker tpLink.tpl_id_logs, line 14
    return outputXOR('{"system":{"get_sysinfo":{}}}') // library marker tpLink.tpl_id_logs, line 15
}

String secureDiscCmd() { // library marker tpLink.tpl_id_logs, line 19
    return '0200000101e51100095c11706d6f58577b22706172616d73223a7b227273615f6b6579223a222d2d2d2d2d424547494e205055424c4943204b45592d2d2d2d2d5c6e4d494942496a414e42676b71686b6947397730424151454641414f43415138414d49494243674b43415145416d684655445279687367797073467936576c4d385c6e54646154397a61586133586a3042712f4d6f484971696d586e2b736b4e48584d525a6550564134627532416257386d79744a5033445073665173795679536e355c6e6f425841674d303149674d4f46736350316258367679784d523871614b33746e466361665a4653684d79536e31752f564f2f47474f795436507459716f384e315c6e44714d77373563334b5a4952387a4c71516f744657747239543337536e50754a7051555a7055376679574b676377716e7338785a657a78734e6a6465534171765c6e3167574e75436a5356686d437931564d49514942576d616a37414c47544971596a5442376d645348562f2b614a32564467424c6d7770344c7131664c4f6a466f5c6e33737241683144744a6b537376376a624f584d51695666453873764b6877586177717661546b5658382f7a4f44592b2f64684f5374694a4e6c466556636c35585c6e4a514944415141425c6e2d2d2d2d2d454e44205055424c4943204b45592d2d2d2d2d5c6e227d7d' // library marker tpLink.tpl_id_logs, line 20
}

// ~~~~~ start include (1084) tpLink.tpl_id_logs ~~~~~
library ( // library marker tpLink.tpl_id_logs, line 1
	name: "tpl_id_logs", // library marker tpLink.tpl_id_logs, line 2
	namespace: "tpLink", // library marker tpLink.tpl_id_logs, line 3
	author: "Dave Gutheinz", // library marker tpLink.tpl_id_logs, line 4
	description: "Common identifiers and logging", // library marker tpLink.tpl_id_logs, line 5
	category: "utilities", // library marker tpLink.tpl_id_logs, line 6
	documentationLink: "" // library marker tpLink.tpl_id_logs, line 7
) // library marker tpLink.tpl_id_logs, line 8
//String nameSpace() { return "davegut" } // library marker tpLink.tpl_id_logs, line 9

//String version() { return "2.5.3" } // library marker tpLink.tpl_id_logs, line 11

/*	For XOR, the discovery is simply a device status command. */ // library marker tpLink.tpl_id_logs, line 13
byte[] getSeed(Integer size) {
    byte[] seed = new byte[size]
    new Random().nextBytes(seed)
    return seed
}

byte[] mdEncode(String hashMethod, byte[] data) {
    MessageDigest digest = MessageDigest.getInstance(hashMethod)
    digest.update(data)
    return digest.digest()
}

String encodeUtf8(String message) { // library marker tpLink.tpl_encode, line 22
    return new String(message.getBytes("UTF-8"), "UTF-8") // library marker tpLink.tpl_encode, line 23
} // library marker tpLink.tpl_encode, line 24

Integer byteArrayToInteger(byte[] bytes) { // library marker tpLink.tpl_encode, line 26
    try { // library marker tpLink.tpl_encode, line 27
        return ((bytes[0] & 0xFF) << 24) | // library marker tpLink.tpl_encode, line 28
               ((bytes[1] & 0xFF) << 16) | // library marker tpLink.tpl_encode, line 29
               ((bytes[2] & 0xFF) << 8)  | // library marker tpLink.tpl_encode, line 30
               (bytes[3] & 0xFF) // library marker tpLink.tpl_encode, line 31
    } // library marker tpLink.tpl_encode, line 32
    catch (Exception e) { // library marker tpLink.tpl_encode, line 33
        log.warn "byteArrayToInteger: [byteArr: ${bytes}, ERROR: ${e}]" // library marker tpLink.tpl_encode, line 34
        return null // library marker tpLink.tpl_encode, line 35
    } // library marker tpLink.tpl_encode, line 36
} // library marker tpLink.tpl_encode, line 37

byte[] integerToByteArray(Integer value) { // library marker tpLink.tpl_encode, line 39
    String hexValue = hubitat.helper.HexUtils.integerToHexString(value, 4) // library marker tpLink.tpl_encode, line 40
    return hubitat.helper.HexUtils.hexStringToByteArray(hexValue) // library marker tpLink.tpl_encode, line 41
} // library marker tpLink.tpl_encode, line 42

private String convertHexToIP(String hex) { // library marker tpLink.tpl_encode, line 44
    return [ // library marker tpLink.tpl_encode, line 45
        convertHexToInt(hex[0..1]), // library marker tpLink.tpl_encode, line 46
        convertHexToInt(hex[2..3]), // library marker tpLink.tpl_encode, line 47
        convertHexToInt(hex[4..5]), // library marker tpLink.tpl_encode, line 48
        convertHexToInt(hex[6..7]) // library marker tpLink.tpl_encode, line 49
    ].join(".") // library marker tpLink.tpl_encode, line 50
} // library marker tpLink.tpl_encode, line 51

private Integer convertHexToInt(String hex) { // library marker tpLink.tpl_encode, line 53
    return Integer.parseInt(hex, 16) // library marker tpLink.tpl_encode, line 54
} // library marker tpLink.tpl_encode, line 55

// ~~~~~ end include (1083) tpLink.tpl_encode ~~~~~
