AMA Console v0.8.14 — Progressive Commissioning Funnel

Deploy the included index.html into the existing AMA Console Web Station document root, replacing the current index.html. Back up the current file first. No console-config.js or NAS configuration replacement is required.

After deployment, hard-refresh the browser (Ctrl+F5). Existing Intelligence milestones, device assignments, proposed Alexa names, room/group mappings, and approvals remain stored through the existing AMA NAS Console Settings API. This release does not reset or overwrite those settings.

Commissioning flow:
- Preparation passes only READY and READY WITH LIMITATIONS devices into Identity. Devices held in Preparation remain visible in the Preparation readiness table with their reason.
- Step 3A displays each prepared candidate and explicitly marks it PASS — Advances to Step 3B.
- Step 3B displays every Preparation survivor. Legacy Echo Skill, existing AMA exposure, and other unavailable/already-connected exposure states are HARD STOP and are excluded from Step 3C. Duplicate/similar names remain warnings and do not stop advancement.
- Step 3C displays only Step 3B survivors. Voice warnings are advisory; all displayed devices advance to Approval.
- Step 4A displays only devices that survived the prior stages. Approval remains an explicit user decision. Step 4B contains only approved eligible devices.

Inventory records are not deleted when a device is stopped. A stopped device remains visible in the stage where it failed, with its reason. The stage candidate lists are derived from current inventory and current exposure relationships; they are not destructive changes to inventory.

This is a Console-only update. No Hubitat Parent changes are required. Do not replace NAS .env, data/, Amazon authentication state, endpoint inventory, or other persisted NAS data.
