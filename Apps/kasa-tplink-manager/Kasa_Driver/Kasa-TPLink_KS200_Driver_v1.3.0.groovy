/**
 * Kasa-TPLink KS200 Driver
 * Original Hubitat driver implementation by James Shimota.
 * Initial scope: KS200 KLAP only. Other models/protocols are intentionally excluded.
 * Credentials are retained by the Parent app; this child receives only the derived
 * KLAP local credential hash and its discovered LAN endpoint.
 *
 * Copyright 2026 James Shimota. Licensed under the Apache License, Version 2.0.
 *
 * Changelog:
 * v1.3.0 2026-12-17  Production release; no device behavior changes. Development history retained.
 * v0.1.16-dev 2026-12-09  Version synchronized with the HS220 release; no KS200
 *                         behavior changes in this release.
 * v0.1.15-dev 2026-12-09  Simplifies routine command logging: INFO reports actual switch
 *                         transitions using the device label; protocol verification,
 *                         readback, and non-switch attribute chatter move to DEBUG.
 *                         Duplicate-command-busy notices move to DEBUG. No control behavior changes.
 * v0.1.14-dev 2026-12-09  Prevents initialization from orphaning an active KLAP
 *                         request. Preserves the pending lock and re-arms its
 *                         generation-specific timeout; idle initialization still
 *                         clears stale timeout state. No protocol or device behavior changes.
 * v0.1.0-dev  2026-12-05  Initial KS200 KLAP implementation; original code, custom
 *                         Health Check pattern based on BASIC_RAW_DRIVER_TEMPLATE.
 * v0.1.1-dev  2026-12-05  Preserve Parent-discovered baseUrl/port; add credential retry,
 *                         response signature validation, request-generation timeout
 *                         protection, template-aligned health scheduling and events.
 * v0.1.2-dev  2026-12-05  Replace SecureRandom usage with java.util.Random because the
 *                         Hubitat driver sandbox rejects SecureRandom access.
 * v0.1.3-dev  2026-12-05  Replace the prohibited array-copy system call in byte-array
 *                         slicing with an explicit loop for Hubitat 2.4.4.156.
 * v0.1.4-dev  2026-12-05  Derive the KLAP request sequence from the final four bytes
 *                         of the session IV and increment it before each request.
 * v0.1.5-dev  2026-12-05  Add sanitized decrypted-response diagnostics to identify the
 *                         actual device response envelope and per-method result shape.
 * v0.1.6-dev  2026-12-05  Replace sandbox-prohibited getClass() diagnostic with safe
 *                         instanceof-based response type reporting.
 * v0.1.7-dev  2026-12-05  Switch the KLAP application payload from SmartProtocol
 *                         multipleRequest/get_device_info to legacy IoT system
 *                         get_sysinfo/set_relay_state, retaining the existing KLAP
 *                         handshake, encryption, sequence, and signature handling.
 * v0.1.8-dev  2026-12-06  Adds a driverVersion string attribute and publishes the
 *                         running driver version during initialization. No device
 *                         communication or control behavior changed.
 * v0.1.9-dev  2026-12-06  Adds KS200 LED control/state, remote restart, and read-only
 *                         IP address/port attributes sourced from the Parent device
 *                         record. Existing KLAP handshake and Health Check retained.
 * v0.1.10-dev 2026-12-06  Adds configurable state synchronization polling, defaulting
 *                         to every 5 minutes. Polling uses the existing KLAP read path,
 *                         skips overlapping requests, and leaves Health Check settings
 *                         and scheduling independent and unchanged.
 * v0.1.11-dev 2026-12-07  Reduces routine read/synchronization and scheduling messages
 *                         to DEBUG while retaining INFO for switch/LED/restart
 *                         command completion and actual attribute changes. No
 *                         protocol, polling, Health Check, or device behavior changes.
 */
static String version() { '1.3.0' }

