# 09 · Journal retention

**Goal:** control how long Restate keeps the **journal** (the step-by-step record) of completed
invocations — long enough to debug, short enough to not pile up — and how to turn it off for noisy
utility services.

## The three retention windows

The retention period starts when an invocation **completes** (success or failure):

| Window | What it keeps | Default (server) |
| ------ | ------------- | ---------------- |
| **journal-retention** | the full step-by-step journal (for debugging / replay) | `1d` (server default; `7d` via [`server-config.toml`](server-config.toml)) |
| **idempotency-retention** | the idempotency key + cached response (see [BP1](../01-idempotency-keys/README.md)) | `1d` |
| **workflow-completion-retention** | a finished workflow's result, state and promises | `1d` |

**Interaction / clamping:** for a request **with an idempotency key**, `idempotency-retention` caps
`journal-retention`. For a **workflow `run`** handler, `workflow-completion-retention` caps
`journal-retention`. (You can't keep the journal longer than the result it describes.)

## 1. Server default

[`server-config.toml`](server-config.toml) sets a 7-day default:

```toml
default-journal-retention = "7d"
```

```bash
restate-server --config-file 09-journal-retention/server-config.toml
restate-server --dump-config | grep -i retention     # confirm
```

## 2. Override per service — in code

The demo: [`OrderWorkflow`](src/main/java/dev/restate/bp/retention/OrderWorkflow.java) calls the
utility [`CounterUtilObject`](src/main/java/dev/restate/bp/retention/CounterUtilObject.java) to
assign a sequence number. The workflow's journal is worth keeping; the counter's per-invocation
journals are pure noise once they return — so set **its** journal retention to **zero**.

Define this **in code** on the service configurator, so it ships with the deployment and is applied
on registration. This project sets it in [`App.java`](../src/main/java/dev/restate/bp/app/App.java):

```java
.bind(new CounterUtilObject(), cfg -> cfg.journalRetention(Duration.ZERO))
```

The same configurator tunes the other windows: `cfg.idempotencyRetention(...)`,
`cfg.workflowRetention(...)`.

Confirm in the UI — open each service on the **Overview** page and check its retention — or via the
CLI:

```bash
restate services config view CounterUtilObject       # journal retention: 0s (from code)
restate services config view OrderWorkflow           # journal retention: server default
```

With retention `0`, completed `CounterUtilObject` invocations keep only their status — no journal
entries — saving storage on a high-frequency helper.

> **Temporary override only:** `./set-retention.sh` (`restate services config patch CounterUtilObject
> --journal-retention <dur>`) changes retention at runtime — handy to *temporarily* extend it while
> debugging an incident — but it's reset to the in-code value on the next deployment. Keep the source
> of truth in code.

## Run the workflow

In the UI, open **OrderWorkflow → `run` → Playground** with key `order-001` and input `"order-001"`.
(CLI fallback: `curl -s http://localhost:8080/OrderWorkflow/order-001/run --json '"order-001"'` →
`"order order-001 assigned sequence #1"`.)

## Key takeaways

- `default-journal-retention` (server) sets the baseline; override per service **in code** via the
  configurator (`cfg.journalRetention(...)`).
- Set retention to `0` on chatty utility objects to avoid hoarding journals.
- idempotency- and workflow-completion-retention **cap** journal retention.
- `services config patch` is a temporary runtime override, not the source of truth.

## Docs

- Server config: <https://docs.restate.dev/references/server_config>
- Service configuration: <https://docs.restate.dev/operate/configuration/services>
