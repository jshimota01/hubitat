/**
 * Kasa-TPLink Device Manager
 * Platform: Hubitat Elevation
 * Purpose: Discover and inventory supported Kasa devices over the local IP network.
 * Scope: Legacy XOR/UDP and KLAP only; no Matter, camera, vacuum, TPAP, or cloud control.
 * Author and maintainer: James Shimota
 * Version: 0.3.3
 *
 * Copyright 2026 James Shimota
 *
 * All rights reserved. This software is private-use software supplied solely
 * for the author's personal Hubitat installation.
 *
 * PRIVATE-USE LICENSE
 * Permission is granted to the copyright holder to install, execute, and modify
 * this software solely for personal use on the author's Hubitat installation.
 * No license or permission is granted to any other person to redistribute,
 * publish, sublicense, sell, commercially exploit, or otherwise distribute
 * this software or derivative works.
 *
 * ACKNOWLEDGMENT
 * The origins of this application trace to Dave G and his original TP-Link
 * Tapo and Kasa applications. This reference is offered as a thank-you and
 * acknowledgment of that foundational work.
 **/
/**
 * Purpose:
 * Discover devices in a configured inclusive IPv4 host range using local
 * Kasa XOR/UDP and KLAP discovery. KLAP credentials are used only for local
 * device authentication. No Kasa cloud service is contacted.
 *
 * Discovery is non-destructive. It does not create, remove, adopt, migrate,
 * or modify existing Hubitat devices. Existing devices are compared against
 * Hubitat devices explicitly authorized through the capability.* selector, using
 * MAC-derived DNI identity.
 *
 * Changelog:
 * v0.3.3      2026-12-03  Replaces unsupported allDevices access with the AMA-proven
 *             capability.* authorization selector and an explicit Hubitat inventory scan.
 *             Adds retained Hubitat inventory, separate refresh action, and detailed
 *             per-protocol/per-port discovery diagnostics. Corrects KLAP failure cleanup
 *             and waits for each asynchronous device interrogation to finish.
 *             Discovery remains non-destructive.
 * v0.3.2      2026-12-03  Split discovered inventory by XOR/KLAP; added automatic
 *             authorized-Hubitat-device MAC/DNI matching and an eligible-device selector
 *             with Select All/Unselect All controls. Corrected comparator return type.
 *             Discovery remains non-destructive.
 * v0.3.1      2026-12-03  Corrected KLAP digest helper resolution, byte-array
 *             construction and comparison, and handshake failure/retry handling.
 *             No discovery passes or protocol behavior changed; XOR/KLAP scan order retained.
 * v0.3.0-dev  2026-12-03  Renamed application; discovery runs only on explicit
 *             button action; persistent inventory and existing-device status
 *             comparison; removed unrelated protocol and cloud scope from project identity.
 * v0.2.3-dev  2026-12-03  Logging wrappers accept Object messages.
 * v0.2.2-dev  2026-12-03  Removed generated internal library-marker annotations.
 * v0.2.1-dev  2026-12-03  Restored XOR and secure/KLAP discovery command builders.
 * v0.2.0-dev  2026-12-03  Rebuilt app UI on app_master_template architecture.
 **/

import groovy.json.JsonOutput
import groovy.json.JsonSlurper
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

static String version() { return '0.3.3' }
def timeStamp() { return '2026/12/03' }
String nameSpace() { return 'jshimota' }