metadata {
    definition(name: 'Kasa-TPLink KS200', namespace: 'jshimota', author: 'James Shimota') {
        capability 'Switch'
        capability 'Actuator'
        capability 'Refresh'
        capability 'Configuration'
        attribute 'healthStatus', 'enum', ['unknown', 'offline', 'online']
        attribute 'connectionStatus', 'enum', ['unknown', 'connected', 'disconnected']
        attribute 'driverVersion', 'string'
        attribute 'led', 'enum', ['on', 'off']
        attribute 'ipAddress', 'string'
        attribute 'port', 'string'
        command 'ledOn'
        command 'ledOff'
        command 'rebootDevice'
        command 'Health Check'
        command 'resetDriver'
    }
    preferences {
        input name: 'HealthCheckInterval', type: 'enum', title: '<b>Health Check Interval</b>',
            options: ['0':'Disabled','60':'Every Hour','240':'Every 4 Hours','480':'Every 8 Hours','720':'Every 12 Hours','1440':'Every 24 Hours'], defaultValue: '480'
        input name: 'StatePollInterval', type: 'enum', title: '<b>State Synchronization Interval</b>',
            options: ['15':'Every 15 Seconds','30':'Every 30 Seconds','45':'Every 45 Seconds','60':'Every 1 Minute','150':'Every 2.5 Minutes','300':'Every 5 Minutes','900':'Every 15 Minutes','1800':'Every 30 Minutes'], defaultValue: '300', required: true
        input name: 'logInfoEnable', type: 'bool', title: 'Logging - Enable Info Logging', defaultValue: true, required: true
        input name: 'logErrorEnable', type: 'bool', title: 'Logging - Enable Error Logging', defaultValue: true, required: true
        input name: 'logWarnEnable', type: 'bool', title: 'Logging - Enable Warning Logging', defaultValue: true, required: true
        input name: 'logDebugEnable', type: 'bool', title: 'Logging - Enable Debug Logging', defaultValue: false, required: true
        input name: 'logTraceEnable', type: 'bool', title: 'Logging - Enable Trace Logging', defaultValue: false, required: true
    }
}

void installed() {
    logInfo "Installing Kasa KS200 driver v${version()}"
    initializeHealthCheckPhase()
    sendEvent(name:'healthStatus', value:'unknown')
    initialize(true)
}

void updated() {
    logInfo 'Preferences updated'
    initialize(false)
}

def configure() { initialize(false); return [] }

private void initialize(Boolean installing = false) {
    sendEvent(name:'driverVersion', value:version(), isStateChange:true, descriptionText:"Driver version ${version()}")
    refreshNetworkAttributes()
    unschedule('disableDebugLogging')
    // Initialization can run while an asynchronous KLAP request is outstanding.
    // Keep the request lock and ensure its generation-specific timeout remains armed.
    if (state.operationPending == true) {
        Integer pendingGeneration = (state.requestGeneration ?: 0) as Integer
        runIn(30, 'deviceCommandTimeout', [overwrite:true, data:[generation:pendingGeneration]])
        logDebug "Initialization preserved pending KLAP request generation ${pendingGeneration}; timeout re-armed."
    } else {
        unschedule('deviceCommandTimeout')
        state.healthCheckPending = false
    }
    if (device.currentValue('healthStatus') == null) sendEvent(name:'healthStatus', value:'unknown')
    int interval = (settings.HealthCheckInterval ?: '480') as Integer
    if (interval > 0) scheduleHealthCheck('executeHealthCheckScheduled', interval)
    else unschedule('executeHealthCheckScheduled')
    scheduleStatePoll()
    if (installing) {
        device.updateSetting('logDebugEnable', [type:'bool', value:true])
        runIn(1800, 'disableDebugLogging')
    } else if (getSettingBool('logDebugEnable', false)) runIn(1800, 'disableDebugLogging', [overwrite:false])
}

void disableDebugLogging() { device.updateSetting('logDebugEnable', [type:'bool', value:false]); logInfo 'Automatic debug logging timeout expired.' }

