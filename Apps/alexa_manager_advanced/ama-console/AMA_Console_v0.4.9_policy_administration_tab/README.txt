AMA Console v0.4.9 — Policies navigation update

PACKAGE CONTENTS
- index.html: Console website page
- console-config.js: existing Console API configuration (included unchanged)

INSTALLATION
1. Back up the current file: web/myama/index.html
2. Replace only web/myama/index.html with the index.html in this package.
3. Leave web/myama/console-config.js unchanged.
4. Reload the Console with Ctrl+F5.

CHANGES IN v0.4.9
- Added Policy Administration as the third Policies tab, alongside Definitions and Policy Requirements.
- Moved Ongoing Management and Exceptions and Overrides into the Policy Administration tab.
- Policy Requirements now contains only Discovery, Preparation, and Exposure/Approval requirements.
- Preserved the Policies page heading, Discovery Requirements editor, existing storage keys, and Console configuration.

This is a website-only update. No NAS server or Hubitat app/driver changes are included.
