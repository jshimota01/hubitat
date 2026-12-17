AMA Console v0.7.97

Deployment:
1. Back up the current Console web root.
2. Extract index.html and console-version.js into the existing Console web root, replacing those two files.
3. Preserve the existing web-root layout and all live NAS data/configuration. This package contains no NAS data or Parent code.
4. Hard-refresh the Console (Ctrl+F5).

Console-only presentation/navigation update. No NAS rebuild, NAS data migration, or Hubitat Parent update is required.

Version: 0.7.98
Requires AMA NAS Service v0.9.18 for registry and persistent capability milestone support.
