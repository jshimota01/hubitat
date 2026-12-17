AMA Console v0.7.4
==================

This is a Console-only update based on AMA Console v0.7.2.

Changes in v0.7.4
-----------------
1. Overview now has three distinct cards:
   - Hubitat: total devices in the Hubitat inventory, with last inventory-check time.
   - Available / In Process: devices eligible for bridging or already represented in AMA preparation/exposure workflow records.
   - Alexa: devices positively reconciled as approved and present as an AMA-owned Amazon device in a fresh Amazon inventory.
2. Each card carries its own supporting timestamp/status text.
3. Overview Operational Status is reduced to a single Core Connections line and a button leading to Health.
4. Health remains the place for detailed connection information. The summary count is conservative: only positively validated connection checks are counted. Alexa callback route configuration and InfluxDB HTTP reachability are not misrepresented as fully verified end-to-end integrations or authenticated writes.
5. Removed the separate-application reference area. No Echos Speak references or dependencies remain in the Console.
6. Added a Settings screen opened by the upper-right gear. Display modes: Light, Dark, and Use system setting. Save persists the choice in this browser using localStorage. Discard changes restores the last saved selection. Light is the default for a first-time browser.
7. Reserved Settings space for future preferences/security controls; no security behavior is implemented or changed.
8. Updated visible version to v0.7.4.

Deployment
----------
Deploy index.html and console-config.js together to the existing Synology Web Station folder:
  /volume1/web/myama

Preserve the existing console-config.js values. This package does not include or modify the NAS service, Hubitat Parent app, Amazon session, InfluxDB configuration, credentials, or any Docker container. No NAS services were changed while preparing this package.

The display preference is browser-local. It is not synchronized between browsers or computers.

Validation
----------
The inline JavaScript passes Node syntax validation. ZIP integrity is checked when the package is built.

v0.7.4 fixes the inventory rendering exception caused by amazonInventoryFresh
being referenced outside its scope. The exception prevented the snapshot render
from completing and left the loading banner and Health groups in GATHERING.
The Overview now includes compact Core Connections and Modules status rows.
Overview card timestamps are formatted as readable US local date/time.
Settings and display-mode behavior are preserved from v0.7.3.
