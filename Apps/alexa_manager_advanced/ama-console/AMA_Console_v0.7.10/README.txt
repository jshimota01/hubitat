AMA Console v0.7.10

Incremental update from v0.7.9. Preserves the existing Console layout, inventory workflow, settings, and API configuration.

Changes:
- Enlarges the four Core connections icons to twice their previous dimensions, with circular icon backgrounds.
- Shows the estimated original AMA API key change date as neutral informational text (11/17/2026).
- Adds a NAS-persisted Last Tested timestamp and result for Hubitat C-7 to AMA NAS communication.
- Removes the explanatory yellow InfluxDB test-write sentence.
- Adds a persisted Last verified timestamp and result for InfluxDB test writes, while retaining the Last successful write timestamp.
- All displayed timestamps use the Console Settings timestamp format.

Requires AMA NAS Service v0.8.3 for persisted connection-test evidence. Deploy the flat contents of this archive to the existing myama Web Station directory. Preserve console-config.js values.