def refresh() { beginKlapOperation('read') }
def on() { beginKlapOperation('on') }
def off() { beginKlapOperation('off') }
def ledOn() { beginKlapOperation('ledOn') }
def ledOff() { beginKlapOperation('ledOff') }
def rebootDevice() { beginKlapOperation('reboot') }
List<String> "Health Check"() { return executeHealthCheck() }
void executeHealthCheckScheduled() {
    List<String> cmds = executeHealthCheck()
    if (cmds) cmds.each { hubitat.device.HubAction action -> sendHubCommand(action) }
}

private void scheduleStatePoll() {
    unschedule('executeStatePollScheduled')
    int intervalSeconds = (settings.StatePollInterval ?: '300') as Integer
    if (intervalSeconds > 0) {
        logDebug "Scheduling state synchronization every ${intervalSeconds} seconds"
        runIn(intervalSeconds, 'executeStatePollScheduled', [overwrite:true])
    }
}

void executeStatePollScheduled() {
    // Schedule the next cycle first. If a command/refresh is already in flight,
    // skip this cycle rather than overlapping KLAP sessions.
    int intervalSeconds = (settings.StatePollInterval ?: '300') as Integer
    if (intervalSeconds > 0) runIn(intervalSeconds, 'executeStatePollScheduled', [overwrite:true])
    if (state.operationPending == true) {
        logDebug 'State synchronization skipped because a KLAP request is already in progress.'
        return
    }
    logDebug 'Executing scheduled state synchronization poll.'
    beginKlapOperation('read')
}

private List<String> executeHealthCheck() {
    logDebug 'Executing Health Check...'
    beginKlapOperation('read', true)
    return []
}

private void beginKlapOperation(String operation, Boolean healthCheck = false) {
    sendEvent(name:'driverVersion', value:version(), isStateChange:true, descriptionText:"Driver version ${version()}")
    if (state.operationPending == true) { logDebug 'Command ignored because a KLAP request is already in progress.'; return }
    Map parentData = null
    try { parentData = parent?.getDeviceData(device.deviceNetworkId) as Map } catch (e) { logError "Parent device lookup failed: ${e.message}" }
    String model = (parentData?.model ?: getDataValue('model') ?: '').toString().toUpperCase()
    String protocol = (parentData?.protocol ?: getDataValue('protocol') ?: '').toString().toUpperCase()
    String baseUrl = (parentData?.baseUrl ?: getDataValue('baseUrl') ?: '').toString().replaceAll('/+$','')
    updateNetworkAttributes(parentData, baseUrl)
    if (!(model.startsWith('KS200')) || protocol != 'KLAP' || !(baseUrl ==~ /^https?:\/\/.+\/app$/)) {
        logError "Unsupported or incomplete Parent device record (model=${model ?: 'missing'}, protocol=${protocol ?: 'missing'}, baseUrl=${baseUrl ?: 'missing'}). KS200 KLAP only."
        sendEvent(name:'healthStatus', value:'offline')
        sendEvent(name:'connectionStatus', value:'disconnected')
        return
    }
    String localHash = null
    try { localHash = parent?.getKlapLocalHashForChild(false) as String } catch (e) { logError "Parent primary credential accessor unavailable: ${e.message}" }
    if (!localHash) { logError 'Parent did not provide a derived KLAP credential hash.'; sendEvent(name:'healthStatus', value:'offline'); return }
    Map ctx = [operation:operation, healthCheck:healthCheck, baseUrl:baseUrl, localHash:localHash,
               localSeed:randomBytes(16), attempt:'primary', generation:((state.requestGeneration ?: 0) as Integer) + 1]
    state.requestGeneration = ctx.generation
    state.operationPending = true
    state.operationStartedAt = now()
    if (healthCheck) state.healthCheckPending = true
    runIn(30, 'deviceCommandTimeout', [overwrite:true, data:[generation:ctx.generation]])
    logDebug "Starting KLAP ${operation} request to ${baseUrl}"
    sendHandshake1(ctx)
}

