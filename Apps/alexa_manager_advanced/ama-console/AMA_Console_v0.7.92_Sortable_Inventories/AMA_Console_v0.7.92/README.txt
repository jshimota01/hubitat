AMA Console v0.7.92 — extract index.html and console-version.js into the existing Console web root, replacing those two files. Keep the existing folder layout and preserve the live Console API configuration already present in index.html. Console-only update; no NAS service or Hubitat Parent update is included.

After copying both files, hard-refresh the Console (Ctrl+F5). Open Device Management and verify that each column heading in Hubitat Inventory, Amazon Inventory, and AMA Inventory sorts ascending on the first click and descending on the second.
