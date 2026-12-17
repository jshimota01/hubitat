Echos Speak NAS Server v1.4.5 - Sensor Entity ID Fix

This release fixes sensor entity selection and diagnostic input handling. Alexa discovery's modern entityId UUID is preferred over the legacy applianceId. Modern IDs are queried as ENTITY; legacy fallback IDs are queried as APPLIANCE. Exactly one ID is queried per Echo.

To run an explicit motion test for Office Echo Left w/Clock:
POST /api/command with JSON:
{
  "serialNumber": "G6G22N063482007T",
  "command": "diagnoseSensorEntityMotion",
  "entityId": "c2a7cfa2-6885-4a4c-ad2e-95bdd4ef5870"
}

Retrieve the result with command diagnoseSensorEntityMotionResult and the same serialNumber. The explicit ID is used only for the diagnostic; it does not change the discovery cache. Run GET /api/devices after deployment to refresh the cache before testing normal production sensor queries.

Preserve the existing /app/data/session.json when deploying. This archive does not contain the Amazon session.
