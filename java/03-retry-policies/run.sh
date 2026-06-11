#!/usr/bin/env bash
# BP3 — Watch the per-service retry policy pause an invocation after 5 attempts.
# Prereq: app (:9080) + restate-server running and registered. See ../README.md.
set -euo pipefail

ING=${ING:-http://localhost:8080}

echo "=== Send a process invocation (it will fail + retry while SIMULATE_BUG=true) ==="
curl -s "$ING/RetryDemoService/process/send" --json '"order-42"'; echo
echo
echo "The service policy (App.java) allows 5 attempts with exponential backoff, then PAUSES."
echo "Watch it (Ctrl-C to stop):"
echo "  restate invocations list"
echo
echo "Polling status for ~40s..."
for i in $(seq 1 8); do
  sleep 5
  restate invocations list 2>&1 | grep -iE "ID|RetryDemoService" | head -5 || true
  echo "---"
done
echo
echo "Once it shows 'paused': fix RetryDemoService.java (SIMULATE_BUG=false), then rebuild + restart"
echo "the app (./gradlew run). No re-registration needed — the manifest is unchanged. Then resume:"
echo "  restate -y invocations resume RetryDemoService"
