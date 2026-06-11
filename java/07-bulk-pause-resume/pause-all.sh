#!/usr/bin/env bash
# BP7 — Bulk-pause every BackoffLoopService invocation (prefix match).
set -euo pipefail

restate -y invocations pause BackoffLoopService
echo
echo "Paused. Verify:  restate invocations list"
