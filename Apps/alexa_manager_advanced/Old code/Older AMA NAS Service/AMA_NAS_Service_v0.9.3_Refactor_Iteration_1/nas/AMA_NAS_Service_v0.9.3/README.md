# Alexa Manager Advanced — Coordinated Refactor Iteration 1

Component releases prepared from the user's November 26, 2026 sources:

- **AMA NAS Service v0.9.3**
- **Hubitat Parent v0.7.24**
- **Candidate Selection Child v0.3.4** (required by the Parent device-I/O adapter)
- **AMA Console v0.7.40**

The NAS v0.8.7 backup is the baseline. The previously generated v0.8.8 package was discarded and is not included.

## Architecture delivered

The NAS owns Alexa Smart Home directive handling, capability adapters, AMA endpoint registry, endpoint state, and command orchestration. The Parent is a generic Hubitat device-I/O adapter: it authorizes the device through Candidate Selection, executes supported device commands, subscribes to attributes required by enabled endpoints, and sends normalized state updates to the NAS. The Console is the policy/configuration interface; its operational decisions persist in the NAS `data/` folder.

## Initial Alexa capability coverage

| Capability | Alexa interface | Commands / reporting |
|---|---|---|
| Switch | `Alexa.PowerController` | TurnOn / TurnOff / ReportState |
| Contact Sensor | `Alexa.ContactSensor` | ReportState |
| Motion Sensor | `Alexa.MotionSensor` | ReportState |
| Temperature Sensor | `Alexa.TemperatureSensor` | ReportState |
| Humidity Sensor | `Alexa.HumiditySensor` | ReportState |

Sensor adapters in this iteration are **retrievable**. Alexa proactive `ChangeReport` delivery is not included yet. Battery level is retained as source data when present but is not advertised through an incomplete battery interface.

## Persistent Console configuration

Operational Console settings are stored in `data/console-settings.json`. This is inside the existing Docker bind mount `./data:/app/data`; no new storage location or data migration command is needed. First Console load migrates supported old browser-local operational settings to the NAS. Display and presentation preferences remain local to each browser.

## Automated validation

- `npm test`: **35 passed, 0 failed**.
- `npm run check`: all configured Node syntax checks passed.
- Console inline JavaScript: parsed separately during package build.
- ZIP integrity checks: run on all three final packages.

Hubitat Groovy compilation and live Alexa/Hubitat end-to-end testing still require the running Hubitat/NAS/Alexa environment. They are not represented as completed here.

## Deployment order

1. Deploy NAS v0.9.3 source over the existing AMA NAS service source. Preserve the current `.env` and entire `data/` directory. Build and restart the existing container.
2. In Hubitat, update Candidate Selection to v0.3.4 **in place**, then update the Parent to v0.7.24 **in place**. Do not uninstall either app or any other child app. The Parent re-registers its callbacks and refreshes its NAS endpoint subscriptions during initialization.
3. Deploy Console v0.7.40 `index.html` and the included `console-config.js` together into the current `myama` Web Station folder. The configuration file contains the existing API base URL and API key in readable form.
4. Open the Parent app once and confirm its NAS connection. Open the Console and confirm the live snapshot and NAS-persisted settings load.

Full component-specific instructions are included in each separate package. Do not restore any data snapshot from a development archive over the live NAS `data/` folder.
