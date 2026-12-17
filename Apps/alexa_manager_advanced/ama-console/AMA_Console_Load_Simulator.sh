#!/usr/bin/env bash
# AMA Console v0.7.67 startup HTTP-load simulator
# Replays the same NAS API request sequence and concurrency as initializeConsole().
# It does not modify NAS state. The optional legacy-settings PATCH is browser-local
# and is intentionally not fabricated by this NAS-side simulator.
set -u

API_BASE="${AMA_API_BASE:-}"
API_KEY="${AMA_API_KEY:-}"
OUT_DIR="${AMA_SIM_OUTPUT_DIR:-./ama-console-sim-$(date +%Y%m%d-%H%M%S)}"

if [[ -z "$API_BASE" ]]; then
  read -r -p "AMA API base URL (e.g. https://alexa.e-wiz.com): " API_BASE
fi
API_BASE="${API_BASE%/}"
if [[ -z "$API_KEY" ]]; then
  read -r -s -p "AMA API key: " API_KEY
  printf '\n'
fi
if [[ -z "$API_BASE" || -z "$API_KEY" ]]; then
  echo "ERROR: API base URL and API key are required." >&2
  exit 2
fi
if ! command -v curl >/dev/null 2>&1; then
  echo "ERROR: curl is required." >&2
  exit 2
fi

mkdir -p "$OUT_DIR"
SUMMARY="$OUT_DIR/timings.txt"
: > "$SUMMARY"
START_EPOCH=$(date +%s)
START_NS=$(date +%s%N 2>/dev/null || echo 0)

printf 'AMA Console startup simulator\n' | tee -a "$SUMMARY"
printf 'API: %s\nStarted: %s\n' "$API_BASE" "$(date -Is)" | tee -a "$SUMMARY"
printf 'Sequence: settings + five cached inventories in parallel; then console status; then Alexa Event Gateway status.\n\n' | tee -a "$SUMMARY"

request() {
  local label="$1" path="$2" method="${3:-GET}" body="${4:-}"
  local safe file metrics code
  safe=$(printf '%s' "$label" | tr -cs 'A-Za-z0-9._-' '_')
  file="$OUT_DIR/${safe}.json"
  if [[ "$method" == "GET" ]]; then
    metrics=$(curl -sS --connect-timeout 10 --max-time 90 \
      -H "Authorization: Bearer $API_KEY" -H 'Accept: application/json' \
      -o "$file" -w 'HTTP=%{http_code} BYTES=%{size_download} TTFB=%{time_starttransfer}s TOTAL=%{time_total}s' \
      "$API_BASE$path" 2>"$OUT_DIR/${safe}.err")
    code=$?
  else
    metrics=$(curl -sS --connect-timeout 10 --max-time 90 \
      -X "$method" -H "Authorization: Bearer $API_KEY" -H 'Accept: application/json' \
      -H 'Content-Type: application/json' --data "$body" \
      -o "$file" -w 'HTTP=%{http_code} BYTES=%{size_download} TTFB=%{time_starttransfer}s TOTAL=%{time_total}s' \
      "$API_BASE$path" 2>"$OUT_DIR/${safe}.err")
    code=$?
  fi
  if [[ $code -eq 0 ]]; then
    printf '%-34s %-6s %s\n' "$label" "$method" "$metrics" > "$OUT_DIR/${safe}.result"
  else
    printf '%-34s %-6s CURL_EXIT=%s %s\n' "$label" "$method" "$code" "$(cat "$OUT_DIR/${safe}.err" 2>/dev/null)" > "$OUT_DIR/${safe}.result"
  fi
}

# Match v0.7.67 initializeConsole(): settings and all five inventory-domain
# requests start independently and concurrently.
PARALLEL_START=$(date +%s%N 2>/dev/null || echo 0)
request 'settings' '/v1/console/settings' & p1=$!
request 'hubitat-inventory' '/v1/hubitat/inventory' & p2=$!
request 'amazon-inventory' '/v1/amazon/inventory' & p3=$!
request 'alexa-groups' '/v1/amazon/groups' & p4=$!
request 'ama-devices' '/v1/devices' & p5=$!
request 'device-relationships' '/v1/inventory/relationships' & p6=$!
wait "$p1"; wait "$p2"; wait "$p3"; wait "$p4"; wait "$p5"; wait "$p6"
PARALLEL_END=$(date +%s%N 2>/dev/null || echo 0)

printf 'PARALLEL PHASE (settings + five inventories): ' | tee -a "$SUMMARY"
if [[ "$PARALLEL_START" =~ ^[0-9]+$ && "$PARALLEL_END" =~ ^[0-9]+$ ]] && (( PARALLEL_END > PARALLEL_START )); then
  awk -v a="$PARALLEL_START" -v b="$PARALLEL_END" 'BEGIN{printf "%.3f seconds\n\n",(b-a)/1000000000}' | tee -a "$SUMMARY"
else
  printf 'completed\n\n' | tee -a "$SUMMARY"
fi

# Console waits for both initial tasks, renders inventory, then requests cached status.
request 'console-status' '/v1/console/status'
# The browser starts this request asynchronously immediately after status rendering.
request 'alexa-event-gateway-status' '/v1/alexa/events/status'

for f in "$OUT_DIR"/*.result; do [[ -f "$f" ]] && cat "$f"; done | tee -a "$SUMMARY"

END_EPOCH=$(date +%s)
END_NS=$(date +%s%N 2>/dev/null || echo 0)
printf '\nTOTAL SCRIPT ELAPSED: %s seconds (whole-second wall clock)\n' "$((END_EPOCH-START_EPOCH))" | tee -a "$SUMMARY"
printf 'Finished: %s\n' "$(date -Is)" | tee -a "$SUMMARY"

cat <<'NOTE' | tee -a "$SUMMARY"

INTERPRETATION / LIMITS
- This replays the v0.7.67 NAS HTTP request sequence and concurrency. It records each request's HTTP status, response bytes, time-to-first-byte, and total time.
- It does not reproduce browser JavaScript execution, DOM rendering, localStorage reads, or the actual screen becoming usable.
- Legacy settings migration is conditional on keys found in that specific browser's localStorage. This script cannot read that browser storage and therefore does not invent or send a PATCH.
- The Alexa Event Gateway status request is launched after /v1/console/status, matching the Console's post-status asynchronous request as closely as a command-line test can.
- No refresh endpoints or mutating requests are called; this is a read-only load simulation.
NOTE

printf '\nResults saved in: %s\n' "$OUT_DIR"
