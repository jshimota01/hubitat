# Kasa NAS API Service v0.1.8-dev

This is the API-only Docker service. The browser Console is deployed separately through Synology Web Station.

## Preserve live data
Do not replace the live `.env`, `data/`, or existing runtime state during deployment. This package contains `.env.example` only and no `data/` directory. The existing `config/inventory-baseline-v3.csv` is a read-only project reference input.

## Network
The service defaults to `127.0.0.1:4180`. Keep host networking enabled for the current LAN discovery implementation. Web Station's reverse proxy should forward `/api/` requests to `http://127.0.0.1:4180/api/`, preserving the `/api/` path and query string. The Console uses same-origin requests and `/api/stream` Server-Sent Events.

## Local validation
`npm run check` verifies JavaScript syntax. The service was also started locally with a test-only token; login, authenticated health, and snapshot responses succeeded. A Docker image build and Synology deployment have not yet been performed.

## Important functional scope
This release separates website hosting from the API process. It does not implement the proposed Hubitat Parent API integration. The existing discovery implementation remains in the NAS service unchanged; do not treat this packaging change as a change in discovery ownership or workflow.
