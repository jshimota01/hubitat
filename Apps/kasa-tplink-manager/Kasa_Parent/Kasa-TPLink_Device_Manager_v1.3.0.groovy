/**
 * Kasa-TPLink Device Manager
 * Platform: Hubitat Elevation
 * Purpose: Integrate Hubitat with the NAS-managed Kasa device inventory and lifecycle.
 * Scope: Legacy XOR/UDP and KLAP only; no Matter, camera, vacuum, TPAP, or cloud control.
 * Author and maintainer: James Shimota
 * Version: 1.3.0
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
 * v1.3.0 2026-12-17  Production release. Replaces Universal Driver status with separate KS200 and HS220 driver presence/counts; improves Console link contrast and reports production version consistently.
 * v0.4.25-dev 2026-12-07  Removes retired Parent-side discovery, UDP/XOR, and KLAP authentication/operation engines after cross-package dependency review.
 *                         Makes NAS-synchronized smartDevices the sole Parent inventory map; clears retired state and removes duplicate reconciliation timestamp.
 *                         Preserves NAS API routes, credential derivation/handoff, Hubitat ownership reconciliation, guarded installation, child accessors, and compatibility entry points.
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

static String version() { return '1.3.0' }
def timeStamp() { return '2026/12/17' }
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

def apiStatus() {
    logInfo 'NAS Console API request received: GET /api/status'
    try {
        List kasaChildren = getChildDevices().findAll { it.typeName?.startsWith('Kasa-TPLink ') }
        Integer ks200Count = kasaChildren.count { it.typeName?.contains('KS200') }
        Integer hs220Count = kasaChildren.count { it.typeName?.contains('HS220') }
        String ks200Version = kasaChildren.findAll { it.typeName?.contains('KS200') }.collect { it.currentValue('driverVersion')?.toString() }.findAll { it }.unique().join(',')
        String hs220Version = kasaChildren.findAll { it.typeName?.contains('HS220') }.collect { it.currentValue('driverVersion')?.toString() }.findAll { it }.unique().join(',')
        String body = "KASA_API_STATUS_OK\napp=Kasa-TPLink Device Manager\nversion=${version()}\napiVersion=1\ndiscoveryStatus=NAS_OWNED\nreconciliationStatus=${state.hubitatInventoryStatus ?: 'NOT RUN'}\nks200DriverStatus=${ks200Count > 0 ? 'PRESENT' : 'NOT PRESENT'}\nks200ChildCount=${ks200Count}\nks200DriverVersion=${ks200Version}\nhs220DriverStatus=${hs220Count > 0 ? 'PRESENT' : 'NOT PRESENT'}\nhs220ChildCount=${hs220Count}\nhs220DriverVersion=${hs220Version}"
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
        render contentType: 'application/json', status: 200, data: JsonOutput.toJson([ok:true, received:next.size(), updatedAt:state.kasaNasInventoryUpdatedAt])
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
        if (!(atomicState.smartDevices instanceof Map) || (atomicState.smartDevices ?: [:]).isEmpty()) {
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
            paragraph "<a href='http://mykasa/' style='display:inline-block;background:#28a745;color:#ffffff!important;text-decoration:none!important;font-weight:600;padding:12px 20px;border-radius:6px;margin:4px 0;box-shadow:0 2px 4px rgba(0,0,0,0.22);'>🚀 Open Kasa Management Console</a>"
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

private void clearRetiredParentState() {
    // These keys belonged only to the retired Parent discovery and KLAP execution paths.
    List atomicKeys = [
        'iotDevices', 'findingSecure', 'findingXor', 'deviceWait',
        'discoveryStatus', 'discoveryPhase', 'discoveryProgress', 'discoveryRunStartedAt',
        'discoveryCompletedAt', 'discoveryLastProgressAt', 'discoveryLastProgressMs',
        'discoveryLastError', 'lastDiscoveryDiagnostics', 'pingTargets', 'pingResponsiveTargets',
        'pingUnreachableTargets', 'pingErrors', 'pingIndex', 'pingAttempts', 'pingCurrentIp',
        'klapProbeTargets', 'klapProbeResponses', 'klapProbeErrors', 'klapProbeIndex',
        'klapProbePending', 'klapProbeStartedMs', 'klapCurrentProbeIp', 'klapFirstProbeElapsedMs',
        'klapAdaptiveIntervalMs', 'klapAuthInProgress', 'klapAuthQueue', 'klapAuthQueueIndex',
        'klapAuthQueueSuccess', 'klapAuthQueueFailure', 'klapAuthQueueTotal',
        'klapAuthenticationStatus', 'klapOperationInProgress', 'lastKlapAuthenticationMessage',
        'lastKlapOperationAt', 'lastKlapOperationMessage', 'lastKlapOperationResponse',
        'nasInventoryUpdatedAt', 'reconciliationProgressUpdatedAt'
    ]
    atomicKeys.each { key -> atomicState.remove(key) }
    ['iotDevices', 'cmdData', 'segArray', 'seqNo'].each { key -> state.remove(key) }
    // These selectors belonged to the removed Parent-side authentication/test UI.
    app.removeSetting('selectedAuthDevice')
    app.removeSetting('selectedKlapTestDevice')
    app.removeSetting('selectedAddDevices')
}

private void initialize(Boolean isInstall = false) {
    checkAndLogVersionDemarcation()
    updateAppLabel()
    atomicState.smartDevices = atomicState.smartDevices ?: [:]
    clearRetiredParentState()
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
    Map allFound = new LinkedHashMap(atomicState.smartDevices ?: [:])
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
    Map allFound = new LinkedHashMap(atomicState.smartDevices ?: [:])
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
        records.eachWithIndex { row, rowIndex ->
            atomicState.reconciliationProgress = [status: 'RUNNING', completed: rowIndex,
                total: records.size(), currentDevice: row.displayName ?: "Hubitat device ${row.deviceId}",
                currentIp: row.ip ?: null, startedAt: atomicState.reconciliationProgress.startedAt,
                completedAt: null, error: null]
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
        logError "Hubitat administrative inventory failed: ${err.class.simpleName}: ${err.message}"
    }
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

// Active Parent-to-child data access interface. Keep stable for both KLAP drivers.
Map getDeviceData(String dni) {
    String sourceDni = dni?.toString()?.replaceFirst(/^TPKASA-/, '')
    Map found = (atomicState.smartDevices ?: [:])[sourceDni]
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
    return [status: 'network discovery is managed by the NAS Console']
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
    // Retained compatibility entry point. Network discovery is owned by the NAS Console.
    return [status: 'discovery is NAS-managed', activeProtocol: 'KLAP']
}


byte[] kasaDigestBytes(String hashMethod, byte[] data) {
    MessageDigest digest = MessageDigest.getInstance(hashMethod)
    digest.update(data)
    return digest.digest()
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
