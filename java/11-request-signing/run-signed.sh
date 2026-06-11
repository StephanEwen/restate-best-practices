#!/usr/bin/env bash
# BP11 — Start a SIGNED server + app on the default ports, register, and prove verification works.
# This restarts the server and app, so it stops any plain demo instances started from the root README.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
RUN="$ROOT/.run"
KEY="$RUN/identity/private.pem"

[ -f "$KEY" ] || { echo "Missing $KEY — run ./gen-keys.sh first."; exit 1; }

echo "=== Stop any running plain server/app ==="
for p in "$RUN/server.pid" "$RUN/app.pid" "$RUN/server-signed.pid" "$RUN/app-signed.pid"; do
  [ -f "$p" ] && kill "$(cat "$p")" 2>/dev/null || true
done
sleep 2

echo "=== Start restate-server WITH the signing key ==="
RESTATE_BASE_DIR="$RUN/restate-data" \
RESTATE_REQUEST_IDENTITY_PRIVATE_KEY_PEM_FILE="$KEY" \
  nohup restate-server > "$RUN/server-signed.log" 2>&1 &
echo $! > "$RUN/server-signed.pid"

echo "=== Wait for the server to log its public key ==="
PUBKEY=""
for i in $(seq 1 30); do
  PUBKEY=$(grep -oE 'publickeyv1_[A-Za-z0-9]+' "$RUN/server-signed.log" | head -1 || true)
  [ -n "$PUBKEY" ] && break
  sleep 1
done
[ -n "$PUBKEY" ] || { echo "Could not find publickeyv1_ in $RUN/server-signed.log"; tail -20 "$RUN/server-signed.log"; exit 1; }
echo "Server public key: $PUBKEY"

echo "=== Start the app WITH request identity verification enabled ==="
RESTATE_REQUEST_IDENTITY_KEY="$PUBKEY" \
  nohup "$ROOT/build/install/cap1_best_practices/bin/cap1_best_practices" > "$RUN/app-signed.log" 2>&1 &
echo $! > "$RUN/app-signed.pid"

echo "=== Wait for app + admin, then register ==="
for i in $(seq 1 30); do curl -sf http://localhost:9070/health >/dev/null 2>&1 && break; sleep 1; done
for i in $(seq 1 30); do grep -q "server started on port 9080" "$RUN/app-signed.log" && break; sleep 1; done
restate -y deployments register http://localhost:9080 --force >/dev/null
grep -q "Request identity verification ENABLED" "$RUN/app-signed.log" && echo "App: verification ENABLED"

echo
echo "=== UNSIGNED request straight to the endpoint (:9080) -> should be REJECTED ==="
curl -s -o /dev/null -w "HTTP %{http_code}\n" http://localhost:9080/PingService/ping --json '"hi"' || true

echo "=== Through the Restate ingress (:8080), which signs the request -> should WORK ==="
curl -s http://localhost:8080/PingService/ping --json '"hi"'; echo

echo
echo "Signed instances are running (pids in $RUN/*-signed.pid). To go back to the plain demo,"
echo "kill them and restart per the root README."
