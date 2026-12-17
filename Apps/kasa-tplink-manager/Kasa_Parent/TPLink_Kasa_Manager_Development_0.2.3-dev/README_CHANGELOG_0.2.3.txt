TPLink Kasa Manager 0.2.3-dev

Fix:
- Logging helper methods now accept Object rather than String only.
- Map/Collection diagnostic payloads are serialized to JSON before being sent to Hubitat logging.
- This fixes the MissingMethodException raised when discovery passes diagnostic Maps to logDebug(), including the reported findDevices and getXorLanData paths.

Scope:
- Parent app only.
- No changes to discovery protocol commands, scan range, UI, child-device mapping, or either driver.
- Existing 0.2.2-dev files remain unchanged.

Validation:
- Static source checks and ZIP integrity check performed.
- Not compiled on Hubitat and not tested against physical Kasa devices.
