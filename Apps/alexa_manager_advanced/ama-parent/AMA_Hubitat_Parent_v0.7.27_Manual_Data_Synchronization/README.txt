AMA HUBITAT COMMUNICATION PACKAGE — CONTACT SENSOR COMPLETION

PACKAGE CONTENTS (ZIP ROOT)
- alexa_manager_advanced_parent_v0.7.27.groovy — complete Parent application source.
- ama_candidate_selection_child_v0.3.4.groovy — required existing device-authorization dependency, included complete.
- README.txt — deployment and behavior notes.
- CHANGELOG.md — Parent release notes.

VERSIONS
- Alexa Manager Advanced Parent: v0.7.27
- AMA Candidate Selection Child: v0.3.4 (required dependency; unchanged)

DEPLOYMENT ORDER
1. In Hubitat Apps Code, update the existing AMA Candidate Selection source in place with `ama_candidate_selection_child_v0.3.4.groovy` and Save.
2. Update the existing Alexa Manager Advanced Parent source in place with `alexa_manager_advanced_parent_v0.7.27.groovy` and Save.
3. Open the Parent app once so it initializes, registers its existing NAS callbacks, and refreshes its Hubitat subscriptions from the NAS endpoint registry.
4. Confirm the Parent has refreshed the NAS-managed endpoint subscriptions. The Contact Sensor will subscribe to `contact`; if the selected driver declares `healthStatus`, it subscribes to that attribute as well.

Do not uninstall/reinstall the Parent, Candidate Selection, or any other AMA child app. Existing app identities, settings, inventory, child records, and current NAS URL/API key preferences are preserved.

CONTACT SENSOR COMMUNICATION
- `contact=open` is normalized to Alexa `DETECTED`; `contact=closed` becomes `NOT_DETECTED`.
- The original Hubitat event timestamp is forwarded to NAS so ChangeReport and ReportState use the device's actual sample time.
- The Parent state-update request timeout allows the NAS to refresh an Event Gateway token and complete its bounded Amazon retry sequence before returning.
- Optional `healthStatus=online/offline` maps to Alexa EndpointHealth `OK/UNREACHABLE`. The Parent subscribes only when the selected Hubitat driver declares `healthStatus`.
- Unknown health values do not fabricate a connectivity state.

The Parent remains the Hubitat device I/O adapter. NAS owns Alexa interfaces, directives, token grants, endpoint state, and ChangeReport delivery.

Groovy source was reviewed but could not be compiled in a Hubitat runtime from this build environment. Confirm Save/compile on the C-7 before live Alexa tests.


Version 0.7.27 adds Parent-controlled manual synchronization actions for Hubitat Inventory and Alexa Groups, plus Refresh All. Amazon Household Inventory retains its existing dedicated refresh control. All actions use authenticated Parent-to-NAS requests; the NAS remains responsible for live retrieval and cache persistence.
