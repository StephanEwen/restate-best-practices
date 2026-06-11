#!/usr/bin/env bash
# BP7 — Bulk-resume every BackoffLoopService invocation (after fixing FIXED=true + restarting the app).
set -euo pipefail

restate -y invocations resume BackoffLoopService
echo
echo "Resumed. They run on the new code and complete. Verify:  restate invocations list"
