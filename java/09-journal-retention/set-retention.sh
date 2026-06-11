#!/usr/bin/env bash
# BP9 — TEMPORARY runtime override of journal retention.
#
# The source of truth is in code: App.java sets CounterUtilObject's journal retention to 0 via
# `cfg.journalRetention(Duration.ZERO)`. This script shows the `patch` escape hatch: temporarily
# bump retention up (e.g. to debug an incident). It is reset to the in-code value on the next
# deployment — do NOT use it as the source of truth.
set -euo pipefail

echo "=== Current (from code: journal retention 0s) ==="
restate services config view CounterUtilObject || true

echo
echo "=== TEMPORARILY extend journal retention to 1h (e.g. to debug) ==="
restate -y services config patch CounterUtilObject --journal-retention 1h

echo
echo "=== After the override ==="
restate services config view CounterUtilObject
echo
echo "Re-register the deployment to reset retention back to the in-code value (0s)."
echo "OrderWorkflow keeps its configured retention:"
restate services config view OrderWorkflow
