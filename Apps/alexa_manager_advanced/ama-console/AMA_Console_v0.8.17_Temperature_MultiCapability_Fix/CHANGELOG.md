# Changelog

## 0.8.17
- Fixed exposure capability selection so additional Alexa functions that have a registered NAS adapter, completed implementation milestone, and controlled-validation eligibility are included alongside the selected Primary Device Type.
- Corrected Preparation readiness messaging to distinguish additional functions eligible for controlled live validation from functions that cannot yet be offered to Alexa.
- Enables a combined Temperature + Humidity endpoint when both Hubitat measurements are present and both implementation milestones are complete.
- Preserves the existing Primary Device Type, adapter registry, NAS APIs, and existing endpoint behavior.

## 0.8.16
- Fixed malformed AMA Inventory markup: removed one surplus closing `</div>` after the AMA endpoint table/status card.
- Restored all six workspaces to their original `.shell > main` container.
- Preserved v0.8.15 individual endpoint removal functionality.
