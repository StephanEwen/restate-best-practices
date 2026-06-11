#!/usr/bin/env bash
# BP12 — (Re)start restate-server with OTLP tracing to Jaeger and generate some traffic.
# Restarts the server, so it stops a plain server started from the root README.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
RUN="$ROOT/.run"
ING=${ING:-http://localhost:8080}
mkdir -p "$RUN"

if ! curl -sf http://localhost:16686 >/dev/null 2>&1; then
  echo "Jaeger UI not reachable on :16686 — run ./jaeger.sh first."; exit 1
fi

echo "=== Stop any running server, restart it with tracing ==="
for p in "$RUN/server.pid" "$RUN/server-signed.pid"; do
  [ -f "$p" ] && kill "$(cat "$p")" 2>/dev/null || true
done
sleep 2

RESTATE_BASE_DIR="$RUN/restate-data" \
RESTATE_TRACING_ENDPOINT=http://localhost:4317 \
RESTATE_TRACING_FILTER=info \
  nohup restate-server > "$RUN/server-tracing.log" 2>&1 &
echo $! > "$RUN/server.pid"

echo "=== Wait for admin, re-register, generate traffic ==="
for i in $(seq 1 30); do curl -sf http://localhost:9070/health >/dev/null 2>&1 && break; sleep 1; done
restate -y deployments register http://localhost:9080 --force >/dev/null || true

for i in 1 2 3; do
  curl -s "$ING/SubscriptionService/subscribe" -H "idempotency-key: trace-$i" \
    --json '{"user":"alice","plan":"pro"}' >/dev/null
  curl -s "$ING/DeterminismService/demo" --json '"trace"' >/dev/null
done

echo "Done. Open Jaeger at http://localhost:16686, select the Restate service, and Find Traces."
