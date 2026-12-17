AMA NAS SERVICE v0.9.3
Baseline: user-supplied AMA NAS v0.8.7 backup from 2026-11-26.
Discarded: experimental v0.8.8 Contact Sensor package; it is not part of this release.

Included: complete NAS source, package manifests, Docker build files, scripts, tests, architecture and changelog.
Excluded intentionally: live .env, runtime data/, node_modules, user credentials in runtime data, and unrelated Echos Speak files.

Capability adapters in this release:
- Switch: Alexa.PowerController; TurnOn, TurnOff, ReportState.
- Contact: Alexa.ContactSensor; ReportState.
- Motion: Alexa.MotionSensor; ReportState.
- Temperature: Alexa.TemperatureSensor; ReportState.
- Humidity: Alexa.HumiditySensor; ReportState.

Sensor adapters are retrievable only; proactive ChangeReport is future work. The Parent/Console companion packages must be deployed as a coordinated set.
