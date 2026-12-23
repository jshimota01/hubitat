/*
 * JAS Sleepy Zigbee Device Passive Health Monitor Template
 * Version: 1.0.1
 * Updated: 2026-12-21
 * Author: jshimota
 *
 * Reusable source template for battery-powered Zigbee sleepy end-device drivers.
 * This is NOT a parent app, runtime dependency, or complete standalone driver.
 * Copy the applicable routines and integration points into each device driver.
 *
 * Changelog:
 * v1.0.1 12/21/26  jshimota  Added battery-report versus requested-read semantics;
 *                              clarified best-effort reporting configuration and
 *                              separated battery-report age from device health.
 * v1.0.0 12/21/26  jshimota  Initial passive sleepy-device health monitor template.
 *
 * DESIGN PRINCIPLES
 * - No active polling or ping for sleepy-device health.
 * - Only validated, accepted device-originated communication refreshes the
 *   internal last-communication timestamp and restores healthStatus to online.
 * - A valid response to a driver-requested read is still genuine communication.
 * - Battery measurements and battery-report occurrence are separate concepts.
 * - Battery-report timing is not used as a proxy for device health.
 * - Keep internal timestamps and scheduler offsets in driver state; do not add
 *   duplicate exposed attributes unless a device-specific requirement exists.
 * - Preserve existing state and schedule offset across normal preference updates.
 */

/* -------------------------------------------------------------------------
   1. METADATA INTEGRATION
   -------------------------------------------------------------------------
   Add to the driver's metadata definition:

       attribute "healthStatus", "enum", ["unknown", "offline", "online"]

   If the driver tracks actual unsolicited battery reports, add the following
   only if that driver does not already expose an equivalent attribute:

       attribute "lastBatteryReport", "string"

   Do not expose lastDeviceCommunication just to support the health monitor.
   It is an internal epoch-millisecond timestamp held in driver state.
*/

/* -------------------------------------------------------------------------
   2. LIFECYCLE INTEGRATION
   -------------------------------------------------------------------------
   In installed():
       initializeSleepyDeviceHealth(true)

   In updated(), configure(), and other normal initialization paths:
       initializeSleepyDeviceHealth(false)

   The isInstall argument is retained for clarity/future device-specific use.
   A normal preference update must NOT reset lastDeviceCommunication or the
   persisted randomized watchdog offset.

   If the driver has a deliberate full-reset command, decide explicitly whether
   that reset should clear the health state. If cleared, initialization will
   establish a fresh baseline and assign a new offset.
*/

/* -------------------------------------------------------------------------
   3. PASSIVE HEALTH CONFIGURATION / INITIALIZATION
   ------------------------------------------------------------------------- */

private void initializeSleepyDeviceHealth(Boolean isInstall = false) {
    if (device.currentValue("healthStatus") == null) {
        sendEvent(name: "healthStatus", value: "unknown")
    }

    // First-install/reset baseline only. Preserve existing communication time.
    if (state.lastDeviceCommunication == null) {
        state.lastDeviceCommunication = now()
        logDebug "Initial device communication baseline established; awaiting valid device communication."
    }

    scheduleSleepyDeviceHealthWatchdog()
}

/* -------------------------------------------------------------------------
   4. VALID COMMUNICATION MARKER
   -------------------------------------------------------------------------
   Call ONLY after a valid device-originated packet or response has been
   accepted and its meaningful payload has been successfully processed.

   A valid Read Attributes Response is genuine device communication and should
   call this routine even though it is NOT an unsolicited battery report.
*/

private void markDeviceCommunication() {
    // Epoch milliseconds for reliable elapsed-time calculations.
    state.lastDeviceCommunication = now()

    if (device.currentValue("healthStatus") != "online") {
        sendEvent(name: "healthStatus", value: "online", isStateChange: false, type: "physical")
        logInfo "Device communication restored; healthStatus is online."
    }
}

/* -------------------------------------------------------------------------
   5. RANDOMIZED HOURLY PASSIVE WATCHDOG
   -------------------------------------------------------------------------
   Default policy: offline after 24.5 hours without valid communication.
   Hourly evaluation means the offline transition can occur up to roughly one
   additional hour after the threshold.
*/

private void scheduleSleepyDeviceHealthWatchdog() {
    // Stable per-device minute offset spreads scheduled work across the hour.
    if (state.healthCheckOffsetMinutes == null) {
        state.healthCheckOffsetMinutes = new Random().nextInt(60)
        logDebug "Assigned randomized hourly health-check offset: minute ${state.healthCheckOffsetMinutes}."
    }

    int offsetMinutes = Math.max(0, Math.min(59, state.healthCheckOffsetMinutes as Integer))

    unschedule("checkSleepyDeviceHealth")
    schedule("0 ${offsetMinutes} * * * ?", "checkSleepyDeviceHealth")
    logDebug "Passive health watchdog scheduled hourly at minute ${offsetMinutes} (24.5-hour offline threshold)."
}

void checkSleepyDeviceHealth() {
    Long lastCommunication = state.lastDeviceCommunication as Long

    if (lastCommunication == null) {
        state.lastDeviceCommunication = now()
        logWarn "No device communication baseline was present; starting the 24.5-hour monitoring window."
        return
    }

    long elapsedMs = now() - lastCommunication
    final long timeoutMs = (24L * 60L * 60L * 1000L) + (30L * 60L * 1000L)

    if (elapsedMs >= timeoutMs) {
        if (device.currentValue("healthStatus") != "offline") {
            sendEvent(name: "healthStatus", value: "offline", type: "digital")
            logWarn "No valid device communication for 24.5 hours; healthStatus is offline."
        }
    } else {
        logTrace "Passive health watchdog: last communication ${String.format('%.2f', elapsedMs / 3600000.0)} hours ago; device remains ${device.currentValue('healthStatus') ?: 'unknown'}."
    }
}

