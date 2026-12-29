/**
 * Mode Manager Advanced App
 * Platform: Hubitat Elevation
 *
 * Notes: Advanced Hubitat Mode Manager driven by master presence, reverse-mirrored presence and sleep/awake switches, dynamic time periods, virtual mode indicators, Alexa Mode sync, HSM control, and Dashboard Notification Tile outputs.
 *
 * Category: Convenience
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
 *  Purpose:
 *  Advanced Hubitat Mode Manager driven by master presence, reverse-mirrored presence and sleep/awake switches, 
 *  dynamic time periods, virtual mode indicators, Alexa Mode sync, HSM control, and Dashboard Notification Tile outputs.
 *
 *  Changelog:
 *  v1.1.96 (2026-12-27) - Status Summary Value Colors:
 *                        - Displays the current season value in blue and the Holiday Period placeholder in dark green.
 *                        - No functional or scheduling changes.
 *  v1.1.95 (2026-12-27) - Seasonal & Holiday Status Summary:
 *                        - Reads the selected Season Source device's astronomicalSeason attribute for the top status summary.
 *                        - Adds a placeholder Holiday Period value of Christmas beside the current season.
 *                        - Keeps both summary values informational only; no seasonal or holiday mode-control behavior added.
 *  v1.1.94 (2026-12-27) - Agnostic Seasonal Source Device Selection:
 *                        - Changed the Season Source selector from capability.sensor to capability.actuator so actuator-based
 *                          data-source devices are selectable, including devices that expose custom season attributes.
 *                        - Removed the driver-specific reference from the selector title and kept the source description generic.
 *                        - No seasonal attribute reading, evaluation, or mode-control behavior added.
 *  v1.1.93 (2026-12-27) - Seasonal & Holiday Schedule Configuration Sections:
 *                        - Added Category A Section 4 with a Season Source device selector.
 *                        - Added Category A Section 5 as a reserved Holiday Period Schedule configuration area.
 *                        - Renumbered all subsequent live configuration sections and updated the simulation source reference.
 *                        - No seasonal/holiday evaluation or mode-control behavior added.
 *  v1.1.92 (2026-12-23) - Standardized Event Log Prefix:
 *                        - Uses the fixed "Mode Manager Advanced:" prefix for all event log levels.
 *                        - Prevents app-label version and status suffixes from appearing in operational event logs.
 *                        - Preserves all existing log messages, levels, and logging preferences.
 *  v1.1.91 (2026-12-16) - Startup Timing Diagnostics & Lifecycle Notifications:
 *                        - Sets recommended initial stabilization and post-restoration defaults to 20s and 5s.
 *                        - Logs actual uptime, Zigbee, and CPU readiness readings when startup checks pass.
 *                        - Sends reboot/shutdown/update intent, startup, completion, and failure notices to the configured Notifications Tile.
 *                        - Retains the 300s recovery watchdog recommendation and all snapshot protection rules.
 *  v1.1.90 (2026-12-16) - Protected Ground Truth & Startup Lifecycle Recovery:
 *                        - Uses native hubStartupHandler(); removes duplicate systemStart subscription.
 *                        - Adds an independent persistent protected snapshot and central commit authorization gate.
 *                        - Adds controlled reboot/shutdown/update intent handling, cycle-aware timers, watchdog, reset/retry controls.
 *                        - Reduces post-restoration delay minimum to 5 seconds; retains configurable preferences.
 *  v1.1.89 (2026-12-16) - Snapshot-First Startup Recovery & Downstream Release Contract:
 *                        - Startup publishes RECOVERING/READY/FAILED through the configured Mode Status Tracker device.
 *                        - Startup restores the persisted logical mode and every configured output switch from the last verified snapshot.
 *                        - Keeps the startup event guard active through output restoration, stabilization, automatic recheck, and verified snapshot commit.
 *                        - Adds a post-restoration startup recheck delay; downstream release occurs only after successful verification.
 *                        - Suppresses scheduled period CRON processing during startup recovery and restarts schedules after successful release.
 *                        - Uses saved logical Home/Awake values for startup reconciliation; no switch event during recovery can create an override.
 *  v1.1.87 (2026-12-16) - Verified Ground Truth & Recovery Pipeline:
 *                        - Mode Recheck now rebuilds logical Home/Awake intent from the last committed mode/period baseline,
 *                          then forces a complete output reconciliation instead of trusting possibly stale output switches.
 *                        - Ground Truth is committed only after configured output switches pass delayed state verification.
 *                        - Failed verification retries output synchronization once and never overwrites the last verified snapshot.
 *                        - Startup and the GUI restore action restore logical metadata only; they no longer blindly replay stale switch values.
 *                        - Routine rechecks force output reconciliation, repairing switch drift even when mode/source are unchanged.
 *  v1.1.87 (2026-12-16) - Ground Truth verification introduced.
 *  v1.1.88 (2026-12-16) - Ground Truth Readback Integrity:
 *                        - Snapshot commit now performs a final fresh readback of every output included in the verification target.
 *                        - isHome/isAwake are derived from verified switch readbacks, not calculated assumptions.
 *                        - Snapshot switch fields and period indicators are captured from the same readback used by the commit gate.
 *                        - Missing/invalid configured switch states prevent commit; prior verified snapshot is preserved.
 *                        - Verification success is logged only after the snapshot commit succeeds.
 *  v1.1.86 (2026-12-15) - Daytime HSM Disarm Explanation Logging:
 *                        - Added an Info log when Sleeping is active outside the Solar Night Window, explaining why HSM remains disarmed.
 *  v1.1.85 (2026-12-09) - Post-Disarm HSM Alert Cancellation:
 *                        - After a successful verification that HSM reached 'disarmed' in response to the 'disarm' command,
 *                          schedule a separate cancelAlerts event to stop any alerts still in progress.
 *                        - Added a final safety check so cancellation is skipped if HSM management is disabled or HSM
 *                          is no longer disarmed when the follow-up executes.
 *  v1.1.84 (2026-10-01) - Presence Return Mode Resolution & Output Reconciliation Invariant Fix:
 *                        - Fixed target mode resolution in calculateDecision() so returning home while in Away mode forces active schedule lookup rather than falling back to location.mode ("Away").
 *                        - Expanded processStatePipeline() sync criteria to force syncOutputs() whenever presence or physical switch triggers occur, preventing desynchronization when logical state is unchanged.
 *                        - Ensured Home and Away switch physical states strictly maintain inverse mirror invariants.
 *  v1.1.83 (2026-09-25) - HSM State Machine Hardening, Warning Log Formatting & Variable Scope Cleanup:
 *                        - Resolved duplicate @Field variable scope redeclaring error in compilation stack.
 *                        - Resolved stale transaction state leak in syncHsmState() where old state.pendingHsmTarget persisted across new mode transitions.
 *                        - Added explicit pending target reset when evaluating new/differing HSM targets to eliminate false timeout logs.
 *                        - Refactored warning log text from confusing "desynchronization timeout" to clear, accurate HSM verification phrasing.
 *  v1.1.82 (2026-09-21) - Comprehensive Ground Truth Switch Restoration Fix:
 *                        - Overhauled restorePersistedGroundTruth() to explicitly restore ALL monitored output switches (Home, Away, Awake, Sleeping, Alexa Presence, Alexa Awake, and all 6 Period Switches) directly from state.lastKnownGroundTruth.
 *                        - Confirmed event suppression protection across all handlers while state.isInitializing == true during boot restore sequence.
 *  v1.1.81 (2026-09-21) - Expanded Monitored Switches Ground Truth Snapshot & Section 9 UI:
 *                        - Overhauled commitGroundTruthSnapshot() to capture live states of ALL core, Alexa, and schedule period switches.
 *                        - Expanded restorePersistedGroundTruth() to restore period virtual switches from persisted state.
 *                        - Redesigned Section 9 Ground Truth Snapshot card to display full breakdown of all monitored switch states.
 *  v1.1.80 (2026-09-21) - Section 9 Ground Truth Snapshot & Restore UI:
 *                        - Added Section 9 live status card displaying state.lastKnownGroundTruth snapshot metadata (Mode, Control Source, Period, Home/Awake switches, Timestamp).
 **/

import java.util.concurrent.ConcurrentHashMap
import groovy.transform.Field

// Thread-safe heap registers & sequence locks
@Field static ConcurrentHashMap<String, String> pendingAckTokens = new ConcurrentHashMap<>()
@Field static ConcurrentHashMap<String, Long> lastTriggerTimes = new ConcurrentHashMap<>()
@Field static Object txCounterLock = new Object()
@Field static Long txCounter = 0L

private static String getNextTxId() {
    synchronized(txCounterLock) {
        txCounter++
        return "tx_${new Date().getTime()}_${txCounter}"
    }
}

static String version() { return '1.1.96' }
def timeStamp() { return "2026/12/27" }

definition(
    name: "Mode Manager Advanced",
    namespace: "jshimota",
    author: "James Shimota",
    description: "Advanced Hubitat Mode Manager driven by master presence, reverse-mirrored presence and sleep/awake switches, dynamic time periods, virtual mode indicators, Alexa Mode sync, HSM control, and Dashboard Notification Tile outputs.",
    category: "Convenience",
    iconUrl: "",
    iconX2Url: "",
    iconX3Url: "",
    importUrl: "https://raw.githubusercontent.com/jshimota01/hubitat/main/Apps/mode_manager_advanced/mode_manager_advanced.groovy"
)

preferences {
    page(name: "mainPage")
}

/* =========================================================================================
   CONFIGURATION PAGE LAYOUT
   ========================================================================================= */