definition(
    name: 'Kasa-TPLink Device Manager',
    namespace: nameSpace(),
    author: 'James Shimota',
    description: 'Local IP discovery and inventory for supported TP-Link Kasa devices.',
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
                "<h2 style='color:#FFFFFF;margin:0;font-size:20px;font-weight:600;'>Kasa-TPLink Device Manager</h2>" +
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
            href 'discoveryPage', title: '<b>Discover and Review Devices</b>'
        }
        section('<b>Device Management</b>') {
            paragraph 'Device creation and migration are intentionally deferred until discovery and the independent drivers are validated.'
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
    String target = 'Kasa-TPLink Device Manager'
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
    logInfo "Installing Kasa-TPLink Device Manager v${version()} (${timeStamp()})"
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
    logInfo 'Kasa-TPLink Device Manager uninstalled; manager-owned child devices are retained.'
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
    if (atomicState.discoveryStatus == null) atomicState.discoveryStatus = 'NOT RUN'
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

private void logMessage(String level, Object message) {
    String key = "log${level.capitalize()}Enable"
    Boolean defaultEnabled = level in ['info', 'error', 'warn']
    if (getSettingBool(key, defaultEnabled)) {
        String renderedMessage = (message instanceof Map || message instanceof Collection) ?
            groovy.json.JsonOutput.toJson(message) : String.valueOf(message)
        log."${level}" "Kasa-TPLink Device Manager: ${renderedMessage}"
    }
}
private void logInfo(Object message) { logMessage('info', message) }
private void logError(Object message) { logMessage('error', message) }
private void logWarn(Object message) { logMessage('warn', message) }
private void logDebug(Object message) { logMessage('debug', message) }
private void logTrace(Object message) { logMessage('trace', message) }
private Boolean getSettingBool(String key, Boolean fallback = false) {
    def value = settings[key]
    if (value == null) return fallback
    if (value instanceof Boolean) return value
    return value.toString().toBoolean()
}

// KLAP credential hash. No credential-character filtering is applied.
void createSecureCreds() {
    String encUsername = kasaDigestBytes('SHA-1', userName.getBytes('UTF-8')).encodeHex().encodeAsBase64().toString()
    app.updateSetting('encUsername', [type: 'string', value: encUsername])
    String encPassword = userPassword.trim().getBytes('UTF-8').encodeBase64().toString()
    app.updateSetting('encPassword', [type: 'string', value: encPassword])
    app.updateSetting('localHash', [type: 'string', value: genKlapLocalHash(userName, userPassword)])
    app.updateSetting('altLocalHash', [type: 'string', value: genKlapLocalHash('test@tp-link.net', 'test')])
}
String genKlapLocalHash(name, password) {
    byte[] userHashByte = kasaDigestBytes('SHA-1', encodeUtf8(name).getBytes('UTF-8'))
    byte[] passwordHashByte = kasaDigestBytes('SHA-1', encodeUtf8(password.trim()).getBytes('UTF-8'))
    return kasaDigestBytes('SHA-256', combineByteArrays([userHashByte, passwordHashByte])).encodeBase64().toString()
}

// -----------------------------------------------------------------------------
// Discovery results and child-device management
// -----------------------------------------------------------------------------
def discoveryPage() {
    List rows = buildDiscoveredRows()
    List xorRows = rows.findAll { (it.protocol ?: '').equalsIgnoreCase('xor') }
    List klapRows = rows.findAll { (it.protocol ?: '').equalsIgnoreCase('klap') }
    List availableRows = rows.findAll { it.status == 'AVAILABLE' }
    List installedRows = rows.findAll { it.status == 'ALREADY INSTALLED' }
    Integer unsupportedCount = rows.count { it.status == 'UNSUPPORTED' }
    Integer identityFailureCount = rows.count { it.status in ['IDENTITY CHECK FAILED', 'IDENTITY UNVERIFIED'] }
    Map addOptions = [:]
    availableRows.each { row ->
        addOptions[row.dni] = "${row.alias} | ${row.model} | ${row.ip} | ${row.protocol.toUpperCase()}"
    }
    List selected = selectedAddDeviceIds().findAll { addOptions.containsKey(it) }
    List hubRows = (state.hubitatInventory instanceof List) ? state.hubitatInventory : []

    return dynamicPage(name: 'discoveryPage', title: 'Discovery & Inventory', nextPage: 'mainPage', install: false) {
        section('<b>1. Hubitat Device Inventory</b>') {
            paragraph "Select the existing Kasa/TP-Link device records below. This is Hubitat's explicit app-access grant, using the same capability.* selector pattern proven in AMA. It can include devices created by this manager or by Dave Gutheinz's Kasa and Tapo integrations."
            input name: 'hubitatDevicesToScan', type: 'capability.*', title: 'Hubitat devices to inspect (select all relevant Kasa/TP-Link devices)', multiple: true, required: false, submitOnChange: true
            input name: 'btnScanHubitatDevices', type: 'button', title: 'Discover Hubitat Known Kasa/TP-Link Devices'
            paragraph "Last Hubitat scan: ${state.hubitatInventoryScanAt ?: 'Never'} | ${state.hubitatInventoryStatus ?: 'NOT RUN'} | ${hubRows.size()} device(s) recorded"
            if (state.hubitatInventoryError) paragraph "<div style='color:#B03A2E;'>Last scan error: ${state.hubitatInventoryError}</div>"
            if (!hubRows) {
                paragraph 'No Hubitat inventory has been recorded yet. Select the existing Kasa/TP-Link device records and run the Hubitat scan.'
            } else {
                hubRows.each { row ->
                    String line = "${row.displayName} | Driver: ${row.driverType ?: 'Unknown'} | DNI: ${row.dni ?: 'Unavailable'}"
                    if (row.mac) line += " | MAC: ${row.mac}"
                    if (row.ip) line += " | IP: ${row.ip}"
                    if (row.model) line += " | Model: ${row.model}"
                    if (row.firmware) line += " | Firmware: ${row.firmware}"
                    paragraph line
                }
            }
            paragraph 'The app can inspect only devices explicitly selected in this permission selector. Hubitat does not expose a supported unrestricted all-device enumeration to this user app. The displayed driver name/namespace and device metadata identify the integration implementation; Hubitat does not expose a dependable owning-parent-app name through this selector.'
        }
        section('<b>2. Kasa Devices on the Network</b>') {
            paragraph scanRangeLabel()
            paragraph 'Protocol passes: legacy XOR UDP (configured port, default 9999); secure Kasa discovery UDP 20002 and 20004 followed by KLAP authentication and local device-information query.'
            paragraph "Discovery state: ${atomicState.discoveryStatus ?: 'NOT RUN'}"
            if (atomicState.discoveryCompletedAt) paragraph "Last network scan: ${atomicState.discoveryCompletedAt}"
            paragraph "${rows.size()} device(s) discovered | ${availableRows.size()} available to add | ${installedRows.size()} already in Hubitat | ${unsupportedCount} unsupported | ${identityFailureCount} identity checks incomplete"
            paragraph "Last protocol diagnostics: ${atomicState.lastDiscoveryDiagnostics ?: 'Not available yet'}"
            input name: 'btnStartDiscovery', type: 'button', title: (atomicState.discoveryStatus == 'SCANNING' ? 'Discovery Running' : 'Discover Devices on the Network')
        }
        section('<b>Devices Already Installed in Hubitat</b>') {
            if (!installedRows) paragraph 'No discovered devices currently match a scanned Hubitat device.'
            else installedRows.each { row ->
                String line = "${row.alias} | ${row.model} | ${row.ip} | ${row.protocol.toUpperCase()} | ALREADY INSTALLED"
                if (row.existingName) line += " | Hubitat: ${row.existingName}"
                paragraph "<div style='color:#888888;'>${line}</div>"
            }
            paragraph 'Installed devices are shown for reference and excluded from the add selector. They are not changed.'
        }
        section('<b>Add Discovered Devices to Hubitat</b>') {
            if (!availableRows) paragraph 'No currently eligible devices are available to add.'
            else {
                paragraph "${availableRows.size()} device(s) are eligible. Select devices below; installed and unsupported devices cannot be selected."
                input name: 'selectedAddDevices', type: 'enum', title: 'Devices to add', options: addOptions, multiple: true, required: false, submitOnChange: true
                input name: 'btnSelectAllAvailable', type: 'button', title: 'Select All Available'
                input name: 'btnUnselectAllAvailable', type: 'button', title: 'Unselect All'
                paragraph "${selected.size()} of ${availableRows.size()} eligible device(s) selected."
            }
        }
        section('<b>Discovered Device Inventory — XOR</b>') {
            if (!xorRows) paragraph 'No XOR devices discovered.'
            else xorRows.each { row -> paragraph inventoryRowText(row) }
        }
        section('<b>Discovered Device Inventory — KLAP</b>') {
            if (!klapRows) paragraph 'No KLAP devices discovered.'
            else klapRows.each { row -> paragraph inventoryRowText(row) }
        }
    }
}

private List buildDiscoveredRows() {
    Map allFound = [:]
    allFound.putAll(atomicState.iotDevices ?: [:])
    allFound.putAll(atomicState.smartDevices ?: [:])
    List hubDevices = getHubitatDeviceInventory()
    return allFound.collect { dni, data ->
        Map d = new LinkedHashMap(data ?: [:])
        Boolean supported = isSupportedForManager(d)
        Map match = hubDevices == null ? null : findExistingDevice(dni.toString(), d, hubDevices)
        String hasMac = normalizeDeviceId(d.mac ?: d.dni ?: dni)
        String status = (hubDevices == null) ? 'IDENTITY CHECK FAILED' : (!hasMac ? 'IDENTITY UNVERIFIED' : (match ? 'ALREADY INSTALLED' : (!supported ? 'UNSUPPORTED' : 'AVAILABLE')))
        String protocol = (d.protocol ?: 'unknown').toString()
        [dni: dni.toString(), data: d, alias: (d.alias ?: 'Unnamed Kasa device').toString(),
         model: (d.model ?: d.type ?: 'Unknown model').toString(),
         ip: extractIp(d.baseUrl ?: d.devIp ?: d.deviceIP) ?: 'Unknown IP',
         protocol: protocol, status: status, existingName: match?.displayName]
    }.sort { a, b ->
        Integer protocolCompare = a.protocol.toString().compareToIgnoreCase(b.protocol.toString())
        protocolCompare != 0 ? protocolCompare : ipSortValue(a.ip) <=> ipSortValue(b.ip)
    }
}

private List getHubitatDeviceInventory() {
    if (!(state.hubitatInventory instanceof List) || !state.hubitatInventoryScanAt || !state.hubitatInventory) return null
    return state.hubitatInventory
}

private Map findExistingDevice(String dni, Map discovered, List hubDevices) {
    String discoveredMac = normalizeDeviceId(discovered.mac ?: discovered.dni ?: dni)
    String discoveredDni = normalizeDeviceId(dni)
    for (def dev : (hubDevices ?: [])) {
        String candidateDni = normalizeDeviceId(dev.dni)
        String candidateMac = normalizeDeviceId(dev.mac)
        Boolean macMatch = (discoveredMac && (candidateDni == discoveredMac || candidateMac == discoveredMac)) ||
                           (discoveredDni && (candidateDni == discoveredDni || candidateMac == discoveredDni))
        if (macMatch) return [displayName: dev.displayName, deviceNetworkId: dev.dni]
    }
    return null
}

private String safeDataValue(dev, String key) {
    try { return dev.getDataValue(key)?.toString() } catch (ignored) { return null }
}

void scanHubitatDevices() {
    Collection selectedDevices = settings.hubitatDevicesToScan instanceof Collection ? settings.hubitatDevicesToScan : []
    List scanDevices = []
    Map uniqueDevices = [:]
    selectedDevices.each { dev ->
        try { uniqueDevices[dev.id?.toString() ?: dev.deviceNetworkId?.toString()] = dev } catch (ignored) { }
    }
    getChildDevices().each { dev ->
        try { uniqueDevices[dev.id?.toString() ?: dev.deviceNetworkId?.toString()] = dev } catch (ignored) { }
    }
    scanDevices.addAll(uniqueDevices.values())
    List inventory = []
    List errors = []
    scanDevices.each { dev ->
        try {
            String dni = dev.deviceNetworkId?.toString()
            String displayName = (dev.label ?: dev.name ?: "Hubitat Device ${dev.id}").toString()
            String driverType = (dev.typeName ?: 'Unknown Driver').toString()
            String namespace = safeDataValue(dev, 'namespace') ?: safeDataValue(dev, 'driverNamespace')
            String mac = safeDataValue(dev, 'mac')
            String ip = safeDataValue(dev, 'deviceIP') ?: safeDataValue(dev, 'ip')
            String model = safeDataValue(dev, 'model') ?: safeDataValue(dev, 'MODEL')
            String firmware = safeDataValue(dev, 'firmwareVersion') ?: safeDataValue(dev, 'firmware') ?: safeDataValue(dev, 'softwareVersion')
            if (!ip) ip = extractIp(dni)
            inventory << [deviceId: dev.id?.toString(), displayName: displayName, name: dev.name?.toString(),
                          label: dev.label?.toString(), driverType: driverType, namespace: namespace,
                          dni: dni, mac: mac, ip: extractIp(ip), manufacturer: safeDataValue(dev, 'manufacturer'),
                          model: model, firmware: firmware]
        } catch (err) {
            errors << "${dev?.displayName ?: 'Unknown device'}: ${err.class.simpleName}: ${err.message}"
        }
    }
    inventory = inventory.sort { a, b ->
        String an = (a.displayName ?: '').toString().toLowerCase()
        String bn = (b.displayName ?: '').toString().toLowerCase()
        an <=> bn
    }
    state.hubitatInventory = inventory
    state.hubitatInventoryScanAt = new Date().format('yyyy-MM-dd HH:mm:ss z', location.timeZone ?: TimeZone.getDefault())
    state.hubitatInventoryStatus = errors ? 'PARTIAL' : 'COMPLETE'
    state.hubitatInventoryError = errors ? errors.join(' | ') : null
    logInfo "Hubitat inventory scan completed: ${inventory.size()} authorized/manager-owned device(s), ${errors.size()} error(s)."
}

private List selectedAddDeviceIds() {
    def selected = settings.selectedAddDevices
    if (selected == null) return []
    return (selected instanceof List ? selected : [selected]).collect { it.toString() }
}

private String inventoryRowText(Map row) {
    String verification = (row.data?.localVerified == true ? 'LOCAL VERIFIED' : 'NOT YET VERIFIED')
    String detail = "${row.alias} | ${row.model} | ${row.ip} | ${row.protocol.toUpperCase()} | ${row.status} | ${verification}"
    if (row.existingName) detail += " | Hubitat: ${row.existingName}"
    return row.status == 'ALREADY INSTALLED' ? "<span style='color:#888888;'>${detail}</span>" : detail
}

private String ipSortValue(Object value) {
    String ip = extractIp(value)
    if (!ip) return '999.999.999.999'
    return ip.split('\\.').collect { String octet -> octet.padLeft(3, '0') }.join('.')
}

private String normalizeDeviceId(Object value) {
    if (value == null) return ''
    def matcher = (value.toString().toUpperCase() =~ /[0-9A-F]{12}/)
    return matcher.find() ? matcher.group() : ''
}

private Map findExistingDevice(String dni, Map discovered, List hubDevices) {
    String discoveredMac = normalizeDeviceId(discovered.mac ?: discovered.dni ?: dni)
    if (!discoveredMac || discoveredMac.length() != 12) return null

    for (def dev : (hubDevices ?: [])) {
        List ids = [dev.deviceNetworkId, dev.getDataValue('mac'), dev.getDataValue('deviceId'), dev.getDataValue('device_id')]
        Boolean macMatch = ids.any { Object candidate ->
            String normalized = normalizeDeviceId(candidate)
            normalized && normalized.length() == 12 && normalized == discoveredMac
        }
        if (macMatch) return [displayName: dev.displayName, deviceNetworkId: dev.deviceNetworkId]
    }
    return null
}

private String extractIp(Object value) {
    if (value == null) return ''
    def m = (value.toString() =~ /(?<![0-9])(?:[0-9]{1,3}\.){3}[0-9]{1,3}(?![0-9])/)
    return m.find() ? m.group() : ''
}

void startDiscovery() {
    if (!validateScanRange()) {
        atomicState.discoveryStatus = 'INVALID RANGE'
        logError 'Discovery cancelled: invalid subnet or host range.'
        return
    }
    atomicState.iotDevices = [:]
    atomicState.smartDevices = [:]
    atomicState.discoveryStatus = 'SCANNING'
    atomicState.discoveryCompletedAt = null
    state.segArray = [settings.lanSegment.toString().trim()]
    state.portArray = (settings.ports ?: '9999').toString().split(',').collect { it.trim() }.findAll { it }
    atomicState.discoveryRunStartedAt = new Date().format('yyyy-MM-dd HH:mm:ss z', location.timeZone ?: TimeZone.getDefault())
    atomicState.lastDiscoveryDiagnostics = 'Running'
    logInfo "Starting explicit discovery for ${scanRangeLabel()} | XOR ports=${state.portArray} | KLAP credentials configured=${(userName && userPassword) ? 'YES' : 'NO'} | KLAP ports=20002,20004"
    try {
        pollForDevices('find', 10)
        atomicState.discoveryStatus = 'COMPLETE'
        atomicState.discoveryCompletedAt = new Date().format('yyyy-MM-dd HH:mm:ss z', location.timeZone ?: TimeZone.getDefault())
        List xorSummary = (atomicState.iotDevices ?: [:]).collect { id, data -> "${extractIp(data.baseUrl) ?: 'IP?'}:${data.model ?: data.type ?: 'model?'}:${data.mac ?: id}" }.sort()
        List klapSummary = (atomicState.smartDevices ?: [:]).collect { id, data -> "${extractIp(data.baseUrl) ?: 'IP?'}:${data.model ?: data.type ?: 'model?'}:${id}" }.sort()
        atomicState.lastDiscoveryDiagnostics = "XOR=${xorSummary.size()} [${xorSummary.join('; ')}]; KLAP=${klapSummary.size()} [${klapSummary.join('; ')}]; credentials=${(userName && userPassword) ? 'configured' : 'missing'}"
        logInfo "Discovery completed. XOR=${xorSummary.size()} [${xorSummary.join('; ')}] | KLAP=${klapSummary.size()} [${klapSummary.join('; ')}]"
    } catch (err) {
        atomicState.discoveryStatus = 'ERROR'
        logError "Discovery failed: ${err}"
    }
}

def deviceManagementPage() {
    Map children = [:]
    getChildDevices().each { child -> children[child.deviceNetworkId] = "${child.displayName} | ${child.deviceNetworkId}" }
    return dynamicPage(name: 'deviceManagementPage', title: 'Device Management', nextPage: 'mainPage', install: false) {
        section('<b>Kasa-TPLink Device Manager Child Devices</b>') {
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
    if (buttonName == 'btnStartDiscovery') startDiscovery()
    if (buttonName == 'btnScanHubitatDevices') scanHubitatDevices()
    if (buttonName == 'btnRemoveSelected') removeDevices()
    if (buttonName == 'btnSelectAllAvailable') {
        List ids = buildDiscoveredRows().findAll { it.status == 'AVAILABLE' }.collect { it.dni }
        app.updateSetting('selectedAddDevices', [type: 'enum', value: ids])
    }
    if (buttonName == 'btnUnselectAllAvailable') {
        app.removeSetting('selectedAddDevices')
    }
}


private String childDniFor(String sourceDni) { return "TPKASA-${sourceDni}" }

private Boolean isSupportedForManager(Map data) {
    String protocol = (data.protocol ?: '').toString().toLowerCase()
    String model = (data.model ?: '').toString().toUpperCase()
    if (protocol == 'xor') return model.contains('KS200')
    if (protocol == 'klap') return model.contains('HS220') || model.contains('KS220') || (model.contains('SMART.KASASWITCH') && data.type == 'Dimming Switch')
    return false
}

// Parent data accessors retained for the later independent driver integration.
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
    return [status: 'local-only configuration', managedChildren: getChildDevices().size()]
}

Map tpLinkCheckForDevices(Integer timeout = 5) {
    return [status: 'discovery must be initiated from the explicit Discover Devices button']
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
        Integer beforeCount = (atomicState.iotDevices ?: [:]).size()
        logInfo "XOR scan starting: UDP port=${port}; target range=${scanRangeLabel()}"
		atomicState.findingXor = true
		findDevices(xorAction, xorDiscCmd(), port, timeout)
		if (type == "poll") {
			def await = waitForXorFind(20)
		} else {
			def await = waitForXorFind(45)
		}
        logInfo "XOR scan finished: UDP port=${port}; new/retained identities=${(atomicState.iotDevices ?: [:]).size()} (before=${beforeCount})"
	}
    // KLAP devices
	if (userName && userPassword) {
        logInfo "KLAP discovery enabled: scanning UDP discovery ports 20002 and 20004 with local account authentication."
        atomicState.findingSecure = true
        findDevices(secureAction, secureDiscCmd(), 20002, timeout)
		if (type == "poll") {
			def await = waitForSecureFind(20)
		} else {
			def await = waitForSecureFind(60)
		}
        waitForPendingDeviceWork(60)
        logInfo "KLAP port 20002 phase finished: ${ (atomicState.smartDevices ?: [:]).size() } authenticated/queried device(s) stored."
		pauseExecution(2000)
        atomicState.findingSecure = true
        logInfo "KLAP scan starting: UDP port=20004"
        findDevices(secureAction, secureDiscCmd(), 20004, timeout)
		if (type == "poll") {
			def await = waitForSecureFind(20)
		} else {
			def await = waitForSecureFind(60)
		}
        waitForPendingDeviceWork(60)
        logInfo "KLAP port 20004 phase finished: ${ (atomicState.smartDevices ?: [:]).size() } authenticated/queried device(s) stored."
		pauseExecution(2000)
	} else {
        logWarn "KLAP discovery SKIPPED: Kasa account username/password are not both configured in this app."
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
		logInfo("findDevices: sending one discovery request to ${deviceIPs.size()} target IPs (${pollSegment}.${settings.lowIP ?: 20}-${settings.highIP ?: 69}) on UDP port ${port}; callback=${action}.")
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
    updatedData.discoveryStatus = updatedData.discoveryStatus ?: 'discovered'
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
    logInfo("Discovery data stored: protocol=${protocol}, ip=${extractIp(updatedData.baseUrl) ?: 'unknown'}, alias=${updatedData.alias ?: 'unknown'}, model=${updatedData.model ?: updatedData.type ?: 'unknown'}, MAC/DNI=${updatedData.mac ?: dni}")
}

def nullParse(resp) { }

Boolean waitForDevData(Integer secs) {
    // Serialize asynchronous KLAP handshakes and device-information queries.
    Integer intervals = 2 * secs
    for (int i = 0; i < intervals; i++) {
        if (atomicState.deviceWait == false) return true
        pauseExecution(500)
    }
    logWarn "Device interrogation did not complete within ${secs} seconds."
    return atomicState.deviceWait == false
}

private Boolean waitForPendingDeviceWork(Integer seconds = 60) {
    Integer intervals = seconds * 2
    for (int i = 0; i < intervals; i++) {
        if (atomicState.deviceWait == false) return true
        pauseExecution(500)
    }
    if (atomicState.deviceWait == true) logWarn "Timed out waiting for asynchronous KLAP device interrogation after ${seconds} seconds."
    return atomicState.deviceWait != true
}

void getXorLanData(response) {
	unschedule("udpTimeout")
	Map logData = [method: "getXorLanData"]
	if (response == "udpTimeout") {
		logData << [response: "udpTimeout", warning: "No XOR discovery responses received on this port"]
        logWarn "XOR UDP discovery callback: timeout/no response."
	} else {
		logData << [responses: response.size()]
        logInfo "XOR UDP discovery callback received ${response instanceof Collection ? response.size() : 1} response(s)."
		if (response instanceof Map) {
			atomicState.deviceWait = true
			getXorDiscData(response)
			waitForDevData(5)
		} else {
			response.each {
				atomicState.deviceWait = true
				getXorDiscData(it)
				waitForDevData(5)
			}
		}
	}
	atomicState.findingXor = false
	logInfo(logData)
}

void getXorDiscData(response) {
	Map discData = parseUdp(response, "xor")
	if (discData.status == "ok") {
		String baseUrl = "${discData.ip}:${discData.port}"
		getIotDeviceData(discData.cmdResp, baseUrl, "xor")
	} else {
		atomicState.deviceWait = false
		Map logData = [ method  : "getXorDiscData", status  : "errorInParseUDP",
					   discData: discData]
        logDebug(logData)
    }
}

void getIotDeviceData(cmdResp, baseUrl, protocol) {
	Map sysInfo = cmdResp?.system?.get_sysinfo
	if (!sysInfo) {
		atomicState.deviceWait = false
		logDebug("getIotDeviceData: [status: missingSysInfo]")
		return
	}
	cmdResp = sysInfo
	def dni
	Map logData = [method: "getIotDeviceData", protocol: protocol, ip: extractIp(baseUrl), port: baseUrl?.toString()?.tokenize(':')?.last()]
	if (cmdResp.mic_mac) {
		dni = cmdResp.mic_mac
	} else if (cmdResp.mac) {
		dni = cmdResp.mac.replace(/:/, "")
	} else {
		logData << [alias: cmdResp.alias, cmdResp: cmdResp,
					status: "Failed to add. DNI Not found in response"]
		logDebug(logData)
		atomicState.deviceWait = false
		return
	}
	//	Design to preclude unnecessary processing and also device protocol
	//	ping-pong. For IOT devices, if it has already been found on this
	//	application session, do not add.
	if (atomicState.iotDevices?.containsKey(dni) && getChildDevice(childDniFor(dni))) { // manager-owned child
		logData << [alias: cmdResp.alias, status: "aready in state.iotDevices. Ignored."]
		logInfo(logData)
		atomicState.deviceWait = false
		return
	}
	def kasaType = cmdResp.type
	if (cmdResp.mic_type) { kasaType = cmdResp.mic_type }
	Map device = [api: "iot", baseUrl: baseUrl, model: cmdResp.model, protocol: protocol, mac: cmdResp.mac, dni: dni, manufacturer: "kasa", localVerified: true]
	switch(kasaType) {
		case "IOT.SMARTPLUGSWITCH":
			def type = "Plug Switch"
			if (cmdResp.children) {
				//	if any of the children are installed as legacy, children are added
				//	to devices as devices (vice not installed except the parent)
				def isInstalled = false
				cmdResp.children.each {
					def id = it.id[-2..-1]
					def child = getChildDevice(childDniFor(dni + id)) // manager-owned child
					if (getChildDevice(childDniFor(dni + id))) { isInstalled = true } // manager-owned child
				}
				if (!isInstalled) {
					device << [type: "Parent", alias: cmdResp.alias, deviceId: cmdResp.deviceId]
					device << [hasLed: true]
					addDeviceData(dni, device)
				} else {
					//	In case not all children for the installed device are installed.
					//	plus updated child data for those installed.
					if(cmdResp.led_off) { device << [hasLed: true] }
					if (cmdResp.feature == "TIM:ENE") { device << [isEm : true] }
					cmdResp.children.each {
						Map childDevice = [:]
						childDevice.putAll(device ?: [:])
						def id = it.id[-2..-1]
						def deviceId = cmdResp.deviceId + id
						def alias = it.alias
						def childDni = dni + id
						childDevice << [plugNo: id, deviceId: deviceId, alias: alias, type: type]
						addDeviceData(childDni, childDevice)
					}
				}
			} else {
				if(cmdResp.led_off) { device << [hasLed: true] }
				if (cmdResp.feature == "TIM:ENE") { device << [isEm : true] }
				if (cmdResp.brightness) {
					type = "Dimming Switch"
				}
				device << [type: type, alias: cmdResp.alias, deviceId: cmdResp.deviceId]
				addDeviceData(dni, device)
			}
			break
		case "IOT.SMARTBULB":
			def descr = cmdResp.description
			def isCt = cmdResp.is_variable_color_temp
			def isColor = cmdResp.is_color
			if (descr.contains("Light Strip")) {
				type = "Light Strip"
				device << [ctLow: 2700, ctHigh: 6500]
			} else {
				if (isCt == 0 && isColor == 0) {
					type = "Mono Bulb"
				} else if (isCt == 1 && isColor == 0) {
						device << [ctLow: 2700, ctHigh: 6500]
					type = "CT Bulb"
				} else if (isCt ==1 && isColor == 1) {
					device << [ctLow: 2700, ctHigh: 6500]
					type = "Color Bulb"
				}
			}
			device << [isEm: true, type: type, alias: cmdResp.alias,
					   deviceId: cmdResp.deviceId]
				addDeviceData(dni, device)
			break
		default:
			atomicState.deviceWait = false
			logData << [ "${cmdResp.alias}": "kasaType ${kasaType} is not supported" ]
			logDebug(logData)
			break
	}
	logDebug(logData)
}

void quickFindXorData(response) {
	unschedule("udpTimeout")
	atomicState.findingXor = false
	Map logData = [method: "quickFindXorData"]
	if (response == "udpTimeout") {
		logData << [response: "udpTimeout", status: "No devices found"]
	} else {
		def foundDevs = 0
		if (response instanceof Map) {
			foundDevs += 1
			def respData = parseUdp(response, "xor")
			updateXorChild(respData)
		} else {
   			 response.each {
        		foundDevs += 1
        		Map respData = parseUdp(it, "xor")
        		updateXorChild(respData)
    		}
		}
		logData << [devicesFound: foundDevs, status: "allSentToParse"]
	}
	logInfo(logData)
}

void updateXorChild(respData) {
	if (respData.status == "ok") {
		Map sysInfo = respData?.cmdResp?.system?.get_sysinfo
		if (!sysInfo) {
			logDebug("updateXorChild: [status: missingSysInfo]")
			return
		}
		String dni = sysInfo.mic_mac
		if (sysInfo.mac) { dni = sysInfo.mac.replace(/:/, "") }
		String baseUrl = "${respData.ip}:${respData.port}"
		Map devData = [protocol: "xor", baseUrl: baseUrl, version: version()]
		def child = getChildDevice(childDniFor(dni)) // manager-owned child
		if (child) { child.updateDeviceData(devData) }
	} else {
		logDebug("updateXorChild: [error: not LAN_TYPE_UDPCLIENT]")
	}
}

void getSecureLanData(response) {
	unschedule("udpTimeout")
	Map logData = [method: "getSecureLanData"]
	if (response == "udpTimeout") {
		logData << [response: "udpTimeout", warning: "No KLAP discovery responses received on this port"]
        logWarn "KLAP UDP discovery callback: timeout/no response."
	} else {
		logData << [responses: response.size()]
        logInfo "KLAP UDP discovery callback received ${response instanceof Collection ? response.size() : 1} response(s)."
		if (response instanceof Map) {
            atomicState.deviceWait = true
            getSecureDiscData(response)
            waitForDevData(30)
		} else {
            Boolean abortRemaining = false
			response.each { packet ->
                if (!abortRemaining) {
                    atomicState.deviceWait = true
                    getSecureDiscData(packet)
                    if (!waitForDevData(30)) {
                        abortRemaining = true
                        logWarn 'Stopping this KLAP response batch because a device interrogation did not complete before the 30-second per-device limit.'
                    }
                }
			}
		}
	}
	atomicState.findingSecure = false
	logInfo(logData)
}

void getSecureDiscData(response) {
	Map discData = parseUdp(response, "secure")
	logDebug "getSecureDiscData(discData): $discData"
	if (discData.status == "ok") {
		Map payload = discData?.cmdResp?.result
		Map encryptScheme = payload?.mgt_encrypt_schm
		if (!payload?.mac || !payload?.device_type
			|| !encryptScheme?.encrypt_type || !encryptScheme?.http_port) {
			atomicState.deviceWait = false
			logDebug("getSecureDiscData: " +
				"[status: invalidDiscoveryPayload, " +
				"ip: ${discData?.ip}, payload: ${payload}]")
			return
		}
		String model = payload.device_model
		String protocol = payload.mgt_encrypt_schm.encrypt_type.toLowerCase()
		String devType = payload.device_type
		String dni = payload.mac.replaceAll("-", "")
        logInfo "KLAP discovery payload: ip=${discData.ip}, mac=${dni}, model=${model}, deviceType=${devType}, protocol=${protocol}, httpPort=${encryptScheme.http_port}"

        // Only KLAP is accepted. Other secure protocol identifiers are ignored.

		Map logData =[method: "getSecureDiscData", devType: devType, model: model,
					  dni: dni, protocol: protocol]
        List supTypes = ["SMART.KASAPLUG", "SMART.KASASWITCH", "SMART.KASABULB"]
		if (!supTypes.contains(devType)) {
			logData << [status: "Ignored. Unsupported device."]
			logInfo(logData)
			atomicState.deviceWait = false
		} else if (atomicState.iotDevices?.containsKey(dni)
				   && getChildDevice(childDniFor(dni))) { // manager-owned child
			//	Design to preclude unnecessary processing and also device protocol
			//	ping-pong. For Smart devices, if it has already been found on this
			//	application session, do not add.
			logData << [status: "Ignored! Found in iotDevices and already installed."]
			logInfo(logData)
			atomicState.deviceWait = false
		} else if (atomicState.smartDevices?.containsKey(dni)) {
			logData << [status: "Ignored. Aready in state.smartDevices."]
			logInfo(logData)
			atomicState.deviceWait = false
		} else {
			Map devData = [:]
			def api = "smart"
			if (devType.contains("IOT")) { api = "iot" }
			String httpPort = payload.mgt_encrypt_schm.http_port
			String httpStr = "http://"
			String httpPath = "/app"
			if (payload.mgt_encrypt_schm.is_support_https) { httpStr = "https://" }
			String baseUrl = httpStr + discData.ip + ":" + httpPort + httpPath
			devData << [type: devType, model: model, baseUrl: baseUrl, dni: dni,
						api: api, protocol: protocol]
//	CHANGE devData.protocol to simply protocol.  See protocol def above.
//			if (devData.protocol == "klap") {
            if (protocol == "klap") {
                klapHandshake(baseUrl, localHash, devData)
            } else {
                atomicState.deviceWait = false
                logInfo("Ignoring unsupported secure protocol ${protocol}; this manager supports KLAP only.")
            }
		}
	} else {
		atomicState.deviceWait = false
		Map logData = [method: "getSecureDiscData", status: "errorInParseUDP", discData: discData]
        logWarn "KLAP discovery response rejected during UDP/JSON parsing: ${discData.status ?: 'unknown parse failure'}"
		logDebug(logData)
	}
}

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
        device << [type: type, alias: alias, hasLed: comps.any { it.id == 'led' }, gradOnOff: comps.any { it.id == 'on_off_gradually' }, localVerified: true]
        addDeviceData(devData.dni, device)
    } else {
        device << [type: type, alias: alias, localVerified: true, discoveryStatus: 'unsupported']
        addDeviceData(devData.dni, device)
        logInfo("Recorded unsupported Kasa capability set: ${devData.model}, type=${type}")
    }
    logDebug(logData + [model: devData.model, alias: alias, protocol: devData.protocol, type: type])
}