/* -------------------------------------------------------------------------
   6. PARSE() INTEGRATION RULES
   -------------------------------------------------------------------------
   Call markDeviceCommunication() after successful processing of valid messages
   such as (as applicable to the device):
   - Valid IAS Zone status / motion messages.
   - Valid battery attribute reports.
   - Valid Read Attributes Responses.
   - Valid manufacturer/model or device-specific attribute responses.

   Do NOT call it for:
   - malformed, unsupported, or rejected packets;
   - outgoing commands;
   - watchdog executions;
   - a driver-initiated read merely being sent;
   - a check that produced no valid response.

   Keep device-specific parsing and payload validation in the device driver.
*/

/* -------------------------------------------------------------------------
   7. BATTERY REPORT SEMANTICS (WHEN THE DRIVER SUPPORTS BATTERY REPORTS)
   -------------------------------------------------------------------------
   Zigbee ZCL global command identifiers:
       0x0A = Report Attributes
       0x01 = Read Attributes Response

   Required distinction:
   - Both message types can contain a valid battery voltage value. Both may
     update batteryVoltage / battery percentage and call
     markDeviceCommunication() after successful parsing.
   - Only command 0x0A represents an actual attribute-report occurrence for
     lastBatteryReport. Update that timestamp and emit the corresponding
     battery-report log only for 0x0A.
   - A command 0x01 response to refresh()/configure() must NOT update
     lastBatteryReport and must NOT be logged as a new battery report.
   - Do not use timing heuristics to distinguish reports from read responses.

   Example integration pattern (adapt to the driver's parser representation):

       Integer commandId = getZclCommandId(descMap)
       boolean isBatteryReport = (commandId == 0x0A)

       if (commandId == 0x0A || commandId == 0x01) {
           if (parseBatteryVoltage(descMap.value, isBatteryReport)) {
               markDeviceCommunication()
           }
       }

   The helper below accepts Hubitat's commandInt when available and otherwise
   attempts to parse command as a hexadecimal string. Confirm the actual
   descMap representation with Trace logging for each device/driver before
   relying on this distinction. If neither field is populated as expected,
   do not silently treat an unknown command as a report.
*/

private Integer getZclCommandId(Map descMap) {
    if (descMap?.commandInt != null) {
        try {
            return (descMap.commandInt as Integer)
        } catch (Exception ignored) {
            // Fall through to the hexadecimal command string.
        }
    }

    String command = descMap?.command?.toString()
    if (!command) return null

    try {
        return Integer.parseInt(command, 16)
    } catch (Exception ignored) {
        return null
    }
}

/*
 * Device-specific parseBatteryVoltage() should:
 * 1. Validate and decode the raw value.
 * 2. Update batteryVoltage and battery percentage for either accepted message.
 * 3. Update lastBatteryReport ONLY when isBatteryReport is true.
 * 4. Return true only when the battery payload was successfully accepted.
 *
 * Example of the report-only portion inside that parser:
 *
 *     if (isBatteryReport) {
 *         updateAttribute("lastBatteryReport", getTimestamp(), null, "digital")
 *         // Emit the battery-report occurrence log here, if desired.
 *     }
 *
 * Do not make requested reads look like report occurrences. Do not emit a
 * lastBatteryReport event simply because refresh() or configure() was run.
 */

/* -------------------------------------------------------------------------
   8. BATTERY REPORTING CONFIGURATION — DEVICE-SPECIFIC / BEST EFFORT
   -------------------------------------------------------------------------
   A driver may send configureReporting() requests for battery attributes when
   the device supports them. These are configuration requests, not guarantees:
   sleepy end devices may only receive configuration while awake, and device
   firmware may ignore, constrain, or independently schedule battery reports.

   Do not expose reporting intervals as user preferences unless the device is
   known to honor them and the user can reasonably expect the setting to work.
   Do not imply that a driver can command a sleepy sensor to report battery at
   a chosen time. A requested read can retrieve a current value when the device
   responds, but it is not an unsolicited battery-report occurrence.

   Keep reporting intervals and thresholds device-specific. Do not copy a
   particular device's configureReporting() values into another driver without
   confirming its cluster, attribute, data type, and device behavior.
*/

/* -------------------------------------------------------------------------
   9. INTEGRATION / MAINTENANCE CHECKLIST
   -------------------------------------------------------------------------
   [ ] healthStatus attribute added with unknown / offline / online values.
   [ ] Initialization called from installed() and normal update/configure paths.
   [ ] Initial timestamp is established only when missing.
   [ ] Existing timestamp and random minute offset survive normal updates.
   [ ] Only successfully processed valid incoming messages call
       markDeviceCommunication().
   [ ] No active ping, polling, or scheduled battery read is used for health.
   [ ] Watchdog uses the agreed 24.5-hour threshold and hourly randomized offset.
   [ ] Battery read responses update measurements but not lastBatteryReport.
   [ ] Only confirmed ZCL Report Attributes (0x0A) updates lastBatteryReport.
   [ ] Actual descMap command representation verified with Trace on the target
       device before relying on command classification.
   [ ] Battery reporting configuration is documented as best-effort, not a
       guaranteed reporting schedule or user-controllable feature.
   [ ] Battery-report age is not used to determine device health.
   [ ] Device-specific parsing, attributes, logging, and configuration remain
       in the device driver.

   END OF TEMPLATE
*/
