Echos Speak NAS Server v1.4.3 - ENTITY Diagnostic Build

This is a diagnostic-only build based on v1.4.2. It adds a separate ENTITY-type sensor query for comparison. The normal production sensor query remains APPLIANCE and is not changed.

Diagnostic request (after GET /api/devices has populated the cache):
POST http://192.168.1.22:4000/api/command
Content-Type: application/json

{
  "serialNumber": "YOUR_ECHO_SERIAL",
  "command": "diagnoseSensorEntity"
}

Poll the result: use command "diagnoseSensorEntityResult" with the same serialNumber. The query may take up to about a minute, based on prior Amazon response times. Do not start a normal sensor refresh while this diagnostic is running; the server temporarily rejects overlapping normal feature refreshes for that Echo.

The diagnostic uses the exact cached canonical entity ID and entityType ENTITY. It records all returned capability states, not just temperature and motion, so we can compare the actual Amazon response.

All other behavior remains as in v1.4.2. Preserve the existing /app/data session.json when deploying.
