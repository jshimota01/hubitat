AMA Console v0.7.96

Deployment:
1. Back up the current Console web root (already completed by the project owner).
2. Extract index.html and console-version.js into the existing Console web root, replacing those two files.
3. Preserve the existing web-root layout and all live NAS data/configuration. This package does not contain NAS data or Parent code.
4. Hard-refresh the Console (Ctrl+F5).

This is a Console presentation/navigation release. It does not require a NAS rebuild, NAS data migration, Hubitat Parent update, or changes to API credentials. The four inventory views and commissioning operations remain in the Console; only their navigation placement has changed.