def mainPage() {
    dynamicPage(name: "mainPage", title: "", install: true, uninstall: true) {
        
        String currentVersion = version()

        /* App Title Banner & Active Status Card */
        section() {
            paragraph "<div style='background-color:#1A252F; color:#FFFFFF; padding:12px; border-radius:6px; text-align:center; margin-bottom:10px;'>" +
                      "<h2 style='color:#FFFFFF; margin:0; font-size:20px; font-weight:600;'>Mode Manager Advanced</h2>" +
                      "<span style='font-size:12px; opacity:0.8;'>Version ${currentVersion} (${timeStamp()})</span></div>"
            
            String currentMode = location.mode ?: "Unknown"
            String currentSeason = seasonalSource?.currentValue("astronomicalSeason") ?: "Unknown"
            String holidayPeriod = "Christmas"
            String controlSource = state.controlSource ?: "Initialization / Idle"
            paragraph "<div style='background-color:#F8F9FA; border-left:4px solid #27AE60; padding:10px; border-radius:4px; font-size:13px;'>" +
                      "<b>Current Active Mode:</b> <span style='color:#27AE60; font-weight:bold;'>${currentMode}</span> &nbsp;|&nbsp; " +
                      "<b>Current Season:</b> <span style='color:#2980B9; font-weight:bold;'>${currentSeason}</span> &nbsp;|&nbsp; " +
                      "<b>Holiday Period:</b> <span style='color:#145A32; font-weight:bold;'>${holidayPeriod}</span> &nbsp;|&nbsp; " +
                      "<b>Control Source:</b> <i>${controlSource}</i></div>"
        }

        /* CATEGORY A: INPUT ARCHITECTURE */
        section("<div style='background-color:#2C3E50; color:#FFF; padding:6px 10px; font-weight:bold; border-radius:4px; margin-top:10px;'>CATEGORY A: INPUT ARCHITECTURE (Presence, Sleep, Time, Seasonal & Holiday Schedules)</div>") {}

        section("<b>SECTION 1: Presence Architecture & State Switches</b>", hideable: true, hidden: true) {
            paragraph "<div style='color:#555; font-size:12px; margin-bottom:8px;'>" +
                      "<b>Presence Architecture:</b> Master Presence Sensor updates Home Switch (Primary Authoritative Input). Away Switch is maintained as its inverse mirror.</div>"
            
            paragraph "<div style='background-color:#EBF5FB; border-left:4px solid #3498DB; padding:8px; border-radius:4px; font-size:12px; margin-bottom:10px;'>" +
                      "ℹ️ <b>Note on Presence Modes:</b> When presence is <b>Away</b>, Location Mode automatically switches to <b>Away</b>. When presence returns to <b>Home</b>, the app automatically evaluates your active Section 3 Time Period schedule (or Section 2 Sleep state). No manual mode assignment is needed for presence.</div>"

            input name: "masterPresence", type: "capability.presenceSensor", title: "<b>Master Presence Sensor</b> <i>(OwnTracks - Jim)</i>", required: true
            input name: "homeSwitch", type: "capability.switch", title: "<b>Home Switch</b> <i>(Primary Input)</i>", required: true
            input name: "awaySwitch", type: "capability.switch", title: "<b>Away Switch</b> <i>(Inverse Mirror)</i>", required: true
        }
        
        section("<b>SECTION 2: Sleep Architecture & Behavioral Overlay</b>", hideable: true, hidden: true) {
            paragraph "<div style='color:#555; font-size:12px; margin-bottom:8px;'>" +
                      "<b>Sleep Architecture:</b> <b>Awake Switch</b> is the single authoritative input driving sleep evaluations. The <b>Sleeping Switch</b> is maintained automatically as a passive inverse mirror.</div>"
            
            paragraph "<div style='background-color:#EBF5FB; border-left:4px solid #3498DB; padding:8px; border-radius:4px; font-size:12px; margin-bottom:10px;'>" +
                      "ℹ️ <b>Note on Sleep Modes:</b> Sleeping is a behavioral state, not a chronological period schedule. When <b>Sleeping</b> (Awake Switch = OFF), the app overrides the time schedule and enforces the target mode selected below. When <b>Awake</b> (Awake Switch = ON), the sleep overlay releases and your system automatically resumes the Section 3 Time Period schedule.</div>"

            input name: "awakeSwitch", type: "capability.switch", title: "<b>Awake Switch</b> <i>(Primary Authoritative Input: ON = Awake, OFF = Sleeping)</i>", required: true
            input name: "sleepSwitch", type: "capability.switch", title: "<b>Sleeping Switch</b> <i>(Passive Inverse Mirror Output — Dashboard Indicator)</i>", required: false
            
            paragraph "<div style='color:#7F8C8D; font-size:11px; margin-top:-6px; margin-bottom:10px;'>" +
                      "<i><b>Note:</b> You do not need to trigger rules with the Sleeping Switch. The app automatically maintains it as the inverse of your Awake Switch and uses the Awake Switch for all mode decisions.</i></div>"

            input name: "sleepMode", type: "mode", title: "<b>Target Mode when Sleeping</b>", required: true, defaultValue: "Sleeping"
        }

        section("<b>SECTION 3: Time Period & Target Mode Schedule</b>", hideable: true, hidden: true) {
            paragraph "<div style='color:#555; font-size:12px; margin-bottom:8px;'>" +
                      "<b>Schedule Architecture:</b> Dynamic chronological time periods evaluated sequentially throughout the day when Home and Awake.</div>"
            
            Map activePeriod = getActiveTimePeriodInfo()
            String activePeriodKey = activePeriod?.key ?: "Unknown"

            Boolean isSleeping = (awakeSwitch ? (awakeSwitch.currentValue("switch") == "off") : false)
            String overlayText = isSleeping ? " <span style='color:#8E44AD; font-weight:bold;'>(Overridden by Sleeping Overlay)</span>" : ""
            
            paragraph "<div style='background-color:#EAEDED; border-left:4px solid #7F8C8D; padding:8px; border-radius:4px; font-size:12px; margin-bottom:8px;'>" +
                      "⏱️ <b>Current Schedule Block:</b> <span style='color:#2980B9; font-weight:bold;'>${activePeriodKey.toUpperCase()}</span> " +
                      "(Schedule Target: <b>${activePeriod?.mode ?: 'None'}</b>)${overlayText}</div>"

            paragraph "<div style='background-color:#EBF5FB; border-left:4px solid #3498DB; padding:8px; border-radius:4px; font-size:12px; margin-bottom:10px;'>" +
                      "ℹ️ <b>Note on Schedule Wrap-Around:</b> The schedule operates as a continuous 24-hour circular list. Each period remains active until the next boundary start time. The final period of the day (e.g. Late Evening) carries over after midnight until the first scheduled period of the morning begins.</div>"

            paragraph "<div style='color:#555; font-size:12px; margin-bottom:10px;'>" +
                      "ℹ️ <b>Note on Period Switches:</b> These devices serve a dual role. Mode Manager turns a switch <b>ON</b> to indicate the active period. Manually turning a switch <b>ON</b> from a dashboard requests that specific period as an immediate <b>Override</b>.</div>"

            input name: "timeWeeHours", type: "time", title: "Wee Hours Start", required: true, defaultValue: "00:30", width: 6
            input name: "weeHoursMode", type: "mode", title: "Target Mode", required: true, defaultValue: "Late Evening", width: 3
            input name: "vSwitchWeeHours", type: "capability.switch", title: "<b>Period Indicator / Override Switch</b>", required: false, width: 3
            
            input name: "timeEarlyMorning", type: "time", title: "Early Morning Start", required: true, defaultValue: "04:45", width: 6
            input name: "earlyMorningMode", type: "mode", title: "Target Mode", required: true, defaultValue: "Early Morning", width: 3
            input name: "vSwitchEarlyMorning", type: "capability.switch", title: "<b>Period Indicator / Override Switch</b>", required: false, width: 3
            
            input name: "timeMorning", type: "time", title: "Morning Start", required: true, defaultValue: "07:30", width: 6
            input name: "morningMode", type: "mode", title: "Target Mode", required: true, defaultValue: "Morning", width: 3
            input name: "vSwitchMorning", type: "capability.switch", title: "<b>Period Indicator / Override Switch</b>", required: false, width: 3
            
            input name: "timeDay", type: "time", title: "Day Start", required: true, defaultValue: "10:00", width: 6
            input name: "dayMode", type: "mode", title: "Target Mode", required: true, defaultValue: "Day", width: 3
            input name: "vSwitchDay", type: "capability.switch", title: "<b>Period Indicator / Override Switch</b>", required: false, width: 3
            
            input name: "timeEvening", type: "time", title: "Evening Start", required: true, defaultValue: "17:00", width: 6
            input name: "eveningMode", type: "mode", title: "Target Mode", required: true, defaultValue: "Evening", width: 3
            input name: "vSwitchEvening", type: "capability.switch", title: "<b>Period Indicator / Override Switch</b>", required: false, width: 3
            
            input name: "timeLateEvening", type: "time", title: "Late Evening Start", required: true, defaultValue: "21:30", width: 6
            input name: "lateEveningMode", type: "mode", title: "Target Mode", required: true, defaultValue: "Late Evening", width: 3
            input name: "vSwitchLateEvening", type: "capability.switch", title: "<b>Period Indicator / Override Switch</b>", required: false, width: 3
        }

        section("<b>SECTION 4: Seasonal Period Schedule</b>", hideable: true, hidden: true) {
            paragraph "<div style='color:#555; font-size:12px; margin-bottom:8px;'>" +
                      "<b>Seasonal Schedule Source:</b> Select the device that provides the current astronomical/meteorological season information. The selected device is intended to supply the season name, season begin date, season end date, and season icon for future seasonal scheduling.</div>"

            input name: "seasonalSource", type: "capability.actuator", title: "<b>Season Source</b>", required: false, multiple: false

            paragraph "<div style='color:#7F8C8D; font-size:11px; margin-top:4px;'>" +
                      "<i><b>Note:</b> This is currently a source-selection setting only. Seasonal state evaluation and target-mode scheduling have not yet been implemented.</i></div>"
        }

        section("<b>SECTION 5: Holiday Period Schedule</b>", hideable: true, hidden: true) {
            paragraph "<div style='color:#555; font-size:12px; margin-bottom:8px;'>" +
                      "<b>Holiday Schedule:</b> Reserved for future holiday-period definitions and target-mode scheduling.</div>"

            paragraph "<div style='background-color:#F8F9FA; border-left:4px solid #7F8C8D; padding:8px; border-radius:4px; font-size:12px;'>" +
                      "ℹ️ <b>Reserved Configuration Area:</b> Holiday dates, recurring observances, schedule priorities, and target modes will be defined here in a future update. No holiday detection, schedule evaluation, or mode changes are currently performed by this section.</div>"
        }

        /* CATEGORY B: SYSTEM INTEGRATIONS */
        section("<div style='background-color:#2C3E50; color:#FFF; padding:6px 10px; font-weight:bold; border-radius:4px; margin-top:15px;'>CATEGORY B: SYSTEM INTEGRATIONS (HSM & Alexa)</div>") {}

        section("<b>SECTION 6: Hubitat Safety Monitor (HSM) Integration</b>", hideable: true, hidden: true) {
            paragraph "<div style='color:#555; font-size:12px; margin-bottom:8px;'>" +
                      "<b>HSM Safety Automation:</b> Hubitat Safety Monitor is driven by Mode Manager's combined state engine (Presence + Sleep Overlay + Solar Night/Day Window).</div>"

            input name: "manageHSM", type: "bool", title: "<b>Manage Hubitat Safety Monitor automatically?</b>", defaultValue: true, submitOnChange: true

            if (getSettingBool("manageHSM", true)) {
                String currentHsm = location.hsmStatus ?: "disarmed"
                String pendingHsm = state.pendingHsmTarget

                Boolean isHome = (homeSwitch ? (homeSwitch.currentValue("switch") == "on") : true)
                Boolean isSleeping = (awakeSwitch ? (awakeSwitch.currentValue("switch") == "off") : false)
                Boolean isNight = isNightWindow()

                String expectedHsm
                if (!isHome) {
                    expectedHsm = "armedAway"
                } else {
                    expectedHsm = (isSleeping && isNight) ? "armedNight" : "disarmed"
                }

                String hsmBadge
                if (pendingHsm != null) {
                    hsmBadge = "<span style='color:#D35400; font-weight:bold;'>Transitioning to ${pendingHsm}...</span>"
                } else if (currentHsm == expectedHsm) {
                    hsmBadge = "<span style='color:#27AE60; font-weight:bold;'>Synchronized (${currentHsm})</span>"
                } else {
                    hsmBadge = "<span style='color:#C0392B; font-weight:bold;'>Desynchronized (Current: ${currentHsm} | Expected: ${expectedHsm})</span>"
                }

                Date sunsetTime = location.sunset
                Date sunriseTime = location.sunrise
                String nightStartStr = sunsetTime ? new Date(sunsetTime.getTime() + (60 * 60 * 1000L)).format("hh:mm a", location.timeZone ?: TimeZone.getDefault()) : "Sunset +60m"
                String nightEndStr = sunriseTime ? new Date(sunriseTime.getTime() - (30 * 60 * 1000L)).format("hh:mm a", location.timeZone ?: TimeZone.getDefault()) : "Sunrise -30m"
                
                String solarWindowBadge = isNight ? 
                    "<span style='color:#8E44AD; font-weight:bold;'>NIGHT WINDOW ACTIVE</span> (${nightStartStr} to ${nightEndStr})" : 
                    "<span style='color:#D35400; font-weight:bold;'>DAYTIME WINDOW ACTIVE</span> (${nightEndStr} to ${nightStartStr})"

                paragraph "<div style='background-color:#F8F9FA; border-left:4px solid #2980B9; padding:8px; border-radius:4px; font-size:12px; margin-bottom:10px;'>" +
                          "<b>Current HSM Status:</b> ${hsmBadge}<br/>" +
                          "<b>Solar Window:</b> ${solarWindowBadge}<br/><br/>" +
                          "• <b>Arm Away:</b> Enforced when Master Presence is <b>Away</b>.<br/>" +
                          "• <b>Arm Night:</b> Enforced strictly when Home, <b>Sleeping</b> (Awake Switch = OFF), AND within the <b>Solar Night Window</b> (<i>Sunset + 60m [${nightStartStr}] to Sunrise - 30m [${nightEndStr}]</i>).<br/>" +
                          "• <b>Disarm:</b> Enforced when Home and <b>Awake</b> across all time periods, or when sleeping during the <b>Daytime Window</b> (e.g., afternoon naps).</div>"
            }
        }

        section("<b>SECTION 7: Alexa Ecosystem & Voice Marker Integration</b>", hideable: true, hidden: true) {
            paragraph "<div style='color:#555; font-size:12px; margin-bottom:8px;'>" +
                      "<b>Alexa Ecosystem Sync:</b> Virtual switches for bidirectional status synchronization and voice command attribution.</div>"

            paragraph "<span style='color:#2C3E50; font-weight:bold; font-size:13px;'>Presence Integration</span>"
            input name: "alexaPresenceSwitch", type: "capability.switch", title: "Alexa Presence Virtual Switch <i>(ON = Home, OFF = Away)</i>", required: false

            paragraph "<hr style='border:0; border-top:1px solid #E0E0E0; margin:12px 0 8px 0;'/>" +
                      "<span style='color:#2C3E50; font-weight:bold; font-size:13px;'>Sleep & Awake Integration</span>"
            input name: "alexaAwakeSwitch", type: "capability.switch", title: "Alexa Awake Virtual Switch <i>(ON = Awake, OFF = Sleeping)</i>", required: false

            paragraph "<hr style='border:0; border-top:1px solid #E0E0E0; margin:12px 0 8px 0;'/>" +
                      "<span style='color:#2C3E50; font-weight:bold; font-size:13px;'>Voice Marker Attribution Signal</span>"
            paragraph "<div style='color:#555; font-size:12px; margin-bottom:8px;'>" +
                      "<b>Voice Marker Signal:</b> Pulse this switch ON in Alexa Routines to give Mode Manager a 2.5-second window to attribute toggles as <b>Voice</b> triggers.</div>"
            input name: "alexaVoiceMarkerSwitch", type: "capability.switch", title: "<b>Alexa - Voice Marker Source Switch</b>", required: false
        }

        /* CATEGORY C: OUTPUTS & NOTIFICATION ENGINE */
        section("<div style='background-color:#2C3E50; color:#FFF; padding:6px 10px; font-weight:bold; border-radius:4px; margin-top:15px;'>CATEGORY C: OUTPUTS & NOTIFICATION ENGINE (Tiles, Push, Audio)</div>") {}

        section("<b>SECTION 8: Status Tile(s) and Output Devices</b>", hideable: true, hidden: true) {
            paragraph "<div style='color:#555; font-size:12px; margin-bottom:8px;'>" +
                      "<b>Status Tiles Architecture:</b> Select virtual status devices for dynamic dashboard rendering and status output tracking.</div>"

            paragraph "<span style='color:#2C3E50; font-weight:bold; font-size:13px;'>\"Ground-Truth\" Virtual Tile Status Device</span>"
            paragraph "<div style='color:#555; font-size:12px; margin-bottom:8px;'>" +
                      "Select a virtual device powered by the " +
                      "<a href='https://github.com/jshimota01/hubitat/blob/main/Drivers/virtual_mode_status_tracker_tile/virtual_mode_status_tracker_tile_device.groovy' target='_blank' style='color:#2980B9; font-weight:bold; text-decoration:underline;'>" +
                      "Virtual Mode Status & State Tracker Tile Driver</a> to receive real-time status updates.</div>"

            input name: "statusTileDevice", type: "capability.actuator", title: "<b>Virtual \"Ground-Truth\" Status Tile Device</b>", required: false, multiple: false

            paragraph "<hr style='border:0; border-top:1px solid #E0E0E0; margin:12px 0 8px 0;'/>" +
                      "<span style='color:#2C3E50; font-weight:bold; font-size:13px;'>Notification Target Device(s) Selection</span>"

            input name: "notificationDevice", type: "capability.notification", title: "<b>Push Notification Device(s)</b>", required: false, multiple: true
            input name: "notificationFormat", type: "enum", title: "<b>Push Notification Text Format</b>", options: ["plain": "Plain Text", "html": "Formatted HTML"], defaultValue: "plain", required: false
            
            input name: "notificationDeviceMobile", type: "capability.notification", title: "<b>Push (Mobile) Device(s)</b>", required: false, multiple: true
            input name: "notificationFormatMobile", type: "enum", title: "<b>Push (Mobile) Text Format</b>", options: ["plain": "Plain Text", "html": "Formatted HTML"], defaultValue: "plain", required: false

            input name: "speechDevice", type: "capability.speechSynthesis", title: "<b>Audio / Speech Device(s)</b>", required: false, multiple: true
        }

        section("<b>SECTION 9: Global Notification Controls & Master Switches</b>", hideable: true, hidden: true) {
            paragraph "<div style='color:#555; font-size:12px; margin-bottom:8px;'>" +
                      "<b>Global Notification Preferences:</b> Manage master output toggles and global suppression rules across all notification targets.</div>"

            input name: "enableNotifications", type: "bool", title: "<b>Enable All Notification Outputs</b>", defaultValue: true

            paragraph "<div style='padding: 6px 10px; background-color: #F8F9FA; border-left: 3px solid #3498DB; border-radius: 4px; margin-top: 6px; margin-bottom: 8px;'>" +
                      "<span style='color: #2C3E50; font-size: 12px; font-weight: bold;'>Enabled Notification Types (Master Triggers):</span></div>"
            
            input name: "masterEnablePush", type: "bool", title: "<b>Standard Push</b>", defaultValue: true, width: 4
            input name: "masterEnablePushMobile", type: "bool", title: "<b>Mobile Push</b>", defaultValue: true, width: 4
            input name: "masterEnableAudio", type: "bool", title: "<b>Audio / Speech</b>", defaultValue: true, width: 4

            paragraph "<div style='margin-top: 10px;'></div>"
            input name: "suppressAudioWhenSleeping", type: "bool", title: "<b>Mute Audio/Speech devices while Mode is 'Sleeping'?</b>", defaultValue: true
        }

        section("<b>SECTION 10: Event Trigger Dispatch Matrix & Message Templates</b>", hideable: true, hidden: true) {
            paragraph "<div style='color:#555; font-size:12px; margin-bottom:8px;'>" +
                      "<b>Integrated Trigger Matrix & Formatters:</b> Configure dispatch output toggles (Push, Mobile, Audio) and customize message format strings for each active Control Source.</div>"

            paragraph "<div style='width:85%; margin:4px auto 16px auto; background-color:#FFFFFF; border:1px solid #E0E0E0; border-left:5px solid #8E44AD; border-radius:6px; box-shadow:0 4px 8px rgba(0,0,0,0.1); padding:12px 16px; font-size:12px; font-family:sans-serif;'>" +
                      "  <div style='font-weight:bold; font-size:13px; color:#2C3E50; margin-bottom:6px;'>Notification Template Placeholders</div>" +
                      "  <div style='color:#555; margin-bottom:10px;'>Customize push and speech notification strings using dynamic placeholders below:</div>" +
                      "  <table style='width:100%; border-collapse:collapse; font-size:12px;'>" +
                      "    <tr style='background-color:#EAEDED; text-align:left; border-bottom:2px solid #BDC3C7;'>" +
                      "      <th style='padding:6px;'>Placeholder</th>" +
                      "      <th style='padding:6px;'>Description</th>" +
                      "      <th style='padding:6px;'>Example Output</th>" +
                      "    </tr>" +
                      "    <tr style='border-bottom:1px solid #E0E0E0;'>" +
                      "      <td style='padding:5px;'><code>%mode%</code></td>" +
                      "      <td style='padding:5px;'>Current Target Mode</td>" +
                      "      <td style='padding:5px;'><code>Morning</code></td>" +
                      "    </tr>" +
                      "    <tr style='border-bottom:1px solid #E0E0E0; background-color:#FAFAFA;'>" +
                      "      <td style='padding:5px;'><code>%prevMode%</code></td>" +
                      "      <td style='padding:5px;'>Previous Location Mode</td>" +
                      "      <td style='padding:5px;'><code>Sleeping</code></td>" +
                      "    </tr>" +
                      "    <tr style='border-bottom:1px solid #E0E0E0;'>" +
                      "      <td style='padding:5px;'><code>%controlSource%</code></td>" +
                      "      <td style='padding:5px;'>Active Control Source (Authoritative Input)</td>" +
                      "      <td style='padding:5px;'><code>Voice</code></td>" +
                      "    </tr>" +
                      "    <tr style='border-bottom:1px solid #E0E0E0; background-color:#FAFAFA;'>" +
                      "      <td style='padding:5px;'><code>%prevControlSource%</code></td>" +
                      "      <td style='padding:5px;'>Previous Control Source</td>" +
                      "      <td style='padding:5px;'><code>Scheduled</code></td>" +
                      "    </tr>" +
                      "    <tr style='border-bottom:1px solid #E0E0E0;'>" +
                      "      <td style='padding:5px;'><code>%hsmStatus%</code></td>" +
                      "      <td style='padding:5px;'>Hubitat Safety Monitor Status</td>" +
                      "      <td style='padding:5px;'><code>Disarmed</code></td>" +
                      "    </tr>" +
                      "    <tr style='border-bottom:1px solid #E0E0E0; background-color:#FAFAFA;'>" +
                      "      <td style='padding:5px;'><code>%trigger%</code></td>" +
                      "      <td style='padding:5px;'>Evaluation Trigger (Transient Pipeline Cause)</td>" +
                      "      <td style='padding:5px;'><code>Schedule CRON (morning)</code></td>" +
                      "    </tr>" +
                      "    <tr style='border-bottom:1px solid #E0E0E0;'>" +
                      "      <td style='padding:5px;'><code>%time%</code></td>" +
                      "      <td style='padding:5px;'>Formatted Transition Time</td>" +
                      "      <td style='padding:5px;'><code>08:03 AM</code></td>" +
                      "    </tr>" +
                      "  </table>" +
                      "</div>"

            input name: "previewCause", type: "enum", title: "<b>Select Control Source to Preview:</b>", 
                  options: [
                      "Scheduled": "Scheduled Transitions", 
                      "Voice": "Voice / Alexa Triggers", 
                      "Presence": "Presence Changes", 
                      "Override": "Manual Override Changes", 
                      "HSM": "HSM Security Transitions",
                      "Reboot": "Hub Reboot / Startup", 
                      "RecheckNoChange": "Passive State Alignment (Unchanged State)", 
                      "SourceOnly": "Control Source Changed Only", 
                      "ModeOnly": "Mode Changed Only"
                  ], 
                  defaultValue: "Scheduled", submitOnChange: true

            String selCause = settings.previewCause ?: "Scheduled"
            String sampleTime = new Date().format("hh:mm a", location.timeZone ?: TimeZone.getDefault())
            String sampleMode = location.mode ?: "Morning"
            String sampleControlSource = (selCause == "RecheckNoChange") ? "Scheduled" : selCause
            String sampleHsm = location.hsmStatus ?: "disarmed"
            
            String selectedTemplate = null
            switch(selCause) {
                case "Scheduled":   selectedTemplate = settings.templateScheduled ?: "Mode scheduled transition: %mode% (from %prevMode% at %time%)"; break
                case "Voice":       selectedTemplate = settings.templateVoice ?: "Voice command changed mode to %mode% (Control Source: %controlSource% at %time%)"; break
                case "Presence":    selectedTemplate = settings.templatePresence ?: "Presence update changed mode to %mode% (was %prevMode% at %time%)"; break
                case "Override":    selectedTemplate = settings.templateOverride ?: "Manual Override activated: Mode set to %mode% (Control Source: %controlSource% at %time%)"; break
                case "HSM":         selectedTemplate = settings.templateHsm ?: "HSM security status updated to %hsmStatus% (Mode: %mode% at %time%)"; break
                case "Reboot":      selectedTemplate = settings.templateReboot ?: "System restarted following hub boot. Mode synchronized to %mode% (Control Source: %controlSource% at %time%)"; break
                case "RecheckNoChange": selectedTemplate = settings.templateRecheckNoChange ?: "State recheck completed: Still in %mode% (%controlSource%) at %time%"; break
                case "SourceOnly":  selectedTemplate = settings.templateSourceOnly ?: "Control Source updated to %controlSource% (Mode remains %mode% at %time%)"; break
                case "ModeOnly":    selectedTemplate = settings.templateModeOnly ?: "Mode changed to %mode% (Control Source remains %controlSource% at %time%)"; break
                default:            selectedTemplate = "Location Mode changed to %mode% (Control Source: %controlSource% at %time%)"; break
            }

            String previewStr = selectedTemplate
                .replace("%mode%", sampleMode)
                .replace("%controlSource%", sampleControlSource)
                .replace("%hsmStatus%", sampleHsm)
                .replace("%trigger%", "Schedule CRON (morning)")
                .replace("%prevMode%", "Sleeping")
                .replace("%prevControlSource%", "Override")
                .replace("%time%", sampleTime)

            paragraph "<div style='background-color:#F4F6F7; border-left:4px solid #16A085; padding:8px 12px; border-radius:4px; font-size:12px; margin-top:-6px; margin-bottom:14px;'>" +
                      "🔍 <b>Live Template Preview (${selCause}):</b> <i>\"${previewStr}\"</i></div>"

            paragraph "<div style='background-color:#2C3E50; color:#FFF; padding:6px 10px; font-weight:bold; font-size:12px; border-radius:4px;'>ACTIVE CONTROL SOURCE</div>", width: 6
            paragraph "<div style='background-color:#2C3E50; color:#FFF; padding:6px 0; font-weight:bold; font-size:12px; text-align:center; border-radius:4px;'>PUSH</div>", width: 2
            paragraph "<div style='background-color:#2C3E50; color:#FFF; padding:6px 0; font-weight:bold; font-size:12px; text-align:center; border-radius:4px;'>PUSH MOBILE</div>", width: 2
            paragraph "<div style='background-color:#2C3E50; color:#FFF; padding:6px 0; font-weight:bold; font-size:12px; text-align:center; border-radius:4px;'>AUDIO / SPEECH</div>", width: 2

            paragraph "<div style='background-color:#F4F6F7; border-left:4px solid #2980B9; padding:6px 10px; border-radius:4px; font-weight:bold; font-size:13px; color:#2C3E50;'>Scheduled Transitions</div>" +
                      "<div style='color:#7F8C8D; font-size:11px; margin-left:10px; margin-top:2px;'>ℹ️ <b>Control Source (%controlSource%):</b> <code>Scheduled (Chronological time period boundaries)</code></div>", width: 6
            input name: "pushScheduled", type: "bool", title: "", defaultValue: false, width: 2
            input name: "pushMobileScheduled", type: "bool", title: "", defaultValue: false, width: 2
            input name: "audioScheduled", type: "bool", title: "", defaultValue: false, width: 2
            input name: "templateScheduled", type: "text", title: "<b>Message Text Template*</b>", defaultValue: "Mode scheduled transition: %mode% (from %prevMode% at %time%)", required: true, width: 12
            paragraph "<hr style='border:0; border-top:1px solid #E0E0E0; margin:4px 0 12px 0;'/>"

            paragraph "<div style='background-color:#F4F6F7; border-left:4px solid #E67E22; padding:6px 10px; border-radius:4px; font-weight:bold; font-size:13px; color:#2C3E50;'>Voice / Alexa Triggers</div>" +
                      "<div style='color:#7F8C8D; font-size:11px; margin-left:10px; margin-top:2px;'>ℹ️ <b>Control Source (%controlSource%):</b> <code>Voice (Alexa Voice Routine verified via Voice Marker)</code></div>", width: 6
            input name: "pushVoice", type: "bool", title: "", defaultValue: false, width: 2
            input name: "pushMobileVoice", type: "bool", title: "", defaultValue: false, width: 2
            input name: "audioVoice", type: "bool", title: "", defaultValue: false, width: 2
            input name: "templateVoice", type: "text", title: "<b>Message Text Template*</b>", defaultValue: "Voice command changed mode to %mode% (Control Source: %controlSource% at %time%)", required: true, width: 12
            paragraph "<hr style='border:0; border-top:1px solid #E0E0E0; margin:4px 0 12px 0;'/>"

            paragraph "<div style='background-color:#F4F6F7; border-left:4px solid #27AE60; padding:6px 10px; border-radius:4px; font-weight:bold; font-size:13px; color:#2C3E50;'>Presence Changes</div>" +
                      "<div style='color:#7F8C8D; font-size:11px; margin-left:10px; margin-top:2px;'>ℹ️ <b>Control Source (%controlSource%):</b> <code>Presence (Master Presence Sensor or Home/Away toggles)</code></div>", width: 6
            input name: "pushPresence", type: "bool", title: "", defaultValue: false, width: 2
            input name: "pushMobilePresence", type: "bool", title: "", defaultValue: false, width: 2
            input name: "audioPresence", type: "bool", title: "", defaultValue: false, width: 2
            input name: "templatePresence", type: "text", title: "<b>Message Text Template*</b>", defaultValue: "Presence update changed mode to %mode% (was %prevMode% at %time%)", required: true, width: 12
            paragraph "<hr style='border:0; border-top:1px solid #E0E0E0; margin:4px 0 12px 0;'/>"

            paragraph "<div style='background-color:#F4F6F7; border-left:4px solid #C0392B; padding:6px 10px; border-radius:4px; font-weight:bold; font-size:13px; color:#2C3E50;'>Manual Override Changes</div>" +
                      "<div style='color:#7F8C8D; font-size:11px; margin-left:10px; margin-top:2px;'>ℹ️ <b>Control Source (%controlSource%):</b> <code>Override (Dashboard switch toggle or Awake switch override)</code></div>", width: 6
            input name: "pushOverride", type: "bool", title: "", defaultValue: false, width: 2
            input name: "pushMobileOverride", type: "bool", title: "", defaultValue: false, width: 2
            input name: "audioOverride", type: "bool", title: "", defaultValue: false, width: 2
            input name: "templateOverride", type: "text", title: "<b>Message Text Template*</b>", defaultValue: "Manual Override activated: Mode set to %mode% (Control Source: %controlSource% at %time%)", required: true, width: 12
            paragraph "<hr style='border:0; border-top:1px solid #E0E0E0; margin:4px 0 12px 0;'/>"

            paragraph "<div style='background-color:#F4F6F7; border-left:4px solid #E74C3C; padding:6px 10px; border-radius:4px; font-weight:bold; font-size:13px; color:#2C3E50;'>Hubitat Safety Monitor (HSM) Changes</div>" +
                      "<div style='color:#7F8C8D; font-size:11px; margin-left:10px; margin-top:2px;'>ℹ️ <b>Control Source (%controlSource%):</b> <code>HSM Security Arming State Transitions</code></div>", width: 6
            input name: "pushHsm", type: "bool", title: "", defaultValue: false, width: 2
            input name: "pushMobileHsm", type: "bool", title: "", defaultValue: false, width: 2
            input name: "audioHsm", type: "bool", title: "", defaultValue: false, width: 2
            input name: "templateHsm", type: "text", title: "<b>Message Text Template*</b>", defaultValue: "HSM security status updated to %hsmStatus% (Mode: %mode% at %time%)", required: true, width: 12
            paragraph "<hr style='border:0; border-top:1px solid #E0E0E0; margin:4px 0 12px 0;'/>"

            paragraph "<div style='background-color:#F4F6F7; border-left:4px solid #8E44AD; padding:6px 10px; border-radius:4px; font-weight:bold; font-size:13px; color:#2C3E50;'>Hub Reboot / Startup Synchronization</div>" +
                      "<div style='color:#7F8C8D; font-size:11px; margin-left:10px; margin-top:2px;'>ℹ️ <b>Control Source (%controlSource%):</b> <code>Reboot (Hub startup/reboot system alignment check)</code></div>", width: 6
            input name: "pushReboot", type: "bool", title: "", defaultValue: false, width: 2
            input name: "pushMobileReboot", type: "bool", title: "", defaultValue: false, width: 2
            input name: "audioReboot", type: "bool", title: "", defaultValue: false, width: 2
            input name: "templateReboot", type: "text", title: "<b>Message Text Template*</b>", defaultValue: "System restarted following hub boot. Mode synchronized to %mode% (Control Source: %controlSource% at %time%)", required: true, width: 12
            paragraph "<hr style='border:0; border-top:1px solid #E0E0E0; margin:4px 0 12px 0;'/>"

            paragraph "<div style='background-color:#F4F6F7; border-left:4px solid #7F8C8D; padding:6px 10px; border-radius:4px; font-weight:bold; font-size:13px; color:#2C3E50;'>Passive State Alignment (Unchanged State)</div>" +
                      "<div style='color:#7F8C8D; font-size:11px; margin-left:10px; margin-top:2px;'>ℹ️ <b>Control Source (%controlSource%):</b> <code>RecheckNoChange (Periodic state evaluation where state/controlSource are unchanged)</code></div>", width: 6
            input name: "pushRecheckNoChange", type: "bool", title: "", defaultValue: false, width: 2
            input name: "pushMobileRecheckNoChange", type: "bool", title: "", defaultValue: false, width: 2
            input name: "audioRecheckNoChange", type: "bool", title: "", defaultValue: false, width: 2
            input name: "templateRecheckNoChange", type: "text", title: "<b>Message Text Template*</b>", defaultValue: "State recheck completed: Still in %mode% (%controlSource%) at %time%", required: true, width: 12
            paragraph "<hr style='border:0; border-top:1px solid #E0E0E0; margin:4px 0 12px 0;'/>"

            paragraph "<div style='background-color:#F4F6F7; border-left:4px solid #D35400; padding:6px 10px; border-radius:4px; font-weight:bold; font-size:13px; color:#2C3E50;'>Control Source Changed Only (Mode Unchanged)</div>" +
                      "<div style='color:#7F8C8D; font-size:11px; margin-left:10px; margin-top:2px;'>ℹ️ <b>Control Source (%controlSource%):</b> Dynamic authority updated while Mode remains identical</div>", width: 6
            input name: "pushSourceOnly", type: "bool", title: "", defaultValue: false, width: 2
            input name: "pushMobileSourceOnly", type: "bool", title: "", defaultValue: false, width: 2
            input name: "audioSourceOnly", type: "bool", title: "", defaultValue: false, width: 2
            input name: "templateSourceOnly", type: "text", title: "<b>Message Text Template</b>", defaultValue: "Control Source updated to %controlSource% (Mode remains %mode% at %time%)", required: false, width: 12
            paragraph "<hr style='border:0; border-top:1px solid #E0E0E0; margin:4px 0 12px 0;'/>"

            paragraph "<div style='background-color:#F4F6F7; border-left:4px solid #16A085; padding:6px 10px; border-radius:4px; font-weight:bold; font-size:13px; color:#2C3E50;'>Mode Changed Only (Control Source Unchanged)</div>" +
                      "<div style='color:#7F8C8D; font-size:11px; margin-left:10px; margin-top:2px;'>ℹ️ <b>Control Source (%controlSource%):</b> Location Mode changed under an ongoing authority</div>", width: 6
            input name: "pushModeOnly", type: "bool", title: "", defaultValue: false, width: 2
            input name: "pushMobileModeOnly", type: "bool", title: "", defaultValue: false, width: 2
            input name: "audioModeOnly", type: "bool", title: "", defaultValue: false, width: 2
            input name: "templateModeOnly", type: "text", title: "<b>Message Text Template</b>", defaultValue: "Mode changed to %mode% (Control Source remains %controlSource% at %time%)", required: false, width: 12
        }

        /* CATEGORY D: DIAGNOSTICS & CONTROL ENGINE */
        section("<div style='background-color:#2C3E50; color:#FFF; padding:6px 10px; font-weight:bold; border-radius:4px; margin-top:15px;'>CATEGORY D: DIAGNOSTICS & CONTROL ENGINE</div>") {}

        section("<b>SECTION 11: System Diagnostics, Overrides & Persisted Ground Truth</b>", hideable: true, hidden: true) {
            
            /* Monitored Switches Ground Truth Live Snapshot Display Card */
            Map gt = state.lastKnownGroundTruth ?: [:]
            if (!gt.isEmpty()) {
                String gtHomeStr  = (gt.homeSwitch == "on")  ? "<span style='color:#27AE60; font-weight:bold;'>ON</span>"  : "<span style='color:#C0392B; font-weight:bold;'>OFF</span>"
                String gtAwayStr  = (gt.awaySwitch == "on")  ? "<span style='color:#27AE60; font-weight:bold;'>ON</span>"  : "<span style='color:#C0392B; font-weight:bold;'>OFF</span>"
                String gtAwakeStr = (gt.awakeSwitch == "on") ? "<span style='color:#27AE60; font-weight:bold;'>ON</span>"  : "<span style='color:#8E44AD; font-weight:bold;'>OFF</span>"
                String gtSleepStr = (gt.sleepSwitch == "on") ? "<span style='color:#8E44AD; font-weight:bold;'>ON</span>"  : "<span style='color:#27AE60; font-weight:bold;'>OFF</span>"
                
                String gtAlexaPresStr  = gt.alexaPresenceSwitch  ? ((gt.alexaPresenceSwitch == "on")  ? "<span style='color:#27AE60;'>ON</span>" : "<span style='color:#C0392B;'>OFF</span>") : "N/A"
                String gtAlexaAwakeStr = gt.alexaAwakeSwitch     ? ((gt.alexaAwakeSwitch == "on")     ? "<span style='color:#27AE60;'>ON</span>" : "<span style='color:#8E44AD;'>OFF</span>") : "N/A"
                
                Map periodStates = gt.periodSwitches ?: [:]
                String weeStr   = periodStates.weeHours     ? ((periodStates.weeHours == "on")     ? "<b style='color:#2980B9;'>ON</b>" : "off") : "N/A"
                String earlyStr = periodStates.earlyMorning ? ((periodStates.earlyMorning == "on") ? "<b style='color:#2980B9;'>ON</b>" : "off") : "N/A"
                String mornStr  = periodStates.morning      ? ((periodStates.morning == "on")      ? "<b style='color:#2980B9;'>ON</b>" : "off") : "N/A"
                String dayStr   = periodStates.day          ? ((periodStates.day == "on")          ? "<b style='color:#2980B9;'>ON</b>" : "off") : "N/A"
                String eveStr   = periodStates.evening      ? ((periodStates.evening == "on")      ? "<b style='color:#2980B9;'>ON</b>" : "off") : "N/A"
                String lateStr  = periodStates.lateEvening  ? ((periodStates.lateEvening == "on")  ? "<b style='color:#2980B9;'>ON</b>" : "off") : "N/A"

                paragraph "<div style='background-color:#F8F9FA; border-left:4px solid #8E44AD; padding:10px; border-radius:4px; font-size:12px; margin-bottom:10px;'>" +
                          "<b style='font-size:13px; color:#2C3E50;'>Saved Ground-Truth Snapshot State</b> <i>(Last Committed: ${gt.timestamp ?: 'N/A'})</i><br/><br/>" +
                          "• <b>System Baseline:</b> Target Mode = <span style='color:#2980B9; font-weight:bold;'>${gt.mode ?: 'Unknown'}</span> &nbsp;|&nbsp; " +
                          "Control Source = <i>${gt.controlSource ?: 'Unknown'}</i> &nbsp;|&nbsp; " +
                          "Schedule Block = <code>${gt.periodKey ?: 'none'}</code><br/><br/>" +
                          "• <b>Core Control Switches:</b> Home = ${gtHomeStr} | Away = ${gtAwayStr} | Awake = ${gtAwakeStr} | Sleeping = ${gtSleepStr}<br/>" +
                          "• <b>Alexa Sync Switches:</b> Presence Switch = ${gtAlexaPresStr} | Awake Switch = ${gtAlexaAwakeStr}<br/>" +
                          "• <b>Schedule Period Switches:</b> WeeHours = ${weeStr} | EarlyMorning = ${earlyStr} | Morning = ${mornStr} | Day = ${dayStr} | Evening = ${eveStr} | LateEvening = ${lateStr}</div>"
            } else {
                paragraph "<div style='background-color:#FEF9E7; border-left:4px solid #F39C12; padding:8px; border-radius:4px; font-size:12px; margin-bottom:10px;'>" +
                          "ℹ️ <b>Persisted Ground Truth:</b> No saved state snapshot found. Snapshot will automatically record upon the first authoritative state transition.</div>"
            }

            input name: "btnRestoreGroundTruth", type: "button", title: "Restore Logical Ground Truth & Reconcile Outputs"
            paragraph "<hr style='border:0; border-top:1px solid #E0E0E0; margin:12px 0;'/>"

            input name: "holdOverride", type: "bool", title: "<b>Lock Override against lower-priority events?</b>", defaultValue: false
            input name: "suspendScheduler", type: "bool", title: "<b>Suspend CRON time period schedule during Override?</b>", defaultValue: false

            paragraph "<div style='background-color:#FEF9E7; border-left:4px solid #F39C12; padding:8px; border-radius:4px; font-size:12px; margin-top:6px; margin-bottom:10px;'>" +
                      "⚠️ <b>Note on Override Interactions:</b> If <b>Suspend Scheduler</b> is ON while <b>Lock Override</b> is OFF, time boundary CRON events are suspended and will not occur to release an active Override. Another state event, manual switch toggle, or resynchronization button press is required to release the override state.</div>"

            input name: "updateTriggerSwitch", type: "capability.switch", title: "Switch(s) to Trigger Evaluation / Update", required: false, multiple: true
            input name: "updateTriggerButton", type: "capability.pushableButton", title: "Button(s) to Trigger Evaluation / Update", required: false, multiple: true

            input name: "testHome", type: "bool", title: "<b>Force Home Status?</b>", defaultValue: true
            input name: "testAwake", type: "bool", title: "<b>Force Awake Status?</b>", defaultValue: true
            input name: "testPeriodKey", type: "enum", title: "<b>Select Period for Simulation</b>", required: false, options: ["weeHours": "Wee Hours", "earlyMorning": "Early Morning", "morning": "Morning", "day": "Day", "evening": "Evening", "lateEvening": "Late Evening"]
            input name: "testControlSource", type: "enum", title: "<b>Control Source for Simulation</b>", defaultValue: "Override", required: false, options: ["Override": "Override", "Scheduled": "Scheduled", "Presence": "Presence", "Voice": "Voice"]

            input name: "btnForceTestEvaluation", type: "button", title: "Force Evaluation & Sync Switches"
        }

        section("<b>SECTION 12: System Startup & Boot Guard</b>", hideable: true, hidden: true) {
            input name: "bootSyncDelay", type: "number", title: "<b>Initial Hub Stabilization Delay (Seconds)</b>", description: "Initial wait before evaluating Hub Information readiness; readiness checks can extend this wait.", defaultValue: 20, required: true, range: "5..300"
            input name: "startupRecheckDelaySeconds", type: "number", title: "<b>Delay After Snapshot Restoration Before Startup Recheck (Seconds)</b>", description: "Short settling delay after successful hub readiness checks and snapshot restoration.", defaultValue: 5, required: true, range: "5..600"
            input name: "startupRecoveryTimeoutSeconds", type: "number", title: "<b>Maximum Startup Recovery Duration (Seconds)</b>", description: "Timeout publishes Failed but leaves snapshot protection and event suppression active.", defaultValue: 300, required: true, range: "60..1800"
            input name: "btnResetStartupRecoveryStatus", type: "button", title: "Reset Startup Recovery Status"
            input name: "btnRetryStartupRecovery", type: "button", title: "Retry Startup Recovery from Protected Snapshot"
            input name: "hubInfoDevice", type: "capability.actuator", title: "<b>Select Hub Information Driver v3 Device</b>", required: false, submitOnChange: true

            if (hubInfoDevice) {
                input name: "enableWatchUptime", type: "bool", title: "<b>Watch Minimum Uptime?</b>", defaultValue: true, submitOnChange: true
                if (getSettingBool("enableWatchUptime", true)) {
                    input name: "minUptimeMinutes", type: "enum", title: "Minimum Required Uptime", defaultValue: "1", required: true, options: ["1": "1 Min", "2": "2 Mins", "3": "3 Mins", "4": "4 Mins", "5": "5 Mins"]
                }
                input name: "enableWatchZigbee", type: "bool", title: "<b>Watch Zigbee Radio Status?</b>", defaultValue: true
                input name: "enableWatchZwave", type: "bool", title: "<b>Watch Z-Wave Radio Status?</b>", defaultValue: true
                input name: "enableWatchCpu", type: "bool", title: "<b>Watch CPU Load Average?</b>", defaultValue: true, submitOnChange: true
                if (getSettingBool("enableWatchCpu", true)) {
                    input name: "maxCpuThreshold", type: "enum", title: "Maximum Acceptable CPU Load", defaultValue: "2.0", required: true, options: ["1.0": "1.0", "1.5": "1.5", "2.0": "2.0", "3.0": "3.0"]
                }
            }
        }

        /* Collapsible App Preferences & Logging Options */
        section("<b>App Preferences & Logging Options</b>", hideable: true, hidden: true) {
            input name: "showVersionInLabel", type: "bool", title: "Show Version in App Label?", defaultValue: true
            input name: "showModeInLabel", type: "bool", title: "Show Active Mode in App Label?", defaultValue: true
            input name: "showControlSourceInLabel", type: "bool", title: "Show Control Source in App Label?", defaultValue: true

            paragraph "<hr style='border:0; border-top:1px solid #E0E0E0; margin:8px 0;'/>"

            input name: "logInfoEnable", type: "bool", title: "Logging - Enable Info Logging", defaultValue: true, required: true
            input name: "logErrorEnable", type: "bool", title: "Logging - Enable Error Logging", defaultValue: true, required: true
            input name: "logWarnEnable", type: "bool", title: "Logging - Enable Warning Logging", defaultValue: true, required: true
            input name: "logDebugEnable", type: "bool", title: "Logging - Enable Debug Logging", defaultValue: false, required: true
            input name: "logTraceEnable", type: "bool", title: "Logging - Enable Detailed Trace Logging", defaultValue: false, required: true
        }
        
        section() {
            input name: "btnTrigger", type: "button", title: "<b>Mode Recheck — Restore Logical State & Verify All Switches</b>"
        }
    }
}

