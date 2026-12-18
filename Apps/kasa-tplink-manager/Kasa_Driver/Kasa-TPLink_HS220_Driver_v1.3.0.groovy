/**
 * Kasa-TPLink HS220 Driver
 * Original Hubitat driver implementation by James Shimota.
 * Supports HS220 KLAP dimmers using either IoT or Smart application protocol.
 * Credentials are retained by the Parent app; this child receives only the derived
 * KLAP local credential hash and its discovered LAN endpoint.
 *
 * Copyright 2026 James Shimota. Licensed under the Apache License, Version 2.0.
 *
 * Changelog:
 * v1.3.0 2026-12-17  Production release; no device behavior changes. Development history retained.
 * v0.1.16-dev 2026-12-09  Supports an explicit zero-second setLevel duration as an
 *                         immediate transition, using the driver's direct relay /
 *                         brightness command path. Null duration retains default
 *                         behavior; positive durations retain timed transitions.
 * v0.1.15-dev 2026-12-09  Simplifies routine command logging: INFO reports actual switch
 *                         transitions using the device label; protocol verification,
 *                         readback, and non-switch attribute chatter move to DEBUG.
 *                         Duplicate-command-busy notices move to DEBUG. No control behavior changes.
 * v0.1.14-dev 2026-12-09  Prevents initialization from orphaning an active KLAP
 *                         request. Preserves the pending lock and re-arms its
 *                         generation-specific timeout; idle initialization still
 *                         clears stale timeout state. No protocol or device behavior changes.
 * v0.1.13-dev 2026-12-07  Reduces routine read, configuration-verification, and
 *                         scheduling messages to DEBUG. INFO remains for switch,
 *                         dimmer, and restart command completion and actual
 *                         attribute changes. No device behavior changes.
 * v0.1.12-dev 2026-12-07  Hardens SmartProtocol fade component negotiation so a
 *                         missing/unreported component cannot cause repeated
 *                         configuration retries. Verifies IoT fade durations
 *                         against get_dimmer_parameters readback when returned.
 *                         Preserves verified SmartProtocol fade, LED, and core
 *                         switch/dimmer behavior from v0.1.11-dev. Smart fade-on
 *                         and fade-off were independently configured, read back,
 *                         and physically verified at approximately 3 seconds on
 *                         the Dining Room HS220 (192.168.1.56).
 * v0.1.11-dev 2026-12-07  Replaces legacy LED On/Off commands with a four-mode
 *                         SmartProtocol LED Control preference (Synchronous,
 *                         Inverse, Always On, Always Off). Writes set_led_info
 *                         while preserving the device's other LED configuration;
 *                         verifies with get_led_info. IoT LED status readback remains.
 * v0.1.10-dev 2026-12-07  Adds SmartProtocol fade-on/fade-off configuration using
 *                         the negotiated on_off_gradually component (v2+). Reads
 *                         component versions and verifies configured durations
 *                         through get_on_off_gradually_info. IoT behavior unchanged.
 * v0.1.9-dev  2026-12-07  Interpret SmartProtocol LED rule 'toggle' as the inverse
 *                         of the dimmer switch state. Synchronous follows switch;
 *                         always/never modes report fixed LED state. IoT LED behavior
 *                         and all LED write-command restrictions remain unchanged.
 * v0.1.8-dev  2026-12-07  Initial SmartProtocol LED rule readback; superseded by
 *                         v0.1.9 mapping of toggle to inverse switch state.
 * v0.1.7-dev  2026-12-07  Adds SmartProtocol LED-state readback to the existing 'led'
 *                         attribute. Reads the LED rule with get_led_info and
 *                         derives the indicator state for recognized modes.
 * v0.1.6-dev  2026-12-07  Uses Hubitat's sandbox-approved now() timestamp for
 *                         SmartProtocol requests. No protocol or device behavior changes.
 * v0.1.5-dev  2026-12-07  Adds SmartProtocol HS220 support over the existing KLAP v2
 *                         session. Uses Smart method/params requests for state,
 *                         on/off, and brightness; verifies commands with readback.
 *                         IoT behavior remains unchanged. Smart fade, LED, and reboot
 *                         commands are explicitly held because their Smart mappings
 *                         have not been verified.
 * v0.1.4-dev  2026-12-06  Adds KS200-style LED on/off commands over the existing HS220
 *                         KLAP session, verifies the requested led_off value with
 *                         system.get_sysinfo, and publishes the LED state. Uses the
 *                         proven Dave Gutheinz IoT command mapping.
 * v0.1.3-dev  2026-12-07  Rejects Switch Level values outside the supported 0-100
 *                         range instead of silently clamping invalid requests.
 * v0.1.2-dev  2026-12-07  Standardizes fade and setLevel durations on seconds at the
 *                         Hubitat interface; converts to milliseconds only in the
 *                         KLAP payload and reports fade settings in seconds.
 * v0.1.1-dev  2026-12-07  Adds configurable fade-on/fade-off device settings,
 *                         timed brightness transitions, and readback of dimmer
 *                         configuration/default behavior where returned by the
 *                         IoT device. LED multi-mode and default-state writes are
 *                         held pending confirmation of their local command format.
 * v0.1.0-dev  2026-12-06  Initial HS220 driver implementation. Adds
 *                         Switch Level capability and IoT dimmer brightness control.
 *                         SmartProtocol HS220 variants remain unsupported pending
 *                         protocol implementation and device testing.
 */
static String version() { '1.3.0' }

