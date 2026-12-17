AMA NAS Service v0.9.36 current release package.

This release fixes concurrent writes to parent-operations.json. All mutating operations now share a serialized read-modify-write queue, unique exclusive temporary files, and atomic rename. Regression tests exercise simultaneous monitoring-event writes and mixed operational mutations.

Preserve the live .env file, persistent data/ directory, and node_modules/ during deployment. The repaired parent-operations.json is user data and must not be replaced by release files.

Coordinated release versions: NAS v0.9.36, Hubitat Parent v0.7.44, AMA Console v0.8.31.
