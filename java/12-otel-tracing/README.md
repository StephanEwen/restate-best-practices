# 12 · OpenTelemetry tracing → Jaeger

**Goal:** see end-to-end traces of invocations (ingress → handler → child calls → state ops) in a
tracing backend.

Restate exports OpenTelemetry traces over **OTLP/gRPC**. Point it at any OTLP collector; here we use
**Jaeger all-in-one**, which has a built-in OTLP receiver and UI.

## 1. Start Jaeger

```bash
./jaeger.sh
```

```bash
docker run -d --name jaeger \
  -p 16686:16686 \   # Jaeger UI
  -p 4317:4317   \   # OTLP gRPC  (Restate sends here)
  -p 4318:4318   \   # OTLP HTTP
  jaegertracing/all-in-one:latest
```

> Requires the Docker daemon to be running. (On this machine Docker is installed but the daemon may
> be stopped — start Docker Desktop / `sudo service docker start` first.)

## 2. Run Restate with the tracing endpoint

```bash
./run-with-tracing.sh
```

It (re)starts the server with the OTLP endpoint and generates some traffic:

```bash
RESTATE_TRACING_ENDPOINT=http://localhost:4317 restate-server
# (equivalently:  restate-server --tracing-endpoint http://localhost:4317)
```

Config knobs:

| Setting | Env var / flag | Notes |
| ------- | -------------- | ----- |
| trace endpoint | `RESTATE_TRACING_ENDPOINT` / `--tracing-endpoint` | OTLP gRPC URL, e.g. `http://localhost:4317` |
| verbosity | `RESTATE_TRACING_FILTER` / `--tracing-filter` | e.g. `info` |
| file export | `--tracing-json-path <dir>` | write Jaeger-JSON files instead of/with OTLP |

(For the SDK side you can also attach an OpenTelemetry instance to the endpoint with
`Endpoint...withOpenTelemetry(otel)`, but the server-side export above is what produces the
invocation traces.)

## 3. View traces

Open the Jaeger UI at <http://localhost:16686>, pick the Restate service, and **Find Traces**. Each
invocation is a trace; spans carry attributes like `restate.invocation.id`, `restate.service.name`,
and `restate.handler.name`, and child calls nest under their parent. Trigger more by invoking any
handler from the Restate UI Playground (<http://localhost:9070>) — or via curl:

```bash
curl -s http://localhost:8080/SubscriptionService/subscribe \
  -H 'idempotency-key: trace-1' --json '{"user":"alice","plan":"pro"}'
```

## Key takeaways

- Restate emits OTLP/gRPC traces; set `RESTATE_TRACING_ENDPOINT` to your collector.
- Jaeger all-in-one (`4317` OTLP-gRPC, `16686` UI) is the quickest local backend.
- Traces correlate by `restate.invocation.id` and nest child calls — ideal for debugging workflows.

## Docs

- Tracing: <https://docs.restate.dev/operate/monitoring/tracing>