void quickFindSecureData(response) {
	unschedule("udpTimeout")
	atomicState.findingSecure = false
	Map logData = [method: "quickFindSecureData"]
	if (response == "udpTimeout") {
		logData << [response: "udpTimeout", status: "No devices found"]
	} else {
		def foundDevs = 0
		if (response instanceof Map) {
			foundDevs += 1
			def respData = parseUdp(response, "smart")
			updateSecureChild(respData)
		} else {
			response.each {
				foundDevs +=1
				def respData = parseUdp(it, "smart")
				updateSecureChild(respData)
			}
		}
		logData << [devicesFound: foundDevs, status: "allSentToParse"]
	}
	logInfo(logData)
}

void updateSecureChild(respData) {
	if (respData.status == "ok") {
		if (respData.status != "ok") {
			logDebug("updateSecureChild: [error: not LAN_TYPE_UDPCLIENT]")
			return
		}
		Map payload = respData?.cmdResp?.result
		Map encryptScheme = payload?.mgt_encrypt_schm
		if (!payload?.mac || !encryptScheme?.encrypt_type
			|| !encryptScheme?.http_port) {
			logDebug("updateSecureChild: [status: invalidDiscoveryPayload]")
			return
		}
		String protocol = encryptScheme.encrypt_type.toLowerCase()
		String httpPort = payload.mgt_encrypt_schm.http_port
		String httpStr = "http://"
		String httpPath = "/app"
		if (payload.mgt_encrypt_schm.is_support_https) { httpStr = "https://" }
		String baseUrl = httpStr + respData.ip + ":" + httpPort + httpPath
		Map deviceData = [protocol: protocol, baseUrl: baseUrl]
		String dni = payload.mac.replaceAll("-", "")
		def child = getChildDevice(childDniFor(dni)) // manager-owned child DNI
		if (child) { child.updateDeviceData() } // manager parent inventory remains authoritative
	} else {
		logDebug("updateSecureChild: [error: not LAN_TYPE_UDPCLIENT]")
	}
}

