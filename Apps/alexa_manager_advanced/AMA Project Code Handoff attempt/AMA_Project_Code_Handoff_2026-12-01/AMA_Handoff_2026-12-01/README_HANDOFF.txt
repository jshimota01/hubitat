AMA PROJECT CODE HANDOFF
Prepared: 2026-12-01

This archive preserves the latest AMA code artifacts located in the AMA Project Library at handoff time.

COMPONENTS

1. Console v0.8.6
   - Versioned deployment ZIP
   - index.html and console-version.js source
   - Release notes

2. NAS Service v0.9.22
   - Versioned deployment ZIP
   - Release notes, deployment notes, and full changelog
   - The deployment package intentionally excludes live .env and data/ runtime state.

3. Hubitat Parent v0.7.37
   - Groovy source
   - Versioned ZIP package

IMPORTANT HANDOFF STATUS

These are preserved as the latest delivered artifacts found in the AMA Project Library, not certified as a mutually validated or fully functioning release set.

The Console has known unresolved discrepancies reported by the user on 2026-12-01:
- Hubitat Inventory still displays Primary Status rather than the promised Lifecycle Status.
- Linen Closet Contact displays Available rather than Managed.
- Inventory reports 0 managed by AMA despite the user's expectation that the device is AMA-managed.
- The user also reported regressions involving the capability implementation matrix and version display.

The Console v0.8.5/v0.8.6 capability tracker and persistence were not live-validated. Do not assume the reported implementation checkbox persistence or dynamic counts work until independently tested.

The latest NAS and Parent code versions are included as found in Library. Live NAS authentication, Event Gateway permission grant, endpoint registry, and Hubitat runtime state are not included in this archive.

DATA AND SECRETS

No live .env, API keys, Amazon authentication tokens, NAS data/ directory, persisted inventory, or Hubitat runtime state are included. Obtain and preserve those separately from the user's systems if required for migration.

SUGGESTED FIRST ACTION FOR THE RECEIVING VENDOR

Treat this as a source handoff, not a production baseline. Inspect each component, establish reproducible builds, verify package layouts, and audit the Console-to-NAS-to-Parent data flow before making changes or deploying.
