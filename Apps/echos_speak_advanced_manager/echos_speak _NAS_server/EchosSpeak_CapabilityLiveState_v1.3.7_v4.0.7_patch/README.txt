Echos Speak Capability / Live-State Separation Patch

NAS: v1.3.7
Hubitat Device Manager: v4.0.7
W/Sensors child driver: v4.0.4
Standard child driver: unchanged v4.0.3 (included as baseline reference)

Install NAS files into the existing project at the same relative paths. Install the Hubitat parent and W/Sensors driver in Hubitat. The Standard driver is included unchanged for reference and does not need replacement.

Routine targeted W/Sensors refreshes use getDeviceFeatureState once capability metadata is cached. Full getDeviceFeatures remains the capability bootstrap/fallback path. Live-state requests have independent in-flight protection and do not alter the existing 60-second successful capability-fetch cooldown.

No timeout, timer, polling cadence, discovery, WHA routing, or command behavior changes are intended.
