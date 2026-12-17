# Changelog

## 0.8.24 — Color Temperature capability and Brightness live validation
- Registers Color Temperature as Alexa.ColorTemperatureController with NAS adapter support for discovery, Kelvin state reporting, and Parent command execution.
- Makes Color Temperature eligible for controlled live validation on Office Test Lamp (Hubitat ID 642); live validation remains pending until Alexa testing succeeds.
- Records SwitchLevel / Brightness as LIVE VALIDATED based on the successful Office Ceiling Light Dimmer (Hubitat ID 39) Alexa test.
- Corrects the Color Temperature primary device function mapping so a CT light retains its Switch / PowerController function.
- Keeps the Console version declaration exclusively in index.html.


## 0.8.23 — Bounded post-exposure Amazon inventory refresh
- Keeps the immediate Amazon household inventory and Alexa Groups refresh after successful exposure.
- Adds three bounded follow-up refresh attempts at 5, 15, and 30 seconds to accommodate Amazon inventory propagation delay.
- Refreshes the Console inventory views and snapshot after each attempt so newly discovered Amazon entities appear without manual refresh.
- Retries are limited to the successful exposure workflow; no background or recurring polling is introduced.
- Preserves explicit per-device Alexa function selection from v0.8.22.

## 0.8.22 — Explicit per-device Alexa function selection
- Adds an Alexa Functions to Expose checklist to Step 4A Approval. Supported functions default selected; each can be included or excluded per device.
- Persists each device's selection in NAS-owned Console settings.
- Shows selected Alexa functions in the Step 4B Exposure Batch before submission.
- Displays the exact requested capabilities and advertised Alexa interfaces in the exposure result diagnostics.
- Preserves the single Console version declaration in `index.html`.


## 0.8.21
- Normalizes automatically recommended Alexa names during Identity: `/` becomes `and`, and straight apostrophes (`'`) are removed.
- Applies only to the generated recommendation from the Hubitat Label/Name; Hubitat names and labels remain unchanged.
- Preserves manually saved Alexa names and existing Alexa endpoint names.

## 0.8.20
- Adds the registered Alexa.BrightnessController adapter to the SwitchLevel / Dimming capability review.
- Shows brightness as implemented in NAS with live Hubitat/Alexa validation pending.
- Preserves the existing primary-device classification and exposure workflow.


## 0.8.19
- Updated Motion (`Alexa.MotionSensor`) to LIVE VALIDATED based on the user's real-device test of Guest Bedroom Motion/Lux (Hubitat ID 581).
- Recorded that Alexa displayed motion detected and inactive in real time in step with Hubitat, and that the motion event triggered a Hubitat light automation.
- This confirms discovery, current-state reporting, and proactive Alexa state-change delivery; no motion validation remains outstanding for this tested path.
- Preserved the Temperature and Humidity LIVE VALIDATED status from v0.8.18.
- Console-only status correction; no NAS service, Hubitat Parent, endpoint, or live data changes.

## 0.8.18
- Updated the capability matrix to mark TemperatureMeasurement and RelativeHumidityMeasurement as LIVE VALIDATED based on the successful real-device test of Hubitat device 636.
- Recorded that Alexa displayed accurate temperature and humidity values and that both continued updating in real time.
- Changed the Preparation capability assessment so these two validated functions no longer display the stale NOT YET FULLY SUPPORTED warning.
- Kept Motion and Contact statuses unchanged; their remaining validation/dependency requirements are not covered by this temperature/humidity test.
- No NAS service, Hubitat Parent, endpoint, or live data changes.


## 0.8.17
- Fixed exposure capability selection so additional Alexa functions that have a registered NAS adapter, completed implementation milestone, and controlled-validation eligibility are included alongside the selected Primary Device Type.
- Corrected Preparation readiness messaging to distinguish additional functions eligible for controlled live validation from functions that cannot yet be offered to Alexa.
- Enables a combined Temperature + Humidity endpoint when both Hubitat measurements are present and both implementation milestones are complete.
- Preserves the existing Primary Device Type, adapter registry, NAS APIs, and existing endpoint behavior.

## 0.8.16
- Fixed malformed AMA Inventory markup: removed one surplus closing `</div>` after the AMA endpoint table/status card.
- Restored all six workspaces to their original `.shell > main` container.
- Preserved v0.8.15 individual endpoint removal functionality.
