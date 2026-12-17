# AMA NAS Service v0.9.29

## Explicit Alexa exposure function selection and diagnostics
- Console Step 4A now displays each supported Alexa function for each device. All supported functions are selected by default; the user can explicitly include or exclude individual functions before approval.
- Per-device function selections persist in the NAS-owned Console settings document.
- Exposure responses, activity records, and NAS logs identify the normalized endpoint capabilities and exact Alexa interfaces sent in AddOrUpdateReport. This makes it possible to distinguish a Console selection problem from an Alexa-side discovery/update problem.
- The BrightnessController adapter remains in place. For a dimmable light, select both Switch / PowerController and Switch Level / BrightnessController.

## Deployment
1. Back up the NAS source tree and live `data/` directory.
2. Replace source files from this package. Preserve `.env`, `data/`, and `node_modules/`.
3. Run `npm run check` and `npm test`.
4. Rebuild/restart with `docker compose up -d --build`.
5. Confirm `/api/health` reports `0.9.29`.
6. Deploy Console v0.8.22 `index.html` and documentation. Hubitat Parent remains v0.7.39.
7. In Device Management → Approval & Exposure → Step 4A, verify the intended Alexa functions are checked before approval. Step 4B shows the selected function list.
8. After exposure, inspect the Console batch result or NAS log for `Alexa.BrightnessController` in the advertised interface list.

This source package excludes live secrets and runtime data. Do not replace `.env` or `data/` during source deployment.