// Single-Shot Version Demarcation Trace Logging Helper
private void checkAndLogVersionDemarcation() {
    String currentVer = version()
    if (state.lastLoggedVersion != currentVer) {
        logTrace "=================== APP VERSION UPDATE: v${currentVer} (${timeStamp()}) ==================="
        state.lastLoggedVersion = currentVer
    }
}

/* =========================================================================================
   APPLICATION LIFECYCLE & BOOT GUARD RECOVERY PIPELINE
   ========================================================================================= */

def installed() {
    checkAndLogVersionDemarcation()
    logTrace "=== Mode Manager Adv [installed] Begins ==="
    logInfo "Installing app v${version()} (${timeStamp()})..."
    seedLoggingState()
    state.installedVersion = version()
    state.lastManageHSM = getSettingBool("manageHSM", true)
    state.lastSettingsSnapshot = captureSettingsSnapshot()
    state.lastSettingsJson = state.currentSettingsJson
    
    purgePendingAckTokens()
    resetHsmStateVariables()
    lastTriggerTimes.clear()
    
    initialize(true)
    recheckState("App Installed")
    logTrace "=== Mode Manager Adv [installed] Ends ==="
}

def uninstalled() {
    logTrace "=== Mode Manager Adv [uninstalled] Begins ==="
    logInfo "Uninstalling Mode Manager Advanced app..."
    unsubscribe()
    stopPeriodSchedules()
    unschedule()
    purgePendingAckTokens()
    resetHsmStateVariables()
    lastTriggerTimes.clear()
    logTrace "=== Mode Manager Adv [uninstalled] Ends ==="
}

def updated() {
    checkAndLogVersionDemarcation()
    logTrace "=== Mode Manager Adv [updated] Begins ==="
    logInfo "Updating app configuration..."
    
    // Explicitly purge all subscriptions unconditionally to prevent orphaned listeners
    unsubscribe()
    
    String currentVersion = version()
    String previousVersion = state.installedVersion ?: "Unknown"
    
    if (previousVersion != currentVersion) {
        logWarn "🚀 APP VERSION CHANGED: Upgraded from v${previousVersion} -> v${currentVersion}"
        state.installedVersion = currentVersion
    }

    checkLoggingChanges()
    checkHsmSettingChanges()
    
    String currentSnapshot = captureSettingsSnapshot()
    String previousSnapshot = state.lastSettingsSnapshot
    Boolean settingsChanged = (previousSnapshot == null || previousSnapshot != currentSnapshot)
    Boolean codeVersionChanged = (state.lastInitializedVersion != version())

    logTrace "Settings Snapshot Comparison -> Prev Hash: [${previousSnapshot}] | Current Hash: [${currentSnapshot}] | Changed: ${settingsChanged}"
    
    if (settingsChanged && previousSnapshot != null) {
        logDebug "SNAPSHOT DIFF DETECTED!"
        logDebug "Previous Snapshot Data: ${state.lastSettingsJson ?: 'None (First run or upgraded from prior version)'}"
        logDebug "Current Snapshot Data:  ${state.currentSettingsJson}"
    }

    if (settingsChanged || codeVersionChanged) {
        logInfo "Settings modification or code version upgrade detected. Re-establishing subscriptions and schedules..."
        state.lastSettingsSnapshot = currentSnapshot
        state.lastSettingsJson = state.currentSettingsJson
        
        unschedule("disableDebugLogging")
        
        initialize(false)
        updatePresentation([targetMode: location.mode, controlSource: state.controlSource ?: "Scheduled"])
        recheckState("App Preferences Modified", false, true)
    } else {
        logInfo "App closed via Done without setting changes. Re-subscribing active configuration..."
        initialize(false)
        updatePresentation([targetMode: location.mode, controlSource: state.controlSource ?: "Scheduled"])
    }
    logTrace "=== Mode Manager Adv [updated] Ends ==="
}

private String captureSettingsSnapshot() {
    Map snapshot = [:]
    
    List<String> sortedKeys = settings.keySet()
        .collect { it.toString() }
        .findAll { k -> !(k == "label" || k.startsWith("btn") || k.endsWith("Button")) }
        .sort()

    sortedKeys.each { k ->
        def val = settings[k]
        if (val instanceof List) {
            snapshot[k] = val.collect { it.toString() }.sort()
        } else {
            snapshot[k] = val?.toString()
        }
    }
    
    String jsonString = groovy.json.JsonOutput.toJson(snapshot)
    state.currentSettingsJson = jsonString
    
    return java.security.MessageDigest.getInstance("MD5").digest(jsonString.bytes).encodeHex().toString()
}

private void seedLoggingState() {
    state.lastLogInfoEnable  = getSettingBool("logInfoEnable", true)
    state.lastLogDebugEnable = getSettingBool("logDebugEnable", false)
    state.lastLogTraceEnable = getSettingBool("logTraceEnable", false)
}

private void resetHsmStateVariables() {
    state.lastHsmState = null
    state.pendingHsmTarget = null
    state.pendingHsmDispatchedTime = null
    state.pendingHsmDispatchedMs = null
    state.pendingHsmExpires = 0L
}

