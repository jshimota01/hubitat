Echos Speak Device Manager Group

Included complete Hubitat source files:
- Device Manager Parent v4.0.8
- Standard Device Driver v4.0.3 (unchanged baseline)
- W/Sensors Device Driver v4.0.4 (unchanged baseline)

The parent now uses immediate NAS acknowledgements and a one-shot delayed result retrieval for both initial capability bootstrap and routine live feature-state refresh. The 60-second successful capability-fetch cooldown is preserved. Playback refresh remains separate from feature-state completion.

Install the Parent and both drivers as complete source replacements in Hubitat. The NAS package and Server Status Tile driver are delivered separately.