metadata {
    definition(name: 'Kasa-TPLink HS220', namespace: 'jshimota', author: 'James Shimota') {
        capability 'Switch'
        capability 'SwitchLevel'
        capability 'Actuator'
        capability 'Refresh'
        capability 'Configuration'
        attribute 'healthStatus', 'enum', ['unknown', 'offline', 'online']
        attribute 'connectionStatus', 'enum', ['unknown', 'connected', 'disconnected']
        attribute 'driverVersion', 'string'
        attribute 'led', 'enum', ['on', 'off']
        attribute 'ipAddress', 'string'
        attribute 'port', 'string'
        attribute 'fadeOnTime', 'number'
        attribute 'fadeOffTime', 'number'
        attribute 'softOnBehavior', 'string'
        attribute 'hardOnBehavior', 'string'
        command 'fadeOn', [[name:'Duration (seconds)', type:'NUMBER', description:'Transition duration in seconds (1-10)'] ]
        command 'fadeOff', [[name:'Duration (seconds)', type:'NUMBER', description:'Transition duration in seconds (1-10)'] ]
        command 'applyFadeSettings'
        command 'rebootDevice'
        command 'Health Check'
        command 'resetDriver'
    }
    preferences {
        input name: 'HealthCheckInterval', type: 'enum', title: '<b>Health Check Interval</b>',
            options: ['0':'Disabled','60':'Every Hour','240':'Every 4 Hours','480':'Every 8 Hours','720':'Every 12 Hours','1440':'Every 24 Hours'], defaultValue: '480'
        input name: 'StatePollInterval', type: 'enum', title: '<b>State Synchronization Interval</b>',
            options: ['15':'Every 15 Seconds','30':'Every 30 Seconds','45':'Every 45 Seconds','60':'Every 1 Minute','150':'Every 2.5 Minutes','300':'Every 5 Minutes','900':'Every 15 Minutes','1800':'Every 30 Minutes'], defaultValue: '300', required: true
        input name: 'FadeOnTime', type: 'enum', title: '<b>Fade On Duration</b>',
            options: ['1':'1 second','2':'2 seconds','3':'3 seconds','4':'4 seconds','5':'5 seconds','6':'6 seconds','7':'7 seconds','8':'8 seconds','9':'9 seconds','10':'10 seconds'], defaultValue: '1', required: true
        input name: 'FadeOffTime', type: 'enum', title: '<b>Fade Off Duration</b>',
            options: ['1':'1 second','2':'2 seconds','3':'3 seconds','4':'4 seconds','5':'5 seconds','6':'6 seconds','7':'7 seconds','8':'8 seconds','9':'9 seconds','10':'10 seconds'], defaultValue: '1', required: true
        input name: 'LedControlMode', type: 'enum', title: '<b>LED Control Mode (Only supported by HS220 with Smart)</b>',
            description: 'Only supported by HS220 devices using the Smart application protocol. Has no effect on HS220 IoT devices.',
            options: ['auto':'Synchronous Mode','toggle':'Inverse Mode','always':'Always On','never':'Always Off'], defaultValue: 'toggle', required: true
        input name: 'logInfoEnable', type: 'bool', title: 'Logging - Enable Info Logging', defaultValue: true, required: true
        input name: 'logErrorEnable', type: 'bool', title: 'Logging - Enable Error Logging', defaultValue: true, required: true
        input name: 'logWarnEnable', type: 'bool', title: 'Logging - Enable Warning Logging', defaultValue: true, required: true
        input name: 'logDebugEnable', type: 'bool', title: 'Logging - Enable Debug Logging', defaultValue: false, required: true
        input name: 'logTraceEnable', type: 'bool', title: 'Logging - Enable Trace Logging', defaultValue: false, required: true
    }
}

void installed() {
    logInfo "Installing Kasa HS220 driver v${version()}"
    initializeHealthCheckPhase()
    sendEvent(name:'healthStatus', value:'unknown')
    initialize(true)
}

