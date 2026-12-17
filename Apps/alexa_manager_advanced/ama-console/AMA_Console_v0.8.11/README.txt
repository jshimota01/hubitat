AMA Console v0.8.11

Deploy this Console package using the same procedure as prior AMA Console releases.
The package contains index.html and its release documentation at the package root.
The Console release version is declared once in index.html as AMA_CONSOLE_VERSION. There is no external console-version.js dependency.

This release makes Intelligence navigation easier to scan:
- Intelligence card groupings, including Exclusions and Classifications, can be expanded and collapsed.
- Individual informational cards in the Intelligence sub-sections can be expanded and collapsed.
- All Intelligence disclosures start collapsed whenever the Console loads, so the page initially presents a compact list of titles.
- The same collapsed-first behavior is used across Overview, Discovery & Classification, Preparation, Identity, Approval & Exposure, Ongoing Management, and Exceptions.
- The change is limited to Intelligence presentation. It does not change Device Management steps, workflow state, settings, inventory, or NAS behavior.

The optional "Hide capabilities without an Alexa interface" control from v0.8.10 remains unchanged.

No NAS or Hubitat Parent update is required for this Console-only change.
