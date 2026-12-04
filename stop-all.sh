#!/usr/bin/env bash
# Stops the services started by run-all.sh (uses the PID files in logs/).
cd "$(dirname "$0")"

SERVICES="api-gateway notification-service authorization-service fraud-service card-validation-service auth-service eureka-server"

for s in $SERVICES; do
    pidfile="logs/$s.pid"
    [ -f "$pidfile" ] || continue
    pid=$(cat "$pidfile")
    if kill -0 "$pid" 2>/dev/null; then
        echo "[stop-all] Stopping $s (pid $pid)..."
        kill "$pid"
        for _ in $(seq 1 15); do
            kill -0 "$pid" 2>/dev/null || break
            sleep 1
        done
        if kill -0 "$pid" 2>/dev/null; then
            echo "[stop-all] $s did not stop in 15 s, killing it."
            kill -9 "$pid"
        fi
    else
        echo "[stop-all] $s (pid $pid) is not running."
    fi
    rm -f "$pidfile"
done
echo "[stop-all] Done."