private void sendHandshake1(Map ctx) {
    try {
        asynchttpPost('parseHandshake1', [uri:"${ctx.baseUrl}/handshake1", headers:['Connection':'close'],
            body:ctx.localSeed, contentType:'application/octet-stream', requestContentType:'application/octet-stream', timeout:8], ctx)
    } catch (e) { finishOperation(ctx, false, "Handshake1 send failed: ${e.message}") }
}

void parseHandshake1(resp, Map ctx) {
    if (!isCurrentRequest(ctx)) return
    try {
        if (resp?.status != 200 || !resp?.data) { finishOperation(ctx,false,"Handshake1 HTTP ${resp?.status ?: 'no response'}"); return }
        byte[] payload = resp.data.toString().decodeBase64()
        if (payload.length < 48) { finishOperation(ctx,false,'Handshake1 response too short'); return }
        byte[] remoteSeed = slice(payload,0,16)
        byte[] serverHash = slice(payload,16,48)
        byte[] hashBytes = ctx.localHash.decodeBase64()
        byte[] expected = digest('SHA-256', concat([ctx.localSeed,remoteSeed,hashBytes]))
        if (!equalBytes(expected,serverHash)) {
            if (ctx.attempt == 'primary') {
                String alternate = null
                try { alternate = parent?.getKlapLocalHashForChild(true) as String } catch (ignored) { }
                if (alternate) { ctx.localHash = alternate; ctx.localSeed = randomBytes(16); ctx.attempt = 'alternate'; sendHandshake1(ctx); return }
            }
            finishOperation(ctx,false,'Device rejected the available KLAP credential hashes'); return
        }
        String cookieHeader = resp.headers?.get('Set-Cookie')?.toString() ?: ''
        int colon = cookieHeader.indexOf(':'); if (colon >= 0) cookieHeader = cookieHeader.substring(colon+1).trim()
        String cookie = cookieHeader.tokenize(';') ? cookieHeader.tokenize(';')[0].trim() : ''
        if (!cookie) { finishOperation(ctx,false,'Handshake1 response did not include session cookie'); return }
        byte[] fullIv = digest('SHA-256', concat(['iv'.getBytes('UTF-8'),ctx.localSeed,remoteSeed,hashBytes]))
        ctx.cookie = cookie
        ctx.encIv = slice(fullIv,0,12)
        // KLAP seeds its sequence from the final four IV bytes, then increments
        // before the first encrypted request. The sequence is a signed 32-bit value.
        int initialSequence = ((fullIv[28] & 0xff) << 24) | ((fullIv[29] & 0xff) << 16) |
                              ((fullIv[30] & 0xff) << 8) | (fullIv[31] & 0xff)
        ctx.nextSequence = initialSequence
        ctx.encKey = slice(digest('SHA-256',concat(['lsk'.getBytes('UTF-8'),ctx.localSeed,remoteSeed,hashBytes])),0,16)
        ctx.encSig = slice(digest('SHA-256',concat(['ldk'.getBytes('UTF-8'),ctx.localSeed,remoteSeed,hashBytes])),0,28)
        ctx.loginBody = digest('SHA-256',concat([remoteSeed,ctx.localSeed,hashBytes]))
        asynchttpPost('parseHandshake2',[uri:"${ctx.baseUrl}/handshake2",headers:['Cookie':cookie,'Connection':'close'],
            body:ctx.loginBody,contentType:'application/octet-stream',requestContentType:'application/octet-stream',timeout:8],ctx)
    } catch(e) { finishOperation(ctx,false,"Handshake1 processing failed: ${e.class.simpleName}: ${e.message}") }
}

