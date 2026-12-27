#!/bin/sh

LOG="/volume1/docker/restore-ama-network.log"
IFACE="ovs_eth1"
IP="192.168.1.23"
GATEWAY="192.168.1.1"
TABLE="123"
PRIORITY="100"
AMA_DIR="/volume1/docker/alexa-manager-advanced"

log() {
    echo "$(date '+%Y-%m-%d %H:%M:%S') $*" >> "$LOG"
}

log "===== AMA network recovery started ====="

# Wait for DSM to initialize ovs_eth1 and its primary address.
READY=0
COUNT=0
while [ "$COUNT" -lt 120 ]; do
    if ip link show "$IFACE" >/dev/null 2>&1 &&
       ip -o -4 addr show dev "$IFACE" | grep -q '192.168.1.22/24'; then
        READY=1
        break
    fi
    sleep 2
    COUNT=$((COUNT + 1))
done

if [ "$READY" -ne 1 ]; then
    log "ERROR: $IFACE did not become ready within 240 seconds"
    exit 1
fi

# Restore the secondary address only if it is missing.
if ! ip -o -4 addr show dev "$IFACE" | grep -q '192.168.1.23/24'; then
    ip addr add "$IP/24" dev "$IFACE" || {
        log "ERROR: unable to add $IP to $IFACE"
        exit 1
    }
    log "Added $IP to $IFACE"
else
    log "$IP already present"
fi

# Restore the dedicated routing table.
ip route replace 192.168.1.0/24 dev "$IFACE" src "$IP" table "$TABLE" || {
    log "ERROR: unable to set subnet route in table $TABLE"
    exit 1
}

ip route replace default via "$GATEWAY" dev "$IFACE" table "$TABLE" || {
    log "ERROR: unable to set default route in table $TABLE"
    exit 1
}

# Add the source policy rule only if it is not already present.
if ! ip rule show | grep -q "from $IP lookup $TABLE"; then
    ip rule add priority "$PRIORITY" from "$IP/32" table "$TABLE" || {
        log "ERROR: unable to add policy routing rule"
        exit 1
    }
    log "Added source policy rule for $IP"
else
    log "Source policy rule already present"
fi

# Verify that traffic sourced from .23 uses ovs_eth1 and table 123.
ROUTE="$(ip route get "$GATEWAY" from "$IP" 2>&1)"
echo "$ROUTE" >> "$LOG"

echo "$ROUTE" | grep -q "dev $IFACE" || {
    log "ERROR: route verification failed"
    exit 1
}

log "Network address and routing verified"

# Wait for Docker to become available.
COUNT=0
while [ "$COUNT" -lt 120 ]; do
    if docker info >/dev/null 2>&1; then
        break
    fi
    sleep 2
    COUNT=$((COUNT + 1))
done

if ! docker info >/dev/null 2>&1; then
    log "ERROR: Docker did not become ready within 240 seconds"
    exit 1
fi

# Start AMA only after its required host address and routing are ready.
cd "$AMA_DIR" || {
    log "ERROR: cannot access $AMA_DIR"
    exit 1
}

docker compose up -d >> "$LOG" 2>&1 || {
    log "ERROR: AMA Compose startup failed"
    exit 1
}

log "AMA Compose startup command completed"
log "===== AMA network recovery finished ====="
