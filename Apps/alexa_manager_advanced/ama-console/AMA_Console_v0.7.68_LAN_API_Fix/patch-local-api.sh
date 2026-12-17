#!/bin/sh
set -eu
CONFIG="/volume1/web/myama/console-config.js"
if [ ! -f "$CONFIG" ]; then echo "ERROR: $CONFIG not found"; exit 1; fi
if ! grep -q "apiKey" "$CONFIG"; then echo "ERROR: Existing private apiKey entry not found; refusing to modify config."; exit 1; fi
if ! grep -Fq "apiBase: 'https://alexa.e-wiz.com/api'" "$CONFIG"; then
  if grep -Fq "apiBase: 'http://192.168.1.23:4100/api'" "$CONFIG"; then
    echo "Local API address is already configured. No change needed."
    exit 0
  fi
  echo "ERROR: Expected apiBase setting not found; refusing to modify config."
  exit 1
fi
BACKUP="$CONFIG.bak-$(date +%Y%m%d-%H%M%S)"
cp -p "$CONFIG" "$BACKUP"
TEMP="$CONFIG.tmp.$$"
sed "s#apiBase: 'https://alexa.e-wiz.com/api'#apiBase: 'http://192.168.1.23:4100/api'#" "$CONFIG" > "$TEMP"
if ! grep -Fq "apiBase: 'http://192.168.1.23:4100/api'" "$TEMP"; then
  rm -f "$TEMP"
  echo "ERROR: API address update did not verify; original config is untouched."
  exit 1
fi
cat "$TEMP" > "$CONFIG"
rm -f "$TEMP"
echo "Updated only apiBase in $CONFIG"
echo "Existing API key preserved."
echo "Backup: $BACKUP"