void parseHandshake2(resp, Map ctx) {
    if (!isCurrentRequest(ctx)) return
    if (resp?.status != 200) {
        if (ctx.attempt == 'primary') {
            String alternate = null
            try { alternate = parent?.getKlapLocalHashForChild(true) as String } catch (ignored) { }
            if (alternate) {
                ctx.localHash = alternate
                ctx.localSeed = randomBytes(16)
                ctx.attempt = 'alternate'
                ['cookie','remoteSeed','encIv','encKey','encSig','loginBody','operationSeq','nextSequence'].each { ctx.remove(it) }
                sendHandshake1(ctx)
                return
            }
        }
        finishOperation(ctx,false,"Handshake2 HTTP ${resp?.status ?: 'no response'}")
        return
    }
    sendEncryptedRequest(ctx)
}

private void sendEncryptedRequest(Map ctx) {
    try {
        // KS200 discovery identifies this endpoint as IOT.SMARTPLUGSWITCH.
        // KLAP is the encrypted transport; the application payload is the legacy
        // IoT command tree, not the newer SMART multipleRequest envelope.
        Map systemRequest = [:]
        if (ctx.operation in ['on','off']) {
            systemRequest.set_relay_state = [state:(ctx.operation == 'on' ? 1 : 0)]
        } else if (ctx.operation == 'ledOn' || ctx.operation == 'ledOff') {
            systemRequest.set_led_off = [off:(ctx.operation == 'ledOn' ? 0 : 1)]
        } else if (ctx.operation == 'reboot') {
            systemRequest.reboot = [delay:1]
        }
        systemRequest.get_sysinfo = [:]
        Map body = [system:systemRequest]
        int sequence = ((ctx.nextSequence as Integer) + 1) as Integer
        ctx.nextSequence = sequence
        byte[] seqBytes = intBytes(sequence)
        byte[] iv = concat([ctx.encIv,seqBytes])
        javax.crypto.Cipher cipher = javax.crypto.Cipher.getInstance('AES/CBC/PKCS5Padding')
        cipher.init(javax.crypto.Cipher.ENCRYPT_MODE,new javax.crypto.spec.SecretKeySpec(ctx.encKey,'AES'),new javax.crypto.spec.IvParameterSpec(iv))
        byte[] encrypted = cipher.doFinal(new groovy.json.JsonBuilder(body).toString().getBytes('UTF-8'))
        byte[] signature = digest('SHA-256',concat([ctx.encSig,seqBytes,encrypted]))
        byte[] requestBody = concat([signature,encrypted])
        ctx.operationSeq = sequence
        logDebug "Sending KLAP encrypted request with sequence ${sequence}"
        asynchttpPost('parseEncryptedResponse',[uri:"${ctx.baseUrl}/request?seq=${sequence}",headers:['Cookie':ctx.cookie,'Connection':'close'],
            body:requestBody,contentType:'application/octet-stream',requestContentType:'application/octet-stream',timeout:10],ctx)
    } catch(e) { finishOperation(ctx,false,"Could not send encrypted request: ${e.class.simpleName}: ${e.message}") }
}

