WakeOnLan Win10 (Custom) v1.2.1

Changes:
- Child app prompt now correctly reads "Enter the Device Label".
- Newly created child devices use isComponent:false, allowing their Device Name and Device Label to be edited in Hubitat's device UI.
- Child device association remains based on the existing WOL_CHILD_<child app ID> DNI.
- Parent and child app version numbers are aligned at 1.2.1.

Important migration note:
Existing child devices created with isComponent:true may remain UI-locked. Hubitat documents isComponent as a creation-time addChildDevice property; this source update does not convert an already-created child device. Do not delete/recreate an existing device until you have considered the resulting Hubitat device-ID change and any integrations referencing it.