private void checkHsmSettingChanges() {
    Boolean currentManageHSM = getSettingBool("manageHSM", true)
    Boolean lastManageHSM    = (state.lastManageHSM != null) ? state.lastManageHSM : currentManageHSM

    if (currentManageHSM != lastManageHSM) {
        logWarn "HSM Integration changed: ${lastManageHSM ? 'ENABLED' : 'DISABLED'} -> ${currentManageHSM ? 'ENABLED' : 'DISABLED'}"
        if (!currentManageHSM) {
            resetHsmStateVariables()
        }
    }
    state.lastManageHSM = currentManageHSM
}

private void checkLoggingChanges() {
    Boolean currentInfo  = getSettingBool("logInfoEnable", true)
    Boolean currentDebug = getSettingBool("logDebugEnable", false)
    Boolean currentTrace = getSettingBool("logTraceEnable", false)

    if (state.lastLogInfoEnable == null)  state.lastLogInfoEnable  = currentInfo
    if (state.lastLogDebugEnable == null) state.lastLogDebugEnable = currentDebug
    if (state.lastLogTraceEnable == null) state.lastLogTraceEnable = currentTrace

    if (currentInfo != state.lastLogInfoEnable)   logWarn "Info Logging changed: ${state.lastLogInfoEnable ? 'ENABLED' : 'DISABLED'} -> ${currentInfo ? 'ENABLED' : 'DISABLED'}"
    if (currentDebug != state.lastLogDebugEnable) logWarn "Debug Logging changed: ${state.lastLogDebugEnable ? 'ENABLED' : 'DISABLED'} -> ${currentDebug ? 'ENABLED' : 'DISABLED'}"
    if (currentTrace != state.lastLogTraceEnable) logWarn "Trace Logging changed: ${state.lastLogTraceEnable ? 'ENABLED' : 'DISABLED'} -> ${currentTrace ? 'ENABLED' : 'DISABLED'}"

    state.lastLogInfoEnable  = currentInfo
    state.lastLogDebugEnable = currentDebug
    state.lastLogTraceEnable = currentTrace
}

private Boolean isTriggerDebounced(String sourceKey, long windowMs = 2000L) {
    long currentMs = new Date().getTime()
    
    lastTriggerTimes.entrySet().removeIf { entry -> (currentMs - entry.value) > 10000L }

    Long lastTime = lastTriggerTimes.get(sourceKey)
    if (lastTime != null && (currentMs - lastTime < windowMs)) {
        logTrace "Trigger source '${sourceKey}' debounced (${currentMs - lastTime}ms < ${windowMs}ms window)."
        return true
    }
    
    lastTriggerTimes.put(sourceKey, currentMs)
    return false
}

private BigDecimal parseBigDecimalSafely(def val, BigDecimal defaultVal = 0G) {
    if (val == null) return defaultVal
    try {
        String s = val.toString().replaceAll("[^0-9.]", "")
        return s ? new BigDecimal(s) : defaultVal
    } catch (Exception e) {
        return defaultVal
    }
}

private int parseIntSafely(def val, int defaultVal = 0) {
    if (val == null) return defaultVal
    try {
        String s = val.toString().replaceAll("[^0-9]", "")
        return s ? s.toInteger() : defaultVal
    } catch (Exception e) {
        return defaultVal
    }
}

private long parseLongSafely(def val, long defaultVal = 0L) {
    if (val == null) return defaultVal
    try {
        String s = val.toString().replaceAll("[^0-9]", "")
        return s ? s.toLong() : defaultVal
    } catch (Exception e) {
        return defaultVal
    }
}

private Boolean isNightWindow() {
    try {
        Date nowTime = new Date()
        Date sunsetTime = location.sunset
        Date sunriseTime = location.sunrise

        if (!sunsetTime || !sunriseTime) {
            logTrace "isNightWindow: Location sunrise/sunset uninitialized. Falling back to true."
            return true
        }

        long nightStartMs = sunsetTime.getTime() + (60 * 60 * 1000L) // Sunset + 60 mins
        long nightEndMs = sunriseTime.getTime() - (30 * 60 * 1000L)   // Sunrise - 30 mins
        long nowMs = nowTime.getTime()

        Boolean inNightWindow = (nowMs >= nightStartMs || nowMs < nightEndMs)
        logTrace "Solar Night Window Evaluation -> Current: ${nowTime.format('HH:mm')} | Night Start (Sunset+60m): ${new Date(nightStartMs).format('HH:mm')} | Night End (Sunrise-30m): ${new Date(nightEndMs).format('HH:mm')} | Result: ${inNightWindow}"
        return inNightWindow
    } catch (Exception e) {
        logWarn "isNightWindow calculation failed: ${e.message}"
        return true
    }
}

private void initialize(Boolean isInstall = false) {
    logTrace "=== Mode Manager Adv [initialize] Begins ==="
    logDebug "Initializing Mode Manager Advanced v${version()}..."
    
    state.lastInitializedVersion = version()
    state.activeTransaction = null

    if (isInstall) {
        app.updateSetting("logDebugEnable", [type: "bool", value: true])
        logInfo "Debug logging enabled for 30 minutes."
        runIn(1800, "disableDebugLogging")
    } else if (getSettingBool("logDebugEnable", false)) {
        logInfo "Debug logging active. Automatic turn-off scheduled."
        runIn(1800, "disableDebugLogging", [overwrite: false])
    } else {
        unschedule("disableDebugLogging")
    }

    if (!state.controlSource) {
        state.controlSource = "Scheduled"
    }

    Map currentPeriod = getActiveTimePeriodInfo()
    if (currentPeriod?.key) {
        state.activePeriodKey = currentPeriod.key
    }

    if (getSettingBool("manageHSM", true)) {
        subscribe(location, "hsmStatus", hsmStatusHandler)
        if (state.lastHsmState == null) {
            state.lastHsmState = location.hsmStatus ?: "disarmed"
        }
    }

    // Hubitat invokes hubStartupHandler() as a native lifecycle callback.
    // Do not also subscribe to systemStart: that created duplicate recovery cycles.
    subscribe(location, "manualReboot", hubShutdownIntentHandler)
    subscribe(location, "manualShutdown", hubShutdownIntentHandler)
    subscribe(location, "update", hubShutdownIntentHandler)

    if (masterPresence) subscribe(masterPresence, "presence", presenceHandler)
    if (homeSwitch) subscribe(homeSwitch, "switch", homeSwitchHandler)
    if (awaySwitch) subscribe(awaySwitch, "switch", awaySwitchHandler)
    if (awakeSwitch) subscribe(awakeSwitch, "switch", awakeSwitchHandler)

    if (alexaAwakeSwitch) subscribe(alexaAwakeSwitch, "switch", alexaAwakeSwitchHandler)
    if (alexaPresenceSwitch) subscribe(alexaPresenceSwitch, "switch", alexaPresenceSwitchHandler)
    if (alexaVoiceMarkerSwitch) subscribe(alexaVoiceMarkerSwitch, "switch", alexaVoiceMarkerSwitchHandler)
    
    if (updateTriggerSwitch) {
        (updateTriggerSwitch instanceof List ? updateTriggerSwitch : [updateTriggerSwitch]).each { dev ->
            if (dev) subscribe(dev, "switch.on", updateSwitchHandler)
        }
    }
    if (updateTriggerButton) {
        (updateTriggerButton instanceof List ? updateTriggerButton : [updateTriggerButton]).each { dev ->
            if (dev) subscribe(dev, "pushed", updateButtonHandler)
        }
    }

    [vSwitchWeeHours, vSwitchEarlyMorning, vSwitchMorning, vSwitchDay, vSwitchEvening, vSwitchLateEvening].each { vSwitch ->
        if (vSwitch) subscribe(vSwitch, "switch.on", vSwitchHandler)
    }

    if (state.isStartupPending == true) {
        stopPeriodSchedules()
        logTrace "Period schedules held while startup recovery is active."
    } else if (state.controlSource == "Override" && getSettingBool("suspendScheduler", false)) {
        stopPeriodSchedules()
    } else {
        restartPeriodSchedules()
    }
    logTrace "=== Mode Manager Adv [initialize] Ends ==="
}

/**
 * Sends concise lifecycle notices to the configured standard Notifications Tile.
 * Deliberately does not use mobile push or speech channels.
 */
private void sendStartupLifecycleNotification(String message) {
    if (!notificationDevice || !message) {
        logTrace "Startup lifecycle notification skipped: no standard Notifications Tile is configured."
        return
    }
    try {
        notificationDevice.each { dev ->
            if (dev) {
                dev.deviceNotification(message)
                logTrace "Startup lifecycle notification sent to '${dev.displayName}'."
            }
        }
    } catch (Exception e) {
        logWarn "Unable to send startup lifecycle notification: ${e.message}"
    }
}

/** Native Hubitat lifecycle callback; intentionally not subscribed to systemStart. */
void hubStartupHandler() {
    beginStartupRecovery("Hub startup lifecycle callback", true)
}

def hubShutdownIntentHandler(evt) {
    String eventName = evt?.name?.toString() ?: "unknown"
    String label = (eventName == "manualReboot") ? "Hub reboot detected" :
                   (eventName == "manualShutdown") ? "Hub shutdown detected" :
                   (eventName == "update") ? "Hub update detected" : "Hub lifecycle event detected (${eventName})"
    String timeText = new Date().format("hh:mm a", location.timeZone ?: TimeZone.getDefault())
    logWarn "Hub lifecycle intent '${eventName}' received. Locking the last verified Ground Truth."
    activateStartupSnapshotLock("Pre-shutdown intent: ${eventName}")
    sendStartupLifecycleNotification("${timeText} ${label}. Last verified Mode Manager state protected.")
}

private Map deepCopyGroundTruth(Map source) {
    if (!source) return [:]
    try {
        return new groovy.json.JsonSlurper().parseText(groovy.json.JsonOutput.toJson(source)) as Map
    } catch (Exception e) {
        logError "Unable to copy Ground Truth snapshot safely: ${e.message}"
        return [:]
    }
}

private Boolean activateStartupSnapshotLock(String reason) {
    if (state.startupSnapshotLock != true) {
        Map latest = state.lastKnownGroundTruth instanceof Map ? state.lastKnownGroundTruth : [:]
        if (!latest || latest.verified != true) {
            state.startupSnapshotLock = true
            state.startupSnapshotLockReason = reason
            logError "Snapshot lock activated but no verified Ground Truth exists to protect. ${reason}"
            return false
        }
        Map copy = deepCopyGroundTruth(latest)
        if (!copy || copy.verified != true) {
            state.startupSnapshotLock = true
            state.startupSnapshotLockReason = reason
            logError "Snapshot lock activated but protected copy validation failed."
            return false
        }
        state.protectedGroundTruthSnapshot = copy
    } else if (!(state.protectedGroundTruthSnapshot instanceof Map) || state.protectedGroundTruthSnapshot.verified != true) {
        state.startupSnapshotLockReason = reason
        logError "Existing snapshot lock has no valid protected copy; refusing to replace it."
        return false
    }
    state.startupSnapshotLock = true
    state.startupSnapshotLockReason = reason
    logWarn "GROUND TRUTH SNAPSHOT LOCK ACTIVE. Protected timestamp: ${state.protectedGroundTruthSnapshot?.timestamp ?: 'unknown'} | ${reason}"
    return true
}

private Map getRecoveryGroundTruth() {
    if (state.startupSnapshotLock == true)
        return (state.protectedGroundTruthSnapshot instanceof Map) ? state.protectedGroundTruthSnapshot : [:]
    return (state.lastKnownGroundTruth instanceof Map) ? state.lastKnownGroundTruth : [:]
}

private Boolean isCurrentStartupCycle(def data = null) {
    String supplied = (data instanceof Map ? data.cycleId : null)?.toString()
    return !supplied || supplied == state.startupRecoveryCycleId?.toString()
}

private void beginStartupRecovery(String reason, Boolean isHubStartup = false) {
    if (state.startupRecoveryActive == true && state.isStartupPending == true && !isHubStartup) {
        logWarn "Recovery request ignored; cycle '${state.startupRecoveryCycleId}' is already active."
        return
    }
    if (!activateStartupSnapshotLock(reason)) {
        state.isInitializing = true
        state.isStartupPending = true
        state.startupRecoveryActive = true
        state.startupRecoveryCycleId = "startup_${now()}_${app.id}"
        state.startupRecoveryStartedEpoch = now()
        state.startupRecoveryStarted = new Date().format("yyyy-MM-dd hh:mm:ss a", location.timeZone ?: TimeZone.getDefault())
        failStartupRecovery("No valid protected Ground Truth snapshot is available. Startup remains guarded.")
        return
    }

    String cycleId = "startup_${now()}_${app.id}"
    String bootTime = new Date().format("yyyy-MM-dd hh:mm:ss a", location.timeZone ?: TimeZone.getDefault())
    state.startupRecoveryCycleId = cycleId
    state.startupRecoveryActive = true
    state.isStartupPending = true
    state.isInitializing = true
    state.pendingStartupRecovery = true
    state.startupRecoveryStartedEpoch = now()
    state.startupRecoveryStarted = bootTime
    state.startupRecoveryCompleted = null
    state.lastHubBootTime = bootTime
    state.lastNotifiedMode = null

    purgePendingAckTokens()
    resetHsmStateVariables()
    lastTriggerTimes.clear()
    state.pendingGroundTruthVerification = null
    ["verifyGroundTruthOutputs", "delayedStartupHandler", "startupRecheckHandler", "startupRecoveryWatchdog"].each { unschedule(it) }

    int timeoutSec = settings.startupRecoveryTimeoutSeconds ? settings.startupRecoveryTimeoutSeconds.toInteger() : 600
    runIn(timeoutSec, "startupRecoveryWatchdog", [data: [cycleId: cycleId], overwrite: true])

    int delaySec = settings.bootSyncDelay ? settings.bootSyncDelay.toInteger() : 30
    logInfo "HUB STARTUP DETECTED (${reason}) at ${bootTime}. Snapshot lock/event guard active. Initial delay: ${delaySec}s."

    // Publish RECOVERING before re-subscribing or restoring outputs so the tile
    // changes at the earliest point this lifecycle callback can reach it.
    if (!publishStartupRecoveryStatus("recovering", "Hub startup detected. Protected Ground Truth locked; startup processing is held.")) {
        failStartupRecovery("Required Startup Status interface unavailable. Protection remains active.")
        return
    }
    sendStartupLifecycleNotification("${bootTime} Hub startup detected. Mode Manager startup recovery beginning from protected Ground Truth.")

    initialize(false)
    stopPeriodSchedules()
    if (!restorePersistedGroundTruth()) {
        failStartupRecovery("Protected Ground Truth missing, unverified, or incomplete. Protection remains active.")
        return
    }
    publishStartupRecoveryStatus("recovering", "Protected snapshot restored. Waiting ${delaySec}s before readiness checks.")
    runIn(delaySec, "delayedStartupHandler", [data: [cycleId: cycleId], overwrite: true])
}

def delayedStartupHandler(data = null) {
    if (!isCurrentStartupCycle(data) || state.isStartupPending != true || state.isInitializing != true) {
        logTrace "delayedStartupHandler: stale cycle or inactive startup guard; ignoring."
        return
    }
    List<String> readinessReadings = []
    if (hubInfoDevice) {
        List<String> unready = []
        int observedUptime = parseIntSafely(hubInfoDevice.currentValue("uptime"), 0)
        String zigbeeStatus = hubInfoDevice.currentValue("zigbeeStatus")?.toString() ?: "unknown"
        String zigbeeHealthy = hubInfoDevice.currentValue("zbHealthy")?.toString() ?: "unknown"
        def cpu5Raw = hubInfoDevice.currentValue("cpu5Min")
        def cpu1Raw = hubInfoDevice.currentValue("cpu1Min")
        def cpuRaw = cpu5Raw != null ? cpu5Raw : cpu1Raw
        BigDecimal observedCpu = cpuRaw != null ? parseBigDecimalSafely(cpuRaw) : null

        if (getSettingBool("enableWatchUptime", true)) {
            int required = (settings.minUptimeMinutes ? settings.minUptimeMinutes.toInteger() : 1) * 60
            readinessReadings << "uptime=${observedUptime}s (minimum ${required}s)"
            if (observedUptime < required) unready.add("Uptime ${observedUptime}s < ${required}s")
        }
        if (getSettingBool("enableWatchZigbee", true)) {
            readinessReadings << "Zigbee=${zigbeeStatus}, zbHealthy=${zigbeeHealthy}"
            if (!(zigbeeStatus.toLowerCase() in ["enabled", "network ready", "true"] || zigbeeHealthy.toLowerCase() == "true"))
                unready.add("Zigbee status '${zigbeeStatus}' / healthy '${zigbeeHealthy}' not ready")
        }
        if (getSettingBool("enableWatchZwave", false)) {
            String zwaveStatus = hubInfoDevice.currentValue("zwaveStatus")?.toString() ?: "unknown"
            readinessReadings << "Z-Wave=${zwaveStatus}"
            if (!(zwaveStatus.toLowerCase() in ["enabled", "network ready", "true"])) unready.add("Z-Wave status '${zwaveStatus}' not ready")
        }
        if (getSettingBool("enableWatchCpu", true)) {
            BigDecimal maxCpu = settings.maxCpuThreshold ? new BigDecimal(settings.maxCpuThreshold) : 2.0G
            readinessReadings << "CPU=${observedCpu != null ? observedCpu : 'unavailable'} (limit ${maxCpu})"
            if (observedCpu == null || observedCpu > maxCpu) unready.add("CPU load ${observedCpu != null ? observedCpu : 'unavailable'} > ${maxCpu}")
        }
        if (!unready.isEmpty()) {
            logInfo "Boot Guard: Hub not ready (${unready.join(', ')}). Readings: ${readinessReadings.join('; ')}. Rechecking in 15s."
            runIn(15, "delayedStartupHandler", [data: [cycleId: state.startupRecoveryCycleId], overwrite: true])
            return
        }
    } else {
        readinessReadings << "Hub Information device not configured; readiness checks skipped"
    }
    String readinessSummary = readinessReadings.join("; ")
    logInfo "Boot Guard: Hub readiness checks PASSED. ${readinessSummary}"
    String syncTime = new Date().format("yyyy-MM-dd hh:mm:ss a", location.timeZone ?: TimeZone.getDefault())
    state.lastStartupSyncTime = syncTime
    int recheckDelay = settings.startupRecheckDelaySeconds ? settings.startupRecheckDelaySeconds.toInteger() : 10
    publishStartupRecoveryStatus("recovering", "Hub readiness checks passed (${readinessSummary}). Automatic startup Recheck begins in ${recheckDelay}s.")
    runIn(recheckDelay, "startupRecheckHandler", [data: [cycleId: state.startupRecoveryCycleId], overwrite: true])
}

def startupRecheckHandler(data = null) {
    if (!isCurrentStartupCycle(data) || state.isStartupPending != true || state.isInitializing != true) {
        logWarn "Startup Recheck aborted: stale cycle or inactive startup guard."
        return
    }
    Map gt = getRecoveryGroundTruth()
    if (!gt || gt.verified != true) {
        failStartupRecovery("Startup Recheck refused: no verified protected Ground Truth is available.")
        return
    }
    String source = gt.controlSource?.toString() ?: "Scheduled"
    Map request = [
        controlSource: source,
        evaluationTrigger: "Automatic Hub Startup Recheck",
        isStartupSync: true,
        startupRecoveryCycleId: state.startupRecoveryCycleId?.toString(),
        isRecheck: true,
        simulatedHome: getPersistedLogicalHome(),
        simulatedAwake: getPersistedLogicalAwake(),
        source: "Hub System Startup Recovery"
    ]
    if (source == "Override") {
        request.targetMode = gt.mode?.toString()
        request.periodKey = gt.periodKey?.toString()
    }
    logInfo "Automatic startup Recheck from protected baseline -> ${gt.mode} / ${source} / ${gt.periodKey}."
    processStatePipeline(request)
}

def startupRecoveryWatchdog(data = null) {
    if (!isCurrentStartupCycle(data) || state.startupRecoveryActive != true || state.isStartupPending != true) return
    String status = statusTileDevice?.currentValue("startupRecoveryStatus")?.toString()?.toLowerCase()
    if (status in ["ready", "failed"]) return
    long elapsed = state.startupRecoveryStartedEpoch ? Math.max(0L, Math.round((now() - (state.startupRecoveryStartedEpoch as Long)) / 1000.0d)) : -1L
    failStartupRecovery("Startup recovery timed out after ${elapsed >= 0 ? elapsed : 'unknown'} seconds. Snapshot lock and event guard remain active.")
}

private void resetStartupRecoveryStatusOnly() {
    String status = statusTileDevice?.currentValue("startupRecoveryStatus")?.toString()?.toLowerCase()
    if (state.startupRecoveryActive == true && state.isStartupPending == true && status == "recovering") {
        logWarn "Status reset refused while recovery is actively running."
        return
    }
    state.startupRecoveryCompleted = null
    state.startupRecoveryStarted = null
    state.startupRecoveryStartedEpoch = null
    state.startupRecoveryMessage = "Status manually reset. Snapshot lock and startup guard are unchanged."
    publishStartupRecoveryStatus("unknown", state.startupRecoveryMessage)
    logWarn "Startup status reset to UNKNOWN; snapshot lock remains ${state.startupSnapshotLock == true}."
}

