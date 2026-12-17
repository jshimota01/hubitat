Kasa Web Console v0.1.5-dev
- Restores the intended three-step Discovery workflow: NAS network discovery, Hubitat Parent discovery/authentication, then Hubitat ownership reconciliation.
- Adds completion polling and automatic Parent inventory refresh after each Hubitat operation.
- Gates each step on its actual prerequisites and displays actionable workflow status.
- Does not change styling, network configuration, or existing device data.