void parseEncryptedResponse(resp, Map ctx) {
    if (!isCurrentRequest(ctx)) return
    try {
        if (resp?.status != 200 || !resp?.data) { finishOperation(ctx,false,"KLAP request HTTP ${resp?.status ?: 'no response'}"); return }
        byte[] packet = resp.data.toString().decodeBase64()
        if (packet.length <= 32) { finishOperation(ctx,false,'KLAP response shorter than signature'); return }
        byte[] cipherText = slice(packet,32,packet.length)
        byte[] seqBytes = intBytes(ctx.operationSeq as Integer)
        byte[] expectedSignature = digest('SHA-256',concat([ctx.encSig,seqBytes,cipherText]))
        byte[] responseSignature = slice(packet,0,32)
        if (!equalBytes(expectedSignature,responseSignature)) { finishOperation(ctx,false,'KLAP response signature validation failed'); return }
        javax.crypto.Cipher cipher = javax.crypto.Cipher.getInstance('AES/CBC/PKCS5Padding')
        cipher.init(javax.crypto.Cipher.DECRYPT_MODE,new javax.crypto.spec.SecretKeySpec(ctx.encKey,'AES'),new javax.crypto.spec.IvParameterSpec(concat([ctx.encIv,seqBytes])))
        String decryptedJson = new String(cipher.doFinal(cipherText),'UTF-8')
        Map response = new groovy.json.JsonSlurper().parseText(decryptedJson) as Map
        Map system = response?.system instanceof Map ? response.system as Map : [:]
        Map sysInfo = system.get_sysinfo instanceof Map ? system.get_sysinfo as Map : null
        Map relayReply = system.set_relay_state instanceof Map ? system.set_relay_state as Map : null
        Map ledReply = system.set_led_off instanceof Map ? system.set_led_off as Map : null
        Map rebootReply = system.reboot instanceof Map ? system.reboot as Map : null
        logDebug "KLAP IoT response structure: rootKeys=${response.keySet().sort()}, systemKeys=${system.keySet().sort()}, sysinfoKeys=${sysInfo instanceof Map ? sysInfo.keySet().sort() : []}, relayReply=${relayReply}, ledReply=${ledReply}, rebootReply=${rebootReply}"
        if (system.isEmpty()) {
            finishOperation(ctx,false,"IoT response did not include system data (rootKeys=${response.keySet().sort()}, decryptedLength=${decryptedJson.length()})")
            return
        }
        if (sysInfo?.err_code != null && sysInfo.err_code != 0) {
            finishOperation(ctx,false,"system.get_sysinfo protocol error ${sysInfo.err_code}")
            return
        }
        if (ctx.operation in ['on','off'] && relayReply?.err_code != null && relayReply.err_code != 0) {
            finishOperation(ctx,false,"system.set_relay_state protocol error ${relayReply.err_code}")
            return
        }
        if (ctx.operation in ['ledOn','ledOff'] && ledReply?.err_code != null && ledReply.err_code != 0) {
            finishOperation(ctx,false,"system.set_led_off protocol error ${ledReply.err_code}")
            return
        }
        if (ctx.operation == 'reboot') {
            if (rebootReply?.err_code != null && rebootReply.err_code != 0) {
                finishOperation(ctx,false,"system.reboot protocol error ${rebootReply.err_code}")
            } else if (rebootReply instanceof Map && rebootReply.err_code == 0) {
                sendEvent(name:'connectionStatus',value:'disconnected',descriptionText:'KS200 restart requested')
                sendEvent(name:'healthStatus',value:'unknown',descriptionText:'KS200 is restarting')
                finishOperation(ctx,true,'KS200 remote restart accepted; device will reconnect after reboot')
            } else {
                finishOperation(ctx,false,'system.reboot response was not present; restart was not verified')
            }
            return
        }
        if (!sysInfo || sysInfo.relay_state == null) {
            finishOperation(ctx,false,"IoT system.get_sysinfo response did not include relay_state (rootKeys=${response.keySet().sort()}, systemKeys=${system.keySet().sort()})")
            return
        }
        if (ctx.operation in ['ledOn','ledOff']) {
            Integer expectedLedOff = ctx.operation == 'ledOn' ? 0 : 1
            if (sysInfo.led_off == null || (sysInfo.led_off as Integer) != expectedLedOff) {
                finishOperation(ctx,false,"KS200 LED command was not confirmed by get_sysinfo (led_off=${sysInfo.led_off})")
                return
            }
        }
        String switchValue = (sysInfo.relay_state as Integer) == 1 ? 'on' : 'off'
        sendIfChanged('switch',switchValue,'Kasa switch state')
        if (sysInfo.led_off != null) {
            String ledValue = (sysInfo.led_off as Integer) == 1 ? 'off' : 'on'
            sendIfChanged('led',ledValue,'Kasa locator LED state')
        }
        markHealthCheckSuccess()
        sendEvent(name:'connectionStatus',value:'connected',isStateChange:false)
        finishOperation(ctx,true,"${ctx.operation} verified via IoT protocol; device state ${switchValue.toUpperCase()}")
    } catch(e) { finishOperation(ctx,false,"KLAP response processing failed: ${e.class.simpleName}: ${e.message}") }
}