private void retryStartupRecovery() {
    if (!(state.protectedGroundTruthSnapshot instanceof Map) || state.protectedGroundTruthSnapshot.verified != true) {
        logError "Retry refused: no valid protected Ground Truth snapshot exists."
        return
    }
    logWarn "Manual startup recovery retry requested from protected snapshot."
    // Retain the snapshot lock and protected copy, but allow beginStartupRecovery()
    // to establish a new cycle identifier and watchdog.
    state.startupRecoveryActive = false
    beginStartupRecovery("Manual recovery retry", false)
}

private Boolean restorePersistedGroundTruth() {
    Map groundTruth = getRecoveryGroundTruth()
    if (!groundTruth || groundTruth.isEmpty() || groundTruth.verified != true) {
        logError "No verified persisted lastKnownGroundTruth snapshot found. Cannot safely restore startup state."
        return false
    }

    String restoredMode = groundTruth.mode?.toString()
    String restoredControlSource = groundTruth.controlSource?.toString() ?: "Scheduled"
    String restoredPeriodKey = groundTruth.periodKey?.toString() ?: "day"
    if (!restoredMode) {
        logError "Persisted Ground Truth has no mode. Startup restoration aborted."
        return false
    }

    // Validate the entire configured output set before issuing any commands.
    Map devices = getOutputDeviceMap()
    Map periodStates = groundTruth.periodSwitches instanceof Map ? groundTruth.periodSwitches : [:]
    Map savedStates = [
        homeSwitch: groundTruth.homeSwitch,
        awaySwitch: groundTruth.awaySwitch,
        awakeSwitch: groundTruth.awakeSwitch,
        sleepSwitch: groundTruth.sleepSwitch,
        alexaPresenceSwitch: groundTruth.alexaPresenceSwitch,
        alexaAwakeSwitch: groundTruth.alexaAwakeSwitch,
        "period:weeHours": periodStates.weeHours,
        "period:earlyMorning": periodStates.earlyMorning,
        "period:morning": periodStates.morning,
        "period:day": periodStates.day,
        "period:evening": periodStates.evening,
        "period:lateEvening": periodStates.lateEvening
    ]
    List<String> invalid = []
    devices.each { key, dev ->
        if (dev) {
            String saved = savedStates[key]?.toString()?.toLowerCase()
            if (!(saved in ["on", "off"])) invalid << "${key}=${saved ?: 'missing'}"
            else if (!dev.hasCommand(saved)) invalid << "${key} lacks '${saved}' command"
        }
    }
    if (!invalid.isEmpty()) {
        logError "Persisted Ground Truth cannot restore all configured outputs: ${invalid.join(', ')}"
        return false
    }

    // Restore logical authority before output writes. All subscribed switch handlers remain guarded.
    state.controlSource = restoredControlSource
    state.activePeriodKey = restoredPeriodKey
    if (location.mode != restoredMode) {
        logInfo "Restoring Hubitat Location Mode from '${location.mode}' to persisted '${restoredMode}'."
        setLocationMode(restoredMode)
    }

    savedStates.each { key, value ->
        def dev = devices[key]
        if (dev && value != null) syncSwitch(dev, value.toString().toLowerCase())
    }

    logInfo "VERIFIED SNAPSHOT RESTORATION COMMANDS ISSUED -> Mode: '${restoredMode}' | Control Source: '${restoredControlSource}' | Period: '${restoredPeriodKey}' | Outputs: ${savedStates.findAll { k,v -> devices[k] != null }}"
    updatePresentation([targetMode: restoredMode, controlSource: restoredControlSource])
    return true
}

private Boolean publishStartupRecoveryStatus(String status, String message = "") {
    if (!statusTileDevice) {
        logWarn "Startup recovery status '${status}' not published: no Mode Status Tracker device is configured."
        return false
    }
    if (!statusTileDevice.hasCommand("setStartupRecoveryStatus")) {
        logError "Startup recovery status interface unavailable on '${statusTileDevice.displayName}'. Update the Mode Status Tracker Tile driver to v1.9.6 or later."
        return false
    }
    String started = state.startupRecoveryStarted?.toString() ?: ""
    String completed = state.startupRecoveryCompleted?.toString() ?: ""
    try {
        String cycleId = state.startupRecoveryCycleId?.toString() ?: ""
        String duration = state.startupRecoveryStartedEpoch ?
            Math.max(0L, Math.round((now() - (state.startupRecoveryStartedEpoch as Long)) / 1000.0d)).toString() : ""
        statusTileDevice.setStartupRecoveryStatus(status, started, completed, message ?: "", "2", cycleId, duration)
        logInfo "STARTUP RECOVERY STATUS PUBLISHED -> ${status.toUpperCase()} | ${message}"
        return true
    } catch (Exception e) {
        logError "Unable to publish startup recovery status '${status}': ${e.message}"
        return false
    }
}

private void completeStartupRecovery() {
    if (state.startupRecoveryActive != true || state.isStartupPending != true) return
    String completed = new Date().format("yyyy-MM-dd hh:mm:ss a", location.timeZone ?: TimeZone.getDefault())
    state.startupRecoveryCompleted = completed
    Map committed = deepCopyGroundTruth(state.lastKnownGroundTruth instanceof Map ? state.lastKnownGroundTruth : [:])
    if (!committed || committed.verified != true) {
        failStartupRecovery("Verified callback reached completion, but the working Ground Truth snapshot is invalid.")
        return
    }
    // READY is published while protection is still held. If publication fails, the old protected baseline remains intact.
    if (!publishStartupRecoveryStatus("ready", "Startup recovery verified and committed at ${completed}.")) {
        failStartupRecovery("Ground Truth verified, but READY could not be published. Snapshot protection remains active.")
        return
    }
    state.protectedGroundTruthSnapshot = committed
    state.startupSnapshotLock = false
    state.startupSnapshotLockReason = null
    state.startupRecoveryActive = false
    state.isInitializing = false
    state.isStartupPending = false
    state.pendingStartupRecovery = false
    unschedule("startupRecoveryWatchdog")
    if (state.controlSource == "Override" && getSettingBool("suspendScheduler", false)) stopPeriodSchedules()
    else restartPeriodSchedules()
    logInfo "STARTUP RECOVERY COMPLETE. Verified snapshot synchronized; lock and startup event guard released."
    sendStartupLifecycleNotification("${completed} Mode Manager startup recovery READY. Verified Ground Truth restored: ${state.lastKnownGroundTruth?.mode ?: 'Unknown'} / ${state.lastKnownGroundTruth?.controlSource ?: 'Unknown'}.")
}

private void failStartupRecovery(String reason) {
    state.isInitializing = true
    state.isStartupPending = true
    state.pendingStartupRecovery = true
    state.startupRecoveryActive = true
    state.startupRecoveryMessage = reason
    publishStartupRecoveryStatus("failed", reason)
    logError "STARTUP RECOVERY FAILED: ${reason} Protected snapshot and commit lock remain active; external events remain suppressed."
    sendStartupLifecycleNotification("${new Date().format('hh:mm a', location.timeZone ?: TimeZone.getDefault())} Mode Manager startup recovery FAILED: ${reason}")
}

private Boolean getPersistedLogicalHome() {
    Map gt = getRecoveryGroundTruth()
    if (gt.isHome != null) return gt.isHome as Boolean
    if (gt.homeSwitch?.toString() in ["on", "off"]) return gt.homeSwitch.toString() == "on"
    return (gt.mode?.toString() != "Away")
}

private Boolean getPersistedLogicalAwake() {
    Map gt = getRecoveryGroundTruth()
    if (gt.isAwake != null) return gt.isAwake as Boolean
    if (gt.awakeSwitch?.toString() in ["on", "off"]) return gt.awakeSwitch.toString() == "on"
    String savedPeriod = gt.periodKey?.toString()
    String savedMode = gt.mode?.toString()
    return !(savedPeriod == "sleeping" || (sleepMode && savedMode == sleepMode.toString()))
}

/* =========================================================================================
   DIAGNOSTIC ENHANCEMENTS & HSM ENGINE
   ========================================================================================= */

def hsmStatusHandler(evt) {
    String newHsmStatus = evt.value
    logTrace "=== Mode Manager Adv [Handler: HSM Status Update ('${newHsmStatus}')] Begins ==="
    logTrace "HSM Event Received -> Value: '${newHsmStatus}' | Source: '${evt.name}'"
    
    String previousStatus = state.lastHsmState
    state.lastHsmState = newHsmStatus
    
    if (state.pendingHsmTarget == newHsmStatus) {
        long transitTime = state.pendingHsmDispatchedMs ? (now() - parseLongSafely(state.pendingHsmDispatchedMs, now())) : 0L
        logTrace "HSM status successfully updated to '${newHsmStatus}' (Confirmed in ${transitTime}ms)."
        logTrace "HSM Target Reached: Clearing pending state variables. (Was targeting '${state.pendingHsmTarget}')"
        state.pendingHsmTarget = null
        state.pendingHsmDispatchedTime = null
        state.pendingHsmDispatchedMs = null
        state.pendingHsmExpires = 0L
    } else if (previousStatus != newHsmStatus) {
        logTrace "HSM status updated externally to '${newHsmStatus}' (was '${previousStatus}')."
        if (state.pendingHsmTarget != null) {
            logWarn "HSM Mismatch! External event brought HSM to '${newHsmStatus}', but Mode Manager is currently waiting for '${state.pendingHsmTarget}'."
        }
    } else {
        logTrace "HSM status event received with identical state '${newHsmStatus}'. No transition required."
    }
    
    updateStatusTileDevice([
        targetMode: location.mode,
        controlSource: state.controlSource ?: "Scheduled",
        evaluationTrigger: "HSM Event (${newHsmStatus})",
        previousModeAtStart: state.previousMode ?: location.mode,
        previousControlSourceAtStart: state.previousControlSource ?: state.controlSource,
        periodKey: state.activePeriodKey ?: "none",
        isSleeping: (awakeSwitch ? (awakeSwitch.currentValue("switch") == "off") : false),
        txId: "tx_external_hsm",
        source: "HSM Event Handler"
    ])
    logTrace "=== Mode Manager Adv [Handler: HSM Status Update] Ends ==="
}

private void syncHsmState(String expectedHsmStatus, String hsmCmd, String controlSource, int retryCount = 0) {
    if (!getSettingBool("manageHSM", true)) {
        logTrace "syncHsmState: HSM management is disabled in app settings. Skipping."
        return
    }

    String currentHsm = location.hsmStatus ?: "unknown"
    long currentMs = now()
    
    logTrace "syncHsmState Evaluation -> Current Location HSM: '${currentHsm}' | Expected Target: '${expectedHsmStatus}' | Command: '${hsmCmd}' | Control Source: '${controlSource}' | RetryCount: ${retryCount}"

    // 1. MATCH CHECK: If already at target, clear any pending state and exit
    if (currentHsm == expectedHsmStatus) {
        if (state.pendingHsmTarget != null) {
            logTrace "HSM synchronized: Currently '${currentHsm}'."
            logTrace "Clearing pending target '${state.pendingHsmTarget}' as location HSM matches expected status."
            state.pendingHsmTarget = null
            state.pendingHsmDispatchedTime = null
            state.pendingHsmDispatchedMs = null
            state.pendingHsmExpires = 0L
        } else {
            logTrace "HSM sync check passed: System is already '${currentHsm}'. No location event dispatch required."
        }
        return
    }

    long expiresMs = parseLongSafely(state.pendingHsmExpires, 0L)
    Boolean isMatchingPending = (state.pendingHsmTarget == expectedHsmStatus)
    Boolean isWindowActive = (currentMs <= expiresMs)

    logTrace "HSM In-Flight Guard Inspection -> PendingTarget: '${state.pendingHsmTarget}' | MatchingPending: ${isMatchingPending} | ExpiresMs: ${expiresMs} | CurrentMs: ${currentMs} | WindowActive: ${isWindowActive}"

    // 2. IN-FLIGHT GUARD: If identical command was dispatched within 5s, suppress duplicate
    if (isMatchingPending && isWindowActive) {
        long remainingMs = expiresMs - currentMs
        logTrace "HSM command '${hsmCmd}' already in-flight. Skipping redundant dispatch because target '${expectedHsmStatus}' was commanded at ${state.pendingHsmDispatchedTime ?: 'recent tx'} (${remainingMs}ms remaining in confirmation window)."
        return
    }

    // 3. TRANSACTION TRANSITION: If targeting a NEW state, clear old pending target
    if (state.pendingHsmTarget != null && !isMatchingPending) {
        logTrace "New HSM target requested ('${expectedHsmStatus}'). Overriding previous pending target '${state.pendingHsmTarget}'."
        state.pendingHsmTarget = null
        state.pendingHsmExpires = 0L
    }

    // 4. TIMEOUT / DISPATCH LOGGING
    if (isMatchingPending && !isWindowActive) {
        logWarn "HSM sync timeout! Target state '${expectedHsmStatus}' was not reached within 5s window. Current status: '${currentHsm}'. Re-issuing command: '${hsmCmd}'"
    } else {
        logInfo "HSM status transition initiated -> Target: '${expectedHsmStatus}' | Command: '${hsmCmd}' | Control Source: '${controlSource}'"
        logTrace "HSM state transition required. Current: '${currentHsm}' | Target: '${expectedHsmStatus}' → Dispatching location event: ${hsmCmd}"
    }

    // 5. COMMIT NEW TRANSACTION & DISPATCH
    String formattedTime = new Date().format("hh:mm:ss.SSS a", location.timeZone ?: TimeZone.getDefault())
    state.pendingHsmTarget = expectedHsmStatus
    state.pendingHsmDispatchedTime = formattedTime
    state.pendingHsmDispatchedMs = currentMs
    state.pendingHsmExpires = currentMs + 5000L
    
    logTrace "DISPATCHING LOCATION EVENT -> sendLocationEvent(name: 'hsmSetArm', value: '${hsmCmd}') [Timestamp: ${formattedTime}]"
    sendLocationEvent(name: "hsmSetArm", value: hsmCmd)
    
    logTrace "Scheduling verification check 'verifyHsmSync' in 6 seconds to confirm receipt..."
    runIn(6, "verifyHsmSync", [data: [expectedHsm: expectedHsmStatus, commandedHsm: hsmCmd, dispatchMs: currentMs, retryCount: retryCount]])
}

def verifyHsmSync(Map data) {
    String expected = data?.expectedHsm
    String hsmCmd = data?.commandedHsm
    long initialDispatchMs = parseLongSafely(data?.dispatchMs, 0L)
    int retryCount = parseIntSafely(data?.retryCount, 0)
    int maxRetries = 3
    
    if (state.pendingHsmTarget != null && state.pendingHsmTarget != expected) {
        logTrace "verifyHsmSync: Superseded timer ignored. Pending target moved to '${state.pendingHsmTarget}' (was '${expected}')."
        return
    }

    String actualHsm = location.hsmStatus ?: "unknown"
    long elapsedMs = initialDispatchMs > 0L ? (now() - initialDispatchMs) : 0L
    logTrace "=== verifyHsmSync Execution -> Expected: '${expected}' | Actual: '${actualHsm}' | DispatchMs: ${initialDispatchMs} (Dispatched ${elapsedMs}ms ago) | Retry: ${retryCount}/${maxRetries} ==="

    if (actualHsm != expected) {
        if (retryCount >= maxRetries) {
            logWarn "🚨 HSM VERIFICATION FAILED CRITICALLY! Location HSM remained '${actualHsm}' after ${maxRetries} retry attempts to set '${expected}' (${hsmCmd}). Halting retries to prevent loop."
            state.pendingHsmTarget = null
            state.pendingHsmExpires = 0L
            if (notificationDevice) {
                String errorAlert = "⚠️ Mode Manager Alert: Failed to synchronize HSM to '${expected}' after ${maxRetries} attempts (Current state: ${actualHsm}). Check for faulted security sensors."
                notificationDevice.each { dev -> dev.deviceNotification(errorAlert) }
            }
            return
        }
        
        logWarn "HSM VERIFICATION FAILED! Location HSM status is '${actualHsm}' 6 seconds after sending '${hsmCmd}'. Target was '${expected}'. Retrying command dispatch (Attempt ${retryCount + 1}/${maxRetries})...."
        state.pendingHsmExpires = 0L 
        syncHsmState(expected, hsmCmd, "Verification Retry Guard", retryCount + 1)
    } else {
        logTrace "HSM Verification Guard Passed: Location HSM is confirmed at '${actualHsm}'."

        // Only after a confirmed disarm, ask HSM to cancel any alert still in progress.
        // This is separate from disarm and is not an HSM GUI refresh command.
        if (expected == "disarmed" && hsmCmd == "disarm") {
            logInfo "HSM disarm confirmed. Scheduling post-disarm cancelAlerts follow-up in 2 seconds."
            runIn(2, "cancelHsmAlertsAfterDisarm", [overwrite: true])
        }
    }
}

def cancelHsmAlertsAfterDisarm() {
    if (!getSettingBool("manageHSM", true)) {
        logTrace "cancelHsmAlertsAfterDisarm: HSM management is disabled. Skipping alert cancellation."
        return
    }

    String currentHsm = location.hsmStatus ?: "unknown"
    if (currentHsm != "disarmed") {
        logWarn "cancelHsmAlertsAfterDisarm: HSM is now '${currentHsm}', not 'disarmed'. Skipping cancellation for safety."
        return
    }

    logInfo "HSM remains confirmed disarmed. Dispatching post-disarm cancelAlerts event."
    sendLocationEvent(name: "hsmSetArm", value: "cancelAlerts")
    logTrace "Post-disarm HSM cancelAlerts event dispatched. This stops alerts in progress; it does not guarantee an Apps-page GUI refresh."
}

def restartPeriodSchedules() {
    stopPeriodSchedules()
    startPeriodSchedules()
}

def startPeriodSchedules() {
    List<Map> periodCheck = [
        [name: "Wee Hours",     mins: getMinutesFromSetting(settings.timeWeeHours, 30)],
        [name: "Early Morning", mins: getMinutesFromSetting(settings.timeEarlyMorning, 285)],
        [name: "Morning",       mins: getMinutesFromSetting(settings.timeMorning, 450)],
        [name: "Day",           mins: getMinutesFromSetting(settings.timeDay, 600)],
        [name: "Evening",       mins: getMinutesFromSetting(settings.timeEvening, 1020)],
        [name: "Late Evening",  mins: getMinutesFromSetting(settings.timeLateEvening, 1290)]
    ]

    Map<Integer, List<String>> minuteMap = [:]
    periodCheck.each { p ->
        if (!minuteMap.containsKey(p.mins)) minuteMap[p.mins] = []
        minuteMap[p.mins].add(p.name)
    }

    minuteMap.each { mins, names ->
        if (names.size() > 1) {
            int hrs = (mins / 60) as int
            int m = mins % 60
            String timeFormatted = String.format("%02d:%02d", hrs, m)
            logWarn "⚠️ CONFIGURATION WARNING: ${names.join(' and ')} share the exact same start time (${timeFormatted}). Period boundary evaluation order may be ambiguous."
        }
    }

    schedulePeriodTime(timeWeeHours, "periodWeeHoursHandler")
    schedulePeriodTime(timeEarlyMorning, "periodEarlyMorningHandler")
    schedulePeriodTime(timeMorning, "periodMorningHandler")
    schedulePeriodTime(timeDay, "periodDayHandler")
    schedulePeriodTime(timeEvening, "periodEveningHandler")
    schedulePeriodTime(timeLateEvening, "periodLateEveningHandler")
}

def stopPeriodSchedules() {
    unschedule("periodWeeHoursHandler")
    unschedule("periodEarlyMorningHandler")
    unschedule("periodMorningHandler")
    unschedule("periodDayHandler")
    unschedule("periodEveningHandler")
    unschedule("periodLateEveningHandler")
}

private String toCronExpression(String timeIso) {
    if (!timeIso) return null
    try {
        Date d = toDateTime(timeIso)
        TimeZone tz = location.timeZone ?: TimeZone.getDefault()
        return d.format("s m H * * ? *", tz)
    } catch (Exception e) {
        logWarn "Could not parse time string '${timeIso}' to CRON: ${e.message}"
        return null
    }
}

def schedulePeriodTime(String timeIso, String handlerMethod) {
    if (timeIso && handlerMethod) {
        String cronExpr = toCronExpression(timeIso)
        if (cronExpr) {
            try {
                schedule(cronExpr, handlerMethod)
            } catch (Exception e) {
                logWarn "Unable to schedule CRON trigger '${cronExpr}' for '${handlerMethod}': ${e.message}"
            }
        }
    }
}

