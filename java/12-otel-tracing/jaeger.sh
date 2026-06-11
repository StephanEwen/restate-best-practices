#!/usr/bin/env bash
# BP12 — Start Jaeger all-in-one to receive Restate's OTLP traces.
# Requires a running Docker daemon.
set -euo pipefail

if ! docker info >/dev/null 2>&1; then
  echo "Docker daemon is not running. Start Docker Desktop or: sudo service docker start"
  exit 1
fi

docker rm -f jaeger >/dev/null 2>&1 || true
docker run -d --name jaeger \
  -p 16686:16686 \
  -p 4317:4317 \
  -p 4318:4318 \
  jaegertracing/all-in-one:latest

echo "Jaeger started:"
echo "  UI:        http://localhost:16686"
echo "  OTLP gRPC: localhost:4317   (set RESTATE_TRACING_ENDPOINT=http://localhost:4317)"
echo
echo "Next: ./run-with-tracing.sh"
