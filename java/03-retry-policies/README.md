# 03 · Retry policies (and how the levels interact)

**Goal:** understand the three places a retry policy can be set, how they combine, and what happens
when retries run out — **pause** (keep the invocation, resume later) vs **kill** (fail it).

## The three levels

| Level | Where | Scope | Set via |
| ----- | ----- | ----- | ------- |
| 1. **Server default** | `restate-server` config | every failing handler invocation | [`server-config.toml`](server-config.toml) → `[default-retry-policy]` |
| 2. **Service / handler** | **in code** | one service (or one handler) | `Endpoint.bind(svc, cfg -> cfg.invocationRetryPolicy(...))` in [`App.java`](../src/main/java/dev/restate/bp/app/App.java) |
| 3. **`ctx.run` step** | **in code** | a single durable step | `ctx.run(name, T.class, RetryPolicy, ...)` in [`RetryDemoService`](src/main/java/dev/restate/bp/retries/RetryDemoService.java) |

> The service/handler policy is **defined in code** (the configurator) — that's the source of truth,
> applied on registration. View the effective policy in the UI (open the service on the **Overview**
> page) or with `restate services config view RetryDemoService`. The CLI `services config patch …`
> can override it at runtime, but treat that as a **temporary** fix — it's reset on the next deploy.

**How they interact — the narrowest scope wins for what it covers:**

- A **`ctx.run` policy** governs retries of *that step only*. When it is exhausted, the step throws a
  `TerminalException` — i.e. the step **fails** (this is the "fail" outcome). Your handler can catch
  it or let it propagate.
- A plain exception thrown straight from the **handler** (not inside a bounded `ctx.run`) is retried
  according to the **service/handler policy** if present, otherwise the **server default**.
- The **`on-max-attempts`** decision (**pause** vs **kill**) lives at the server/service level, not on
  a `ctx.run` policy.

In this project, `RetryDemoService` carries a service-level policy (`maxAttempts=5`,
`onMaxAttempts=PAUSE`) set in `App.java`, so when its handler keeps failing it **pauses** after 5
attempts instead of being killed.

## Run it — watch a retry policy pause an invocation

`RetryDemoService.process` throws a retryable exception while `SIMULATE_BUG = true`.

1. In the UI (<http://localhost:9070>), open **RetryDemoService → `process` → Playground** and send
   `"order-42"`.
2. Watch the **Invocations** tab: the invocation goes `backing-off` and **retries 5 times** (per the
   service policy), then flips to **`paused`** — it isn't lost. Open it to see the failure and the
   attempt count.
3. **Fix the bug:** open
   [`RetryDemoService.java`](src/main/java/dev/restate/bp/retries/RetryDemoService.java) and flip:

   ```java
   static final boolean SIMULATE_BUG = true;   // <-- change to false
   ```

4. **Rebuild + restart the app** (`./gradlew run`). No re-registration needed: the endpoint and its
   discovery manifest are unchanged — flipping a constant only changes handler *logic* — so the same
   deployment now serves the fixed code. (You'd only re-register if you changed the services,
   handlers, schemas, or in-code config like the retry policy itself.)
5. **Resume** the paused invocation from the UI: select it in the Invocations tab → **Resume**. It
   continues on the fixed code and completes with `processed: …`.

CLI fallback for the resume: `restate -y invocations resume RetryDemoService`.

### Per-step policy (the "fail" outcome)

`processWithRunPolicy` wraps the flaky work in a bounded `ctx.run` policy:

```java
RetryPolicy stepPolicy = RetryPolicy.defaultPolicy()
    .setInitialDelay(Duration.ofSeconds(1))
    .setExponentiationFactor(2.0f)
    .setMaxDelay(Duration.ofSeconds(5))
    .setMaxAttempts(5);
return ctx.run("flaky-step", String.class, stepPolicy, () -> { ... });
```

When this policy is exhausted the step raises a `TerminalException` — the invocation fails rather
than pausing. Use a `ctx.run` policy when a *specific step* should have its own retry budget.

## Resuming paused invocations

In the UI, filter the **Invocations** tab by status `paused`, select one (or several), and click
**Resume**. CLI fallback:

```bash
restate invocations list                          # find paused ones
restate invocations resume <invocationId>          # one
restate invocations resume RetryDemoService        # all matching this target (bulk)
```

See [07 · bulk pause & resume](../07-bulk-pause-resume/README.md) for the bulk workflow.

## Key takeaways

- Set a sane **server default**; override per **service/handler** where needed; use **`ctx.run`
  policies** for step-specific budgets.
- Choose **pause** (default) so failing invocations wait for a fix instead of disappearing; **kill**
  when you'd rather fail fast.
- An exhausted `ctx.run` policy throws `TerminalException` (fail); an exhausted service policy with
  `on-max-attempts = pause` pauses the whole invocation.

## Docs

- Error handling & retries: <https://docs.restate.dev/guides/error-handling>
- Server config: <https://docs.restate.dev/references/server_config>