def periodWeeHoursHandler() {
    if (state.isStartupPending == true) { logTrace "periodWeeHoursHandler: suppressed during startup recovery."; return }
    handlePeriodBoundary("weeHours")
}
def periodEarlyMorningHandler() {
    if (state.isStartupPending == true) { logTrace "periodEarlyMorningHandler: suppressed during startup recovery."; return }
    handlePeriodBoundary("earlyMorning")
}
def periodMorningHandler() {
    if (state.isStartupPending == true) { logTrace "periodMorningHandler: suppressed during startup recovery."; return }
    handlePeriodBoundary("morning")
}
def periodDayHandler() {
    if (state.isStartupPending == true) { logTrace "periodDayHandler: suppressed during startup recovery."; return }
    handlePeriodBoundary("day")
}
def periodEveningHandler() {
    if (state.isStartupPending == true) { logTrace "periodEveningHandler: suppressed during startup recovery."; return }
    handlePeriodBoundary("evening")
}
def periodLateEveningHandler() {
    if (state.isStartupPending == true) { logTrace "periodLateEveningHandler: suppressed during startup recovery."; return }
    handlePeriodBoundary("lateEvening")
}

private void handlePeriodBoundary(String periodKey) {
    if (state.controlSource == "Override" && getSettingBool("suspendScheduler", false)) return
    processStatePipeline([
        controlSource: "Scheduled", 
        evaluationTrigger: "Schedule CRON (${periodKey})", 
        source: "Schedule CRON (${periodKey})", 
        isBoundaryTrigger: true
    ])
}

/* =========================================================================================
   CORE DECISION PIPELINE & PHASE SYNCHRONIZATION
   ========================================================================================= */

private int getControlSourceRank(String controlSource) {
    switch (controlSource) {
        case "Override":  return 4
        case "Presence":  return 3
        case "Voice":     return 2
        case "Reboot":    return 1
        case "Scheduled": return 1
        default:          return 1
    }
}

private void recheckState(String triggerSource, Boolean isButtonTrigger = false, Boolean isSaveEvent = false) {
    logInfo "State recheck requested by trigger source: '${triggerSource}'. Rebuilding logical baseline before output reconciliation."
    Map gt = state.lastKnownGroundTruth ?: [:]
    Boolean hasBaseline = !gt.isEmpty()
    String baselineSource = hasBaseline ? (gt.controlSource ?: state.controlSource ?: "Scheduled") : (state.controlSource ?: "Scheduled")
    if (hasBaseline) {
        // Restore logical metadata first; output switches are reconciled from this baseline below.
        state.controlSource = baselineSource
        state.activePeriodKey = gt.periodKey ?: state.activePeriodKey
    }
    processStatePipeline([
        controlSource: baselineSource,
        targetMode: (hasBaseline && baselineSource == "Override") ? gt.mode : null,
        periodKey: (hasBaseline && baselineSource == "Override") ? gt.periodKey : null,
        evaluationTrigger: triggerSource,
        source: triggerSource,
        simulatedHome: hasBaseline ? getPersistedLogicalHome() : null,
        simulatedAwake: hasBaseline ? getPersistedLogicalAwake() : null,
        isRecheck: true,
        isButtonTrigger: isButtonTrigger,
        isSaveEvent: isSaveEvent
    ])
}

private void processStatePipeline(Map request) {
    if (state.startupSnapshotLock == true) {
        Boolean authorizedRecoveryRequest = request?.isStartupSync == true &&
            state.startupRecoveryActive == true &&
            request.startupRecoveryCycleId?.toString() &&
            request.startupRecoveryCycleId.toString() == state.startupRecoveryCycleId?.toString()
        if (!authorizedRecoveryRequest) {
            logWarn "Pipeline request blocked by protected Ground Truth lock. Trigger: '${request?.evaluationTrigger ?: request?.source ?: 'unknown'}'."
            return
        }
    }
    String reqControlSource = request.controlSource ?: "Scheduled"
    String reqTrigger = request.evaluationTrigger ?: request.source ?: "Internal Pipeline"
    String reqSource = request.source ?: "Internal Pipeline"
    Boolean isRecheck = request.isRecheck ?: false
    
    String txId = getNextTxId()
    state.activeTransaction = txId

    logTrace "=== Mode Manager Adv [Pipeline Trigger: ${reqTrigger} | Control: ${reqControlSource} | ${txId}] Begins ==="

    try {
        String previousMode = location.mode
        String previousControlSource = state.controlSource ?: "Scheduled"
        String previousPeriod = state.activePeriodKey ?: "unknown"
        
        Map decision = calculateDecision(request)
        if (decision.isStartupSync == true) decision.startupRecoveryCycleId = request.startupRecoveryCycleId?.toString()
        decision.txId = txId
        decision.evaluationTrigger = reqTrigger
        decision.isRecheck = isRecheck
        decision.isButtonTrigger = (request.isButtonTrigger == true)
        decision.isSaveEvent = (request.isSaveEvent == true)
        decision.isVoiceAttributed = (request.isVoiceAttributed == true)
        decision.previousModeAtStart = previousMode
        decision.previousControlSourceAtStart = previousControlSource
        decision.previousPeriodAtStart = previousPeriod
        
        Boolean decisionApplied = applyDecision(decision)
        if (!decisionApplied) {
            logError "Transaction #${txId} ABORTED: Failed to apply state decision (${reqSource}). Skipping output synchronization."
            if (request.isStartupSync == true) failStartupRecovery("Startup recovery transaction could not apply the protected baseline decision.")
            return
        }

        Boolean forceSync = (decision.isButtonTrigger || decision.isStartupSync || decision.isSaveEvent || decision.isRecheck)
        Boolean presenceOutputsNeedSync = (
            reqControlSource == "Presence" || 
            reqSource.contains("Switch") ||
            reqSource.contains("Presence")
        )

        if (decision.stateChanged || forceSync || presenceOutputsNeedSync) {
            syncOutputs(decision)
        } else {
            logTrace "Skipping syncOutputs execution: System state unchanged (${decision.targetMode} | Control: ${decision.controlSource}) on passive recheck/CRON."
        }

        logTrace "COMPLETE TRANSACTION #${txId} -> Mode: '${location.mode}' | Control Source: '${state.controlSource}' | Evaluation Trigger: '${reqTrigger}'"
        logTrace "=== Mode Manager Adv [Pipeline Trigger: ${reqTrigger} | Control: ${reqControlSource} | ${txId}] Ends ==="
    } finally {
        if (state.activeTransaction == txId) {
            state.activeTransaction = null
        }
    }
}

private Map calculateDecision(Map request) {
    String requestedControlSource = request.controlSource ?: "Scheduled"
    String source = request.source ?: "Unknown"
    Boolean isBoundaryTrigger = request.isBoundaryTrigger ?: false
    Boolean forceReleaseLock = request.forceReleaseLock ?: false
    Boolean isStartupSync = (request.isStartupSync == true || requestedControlSource == "Reboot")
    
    String currentActiveSource = state.controlSource ?: "Scheduled"
    int incomingRank = getControlSourceRank(requestedControlSource)
    int currentRank = getControlSourceRank(currentActiveSource)

    Boolean isHoldOverrideEnabled = getSettingBool("holdOverride", false)

    Boolean isHome
    if (request.presenceValue != null) {
        isHome = (request.presenceValue == "present")
    } else if (request.simulatedHome != null) {
        isHome = request.simulatedHome
    } else {
        isHome = (homeSwitch ? (homeSwitch.currentValue("switch") == "on") : true)
    }

    Boolean requestedSleeping = (request.periodKey == "sleeping" || request.targetMode == (sleepMode?.toString() ?: "Sleeping"))
    Boolean physicalSleeping = (awakeSwitch ? (awakeSwitch.currentValue("switch") == "off") : false)
    
    Boolean isSleeping
    if (request.simulatedAwake != null) {
        isSleeping = !request.simulatedAwake
    } else if (request.isAwakeRequested != null) {
        isSleeping = !request.isAwakeRequested
    } else {
        isSleeping = requestedSleeping || physicalSleeping
    }

    if (isHome && isSleeping && currentActiveSource == "Override" && !isHoldOverrideEnabled && requestedControlSource != "Override") {
        logInfo "Behavioral Sleep state triggered while Home. Pre-empting active unlocked Override."
        currentActiveSource = "Scheduled"
        currentRank = getControlSourceRank("Scheduled")
    }

    if (forceReleaseLock) {
        logInfo "Force-release requested by '${source}'. Resetting active '${currentActiveSource}' state to '${requestedControlSource}'."
    } else if (currentActiveSource == "Override") {
        if (isHoldOverrideEnabled) {
            if (incomingRank < currentRank && !isBoundaryTrigger) {
                logInfo "Incoming request [Control Source: ${requestedControlSource}] blocked by active 'holdOverride' Mode Lock."
                requestedControlSource = "Override"
            }
        } else {
            logInfo "Active 'Override' state released to incoming request [Control Source: ${requestedControlSource}] because 'holdOverride' is OFF."
        }
    } else if (incomingRank < currentRank) {
        if (isBoundaryTrigger && !isSleeping && isHome) {
            requestedControlSource = "Scheduled"
        } else {
            requestedControlSource = currentActiveSource
        }
    }

    String targetMode = null
    String activePeriodKey = null
    Map timePeriodInfo = getActiveTimePeriodInfo(request.simulatedPeriodKey)

    if (requestedControlSource == "Override") {
        targetMode = request.targetMode ?: location.mode
        activePeriodKey = request.periodKey ?: timePeriodInfo?.key
    } else if (requestedControlSource == "Voice") {
        targetMode = request.targetMode
        activePeriodKey = request.periodKey ?: (isSleeping ? "sleeping" : timePeriodInfo?.key)
        if (!targetMode) {
            if (isSleeping) {
                targetMode = sleepMode?.toString() ?: "Sleeping"
            } else {
                targetMode = timePeriodInfo?.mode ?: (location.mode == "Away" ? "Day" : location.mode)
            }
        }
    } else if (requestedControlSource == "Presence") {
        if (!isHome) {
            targetMode = "Away"
            activePeriodKey = timePeriodInfo?.key
        } else {
            if (isSleeping) {
                targetMode = sleepMode?.toString() ?: "Sleeping"
                activePeriodKey = "sleeping"
            } else {
                String resolvedPeriodMode = timePeriodInfo?.mode
                if (!resolvedPeriodMode || resolvedPeriodMode == "Away") {
                    resolvedPeriodMode = getActiveTimePeriodInfo()?.mode ?: "Day"
                }
                targetMode = resolvedPeriodMode
                activePeriodKey = timePeriodInfo?.key
            }
        }
    } else {
        if (!isHome) {
            targetMode = "Away"
            activePeriodKey = timePeriodInfo?.key
            if (requestedControlSource != "Reboot") requestedControlSource = "Presence"
        } else {
            if (isSleeping) {
                targetMode = sleepMode?.toString() ?: "Sleeping"
                activePeriodKey = "sleeping"
            } else {
                String resolvedPeriodMode = timePeriodInfo?.mode
                if (!resolvedPeriodMode || resolvedPeriodMode == "Away") {
                    resolvedPeriodMode = getActiveTimePeriodInfo()?.mode ?: "Day"
                }
                targetMode = resolvedPeriodMode
                activePeriodKey = timePeriodInfo?.key
            }
        }
    }

    return [
        controlSource: requestedControlSource,
        source: source,
        targetMode: targetMode,
        periodKey: activePeriodKey,
        isSleeping: isSleeping,
        isStartupSync: isStartupSync
    ]
}

private Boolean applyDecision(Map decision) {
    String newMode = decision.targetMode
    String newControlSource = (decision.isVoiceAttributed == true) ? "Voice" : decision.controlSource
    String newPeriod = decision.periodKey
    
    decision.controlSource = newControlSource

    if (!newMode) {
        logWarn "Decision produced null target mode. Aborting mode apply."
        return false
    }

    String previousControlSource = decision.previousControlSourceAtStart ?: state.controlSource ?: "Scheduled"
    String previousMode = decision.previousModeAtStart ?: location.mode
    String previousPeriod = decision.previousPeriodAtStart ?: state.activePeriodKey
    Boolean suspendOnOverride = getSettingBool("suspendScheduler", false)

    if (suspendOnOverride) {
        if (newControlSource == "Override" && previousControlSource != "Override") {
            logInfo "Entering Override state with suspendScheduler enabled. Pausing CRON schedules."
            stopPeriodSchedules()
        } else if (previousControlSource == "Override" && newControlSource != "Override") {
            logInfo "Exiting Override state. Resuming CRON schedules."
            restartPeriodSchedules()
        }
    }

    Boolean modeChanged = (previousMode != newMode)
    Boolean controlSourceChanged = (previousControlSource != newControlSource)
    Boolean periodChanged = (previousPeriod != newPeriod && newPeriod != null)

    decision.modeChanged = modeChanged
    decision.controlSourceChanged = controlSourceChanged
    decision.periodChanged = periodChanged
    decision.stateChanged = (modeChanged || controlSourceChanged || periodChanged)

    state.controlSource = newControlSource
    state.activePeriodKey = newPeriod

    if (modeChanged && controlSourceChanged) {
        logInfo "Location Mode changed from '${previousMode}' to '${newMode}' AND Control Source changed from '${previousControlSource}' to '${newControlSource}' | (${decision.source})"
        setLocationMode(newMode)
    } else if (modeChanged) {
        logInfo "Changing Hubitat Location Mode from '${previousMode}' to '${newMode}' | Control Source remains '${newControlSource}' (${decision.source})"
        setLocationMode(newMode)
    } else if (controlSourceChanged) {
        logInfo "Location Mode remains '${newMode}', but Control Source changed from '${previousControlSource}' to '${newControlSource}' | (${decision.source})"
    } else if (periodChanged) {
        logInfo "Location Mode '${newMode}' unchanged, but Schedule Period transitioned from '${previousPeriod}' to '${newPeriod}' | (${decision.source})"
    } else if (decision.isButtonTrigger == true) {
        logInfo "Resynchronize button pressed: Mode remains '${newMode}' and Control Source remains '${newControlSource}'. No state change required."
    } else {
        logTrace "State evaluation completed: Location Mode remains '${newMode}' and Control Source remains '${newControlSource}' | (${decision.source})"
    }

    updatePresentation([targetMode: newMode, controlSource: newControlSource])
    return true
}

/* =========================================================================================
   OUTPUT SYNCHRONIZATION WITH COMMIT GATE
   ========================================================================================= */

private void syncOutputs(Map decision) {
    String targetMode = decision.targetMode
    String periodKey = decision.periodKey
    String controlSource = decision.controlSource
    Boolean isSleeping = (decision.isSleeping == true)
    Boolean isStartupSync = (decision.isStartupSync == true)

    logTrace "=== syncOutputs Execution Sequence Initiated ==="
    logTrace "Parameters -> TargetMode: '${targetMode}' | PeriodKey: '${periodKey}' | Control Source: '${controlSource}' | Trigger: '${decision.evaluationTrigger}' | IsSleeping: ${isSleeping} | IsStartupSync: ${isStartupSync}"

    // STEP 1: PHYSICAL & VIRTUAL SWITCH SYNCHRONIZATION
    logTrace "syncOutputs [Step 1/4]: Synchronizing Presence, Sleep, and Alexa switches..."
    if (targetMode == "Away") {
        syncSwitch(homeSwitch, "off")
        syncSwitch(awaySwitch, "on")
        syncSwitch(alexaPresenceSwitch, "off")
    } else {
        syncSwitch(homeSwitch, "on")
        syncSwitch(awaySwitch, "off")
        syncSwitch(alexaPresenceSwitch, "on")
    }

    if (isSleeping) {
        syncSwitch(awakeSwitch, "off")
        syncSwitch(sleepSwitch, "on")
        syncSwitch(alexaAwakeSwitch, "off")
    } else if (targetMode != "Away") {
        syncSwitch(awakeSwitch, "on")
        syncSwitch(sleepSwitch, "off")
        syncSwitch(alexaAwakeSwitch, "on")
    }

    updateVirtualModeSwitches(periodKey)

    // STEP 2: NOTIFICATIONS & DASHBOARD TILE OUTPUTS
    logTrace "syncOutputs [Step 2/4]: Processing status tile update and push notifications..."
    updateStatusTileDevice(decision)

    Boolean modeChanged = (decision.modeChanged == true)
    Boolean controlSourceChanged = (decision.controlSourceChanged == true)

    if (isStartupSync) {
        dispatchTileNotification(decision, "Reboot", isSleeping)
    } else if (modeChanged || controlSourceChanged) {
        dispatchTileNotification(decision, controlSource, isSleeping)
    } else if (decision.isRecheck == true) {
        dispatchTileNotification(decision, "RecheckNoChange", isSleeping)
    } else {
        dispatchTileNotification(decision, controlSource, isSleeping)
    }

    // STEP 3: LOCATION HSM EVENT DISPATCH
    logTrace "syncOutputs [Step 3/4]: Evaluating HSM state synchronization..."
    if (targetMode == "Away") {
        syncHsmState("armedAway", "armAway", controlSource)
    } else {
        Boolean isNight = isNightWindow()
        Boolean isNightAndSleeping = (isSleeping && isNight)

        if (isSleeping && !isNight) {
            logInfo "HSM not arming: Sleeping is active, but Solar Night is not."
        }
        
        String expectedHsmStatus = isNightAndSleeping ? "armedNight" : "disarmed"
        String hsmCmd = isNightAndSleeping ? "armNight" : "disarm"

        logTrace "HSM Target Calculation -> Mode: '${targetMode}' | Period: '${periodKey}' | IsSleeping: ${isSleeping} | IsNightWindow: ${isNight} | Calculated Target: '${expectedHsmStatus}' (${hsmCmd})"
        syncHsmState(expectedHsmStatus, hsmCmd, controlSource)
    }

    // STEP 4: DELAYED OUTPUT VERIFICATION. Snapshot commit occurs only after readback succeeds.
    state.pendingGroundTruthVerification = [decision: decision, attempt: 0]
    runIn(3, "verifyGroundTruthOutputs", [overwrite: true])
    logTrace "syncOutputs [Step 4/4]: Output verification scheduled; no Ground Truth snapshot committed yet."
    logTrace "=== syncOutputs Execution Sequence Completed (verification pending) ==="
}

private Map expectedOutputStates(Map decision) {
    String targetMode = decision.targetMode?.toString()
    String periodKey = decision.periodKey?.toString()
    Boolean isSleeping = (decision.isSleeping == true)
    Map expected = [
        homeSwitch: (targetMode == "Away" ? "off" : "on"),
        awaySwitch: (targetMode == "Away" ? "on" : "off"),
        alexaPresenceSwitch: (targetMode == "Away" ? "off" : "on")
    ]
    if (targetMode != "Away") {
        expected.awakeSwitch = (isSleeping ? "off" : "on")
        expected.sleepSwitch = (isSleeping ? "on" : "off")
        expected.alexaAwakeSwitch = (isSleeping ? "off" : "on")
    }
    [
        weeHours: vSwitchWeeHours, earlyMorning: vSwitchEarlyMorning, morning: vSwitchMorning,
        day: vSwitchDay, evening: vSwitchEvening, lateEvening: vSwitchLateEvening
    ].each { key, dev -> if (dev) expected["period:${key}"] = (periodKey == key ? "on" : "off") }
    return expected
}

private Map getOutputDeviceMap() {
    return [homeSwitch: homeSwitch, awaySwitch: awaySwitch, awakeSwitch: awakeSwitch, sleepSwitch: sleepSwitch,
            alexaPresenceSwitch: alexaPresenceSwitch, alexaAwakeSwitch: alexaAwakeSwitch,
            "period:weeHours": vSwitchWeeHours, "period:earlyMorning": vSwitchEarlyMorning,
            "period:morning": vSwitchMorning, "period:day": vSwitchDay,
            "period:evening": vSwitchEvening, "period:lateEvening": vSwitchLateEvening]
}

private Map captureGroundTruthReadback(Map decision) {
    Map devices = getOutputDeviceMap()
    Map expected = expectedOutputStates(decision)
    Map observed = [:]
    Map mismatches = [:]

    // Read each configured output once. These exact values are used both for
    // comparison and for the eventual snapshot; do not reread during commit.
    devices.each { key, dev ->
        if (dev) {
            String actual = dev.currentValue("switch")?.toString()
            observed[key] = actual
            if (expected.containsKey(key) && actual != expected[key]) {
                mismatches[key] = [target: expected[key], actual: actual]
            }
            if (!actual || !(actual in ["on", "off"])) {
                mismatches[key] = [target: expected.containsKey(key) ? expected[key] : "valid switch state", actual: actual]
            }
        } else {
            observed[key] = "none"
        }
    }
    return [observed: observed, mismatches: mismatches, expected: expected]
}

