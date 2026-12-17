TPLink Kasa Manager — Development Build 0.1.1-dev

Hubitat package contents
------------------------
1. TPLink_Kasa_Manager.groovy
   App display name: TPLink Kasa Manager
   Namespace: jshimota

2. Kasa_KS200.groovy
   Driver display name: Kasa KS200
   For the legacy Kasa XOR/UDP switch family.

3. Kasa_HS220-KS220.groovy
   Driver display name: Kasa HS220-KS220
   For the KLAP dimmer family in the supplied inventory (HS220 and KS220).

No existing Hubitat app or driver is renamed, edited, or overwritten by importing these as new code entries.
The new app is identified by its exact display name and jshimota namespace. The new driver names are distinct from the original Dave Gutheinz driver names.

Installation
------------
1. In Hubitat, open Drivers Code > New Driver. Paste/save Kasa_KS200.groovy.
2. Repeat for Kasa_HS220-KS220.groovy.
3. Open Apps Code > New App. Paste/save TPLink_Kasa_Manager.groovy.
4. Add TPLink Kasa Manager from Apps.
5. Do not remove or modify the existing Kasa integration or its seven working devices.

Scope and validation
--------------------
This build does not migrate, adopt, replace, or delete existing Hubitat device records.
The app creates new child devices only when discovery positively identifies a supported device.
The two dimmer model names share one KLAP driver because the supplied discovery source does not reliably distinguish the marketed HS220/KS220 model labels from the internal SMART.KASASWITCH identifier.

Development release: Hubitat compilation and live device tests remain outstanding.
