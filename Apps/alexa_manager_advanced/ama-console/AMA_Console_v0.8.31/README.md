AMA Console v0.8.31

Deploy index.html to the existing AMA Console web directory. The Console version is defined only by AMA_CONSOLE_VERSION in index.html. No separate console-version.js is used.

Coordinated release set: NAS v0.9.33, Hubitat Parent v0.7.43, AMA Console v0.8.31.

## v0.8.26 classification correction

Automatic Primary Device Type inference prioritizes Hubitat `ColorControl` over `ColorTemperature` and CT/CCT/tunable-white hints. Devices reporting both classify as `Light - RGBW / Color`; CT-only devices remain `Light - Color Temperature (CT)`. Manual per-device assignments remain authoritative.


## v0.8.28 live validation updates

The Platform Capability & Implementation Matrix now marks Switch (Alexa.PowerController), ContactSensor (Alexa.ContactSensor), and ColorControl (Alexa.ColorController) as LIVE VALIDATED. The assessment notes record the specific live tests and two-way Alexa/Hubitat behavior. No NAS or Hubitat Parent changes are included.


## v0.8.29 multifunction button classification

Button controllers take precedence over secondary measurement capabilities when determining Primary Device Type. Button-event capabilities and button/rotary driver identity suggest the Detectors functional classification. TemperatureMeasurement remains independently available for capability mapping and Alexa TemperatureSensor exposure.


## v0.8.30 button mapping note
The Button primary device type maps to PushableButton, HoldableButton, and DoubleTapableButton. ReleasableButton is visible but deliberately unmapped: Alexa's REMOTE SimpleEventSource standard event assets do not include a release event. The existing NAS implementation creates one SimpleEventSource instance per logical button (up to the reported button count); the TS004F knob's clockwise and counterclockwise gestures arrive from Hubitat as pushed button 2 and pushed button 3. Alexa can expose these as its Second Button and Third Button routine triggers, but does not provide a dedicated rotary/direction interface in this mapping.


## v0.8.31 thermostat implementation status
The Platform Capability & Implementation Matrix now shows Alexa.ThermostatController as implemented at source level. The first milestone includes dual setpoints, mode commands, ReportState, and implicit Alexa.TemperatureSensor reporting. Fan, hold, scheduling, Hubitat compilation, and live Alexa validation remain pending.
