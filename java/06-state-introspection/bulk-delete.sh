#!/usr/bin/env bash
# BP6 — Bulk-delete Virtual Object state with the CLI.
set -euo pipefail

echo "Before:"
restate sql "SELECT count(*) AS keys FROM state WHERE service_name = 'CounterObject'"

echo
echo "Clearing a single key (CounterObject/home)..."
restate -y state clear CounterObject/home

echo "Clearing ALL CounterObject keys..."
restate -y state clear CounterObject

echo
echo "After:"
restate sql "SELECT count(*) AS keys FROM state WHERE service_name = 'CounterObject'"