Map getDataCmd(api) {
	Map cmdBody = [:]
	if (api == "iot") {
		cmdBody = [system: [get_sysinfo:[]]]
	} else {
		List requests = [[method: "get_device_info"], [method: "component_nego"]]
		cmdBody = [method: "multipleRequest", params: [requests: requests]]
	}
	return cmdBody
}

//	===== get KLAP Protocol Data =====
void sendKlapDataCmd(devData) {
	Map reqParams = [timeout: 10, headers: ["Cookie": devData.cookie]]
	def seqNo = devData.seqNo + 1
	String cmdBodyJson = new groovy.json.JsonBuilder(getDataCmd(devData.api)).toString()
	Map encryptedData = klapEncrypt(cmdBodyJson.getBytes(), devData.encKey,
									devData.encIv, devData.encSig, seqNo)
	reqParams << [
		uri: "${devData.baseUrl}/request?seq=${encryptedData.seqNumber}",
		body: encryptedData.cipherData,
		timeout:10,
		contentType: "application/octet-stream",
		requestContentType: "application/octet-stream"]
	asynchttpPost("parseKlapResp", reqParams, devData)
}

void parseKlapResp(resp, devData) {
	Map logData = [method: "parseKlapResp", ip: devData.baseUrl, model: devData.model]
	if (resp.status == 200) {
		Map cmdResp = [:]
		try {
			byte[] cipherResponse = resp.data.decodeBase64()[32..-1]
			def clearResp = klapDecrypt(cipherResponse,devData.encKey,
									devData.encIv, devData.seqNo + 1)
			cmdResp =  new JsonSlurper().parseText(clearResp)
			logData << [status: "OK"]
		} catch (err) {
			atomicState.deviceWait = false
			logData << [error: err, errTxt: "error decyphering response"]
			logDebug(logData)
			return
		}
		if (cmdResp?.error_code == 0 && cmdResp?.result?.responses) {
			getSmartDeviceData(devData, cmdResp.result.responses)
		} else if (cmdResp?.system?.get_sysinfo?.err_code == 0) {
			getIotDeviceData(cmdResp, devData.baseUrl, devData.protocol)
		} else {
			atomicState.deviceWait = false
			logData << [status: "errorInCmdResp", cmdResp: cmdResp]
			logDebug(logData)
		}
	} else {
		atomicState.deviceWait = false
		logData << [status: "httpFailure", httpStatus: resp?.status, error: resp?.errorMessage]
        logWarn "KLAP device-information request failed for ${devData.baseUrl}: HTTP ${resp?.status ?: 'no response'}; ${resp?.errorMessage ?: 'no additional error'}"
		logDebug(logData)
	}
}

