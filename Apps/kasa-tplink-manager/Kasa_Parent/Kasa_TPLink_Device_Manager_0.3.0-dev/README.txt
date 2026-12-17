Kasa-TPLink Device Manager — 0.3.0-dev

PURPOSE
This is the first development milestone for the private-use Hubitat C-7
Kasa-TPLink Device Manager. It establishes the renamed application identity,
template-based UI, explicit LAN discovery action, retained discovery results,
and an inventory comparison against devices selected from Hubitat.

SCOPE
- Local legacy Kasa XOR/UDP discovery (UDP 9999 by default).
- Local KLAP discovery/authentication (secure discovery ports 20002 and 20004).
- Configurable subnet and inclusive low/high host octets (defaults .20–.69).
- Results remain stored until the user explicitly starts another discovery run.
- Discovered devices are displayed as AVAILABLE, ALREADY INSTALLED, or
  UNSUPPORTED.
- Existing Kasa devices are selected using Hubitat's device selector. Selected
  devices are compared by normalized DNI/MAC and available IP data.
- No Kasa cloud login, cloud binding, cloud token, or cloud control.
- KLAP account credentials are used for local device authentication only.
- Discovery does not create, delete, adopt, migrate, or alter devices.

IMPORTANT LIMITATIONS OF THIS DEVELOPMENT MILESTONE
- This package contains the Manager application only. It intentionally does
  not include or rename Dave Gutheinz's old drivers.
- The independent drivers Kasa-TPLink-KS200 and Kasa-TPLink-HS220-KS220 are
  separate implementation work and are not yet part of this package.
- Device addition, in-place migration, and driver commissioning are deferred.
- Hubitat compilation and live-device discovery/authentication have NOT been
  performed. The package has only received static source and archive checks.
- Existing-device status comparison depends on selecting the old Kasa devices
  in the Hubitat selector. It is not an unsupported silent enumeration of all
  devices on the hub.

INSTALLATION
1. In Hubitat, open Apps Code.
2. Create a new app and paste Kasa-TPLink_Device_Manager.groovy.
3. Save, then add the app from Apps > Add User App.
4. Configure the subnet and inclusive host range.
5. Select the devices currently managed by the previous Kasa integration in
   the existing-device selector on the Discovery & Inventory page.
6. Select Discover Devices. Returning to the page does not start another scan.

Do not remove or migrate any device from the old integration as part of this
milestone.
