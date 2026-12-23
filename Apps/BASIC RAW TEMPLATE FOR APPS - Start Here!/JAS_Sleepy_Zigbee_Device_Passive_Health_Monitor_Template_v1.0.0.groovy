/*
 * JAS Sleepy Zigbee Device Passive Health Monitor Template
 * Template fragment: reusable source to copy into battery-powered sleepy-device drivers.
 *
 * Design:
 * - No active polling or ping.
 * - Only validated, genuine device-originated communication calls markDeviceCommunication().
 * - Internal timestamp is epoch milliseconds in state.lastDeviceCommunication.
 * - Exposed healthStatus values: unknown / online / offline.
 * - Offline threshold: 24.5 hours.
 * - Watchdog cadence: hourly, at a persisted randomized minute offset (0-59).
 *
 * IMPORTANT:
 * This is a source template, not a live parent or runtime dependency.
 * Copy the applicable declarations/routines and integration calls into each driver.
 * Keep device-specific parsing and attribute handling in the device driver.
 */

/* -------------------------------------------------------------------------
   1. Metadata integration
   -------------------------------------------------------------------------
   Add to metadata definition:

       attribute "healthStatus", "enum", ["unknown", "offline", "online"]

   -------------------------------------------------------------------------
   2. Lifecycle integration
   -------------------------------------------------------------------------
   Call initializeSleepyDeviceHealth(true) from installed().
   Call initializeSleepyDeviceHealth(false) from updated()/configure()/reset
   paths as appropriate. Normal preference updates must preserve the timestamp
   and randomized offset.
*/

/* -------------------------------------------------------------------------
   3. Configuration constants and initialization
   ------------------------------------------------------------------------- */

private void initializeSleepyDeviceHealth(Boolean isInstall = false) {
    if (device.currentValue("healthStatus") == null) {
        sendEvent(name: "healthStatus", value: "unknown")
    }

    // Establish a first-install baseline. Preserve it on later updates.
    if (state.lastDeviceCommunication == null) {
        state.lastDeviceCommunication = now()
        logDebug "Initial device communication baseline established."
    }

    scheduleSleepyDeviceHealthWatchdog()
}

/* ------------------------------------------------------------------------
    4. Call this only after a validated device-originated message is accepted.
    ------------------------------------------------------------------------ */

private void markDeviceCommunication() {
    state.lastDeviceCommunication = now()

    if (device.currentValue("healthStatus") != "online") {
        sendEvent(name: "healthStatus", value: "online",
                  isStateChange: false, type: "physical")
        logInfo "Device communication restored; healthStatus is online."
    }
}

/* -------------------------------------------------------------------------
   5. Randomized hourly watchdog
   ------------------------------------------------------------------------- */

private void scheduleSleepyDeviceHealthWatchdog() {
    if (state.healthCheckOffsetMinutes == null) {
        state.healthCheckOffsetMinutes = new Random().nextInt(60)
        logDebug "Assigned randomized hourly health-check offset: minute ${state.healthCheckOffsetMinutes}."
    }

    int offsetMinutes = Math.max(0, Math.min(59,
        state.healthCheckOffsetMinutes as Integer))

    unschedule("checkSleepyDeviceHealth")
    schedule("0 ${offsetMinutes} * * * ?", "checkSleepyDeviceHealth")
    logDebug "Passive health watchdog scheduled hourly at minute ${offsetMinutes}."
}

void checkSleepyDeviceHealth() {
    Long lastCommunication = state.lastDeviceCommunication as Long

    if (lastCommunication == null) {
        state.lastDeviceCommunication = now()
        logWarn "No communication baseline was present; starting the 24.5-hour window."
        return
    }

    long elapsedMs = now() - lastCommunication
    long timeoutMs = (24L * 60L * 60L * 1000L) + (30L * 60L * 1000L)

    if (elapsedMs >= timeoutMs) {
        if (device.currentValue("healthStatus") != "offline") {
            sendEvent(name: "healthStatus", value: "offline", type: "digital")
            logWarn "No valid device communication for 24.5 hours; healthStatus is offline."
        }
    } else {
        logTrace "Passive health watchdog: last communication ${(elapsedMs / 3600000.0).round(2)} hours ago."
    }
}

/* -------------------------------------------------------------------------
   6. Device-specific parse() integration
   -------------------------------------------------------------------------
   After a message has been validated and its meaningful payload processed,
   call markDeviceCommunication().

   Do NOT call it for:
   - malformed or unsupported packets;
   - outgoing commands;
   - watchdog executions;
   - mere driver-initiated checks.

   A valid response from a sleepy device to a requested read IS genuine
   device communication and may refresh healthStatus. Keep battery-report
   semantics separate: lastBatteryReport should update only for a ZCL Report
   Attributes command (0x0A), not a Read Attributes Response (0x01).
*/

/* -------------------------------------------------------------------------
   7. Driver integration notes
   -------------------------------------------------------------------------
   - Do not add active polling, ping, or periodic battery reads for health.
   - Keep lastDeviceCommunication and healthCheckOffsetMinutes in state only.
   - Do not expose a duplicate timestamp attribute.
   - Preserve the offset across normal preference updates.
   - A full reset may clear state; initialization will establish a new baseline
     and assign a new offset.
   - The hourly watchdog can transition the device up to roughly one hour
     after the 24.5-hour threshold.
   - Keep health app policy outside this driver template.
*/