private void refreshNetworkAttributes() {
    Map parentData = null
    try { parentData = parent?.getDeviceData(device.deviceNetworkId) as Map } catch (e) { logWarn "Parent network detail lookup failed: ${e.message}" }
    String baseUrl = (parentData?.baseUrl ?: getDataValue('baseUrl') ?: '').toString().replaceAll('/+$','')
    updateNetworkAttributes(parentData, baseUrl)
}

private void updateNetworkAttributes(Map parentData, String baseUrl) {
    String ip = (parentData?.devIp ?: parentData?.deviceIP ?: parentData?.ipAddress ?: '').toString().trim()
    String portValue = (parentData?.devicePort ?: parentData?.port ?: '').toString().trim()
    if (baseUrl) {
        String endpoint = baseUrl.replaceFirst(/^https?:\/\//, '').replaceFirst(/\/app$/, '')
        if (!ip && endpoint.contains(':')) ip = endpoint.substring(0, endpoint.lastIndexOf(':'))
        else if (!ip) ip = endpoint
        if (!portValue && endpoint.contains(':')) portValue = endpoint.substring(endpoint.lastIndexOf(':') + 1)
        else if (!portValue) portValue = baseUrl.toLowerCase().startsWith('https://') ? '443' : '80'
    }
    if (ip) sendIfChanged('ipAddress', ip, 'Parent-reported device IP address')
    if (portValue) sendIfChanged('port', portValue, 'Parent-reported device port')
}

private void finishOperation(Map ctx, Boolean success, String message, Boolean stateAlreadyUpdated = false) {
    if (ctx?.generation != null && (state.requestGeneration as Integer) != (ctx.generation as Integer)) return
    state.operationPending = false
    state.healthCheckPending = false
    unschedule('deviceCommandTimeout')
    clearSession(ctx)
    if (!success) {
        state.healthCheckPending = false
        sendEvent(name:'connectionStatus',value:'disconnected')
        if (ctx?.healthCheck) sendEvent(name:'healthStatus',value:'offline')
        logError message
    } else if (ctx?.operation == 'restart') {
        logInfo message
    } else {
        logDebug message
    }
}

private void sendIfChanged(String name, Object value, String description) {
    String val = value?.toString()
    if (device.currentValue(name)?.toString() == val || state["last_${name}"]?.toString() == val) { logDebug "Suppressed duplicate ${name} event (${val})"; return }
    state["last_${name}"] = val
    String eventDescription = name == 'switch' ? "${device.displayName} turned ${val}" : description
    if (name == 'switch') logInfo eventDescription
    else logDebug description
    sendEvent(name:name,value:value,isStateChange:true,descriptionText:eventDescription)
}

private void markHealthCheckSuccess() {
    if (state.healthCheckPending == true) { logDebug 'Valid KLAP response verified'; state.healthCheckPending = false }
    sendEvent(name:'healthStatus',value:'online',isStateChange:false,descriptionText:"${device.displayName} health check verified online")
}

private Boolean isCurrentRequest(Map ctx) { return ctx?.generation != null && (ctx.generation as Integer) == (state.requestGeneration as Integer) && state.operationPending == true }

private void clearSession(Map ctx) {
    if (ctx == null) return
    ['localHash','localSeed','remoteSeed','cookie','encIv','encKey','encSig','loginBody'].each { ctx.remove(it) }
}

private void initializeHealthCheckPhase() {
    if (state.healthCheckStartHour == null) state.healthCheckStartHour = new Random().nextInt(24)
    if (state.healthCheckStartMinute == null) state.healthCheckStartMinute = new Random().nextInt(60)
}

private void scheduleHealthCheck(String method, int intervalMin) {
    unschedule(method)
    initializeHealthCheckPhase()
    final int h = state.healthCheckStartHour as Integer
    final int m = state.healthCheckStartMinute as Integer
    logDebug "Scheduling Health Check every ${intervalMin} minutes anchored at ${String.format('%02d:%02d', h, m)} daily"
    switch (intervalMin) {
        case 60: schedule("0 ${m} * ? * * *", method); break
        case 240:
            String hours4 = [0,4,8,12,16,20].collect { (it+h)%24 }.sort().join(',')
            schedule("0 ${m} ${hours4} ? * * *", method); break
        case 480:
            String hours8 = [0,8,16].collect { (it+h)%24 }.sort().join(',')
            schedule("0 ${m} ${hours8} ? * * *", method); break
        case 720:
            String hours12 = [0,12].collect { (it+h)%24 }.sort().join(',')
            schedule("0 ${m} ${hours12} ? * * *", method); break
        case 1440: schedule("0 ${m} ${h} ? * * *", method); break
        default: if (intervalMin >= 60) schedule("0 ${m} * ? * * *", method)
    }
}

void deviceCommandTimeout(Map data = null) {
    if (state.operationPending == true && (data?.generation == null || (data.generation as Integer) == (state.requestGeneration as Integer))) {
        state.operationPending = false
        state.healthCheckPending = false
        state.requestGeneration = ((state.requestGeneration ?: 0) as Integer) + 1
        sendEvent(name:'connectionStatus',value:'disconnected')
        sendEvent(name:'healthStatus',value:'offline')
        logWarn 'Kasa command timed out; pending session invalidated.'
    }
}

void resetDriver() {
    unschedule()
    Integer savedHour = state.healthCheckStartHour as Integer
    Integer savedMinute = state.healthCheckStartMinute as Integer
    state.clear()
    if (savedHour != null) state.healthCheckStartHour = savedHour
    if (savedMinute != null) state.healthCheckStartMinute = savedMinute
    initializeHealthCheckPhase()
    initialize(false)
    sendEvent(name:'healthStatus',value:'unknown')
    sendEvent(name:'connectionStatus',value:'unknown')
    logInfo 'Driver reset and reinitialized'
}

private Boolean getSettingBool(String name, Boolean defaultValue) { return settings[name] == null ? defaultValue : settings[name].toString().toBoolean() }
private void logInfo(String msg) { if (getSettingBool('logInfoEnable',true)) log.info msg }
private void logWarn(String msg) { if (getSettingBool('logWarnEnable',true)) log.warn msg }
private void logError(String msg) { if (getSettingBool('logErrorEnable',true)) log.error msg }
private void logDebug(String msg) { if (getSettingBool('logDebugEnable',false)) log.debug msg }
private void logTrace(String msg) { if (getSettingBool('logTraceEnable',false)) log.trace msg }
private byte[] randomBytes(int n) { byte[] b = new byte[n]; new Random().nextBytes(b); return b }
private byte[] digest(String algorithm, byte[] data) { java.security.MessageDigest.getInstance(algorithm).digest(data) }
private byte[] slice(byte[] src, int start, int end) {
    int length = end - start
    byte[] out = new byte[length]
    for (int i = 0; i < length; i++) {
        out[i] = src[start + i]
    }
    return out
}
private byte[] concat(List parts) { java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream(); parts.each { out.write(it as byte[]) }; out.toByteArray() }
private Boolean equalBytes(byte[] a,byte[] b) { if (!a || !b || a.length!=b.length) return false; int d=0; for(int i=0;i<a.length;i++) d |= (a[i]^b[i]); return d==0 }
private byte[] intBytes(int n) { return [(byte)((n>>24)&255),(byte)((n>>16)&255),(byte)((n>>8)&255),(byte)(n&255)] as byte[] }
