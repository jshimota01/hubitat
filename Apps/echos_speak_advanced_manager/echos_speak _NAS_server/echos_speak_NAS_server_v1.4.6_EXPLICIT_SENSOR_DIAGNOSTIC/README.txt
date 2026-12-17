Echos Speak NAS Server v1.4.6 - Explicit Sensor Diagnostic Pairing

Production sensor discovery and refresh behavior is unchanged. The production cache
continues to pair modern UUID entityId values with ENTITY and legacy applianceId /
applianceKey values with APPLIANCE. Each production query remains scoped to one ID.

Sensor diagnostics now require BOTH entityId and entityType explicitly. The
diagnostic rejects mismatched UUID/type combinations before making an Amazon call,
logs the exact stateRequests JSON body, and returns that body with the result.

Example: Office Echo Left w/Clock (UUID / ENTITY)
POST /api/command:
{
  "serialNumber": "G6G22N063482007T",
  "command": "diagnoseSensorEntityMotion",
  "entityType": "ENTITY",
  "entityId": "c2a7cfa2-6885-4a4c-ad2e-95bdd4ef5870"
}

Example legacy pairing (APPLIANCE):
{
  "serialNumber": "YOUR_ECHO_SERIAL",
  "command": "diagnoseSensorEntity",
  "entityType": "APPLIANCE",
  "entityId": "AAA_SonarCloudService_..."
}

Retrieve results using diagnoseSensorEntityMotionResult or
diagnoseSensorEntityResult with the same serialNumber and entityType. For a result
request, entityType may be supplied at the top level or inside payload. The default
result lookup type remains ENTITY for compatibility.

The diagnostic does not change the discovery cache or production sensor-query
behavior. No Amazon request is made by validation failures.

Preserve the existing /app/data/session.json when deploying. This archive does not
contain the Amazon session.
