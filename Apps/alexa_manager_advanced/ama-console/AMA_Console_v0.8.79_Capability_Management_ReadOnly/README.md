# AMA Console v0.8.79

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


## Version metadata correction — v0.8.78

Corrected the Console's single source-of-truth release constant. The v0.8.68 package contained the v0.8.65 constant, which caused the footer and document title to continue reporting v0.8.65 even while newer code was running.


## Capability Management — v0.8.79

This release adds a read-only Capability Management workspace. It reads the current Hubitat inventory and NAS capability registry, and displays the Console's existing mapping rules for audit. It does not introduce a new authoritative mapping model yet. Device identity and Alexa display categories remain separate from functional interfaces. No NAS or Hubitat Parent update is required.
