#!/usr/bin/env bash
# BP2 — Terminal vs retryable errors.
# Prereq: app (:9080) + restate-server running and registered. See ../README.md.
set -euo pipefail

ING=${ING:-http://localhost:8080}

echo "=== callClassified: 404 -> TerminalException, fails fast (request/response) ==="
curl -s -i "$ING/FlakyApiService/callClassified" --json '""' | head -20
echo

echo "=== callNaive: 404 treated as retryable -> retries forever. Send it one-way. ==="
curl -s "$ING/FlakyApiService/callNaive/send" --json '""'; echo
echo
echo "Give it a few seconds to accumulate retries, then list it:"
sleep 6
restate invocations list 2>&1 | grep -i -E "ID|FlakyApiService|callNaive" | head -10 || true
echo
echo "It is stuck retrying. Cancel it to clean up:"
echo "  restate -y invocations cancel FlakyApiService/callNaive"
