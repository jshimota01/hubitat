# MYES Console v5.0.1

## Contents
- `index.html` — Environment Manager console UI.
- `myes.js` — reserved browser-side module entry; existing UI logic remains inline for this increment.

## Deploy
Copy all three files to the Web Station document root `/web/myes`, replacing the v5.0.0 staging files. Keep the files at the root of that directory; do not create an enclosing folder.

The page calls the NAS ES service through the same-origin path `/api/environment`. The NAS proxy/backend change is delivered separately in the companion backend patch folder. The page will not show live Hubitat data until that backend change is installed and its two Hubitat environment variables are configured.

## Scope of v5.0.1
This increment establishes the browser-to-NAS-to-Hubitat live API path. It does not redesign the interface or modify the Hubitat app. Matrix editing and command actions use the existing Hubitat app endpoints through the proxy; verify live reads before relying on write actions.
