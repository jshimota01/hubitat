AMA HUBITAT COMMUNICATION PACKAGE

Versions:
- Alexa Manager Advanced Parent v0.7.24
- AMA Candidate Selection Child v0.3.4 (required authorization accessor for the Parent device-I/O adapter)

DEPLOYMENT ORDER
1. In Hubitat Apps Code, update the existing AMA Candidate Selection source in place with Hubitat/ama_candidate_selection_child_v0.3.4.groovy and Save.
2. Update the existing Alexa Manager Advanced Parent source in place with Hubitat/alexa_manager_advanced_parent_v0.7.24.groovy and Save.
3. Open the Parent app once so it initializes, registers the existing callbacks with the NAS, and refreshes its subscriptions from the NAS endpoint registry.
4. Confirm the Parent NAS connection and registry refresh status in the existing Parent app/logs.

Do not uninstall/reinstall the Parent, Candidate Selection, or any other AMA child apps. Existing app identities, settings, inventory, child records, and the current NAS URL/API key preferences are preserved.

The Parent is the Hubitat device-I/O adapter. The NAS retains Alexa directive translation, capability semantics, endpoint state, and command orchestration. Parent commands supported in this iteration remain Switch ON/OFF; sensor capabilities are state-only.

Groovy source was inspected but cannot be compiled in the Hubitat sandbox from this build environment. Confirm Save/compile on the C-7 before proceeding with live Alexa tests.
