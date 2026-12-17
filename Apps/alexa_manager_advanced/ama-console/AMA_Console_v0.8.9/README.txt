AMA Console v0.8.9

Deploy this Console package using the same procedure as prior AMA Console releases.
The package contains index.html and its release documentation at the package root.
The Console release version is declared once in index.html as AMA_CONSOLE_VERSION. There is no external console-version.js dependency.

This release builds the Platform Capability & Implementation Matrix from the Hubitat capabilities reported by devices in the complete Hubitat inventory. The Console requests a fresh NAS-side Hubitat inventory on startup; the NAS joins the Hubitat device tree with the Hubitat capability-list response. If Hubitat cannot be reached, the NAS serves its last successful cached inventory with an explicit stale indicator.

The matrix uses the same reviewed Hubitat-to-Alexa relationships used by Device Management. Capabilities without an approved Alexa interface remain visible in Intelligence with a blank Alexa interface; Device Management Step 2C omits those unrelated capability cards. NAS adapter implementation facts are read from the NAS capability registry. The Implemented checkbox saves the adapter milestone using amaConsole.alexaCapabilityMilestones.v1.

The Classifications Hubitat Capabilities table and Platform Capability & Implementation Matrix have sortable columns.

The Console is a single-page HTML application with its JavaScript and styles embedded in index.html. The hosting web server should revalidate index.html on each navigation (Cache-Control: no-cache). There are no separately hosted Console JavaScript or CSS assets requiring independent cache-busting URLs.

Companion NAS release v0.9.24 adds the local Hubitat capability-list retrieval and ID-based merge required for a fresh capability inventory. Hubitat Parent v0.7.37 is unchanged.
