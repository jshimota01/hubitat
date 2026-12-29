# AMA Console v0.8.65

This release reorganizes the Intelligence driver-classification workflow and adds a separate Alexa Category classification layer.

## Classification model

- **Family Classification for Drivers** maintains AMA's internal functional family defaults.
- **Alexa Category Classification** maintains confirmed driver-to-Alexa-category defaults. Evidence-based suggestions are shown separately and are not silently treated as confirmed.
- **Primary Device Type Rules** continue to identify the device's specific functional role.
- **Device Management → Preparation** consumes the Intelligence defaults and permits individual device overrides without changing driver defaults.

Category precedence in Preparation: individual device override → confirmed driver default → evidence-based suggestion. Unconfirmed suggestions are flagged for review.

## Installation

Replace the existing Console `index.html` with the included `index.html`. The existing NAS Service and Hubitat Parent do not require changes for this Console-only release.

Existing Intelligence settings and device assignments are preserved. New Alexa Category defaults use the independent setting key `amaConsole.alexaCategoryDefaults.v1`.
