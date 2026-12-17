AMA NAS Service v0.9.29 current release package.

Adds explicit per-device Alexa function selection during Console Approval, persists those selections in NAS Console settings, and records the exact Alexa interface names included in AddOrUpdateReport. For a dimmable light, the expected interfaces include Alexa.PowerController and Alexa.BrightnessController.

Historical release notes are retained below. Deploy source using the existing Docker Compose workflow. Preserve the live .env and /data directory.
