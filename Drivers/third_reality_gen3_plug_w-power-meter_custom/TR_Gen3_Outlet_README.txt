TR GEN3 OUTLET DRIVER — v1.01
================================

PURPOSE
-------
Dedicated Hubitat driver for these Third Reality Gen 3 devices only:

1. Single Plug: 3RSP02064Z
   profileId:      0104
   endpointId:     01
   inClusters:     0000,0003,0004,0005,0006,0702,0B04,FF03
   outClusters:    0006,0019
   manufacturer:   Third Reality, Inc
   controllerType: ZGB

2. Dual Plug: 3RDP01072Z
   profileId:      0104
   endpointId:     01
   inClusters:     0000,0003,0004,0005,0006,0702,0B04,FF03
   outClusters:    0019
   manufacturer:   Third Reality, Inc
   controllerType: ZGB

Gen 2 fingerprints and model support have deliberately been removed. Gen 2
models remain supported by the separate Gen 2 driver.

IMPLEMENTED IN v1.01
--------------------
The implementation carries forward the established Gen 2 reference-driver
functionality, adapted to the two Gen 3 model identifiers:

- Outlet switch control (on, off, toggle)
- Standard On/Off cluster state parsing
- Power restore behavior configuration
- Power, cumulative energy, current, voltage and frequency metering
- Electrical/metering multiplier and divisor reads and scaling
- Configurable reportable-change thresholds
- Deferred/coalesced electrical and metering reporting configuration
- Refresh and reporting-configuration diagnostics
- Custom health check with phase-anchored scheduling and timeout handling
- Existing logging controls, event suppression, reset and initialization logic

Both Gen 3 model identifiers are currently treated as power-meter-capable
because both supplied fingerprints advertise clusters 0x0702 and 0x0B04.
This is a cluster-presence-based initial implementation, not proof that the
Dual Plug exposes identical metering semantics or a single aggregate meter.

DUAL PLUG — IMPORTANT UNVERIFIED TOPOLOGY
-----------------------------------------
The Dual Plug may expose some functions once at the device level and other
functions independently for each outlet. Some functions may have two
independent instances. Do not assume that all features are global, that all
features are per-outlet, or that endpoint 0x01 represents both outlets.

The v1.01 driver deliberately retains the reference driver's single logical
switch/metering implementation. Independent outlet control, endpoint mapping,
and per-outlet metering are NOT implemented until the device's endpoint and
cluster behavior can be observed directly. The supplied fingerprint alone
is insufficient to establish the Dual Plug's complete endpoint topology.

GEN 3 FEATURE / CLUSTER TEST BACKLOG
------------------------------------
These features are intentionally NOT implemented in v1.01. Their exact
manufacturer-specific attribute IDs, ZCL wire types, manufacturer-code
framing, read/write behavior, reporting support, and response semantics must
be verified with a physical Gen 3 device and captured Hubitat Zigbee logs.

A. Manufacturer-specific cluster 0xFF03 — investigate:
   - LED brightness
   - Metering Only Mode
   - Power Rise Threshold
   - Power Drop Threshold
   - Reset Total Energy
   - Countdown to turn OFF
   - Countdown to turn ON

B. Over-current protection:
   - Verify whether this is firmware/device behavior only or configurable.
   - Determine whether any readable/writable attribute or event exists.
   - Verify interaction with Metering Only Mode.
   - Do not confuse over-current protection with power rise/drop thresholds.

C. Dual Plug isolation matrix:
   For every feature above, determine whether it is:
   - unit-wide (one instance),
   - outlet-specific (two independent instances), or
   - unsupported on the Dual Plug.
   Record the endpoint, cluster, attribute ID, data type, manufacturer code,
   read response, write response/status, reporting behavior, and observed value
   for each instance. Verify whether reset-energy and countdown functions are
   per outlet or unit-wide rather than assuming from the UI/API names.

D. Firmware OTA:
   - Investigate Gen 3 OTA behavior and whether updates can proceed without
     interrupting relay operation. No new OTA workflow is added in v1.01.

TESTING NOTES / ACCEPTANCE
--------------------------
When hardware is available:
1. Capture node descriptor, active endpoints and simple descriptors for both
   models; do not rely only on the fingerprint's endpoint 0x01 line.
2. Verify standard On/Off writes and attribute reports.
3. Read all Basic, Electrical Measurement and Metering attributes.
4. Confirm multiplier/divisor values and physical-unit scaling independently
   on each model.
5. Verify configure-reporting acknowledgments and actual unsolicited reports.
6. Exercise every proprietary feature with before/after reads and captured raw
   ZCL frames. Record success and failure status responses.
7. On the Dual Plug, test each outlet independently and verify whether values
   and controls remain isolated.

REFERENCE / SCOPE
-----------------
The uploaded Third Reality Plug w/Power Meter Support (Custom) v1.70 driver is
used as the implementation reference. Its Gen 2 fingerprints and model support
are not carried into this Gen 3 driver. v1.01 is intentionally limited to
established behavior pending physical-device protocol testing.