void sendKlapSyncCmd(cmdBody, retry = false, parseMeth = "parseSmartResp", dni = null) {
	if (retry == true) {
		Map cmdData = [cmdBody: cmdBody, action: parseMeth, retryMeth: "sendKlapSyncCmd"]
		state.cmdData = cmdData
	}
	String cmd = new groovy.json.JsonBuilder(cmdBody).toString()
	byte[] keyByte = new JsonSlurper().parseText(encKey)
	byte[] ivByte = new JsonSlurper().parseText(encIv)
	byte[] sigByte = new JsonSlurper().parseText(encSig)
	String uri = "${getDataValue("baseUrl")}/request?seq=${state.seqNo + 1}"
	Map reqParams = getKlapParams(cmd, keyByte, ivByte, sigByte, state.seqNo, uri, cookie)
	httpPost(reqParams) { resp ->
		if (resp.status == 200 && resp.data != null) {
			byte[] keyBytes = new JsonSlurper().parseText(encKey)
			byte[] ivBytes = new JsonSlurper().parseText(encIv)
			int seqNo = state.seqNo
			byte[] encoded = resp.data.readAllBytes()[32..-1]
			String decoded
			try {
				decoded = klapDecrypt(encoded, keyBytes, ivBytes, seqNo)
			} catch (err) {
				logDebug("sendKlapSyncCmd: [cryptoError: ${err}]")
				runInMillis(200, handleCommsError, [data:"cryptoDecodeError"])
			}
			Map cmdResp = new JsonSlurper().parseText(decoded)
			if (parseMeth == "parseSmartInstData") {
				parseSmartInstData(cmdResp, "httpSync")
			}
		} else {
			logDebug("sendKlapSyncCmd: [httpReturnData: resp.properties]")
			runInMillis(200, handleCommsError, [data: "httpRespError"])
		}
	}
}

