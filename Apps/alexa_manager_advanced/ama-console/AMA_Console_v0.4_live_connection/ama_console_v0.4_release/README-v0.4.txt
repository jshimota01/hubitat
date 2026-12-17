AMA Console v0.4 — Live connection foundation

This is the first live-data increment built on the approved prototype v0.3. It deliberately does not implement future device commands or capability mappings. It reads the actual Hubitat inventory and management/exposure observations, then shows them in the existing Console structure.

The initial live connection path is: Browser Console -> AMA NAS API -> registered Hubitat Parent endpoints. The Parent remains the source of truth and continues to own its existing NAS URL/API key. The Parent registers its own tokenized endpoints during initialization; the Console does not require manual token entry.

The Console API key is embedded in website/console-config.js for this private application, per the owner's explicit preference. Preserve that configuration during future UI changes.

Read DEPLOY-v0.4.txt before deploying. The package is a source update, not a replacement of live .env or persistent data.
