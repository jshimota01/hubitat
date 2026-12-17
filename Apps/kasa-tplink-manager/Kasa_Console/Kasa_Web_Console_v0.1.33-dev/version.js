'use strict';
// Sole authoritative runtime version for the Kasa Web Console.
window.KASA_CONSOLE_VERSION = '0.1.33-dev';

// Load the application with a cache key derived from this version.
const appScript = document.createElement('script');
appScript.src = `/app.js?v=${encodeURIComponent(window.KASA_CONSOLE_VERSION)}`;
document.head.appendChild(appScript);
