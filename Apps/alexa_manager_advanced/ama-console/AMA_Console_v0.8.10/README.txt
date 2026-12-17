AMA Console v0.8.10

Deploy this Console package using the same procedure as prior AMA Console releases.
The package contains index.html and its release documentation at the package root.
The Console release version is declared once in index.html as AMA_CONSOLE_VERSION. There is no external console-version.js dependency.

This release adds an optional "Hide capabilities without an Alexa interface" control to Intelligence → Platform Capability & Implementation Matrix. It is unchecked by default, preserving the complete discovered Hubitat capability list. When enabled, it hides rows without an approved Alexa interface mapping. The control changes only the table presentation; it does not alter inventory, mappings, NAS milestones, device counts, or Device Management. Sorting continues to work on visible rows, while mapping coverage remains calculated across the complete capability list.

No NAS or Hubitat Parent update is required for this Console-only change.
