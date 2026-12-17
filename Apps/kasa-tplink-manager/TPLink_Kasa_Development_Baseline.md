# TPLink Kasa Manager — Development Baseline

## Confirmed device population

There are 13 devices in the supplied network-monitor captures. The captures show the displayed name, model label, and last IPv4 octet. Green indicates a ping response at capture time; it does not prove Kasa protocol reachability.

- 3 HS220 dimmers
- 1 KS220 dimmer
- 9 KS200 switches

The complete transcribed list is in `TPLink_Kasa_Inventory_Baseline.csv`.

## Protocol implementation boundaries

- Legacy Kasa: Dave Gutheinz v2.3.6 device drivers implement XOR-encrypted LAN UDP commands, with a TCP fallback path in the shared communications library. Normal operation for this project will remain local; cloud passthrough is excluded.
- KLAP: The user's customized TP-Link dimmer and Tapo parent contain the KLAP handshake, session key derivation, cookie handling, sequence number management, encrypted request and response processing. Preserve asynchronous session behavior.
- AES/TPAP and camera/vacuum branches are out of scope unless an installed device is positively shown to require them.

## Migration requirement

Preferred migration is an in-place driver replacement on each existing Hubitat device record. Preserve device ID, DNI, label/name, room, dashboards, rules, and compatible preferences. Do not assume driver replacement transfers parent-app ownership. The new parent needs an explicit, non-destructive adoption/registration mechanism. No device deletion, recreation, DNI changes, or automatic migration.

## Device discovery and verification

Ping is a liveness hint only. Discovery must positively interrogate responding IPs and classify protocol, model, MAC, firmware, and capabilities. Record unsupported or ambiguous responses rather than assigning a driver speculatively. Protocol is marked unverified for all 13 devices until interrogation confirms it.

## Validation gates

1. Static source review and syntax validation.
2. Discovery tests against known IPs, verifying identity and protocol without creating devices.
3. Driver tests on one representative legacy device and one KLAP device.
4. In-place adoption test on a non-critical existing device, verifying identity/settings/references.
5. Expand to the remaining devices only after the first migrations pass.
