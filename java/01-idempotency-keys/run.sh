#!/usr/bin/env bash
# BP1 — Idempotency keys from the ingress.
# Prereq: app (:9080) + restate-server running and the deployment registered. See ../README.md.
set -euo pipefail

ING=${ING:-http://localhost:8080}
KEY="signup-alice-$(date +%s)"

echo "# 1) First call with key '$KEY' -> runs handler"
curl -s "$ING/SubscriptionService/subscribe" \
  -H "idempotency-key: $KEY" \
  --json '{"user":"alice","plan":"pro"}'; echo

echo "# 2) Same key again -> SAME subscriptionId, handler NOT re-run (cached)"
curl -s "$ING/SubscriptionService/subscribe" \
  -H "idempotency-key: $KEY" \
  --json '{"user":"alice","plan":"pro"}'; echo

echo "# 3) Different key -> NEW subscriptionId, handler runs again"
curl -s "$ING/SubscriptionService/subscribe" \
  -H "idempotency-key: ${KEY}-RETRY" \
  --json '{"user":"alice","plan":"pro"}'; echo

echo
echo "Compare the two subscriptionIds for (1) and (2): they should be identical."
echo "Look at ../.run/app.log — 'provisioning' prints for (1) and (3) but NOT (2)."
