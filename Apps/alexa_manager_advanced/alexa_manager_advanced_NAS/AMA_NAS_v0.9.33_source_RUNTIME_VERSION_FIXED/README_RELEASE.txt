AMA NAS Service v0.9.33 current release package.

This coordinated source release adds the first Alexa ThermostatController implementation: dual setpoints, mode control, ReportState, and ambient TemperatureSensor reporting through the Hubitat Parent. It preserves Hubitat as the execution authority and driver-owned setpoint/safety behavior.

Preserve the live .env file, persistent data/ directory, and node_modules/ during deployment.

Coordinated release versions: NAS v0.9.33, Hubitat Parent v0.7.43, AMA Console v0.8.31.

Automated validation: npm run check passed; npm test passed 94 tests with 0 failures. Hubitat Parent compilation and live Alexa validation remain pending.