//	===== KLAP Smart Support =====
def klapHandshake(baseUrl, localHash, devData = [:]) {
	byte[] localSeed = getSeed(16)
	devData << [localSeed: localSeed, localHash: localHash]
	Map reqParams = [uri: "${baseUrl}/handshake1",
					 headers: ["Connection": "close"],
					 body: localSeed,
					 contentType: "application/octet-stream",
					 requestContentType: "application/octet-stream",
					 timeout: 5
					]
    try {
        asynchttpPost("parseKlapHandshake", reqParams, devData)
    } catch (err) {
        atomicState.deviceWait = false
        logWarn "KLAP handshake1 request could not be scheduled for ${baseUrl}: ${err.class.simpleName}: ${err.message}"
    }
}

def parseKlapHandshake(resp, devData) {
    String hs1Status = (devData.hs1Status ?: "").toString()
    String tryStatus = "failure"

    try {
        if (resp?.status != 200 || resp?.data == null) {
            devData << [respStatus: resp?.status, message: resp?.errorMessage,
                        failNote: "KLAP handshake1 returned no successful response"]
        } else {
            byte[] localSeed = devData.localSeed instanceof byte[] ? devData.localSeed : null
            byte[] seedData = resp.data.toString().decodeBase64()

            if (localSeed == null || localSeed.length != 16) {
                devData << [failNote: "KLAP local seed missing or invalid"]
            } else if (seedData == null || seedData.length < 48) {
                devData << [respStatus: "ERROR",
                            failNote: "KLAP handshake response too short (expected at least 48 bytes)"]
            } else {
                byte[] remoteSeed = copyByteRange(seedData, 0, 16)
                byte[] serverHash = copyByteRange(seedData, 16, 48)
                byte[] localHash = devData.localHash ? devData.localHash.toString().decodeBase64() : null

                if (localHash == null || localHash.length != 32) {
                    devData << [failNote: "KLAP local authentication hash missing or invalid"]
                } else {
                    byte[] authHash = combineByteArrays([localSeed, remoteSeed, localHash])
                    byte[] localAuthHash = kasaDigestBytes("SHA-256", authHash)

                    if (byteArraysEqual(localAuthHash, serverHash)) {
                        def cookieHeader = resp.headers?.get("Set-Cookie")
                        String cookieText = cookieHeader == null ? "" : cookieHeader.toString()
                        int cookieStart = cookieText.indexOf(":")
                        if (cookieStart >= 0) cookieText = cookieText.substring(cookieStart + 1).trim()
                        String cookie = cookieText.tokenize(";") ? cookieText.tokenize(";")[0].trim() : ""
                        if (!cookie) {
                            devData << [failNote: "KLAP handshake authenticated but Set-Cookie was missing"]
                        } else {
                            byte[] payload = combineByteArrays(["iv".getBytes("UTF-8"), localSeed, remoteSeed, localHash])
                            byte[] fullIv = kasaDigestBytes("SHA-256", payload)
                            int seqNo = byteArrayToInteger(copyByteRange(fullIv, 28, 32))

                            payload = combineByteArrays(["lsk".getBytes("UTF-8"), localSeed, remoteSeed, localHash])
                            byte[] encKey = copyByteRange(kasaDigestBytes("SHA-256", payload), 0, 16)
                            payload = combineByteArrays(["ldk".getBytes("UTF-8"), localSeed, remoteSeed, localHash])
                            byte[] encSig = copyByteRange(kasaDigestBytes("SHA-256", payload), 0, 28)

                            if (device) {
                                state.seqNo = seqNo
                                device.updateSetting("cookie", [type: "password", value: cookie])
                                device.updateSetting("encKey", [type: "password", value: JsonOutput.toJson(encKey)])
                                device.updateSetting("encIv", [type: "password", value: JsonOutput.toJson(copyByteRange(fullIv, 0, 12))])
                                device.updateSetting("encSig", [type: "password", value: JsonOutput.toJson(encSig)])
                            } else {
                                devData << [cookie: cookie, seqNo: seqNo,
                                            encIv: copyByteRange(fullIv, 0, 12),
                                            encSig: encSig, encKey: encKey]
                            }

                            byte[] loginHash = combineByteArrays([remoteSeed, localSeed, localHash])
                            def hs2CmdStatus = klapHandshake2(loginHash, cookie, devData)
                            if (hs2CmdStatus == "OK") {
                                tryStatus = "OK"
                            } else {
                                devData << [failNote: "failed in klapHandshake2"]
                            }
                        }
                    } else {
                        devData << [failNote: "KLAP server authentication hash did not match"]
                    }
                }
            }
        }
    } catch (Exception e) {
        devData << [failNote: "KLAP handshake parsing error: ${e.class.simpleName}: ${e.message}"]
        logWarn("parseKlapHandshake: ${e.class.simpleName}: ${e.message}")
    }

    if (tryStatus != "OK") {
        if (hs1Status == "tryAltHash" || devData.localHash?.toString() == altLocalHash?.toString()) {
            hs1Status = "failed altHash attempt"
        } else {
            hs1Status = "tryAltHash"
        }
    } else {
        hs1Status = "complete"
    }

    devData << [hs1Status: hs1Status]
    if (tryStatus != "OK") {
        logWarn "KLAP handshake1/authentication failed for ${devData.baseUrl}: ${devData.failNote ?: hs1Status}"
    }
    if (hs1Status == "tryAltHash") {
        String altHash = altLocalHash
        String baseUrl = devData.baseUrl
        if (device) {
            altHash = parent.altLocalHash
            baseUrl = getDataValue("baseUrl")
        }
        if (altHash) {
            klapHandshake(baseUrl, altHash, devData)
        } else {
            devData << [hs1Status: "failed altHash attempt", failNote: "KLAP alternate authentication hash unavailable"]
            logWarn("parseKlapHandshake: alternate authentication hash unavailable")
        }
    } else if (hs1Status.contains("fail")) {
        logWarn("parseKlapHandshake: ${devData.failNote ?: hs1Status}")
        atomicState.deviceWait = false
    }
}

