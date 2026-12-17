# AMA NAS Service v0.9.4 — Complete Contact Sensor

This release completes the Alexa Contact Sensor path on the v0.8.7-based NAS foundation.

## Capability behavior

- **Contact state:** Hubitat `contact=open` maps to Alexa `detectionState=DETECTED`; `contact=closed` maps to `NOT_DETECTED`.
- **Discovery:** advertises `Alexa.ContactSensor`, `retrievable=true`, and `proactivelyReported=true` only after the Alexa Event Gateway credentials and customer grant are ready. Before that, discovery remains available but does not claim proactive reporting.
- **ReportState:** returns the current stored contact state with the original Hubitat sample timestamp and `Alexa.EndpointHealth.connectivity`.
- **ChangeReport:** sends the changed contact property and includes unchanged state properties as context. The Hubitat event timestamp is retained; duplicate state events do not create duplicate reports.
- **Initial sensor state:** after discovery, AMA sends a `PERIODIC_POLL` ChangeReport containing the known contact state. This is important for low-power sensors that cannot answer a live poll immediately.
- **Endpoint health:** consumes the optional Hubitat `healthStatus` attribute when the Parent finds it on the device. `online` maps to `OK`; `offline` maps to `UNREACHABLE`. Unknown values do not fabricate a connectivity transition.
- **Battery:** remains visible as Hubitat source information, but this release does not advertise an unsupported Alexa battery interface.

## Alexa Event Gateway authorization

Proactive ChangeReport requires the separate Login with Amazon Event Gateway grant. It is not the same as the existing AMA account-linking OAuth credentials.

1. In the Alexa Developer Console, open the AMA skill's **PERMISSIONS** page.
2. Enable **Send Alexa Events**.
3. Under **Alexa Skill Messaging**, select **SHOW** and copy the **Alexa Client Id** and **Alexa Client Secret**.
4. Add these values to the existing NAS `.env` (do not replace the existing file):

   ```dotenv
   ALEXA_EVENT_CLIENT_ID=PASTE_ALEXA_CLIENT_ID_HERE
   ALEXA_EVENT_CLIENT_SECRET=PASTE_ALEXA_CLIENT_SECRET_HERE
   ALEXA_EVENT_GATEWAY_URL=https://api.amazonalexa.com/v3/events
   ```

5. Rebuild/restart the NAS service so Docker passes the new environment values into the container.
6. Re-enable the AMA skill in the Alexa app. This causes Alexa to send `Alexa.Authorization.AcceptGrant` with a short-lived authorization code. NAS exchanges it with LWA and stores the returned access/refresh token pair in `data/alexa-event-gateway.json`.
7. Confirm the Console's Contact Sensor support status changes to **SUPPORTED** after the NAS reports both `configured=true` and `permissionGrantStored=true`.
8. Run Alexa device discovery. For each enabled AMA Contact Sensor endpoint with a stored state, NAS sends the initial ChangeReport. Then open and close the contact sensor and confirm the subsequent ChangeReports in NAS logs.

The `ALEXA_EVENT_CLIENT_ID` and `ALEXA_EVENT_CLIENT_SECRET` are the event-messaging client credentials shown under the skill's Send Alexa Events permission. They are distinct from `OAUTH_CLIENT_ID` and `OAUTH_CLIENT_SECRET`, which remain the account-linking credentials.

## Persistent data

The new Event Gateway token store is written to `data/alexa-event-gateway.json` in the existing `./data:/app/data` bind mount. Per-property sample timestamps are written into the existing AMA endpoint registry records. Preserve the live `.env` and the entire `data/` directory during source replacement.

## Build and verification

- Node syntax checks: `npm run check`
- Automated suite: `npm test`
- Current result: **49 passed, 0 failed**.

Tests cover AcceptGrant exchange, refresh without refresh-token rotation, 401 refresh/retry, 429/503 retries, transport timeouts, Contact Sensor discovery, ReportState, initial ChangeReport, physical transitions, timestamp preservation, duplicate suppression, EndpointHealth, and preservation of the existing Switch/multi-capability behavior.

Live Hubitat Groovy compilation and actual Amazon Event Gateway delivery still require the real C-7, Developer Console permission, event-messaging credentials, and Alexa account re-authorization. The automated tests use mocked Amazon/LWA responses and do not claim a live Amazon delivery test.
