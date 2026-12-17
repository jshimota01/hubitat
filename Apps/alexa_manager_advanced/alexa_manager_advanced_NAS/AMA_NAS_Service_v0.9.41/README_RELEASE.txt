AMA NAS Service v0.9.38 current release package.

This release records failed exposure attempts in durable Console activity and telemetry, sends a WARN message to the Hubitat Parent log bridge, and clears failed provisional first-exposure endpoint registrations so devices can be retried. Previously Alexa-discovered endpoints are preserved. It also includes a dry-run-first recovery command for legacy disabled, never-discovered Hubitat endpoints.

Preserve the live .env file, persistent data/ directory, and node_modules/ during deployment. The release does not replace persistent inventory, activity, relationship, or authorization data.

Coordinated release versions: NAS v0.9.38, Hubitat Parent v0.7.49, AMA Console v0.8.36.
