#!/usr/bin/env bash
# BP6 — Create state across many CounterObject keys (calls fired in the background).
# Prereq: app (:9080) + restate-server running and registered. See ../README.md.
set -euo pipefail

ING=${ING:-http://localhost:8080}
KEYS=(home about pricing docs blog login signup careers contact status changelog dashboard)

echo "Creating state for ${#KEYS[@]} CounterObject keys..."
for k in "${KEYS[@]}"; do
  amount=$(( (RANDOM % 50) + 1 ))
  curl -s "$ING/CounterObject/$k/add" --json "$amount" >/dev/null &
done
wait
echo "Done. Now run ./query-state.sh or open the UI State tab (http://localhost:9070)."
