AMA NAS Service v0.9.44 current release package.

This release adds an authenticated, manual, read-only Amazon voice-history retrieval endpoint for inspecting all records Amazon makes available through the customer-history endpoint.

Endpoint: POST /v1/amazon/voice-history/refresh
Authentication: Authorization: Bearer <AMA_API_KEY>

No scheduled polling, persistence, deduplication, transcript filtering, Hubitat forwarding, or Alexa command-pipeline changes are included.

Deployment: preserve the live .env file, persistent data/ directory, and node_modules/ during deployment. Replace application source/package files only and rebuild/restart using the existing Docker Compose procedure.

Release: NAS v0.9.44. Hubitat Parent and AMA Console do not require changes.
