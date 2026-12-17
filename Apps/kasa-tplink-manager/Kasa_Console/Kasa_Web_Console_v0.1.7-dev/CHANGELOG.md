# Kasa Web Console v0.1.7-dev

- Fix: reduce Hubitat Parent status/inventory polling during Step 2 discovery/authentication from approximately every 1.8 seconds to every 10 seconds.
- Fix: reduce Hubitat Parent ownership-reconciliation polling from approximately every 1.2 seconds to every 10 seconds.
- Reduce local NAS discovery snapshot polling from approximately every 1.2 seconds to every 5 seconds.
- Preserve the existing EventSource stream for immediate UI progress updates.
- No changes to discovery protocol, authentication, ownership logic, installation behavior, NAS API, settings, or styling.
