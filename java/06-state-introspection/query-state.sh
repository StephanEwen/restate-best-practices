#!/usr/bin/env bash
# BP6 — Introspect CounterObject state via the SQL API (CLI + HTTP).
set -euo pipefail

echo "=== restate sql: all CounterObject state ==="
restate sql "SELECT service_name, service_key, key, value_utf8 FROM state WHERE service_name = 'CounterObject' ORDER BY service_key"

echo
echo "=== restate sql: one object key (home) ==="
restate sql "SELECT key, value_utf8 FROM state WHERE service_name = 'CounterObject' AND service_key = 'home'"

echo
echo "=== admin SQL over HTTP (:9070/query) ==="
curl -s http://localhost:9070/query \
  -H 'content-type: application/json' \
  --json '{"query":"SELECT service_key, value_utf8 FROM state WHERE service_name = '\''CounterObject'\'' ORDER BY service_key"}'
echo
