/**
 * Kasa-TPLink Device Manager
 * Platform: Hubitat Elevation
 * Purpose: Integrate Hubitat with the NAS-managed Kasa device inventory and lifecycle.
 * Scope: Legacy XOR/UDP and KLAP only; no Matter, camera, vacuum, TPAP, or cloud control.
 * Author and maintainer: James Shimota
 * Version: 0.4.23-dev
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
 * Integrate Hubitat with the NAS-managed Kasa device inventory and lifecycle.
 * The NAS Console owns network discovery and user-facing inventory management.
 * The Parent owns Kasa credentials, KLAP authentication support, Hubitat
 * ownership validation, installation, and child-device execution integration.
 * No Kasa cloud service is contacted.
 *
 * Changelog:
 * v0.4.24-dev 2026-12-07  Restyles the existing Kasa Management Console link as a
 *                         green, high-contrast button with a rocket icon and subtle
 *                         shadow. Preserves its URL and all other application behavior.
 * v0.4.23-dev 2026-12-07  Enables authenticated HS220 SmartProtocol/KLAP devices for the existing HS220 child driver. Preserves KS200 and IoT HS220 paths, legacy-only duplicate installation safeguards, TPKASA-MAC DNI, and ownership reconciliation.
 * v0.4.22-dev 2026-12-06  Generalizes guarded child installation to KS200 KLAP and HS220 IoT/KLAP. Selects the matching child driver by model; SmartProtocol HS220 and unsupported models remain excluded. Preserves legacy duplicate-install safeguards, TPKASA-MAC DNI, and ownership reconciliation.
 * v0.4.20-dev 2026-12-06  Allows installation alongside explicitly identified Legacy Kasa (App 536) and Legacy Tapo (App 733) records. Manager-owned and other matching records remain protected; the existing TPKASA-MAC child DNI is unchanged. Reconciliation prefers Manager ownership when both legacy and Manager records share a MAC.
 * v0.4.19-dev 2026-12-06  Adds lightweight per-record Hubitat reconciliation progress to the Parent API. Reports completed/total and the current record during detail lookups; final inventory and ownership behavior remain unchanged.
 * v0.4.18-dev 2026-12-06  Styles the existing Kasa Console link as a prominent blue button. Preserves its destination and all other Parent behavior.
 * v0.4.17-dev 2026-12-06  Expands the OAuth credential handoff to include all four Parent-maintained credential values (encoded username/password and primary/alternate KLAP hashes). Regenerates material before handoff so it reflects current saved credentials. No plaintext credential values are logged.
 * v0.4.15-dev 2026-12-06  Moves device discovery and inventory management to the NAS Console. Adds NAS inventory synchronization and an independent authentication API. Discovery no longer automatically triggers authentication or ownership reconciliation. Parent GUI now links to the Console and displays NAS inventory read-only.
 * v0.4.14-dev 2026-12-05  Adds guarded KS200 child installation through the Parent OAuth API.
 *                         Requires completed ownership reconciliation, verified MAC identity,
 *                         KLAP authentication, and KS200 model support. Existing Hubitat
 *                         records are never adopted, modified, or replaced; installation is
 *                         idempotent and performs no physical device command.
 * v0.4.13-dev 2026-12-05  Adds child-driver accessors for the Parent-owned derived KLAP hashes.
 *                         Plaintext account credentials are not returned to child devices.
 * v0.4.12     2026-12-05  Corrects the displayed authenticated endpoint URLs to use Hubitat's documented access_token query parameter. v0.4.11 incorrectly placed the token in the URL path. No endpoint handlers, discovery, reconciliation, KLAP, or device-management behavior changed.
 * v0.4.11     2026-12-05  Clarifies the OAuth integration contract for the NAS Console. Generates the Parent-owned access token when OAuth is enabled and displays the separate API base URL, token, and complete tokenized endpoint URLs. No discovery, reconciliation, KLAP, or device-management behavior changed.
 * v0.4.10     2026-12-04  Fixes Hubitat API response delivery by changing mapped endpoint handlers from void to def so render() results are returned. No endpoint logic or device-management behavior changed.
 * v0.4.9      2026-12-04  Adds request-entry logging and explicit exception responses to NAS Console API handlers. Status returns plain text for first-stage connectivity diagnosis; inventory and management endpoints retain JSON responses. No discovery, protocol, authentication, or device-management logic changed.
 * v0.4.8      2026-12-04  Adds OAuth-backed JSON API endpoints for the NAS Console: status, inventory, start discovery, and Hubitat reconciliation. Existing discovery, authentication, KLAP test, and device-management logic are retained.
 * v0.4.7      2026-12-04  Adds an explicitly user-triggered KLAP operational test for one selected discovered device: fresh authenticated session, encrypted get_device_info/component_nego read, and set_device_info device_on ON/OFF followed by returned-state inspection. Does not create/adopt devices or alter discovery. No automatic physical commands are sent.
 * v0.4.6      2026-12-04  Aligns discovery logging with the embedded logging policy: per-address ICMP/KLAP probes and per-device KLAP authentication/response diagnostics are Trace-level; phase start/completion and reconciliation summaries remain Info. Debug is no longer enabled automatically on installation; manually enabled Debug continues to auto-disable after 30 minutes. No discovery, protocol, authentication, inventory, or device-management behavior changed.
 * v0.4.5      2026-12-03  Removes full Hubitat devicesList response-body logging after
 *             successful reconciliation was confirmed. Starts sequential automatic
 *             KLAP authentication for every discovered KLAP device after discovery
 *             completes, using the saved Kasa credentials. Authentication remains
 *             limited to handshake1/handshake2; no control commands are sent.
 * v0.4.4      2026-12-03  Corrects the displayed application version() value to 0.4.4.
 *             v0.4.3 source header was updated, but its runtime version() method
 *             remained at 0.4.0, causing the UI banner to display the stale version.
 * v0.4.3      2026-12-03  Removes sandbox-blocked getClass() calls from reconciliation
 *             diagnostics. Response type is identified using instanceof checks.
 * v0.4.2      2026-12-03  Adds diagnostic logging of the complete Hubitat devicesList
 *             HTTP response before parsing, including status, content type, response
 *             class, and chunked body output. Intended to identify the actual
 *             administrative endpoint response shape; no reconciliation behavior
 *             changed.
 * v0.4.1      2026-12-03  Hardens scheduled discovery against callback failures and stalled
 *             scans with progress reporting, a watchdog, and terminal error cleanup.
 *             Normalizes Hubitat devicesList responses returned as arrays, wrapped
 *             collections, or keyed maps before reconciliation. No device operations
 *             or protocol behavior changed.
 * v0.4.0      2026-12-03  Adds explicit single-device KLAP authentication testing using
 *             the manager's saved credentials. Adds KS200 to the supported model set,
 *             and clarifies device states as NOT YET IMPLEMENTED and DISCOVERED — NOT
 *             AUTHENTICATED. Authentication stops after successful handshake2; no
 *             device control, child creation, or migration is performed.
 * v0.3.9      2026-12-03  Adds a single ICMP ping per configured IP before KLAP
 *             discovery. Only ping responders receive the existing sequential
 *             KLAP UDP 20002 probe; ping failures/errors are marked unreachable
 *             and receive no KLAP fallback. Keeps existing reconciliation,
 *             device management, and dormant XOR implementation unchanged.
 * v0.3.8      2026-12-03  Replaces manual device selection with local Hubitat admin
 *             inventory retrieval from http://127.0.0.1:8080/hub2/devicesList.
 *             Reconciles only records related to discovered network devices, reads
 *             full device details for parent-app IDs, and classifies known legacy
 *             Kasa (536), legacy Tapo (733), and manager (1030) ownership. Uses
 *             driver/name fallbacks and runs automatically after network discovery.
 *             Read-only; no existing device is modified.
 * v0.3.7      2026-12-03  Replaces restricted System.currentTimeMillis() calls with
 *             Hubitat's supported now() timestamp function. No discovery behavior
 *             or protocol changes.
 * v0.3.6      2026-12-03  Replaces burst discovery with adaptive sequential UDP probes.
 *             Measures the first response and uses a 20% pacing margin for
 *             subsequent targets; applies a conservative timeout when no reply
 *             arrives. Normalizes hyphenated/colon-separated MAC addresses.
 * v0.3.5      2026-12-03  Fixes duplicate findExistingDevice method signature that
 *             prevented compilation. Consolidates MAC/DNI matching into one
 *             method compatible with the stored Hubitat inventory map records.
 *             Audits apostrophes in comments and user-facing references;
 *             contractions and possessives occur only in comments or double-quoted
 *             strings, so they do not terminate Groovy single-quoted literals.
 * v0.3.4      2026-12-03  Reworks network discovery to mirror the successful NAS
 *             per-IP UDP probe: KLAP UDP 20002 only, one unicast request per IP,
 *             no credential-gated authentication during discovery, and inventory
 *             records created directly from discovery payloads. Retains legacy XOR
 *             implementation dormant for future compatibility; removes UDP 20004
 *             from the active discovery path.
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

static String version() { return '0.4.24-dev' }
def timeStamp() { return '2026/12/06' }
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
    singleInstance: true,
    oauth: true
)

preferences {
    page(name: 'mainPage')
}

// NAS Console API. OAuth must be enabled for this app in Hubitat Apps Code.
mappings {
    path('/api/status') { action: [GET: 'apiStatus'] }
    path('/api/inventory') { action: [GET: 'apiInventory'] }
    path('/api/reconcile') { action: [POST: 'apiReconcile'] }
    path('/api/inventory/sync') { action: [POST: 'apiInventorySync'] }
    path('/api/authenticate') { action: [POST: 'apiAuthenticate'] }
    path('/api/klap/credentials') { action: [GET: 'apiKlapCredentials'] }
    path('/api/devices/install') { action: [POST: 'apiInstallDevice'] }
}


// -----------------------------------------------------------------------------
// NAS Console API
// -----------------------------------------------------------------------------
private Map apiDiscoverySummary() {
    return [status: atomicState.discoveryStatus ?: 'NOT RUN',
            phase: atomicState.discoveryPhase ?: '',
            progress: atomicState.discoveryProgress ?: '',
            startedAt: atomicState.discoveryRunStartedAt ?: null,
            completedAt: atomicState.discoveryCompletedAt ?: null,
            lastProgressAt: atomicState.discoveryLastProgressAt ?: null,
            error: atomicState.discoveryLastError ?: null,
            diagnostics: atomicState.lastDiscoveryDiagnostics ?: null]
}

def apiStatus() {
    logInfo 'NAS Console API request received: GET /api/status'
    try {
        String body = "KASA_API_STATUS_OK\napp=Kasa-TPLink Device Manager\nversion=${version()}\napiVersion=1\ndiscoveryStatus=NAS_OWNED\nreconciliationStatus=${state.hubitatInventoryStatus ?: 'NOT RUN'}\nuniversalDriverStatus=${getChildDevices().any { it.typeName?.contains('Kasa-TPLink') } ? 'PRESENT' : 'NOT PRESENT'}"
        render contentType: 'text/plain', status: 200, data: body
    } catch (Exception e) {
        logError "NAS Console API GET /api/status failed: ${e.class.name}: ${e.message}"
        render contentType: 'text/plain', status: 500, data: "KASA_API_STATUS_ERROR\n${e.class.name}: ${e.message ?: 'No exception message'}"
    }
}

def apiInventory() {
    logInfo 'NAS Console API request received: GET /api/inventory'
    try {
        List rows = buildDiscoveredRows().collect { row ->
            [dni: row.dni, name: row.alias, model: row.model, ip: row.ip,
             protocol: row.protocol, status: row.status,
             authenticationStatus: row.data?.authenticationStatus ?: 'NOT TESTED', authenticationMessage: row.data?.authenticationMessage ?: row.data?.authenticationError ?: null,
             deviceType: row.data?.deviceType ?: row.data?.type ?: '', serviceFamily: row.data?.serviceFamily ?: 'Unclassified',
             capabilityEvaluationStatus: row.data?.capabilityEvaluationStatus ?: 'NOT TESTED',
             existingName: row.existingName, existingOwner: row.existingOwner,
             mac: normalizeDeviceId(row.data?.mac ?: row.dni)]
        }
        render contentType: 'application/json', status: 200, data: JsonOutput.toJson([
            ok: true, apiVersion: 1, discoveredCount: rows.size(), devices: rows,
            hubitatInventory: (state.hubitatInventory instanceof List) ? state.hubitatInventory : [],
            reconciliationStatus: state.hubitatInventoryStatus ?: 'NOT RUN',
            reconciliationScannedAt: state.hubitatInventoryScanAt ?: null,
            reconciliationProgress: atomicState.reconciliationProgress ?: [status: (state.hubitatInventoryStatus ?: 'NOT RUN'), completed: 0, total: 0, currentDevice: null]
        ])
    } catch (Exception e) {
        logError "NAS Console API GET /api/inventory failed: ${e.class.name}: ${e.message}"
        render contentType: 'text/plain', status: 500, data: "KASA_API_INVENTORY_ERROR\n${e.class.name}: ${e.message ?: 'No exception message'}"
    }
}

def apiInventorySync() {
    logInfo 'NAS Console API request received: POST /api/inventory/sync'
    try {
        Map body = request.JSON instanceof Map ? request.JSON : [:]
        List devices = body.devices instanceof List ? body.devices : []
        Map next = [:]
        devices.each { row ->
            if (row instanceof Map && row.mac && row.ip) {
                String dni = normalizeDeviceId(row.mac)
                next[dni] = [dni: dni, mac: dni, alias: row.expectedName ?: row.alias ?: row.model ?: 'Kasa device',
                    model: row.model ?: row.modelExpected ?: 'Unknown', protocol: (row.protocol ?: row.assignedProtocol ?: 'klap').toString().toLowerCase(),
                    baseUrl: "http://${row.ip}:80/app", type: row.deviceType ?: '',
                    authenticationStatus: row.authenticationStatus ?: 'NOT TESTED',
                    authenticationError: row.authenticationError ?: null, authenticationMessage: row.authenticationError ?: null,
                    deviceType: row.deviceType ?: row.rawIdentity?.deviceType ?: row.type ?: '',
                    protocolFamily: row.protocolFamily ?: row.protocol ?: 'Unknown',
                    serviceFamily: row.serviceFamily ?: 'Unclassified',
                    protocolAssessment: row.protocolAssessment ?: '',
                    capabilityEvaluationStatus: row.capabilityEvaluationStatus ?: 'NOT TESTED',
                    capabilityMethods: row.capabilityMethods ?: []]
            }
        }
        atomicState.smartDevices = next
        state.kasaNasInventory = devices
        state.kasaNasInventoryUpdatedAt = new Date().format('yyyy-MM-dd HH:mm:ss z', location.timeZone ?: TimeZone.getDefault())
        atomicState.nasInventoryUpdatedAt = new Date().format('yyyy-MM-dd HH:mm:ss z', location.timeZone ?: TimeZone.getDefault())
        render contentType: 'application/json', status: 200, data: JsonOutput.toJson([ok:true, received:next.size(), updatedAt:atomicState.nasInventoryUpdatedAt])
    } catch (Exception e) {
        logError "NAS inventory sync failed: ${e.class.name}: ${e.message}"
        render contentType: 'application/json', status: 500, data: JsonOutput.toJson([ok:false, message:e.message ?: 'Inventory sync failed'])
    }
}

def apiAuthenticate() {
    logWarn 'Parent-side KLAP authentication is retired; NAS owns authentication execution.'
    render contentType: 'application/json', status: 410,
        data: JsonOutput.toJson([ok:false, status:'MOVED_TO_NAS', message:'KLAP authentication is executed by the NAS Console using credential material provided by the Parent.'])
}

def apiKlapCredentials() {
    logInfo 'NAS Console API request received: GET /api/klap/credentials'
    try {
        if (!settings.userName || !settings.userPassword) {
            render contentType: 'application/json', status: 409,
                data: JsonOutput.toJson([ok:false, status:'NOT_CONFIGURED', message:'Kasa credentials must be configured in the Hubitat Parent.'])
            return
        }
        // Rebuild all four values from the currently saved Parent credentials before
        // every NAS handoff. Parent remains the sole credential authority.
        createSecureCreds()
        String encodedUsername = settings.encUsername?.toString()
        String encodedPassword = settings.encPassword?.toString()
        String primary = settings.localHash?.toString()
        String alternate = settings.altLocalHash?.toString()
        if (!encodedUsername || !encodedPassword || !primary || !alternate ||
            primary.decodeBase64()?.length != 32 || alternate.decodeBase64()?.length != 32) {
            render contentType: 'application/json', status: 409,
                data: JsonOutput.toJson([ok:false, status:'CREDENTIAL_MATERIAL_UNAVAILABLE', message:'Parent could not derive all four KLAP credential values.'])
            return
        }
        render contentType: 'application/json', status: 200,
            data: JsonOutput.toJson([ok:true, encUsername:encodedUsername, encPassword:encodedPassword,
                primaryLocalHash:primary, alternateLocalHash:alternate,
                generatedAt:new Date().format("yyyy-MM-dd'T'HH:mm:ssXXX", location.timeZone ?: TimeZone.getDefault())])
    } catch (Exception e) {
        logError "KLAP credential handoff failed: ${e.class.simpleName}: ${e.message}"
        render contentType: 'application/json', status: 500,
            data: JsonOutput.toJson([ok:false, status:'ERROR', message:e.message ?: 'Credential handoff failed'])
    }
}

def apiInstallDevice() {
    logInfo 'NAS Console API request received: POST /api/devices/install'
    try {
        String sourceDni = params.dni?.toString()?.trim()
        String requestedLabel = params.label?.toString()?.trim()
        if (!sourceDni) {
            render contentType: 'application/json', status: 400,
                data: JsonOutput.toJson([ok: false, status: 'INVALID_REQUEST', message: 'A discovered device MAC/DNI is required.'])
            return
        }
        Map result = installKasaChild(sourceDni, requestedLabel)
        Integer code = result.ok ? 200 : (result.status in ['NOT_READY', 'ALREADY_OWNED'] ? 409 : 400)
        render contentType: 'application/json', status: code, data: JsonOutput.toJson(result)
    } catch (Exception e) {
        logError "NAS Console API POST /api/devices/install failed: ${e.class.name}: ${e.message}"
        render contentType: 'application/json', status: 500,
            data: JsonOutput.toJson([ok: false, status: 'ERROR', message: "${e.class.simpleName}: ${e.message ?: 'No exception message'}"])
    }
}

def apiReconcile() {
    logInfo 'NAS Console API request received: POST /api/reconcile'
    try {
        if (!(atomicState.iotDevices instanceof Map) || !(atomicState.smartDevices instanceof Map) ||
            ((atomicState.iotDevices ?: [:]).isEmpty() && (atomicState.smartDevices ?: [:]).isEmpty())) {
            render contentType: 'application/json', status: 409, data: JsonOutput.toJson([ok: false, message: 'Synchronize the NAS device inventory before Hubitat reconciliation.'])
            return
        }
        scanHubitatDevices()
        Integer code = state.hubitatInventoryStatus == 'ERROR' ? 500 : 202
        render contentType: 'application/json', status: code, data: JsonOutput.toJson([ok: code == 202,
            message: 'Hubitat reconciliation requested.', status: state.hubitatInventoryStatus ?: 'UNKNOWN',
            scannedAt: state.hubitatInventoryScanAt ?: null, error: state.hubitatInventoryError ?: null])
    } catch (Exception e) {
        logError "NAS Console API POST /api/reconcile failed: ${e.class.name}: ${e.message}"
        render contentType: 'text/plain', status: 500, data: "KASA_API_RECONCILE_ERROR\n${e.class.name}: ${e.message ?: 'No exception message'}"
    }
}

// -----------------------------------------------------------------------------
// Main application UI — based on app_master_template_v1.2.2
// -----------------------------------------------------------------------------
def mainPage() {
    try { if (!state.accessToken) createAccessToken() } catch (ignored) { /* Enable OAuth in Apps Code first. */ }
    return dynamicPage(name: 'mainPage', title: '', install: true, uninstall: true) {
        section() {
            paragraph "<div style='background-color:#1A252F;color:#FFFFFF;padding:12px;border-radius:6px;text-align:center;margin-bottom:10px;'>" +
                "<h2 style='color:#FFFFFF;margin:0;font-size:20px;font-weight:600;'>Kasa-TPLink Device Manager</h2>" +
                "<span style='font-size:12px;opacity:0.85;'>Version ${version()} (${timeStamp()})</span></div>"
        }
        section('<b>Kasa Device Credentials (KLAP)</b>') {
            paragraph 'Enter your Kasa account credentials here once. The NAS Console retrieves derived KLAP authentication material from this Parent. The NAS performs the KLAP handshake and authenticated capability reads; credentials remain owned by Hubitat.'
            input name: 'userName', type: 'text', title: 'Kasa Account Email', required: false
            input name: 'userPassword', type: 'password', title: 'Kasa Account Password', required: false
        }
        section('<b>Kasa Device Management</b>') {
            paragraph "<a href='http://mykasa/' style='display:inline-block;background:#28a745;color:#ffffff;text-decoration:none;font-weight:600;padding:12px 20px;border-radius:6px;margin:4px 0;box-shadow:0 2px 4px rgba(0,0,0,0.22);'>🚀 Open Kasa Management Console</a>"
            paragraph 'Discover, authenticate, configure, install, and manage Kasa devices.'
            paragraph 'To manage devices, open the Kasa Management Console. This Parent page provides a read-only view of the latest device inventory received from the NAS Console.'
        }
        section('<b>Current Kasa Device Inventory (Read Only)</b>') {
            List nasRows = (state.kasaNasInventory instanceof List) ? state.kasaNasInventory : []
            paragraph "Last updated from NAS: ${state.kasaNasInventoryUpdatedAt ?: 'No NAS inventory received yet'} | ${nasRows.size()} device(s)"
            if (!nasRows) paragraph 'No NAS inventory has been synchronized yet. Open the Kasa Management Console and run Discover KASA Devices on Network.'
            else {
                String tableRows = nasRows.collect { row ->
                    String deviceName = (row.expectedName ?: row.alias ?: 'Kasa device').toString().replace('&','&amp;').replace('<','&lt;').replace('>','&gt;')
                    String modelName = (row.model ?: 'Unknown').toString().replace('&','&amp;').replace('<','&lt;').replace('>','&gt;')
                    String ip = (row.ip ?: '—').toString()
                    String mac = (row.mac ?: '—').toString()
                    String protocol = (row.protocol ?: 'Unknown').toString()
                    String service = (row.serviceFamily ?: row.deviceType ?: 'Unclassified').toString()
                    String capability = (row.capabilityEvaluationStatus ?: 'NOT TESTED').toString()
                    String auth = (row.authenticationStatus ?: 'NOT TESTED').toString()
                    String ownership = (row.hubitatStatus ?: 'NOT RECONCILED').toString()
                    "<tr><td>${deviceName}</td><td>${modelName}</td><td>${ip}</td><td>${mac}</td><td>${protocol}</td><td>${service}</td><td>${capability}</td><td>${auth}</td><td>${ownership}</td></tr>"
                }.join('')
                paragraph "<table style='width:100%;border-collapse:collapse;font-size:12px;'><thead><tr><th align='left'>Device</th><th align='left'>Model</th><th align='left'>IP</th><th align='left'>MAC</th><th align='left'>Protocol</th><th align='left'>Service</th><th align='left'>Capability Evaluation</th><th align='left'>Authentication</th><th align='left'>Hubitat</th></tr></thead><tbody>${tableRows}</tbody></table>"
            }
        }
        section('<b>NAS Console API — OAuth Connection</b>') {
            if (state.accessToken) {
                String base = getFullLocalApiServerUrl()
                String authenticatedBase = base
                paragraph 'The Hubitat Parent generates and owns this OAuth token. The NAS Console must send it as the Access Token value; do not enter a token into a Parent preference.'
                paragraph "API Base URL (Console setting): ${base}"
                paragraph "Access Token (Console setting): ${state.accessToken}"
                paragraph "Authenticated Status URL (browser diagnostic): ${authenticatedBase}/api/status?access_token=${state.accessToken}"
                paragraph "Authenticated Inventory URL: ${authenticatedBase}/api/inventory?access_token=${state.accessToken}"
                paragraph 'The API Base URL by itself is not an authenticated endpoint. Hubitat accepts the token as the access_token query parameter. The NAS Console should store the base URL and token separately, then append ?access_token=... to each Parent API request.'
            } else {
                paragraph 'OAuth token is not available yet. In Hubitat Apps Code, enable OAuth for this app, save the code, then reopen this app. The Parent will generate its token and display the connection values here.'
            }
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
    try { if (!state.accessToken) createAccessToken() } catch (ignored) { /* OAuth is enabled manually in Hubitat Apps Code. */ }
    // Debug remains off by default, including immediately after installation.
    // If explicitly enabled by the user, retain the existing 30-minute auto-disable.
    if (getSettingBool('logDebugEnable', false)) {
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
    String accountName = settings.userName?.toString()
    String accountPassword = settings.userPassword?.toString()
    if (!accountName || !accountPassword) return
    String encUsername = kasaDigestBytes('SHA-1', accountName.getBytes('UTF-8')).encodeHex().encodeAsBase64().toString()
    app.updateSetting('encUsername', [type: 'string', value: encUsername])
    String encPassword = accountPassword.trim().getBytes('UTF-8').encodeBase64().toString()
    app.updateSetting('encPassword', [type: 'string', value: encPassword])
    app.updateSetting('localHash', [type: 'string', value: genKlapLocalHash(accountName, accountPassword)])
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
private List buildDiscoveredRows() {
    Map allFound = [:]
    allFound.putAll(atomicState.iotDevices ?: [:])
    allFound.putAll(atomicState.smartDevices ?: [:])
    List hubDevices = getHubitatDeviceInventory()
    return allFound.collect { dni, data ->
        Map d = new LinkedHashMap(data ?: [:])
        Boolean supported = isSupportedForManager(d)
        List matches = hubDevices == null ? [] : findExistingDevices(dni.toString(), d, hubDevices)
        Map match = preferredExistingDevice(matches)
        String hasMac = normalizeDeviceId(d.mac ?: d.dni ?: dni)
        String classification = (match?.classification ?: '').toString()
        String status
        if (hubDevices == null) status = 'IDENTITY CHECK FAILED'
        else if (!hasMac) status = 'IDENTITY UNVERIFIED'
        else if (classification.startsWith('Existing — Legacy Kasa')) status = 'EXISTING - LEGACY KASA'
        else if (classification.startsWith('Existing — Legacy Tapo')) status = 'EXISTING - LEGACY TAPO'
        else if (match) status = 'ALREADY INSTALLED'
        else status = supported ? 'AVAILABLE' : 'NOT YET IMPLEMENTED'
        String protocol = (d.protocol ?: 'unknown').toString()
        [dni: dni.toString(), data: d, alias: (d.alias ?: 'Unnamed Kasa device').toString(),
         model: (d.model ?: d.type ?: 'Unknown model').toString(),
         ip: extractIp(d.baseUrl ?: d.devIp ?: d.deviceIP) ?: 'Unknown IP',
         protocol: protocol, status: status, existingName: match?.displayName, existingOwner: match?.classification]
    }.sort { a, b ->
        Integer protocolCompare = a.protocol.toString().compareToIgnoreCase(b.protocol.toString())
        protocolCompare != 0 ? protocolCompare : ipSortValue(a.ip) <=> ipSortValue(b.ip)
    }
}

private List getHubitatDeviceInventory() {
    if (!(state.hubitatInventory instanceof List) || !state.hubitatInventoryScanAt) return null
    return state.hubitatInventory
}

private List findExistingDevices(String dni, Map discovered, List hubDevices) {
    String discoveredMac = normalizeDeviceId(discovered.mac ?: discovered.dni ?: dni)
    String discoveredDni = normalizeDeviceId(dni)
    if (!discoveredMac && !discoveredDni) return []
    return (hubDevices ?: []).findAll { dev ->
        String normalizedDni = normalizeDeviceId(dev?.dni ?: dev?.deviceNetworkId)
        String normalizedMac = normalizeDeviceId(dev?.mac ?: dev?.deviceId ?: dev?.device_id)
        Boolean macMatch = (discoveredMac && (normalizedDni == discoveredMac || normalizedMac == discoveredMac)) ||
                           (discoveredDni && (normalizedDni == discoveredDni || normalizedMac == discoveredDni))
        macMatch && dev instanceof Map
    } as List
}

private Map preferredExistingDevice(List matches) {
    if (!matches) return null
    // If both a legacy record and a Kasa Manager child represent the same MAC,
    // Manager ownership takes precedence so the Console cannot offer a duplicate.
    return (matches.find { it?.parentAppId?.toString() == '1030' ||
                           (it?.classification ?: '').toString().contains('Kasa Manager') } ?: matches[0]) as Map
}

/**
 * Normalize Hubitat's undocumented devicesList JSON container. Accept a direct
 * array, common wrapper properties, or an object keyed by device ID.
 */
private String hubitatResponseType(Object value) {
    if (value == null) return 'null'
    if (value instanceof String) return 'String'
    if (value instanceof Map) return 'Map'
    if (value instanceof Collection) return 'Collection'
    if (value instanceof Number) return 'Number'
    if (value instanceof Boolean) return 'Boolean'
    return 'Other'
}

private List normalizeHubitatDeviceList(Object raw) {
    if (raw instanceof Collection) return new ArrayList(raw)
    if (!(raw instanceof Map)) {
        throw new IllegalStateException("Unexpected Hubitat devicesList response type: ${hubitatResponseType(raw)}")
    }
    Map response = raw as Map
    for (String key : ['devices', 'deviceList', 'items', 'results', 'rows', 'data']) {
        Object value = response[key]
        if (value instanceof Collection) return new ArrayList(value)
        if (value instanceof Map && !value.isEmpty() && value.values().every { it instanceof Map }) {
            return (value as Map).collect { mapKey, record ->
                Map item = new LinkedHashMap(record as Map)
                if (!item.id && !item.deviceId && !item.key) item._mapKey = mapKey.toString()
                return item
            }
        }
    }
    if (!response.isEmpty() && response.values().every { it instanceof Map }) {
        return response.collect { mapKey, record ->
            Map item = new LinkedHashMap(record as Map)
            if (!item.id && !item.deviceId && !item.key) item._mapKey = mapKey.toString()
            return item
        }
    }
    throw new IllegalStateException("Unsupported Hubitat devicesList JSON object; keys=${response.keySet().collect { it.toString() }.take(20)}")
}

private Object parseHubitatAdminJson(Object raw) {
    if (raw instanceof Map || raw instanceof Collection) return raw
    if (raw == null) return null
    return new JsonSlurper().parseText(raw.toString())
}

private Object getHubitatAdminJson(String path) {
    Map result = [data: null, error: null]
    String url = "http://127.0.0.1:8080${path}"
    httpGet([uri: url, contentType: 'application/json', timeout: 20, followRedirects: false]) { resp ->
        if (resp.status == 200) result.data = parseHubitatAdminJson(resp.data)
        else result.error = "HTTP ${resp.status} from ${path}"
    }
    if (result.error) throw new IllegalStateException(result.error.toString())
    if (result.data == null) throw new IllegalStateException("Empty response from ${path}")
    return result.data
}

private Boolean containsKasaMarker(Object value) {
    String text = (value ?: '').toString().toUpperCase()
    return text.contains('KASA') || text.contains('TPLINK') || text.contains('TP-LINK') || text.contains('TAPO')
}

private Boolean isIpInConfiguredRange(Object value) {
    String ip = extractIp(value)
    if (!ip) return false
    String subnet = (settings.lanSegment ?: getDefaultSubnet()).toString().trim()
    Integer low = settings.lowIP == null ? 20 : settings.lowIP.toString().toInteger()
    Integer high = settings.highIP == null ? 69 : settings.highIP.toString().toInteger()
    List octets = ip.tokenize('.')
    return octets.size() == 4 && ip.startsWith(subnet + '.') && (octets[3].toInteger() >= low) && (octets[3].toInteger() <= high)
}

private String classifyHubitatKasaRecord(Map row) {
    Integer parentAppId = row.parentAppId == null ? null : row.parentAppId.toString().toInteger()
    if (parentAppId == 536) return 'Existing — Legacy Kasa (App 536)'
    if (parentAppId == 733) return 'Existing — Legacy Tapo (App 733)'
    if (parentAppId == 1030) return 'Existing — Kasa Manager (App 1030)'
    String driver = (row.driverType ?: '').toString().toUpperCase()
    if (driver.contains('KASA') || driver.contains('TPLINK') || driver.contains('TP-LINK') || driver.contains('TAPO')) return 'Existing — Kasa/TP-Link Driver'
    String names = "${row.name ?: ''} ${row.label ?: ''} ${row.displayName ?: ''}".toUpperCase()
    if (names.contains('KASA') || names.contains('TPLINK') || names.contains('TP-LINK')) return 'Existing — Kasa/TP-Link Name'
    return 'Kasa/TP-Link Candidate — Ownership Unresolved'
}

void scanHubitatDevices() {
    Map allFound = [:]
    allFound.putAll(atomicState.iotDevices ?: [:])
    allFound.putAll(atomicState.smartDevices ?: [:])
    List discovered = allFound.collect { dni, data ->
        Map d = new LinkedHashMap(data ?: [:])
        [dni: dni.toString(), mac: normalizeDeviceId(d.mac ?: d.dni ?: dni),
         ip: extractIp(d.baseUrl ?: d.devIp ?: d.deviceIP)]
    }
    if (!discovered) {
        state.hubitatInventory = []
        state.hubitatInventoryScanAt = new Date().format('yyyy-MM-dd HH:mm:ss z', location.timeZone ?: TimeZone.getDefault())
        state.hubitatInventoryStatus = 'NETWORK DISCOVERY REQUIRED'
        state.hubitatInventoryError = 'Synchronize the NAS device inventory before Hubitat reconciliation.'
        atomicState.reconciliationProgress = [status: 'NETWORK DISCOVERY REQUIRED', completed: 0, total: 0,
            currentDevice: null, currentIp: null, startedAt: null, completedAt: null,
            error: state.hubitatInventoryError]
        atomicState.reconciliationProgressUpdatedAt = now()
        logWarn 'Hubitat reconciliation skipped: no network-discovered devices are available.'
        return
    }

    try {
        logInfo "Starting Hubitat reconciliation for ${discovered.size()} discovered network device(s)."
        state.hubitatInventoryStatus = 'RECONCILING'
        state.hubitatInventoryError = null
        atomicState.reconciliationProgress = [status: 'RUNNING', completed: 0, total: 0,
            currentDevice: 'Retrieving Hubitat device list', currentIp: null,
            startedAt: new Date().format("yyyy-MM-dd'T'HH:mm:ssXXX", location.timeZone ?: TimeZone.getDefault()),
            completedAt: null, error: null]
        atomicState.reconciliationProgressUpdatedAt = now()
        Object rawResponse = getHubitatAdminJson('/hub2/devicesList')
        List rawList = normalizeHubitatDeviceList(rawResponse)
        if (!rawList) throw new IllegalStateException("Hubitat devicesList contained no device records (response type=${hubitatResponseType(rawResponse)}).")
        List records = []
        rawList.each { entry ->
            Map data = (entry?.data instanceof Map) ? new LinkedHashMap(entry.data) : new LinkedHashMap(entry ?: [:])
            String deviceId = (data.id ?: data.deviceId ?: entry?.id ?: entry?._mapKey ?: entry?.key?.toString()?.replaceFirst(/^DEV-/, ''))?.toString()
            if (!deviceId) return
            String dni = (data.dni ?: data.deviceNetworkId ?: '').toString()
            String name = (data.name ?: '').toString()
            String label = (data.secondaryName ?: data.label ?: '').toString()
            String driverType = (data.type ?: data.deviceTypeName ?: '').toString()
            String normalizedDni = normalizeDeviceId(dni)
            Boolean macMatch = discovered.any { item -> item.mac && item.mac == normalizedDni }
            Boolean markerMatch = containsKasaMarker("${name} ${label} ${driverType}")
            if (macMatch || markerMatch) {
                records << [deviceId: deviceId, displayName: (label ?: name ?: "Hubitat Device ${deviceId}"),
                            name: name, label: label, driverType: driverType, dni: dni,
                            mac: normalizedDni ?: '', ip: extractIp(data.ip ?: data.deviceIP ?: data.deviceIp ?: dni),
                            source: data.source?.toString(), deviceTypeId: data.deviceTypeId?.toString(),
                            matchMethod: macMatch ? 'MAC/DNI' : 'Name/driver candidate']
            }
        }

        List inventory = []
        List errors = []
        atomicState.reconciliationProgress = [status: 'RUNNING', completed: 0, total: records.size(),
            currentDevice: null, startedAt: new Date().format("yyyy-MM-dd'T'HH:mm:ssXXX", location.timeZone ?: TimeZone.getDefault()),
            completedAt: null, error: null]
        atomicState.reconciliationProgressUpdatedAt = now()
        records.eachWithIndex { row, rowIndex ->
            atomicState.reconciliationProgress = [status: 'RUNNING', completed: rowIndex,
                total: records.size(), currentDevice: row.displayName ?: "Hubitat device ${row.deviceId}",
                currentIp: row.ip ?: null, startedAt: atomicState.reconciliationProgress.startedAt,
                completedAt: null, error: null]
            atomicState.reconciliationProgressUpdatedAt = now()
            try {
                Map full = (Map) getHubitatAdminJson("/device/fullJson/${row.deviceId}")
                Map device = (full.device instanceof Map) ? full.device : full
                Object parentAppId = device.parentAppId ?: full.parentApp?.id
                Object parentDeviceId = device.parentDeviceId
                row.parentAppId = parentAppId == null ? null : parentAppId.toString()
                row.parentDeviceId = parentDeviceId == null ? null : parentDeviceId.toString()
                Map deviceData = (device.data instanceof Map) ? device.data : [:]
                if (!row.mac) row.mac = normalizeDeviceId(deviceData.mac ?: deviceData.deviceId ?: deviceData.device_id)
                if (!row.ip) row.ip = extractIp(deviceData.ip ?: deviceData.deviceIP ?: deviceData.deviceIp ?: device.deviceNetworkId)
                if (!row.driverType) row.driverType = (device.typeName ?: device.deviceTypeName ?: deviceData.type ?: 'Unknown Driver').toString()
                row.classification = classifyHubitatKasaRecord(row)
                inventory << row
            } catch (err) {
                row.classification = 'Kasa/TP-Link Candidate — Details Unavailable'
                errors << "Device ${row.deviceId}: ${err.class.simpleName}: ${err.message}"
                inventory << row
            }
            atomicState.reconciliationProgress = [status: 'RUNNING', completed: rowIndex + 1,
                total: records.size(), currentDevice: (rowIndex + 1 < records.size()) ? (records[rowIndex + 1].displayName ?: "Hubitat device ${records[rowIndex + 1].deviceId}") : null,
                currentIp: (rowIndex + 1 < records.size()) ? (records[rowIndex + 1].ip ?: null) : null,
                startedAt: atomicState.reconciliationProgress.startedAt, completedAt: null, error: null]
            atomicState.reconciliationProgressUpdatedAt = now()
        }
        inventory = inventory.findAll { row -> row.matchMethod == 'MAC/DNI' || isIpInConfiguredRange(row.ip) }
            .sort { a, b -> (a.displayName ?: '').toString().toLowerCase() <=> (b.displayName ?: '').toString().toLowerCase() }
        state.hubitatInventory = inventory
        state.hubitatInventoryScanAt = new Date().format('yyyy-MM-dd HH:mm:ss z', location.timeZone ?: TimeZone.getDefault())
        state.hubitatInventoryStatus = errors ? 'PARTIAL' : 'COMPLETE'
        state.hubitatInventoryError = errors ? errors.join(' | ') : null
        atomicState.reconciliationProgress = [status: state.hubitatInventoryStatus,
            completed: records.size(), total: records.size(), currentDevice: null, currentIp: null,
            startedAt: atomicState.reconciliationProgress?.startedAt,
            completedAt: new Date().format("yyyy-MM-dd'T'HH:mm:ssXXX", location.timeZone ?: TimeZone.getDefault()),
            error: state.hubitatInventoryError]
        atomicState.reconciliationProgressUpdatedAt = now()
        if (state.kasaNasInventory instanceof List) {
            state.kasaNasInventory = state.kasaNasInventory.collect { row ->
                List matches = inventory.findAll { owned -> normalizeDeviceId(owned.mac ?: owned.dni) == normalizeDeviceId(row?.mac) }
                Map match = preferredExistingDevice(matches)
                match ? (row + [hubitatStatus: match.classification ?: 'OWNERSHIP MATCH', existingName: match.displayName, existingOwner: match.classification]) :
                    (row + [hubitatStatus: 'NOT OWNED', existingName: null, existingOwner: null])
            }
        }
        logInfo "Hubitat reconciliation completed: ${inventory.size()} related device record(s) from ${rawList.size()} hub devices; ${errors.size()} detail lookup error(s)."
    } catch (err) {
        state.hubitatInventoryStatus = 'ERROR'
        state.hubitatInventoryError = "${err.class.simpleName}: ${err.message}"
        atomicState.reconciliationProgress = [status: 'ERROR',
            completed: atomicState.reconciliationProgress?.completed ?: 0,
            total: atomicState.reconciliationProgress?.total ?: 0,
            currentDevice: null, currentIp: null,
            startedAt: atomicState.reconciliationProgress?.startedAt,
            completedAt: new Date().format("yyyy-MM-dd'T'HH:mm:ssXXX", location.timeZone ?: TimeZone.getDefault()),
            error: state.hubitatInventoryError]
        atomicState.reconciliationProgressUpdatedAt = now()
        logError "Hubitat administrative inventory failed: ${err.class.simpleName}: ${err.message}"
    }
}

private List selectedAddDeviceIds() {
    def selected = settings.selectedAddDevices
    if (selected == null) return []
    return (selected instanceof List ? selected : [selected]).collect { it.toString() }
}

private String inventoryRowText(Map row) {
    String authState = (row.data?.authenticationStatus ?: 'NOT TESTED').toString()
    String verification = authState == 'AUTHENTICATED' ? 'AUTHENTICATED' : (authState == 'AUTHENTICATION FAILED' ? authState : 'DISCOVERED — NOT AUTHENTICATED')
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
    // NAS diagnostic receives MAC values with hyphens; normalize separators first.
    String compact = value.toString().toUpperCase().replaceAll('[^0-9A-F]', '')
    return compact ==~ /[0-9A-F]{12}/ ? compact : ''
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
    if (atomicState.discoveryStatus == 'SCANNING') {
        logWarn 'Discovery request ignored because a scan is already running.'
        return
    }
    // Keep previously recorded XOR devices intact. XOR support remains dormant.
    atomicState.smartDevices = [:]
    atomicState.discoveryStatus = 'SCANNING'
    atomicState.discoveryCompletedAt = null
    atomicState.klapProbeTargets = []
    atomicState.klapProbeResponses = 0
    atomicState.klapProbeErrors = 0
    atomicState.pingTargets = []
    atomicState.pingResponsiveTargets = []
    atomicState.pingUnreachableTargets = []
    atomicState.pingErrors = 0
    atomicState.pingIndex = 0
    atomicState.pingAttempts = 0
    atomicState.discoveryRunStartedAt = new Date().format('yyyy-MM-dd HH:mm:ss z', location.timeZone ?: TimeZone.getDefault())
    atomicState.discoveryLastProgressMs = now()
    atomicState.discoveryLastProgressAt = new Date().format('HH:mm:ss z', location.timeZone ?: TimeZone.getDefault())
    atomicState.discoveryPhase = 'Initializing ping sweep'
    atomicState.discoveryProgress = "0 of ${(settings.highIP == null ? 69 : settings.highIP.toString().toInteger()) - (settings.lowIP == null ? 20 : settings.lowIP.toString().toInteger()) + 1}"
    atomicState.discoveryLastError = null
    atomicState.lastDiscoveryDiagnostics = 'Running ICMP reachability sweep'
    unschedule('pingNextAddress')
    unschedule('sendNextKlapProbe')
    unschedule('klapProbeTimeout')
    unschedule('discoveryWatchdog')
    logInfo "Starting single-ping reachability sweep for ${scanRangeLabel()} | ICMP count=1 | KLAP UDP 20002 only for ping responders"
    try {
        runIn(30, 'discoveryWatchdog', [overwrite: true])
        startPingSweep()
    } catch (err) {
        failDiscovery("Discovery failed while starting ICMP sweep: ${err.class.simpleName}: ${err.message}")
    }
}


void appButtonHandler(String buttonName) {
    if (buttonName == 'btnAuthenticateKlapDevice') authenticateSelectedKlapDevice()
    if (buttonName == 'btnKlapReadState') startSelectedKlapOperation('read')
    if (buttonName == 'btnKlapTurnOn') startSelectedKlapOperation('on')
    if (buttonName == 'btnKlapTurnOff') startSelectedKlapOperation('off')
    if (buttonName == 'btnSelectAllAvailable') {
        List ids = buildDiscoveredRows().findAll { it.status == 'AVAILABLE' }.collect { it.dni }
        app.updateSetting('selectedAddDevices', [type: 'enum', value: ids])
    }
    if (buttonName == 'btnUnselectAllAvailable') {
        app.removeSetting('selectedAddDevices')
    }
}


// -----------------------------------------------------------------------------
// KLAP authentication test — app-owned flow, independent of driver globals.
// Only handshake1/handshake2 are exercised; no device command is sent.
// -----------------------------------------------------------------------------
private void startAutomaticKlapAuthentication() {
    if (!settings.userName || !settings.userPassword) {
        atomicState.lastKlapAuthenticationMessage = 'Automatic KLAP authentication skipped: Kasa account credentials are not configured.'
        logWarn 'Automatic KLAP authentication skipped because saved Kasa credentials are missing.'
        return
    }
    Map inventory = new LinkedHashMap(atomicState.smartDevices ?: [:])
    inventory.each { dni, dev ->
        if (dev instanceof Map && !(dev.protocol ?: '').toString().equalsIgnoreCase('klap')) {
            Map updated = new LinkedHashMap(dev)
            updated.authenticationStatus = 'UNSUPPORTED'
            updated.authenticationMessage = 'KLAP authentication test is not applicable to this device protocol.'
            inventory[dni] = updated
        }
    }
    atomicState.smartDevices = inventory
    if (state.kasaNasInventory instanceof List) {
        state.kasaNasInventory = state.kasaNasInventory.collect { row ->
            Map updated = inventory[normalizeDeviceId(row?.mac)] as Map
            updated ? (row + [authenticationStatus: updated.authenticationStatus ?: row.authenticationStatus, authenticationMessage: updated.authenticationMessage ?: row.authenticationMessage]) : row
        }
    }
    List queue = inventory.findAll { dni, dev ->
        (dev instanceof Map) && (dev.protocol ?: '').toString().equalsIgnoreCase('klap')
    }.collect { dni, dev -> dni.toString() }

    atomicState.klapAuthQueue = queue
    atomicState.klapAuthQueueIndex = 0
    atomicState.klapAuthQueueSuccess = 0
    atomicState.klapAuthQueueFailure = 0
    atomicState.klapAuthQueueTotal = queue.size()

    if (!queue) {
        atomicState.lastKlapAuthenticationMessage = 'No discovered KLAP devices were available to authenticate.'
        logInfo atomicState.lastKlapAuthenticationMessage
        return
    }
    logInfo "Starting automatic sequential KLAP authentication for ${queue.size()} discovered device(s). Credentials are not logged."
    authenticateNextQueuedKlapDevice()
}

private void authenticateNextQueuedKlapDevice() {
    if (atomicState.klapAuthInProgress == true) return
    List queue = (atomicState.klapAuthQueue instanceof List) ? atomicState.klapAuthQueue : []
    Integer index = (atomicState.klapAuthQueueIndex ?: 0) as Integer

    if (index >= queue.size()) {
        Integer succeeded = (atomicState.klapAuthQueueSuccess ?: 0) as Integer
        Integer failed = (atomicState.klapAuthQueueFailure ?: 0) as Integer
        atomicState.lastKlapAuthenticationMessage = "Automatic KLAP authentication complete: ${succeeded} succeeded, ${failed} failed, ${queue.size()} attempted."
        logInfo atomicState.lastKlapAuthenticationMessage
        atomicState.klapAuthQueue = []
        return
    }

    String dni = queue[index].toString()
    Map dev = (atomicState.smartDevices ?: [:])[dni] as Map
    if (!dev || !(dev.protocol ?: '').toString().equalsIgnoreCase('klap')) {
        atomicState.klapAuthQueueIndex = index + 1
        runIn(1, 'authenticateNextQueuedKlapDevice')
        return
    }

    String localHash = genKlapLocalHash(settings.userName.toString(), settings.userPassword.toString())
    Map context = [dni: dni, baseUrl: dev.baseUrl, alias: dev.alias, model: dev.model,
                   localHash: localHash, attempt: 'primary', localSeed: getSeed(16), automatic: true]
    atomicState.klapAuthInProgress = true
    updateKlapAuthenticationRecord(dni, 'AUTHENTICATING', null)
    atomicState.lastKlapAuthenticationMessage = "Authenticating ${dev.model ?: 'Kasa device'} at ${extractIp(dev.baseUrl)} (${index + 1} of ${queue.size()})"
    logTrace "Starting KLAP authentication ${index + 1}/${queue.size()} for ${dev.model ?: 'Kasa device'} at ${extractIp(dev.baseUrl)}."
    sendManagerKlapHandshake1(context)
}

void authenticateSelectedKlapDevice() {
    String dni = settings.selectedAuthDevice?.toString()
    if (!dni) {
        logWarn 'KLAP authentication not started: select one discovered device first.'
        atomicState.lastKlapAuthenticationMessage = 'Select one discovered KLAP device.'
        return
    }
    if (!settings.userName || !settings.userPassword) {
        atomicState.lastKlapAuthenticationMessage = 'Kasa account email and password are required.'
        logWarn 'KLAP authentication not started: credentials are missing.'
        return
    }
    Map inventory = new LinkedHashMap(atomicState.smartDevices ?: [:])
    Map dev = inventory[dni]
    if (!dev || (dev.protocol ?: '').toString().toLowerCase() != 'klap') {
        atomicState.lastKlapAuthenticationMessage = 'Selected device is not in the discovered KLAP inventory.'
        return
    }
    if (atomicState.klapAuthInProgress == true) {
        atomicState.lastKlapAuthenticationMessage = 'Another KLAP authentication attempt is already running.'
        return
    }
    String localHash = genKlapLocalHash(settings.userName.toString(), settings.userPassword.toString())
    Map context = [dni: dni, baseUrl: dev.baseUrl, alias: dev.alias, model: dev.model,
                   localHash: localHash, attempt: 'primary', localSeed: getSeed(16)]
    atomicState.klapAuthInProgress = true
    atomicState.lastKlapAuthenticationMessage = "Authenticating ${dev.model} at ${extractIp(dev.baseUrl)}"
    updateKlapAuthenticationRecord(dni, 'AUTHENTICATING', null)
    logInfo "Starting KLAP authentication test for ${dev.model} at ${extractIp(dev.baseUrl)}; credentials are not logged."
    sendManagerKlapHandshake1(context)
}

private void sendManagerKlapHandshake1(Map context) {
    Map params = [uri: "${context.baseUrl}/handshake1", headers: ['Connection': 'close'],
                  body: context.localSeed, contentType: 'application/octet-stream',
                  requestContentType: 'application/octet-stream', timeout: 8]
    try {
        asynchttpPost('parseManagerKlapHandshake1', params, context)
    } catch (err) {
        finishManagerKlapAuthentication(context, false,
            "Could not send handshake1: ${err.class.simpleName}: ${err.message}")
    }
}

void parseManagerKlapHandshake1(resp, context) {
    try {
        if (resp?.status != 200 || resp?.data == null) {
            finishManagerKlapAuthentication(context, false,
                "Handshake1 HTTP failure: ${resp?.status ?: 'no response'} ${resp?.errorMessage ?: ''}".trim())
            return
        }
        byte[] seedData = resp.data.toString().decodeBase64()
        if (!seedData || seedData.length < 48) {
            finishManagerKlapAuthentication(context, false, 'Handshake1 response was shorter than the expected 48 bytes.')
            return
        }
        byte[] remoteSeed = copyByteRange(seedData, 0, 16)
        byte[] serverHash = copyByteRange(seedData, 16, 48)
        byte[] localHashBytes = context.localHash.toString().decodeBase64()
        byte[] expectedHash = kasaDigestBytes('SHA-256', combineByteArrays([context.localSeed, remoteSeed, localHashBytes]))
        if (!byteArraysEqual(expectedHash, serverHash)) {
            if (context.attempt == 'primary') {
                Map retry = new LinkedHashMap(context)
                retry.attempt = 'alternate'
                retry.localHash = genKlapLocalHash('test@tp-link.net', 'test')
                retry.localSeed = getSeed(16)
                logInfo "Primary KLAP credential hash was rejected by ${extractIp(context.baseUrl)}; trying the legacy alternate hash once."
                sendManagerKlapHandshake1(retry)
                return
            }
            finishManagerKlapAuthentication(context, false, 'Device rejected both the account credential hash and the legacy alternate hash.')
            return
        }
        def cookieHeader = resp.headers?.get('Set-Cookie')
        String cookieText = cookieHeader == null ? '' : cookieHeader.toString()
        int colon = cookieText.indexOf(':')
        if (colon >= 0) cookieText = cookieText.substring(colon + 1).trim()
        String cookie = cookieText.tokenize(';') ? cookieText.tokenize(';')[0].trim() : ''
        if (!cookie) {
            finishManagerKlapAuthentication(context, false, 'Handshake1 hash verified, but the response did not include a session cookie.')
            return
        }
        byte[] ivSeed = combineByteArrays(['iv'.getBytes('UTF-8'), context.localSeed, remoteSeed, localHashBytes])
        byte[] fullIv = kasaDigestBytes('SHA-256', ivSeed)
        byte[] loginHash = combineByteArrays([remoteSeed, context.localSeed, localHashBytes])
        Map next = new LinkedHashMap(context)
        next << [cookie: cookie, remoteSeed: remoteSeed, encIv: copyByteRange(fullIv, 0, 12),
                 encKey: copyByteRange(kasaDigestBytes('SHA-256', combineByteArrays(['lsk'.getBytes('UTF-8'), context.localSeed, remoteSeed, localHashBytes])), 0, 16),
                 encSig: copyByteRange(kasaDigestBytes('SHA-256', combineByteArrays(['ldk'.getBytes('UTF-8'), context.localSeed, remoteSeed, localHashBytes])), 0, 28),
                 loginBody: kasaDigestBytes('SHA-256', loginHash)]
        sendManagerKlapHandshake2(next)
    } catch (err) {
        finishManagerKlapAuthentication(context, false, "Handshake1 processing error: ${err.class.simpleName}: ${err.message}")
    }
}

private void sendManagerKlapHandshake2(Map context) {
    Map params = [uri: "${context.baseUrl}/handshake2", body: context.loginBody,
                  timeout: 8, headers: ['Cookie': context.cookie, 'Connection': 'close'],
                  contentType: 'application/octet-stream', requestContentType: 'application/octet-stream']
    try {
        asynchttpPost('parseManagerKlapHandshake2', params, context)
    } catch (err) {
        finishManagerKlapAuthentication(context, false,
            "Could not send handshake2: ${err.class.simpleName}: ${err.message}")
    }
}

void parseManagerKlapHandshake2(resp, context) {
    if (resp?.status == 200) {
        if (context?.operation) {
            sendManagerKlapOperation(context)
        } else {
            finishManagerKlapAuthentication(context, true, 'KLAP handshake1 and handshake2 succeeded. Device authenticated; no control command was sent.')
        }
        return
    }
    if (context.attempt == 'primary') {
        Map retry = new LinkedHashMap(context)
        retry.localHash = genKlapLocalHash('test@tp-link.net', 'test')
        retry.attempt = 'alternate'
        retry.localSeed = getSeed(16)
        // Discard all session material from the rejected primary attempt.
        ['cookie', 'remoteSeed', 'encIv', 'encKey', 'encSig', 'loginBody', 'seqNo', 'operationSeq'].each { retry.remove(it) }
        logInfo "Primary KLAP handshake2 was rejected by ${extractIp(context.baseUrl)}; retrying once with the legacy alternate hash."
        sendManagerKlapHandshake1(retry)
        return
    }
    finishManagerKlapAuthentication(context, false,
        "Handshake2 failed: HTTP ${resp?.status ?: 'no response'} ${resp?.errorMessage ?: ''}".trim())
}


// -----------------------------------------------------------------------------
// Explicit KLAP operational test. Every operation creates a fresh authenticated
// session, sends one encrypted request, and records the device's response.
// No physical command is sent without a direct user button action.
// -----------------------------------------------------------------------------
private void startSelectedKlapOperation(String operation) {
    String dni = settings.selectedKlapTestDevice?.toString()
    Map dev = (atomicState.smartDevices ?: [:])[dni] as Map
    if (!dni || !dev || (dev.protocol ?: '').toString().toLowerCase() != 'klap') {
        atomicState.lastKlapOperationMessage = 'Select a discovered KLAP device first.'
        logWarn atomicState.lastKlapOperationMessage
        return
    }
    if (!settings.userName || !settings.userPassword) {
        atomicState.lastKlapOperationMessage = 'Kasa account email and password are required.'
        logWarn atomicState.lastKlapOperationMessage
        return
    }
    if (atomicState.klapAuthInProgress == true || atomicState.klapOperationInProgress == true) {
        atomicState.lastKlapOperationMessage = 'Another KLAP authentication or operation is already running.'
        return
    }
    if (!(operation in ['read', 'on', 'off'])) {
        atomicState.lastKlapOperationMessage = 'Unsupported operational test.'
        return
    }
    Map context = [
        dni: dni,
        baseUrl: dev.baseUrl,
        alias: dev.alias,
        model: dev.model,
        localHash: genKlapLocalHash(settings.userName.toString(), settings.userPassword.toString()),
        attempt: 'primary',
        localSeed: getSeed(16),
        operation: operation
    ]
    atomicState.klapAuthInProgress = true
    atomicState.klapOperationInProgress = true
    atomicState.lastKlapOperationMessage = "${operation.toUpperCase()} test starting for ${dev.alias ?: dev.model} at ${extractIp(dev.baseUrl)}"
    logInfo "Starting user-requested KLAP ${operation.toUpperCase()} operation for ${dev.model} at ${extractIp(dev.baseUrl)}."
    sendManagerKlapHandshake1(context)
}

private void sendManagerKlapOperation(Map context) {
    try {
        List requests = []
        if (context.operation == 'on' || context.operation == 'off') {
            requests << [method: 'set_device_info', params: [device_on: (context.operation == 'on')]]
        }
        requests << [method: 'get_device_info']
        requests << [method: 'component_nego']
        Map cmdBody = [method: 'multipleRequest', params: [requests: requests]]
        String json = new groovy.json.JsonBuilder(cmdBody).toString()
        Integer seq = ((context.seqNo ?: 0) as Integer) + 1
        byte[] seqBytes = integerToByteArray(seq)
        byte[] iv = combineByteArrays([context.encIv, seqBytes])
        javax.crypto.Cipher cipher = javax.crypto.Cipher.getInstance('AES/CBC/PKCS5Padding')
        javax.crypto.spec.SecretKeySpec key = new javax.crypto.spec.SecretKeySpec(context.encKey as byte[], 'AES')
        cipher.init(javax.crypto.Cipher.ENCRYPT_MODE, key, new javax.crypto.spec.IvParameterSpec(iv))
        byte[] cipherText = cipher.doFinal(json.getBytes('UTF-8'))
        byte[] signature = kasaDigestBytes('SHA-256', combineByteArrays([context.encSig, seqBytes, cipherText]))
        byte[] requestBody = combineByteArrays([signature, cipherText])
        context.operationSeq = seq
        Map params = [
            uri: "${context.baseUrl}/request?seq=${seq}",
            headers: ['Cookie': context.cookie, 'Connection': 'close'],
            body: requestBody,
            contentType: 'application/octet-stream',
            requestContentType: 'application/octet-stream',
            timeout: 10
        ]
        asynchttpPost('parseManagerKlapOperation', params, context)
    } catch (err) {
        finishManagerKlapOperation(context, false,
            "Could not send encrypted KLAP operation: ${err.class.simpleName}: ${err.message}", null)
    }
}

void parseManagerKlapOperation(resp, context) {
    try {
        if (resp?.status != 200 || resp?.data == null) {
            finishManagerKlapOperation(context, false,
                "KLAP request failed: HTTP ${resp?.status ?: 'no response'} ${resp?.errorMessage ?: ''}".trim(), null)
            return
        }
        byte[] packet = resp.data.toString().decodeBase64()
        if (packet == null || packet.length <= 32) {
            finishManagerKlapOperation(context, false, 'KLAP response was empty or shorter than its 32-byte signature.', null)
            return
        }
        byte[] cipherText = copyByteRange(packet, 32, packet.length)
        byte[] seqBytes = integerToByteArray((context.operationSeq ?: 0) as Integer)
        byte[] iv = combineByteArrays([context.encIv, seqBytes])
        javax.crypto.Cipher cipher = javax.crypto.Cipher.getInstance('AES/CBC/PKCS5Padding')
        javax.crypto.spec.SecretKeySpec key = new javax.crypto.spec.SecretKeySpec(context.encKey as byte[], 'AES')
        cipher.init(javax.crypto.Cipher.DECRYPT_MODE, key, new javax.crypto.spec.IvParameterSpec(iv))
        String clearText = new String(cipher.doFinal(cipherText), 'UTF-8')
        Map response = new groovy.json.JsonSlurper().parseText(clearText) as Map
        Boolean ok = (response.error_code == null || response.error_code == 0)
        List replies = response?.result?.responses instanceof List ? response.result.responses : []
        Map failedReply = replies.find { it.error_code != null && it.error_code != 0 }
        if (failedReply) ok = false
        Map infoReply = replies.find { it.method == 'get_device_info' }
        Map info = infoReply?.result instanceof Map ? infoReply.result : null
        String stateText = info?.device_on == null ? 'not reported' : (info.device_on ? 'ON' : 'OFF')
        String message = "KLAP ${context.operation.toString().toUpperCase()} response received; device_on=${stateText}; protocol error_code=${response.error_code ?: 0}."
        if (context.operation == 'read') {
            message = "KLAP state read completed; device_on=${stateText}; protocol error_code=${response.error_code ?: 0}."
            if (info?.device_on == null) {
                ok = false
                message += ' The response did not include a device_on state value.'
            }
        } else if (info?.device_on != null) {
            Boolean expected = context.operation == 'on'
            ok = ok && (info.device_on == expected)
            message = "KLAP ${context.operation.toString().toUpperCase()} command returned device_on=${stateText}; " +
                (info.device_on == expected ? 'returned state matches requested state.' : 'returned state does NOT match requested state.')
        } else {
            message += ' The response did not include get_device_info state, so physical state is not verified.'
            ok = false
        }
        finishManagerKlapOperation(context, ok, message, response)
    } catch (err) {
        finishManagerKlapOperation(context, false,
            "KLAP response processing failed: ${err.class.simpleName}: ${err.message}", null)
    }
}

private void finishManagerKlapOperation(Map context, Boolean success, String message, Map response) {
    atomicState.klapAuthInProgress = false
    atomicState.klapOperationInProgress = false
    atomicState.lastKlapOperationAt = timeStamp()
    atomicState.lastKlapOperationMessage = "${context?.model ?: 'Kasa device'} at ${extractIp(context?.baseUrl)}: ${message}"
    if (response != null) {
        // Store only the parsed response for diagnostics; never store credentials,
        // cookies, seeds, or derived session keys in persistent state.
        atomicState.lastKlapOperationResponse = response
    }
    if (success) logInfo atomicState.lastKlapOperationMessage
    else logWarn atomicState.lastKlapOperationMessage
    // Handshake2 succeeded even if the subsequent command or response failed.
    updateKlapAuthenticationRecord(context.dni.toString(), 'AUTHENTICATED',
        success ? 'KLAP session and operational request succeeded.' : 'KLAP handshake succeeded; operational request failed or could not be verified.')
}

private void finishManagerKlapAuthentication(Map context, Boolean success, String message) {
    atomicState.klapAuthInProgress = false
    if (context?.operation) {
        atomicState.klapOperationInProgress = false
        atomicState.lastKlapOperationAt = timeStamp()
        atomicState.lastKlapOperationMessage = "${context.model ?: 'Kasa device'} at ${extractIp(context.baseUrl)}: " +
            (success ? 'KLAP authentication succeeded; operation was not completed.' : message)
    }
    String status = success ? 'AUTHENTICATED' : 'AUTHENTICATION FAILED'
    updateKlapAuthenticationRecord(context.dni.toString(), status, message)
    atomicState.lastKlapAuthenticationMessage = "${context.model} at ${extractIp(context.baseUrl)}: ${message}"
    if (success) logInfo "KLAP authentication succeeded for ${context.model} at ${extractIp(context.baseUrl)}."
    else logWarn "KLAP authentication failed for ${context.model} at ${extractIp(context.baseUrl)}: ${message}"
    if (context.automatic == true) {
        if (success) atomicState.klapAuthQueueSuccess = ((atomicState.klapAuthQueueSuccess ?: 0) as Integer) + 1
        else atomicState.klapAuthQueueFailure = ((atomicState.klapAuthQueueFailure ?: 0) as Integer) + 1
        atomicState.klapAuthQueueIndex = ((atomicState.klapAuthQueueIndex ?: 0) as Integer) + 1
        runIn(2, 'authenticateNextQueuedKlapDevice')
    }
}

private void updateKlapAuthenticationRecord(String dni, String status, String message) {
    Map inventory = new LinkedHashMap(atomicState.smartDevices ?: [:])
    if (inventory[dni] instanceof Map) {
        Map record = new LinkedHashMap(inventory[dni])
        record.authenticationStatus = status
        record.authenticationMessage = message
        inventory[dni] = record
        atomicState.smartDevices = inventory
    }
    Map statuses = new LinkedHashMap(atomicState.klapAuthenticationStatus ?: [:])
    statuses[dni] = status
    atomicState.klapAuthenticationStatus = statuses
    if (state.kasaNasInventory instanceof List) {
        state.kasaNasInventory = state.kasaNasInventory.collect { row ->
            normalizeDeviceId(row?.mac) == normalizeDeviceId(dni) ?
                (row + [authenticationStatus: status, authenticationMessage: message]) : row
        }
    }
}

private String childDniFor(String sourceDni) { return "TPKASA-${sourceDni}" }

private Boolean isIotKlapDevice(Map data) {
    String deviceType = (data.deviceType ?: '').toString().toUpperCase()
    String serviceFamily = (data.serviceFamily ?: data.protocolFamily ?: '').toString().toUpperCase()
    String type = (data.type ?: '').toString().toUpperCase()
    return deviceType.contains('IOT.SMARTPLUGSWITCH') ||
        serviceFamily == 'IOT' || serviceFamily.contains('IOT.SMARTPLUGSWITCH') ||
        type.contains('IOT.SMARTPLUGSWITCH')
}


private Boolean isSmartKlapDevice(Map data) {
    String deviceType = (data.deviceType ?: '').toString().toUpperCase()
    String serviceFamily = (data.serviceFamily ?: data.protocolFamily ?: '').toString().toUpperCase()
    String type = (data.type ?: '').toString().toUpperCase()
    return deviceType.contains('SMART.KASASWITCH') ||
        serviceFamily == 'SMART' || serviceFamily.contains('SMART.KASASWITCH') ||
        type.contains('SMART.KASASWITCH')
}

private Boolean isSupportedForManager(Map data) {
    String protocol = (data.protocol ?: '').toString().toLowerCase()
    String model = (data.model ?: '').toString().toUpperCase()
    if (protocol == 'xor') return model.startsWith('KS200')
    if (protocol == 'klap') {
        if (model.startsWith('KS200')) return true
        if (model.startsWith('HS220')) return isIotKlapDevice(data) || isSmartKlapDevice(data)
    }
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

/**
 * Child-driver credential bridge. The Parent retains account credentials and
 * precomputed KLAP hashes; a child may request only one derived hash at a time.
 * No plaintext username/password is exposed through this interface.
 */
String getKlapLocalHashForChild(Boolean alternate = false) {
    String value = alternate ? settings.altLocalHash?.toString() : settings.localHash?.toString()
    if (!value) {
        createSecureCreds()
        value = alternate ? settings.altLocalHash?.toString() : settings.localHash?.toString()
    }
    return value
}

/**
 * Explicit, guarded installation for supported KS200 and HS220 IoT/KLAP devices.
 * The source identity is the normalized MAC used as the discovery-map key. This
 * method never adopts or edits an existing Hubitat device record and never sends
 * an ON/OFF command to the physical switch.
 */
Map installKasaChild(String requestedDni, String requestedLabel = null) {
    String sourceDni = normalizeDeviceId(requestedDni)
    if (!sourceDni || sourceDni.length() != 12) {
        return [ok: false, status: 'INVALID_IDENTITY', message: 'The supplied device identity is not a valid 12-character MAC address.']
    }

    String childDni = childDniFor(sourceDni)
    def existingChild = getChildDevice(childDni)
    if (existingChild) {
        return [ok: true, status: 'ALREADY_INSTALLED', childDni: childDni,
                childId: existingChild.id?.toString(), name: existingChild.displayName,
                message: 'This device is already installed as a manager-owned child.']
    }

    if (state.hubitatInventoryStatus != 'COMPLETE' || !(state.hubitatInventory instanceof List) || !state.hubitatInventoryScanAt) {
        return [ok: false, status: 'NOT_READY', message: 'Run a successful, complete Hubitat ownership reconciliation before installation.']
    }

    Map discovered = (atomicState.smartDevices ?: [:])[sourceDni] as Map
    if (!discovered) discovered = (atomicState.iotDevices ?: [:])[sourceDni] as Map
    if (!discovered) return [ok: false, status: 'NOT_FOUND', message: 'The supplied MAC was not found in the current Parent discovery inventory.']

    String protocol = (discovered.protocol ?: '').toString().toUpperCase()
    String model = (discovered.model ?: '').toString().toUpperCase()
    String auth = (discovered.authenticationStatus ?: '').toString().toUpperCase()
    String mac = normalizeDeviceId(discovered.mac ?: discovered.dni ?: sourceDni)
    Boolean isKs200 = model.startsWith('KS200')
    Boolean isHs220 = model.startsWith('HS220') && (isIotKlapDevice(discovered) || isSmartKlapDevice(discovered))
    if (protocol != 'KLAP' || !(isKs200 || isHs220) || !isSupportedForManager(discovered)) {
        return [ok: false, status: 'UNSUPPORTED', message: "Supported installation models are KS200 KLAP and HS220 IoT/Smart KLAP only; other models and protocols are excluded (model=${model}, protocol=${protocol}, deviceType=${discovered.deviceType ?: discovered.type ?: 'unknown'})."]
    }
    String driverName = isHs220 ? 'Kasa-TPLink HS220' : 'Kasa-TPLink KS200'
    String modelLabel = isHs220 ? 'HS220' : 'KS200'
    if (mac != sourceDni) {
        return [ok: false, status: 'IDENTITY_MISMATCH', message: 'The discovered MAC does not match the requested device identity.']
    }
    if (auth != 'AUTHENTICATED') {
        return [ok: false, status: 'NOT_READY', message: "KLAP authentication is ${auth ?: 'not recorded'}. Complete authentication before installation."]
    }
    if (isSmartKlapDevice(discovered) && (discovered.capabilityEvaluationStatus ?: '').toString().toUpperCase() != 'VERIFIED_RESPONSE') {
        return [ok: false, status: 'NOT_READY', message: 'SmartProtocol capability evaluation has not returned a verified device response. Run NAS authentication/capability evaluation again before installation.']
    }
    String baseUrl = (discovered.baseUrl ?: '').toString().replaceAll('/+$', '')
    if (!(baseUrl ==~ /^https?:\/\/.+:\d+\/app$/)) {
        return [ok: false, status: 'INVALID_ENDPOINT', message: 'The discovered KLAP endpoint is missing or malformed.']
    }

    List conflicts = (state.hubitatInventory ?: []).findAll { row ->
        normalizeDeviceId(row?.mac ?: row?.dni ?: row?.deviceNetworkId) == sourceDni
    } as List
    Map managerConflict = conflicts.find { row ->
        row?.parentAppId?.toString() == '1030' ||
        (row?.classification ?: '').toString().contains('Kasa Manager')
    } as Map
    if (managerConflict) {
        return [ok: false, status: 'ALREADY_OWNED', existingName: managerConflict.displayName,
                existingOwner: managerConflict.classification, existingDeviceId: managerConflict.deviceId?.toString(),
                message: "This device is already represented by a Kasa Manager child '${managerConflict.displayName ?: 'unnamed'}'. Duplicate Manager installation is not allowed."]
    }
    Map nonLegacyConflict = conflicts.find { row ->
        String classification = (row?.classification ?: '').toString()
        !(classification.startsWith('Existing — Legacy Kasa') || classification.startsWith('Existing — Legacy Tapo'))
    } as Map
    if (nonLegacyConflict) {
        return [ok: false, status: 'ALREADY_OWNED', existingName: nonLegacyConflict.displayName,
                existingOwner: nonLegacyConflict.classification, existingDeviceId: nonLegacyConflict.deviceId?.toString(),
                message: "This MAC matches Hubitat device '${nonLegacyConflict.displayName ?: 'unnamed'}' (${nonLegacyConflict.classification ?: 'ownership unresolved'}). Only identified Legacy Kasa/Tapo records may be duplicated."]
    }

    String friendlyName = requestedLabel?.trim()
    if (!friendlyName) friendlyName = (discovered.alias ?: "Kasa ${modelLabel} ${sourceDni}").toString()
    Map options = [name: friendlyName, label: friendlyName, isComponent: false]
    def child = addChildDevice('jshimota', driverName, childDni, options)
    if (!child) throw new IllegalStateException('Hubitat did not return the newly created child device.')
    child.updateDataValue('sourceDni', sourceDni)
    child.updateDataValue('mac', mac)
    child.updateDataValue('ip', extractIp(baseUrl) ?: '')
    child.updateDataValue('baseUrl', baseUrl)
    child.updateDataValue('model', discovered.model.toString())
    child.updateDataValue('protocol', 'KLAP')
    child.updateDataValue('manufacturer', 'TP-Link')
    child.updateDataValue('deviceType', (discovered.type ?: discovered.deviceType ?: 'Switch').toString())
    child.updateDataValue('alias', friendlyName)
    logInfo "Installed ${modelLabel} child '${friendlyName}' for MAC ${sourceDni}; driver=${driverName}, child DNI ${childDni}. No physical command was sent."
    return [ok: true, status: 'INSTALLED', childDni: childDni, childId: child.id?.toString(),
            name: child.displayName, model: discovered.model, ip: extractIp(baseUrl),
            message: "${modelLabel} child device created using ${driverName}. Initial device communication remains user-triggered."]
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
    // Retained legacy entry point for compatibility. Active discovery is handled
    // by sendKlapDiscoveryRequests() and intentionally does not run XOR/20004.
    return [status: 'legacy discovery path inactive', activeProtocol: 'KLAP', port: 20002]
}

private void startPingSweep() {
    String subnet = (settings.lanSegment ?: getDefaultSubnet()).toString().trim()
    Integer low = settings.lowIP == null ? 20 : settings.lowIP.toString().toInteger()
    Integer high = settings.highIP == null ? 69 : settings.highIP.toString().toInteger()
    List targets = []
    for (int host = low; host <= high; host++) targets << "${subnet}.${host}"
    atomicState.pingTargets = targets
    atomicState.pingResponsiveTargets = []
    atomicState.pingUnreachableTargets = []
    atomicState.pingIndex = 0
    atomicState.pingAttempts = 0
    atomicState.pingErrors = 0
    logInfo "ICMP sweep: ${targets.size()} addresses; exactly one ping per address; no KLAP fallback for failures"
    pingNextAddress()
}

void pingNextAddress() {
    if (atomicState.discoveryStatus != 'SCANNING') return
    try {
        List targets = (atomicState.pingTargets instanceof List) ? atomicState.pingTargets : []
        Integer index = (atomicState.pingIndex ?: 0) as Integer
        if (index >= targets.size()) {
            atomicState.discoveryPhase = 'Starting KLAP discovery'
            touchDiscoveryProgress("Ping sweep complete: ${targets.size()} of ${targets.size()}")
            sendKlapDiscoveryRequests((atomicState.pingResponsiveTargets ?: []) as List)
            return
        }
        String ip = targets[index].toString()
        atomicState.pingCurrentIp = ip
        atomicState.pingAttempts = index + 1
        atomicState.discoveryPhase = 'ICMP reachability sweep'
        touchDiscoveryProgress("Ping ${index + 1} of ${targets.size()} — ${ip}")
        try {
            def pingResult = hubitat.helper.NetworkUtils.ping(ip, 1)
            Integer received = (pingResult?.packetsReceived ?: 0) as Integer
            if (received > 0) {
                List responsive = (atomicState.pingResponsiveTargets instanceof List) ? atomicState.pingResponsiveTargets : []
                responsive << ip
                atomicState.pingResponsiveTargets = responsive
                logTrace "ICMP ping ${index + 1}/${targets.size()} -> ${ip}: reachable (received=${received}, loss=${pingResult?.packetLoss}%)"
            } else {
                List unreachable = (atomicState.pingUnreachableTargets instanceof List) ? atomicState.pingUnreachableTargets : []
                unreachable << ip
                atomicState.pingUnreachableTargets = unreachable
                logTrace "ICMP ping ${index + 1}/${targets.size()} -> ${ip}: unreachable; KLAP probe skipped"
            }
        } catch (err) {
            atomicState.pingErrors = (atomicState.pingErrors ?: 0) + 1
            List unreachable = (atomicState.pingUnreachableTargets instanceof List) ? atomicState.pingUnreachableTargets : []
            unreachable << ip
            atomicState.pingUnreachableTargets = unreachable
            logWarn "ICMP ping ${index + 1}/${targets.size()} -> ${ip} failed: ${err.class.simpleName}: ${err.message}; KLAP probe skipped"
        }
        atomicState.pingIndex = index + 1
        touchDiscoveryProgress("Ping ${index + 1} of ${targets.size()} complete")
        if (index + 1 >= targets.size()) {
            atomicState.discoveryPhase = 'Starting KLAP discovery'
            sendKlapDiscoveryRequests((atomicState.pingResponsiveTargets ?: []) as List)
        } else {
            runIn(1, 'pingNextAddress', [overwrite: true])
        }
    } catch (err) {
        failDiscovery("Ping sweep callback failed at ${atomicState.pingCurrentIp ?: 'unknown address'}: ${err.class.simpleName}: ${err.message}")
    }
}

private void touchDiscoveryProgress(String progress) {
    atomicState.discoveryProgress = progress
    atomicState.discoveryLastProgressMs = now()
    atomicState.discoveryLastProgressAt = new Date().format('HH:mm:ss z', location.timeZone ?: TimeZone.getDefault())
}

void discoveryWatchdog() {
    if (atomicState.discoveryStatus != 'SCANNING') return
    try {
        Long lastProgress = (atomicState.discoveryLastProgressMs ?: now()) as Long
        Long stalledFor = now() - lastProgress
        if (stalledFor > 90000L) {
            failDiscovery("Discovery stalled for ${Math.round(stalledFor / 1000.0d)} seconds during ${atomicState.discoveryPhase ?: 'unknown phase'}; last progress: ${atomicState.discoveryProgress ?: 'not recorded'}")
            return
        }
        runIn(30, 'discoveryWatchdog', [overwrite: true])
    } catch (err) {
        failDiscovery("Discovery watchdog failed: ${err.class.simpleName}: ${err.message}")
    }
}

private void failDiscovery(String message) {
    atomicState.discoveryStatus = 'ERROR'
    atomicState.discoveryLastError = message
    atomicState.lastDiscoveryDiagnostics = message
    unschedule('pingNextAddress')
    unschedule('sendNextKlapProbe')
    unschedule('klapProbeTimeout')
    unschedule('discoveryWatchdog')
    atomicState.klapProbePending = false
    logError message
}

private void sendKlapDiscoveryRequests(List responsiveTargets) {
    List targets = responsiveTargets ? new ArrayList(responsiveTargets) : []
    atomicState.klapProbeTargets = targets
    atomicState.klapProbeIndex = 0
    atomicState.klapProbeResponses = 0
    atomicState.klapProbeErrors = 0
    atomicState.klapAdaptiveIntervalMs = 1800L // 1.5-second NAS timeout plus 20% fallback
    atomicState.klapFirstProbeElapsedMs = null
    logInfo "ICMP sweep complete: ${atomicState.pingResponsiveTargets?.size() ?: 0} reachable, ${atomicState.pingUnreachableTargets?.size() ?: 0} unreachable, ping errors=${atomicState.pingErrors ?: 0}; starting sequential KLAP UDP 20002 probes for ${targets.size()} responsive address(es)"
    if (!targets) {
        completeKlapDiscovery()
        return
    }
    sendNextKlapProbe()
}

private void sendNextKlapProbe() {
    if (atomicState.discoveryStatus != 'SCANNING') return
    try {
        List targets = (atomicState.klapProbeTargets instanceof List) ? atomicState.klapProbeTargets : []
        Integer index = (atomicState.klapProbeIndex ?: 0) as Integer
        if (index >= targets.size()) {
            completeKlapDiscovery()
            return
        }
        String ip = targets[index].toString()
        atomicState.klapCurrentProbeIp = ip
        atomicState.discoveryPhase = 'Sequential KLAP discovery'
        touchDiscoveryProgress("KLAP ${index + 1} of ${targets.size()} — ${ip}")
        atomicState.klapProbeStartedMs = now()
        atomicState.klapProbePending = true
        runIn(4, 'klapProbeTimeout', [overwrite: true])
        logTrace "KLAP probe ${index + 1}/${targets.size()} -> ${ip}:20002"
        try {
            Boolean sent = sendUdp(secureDiscCmd(), 'getSecureLanData', "${ip}:20002", 3)
            if (sent != true) {
                atomicState.klapProbeErrors = (atomicState.klapProbeErrors ?: 0) + 1
                finishKlapProbe('send-error')
            }
        } catch (err) {
            atomicState.klapProbeErrors = (atomicState.klapProbeErrors ?: 0) + 1
            logWarn "KLAP discovery send failed for ${ip}: ${err.class.simpleName}: ${err.message}"
            finishKlapProbe('send-error')
        }
    } catch (err) {
        failDiscovery("KLAP probe callback failed at ${atomicState.klapCurrentProbeIp ?: 'unknown address'}: ${err.class.simpleName}: ${err.message}")
    }
}

void klapProbeTimeout() {
    if (atomicState.discoveryStatus != 'SCANNING' || atomicState.klapProbePending != true) return
    logTrace "KLAP probe timeout: ${atomicState.klapCurrentProbeIp}"
    finishKlapProbe('timeout')
}

private void finishKlapProbe(String outcome) {
    if (atomicState.discoveryStatus != 'SCANNING' || atomicState.klapProbePending != true) return
    unschedule('klapProbeTimeout')
    Long started = (atomicState.klapProbeStartedMs ?: now()) as Long
    Long elapsed = Math.max(1L, now() - started)
    if (atomicState.klapFirstProbeElapsedMs == null && outcome == 'response') {
        // Calibrate from the first actual response, not an empty-address timeout.
        atomicState.klapFirstProbeElapsedMs = elapsed
        atomicState.klapAdaptiveIntervalMs = Math.max(1000L, Math.round(elapsed * 1.2d))
        logInfo "KLAP first responding probe ${atomicState.klapCurrentProbeIp}; elapsed=${elapsed}ms; subsequent send interval=${atomicState.klapAdaptiveIntervalMs}ms (20% margin)"
    } else if (atomicState.klapFirstProbeElapsedMs == null) {
        logTrace "KLAP probe ${atomicState.klapCurrentProbeIp} had no valid response; retaining conservative fallback pacing until first response"
    }
    atomicState.klapProbePending = false
    Integer index = (atomicState.klapProbeIndex ?: 0) as Integer
    atomicState.klapProbeIndex = index + 1
    List targets = (atomicState.klapProbeTargets instanceof List) ? atomicState.klapProbeTargets : []
    if (index + 1 >= targets.size()) {
        completeKlapDiscovery()
        return
    }
    Long interval = (atomicState.klapAdaptiveIntervalMs ?: 1800L) as Long
    // Transaction already consumed 'elapsed'; wait the remaining 20% margin.
    Long remaining = Math.max(1000L, interval - elapsed)
    Integer delaySeconds = Math.max(1, Math.ceil(remaining / 1000.0d) as Integer)
    runIn(delaySeconds, 'sendNextKlapProbe', [overwrite: true])
}

void completeKlapDiscovery() {
    if (atomicState.discoveryStatus != 'SCANNING') return
    List targets = (atomicState.klapProbeTargets instanceof List) ? atomicState.klapProbeTargets : []
    Map devices = atomicState.smartDevices ?: [:]
    List summary = devices.collect { id, data ->
        "${extractIp(data.baseUrl) ?: 'IP?'}:${data.model ?: data.type ?: 'model?'}:${data.mac ?: id}"
    }.sort()
    Integer responseCount = (atomicState.klapProbeResponses ?: 0)
    Integer uniqueCount = devices.size()
    Integer noResponse = Math.max(0, targets.size() - uniqueCount)
    atomicState.discoveryStatus = 'COMPLETE'
    unschedule('discoveryWatchdog')
    atomicState.discoveryPhase = 'Complete'
    atomicState.discoveryProgress = "${targets.size()} KLAP target(s) processed"
    atomicState.discoveryCompletedAt = new Date().format('yyyy-MM-dd HH:mm:ss z', location.timeZone ?: TimeZone.getDefault())
    Integer pingTotal = (atomicState.pingTargets ?: []).size()
    Integer pingReachable = (atomicState.pingResponsiveTargets ?: []).size()
    Integer pingUnreachable = (atomicState.pingUnreachableTargets ?: []).size()
    atomicState.lastDiscoveryDiagnostics = "ICMP: ${pingReachable} reachable / ${pingUnreachable} unreachable from ${pingTotal} addresses; ping errors=${atomicState.pingErrors ?: 0}; KLAP UDP/20002: ${responseCount} response packet(s), ${uniqueCount} unique device(s) from ${targets.size()} ping-responsive targets; ${noResponse} responsive target(s) without a discovered identity; send errors=${atomicState.klapProbeErrors ?: 0}; authenticated=NOT TESTED; devices=[${summary.join('; ')}]"
    logInfo "Discovery completed: ICMP ${pingReachable} reachable / ${pingUnreachable} unreachable from ${pingTotal}; KLAP UDP/20002 ${responseCount} response packet(s), ${uniqueCount} unique device(s) from ${targets.size()} ping-responsive targets, ${noResponse} without identity, send errors=${atomicState.klapProbeErrors ?: 0}. Authentication was not attempted."
    // Discovery is an independent operation. Authentication and ownership are user-triggered separately.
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
    // Discovery inventory updates do not authenticate or refresh existing child devices.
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
    if (atomicState.discoveryStatus != 'SCANNING' || atomicState.klapProbePending != true) return
    if (response == null || response == 'udpTimeout') {
        finishKlapProbe('timeout')
        return
    }
    List packets = response instanceof Collection ? response as List : [response]
    Boolean matchedResponse = false
    packets.each { packet ->
        try {
            Map parsed = parseUdp(packet, 'secure')
            String sourceIp = parsed?.ip?.toString()
            String expectedIp = atomicState.klapCurrentProbeIp?.toString()
            if (parsed?.status == 'ok' && sourceIp == expectedIp) {
                getSecureDiscData(packet)
                matchedResponse = true
            } else if (sourceIp && sourceIp != expectedIp) {
                logTrace "Ignoring late KLAP response from ${sourceIp}; current target is ${expectedIp}"
            } else {
                logTrace "KLAP response from current target could not be parsed: ${parsed?.status ?: 'unknown'}"
            }
        } catch (err) {
            logWarn "KLAP discovery response processing failed: ${err.class.simpleName}: ${err.message}"
        }
    }
    finishKlapProbe(matchedResponse ? 'response' : 'invalid-response')
}

void getSecureDiscData(response) {
    Map discData = parseUdp(response, 'secure')
    if (discData.status != 'ok') {
        logTrace "KLAP discovery response parse failed: ${discData.status}"
        return
    }
    Map payload = discData?.cmdResp?.result
    Map encryptScheme = payload?.mgt_encrypt_schm
    if (!payload?.mac || !payload?.device_type || !encryptScheme?.encrypt_type) {
        logTrace "KLAP discovery response missing identity/protocol fields from ${discData.ip}: ${payload}"
        return
    }

    String model = (payload.device_model ?: 'Unknown model').toString()
    String secureProtocol = encryptScheme.encrypt_type.toString().toLowerCase()
    String protocol = secureProtocol == 'klap' ? 'klap' : secureProtocol
    String deviceType = payload.device_type.toString()
    String mac = payload.mac.toString()
    String dni = normalizeDeviceId(mac)
    if (!dni) {
        logWarn "KLAP discovery response from ${discData.ip} did not contain a usable MAC address."
        return
    }
    String httpPort = (encryptScheme.http_port ?: 80).toString()
    String scheme = payload.mgt_encrypt_schm.is_support_https ? 'https://' : 'http://'
    String baseUrl = "${scheme}${discData.ip}:${httpPort}/app"
    String alias = ''
    try {
        if (payload.nickname) alias = new String(payload.nickname.toString().decodeBase64(), 'UTF-8')
    } catch (ignored) { }
    if (!alias) alias = (payload.alias ?: model).toString()

    Map devData = [api: 'smart', baseUrl: baseUrl, model: model, protocol: protocol,
                   type: deviceType, alias: alias, mac: mac, dni: dni,
                   manufacturer: 'TP-Link', deviceType: deviceType,
                   httpPort: httpPort, localVerified: false,
                   discoveryStatus: 'discovered', authenticationStatus: 'NOT TESTED']
    addDeviceData(dni, devData)
    Integer count = (atomicState.klapProbeResponses ?: 0) + 1
    atomicState.klapProbeResponses = count
    logTrace "KLAP discovery response: ip=${discData.ip}, model=${model}, alias=${alias}, MAC=${dni}, deviceType=${deviceType}, encryptType=${secureProtocol}"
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
        return true
	} catch (error) {
		log.warn "sendLanCmd: command to ${baseUrl} failed. Error = ${error}"
		unschedule("udpTimeout")
        return false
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
