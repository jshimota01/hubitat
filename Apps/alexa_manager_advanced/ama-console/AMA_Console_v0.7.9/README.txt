AMA Console v0.7.9

This is an incremental update from v0.7.8. The Alexa Overview card now reads the NAS-owned AMA endpoint discovery count from nas.alexaDevices.discoveredCount in the live Console snapshot. This includes standalone AMA test endpoints and Hubitat-backed endpoints, and counts only enabled endpoints returned in an Alexa Discover response.

Requires AMA NAS Service v0.8.2 for the additive snapshot field. Deploy the flat contents of this archive to the existing myama Web Station directory. Preserve console-config.js values.