def verifyGroundTruthOutputs() {
    Map pending = state.pendingGroundTruthVerification ?: [:]
    Map decision = pending.decision ?: [:]
    if (!decision) { logWarn "Ground Truth verification skipped: no pending decision found."; return }

    Map readback = captureGroundTruthReadback(decision)
    Map mismatches = readback.mismatches ?: [:]
    if (!mismatches.isEmpty()) {
        int attempt = (pending.attempt ?: 0) as int
        logWarn "GROUND TRUTH OUTPUT VERIFICATION FAILED (attempt ${attempt + 1}/2): ${mismatches.collect { k,v -> "${k}=${v.actual ?: 'null'} (expected ${v.target})" }.join(', ')}"
        if (attempt < 1) {
            Map devices = getOutputDeviceMap()
            mismatches.each { key, item ->
                def dev = devices[key]
                if (dev && item.target in ["on", "off"]) syncSwitch(dev, item.target)
            }
            state.pendingGroundTruthVerification = [decision: decision, attempt: attempt + 1]
            runIn(3, "verifyGroundTruthOutputs", [overwrite: true])
        } else {
            state.pendingGroundTruthVerification = null
            logError "GROUND TRUTH NOT COMMITTED: output readback is invalid or inconsistent after retry. Last verified snapshot preserved."
            if (decision.isStartupSync == true) failStartupRecovery("Startup output verification failed after retry: ${mismatches}")
        }
        return
    }

    if (commitGroundTruthSnapshot(decision, readback.observed)) {
        state.pendingGroundTruthVerification = null
        logInfo "GROUND TRUTH VERIFIED: all configured managed outputs match the calculated target state; snapshot captured from verified readback."
        if (decision.isStartupSync == true) completeStartupRecovery()
    } else {
        state.pendingGroundTruthVerification = null
        logError "GROUND TRUTH NOT COMMITTED: final readback validation failed. Last verified snapshot preserved."
        if (decision.isStartupSync == true) failStartupRecovery("Startup final readback validation failed; previous verified snapshot preserved.")
    }
}

private Boolean commitGroundTruthSnapshot(Map decision, Map observed) {
    if (state.startupSnapshotLock == true) {
        Boolean allowed = decision?.isStartupSync == true &&
            state.startupRecoveryActive == true &&
            decision.startupRecoveryCycleId?.toString() &&
            decision.startupRecoveryCycleId.toString() == state.startupRecoveryCycleId?.toString()
        if (!allowed) {
            logWarn "Ground Truth commit BLOCKED by snapshot lock. Trigger '${decision?.evaluationTrigger ?: 'unknown'}', cycle '${state.startupRecoveryCycleId ?: 'none'}'."
            return false
        }
    }
    if (!observed) {
        logError "Ground Truth commit refused: no verified device readback was supplied."
        return false
    }

    // Revalidate the captured readback against the exact decision before writing state.
    Map expected = expectedOutputStates(decision)
    List<String> invalid = []
    expected.each { key, target ->
        String actual = observed[key]?.toString()
        if (actual != target) invalid << "${key}=${actual ?: 'null'} (expected ${target})"
    }
    ["homeSwitch", "awaySwitch", "alexaPresenceSwitch"].each { key ->
        if (getOutputDeviceMap()[key] && !(observed[key] in ["on", "off"])) invalid << "${key}=invalid"
    }
    if (awakeSwitch && !(observed.awakeSwitch in ["on", "off"])) invalid << "awakeSwitch=invalid"
    if (sleepSwitch && !(observed.sleepSwitch in ["on", "off"])) invalid << "sleepSwitch=invalid"
    if (alexaAwakeSwitch && !(observed.alexaAwakeSwitch in ["on", "off"])) invalid << "alexaAwakeSwitch=invalid"
    if (!invalid.isEmpty()) {
        logError "Ground Truth commit refused; readback no longer satisfies verification: ${invalid.join(', ')}"
        return false
    }

    String timeStampStr = new Date().format("yyyy-MM-dd hh:mm:ss a", location.timeZone ?: TimeZone.getDefault())
    Map periodSwitchStates = [
        weeHours: observed["period:weeHours"] ?: "none",
        earlyMorning: observed["period:earlyMorning"] ?: "none",
        morning: observed["period:morning"] ?: "none",
        day: observed["period:day"] ?: "none",
        evening: observed["period:evening"] ?: "none",
        lateEvening: observed["period:lateEvening"] ?: "none"
    ]

    String homeState = homeSwitch ? observed.homeSwitch?.toString() : null
    String awakeState = awakeSwitch ? observed.awakeSwitch?.toString() : null
    Map snapshot = [
        mode: decision.targetMode ?: location.mode,
        controlSource: decision.controlSource ?: state.controlSource ?: "Scheduled",
        periodKey: decision.periodKey ?: state.activePeriodKey ?: "none",
        // These booleans describe actual verified device readings, not desired-state assumptions.
        isHome: homeState != null ? (homeState == "on") : null,
        isAwake: awakeState != null ? (awakeState == "on") : null,
        homeSwitch: homeSwitch ? homeState : "none",
        awaySwitch: awaySwitch ? observed.awaySwitch : "none",
        awakeSwitch: awakeSwitch ? awakeState : "none",
        sleepSwitch: sleepSwitch ? observed.sleepSwitch : "none",
        alexaPresenceSwitch: alexaPresenceSwitch ? observed.alexaPresenceSwitch : "none",
        alexaAwakeSwitch: alexaAwakeSwitch ? observed.alexaAwakeSwitch : "none",
        periodSwitches: periodSwitchStates,
        timestamp: timeStampStr,
        verified: true
    ]
    state.lastKnownGroundTruth = snapshot
    if (state.startupSnapshotLock != true) state.protectedGroundTruthSnapshot = deepCopyGroundTruth(snapshot)
    logTrace "VERIFIED AUTHORITATIVE GROUND TRUTH COMMITTED FROM DEVICE READBACK -> ${snapshot}"
    return true
}

private void updateStatusTileDevice(Map decision) {
    if (!statusTileDevice) {
        logTrace "updateStatusTileDevice: No status tile device configured. Skipping tile command."
        return
    }

    String modeVal = decision.targetMode ?: location.mode
    String controlSourceVal = decision.controlSource ?: state.controlSource
    String timeStr = new Date().format("hh:mm:ss a", location.timeZone ?: TimeZone.getDefault())
    
    Boolean isHsmManaged = getSettingBool("manageHSM", true)
    String rawHsmStatus = isHsmManaged ? (location.hsmStatus ?: "disarmed") : "N/A"
    String formattedHsm = rawHsmStatus
    switch (rawHsmStatus) {
        case "armedAway":   formattedHsm = "Armed Away"; break
        case "armedHome":   formattedHsm = "Armed Home"; break
        case "armedNight":  formattedHsm = "Armed Night"; break
        case "disarmed":    formattedHsm = "Disarmed"; break
        case "allDisarmed": formattedHsm = "All Disarmed"; break
    }

    Map extendedMetadata = [
        prevMode: decision.previousModeAtStart ?: "Unknown",
        prevControlSource: decision.previousControlSourceAtStart ?: "Unknown",
        evaluationTrigger: decision.evaluationTrigger ?: decision.source ?: "Internal Pipeline",
        periodKey: decision.periodKey ?: "none",
        isSleeping: (decision.isSleeping == true).toString(),
        txId: decision.txId ?: "tx_unknown",
        source: decision.source ?: "Internal Pipeline"
    ]

    logTrace "updateStatusTileDevice -> Updating '${statusTileDevice.displayName}' | Mode: '${modeVal}' | Control Source: '${controlSourceVal}' | Trigger: '${extendedMetadata.evaluationTrigger}' | HSM: '${formattedHsm}' | Time: '${timeStr}'"

    try {
        if (statusTileDevice.hasCommand("setStatus")) {
            logTrace "Calling setStatus() on tile device with extended metadata payload..."
            try {
                statusTileDevice.setStatus(modeVal, controlSourceVal, timeStr, formattedHsm, extendedMetadata)
            } catch (MissingMethodException e1) {
                try {
                    statusTileDevice.setStatus(modeVal, controlSourceVal, timeStr, formattedHsm)
                } catch (MissingMethodException e2) {
                    String compositeTimeHsm = "${timeStr} | HSM: ${formattedHsm}"
                    statusTileDevice.setStatus(modeVal, controlSourceVal, compositeTimeHsm)
                }
            }
        } else {
            logTrace "Tile device missing setStatus(). Falling back to discrete attribute setters..."
            if (statusTileDevice.hasCommand("setActiveMode")) statusTileDevice.setActiveMode(modeVal)
            if (statusTileDevice.hasCommand("setControlSource")) statusTileDevice.setControlSource(controlSourceVal)
            if (statusTileDevice.hasCommand("setActiveReason")) statusTileDevice.setActiveReason(controlSourceVal)
            if (statusTileDevice.hasCommand("setLastTransitionTime")) statusTileDevice.setLastTransitionTime("${timeStr} (HSM: ${formattedHsm})")
            if (statusTileDevice.hasCommand("setHsmStatus")) statusTileDevice.setHsmStatus(formattedHsm)
        }
        logDebug "Native Status Tile Device '${statusTileDevice.displayName}' update command completed successfully."
    } catch (Exception e) {
        logWarn "Failed to update Status Tile Device '${statusTileDevice?.displayName}': ${e.message}"
    }
}

/* =========================================================================================
   DETERMINISTIC SINGLE-ACK TOKEN REGISTER ENGINE (BIDIRECTIONAL & AUTHORITATIVE DEVICES)
   ========================================================================================= */

private void registerExpectedAck(String deviceId, String expectedValue) {
    if (!deviceId) return
    long expirationMs = now() + 10000L
    pendingAckTokens.put(deviceId.toString(), "${expectedValue}:${expirationMs}")
}

private boolean consumeExpectedAck(def evt) {
    if (evt == null) return false
    def rawDevId = evt.deviceId ?: evt.device?.id
    if (!rawDevId) return false
    
    String devId = rawDevId.toString()
    String actualVal = evt.value?.toString()
    String tokenData = pendingAckTokens.get(devId)

    if (tokenData != null) {
        int delimIdx = tokenData.indexOf(":")
        String expectedVal = delimIdx > 0 ? tokenData.substring(0, delimIdx) : tokenData
        long expiresMs = delimIdx > 0 ? parseLongSafely(tokenData.substring(delimIdx + 1), 0L) : 0L
        long currentMs = now()

        if (currentMs <= expiresMs) {
            if (expectedVal == actualVal) {
                pendingAckTokens.remove(devId)
                logTrace "SINGLE-ACK CONSUMED: Confirmed internal output sync for '${evt.device?.displayName}' [${devId}:${actualVal}]"
                return true
            }
        } else {
            pendingAckTokens.remove(devId)
            logDebug "HOUSEKEEPING EVICTION: Retired expired acknowledgment token for '${evt.device?.displayName}' [${devId}]"
        }
    }
    return false
}

private void purgePendingAckTokens() {
    if (pendingAckTokens != null) {
        pendingAckTokens.clear()
        logTrace "SINGLE-ACK ENGINE: Purged in-memory pending acknowledgment register following lifecycle reset."
    }
}

private void syncSwitch(def device, String targetState) {
    if (device != null && device.hasCommand(targetState)) {
        if (device.currentValue("switch") != targetState) {
            String devId = device.id.toString()
            registerExpectedAck(devId, targetState)

            logTrace "Syncing Output Device '${device.displayName}' [ID: ${devId} | Target: ${targetState.toUpperCase()}]"
            device."${targetState}"()
        }
    }
}

private void updateVirtualModeSwitches(String activePeriodKey) {
    List<Map> periodSwitchList = [
        [key: "weeHours",     vSwitch: vSwitchWeeHours],
        [key: "earlyMorning", vSwitch: vSwitchEarlyMorning],
        [key: "morning",      vSwitch: vSwitchMorning],
        [key: "day",          vSwitch: vSwitchDay],
        [key: "evening",      vSwitch: vSwitchEvening],
        [key: "lateEvening",  vSwitch: vSwitchLateEvening]
    ]

    periodSwitchList.each { entry ->
        def vSwitch = entry.vSwitch
        String periodKey = entry.key
        
        if (vSwitch) {
            String targetState = (activePeriodKey != null && periodKey == activePeriodKey) ? "on" : "off"
            syncSwitch(vSwitch, targetState)
        }
    }
}

private String getModeColor(String modeVal) {
    switch (modeVal) {
        case "Morning":  return "#F1C40F"
        case "Day":      return "#00FF66"
        case "Evening":  return "#E67E22"
        case "Night":    return "#9B59B6"
        case "Sleeping": return "#00FFFF"
        case "Away":     return "#E74C3C"
        default:         return "#1ABC9C"
    }
}

private String getControlSourceColor(String controlSourceVal) {
    switch (controlSourceVal) {
        case "Scheduled": return "#00FFFF"
        case "Voice":     return "#FF8C00"
        case "Presence":  return "#00FF66"
        case "Override":  return "#FF007F"
        case "Reboot":    return "#BB86FC"
        default:          return "#BDC3C7"
    }
}

private void dispatchTileNotification(Map decision, String overrideSourceVal = null, Boolean isSleepingState = false) {
    if (!notificationDevice && !notificationDeviceMobile && !speechDevice) return

    Boolean isSaveEvent = (decision.isSaveEvent == true)

    if (!getSettingBool("enableNotifications", true)) return

    String modeVal = decision.targetMode
    String controlSourceVal = overrideSourceVal ?: decision.controlSource
    Boolean modeChanged = (decision.modeChanged == true)
    Boolean controlSourceChanged = (decision.controlSourceChanged == true)
    Boolean isButtonTrigger = (decision.isButtonTrigger == true)

    if (controlSourceVal != "RecheckNoChange" && controlSourceVal != "Reboot" && state.lastNotifiedMode == modeVal && !controlSourceChanged && !isButtonTrigger && !isSaveEvent) {
        logTrace "Notification suppressed: Mode '${modeVal}' and Control Source '${controlSourceVal}' completely unchanged."
        return
    }

    Boolean masterPushAllowed = getSettingBool("masterEnablePush", true)
    Boolean masterPushMobileAllowed = getSettingBool("masterEnablePushMobile", true)
    Boolean masterAudioAllowed = getSettingBool("masterEnableAudio", true)

    Boolean triggerPushEnabled = false
    Boolean triggerPushMobileEnabled = false
    Boolean triggerAudioEnabled = false

    if (controlSourceVal != "Reboot" && !modeChanged && controlSourceChanged) {
        triggerPushEnabled       = getSettingBool("pushSourceOnly", false)
        triggerPushMobileEnabled = getSettingBool("pushMobileSourceOnly", false)
        triggerAudioEnabled      = getSettingBool("audioSourceOnly", false)
    } else if (controlSourceVal != "Reboot" && modeChanged && !controlSourceChanged) {
        triggerPushEnabled       = getSettingBool("pushModeOnly", false)
        triggerPushMobileEnabled = getSettingBool("pushMobileModeOnly", false)
        triggerAudioEnabled      = getSettingBool("audioModeOnly", false)
    } else {
        switch (controlSourceVal) {
            case "Scheduled":
                triggerPushEnabled       = getSettingBool("pushScheduled", false)
                triggerPushMobileEnabled = getSettingBool("pushMobileScheduled", false)
                triggerAudioEnabled      = getSettingBool("audioScheduled", false)
                break
            case "Voice":
                triggerPushEnabled       = getSettingBool("pushVoice", false)
                triggerPushMobileEnabled = getSettingBool("pushMobileVoice", false)
                triggerAudioEnabled      = getSettingBool("audioVoice", false)
                break
            case "Presence":
                triggerPushEnabled       = getSettingBool("pushPresence", false)
                triggerPushMobileEnabled = getSettingBool("pushMobilePresence", false)
                triggerAudioEnabled      = getSettingBool("audioPresence", false)
                break
            case "Override":
                triggerPushEnabled       = getSettingBool("pushOverride", false)
                triggerPushMobileEnabled = getSettingBool("pushMobileOverride", false)
                triggerAudioEnabled      = getSettingBool("audioOverride", false)
                break
            case "HSM":
                triggerPushEnabled       = getSettingBool("pushHsm", false)
                triggerPushMobileEnabled = getSettingBool("pushMobileHsm", false)
                triggerAudioEnabled      = getSettingBool("audioHsm", false)
                break
            case "Reboot":
                triggerPushEnabled       = getSettingBool("pushReboot", false)
                triggerPushMobileEnabled = getSettingBool("pushMobileReboot", false)
                triggerAudioEnabled      = getSettingBool("audioReboot", false)
                break
            case "RecheckNoChange":
                triggerPushEnabled       = getSettingBool("pushRecheckNoChange", false)
                triggerPushMobileEnabled = getSettingBool("pushMobileRecheckNoChange", false)
                triggerAudioEnabled      = getSettingBool("audioRecheckNoChange", false)
                break
            default:
                triggerPushEnabled       = false
                triggerPushMobileEnabled = false
                triggerAudioEnabled      = false
                break
        }
    }

    String template = null

    if (controlSourceVal != "Reboot" && !modeChanged && controlSourceChanged) {
        template = settings.templateSourceOnly ?: "Control Source updated to %controlSource% (Mode remains %mode% at %time%)"
    } else if (controlSourceVal != "Reboot" && modeChanged && !controlSourceChanged) {
        template = settings.templateModeOnly ?: "Mode changed to %mode% (Control Source remains %controlSource% at %time%)"
    } else {
        switch (controlSourceVal) {
            case "Scheduled":   
                template = settings.templateScheduled ?: "Mode scheduled transition: %mode% (from %prevMode% at %time%)"
                break
            case "Voice":    
                template = settings.templateVoice ?: "Voice command changed mode to %mode% (Control Source: %controlSource% at %time%)"
                break
            case "Presence": 
                template = settings.templatePresence ?: "Presence update changed mode to %mode% (was %prevMode% at %time%)"
                break
            case "Override": 
                template = settings.templateOverride ?: "Manual Override activated: Mode set to %mode% (Control Source: %controlSource% at %time%)"
                break
            case "HSM":
                template = settings.templateHsm ?: "HSM security status updated to %hsmStatus% (Mode: %mode% at %time%)"
                break
            case "Reboot":
                template = settings.templateReboot ?: "System restarted following hub boot. Mode synchronized to %mode% (Control Source: %controlSource% at %time%)"
                break
            case "RecheckNoChange":
                template = settings.templateRecheckNoChange ?: "State recheck completed: Still in %mode% (%controlSource%) at %time%"
                break
            default:         
                template = "Location Mode changed to %mode% (Control Source: %controlSource% at %time%)"
                break
        }
    }

    Boolean allowStandardPush = masterPushAllowed && (triggerPushEnabled || isButtonTrigger || isSaveEvent)
    Boolean allowMobilePush = masterPushMobileAllowed && (triggerPushMobileEnabled || isButtonTrigger || isSaveEvent)
    Boolean allowAudio = masterAudioAllowed && (triggerAudioEnabled || isButtonTrigger || isSaveEvent)

    if (!allowStandardPush && !allowMobilePush && !allowAudio && !isButtonTrigger && !isSaveEvent) {
        logTrace "Notification suppressed: Push and Audio outputs disabled by trigger or master settings for '${controlSourceVal}'."
        return
    }

    String timeStr = new Date().format("hh:mm a", location.timeZone ?: TimeZone.getDefault())
    String rawMode = modeVal ?: "Unknown"
    String rawPrevMode = decision.previousModeAtStart ?: "Unknown"
    String rawSource = (controlSourceVal == "RecheckNoChange") ? decision.controlSource : controlSourceVal
    String rawPrevSource = decision.previousControlSourceAtStart ?: "Unknown"
    String rawTrigger = decision.evaluationTrigger ?: decision.source ?: "Internal Pipeline"
    String rawHsm = location.hsmStatus ?: "disarmed"

    if (controlSourceVal != "RecheckNoChange") state.lastNotifiedMode = rawMode

    if (notificationDevice && allowStandardPush) {
        String pushFormat = settings.notificationFormat ?: "plain"
        Boolean useHtmlPush = (pushFormat == "html")

        String formattedMode = useHtmlPush ? "<span style='color:${getModeColor(rawMode)}; font-weight:bold;'>${rawMode}</span>" : rawMode
        String formattedPrevMode = useHtmlPush ? "<span style='color:${getModeColor(rawPrevMode)}; font-weight:bold;'>${rawPrevMode}</span>" : rawPrevMode
        String formattedSource = useHtmlPush ? "<span style='color:${getControlSourceColor(rawSource)}; font-weight:bold;'>${rawSource}</span>" : rawSource
        String formattedPrevSource = useHtmlPush ? "<span style='color:${getControlSourceColor(rawPrevSource)}; font-weight:bold;'>${rawPrevSource}</span>" : rawPrevSource

        String pushMsg = isSaveEvent ? "Mode Manager settings changed and saved." : template
            .replace("%mode%", formattedMode)
            .replace("%controlSource%", formattedSource)
            .replace("%hsmStatus%", rawHsm)
            .replace("%trigger%", rawTrigger)
            .replace("%prevMode%", formattedPrevMode)
            .replace("%prevControlSource%", formattedPrevSource)
            .replace("%time%", timeStr)

        if (useHtmlPush) pushMsg = "<span>${pushMsg}</span>"

        notificationDevice.each { dev -> 
            logTrace "Sending standard push notification to '${dev.displayName}'"
            dev.deviceNotification(pushMsg) 
        }
    }

    if (notificationDeviceMobile && allowMobilePush) {
        String pushFormatMobile = settings.notificationFormatMobile ?: "plain"
        Boolean useHtmlPushMobile = (pushFormatMobile == "html")

        String formattedModeM = useHtmlPushMobile ? "<span style='color:${getModeColor(rawMode)}; font-weight:bold;'>${rawMode}</span>" : rawMode
        String formattedPrevModeM = useHtmlPushMobile ? "<span style='color:${getModeColor(rawPrevMode)}; font-weight:bold;'>${rawPrevMode}</span>" : rawPrevMode
        String formattedSourceM = useHtmlPushMobile ? "<span style='color:${getControlSourceColor(rawSource)}; font-weight:bold;'>${rawSource}</span>" : rawSource
        String formattedPrevSourceM = useHtmlPushMobile ? "<span style='color:${getControlSourceColor(rawPrevSource)}; font-weight:bold;'>${rawPrevSource}</span>" : rawPrevSource

        String pushMsgMobile = isSaveEvent ? "Mode Manager settings changed and saved." : template
            .replace("%mode%", formattedModeM)
            .replace("%controlSource%", formattedSourceM)
            .replace("%hsmStatus%", rawHsm)
            .replace("%trigger%", rawTrigger)
            .replace("%prevMode%", formattedPrevModeM)
            .replace("%prevControlSource%", formattedPrevSourceM)
            .replace("%time%", timeStr)

        if (useHtmlPushMobile) pushMsgMobile = "<span>${pushMsgMobile}</span>"

        notificationDeviceMobile.each { dev -> 
            logTrace "Sending mobile push notification to '${dev.displayName}'"
            dev.deviceNotification(pushMsgMobile) 
        }
    }

    if (speechDevice && allowAudio) {
        Boolean isSleeping = (isSleepingState == true)
        Boolean suppressUnchangedButtonAudio = (isButtonTrigger && !modeChanged && !controlSourceChanged)
        
        if (isSleeping && getSettingBool("suppressAudioWhenSleeping", true)) {
            logTrace "Audio notification suppressed because system target state is Sleeping."
        } else if (suppressUnchangedButtonAudio) {
            logTrace "Audio speech notification suppressed: Resynchronize button pressed with no mode or control source change."
        } else {
            String plainSpeechMsg = isSaveEvent ? "Mode Manager settings changed and saved." : template
                .replace("%mode%", rawMode)
                .replace("%controlSource%", rawSource)
                .replace("%hsmStatus%", rawHsm)
                .replace("%trigger%", rawTrigger)
                .replace("%prevMode%", rawPrevMode)
                .replace("%prevControlSource%", rawPrevSource)
                .replace("%time%", timeStr)
                .replaceAll("<[^>]*>", "")

            speechDevice.each { dev -> 
                logTrace "Sending audio speech notification to '${dev.displayName}'"
                dev.speak(plainSpeechMsg) 
            }
        }
    }
}

