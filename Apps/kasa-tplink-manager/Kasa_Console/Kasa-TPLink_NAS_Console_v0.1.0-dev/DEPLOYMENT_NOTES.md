# Deployment and test notes — v0.1.0-dev

## Isolation

Install this development Console in its own NAS folder and container. Do not point it at or replace any existing AMA, Echos Speak, or other application directories. Keep `.env` and `data/` outside the release archive and preserve them across upgrades.

## Network requirements

The container uses host networking for UDP/20002 discovery. The scan range defaults to 192.168.1.41–192.168.1.56. It performs sequential ICMP reachability checks and sequential KLAP discovery probes. It does not authenticate devices or issue device commands.

## First validation checklist

1. Start the container with a new `.env` and empty `data/` directory.
2. Sign in from a trusted LAN browser.
3. Confirm the Settings page shows the intended scan range.
4. Run one discovery and observe progress updates without reloading the page.
5. Compare identified MAC/IP/model values with the Hubitat v0.4.7 discovery logs and current v3 inventory.
6. Confirm prior discovery records remain in the inventory if a later scan does not hear a device.
7. Confirm no Hubitat Parent calls or device commands are made by this build.

Do not enable installation actions or mark devices Managed/In Use/Available until the Hubitat Parent API and reconciliation rules are implemented and tested.
