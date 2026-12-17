# AMA NAS Service v0.9.33

## Alexa ThermostatController foundation
- Adds thermostat discovery, ReportState, dual heating/cooling setpoints, thermostat mode reporting and commands.
- Uses Hubitat physicalThermostatMode when available so dashboard presentation locks do not misreport the actual operating mode.
- Supports HEAT, COOL, AUTO, OFF and EM_HEAT only when advertised by the Hubitat thermostat.
- Fan control, hold behavior and scheduling remain deferred.

## Deployment
1. Back up the NAS source tree and live `data/` directory.
2. Replace application source files from this package. Preserve `.env`, `data/`, and `node_modules/`.
3. Run `npm run check` and `npm test`.
4. Rebuild and restart with `docker compose down`, `docker compose build --no-cache`, then `docker compose up -d`.
5. Confirm `/api/health` reports version `0.9.33` and status `ok`; startup logs should also identify v0.9.33.
6. Keep Hubitat Parent v0.7.43 and AMA Console v0.8.31 paired with this NAS release.