private void updatePresentation(Map decision) {
    updateAppLabel(decision.targetMode ?: location.mode, decision.controlSource ?: state.controlSource)
}

private void updateAppLabel(String currentMode = null, String controlSource = null) {
    Boolean showVersion       = getSettingBool("showVersionInLabel", true)
    Boolean showMode          = getSettingBool("showModeInLabel", true)
    Boolean showControlSource = getSettingBool("showControlSourceInLabel", true)

    String baseLabel = "Mode Manager Advanced"
    if (showVersion) baseLabel += " v${version()}"

    String displayMode = currentMode ?: location.mode ?: "Unknown"
    String currentSource = controlSource ?: state.controlSource ?: "Scheduled"

    List<String> badgeParts = []
    if (showMode) badgeParts.add("<span style='color:green; font-weight:bold;'>${displayMode}</span>")
    if (showControlSource) badgeParts.add("(${currentSource})")

    String formattedLabel = baseLabel
    if (!badgeParts.isEmpty()) formattedLabel += " - [" + badgeParts.join(" ") + "]"
    
    if (app.label != formattedLabel) {
        app.updateLabel(formattedLabel)
    }
}

private boolean consumeVoiceMarker() {
    long expires = parseLongSafely(atomicState.alexaVoiceMarkerExpires, 0L)
    long currentMs = now()
    
    if (expires > 0L && currentMs <= expires) {
        logTrace "Alexa Voice Source Marker verified successfully (${expires - currentMs}ms remaining in routine burst window)."
        return true
    } else if (expires > 0L) {
        atomicState.alexaVoiceMarkerExpires = 0L
    }
    return false
}

/* =========================================================================================
   EVENT HANDLERS & SIMULATION ENGINE WITH BOOT GUARD SUPPRESSION
   ========================================================================================= */

def appButtonHandler(btn) {
    String btnName = "${btn}".toString()
    if (isTriggerDebounced("btn_${btnName}", 2000L)) return

    if (btnName == "btnResetStartupRecoveryStatus") {
        resetStartupRecoveryStatusOnly()
        return
    }
    if (btnName == "btnRetryStartupRecovery") {
        retryStartupRecovery()
        return
    }
    if (state.isStartupPending == true && btnName != "btnRestoreGroundTruth") {
        logWarn "UI action '${btnName}' ignored while startup recovery is active."
        return
    }

    if (btnName == "btnTrigger") {
        recheckState("Manual UI Button ('Resynchronize System & Reset Active Mode')", true)
    } else if (btnName == "btnRestoreGroundTruth") {
        logInfo "Manual UI button pressed: Restoring persisted Ground Truth and reconciling outputs..."
        if (restorePersistedGroundTruth()) {
            if (state.isStartupPending == true) startupRecheckHandler()
            else recheckState("Manual UI Button (Restore Logical Ground Truth & Reconcile Outputs)", true)
        } else {
            logError "Manual Ground Truth restoration refused; snapshot is missing, unverified, or incomplete."
        }
    } else if (btnName == "btnForceTestEvaluation") {
        executeForcedTestEvaluation()
    }
}

def updateSwitchHandler(evt) {
    if (state.isInitializing == true) {
        logTrace "updateSwitchHandler: Event suppressed during boot initialization guard."
        return
    }
    String devName = evt.device?.displayName ?: "Trigger Switch"
    String devId = evt.deviceId ? "${evt.deviceId}" : (evt.device ? "${evt.device.id}" : "unknown")
    if (isTriggerDebounced("switch_${devId}", 2000L)) return

    recheckState("Trigger Switch '${devName}'")
}

def updateButtonHandler(evt) {
    if (state.isInitializing == true) {
        logTrace "updateButtonHandler: Event suppressed during boot initialization guard."
        return
    }
    String devName = evt.device?.displayName ?: "Trigger Button"
    String devId = evt.deviceId ? "${evt.deviceId}" : (evt.device ? "${evt.device.id}" : "unknown")
    if (isTriggerDebounced("button_${devId}_${evt.value}", 2000L)) return

    recheckState("Trigger Button '${devName}' (Button #${evt.value})")
}

def presenceHandler(evt) {
    if (state.isInitializing == true) {
        logTrace "presenceHandler: Event suppressed during boot initialization guard."
        return
    }
    logInfo "Master presence sensor '${evt.device?.displayName}' changed to '${evt.value}'"
    processStatePipeline([
        controlSource: "Presence", 
        evaluationTrigger: "Presence Sensor '${evt.device?.displayName}' (${evt.value})", 
        presenceValue: evt.value, 
        source: "Master Presence Sensor"
    ])
}

def homeSwitchHandler(evt) {
    if (state.isInitializing == true) {
        logTrace "homeSwitchHandler: Event suppressed during boot initialization guard."
        return
    }
    if (consumeExpectedAck(evt)) return
    logInfo "Home switch '${evt.device?.displayName}' changed to '${evt.value}'"
    String presenceVal = (evt.value == "on") ? "present" : "not present"
    processStatePipeline([
        controlSource: "Presence", 
        evaluationTrigger: "Home Switch '${evt.device?.displayName}' (${evt.value})", 
        presenceValue: presenceVal, 
        source: "Home Switch"
    ])
}

def awaySwitchHandler(evt) {
    if (state.isInitializing == true) {
        logTrace "awaySwitchHandler: Event suppressed during boot initialization guard."
        return
    }
    if (consumeExpectedAck(evt)) return
    logInfo "Away switch '${evt.device?.displayName}' changed to '${evt.value}'"
    String presenceVal = (evt.value == "off") ? "present" : "not present"
    processStatePipeline([
        controlSource: "Presence", 
        evaluationTrigger: "Away Switch '${evt.device?.displayName}' (${evt.value})", 
        presenceValue: presenceVal, 
        source: "Away Switch"
    ])
}

def alexaPresenceSwitchHandler(evt) {
    if (state.isInitializing == true) {
        logTrace "alexaPresenceSwitchHandler: Event suppressed during boot initialization guard."
        return
    }
    if (consumeExpectedAck(evt)) return
    Boolean isVoiceSource = consumeVoiceMarker()
    String evalSource = isVoiceSource ? "Voice" : "Presence"
    String srcLabel = isVoiceSource ? 
        "Alexa Presence Switch '${evt.device?.displayName}' (${evt.value} via Alexa Voice Routine)" : 
        "Alexa Presence Switch '${evt.device?.displayName}' (${evt.value} via Dashboard/Manual)"

    logTrace "Alexa Presence Switch changed to '${evt.value}' (Voice Marker Active: ${isVoiceSource} | Control Source: '${evalSource}')"
    
    String targetMode = (evt.value == "on") ? (getActiveTimePeriodInfo()?.mode ?: location.mode) : "Away"
    String targetKey = (evt.value == "on") ? getActiveTimePeriodInfo()?.key : null
    
    processStatePipeline([
        controlSource: evalSource,
        evaluationTrigger: "Alexa Presence Switch '${evt.device?.displayName}' (${evt.value})",
        isVoiceAttributed: isVoiceSource,
        targetMode: targetMode,
        periodKey: targetKey,
        presenceValue: (evt.value == "on") ? "present" : "not present",
        source: srcLabel
    ])
}

def alexaVoiceMarkerSwitchHandler(evt) {
    if (state.isInitializing == true) {
        logTrace "alexaVoiceMarkerSwitchHandler: Event suppressed during boot initialization guard."
        return
    }
    if (evt.value == "on") {
        long currentMs = now()
        long expiresMs = currentMs + 2500L
        atomicState.alexaVoiceMarkerExpires = expiresMs
        logTrace "Alexa Voice Marker activated. Trigger window open for 2500ms."
        
        if (alexaVoiceMarkerSwitch && alexaVoiceMarkerSwitch.hasCommand("off")) {
            syncSwitch(alexaVoiceMarkerSwitch, "off")
        }
    }
}

def awakeSwitchHandler(evt) {
    if (state.isInitializing == true) {
        logTrace "awakeSwitchHandler: Event suppressed during boot initialization guard."
        return
    }
    if (consumeExpectedAck(evt)) return
    Boolean isVoiceSource = consumeVoiceMarker()
    Boolean isAwake = (evt.value == "on")
    String evalSource = isVoiceSource ? "Voice" : "Override"
    String srcLabel = isVoiceSource ? 
        "Awake Switch '${evt.device?.displayName}' (${evt.value} via Alexa Voice Routine)" : 
        "Awake Switch '${evt.device?.displayName}' (${evt.value} Manual/External)"

    logInfo "Awake switch '${evt.device?.displayName}' changed to '${evt.value}' (Voice Marker Active: ${isVoiceSource} | Attributed Control Source: '${evalSource}')"
    
    Map activePeriod = getActiveTimePeriodInfo()
    String targetMode = (!isAwake) ? (sleepMode?.toString() ?: "Sleeping") : (activePeriod?.mode ?: location.mode)
    String targetKey = (!isAwake) ? "sleeping" : activePeriod?.key
    
    processStatePipeline([
        controlSource: evalSource,
        evaluationTrigger: "Awake Switch '${evt.device?.displayName}' (${evt.value})",
        isVoiceAttributed: isVoiceSource,
        targetMode: targetMode,
        periodKey: targetKey,
        isAwakeRequested: isAwake,
        source: srcLabel
    ])
}

def alexaAwakeSwitchHandler(evt) {
    if (state.isInitializing == true) {
        logTrace "alexaAwakeSwitchHandler: Event suppressed during boot initialization guard."
        return
    }
    if (consumeExpectedAck(evt)) return
    if (isTriggerDebounced("alexaAwake_${evt.value}", 1500L)) return
    
    Boolean isVoiceSource = consumeVoiceMarker()
    Boolean isAwake = (evt.value == "on")
    String evalSource = isVoiceSource ? "Voice" : "Override"
    String srcLabel = isVoiceSource ? 
        "Alexa Awake Switch '${evt.device?.displayName}' (${evt.value} via Alexa Voice Routine)" : 
        "Alexa Awake Switch '${evt.device?.displayName}' (${evt.value} via Dashboard/Manual)"

    logTrace "Alexa Awake Switch changed to '${evt.value}' (Voice Marker Active: ${isVoiceSource} | Attributed Control Source: '${evalSource}')"
    
    if (!isAwake) {
        processStatePipeline([
            controlSource: evalSource,
            evaluationTrigger: "Alexa Awake Switch '${evt.device?.displayName}' (${evt.value})",
            isVoiceAttributed: isVoiceSource,
            targetMode: sleepMode?.toString() ?: "Sleeping",
            periodKey: "sleeping",
            isAwakeRequested: false,
            source: srcLabel
        ])
    } else {
        Map activePeriod = getActiveTimePeriodInfo()
        processStatePipeline([
            controlSource: evalSource,
            evaluationTrigger: "Alexa Awake Switch '${evt.device?.displayName}' (${evt.value})",
            isVoiceAttributed: isVoiceSource,
            targetMode: activePeriod?.mode ?: location.mode,
            periodKey: activePeriod?.key,
            isAwakeRequested: true,
            source: srcLabel
        ])
    }
}

def sleepSwitchHandler(evt) {
    logTrace "sleepSwitchHandler: Event ignored. Passive output indicator."
}

def vSwitchHandler(evt) {
    if (state.isInitializing == true) {
        logTrace "vSwitchHandler: Event suppressed during boot initialization guard."
        return
    }
    if (consumeExpectedAck(evt)) return
    if (evt.value != "on") return

    def rawDevId = evt.deviceId ?: evt.device?.id
    if (rawDevId == null) return
    String deviceId = "${rawDevId}".toString()

    if (isTriggerDebounced("vswitch_${deviceId}", 1000L)) return

    if ((sleepSwitch && "${sleepSwitch.id}".toString() == deviceId) || (awakeSwitch && "${awakeSwitch.id}".toString() == deviceId)) return

    Map<String, Map> switchIdToPeriodMap = [:]
    if (vSwitchWeeHours)     switchIdToPeriodMap["${vSwitchWeeHours.id}".toString()]     = [mode: weeHoursMode?.toString(),     key: "weeHours"]
    if (vSwitchEarlyMorning) switchIdToPeriodMap["${vSwitchEarlyMorning.id}".toString()] = [mode: earlyMorningMode?.toString(), key: "earlyMorning"]
    if (vSwitchMorning)      switchIdToPeriodMap["${vSwitchMorning.id}".toString()]      = [mode: morningMode?.toString(),      key: "morning"]
    if (vSwitchDay)          switchIdToPeriodMap["${vSwitchDay.id}".toString()]          = [mode: dayMode?.toString(),          key: "day"]
    if (vSwitchEvening)      switchIdToPeriodMap["${vSwitchEvening.id}".toString()]      = [mode: eveningMode?.toString(),      key: "evening"]
    if (vSwitchLateEvening)  switchIdToPeriodMap["${vSwitchLateEvening.id}".toString()]  = [mode: lateEveningMode?.toString(),  key: "lateEvening"]

    Map targetPeriod = switchIdToPeriodMap[deviceId]
    
    if (targetPeriod?.mode) {
        logInfo "Period virtual switch '${evt.device?.displayName}' toggled externally."
        processStatePipeline([
            controlSource: "Override",
            evaluationTrigger: "Period Switch '${evt.device?.displayName}'",
            targetMode: targetPeriod.mode,
            periodKey: targetPeriod.key,
            source: "Virtual Switch (${evt.device?.displayName})"
        ])
    }
}

def executeForcedTestEvaluation() {
    Boolean isHomeTarget = getSettingBool("testHome", true)
    Boolean isAwakeTarget = getSettingBool("testAwake", true)
    String forcedPeriodKey = settings.testPeriodKey ?: "day"
    String targetControlSource = settings.testControlSource ?: "Override"

    logInfo "Executing Forced Simulation -> Home: ${isHomeTarget} | Awake: ${isAwakeTarget} | Period: ${forcedPeriodKey} | Control Source: ${targetControlSource}"
    
    processStatePipeline([
        controlSource: targetControlSource,
        evaluationTrigger: "Simulation Panel (Forced Test)",
        simulatedHome: isHomeTarget,
        simulatedAwake: isAwakeTarget,
        simulatedPeriodKey: forcedPeriodKey,
        source: "Section 11 Simulation Control Panel",
        forceReleaseLock: true
    ])
}

Map getActiveTimePeriodInfo(String overrideKey = null) {
    List<Map> periods = [
        [key: "weeHours",     mode: weeHoursMode?.toString(),     start: getMinutesFromSetting(settings.timeWeeHours, 30)],
        [key: "earlyMorning", mode: earlyMorningMode?.toString(), start: getMinutesFromSetting(settings.timeEarlyMorning, 285)],
        [key: "morning",      mode: morningMode?.toString(),      start: getMinutesFromSetting(settings.timeMorning, 450)],
        [key: "day",          mode: dayMode?.toString(),          start: getMinutesFromSetting(settings.timeDay, 600)],
        [key: "evening",      mode: eveningMode?.toString(),      start: getMinutesFromSetting(settings.timeEvening, 1020)],
        [key: "lateEvening",  mode: lateEveningMode?.toString(),  start: getMinutesFromSetting(settings.timeLateEvening, 1290)]
    ]

    if (overrideKey != null) {
        Map match = periods.find { it.key == overrideKey }
        if (match) return match
    }

    periods.sort { it.start }

    int currentMinutes = timeToMinutes(new Date())
    Map activePeriod = null

    for (int i = periods.size() - 1; i >= 0; i--) {
        if (currentMinutes >= periods[i].start) {
            activePeriod = periods[i]
            break
        }
    }

    return activePeriod ?: periods.last()
}

private int getMinutesFromSetting(def timeInput, int defaultMinutes) {
    if (timeInput == null) return defaultMinutes
    return timeToMinutes(timeInput, defaultMinutes)
}

private int timeToMinutes(def timeInput, int defaultVal = 0) {
    if (timeInput == null) return defaultVal
    try {
        if (timeInput instanceof Date) {
            String formatted = timeInput.format("HH:mm", location.timeZone ?: TimeZone.getDefault())
            List<String> parts = formatted.split(":")
            return (parts[0].toInteger() * 60) + parts[1].toInteger()
        }
        
        String strVal = timeInput.toString().trim()
        
        if (strVal.contains("T")) {
            Date d = toDateTime(strVal)
            String formatted = d.format("HH:mm", location.timeZone ?: TimeZone.getDefault())
            List<String> parts = formatted.split(":")
            return (parts[0].toInteger() * 60) + parts[1].toInteger()
        } else if (strVal.contains(":")) {
            String lowerStr = strVal.toLowerCase()
            Boolean isPm = lowerStr.contains("pm")
            Boolean isAm = lowerStr.contains("am")

            String cleanStr = strVal.replaceAll("(?i)[^0-9:]", "")
            List<String> parts = cleanStr.split(":")
            
            if (parts.size() >= 2) {
                int hrs = parts[0].toInteger()
                int mins = parts[1].toInteger()

                if (isPm && hrs < 12) hrs += 12
                if (isAm && hrs == 12) hrs = 0

                return (hrs * 60) + mins
            }
        }
    } catch (Exception e) {
        logWarn "timeToMinutes failed to parse '${timeInput}': ${e.message}"
    }
    return defaultVal
}

// Auto-Disable Debug Routine
void disableDebugLogging() {
    if (getSettingBool("logDebugEnable", false)) {
        logWarn "30 minutes have elapsed. Automatically disabling debug logging."
        app.updateSetting("logDebugEnable", [type: "bool", value: false])
        state.lastLogDebugEnable = false
    }
}

// Centralized Logging Engine
private void logMessage(String level, String msg) {
    String lowerLevel = level?.toLowerCase() ?: "info"
    String appName = 'Mode Manager Advanced'
    
    String settingKey = "log${lowerLevel.capitalize()}Enable"
    Boolean defaultEnabled = (lowerLevel in ["info", "warn", "error"])

    if (getSettingBool(settingKey, defaultEnabled)) {
        log."${lowerLevel}" "${appName}: ${msg}"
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