def klapHandshake2(loginHash, cookie, devData) {
	def uri = "${devData.baseUrl}/handshake2"
	String status = "OK"
	if (device) { uri = "${getDataValue("baseUrl")}/handshake2" }
	byte[] body = kasaDigestBytes("SHA-256", loginHash)
	try {
		Map reqParams = [uri: uri,
						 body: body,
						 timeout: 10,
						 headers: ["Cookie": cookie, "Connection": "close"],
						 contentType: "application/octet-stream",
						 requestContentType: "application/octet-stream"]
		asynchttpPost("parseKlapHandshake2", reqParams, devData)
	} catch (err) {
		status = "klapHandshake2Error"
		Map logData = [method: "klapHandshake2", status: status, error: err]
		log.warn logData
	}
	return status
}

def parseKlapHandshake2(resp, devData) {
//	CHANGE: remove most of devData from base logging.
//	Map logData = [method: "parseKlapHandshake2", devData: devData]
	Map logData = [method: "parseKlapHandshake2", alias: devData.alias]
	if (resp?.status == 200) {
		logData << [respStatus: "Login OK"]
        logInfo "KLAP handshake2 authenticated: ${devData.baseUrl}"
		if (device) {
			setCommsError("OK")
			runIn(1, refresh)
		} else {
			sendKlapDataCmd(devData)
		}
		logDebug(logData)
	} else {
        logData << [respStatus: "LOGIN FAILED", reason: "KLAP handshake2 HTTP failure", httpStatus: resp?.status, error: resp?.errorMessage]
        logWarn "KLAP handshake2 failed for ${devData.baseUrl}: HTTP ${resp?.status ?: 'no response'}; ${resp?.errorMessage ?: 'no additional error'}"
        String alternateHash = altLocalHash?.toString()
        if (alternateHash && devData.localHash?.toString() != alternateHash) {
            logInfo "Retrying KLAP authentication with the configured alternate local hash for ${devData.baseUrl}."
            klapHandshake(devData.baseUrl, alternateHash, devData)
        } else {
            atomicState.deviceWait = false
        }
		logDebug logData
	}
}

def getKlapParams(cmd, encKey, encIv, encSig, seqNo, uri, cookie) {
	seqNo = seqNo + 1
	if (device) { state.seqNo = seqNo }
	Map encryptedData = klapEncrypt(cmd.getBytes(), encKey,
									encIv, encSig, seqNo)
	Map reqParams = [
		uri: uri,
		body: encryptedData.cipherData,
		headers: ["Cookie": cookie, "Connection": "close"],
		contentType: "application/octet-stream",
		requestContentType: "application/octet-stream",
		timeout: 5,
		ignoreSSLIssues: true]
	return reqParams
}

def parseKlapData(resp) {
	Map parseData = [parseMethod: "parseKlapData"]
	try {
		byte[] keyBytes = new JsonSlurper().parseText(encKey)
		byte[] ivBytes = new JsonSlurper().parseText(encIv)
		int seqNo = state.seqNo
		byte[] cipherResponse = resp.data.decodeBase64()[32..-1]
		Map cmdResp =  new JsonSlurper().parseText(
			klapDecrypt(cipherResponse, keyBytes, ivBytes, seqNo))
		parseData << [cryptoStatus: "OK", cmdResp: cmdResp]
	} catch (err) {
		parseData << [cryptoStatus: "decryptDataError", error: err]
	}
	return parseData
}

//	===== Encryption =====
def klapEncrypt(byte[] request, encKey, encIv, encSig, seqNo) {
	byte[] encSeqNo = integerToByteArray(seqNo)
	byte[] ivEnc = combineByteArrays([encIv, encSeqNo])
	def cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
	SecretKeySpec key = new SecretKeySpec(encKey, "AES")
	IvParameterSpec iv = new IvParameterSpec(ivEnc)
	cipher.init(Cipher.ENCRYPT_MODE, key, iv)
	byte[] cipherRequest = cipher.doFinal(request)

	byte[] payload = combineByteArrays([encSig, encSeqNo, cipherRequest])
	byte[] signature = kasaDigestBytes("SHA-256", payload)
	cipherRequest = combineByteArrays([signature, cipherRequest])
	return [cipherData: cipherRequest, seqNumber: seqNo]
}

def klapDecrypt(cipherResponse, encKey, encIv, seqNo) {
	byte[] encSeqNo = integerToByteArray(seqNo)
	byte[] ivEnc = combineByteArrays([encIv, encSeqNo])
	def cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
    SecretKeySpec key = new SecretKeySpec(encKey, "AES")
	IvParameterSpec iv = new IvParameterSpec(ivEnc)
    cipher.init(Cipher.DECRYPT_MODE, key, iv)
	byte[] byteResponse = cipher.doFinal(cipherResponse)
	return new String(byteResponse, "UTF-8")
}

// Legacy XOR/UDP transport follows.
def sendUdp(command, action, baseUrl, timeout = 5) {
	def myHubAction = new hubitat.device.HubAction(
		command,
		hubitat.device.Protocol.LAN, [
			type: hubitat.device.HubAction.Type.LAN_TYPE_UDPCLIENT,
			destinationAddress: baseUrl,
			encoding: hubitat.device.HubAction.Encoding.HEX_STRING,
			ignoreResponse: false,
			parseWarning: true,
			timeout: timeout,
			callback: action])
	try {
		sendHubCommand(myHubAction)
	} catch (error) {
		log.warn "sendLanCmd: command to ${baseUrl} failed. Error = ${error}"
		unschedule("udpTimeout")
	}
}

