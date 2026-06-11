#!/usr/bin/env bash
# BP7 — Fire N one-way BackoffLoopService invocations that get stuck retrying.
# Usage: ./spawn.sh [count]   (default 20)
set -euo pipefail

ING=${ING:-http://localhost:8080}
N=${1:-20}

echo "Spawning $N stuck invocations..."
for i in $(seq 1 "$N"); do
  curl -s "$ING/BackoffLoopService/run/send" --json "\"job-$i\"" >/dev/null &
done
wait
echo "Done. Inspect with:  restate invocations list"
echo "Then bulk-pause with: ./pause-all.sh"