void updated() {
    logInfo 'Preferences updated'
    initialize(false)
    state.pendingLedPreferenceAfterFade = true
    runIn(2, 'applyFadeSettings')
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
def setLevel(level, duration = null) {
    BigDecimal requestedValue
    try {
        requestedValue = level as BigDecimal
    } catch (e) {
        throw new IllegalArgumentException("Set Level requires a numeric value from 0 to 100; received '${level}'.")
    }
    if (requestedValue < 0 || requestedValue > 100) {
        throw new IllegalArgumentException("Set Level must be between 0 and 100; received ${requestedValue}. No device command was sent.")
    }
    if (requestedValue.stripTrailingZeros().scale() > 0) {
        throw new IllegalArgumentException("Set Level requires a whole-number value from 0 to 100; received ${requestedValue}. No device command was sent.")
    }
    Integer requestedLevel = requestedValue.intValue()
    // Hubitat SwitchLevel duration is expressed in seconds; HS220 IoT expects milliseconds.
    // An explicit zero means immediate: use the direct relay/brightness path rather
    // than a timed transition request. Null retains the device's default behavior.
    Integer durationMs = null
    if (duration != null) {
        BigDecimal requestedDuration
        try {
            requestedDuration = duration as BigDecimal
        } catch (e) {
            throw new IllegalArgumentException("Set Level duration must be 0 or 1-10 seconds; received '${duration}'.")
        }
        if (requestedDuration < 0) {
            throw new IllegalArgumentException("Set Level duration cannot be negative; received ${requestedDuration}.")
        }
        if (requestedDuration > 0) {
            durationMs = secondsToMilliseconds(requestedDuration, 'Set Level duration')
            if (durationMs == null || durationMs < 0) return
        }
    }
    beginKlapOperation('level', false, requestedLevel, durationMs)
}
def fadeOn(durationSeconds) {
    Integer duration = secondsToMilliseconds(durationSeconds, 'Fade On duration')
    if (duration == null || duration < 0) return
    Integer level = (device.currentValue('level') ?: 100) as Integer
    beginKlapOperation('level', false, Math.max(1, Math.min(100, level)), duration)
}
def fadeOff(durationSeconds) {
    Integer duration = secondsToMilliseconds(durationSeconds, 'Fade Off duration')
    if (duration == null || duration < 0) return
    beginKlapOperation('level', false, 0, duration)
}
private Integer secondsToMilliseconds(value, String label) {
    BigDecimal seconds = value as BigDecimal
    if (seconds < 1 || seconds > 10) {
        logWarn "${label} must be between 1 and 10 seconds; received ${seconds}."
        return -1
    }
    return (seconds * 1000).intValue()
}
private Integer fadeSettingSeconds(String settingName) {
    BigDecimal configured = (settings[settingName] ?: '1') as BigDecimal
    // Migrate the previous preference representation (500/1000/2000/3000 ms).
    if (configured > 10) configured = configured / 1000
    return Math.max(1, Math.min(10, configured.intValue()))
}
def applyFadeSettings() { beginKlapOperation('fadeConfig') }
private void applyLedModeSetting() { beginKlapOperation('ledConfig') }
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

private void beginKlapOperation(String operation, Boolean healthCheck = false, Integer requestedLevel = null, Integer requestedDuration = null) {
    sendEvent(name:'driverVersion', value:version(), isStateChange:true, descriptionText:"Driver version ${version()}")
    if (state.operationPending == true) { logDebug 'Command ignored because a KLAP request is already in progress.'; return }
    Map parentData = null
    try { parentData = parent?.getDeviceData(device.deviceNetworkId) as Map } catch (e) { logError "Parent device lookup failed: ${e.message}" }
    String model = (parentData?.model ?: getDataValue('model') ?: '').toString().toUpperCase()
    String protocol = (parentData?.protocol ?: getDataValue('protocol') ?: '').toString().toUpperCase()
    String deviceType = (parentData?.deviceType ?: parentData?.type ?: getDataValue('deviceType') ?: '').toString().toUpperCase()
    String baseUrl = (parentData?.baseUrl ?: getDataValue('baseUrl') ?: '').toString().replaceAll('/+$','')
    updateNetworkAttributes(parentData, baseUrl)
    Boolean smartProtocol = deviceType.contains('SMART.KASASWITCH')
    Boolean iotProtocol = !deviceType || deviceType.contains('IOT.SMARTPLUGSWITCH')
    if (!(model.startsWith('HS220')) || protocol != 'KLAP' || !(baseUrl ==~ /^https?:\/\/.+\/app$/) || !(smartProtocol || iotProtocol)) {
        logError "Unsupported or incomplete Parent device record (model=${model ?: 'missing'}, deviceType=${deviceType ?: 'missing'}, protocol=${protocol ?: 'missing'}, baseUrl=${baseUrl ?: 'missing'}). HS220 requires an identified IoT or Smart KLAP service family."
        sendEvent(name:'healthStatus', value:'offline')
        sendEvent(name:'connectionStatus', value:'disconnected')
        return
    }
    if (operation == 'ledConfig' && !smartProtocol) {
        state.pendingLedPreferenceAfterFade = false
        logInfo 'LED Control Mode preference ignored: it is supported only by HS220 devices using the Smart application protocol.'
        return
    }
    if (smartProtocol && operation == 'reboot') {
        logWarn "${operation} is not sent: the SmartProtocol HS220 command mapping has not been verified."
        sendEvent(name:'connectionStatus', value:'connected', isStateChange:false)
        return
    }
    if (smartProtocol && operation == 'level' && requestedDuration != null) {
        logWarn 'Timed brightness transitions are not sent to SmartProtocol HS220; the Smart dimmer transition mapping has not been verified.'
        return
    }
    if (smartProtocol && operation == 'fadeConfig') {
        Map componentVersions = state.smartComponentVersions instanceof Map ? state.smartComponentVersions as Map : [:]
        Integer transitionVersion = componentVersions.on_off_gradually == null ? null : componentVersions.on_off_gradually as Integer
        if (transitionVersion == null) {
            if (state.smartComponentNegotiationAttempted == true) {
                state.pendingSmartFadeConfig = false
                logWarn 'Smart fade configuration is not sent: component_nego did not report an on_off_gradually version. No further automatic negotiation retry will be attempted until the driver is reset or a later successful negotiation reports the component.'
                if (state.pendingLedPreferenceAfterFade == true) {
                    state.pendingLedPreferenceAfterFade = false
                    runIn(1, 'applyLedModeSetting')
                }
                return
            }
            state.pendingSmartFadeConfig = true
            logDebug 'Negotiating SmartProtocol components before applying HS220 fade settings.'
            beginKlapOperation('read')
            return
        }
        if (transitionVersion < 2) {
            logWarn "Smart fade configuration is not sent: on_off_gradually component v2+ is required (reported=${transitionVersion})."
            if (state.pendingLedPreferenceAfterFade == true) {
                state.pendingLedPreferenceAfterFade = false
                runIn(1, 'applyLedModeSetting')
            }
            return
        }
    }
    String localHash = null
    try { localHash = parent?.getKlapLocalHashForChild(false) as String } catch (e) { logError "Parent primary credential accessor unavailable: ${e.message}" }
    if (!localHash) { logError 'Parent did not provide a derived KLAP credential hash.'; sendEvent(name:'healthStatus', value:'offline'); return }
    Map ctx = [operation:operation, requestedLevel:requestedLevel, requestedDuration:requestedDuration, healthCheck:healthCheck, baseUrl:baseUrl, localHash:localHash,
               protocolFamily:(smartProtocol ? 'SMART' : 'IOT'),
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
    if (ctx.protocolFamily == 'SMART') sendSmartEncryptedRequest(ctx)
    else sendEncryptedRequest(ctx)
}

private String smartTerminalUuid() {
    if (state.smartTerminalUuid) return state.smartTerminalUuid.toString()
    UUID uuid = UUID.randomUUID()
    byte[] raw = new byte[16]
    long most = uuid.mostSignificantBits
    long least = uuid.leastSignificantBits
    for (int i = 0; i < 8; i++) raw[i] = (byte)(most >>> (56 - (i * 8)))
    for (int i = 0; i < 8; i++) raw[8 + i] = (byte)(least >>> (56 - (i * 8)))
    byte[] digestBytes = java.security.MessageDigest.getInstance('MD5').digest(raw)
    state.smartTerminalUuid = digestBytes.encodeBase64().toString()
    return state.smartTerminalUuid.toString()
}

private void sendSmartEncryptedRequest(Map ctx) {
    try {
        List requests = []
        if (ctx.operation in ['on','off','level']) {
            Map params = [:]
            if (ctx.operation == 'on') params.device_on = true
            else if (ctx.operation == 'off' || ((ctx.requestedLevel ?: 0) as Integer) == 0) params.device_on = false
            else { params.device_on = true; params.brightness = ctx.requestedLevel as Integer }
            requests << [method:'set_device_info', params:params]
        } else if (ctx.operation == 'ledConfig') {
            if (ctx.smartLedStage == null) {
                requests << [method:'get_led_info']
            } else if (ctx.smartLedStage == 'verify') {
                requests << [method:'set_led_info', params:ctx.smartLedPayload]
                requests << [method:'get_led_info']
            }
        } else if (ctx.operation == 'fadeConfig') {
            Integer fadeOnSeconds = fadeSettingSeconds('FadeOnTime')
            Integer fadeOffSeconds = fadeSettingSeconds('FadeOffTime')
            if (ctx.smartFadeStage == null) ctx.smartFadeStage = 'on'
            if (ctx.smartFadeStage == 'on') {
                requests << [method:'set_on_off_gradually_info',
                             params:[on_state:[enable:true, duration:fadeOnSeconds]]]
            } else {
                requests << [method:'set_on_off_gradually_info',
                             params:[off_state:[enable:true, duration:fadeOffSeconds]]]
                requests << [method:'get_on_off_gradually_info']
            }
        }
        requests << [method:'get_device_info']
        if (ctx.operation == 'read') {
            requests << [method:'component_nego']
            requests << [method:'get_led_info']
            requests << [method:'get_on_off_gradually_info']
        }
        Map request = [method:'multipleRequest', request_time_milis:now(),
                       terminal_uuid:smartTerminalUuid(), params:[requests:requests]]
        int sequence = ((ctx.nextSequence as Integer) + 1) as Integer
        ctx.nextSequence = sequence
        byte[] seqBytes = intBytes(sequence)
        byte[] iv = concat([ctx.encIv,seqBytes])
        javax.crypto.Cipher cipher = javax.crypto.Cipher.getInstance('AES/CBC/PKCS5Padding')
        cipher.init(javax.crypto.Cipher.ENCRYPT_MODE,new javax.crypto.spec.SecretKeySpec(ctx.encKey,'AES'),new javax.crypto.spec.IvParameterSpec(iv))
        byte[] encrypted = cipher.doFinal(new groovy.json.JsonBuilder(request).toString().getBytes('UTF-8'))
        byte[] signature = digest('SHA-256',concat([ctx.encSig,seqBytes,encrypted]))
        ctx.operationSeq = sequence
        logDebug "Sending SmartProtocol KLAP request with sequence ${sequence}; methods=${requests.collect { it.method }}; fadeStage=${ctx.smartFadeStage ?: 'n/a'}"
        asynchttpPost('parseSmartEncryptedResponse',[uri:"${ctx.baseUrl}/request?seq=${sequence}",headers:['Cookie':ctx.cookie,'Connection':'close'],
            body:concat([signature,encrypted]),contentType:'application/octet-stream',requestContentType:'application/octet-stream',timeout:10],ctx)
    } catch(e) { finishOperation(ctx,false,"Could not send SmartProtocol KLAP request: ${e.class.simpleName}: ${e.message}") }
}

void parseSmartEncryptedResponse(resp, Map ctx) {
    if (!isCurrentRequest(ctx)) return
    try {
        if (resp?.status != 200 || !resp?.data) { finishOperation(ctx,false,"SmartProtocol KLAP request HTTP ${resp?.status ?: 'no response'}"); return }
        byte[] packet = resp.data.toString().decodeBase64()
        if (packet.length <= 32) { finishOperation(ctx,false,'SmartProtocol response shorter than signature'); return }
        byte[] cipherText = slice(packet,32,packet.length)
        byte[] seqBytes = intBytes(ctx.operationSeq as Integer)
        byte[] expectedSignature = digest('SHA-256',concat([ctx.encSig,seqBytes,cipherText]))
        if (!equalBytes(expectedSignature,slice(packet,0,32))) { finishOperation(ctx,false,'SmartProtocol response signature validation failed'); return }
        javax.crypto.Cipher cipher = javax.crypto.Cipher.getInstance('AES/CBC/PKCS5Padding')
        cipher.init(javax.crypto.Cipher.DECRYPT_MODE,new javax.crypto.spec.SecretKeySpec(ctx.encKey,'AES'),new javax.crypto.spec.IvParameterSpec(concat([ctx.encIv,seqBytes])))
        String decryptedJson = new String(cipher.doFinal(cipherText),'UTF-8')
        Map response = new groovy.json.JsonSlurper().parseText(decryptedJson) as Map
        Integer topError = response.error_code == null ? 0 : (response.error_code as Integer)
        if (topError != 0) { finishOperation(ctx,false,"SmartProtocol returned error_code ${topError}"); return }
        List replies = response?.result?.responses instanceof List ? response.result.responses as List : []
        Map infoReply = replies.find { it?.method == 'get_device_info' } as Map
        Map setReply = replies.find { it?.method == 'set_device_info' } as Map
        Map ledReply = replies.find { it?.method == 'get_led_info' } as Map
        Map ledSetReply = replies.find { it?.method == 'set_led_info' } as Map
        Map componentReply = replies.find { it?.method == 'component_nego' } as Map
        Map fadeInfoReply = replies.find { it?.method == 'get_on_off_gradually_info' } as Map
        Map fadeSetReply = replies.find { it?.method == 'set_on_off_gradually_info' } as Map
        Map info = infoReply?.result instanceof Map ? infoReply.result as Map : (response?.result instanceof Map && response.result.device_on != null ? response.result as Map : null)

        if (ctx.operation == 'read') state.smartComponentNegotiationAttempted = true
        if (componentReply?.result?.component_list instanceof List) {
            Map versions = [:]
            (componentReply.result.component_list as List).each { component ->
                if (component?.id != null && component?.ver_code != null) versions[component.id.toString()] = component.ver_code as Integer
            }
            if (!versions.isEmpty()) {
                state.smartComponentVersions = versions
                logDebug "SmartProtocol negotiated component versions: ${versions}"
            } else {
                logWarn 'SmartProtocol component_nego returned an empty component list; optional component-dependent configuration will remain disabled.'
            }
        } else if (ctx.operation == 'read' && componentReply == null) {
            logWarn 'SmartProtocol component_nego did not return a component list; optional component-dependent configuration cannot be confirmed.'
        }
        if (setReply && setReply.error_code != null && (setReply.error_code as Integer) != 0) {
            finishOperation(ctx,false,"SmartProtocol set_device_info rejected the command (error_code=${setReply.error_code})"); return
        }
        if (ctx.operation == 'fadeConfig' && (!(fadeSetReply instanceof Map) || fadeSetReply.error_code == null || (fadeSetReply.error_code as Integer) != 0)) {
            finishOperation(ctx,false,"SmartProtocol set_on_off_gradually_info was not positively acknowledged for ${ctx.smartFadeStage} state (reply=${fadeSetReply})"); return
        }
        if (ctx.operation == 'ledConfig') {
            if (ctx.smartLedStage == null) {
                if (!(ledReply instanceof Map) || ledReply.error_code == null || (ledReply.error_code as Integer) != 0 || !(ledReply.result instanceof Map)) {
                    finishOperation(ctx,false,"SmartProtocol get_led_info could not be read before LED preference update (reply=${ledReply})"); return
                }
                String desiredRule = (settings.LedControlMode ?: 'toggle').toString()
                if (!(desiredRule in ['auto','toggle','always','never'])) {
                    finishOperation(ctx,false,"Unsupported HS220 LED Control Mode preference '${desiredRule}'"); return
                }
                Map ledPayload = new LinkedHashMap(ledReply.result as Map)
                ledPayload.led_rule = desiredRule
                ctx.smartLedPayload = ledPayload
                ctx.smartLedDesiredRule = desiredRule
                ctx.smartLedStage = 'verify'
                sendSmartEncryptedRequest(ctx)
                return
            }
            if (!(ledSetReply instanceof Map) || ledSetReply.error_code == null || (ledSetReply.error_code as Integer) != 0) {
                finishOperation(ctx,false,"SmartProtocol set_led_info was not positively acknowledged (reply=${ledSetReply})"); return
            }
            String actualRule = ledReply?.result?.led_rule?.toString()?.toLowerCase()
            if (actualRule != ctx.smartLedDesiredRule?.toString()) {
                finishOperation(ctx,false,"HS220 LED Control Mode readback mismatch (expected=${ctx.smartLedDesiredRule}, actual=${actualRule})"); return
            }
            logDebug "HS220 Smart LED Control Mode verified: ${actualRule}"
        }
        if (!info || info.device_on == null) {
            finishOperation(ctx,false,"SmartProtocol get_device_info did not return device_on (rootKeys=${response.keySet().sort()}, resultKeys=${response?.result instanceof Map ? response.result.keySet().sort() : []})"); return
        }
        Boolean isOn = (info.device_on == true || info.device_on.toString() in ['1','true'])
        String switchValue = isOn ? 'on' : 'off'
        sendIfChanged('switch',switchValue,'SmartProtocol HS220 switch state')
        Map ledInfo = ledReply?.result instanceof Map ? ledReply.result as Map : null
        String ledRule = ledInfo?.led_rule?.toString()?.toLowerCase()
        String ledValue = null
        if (ledRule in ['toggle','inverse','inverse_mode']) ledValue = isOn ? 'off' : 'on'
        else if (ledRule in ['auto','sync','synchronous','synchronous_mode']) ledValue = isOn ? 'on' : 'off'
        else if (ledRule in ['always','always_on','on']) ledValue = 'on'
        else if (ledRule in ['never','always_off','off']) ledValue = 'off'
        if (ledValue != null) sendIfChanged('led',ledValue,"SmartProtocol HS220 locator LED state (${ledRule})")
        else if (ledRule != null) logDebug "SmartProtocol LED rule '${ledRule}' is not recognized; LED state was not changed"
        if (info.brightness != null) {
            Integer brightness = Math.max(0,Math.min(100,(info.brightness as Integer)))
            sendIfChanged('level',brightness,'SmartProtocol HS220 dimmer brightness')
        } else if (ctx.operation == 'level' && (ctx.requestedLevel as Integer) > 0) {
            finishOperation(ctx,false,'SmartProtocol accepted the request but get_device_info did not return brightness; dimmer control could not be verified')
            return
        }

        if (ctx.operation == 'fadeConfig' && ctx.smartFadeStage == 'on') {
            ctx.smartFadeStage = 'off'
            sendSmartEncryptedRequest(ctx)
            return
        }
        if (ctx.operation == 'fadeConfig' && ctx.smartFadeStage == 'off') {
            if (!(fadeInfoReply instanceof Map) || fadeInfoReply.error_code == null || (fadeInfoReply.error_code as Integer) != 0) {
                finishOperation(ctx,false,"SmartProtocol get_on_off_gradually_info was not positively acknowledged (reply=${fadeInfoReply})")
                return
            }
            Map fadeInfo = fadeInfoReply?.result instanceof Map ? fadeInfoReply.result as Map : null
            Map onState = fadeInfo?.on_state instanceof Map ? fadeInfo.on_state as Map : null
            Map offState = fadeInfo?.off_state instanceof Map ? fadeInfo.off_state as Map : null
            Integer expectedOn = fadeSettingSeconds('FadeOnTime')
            Integer expectedOff = fadeSettingSeconds('FadeOffTime')
            if (!(onState instanceof Map) || !(offState instanceof Map) ||
                onState.duration == null || offState.duration == null ||
                (onState.duration as Integer) != expectedOn ||
                (offState.duration as Integer) != expectedOff ||
                onState.enable != true || offState.enable != true) {
                finishOperation(ctx,false,"SmartProtocol fade settings were not confirmed (on=${onState}, off=${offState}, expected=${expectedOn}/${expectedOff}s)")
                return
            }
            sendIfChanged('fadeOnTime',onState.duration as Integer,'SmartProtocol fade-on setting read (seconds)')
            sendIfChanged('fadeOffTime',offState.duration as Integer,'SmartProtocol fade-off setting read (seconds)')
            logDebug "SmartProtocol HS220 fade settings confirmed: on=${expectedOn}s, off=${expectedOff}s"
        }
        if (ctx.operation == 'read' && fadeInfoReply?.result instanceof Map) {
            Map fadeInfo = fadeInfoReply.result as Map
            Map onState = fadeInfo.on_state instanceof Map ? fadeInfo.on_state as Map : null
            Map offState = fadeInfo.off_state instanceof Map ? fadeInfo.off_state as Map : null
            if (onState?.duration != null) sendIfChanged('fadeOnTime', onState.enable == true ? onState.duration as Integer : 0, 'SmartProtocol fade-on setting read (seconds)')
            if (offState?.duration != null) sendIfChanged('fadeOffTime', offState.enable == true ? offState.duration as Integer : 0, 'SmartProtocol fade-off setting read (seconds)')
        }

        if (ctx.operation == 'on' && !isOn) { finishOperation(ctx,false,'SmartProtocol ON command was not confirmed by get_device_info'); return }
        if (ctx.operation == 'off' && isOn) { finishOperation(ctx,false,'SmartProtocol OFF command was not confirmed by get_device_info'); return }
        if (ctx.operation == 'level') {
            Integer requested = ctx.requestedLevel as Integer
            if (requested == 0 && isOn) { finishOperation(ctx,false,'SmartProtocol level 0 did not turn the dimmer off as requested'); return }
            if (requested > 0 && (!isOn || info.brightness == null || (info.brightness as Integer) != requested)) {
                finishOperation(ctx,false,"SmartProtocol brightness readback did not match the requested level ${requested} (on=${isOn}, brightness=${info.brightness})")
                return
            }
        }
        markHealthCheckSuccess()
        sendEvent(name:'connectionStatus',value:'connected',isStateChange:false)
        finishOperation(ctx,true,"${ctx.operation} verified via HS220 SmartProtocol; device state ${switchValue.toUpperCase()}")
    } catch(e) { finishOperation(ctx,false,"SmartProtocol response processing failed: ${e.class.simpleName}: ${e.message}") }
}

private void sendEncryptedRequest(Map ctx) {
    try {
        // IoT HS220 identity uses KLAP as the encrypted transport and the
        // legacy IoT command tree for relay and dimmer operations. SmartProtocol
        // requests use the separate method/params envelope in sendSmartEncryptedRequest.
        Map systemRequest = [:]
        Map dimmerRequest = [:]
        if (ctx.operation in ['on','off']) {
            systemRequest.set_relay_state = [state:(ctx.operation == 'on' ? 1 : 0)]
        } else if (ctx.operation == 'level') {
            Integer level = ctx.requestedLevel as Integer
            if (ctx.requestedDuration != null) {
                dimmerRequest.set_dimmer_transition = [brightness:level, duration:(ctx.requestedDuration as Integer)]
            } else if (level <= 0) {
                systemRequest.set_relay_state = [state:0]
            } else {
                systemRequest.set_relay_state = [state:1]
                dimmerRequest.set_brightness = [brightness:level]
            }
        } else if (ctx.operation == 'reboot') {
            systemRequest.reboot = [delay:1]
        } else if (ctx.operation == 'fadeConfig') {
            Integer fadeOnSeconds = fadeSettingSeconds('FadeOnTime')
            Integer fadeOffSeconds = fadeSettingSeconds('FadeOffTime')
            dimmerRequest.set_fade_on_time = [fadeTime:(fadeOnSeconds * 1000)]
            dimmerRequest.set_fade_off_time = [fadeTime:(fadeOffSeconds * 1000)]
        }
        systemRequest.get_sysinfo = [:]
        if (ctx.operation == 'read' || ctx.operation == 'fadeConfig') {
            dimmerRequest.get_dimmer_parameters = [:]
            dimmerRequest.get_default_behavior = [:]
        }
        Map body = [system:systemRequest]
        if (!dimmerRequest.isEmpty()) body['smartlife.iot.dimmer'] = dimmerRequest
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
        Map rebootReply = system.reboot instanceof Map ? system.reboot as Map : null
        Map dimmer = response['smartlife.iot.dimmer'] instanceof Map ? response['smartlife.iot.dimmer'] as Map : [:]
        Map brightnessReply = dimmer.set_brightness instanceof Map ? dimmer.set_brightness as Map : null
        Map transitionReply = dimmer.set_dimmer_transition instanceof Map ? dimmer.set_dimmer_transition as Map : null
        Map fadeOnReply = dimmer.set_fade_on_time instanceof Map ? dimmer.set_fade_on_time as Map : null
        Map fadeOffReply = dimmer.set_fade_off_time instanceof Map ? dimmer.set_fade_off_time as Map : null
        Map dimmerParameters = dimmer.get_dimmer_parameters instanceof Map ? dimmer.get_dimmer_parameters as Map : null
        Map defaultBehavior = dimmer.get_default_behavior instanceof Map ? dimmer.get_default_behavior as Map : null
        logDebug "KLAP IoT response structure: rootKeys=${response.keySet().sort()}, systemKeys=${system.keySet().sort()}, sysinfoKeys=${sysInfo instanceof Map ? sysInfo.keySet().sort() : []}, relayReply=${relayReply}, brightnessReply=${brightnessReply}, transitionReply=${transitionReply}, fadeOnReply=${fadeOnReply}, fadeOffReply=${fadeOffReply}, dimmerParameters=${dimmerParameters}, defaultBehavior=${defaultBehavior}, rebootReply=${rebootReply}"
        if (system.isEmpty()) {
            finishOperation(ctx,false,"IoT response did not include system data (rootKeys=${response.keySet().sort()}, decryptedLength=${decryptedJson.length()})")
            return
        }
        if (sysInfo?.err_code != null && sysInfo.err_code != 0) {
            finishOperation(ctx,false,"system.get_sysinfo protocol error ${sysInfo.err_code}")
            return
        }
        if (ctx.operation in ['on','off','level'] && relayReply?.err_code != null && relayReply.err_code != 0) {
            finishOperation(ctx,false,"system.set_relay_state protocol error ${relayReply.err_code}")
            return
        }
        if (ctx.operation == 'level' && ctx.requestedDuration == null && (ctx.requestedLevel as Integer) > 0) {
            if (!(brightnessReply instanceof Map) || brightnessReply.err_code != 0) {
                finishOperation(ctx,false,"smartlife.iot.dimmer.set_brightness was not positively acknowledged (reply=${brightnessReply})")
                return
            }
        }
        if (ctx.operation == 'level' && ctx.requestedDuration != null) {
            if (!(transitionReply instanceof Map) || transitionReply.err_code != 0) {
                finishOperation(ctx,false,"smartlife.iot.dimmer.set_dimmer_transition was not positively acknowledged (reply=${transitionReply})")
                return
            }
        }
        if (ctx.operation == 'fadeConfig' && ((fadeOnReply?.err_code != null && fadeOnReply.err_code != 0) || (fadeOffReply?.err_code != null && fadeOffReply.err_code != 0))) {
            finishOperation(ctx,false,"HS220 fade configuration rejected (fadeOn=${fadeOnReply}, fadeOff=${fadeOffReply})")
            return
        }
        if (ctx.operation == 'reboot') {
            if (rebootReply?.err_code != null && rebootReply.err_code != 0) {
                finishOperation(ctx,false,"system.reboot protocol error ${rebootReply.err_code}")
            } else if (rebootReply instanceof Map && rebootReply.err_code == 0) {
                sendEvent(name:'connectionStatus',value:'disconnected',descriptionText:'HS220 restart requested')
                sendEvent(name:'healthStatus',value:'unknown',descriptionText:'HS220 is restarting')
                finishOperation(ctx,true,'HS220 remote restart accepted; device will reconnect after reboot')
            } else {
                finishOperation(ctx,false,'system.reboot response was not present; restart was not verified')
            }
            return
        }
        if (!sysInfo || sysInfo.relay_state == null) {
            finishOperation(ctx,false,"IoT system.get_sysinfo response did not include relay_state (rootKeys=${response.keySet().sort()}, systemKeys=${system.keySet().sort()})")
            return
        }
        if (dimmerParameters?.fadeOnTime != null) sendIfChanged('fadeOnTime', Math.round((dimmerParameters.fadeOnTime as BigDecimal) / 1000G), 'HS220 fade-on setting read (seconds)')
        if (dimmerParameters?.fadeOffTime != null) sendIfChanged('fadeOffTime', Math.round((dimmerParameters.fadeOffTime as BigDecimal) / 1000G), 'HS220 fade-off setting read (seconds)')
        if (defaultBehavior?.soft_on instanceof Map) sendIfChanged('softOnBehavior', defaultBehavior.soft_on.mode ?: 'unknown', 'HS220 soft-on behavior read')
        if (defaultBehavior?.hard_on instanceof Map) sendIfChanged('hardOnBehavior', defaultBehavior.hard_on.mode ?: 'unknown', 'HS220 hard-on behavior read')
        if (ctx.operation == 'fadeConfig') {
            if (fadeOnReply?.err_code != 0 || fadeOffReply?.err_code != 0) {
                finishOperation(ctx,false,"HS220 fade configuration was not positively acknowledged (fadeOn=${fadeOnReply}, fadeOff=${fadeOffReply})")
                return
            }
            Integer expectedFadeOnMs = fadeSettingSeconds('FadeOnTime') * 1000
            Integer expectedFadeOffMs = fadeSettingSeconds('FadeOffTime') * 1000
            Integer actualFadeOnMs = dimmerParameters?.fadeOnTime == null ? null : (Math.round(dimmerParameters.fadeOnTime as BigDecimal) as Integer)
            Integer actualFadeOffMs = dimmerParameters?.fadeOffTime == null ? null : (Math.round(dimmerParameters.fadeOffTime as BigDecimal) as Integer)
            if (actualFadeOnMs != null && actualFadeOnMs != expectedFadeOnMs) {
                finishOperation(ctx,false,"HS220 IoT fade-on readback mismatch (expected=${expectedFadeOnMs}ms, actual=${actualFadeOnMs}ms)")
                return
            }
            if (actualFadeOffMs != null && actualFadeOffMs != expectedFadeOffMs) {
                finishOperation(ctx,false,"HS220 IoT fade-off readback mismatch (expected=${expectedFadeOffMs}ms, actual=${actualFadeOffMs}ms)")
                return
            }
            if (actualFadeOnMs != null && actualFadeOffMs != null) {
                logDebug "HS220 IoT fade settings verified by readback: on=${expectedFadeOnMs / 1000}s, off=${expectedFadeOffMs / 1000}s"
            } else {
                logDebug "HS220 IoT fade settings were acknowledged; complete readback was unavailable (fadeOn=${actualFadeOnMs}, fadeOff=${actualFadeOffMs})"
            }
        }
        String switchValue = (sysInfo.relay_state as Integer) == 1 ? 'on' : 'off'
        sendIfChanged('switch',switchValue,'HS220 switch state')
        if (sysInfo.led_off != null) {
            String ledValue = (sysInfo.led_off as Integer) == 1 ? 'off' : 'on'
            sendIfChanged('led',ledValue,'HS220 locator LED state')
        }
        if (sysInfo.brightness != null) {
            Integer brightness = Math.max(0, Math.min(100, (sysInfo.brightness as Integer)))
            sendIfChanged('level', brightness, 'Kasa dimmer brightness')
        }
        markHealthCheckSuccess()
        sendEvent(name:'connectionStatus',value:'connected',isStateChange:false)
        if (ctx.operation == 'level' && (ctx.requestedLevel as Integer) > 0 && sysInfo.brightness == null) {
            finishOperation(ctx,false,'HS220 brightness command response did not include brightness; command could not be verified')
            return
        }
        finishOperation(ctx,true,"${ctx.operation} verified via HS220 IoT protocol; device state ${switchValue.toUpperCase()}")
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
    if (ip) sendIfChanged('ipAddress', ip, 'Parent-reported HS220 IP address')
    if (portValue) sendIfChanged('port', portValue, 'Parent-reported HS220 port')
}

private void finishOperation(Map ctx, Boolean success, String message, Boolean stateAlreadyUpdated = false) {
    if (ctx?.generation != null && (state.requestGeneration as Integer) != (ctx.generation as Integer)) return
    state.operationPending = false
    state.healthCheckPending = false
    unschedule('deviceCommandTimeout')
    clearSession(ctx)
    if (!success) {
        state.healthCheckPending = false
        if (ctx?.operation == 'read' && state.pendingSmartFadeConfig == true) state.pendingSmartFadeConfig = false
        sendEvent(name:'connectionStatus',value:'disconnected')
        if (ctx?.healthCheck) sendEvent(name:'healthStatus',value:'offline')
        logError message
        if (ctx?.operation == 'read' && state.pendingLedPreferenceAfterFade == true) {
            state.pendingLedPreferenceAfterFade = false
            runIn(1, 'applyLedModeSetting')
        }
    } else {
        if (ctx?.operation == 'restart') logInfo message
        else logDebug message
        if (ctx?.operation == 'read' && state.pendingSmartFadeConfig == true) {
            state.pendingSmartFadeConfig = false
            runIn(1, 'applyFadeSettings')
        }
    }
    if (ctx?.operation == 'fadeConfig' && state.pendingLedPreferenceAfterFade == true) {
        state.pendingLedPreferenceAfterFade = false
        runIn(1, 'applyLedModeSetting')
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
        logWarn 'HS220 command timed out; pending session invalidated.'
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
    logInfo 'HS220 driver reset and reinitialized'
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
