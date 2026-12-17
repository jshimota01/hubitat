TPLink Kasa Manager 0.2.2-dev

This development build replaces the inherited Kasa app interface with a parent app structured from app_master_template_v1.2.2. The original Kasa integration is used as a reference for selected LAN communication/discovery methods, not as the user-interface design.

FILES
- TPLink_Kasa_Manager.groovy — parent application
- tpLink-Kasa-KS200.groovy — legacy XOR/UDP KS200-family switch driver
- tpLink-Kasa-HS220-KS220.groovy — KLAP HS220/KS220 dimmer driver

INSTALLATION
1. Add both drivers to Hubitat, saving each under its matching driver name.
2. Add the parent app TPLink Kasa Manager.
3. Set the LAN Subnet, Low IP, High IP, and legacy UDP port.
4. For KLAP dimmers, enter the Kasa account credentials used by the devices. Password character validation is not performed.
5. Open Discovery & Inventory, scan, and add one known broken device first.

SCAN BOUNDARIES
Low IP and High IP are separate last-octet fields and are inclusive. Defaults: LAN subnet 192.168.1, Low IP 20, High IP 69. The address generator scans only 192.168.1.20 through 192.168.1.69. It does not scan .2 through .254 or the rest of the subnet.

SUPPORTED COMMUNICATION
- Legacy Kasa XOR/UDP discovery and local control.
- KLAP discovery, handshake, and local control.
- No Matter, TPAP, or AES-protocol support is enabled. AES/CBC cryptography remains inside the KLAP implementation because it is part of KLAP's transport encryption.
- Normal control is local LAN. The KS200 driver no longer exposes cloud binding or cloud-control preferences, and its command routing uses LAN/alternate local TCP only.

NON-DESTRUCTIVE OWNERSHIP
The parent creates its own child devices using a TPKASA- prefix on the child DNI to avoid colliding with devices created by the existing integration. It does not adopt, migrate, rename, update, or delete devices owned by another integration. Uninstalling this app retains its own child devices. The Device Management page can remove only children owned by this app.

VALIDATION STATUS
Source assembly and static checks only. This package has not been compiled on Hubitat or tested against physical devices. The first runtime test should be one selected known-broken device; leave the seven working devices untouched.


Version 0.2.2-dev correction: restored xorDiscCmd() and secureDiscCmd(), the two protocol discovery command builders referenced by pollForDevices(). The previous build failed before sending discovery packets because these methods were missing.


Version 0.2.2-dev: removed generated inline library-marker annotations from the Groovy source. No executable statements or protocol behavior were intentionally changed.
