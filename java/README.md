# Restate Best Practices — Java

A single Restate (Java SDK) project demonstrating **12 production best practices**, one per numbered
folder. Each folder has a focused `README.md` and, where useful, its own Java service(s) and shell
scripts. All the services are bound into **one endpoint** ([`App.java`](src/main/java/dev/restate/bp/app/App.java))
so you start everything once and then drive each demo.

Built on the official `restate example` java-gradle template (Restate SDK **2.6.0**, Java 17+).

## The 12 best practices

| # | Folder | What it shows |
| - | ------ | ------------- |
| 1 | [01-idempotency-keys](01-idempotency-keys/) | Idempotency keys from the ingress (HTTP header + Java client); why handler-to-handler needs none |
| 2 | [02-terminal-errors](02-terminal-errors/) | `TerminalException` vs retryable; classifying HTTP errors (404 → terminal, 5xx/429 → retry) |
| 3 | [03-retry-policies](03-retry-policies/) | Server / service / `ctx.run` retry policies, how they interact, pause vs kill, resume |
| 4 | [04-non-determinism](04-non-determinism/) | When in doubt wrap in `ctx.run`; built-in `ctx.random` / `ctx.sleep` and why they're cheaper |
| 5 | [05-review-non-determinism](05-review-non-determinism/) | Reviewing for non-determinism with the Restate Claude skill + a forced-replay test |
| 6 | [06-state-introspection](06-state-introspection/) | Introspect VO state via SQL API / UI; bulk-delete with `restate state clear` |
| 7 | [07-bulk-pause-resume](07-bulk-pause-resume/) | Bulk pause/resume invocations stuck in backoff (UI + CLI); fix-then-resume |
| 8 | [08-cancellation](08-cancellation/) | Cancellation → `TerminalException`; request-response vs send propagation; cancel vs kill |
| 9 | [09-journal-retention](09-journal-retention/) | Default + per-service journal retention; set a utility VO to zero; retention interactions |
| 10 | [10-versioning](10-versioning/) | Immutable deployments; safe vs breaking changes; rollout + the Kubernetes Operator |
| 11 | [11-request-signing](11-request-signing/) | Sign requests server-side, verify in the SDK with the public key |
| 12 | [12-otel-tracing](12-otel-tracing/) | Export OTLP traces to Jaeger (script to pull/run Jaeger) |

## Prerequisites

- **Java 17+** (the Gradle wrapper handles the toolchain) — verified with Temurin 21.
- **restate-server** and **restate** CLI on `PATH` (verified with 1.6.2). Install:
  `brew install restatedev/tap/restate-server restatedev/tap/restate`.
- **Docker** only for the optional bits: the replay test ([05](05-review-non-determinism/)) and
  Jaeger ([12](12-otel-tracing/)).

## The UI is your main entry point

The **Restate UI at <http://localhost:9070>** is the primary way to interact with Restate — register
deployments, invoke handlers from the built-in **Playground**, watch invocations and their journals,
browse/edit **State**, and cancel/pause/resume invocations. Each best-practice README leads with the
UI walkthrough.

The **CLI** (`restate …`) is the fallback for the same actions and is what the helper scripts use, so
demos are reproducible from a terminal. Either works; reach for the UI first.

## Quickstart

Two terminals:

```bash
# 0) Build
./gradlew build

# 1) Terminal A — the service app (binds all services on :9080)
./gradlew run
#    or, as a standalone launcher:
#    ./gradlew installDist && ./build/install/cap1_best_practices/bin/cap1_best_practices

# 2) Terminal B — the Restate server (ingress :8080, admin + UI :9070)
restate-server
```

Then **register the deployment** so Restate discovers the services:

- **UI (recommended):** open <http://localhost:9070>, go to **Deployments → Register deployment**,
  and enter `http://localhost:9080`.
- **CLI (fallback):** `restate -y deployments register http://localhost:9080`

### Smoke test

In the UI, open **SubscriptionService → `subscribe` → Playground**, send
`{"user":"alice","plan":"pro"}`, and read the response. Or from a terminal:

```bash
curl -s http://localhost:8080/SubscriptionService/subscribe \
  -H 'idempotency-key: hello' --json '{"user":"alice","plan":"pro"}'
# -> {"subscriptionId":"sub-...","user":"alice","plan":"pro"}
```

Then jump into any folder's README, e.g. [01-idempotency-keys](01-idempotency-keys/). The scripts
(`./run.sh`, …) are CLI shortcuts for the same walkthroughs.

## Some demos use their own server config

A few best practices start the server with a specific config or env (they say so in their README):

- [03](03-retry-policies/) and [09](09-journal-retention/) ship a `server-config.toml`
  (`restate-server --config-file <file>`).
- [11](11-request-signing/) and [12](12-otel-tracing/) start the server with extra env vars.

Run those one at a time (only one `restate-server` can hold the default ports). The helper scripts
keep server data under `.run/restate-data` and logs/pids under `.run/`.

## AI tooling (Restate Claude skill)

This project has the Restate plugin enabled ([`.claude/settings.json`](.claude/settings.json) →
`restatedev@restatedev-plugin`), with the Java pitfalls reference at
[`.aiassistant/rules/java-api-and-pitfalls.md`](.aiassistant/rules/java-api-and-pitfalls.md). See
[05-review-non-determinism](05-review-non-determinism/) for using it. Plugin repo:
<https://github.com/restatedev/skills>.

## Stop / clean up

```bash
# stop background processes started by the scripts
kill "$(cat .run/app.pid 2>/dev/null)" "$(cat .run/server.pid 2>/dev/null)" 2>/dev/null || true
# wipe local server data for a clean slate
rm -rf .run/restate-data
```

## Project layout

```
build.gradle.kts          # sourceSets wire every NN-*/src/main/java into one app; mainClass = App
src/main/java/.../app/App.java   # binds all services on :9080 (+ BP3 retry policy, BP11 signing)
NN-<topic>/
  README.md               # the best practice, how to run it, what to observe
  src/main/java/...        # the service(s) for that topic
  *.sh / *.toml            # scripts and configs for that topic
```
