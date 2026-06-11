#!/usr/bin/env bash
# BP8 — Start a long invocation, then cancel it gracefully (compensation runs).
# Prereq: app (:9080) + restate-server running and registered. See ../README.md.
set -euo pipefail

ING=${ING:-http://localhost:8080}

echo "=== Start a long-running CancellationService.process (one-way) ==="
RESP=$(curl -s "$ING/CancellationService/process/send" --json '"payment-123"')
echo "$RESP"
INV=$(printf '%s' "$RESP" | sed -n 's/.*"invocationId":"\([^"]*\)".*/\1/p')
echo "invocationId = ${INV:-<unknown>}"
echo

sleep 3
echo "=== Cancel it gracefully (watch ../.run/app.log for the 'rolling back' compensation line) ==="
if [ -n "${INV:-}" ]; then
  restate -y invocations cancel "$INV"
else
  restate -y invocations cancel CancellationService/process
fi
echo
echo "For a FORCEFUL stop that SKIPS compensation, you would instead use:"
echo "  restate -y invocations cancel --kill <invocationId>   # or: restate invocations kill <id>"