/*	UDP Timeout is required since the parameter parseWarning does not
	currently work for single polls. */
def udpTimeout(String action = "parseXorResp") {
    switch (action) {
        case "getXorLanData":
            getXorLanData("udpTimeout")
            break

        case "quickFindXorData":
            quickFindXorData("udpTimeout")
            break

        case "getSecureLanData":
            getSecureLanData("udpTimeout")
            break

        case "quickFindSecureData":
            quickFindSecureData("udpTimeout")
            break

        case "parseXorResp":
            parseIotXorResp("udpTimeout")
            break

        case "parseIotXorChildResp":
            parseIotXorChildResp("udpTimeout")
            break

        default:
            logDebug("udpTimeout: [unsupportedAction: ${action}]")
            atomicState.findingXor = false
            atomicState.findingSecure = false
            atomicState.deviceWait = false
    }
}

def parseUdp(message, type) {
	if (message.toString().contains("description")) { message = message.description }
	def resp = parseLanMessage(message)
	if (resp.type == "LAN_TYPE_UDPCLIENT") {
		unschedule("udpTimeout")
		if (device) {
			setCommsError("OK")
		}
		String ip = convertHexToIP(resp.ip)
		String port = convertHexToInt(resp.port)
		String payload = ""
		if (type == "xor") {
			payload = inputXOR(resp.payload)
			if (payload.length() >= 1023) {
				payload = udpStringCorrect(payload)
			}
		} else {
			byte[] payloadByte = hubitat.helper.HexUtils.hexStringToByteArray(resp.payload.drop(32))
			payload = new String(payloadByte)
			if (payload.length() >= 1007) {
				payload = udpStringCorrect(payload)
			}
		}
		try {
			Map cmdResp = new JsonSlurper().parseText(payload)
			return [cmdResp: cmdResp, ip: ip, port:port, status: "ok"]
		} catch (err) {
			logWarn("parseUdp: ${err}")
			return [status: "JsonSlurper parse error"]
		}
	} else {
		logDebug("parseUdp: [error: not LAN_TYPE_UDPCLIENT, respType: ${resp.type}]")
		return [status: "Not LAN_TYPE_UDPCLIENT"]
	}
}

/*	Hubitat truncates the UDP return messages at the first response, ignoring
	any additional responses. This attempts to recover the packet so that it
	can be read/parsed by the system. Critical for some IOT devices. */
def udpStringCorrect(payloadString) {
	if (payloadString.count("[") == payloadString.count("]")) {
		payloadString = payloadString.substring(0, payloadString.lastIndexOf("]") + 1)
	} else {
		payloadString = payloadString.substring(0, payloadString.lastIndexOf("["))
		payloadString = payloadString.substring(0, payloadString.lastIndexOf(","))
	}
	def addString = "}" * (1 + payloadString.count("{") - payloadString.count("}"))
	payloadString += addString
	return payloadString
}

private String outputXOR(String command) {
    int key = 0xAB
    StringBuilder encrypted = new StringBuilder()
    command.bytes.each { byte b ->
        int value = (b & 0xFF) ^ key
        key = value
        encrypted.append(String.format('%02x', value))
    }
	return encrypted.toString()
}

private String inputXOR(String encryptedResponse) {
    int key = 0xAB
    StringBuilder decrypted = new StringBuilder()

    encryptedResponse.findAll(/../).each { hexByte ->
        int nextKey = Integer.parseInt(hexByte, 16)
        int value = nextKey ^ key
        key = nextKey
        decrypted.append((char) value)
    }

    return decrypted.toString()
}

// -----------------------------------------------------------------------------
// Protocol discovery command builders (legacy XOR and KLAP only)
// Restored from the supplied Kasa integration communication implementation.
// -----------------------------------------------------------------------------
String xorDiscCmd() {
    return outputXOR('{"system":{"get_sysinfo":{}}}')
}

String secureDiscCmd() {
    return '0200000101e51100095c11706d6f58577b22706172616d73223a7b227273615f6b6579223a222d2d2d2d2d424547494e205055424c4943204b45592d2d2d2d2d5c6e4d494942496a414e42676b71686b6947397730424151454641414f43415138414d49494243674b43415145416d684655445279687367797073467936576c4d385c6e54646154397a61586133586a3042712f4d6f484971696d586e2b736b4e48584d525a6550564134627532416257386d79744a5033445073665173795679536e355c6e6f425841674d303149674d4f46736350316258367679784d523871614b33746e466361665a4653684d79536e31752f564f2f47474f795436507459716f384e315c6e44714d77373563334b5a4952387a4c71516f744657747239543337536e50754a7051555a7055376679574b676377716e7338785a657a78734e6a6465534171765c6e3167574e75436a5356686d437931564d49514942576d616a37414c47544971596a5442376d645348562f2b614a32564467424c6d7770344c7131664c4f6a466f5c6e33737241683144744a6b537376376a624f584d51695666453873764b6877586177717661546b5658382f7a4f44592b2f64684f5374694a4e6c466556636c35585c6e4a514944415141425c6e2d2d2d2d2d454e44205055424c4943204b45592d2d2d2d2d5c6e227d7d'
}
//String version() { return "2.5.3" }

/*	For XOR, the discovery is simply a device status command. */
byte[] getSeed(Integer size) {
    byte[] seed = new byte[size]
    new Random().nextBytes(seed)
    return seed
}

byte[] kasaDigestBytes(String hashMethod, byte[] data) {
    MessageDigest digest = MessageDigest.getInstance(hashMethod)
    digest.update(data)
    return digest.digest()
}

/** Copy a byte-array range using core language features supported by Hubitat.
 * The end index is exclusive.
 */
byte[] copyByteRange(byte[] source, Integer start, Integer end) {
    if (source == null) throw new IllegalArgumentException("Source byte array is null")
    if (start == null || end == null || start < 0 || end < start || end > source.length) {
        throw new IllegalArgumentException("Invalid byte-array range: ${start}..${end} for length ${source.length}")
    }
    byte[] result = new byte[end - start]
    for (int i = start; i < end; i++) result[i - start] = source[i]
    return result
}

/** Compare byte-array contents without relying on java.util.Arrays. */
Boolean byteArraysEqual(byte[] left, byte[] right) {
    if (left == null || right == null || left.length != right.length) return false
    int difference = 0
    for (int i = 0; i < left.length; i++) difference |= (left[i] ^ right[i])
    return difference == 0
}

/** Concatenate byte arrays without relying on Groovy List.flatten() coercion. */
byte[] combineByteArrays(List arrays) {
    java.io.ByteArrayOutputStream output = new java.io.ByteArrayOutputStream()
    arrays.each { part ->
        if (part == null) throw new IllegalArgumentException("Cannot concatenate a null byte array")
        output.write(part)
    }
    return output.toByteArray()
}

String encodeUtf8(String message) {
    return new String(message.getBytes("UTF-8"), "UTF-8")
}

Integer byteArrayToInteger(byte[] bytes) {
    try {
        return ((bytes[0] & 0xFF) << 24) |
               ((bytes[1] & 0xFF) << 16) |
               ((bytes[2] & 0xFF) << 8)  |
               (bytes[3] & 0xFF)
    }
    catch (Exception e) {
        log.warn "byteArrayToInteger: [byteArr: ${bytes}, ERROR: ${e}]"
        return null
    }
}

byte[] integerToByteArray(Integer value) {
    String hexValue = hubitat.helper.HexUtils.integerToHexString(value, 4)
    return hubitat.helper.HexUtils.hexStringToByteArray(hexValue)
}

private String convertHexToIP(String hex) {
    return [
        convertHexToInt(hex[0..1]),
        convertHexToInt(hex[2..3]),
        convertHexToInt(hex[4..5]),
        convertHexToInt(hex[6..7])
    ].join(".")
}

private Integer convertHexToInt(String hex) {
    return Integer.parseInt(hex, 16)
}
