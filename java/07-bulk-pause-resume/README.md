# 07 · Bulk pause & resume

**Goal:** when a downstream dependency is down and *many* invocations are thrashing in the
backoff-retry loop, freeze them in one shot, fix the cause, and release them — all without losing
work.

**Pause ≠ cancel.** Pausing **keeps** the invocation and its journal; it just stops retrying until
you resume. Cancelling/killing **ends** it. Pause is what you want while investigating an outage.

## The service

[`BackoffLoopService.run`](src/main/java/dev/restate/bp/bulkpause/BackoffLoopService.java) simulates
a dependency outage: it always throws a retryable exception, so every invocation gets stuck retrying
with exponential backoff (governed by the server/service retry policy).

## Walkthrough

### 1. Create a backlog of stuck invocations

```bash
./spawn.sh 20          # fire 20 one-way invocations; they all start retrying
```

Open the UI (<http://localhost:9070>) → **Invocations** to watch them pile up in `backing-off`.
(CLI fallback: `restate invocations list`.)

### 2. Bulk-pause them

**UI (recommended):** on the **Invocations** page, filter by `BackoffLoopService`, tick **select all**,
and click **Pause**. The rows flip to `paused` and stop consuming retry attempts.

**CLI fallback** — the target string matches by prefix, so the service name pauses them all (up to
`--limit`, default 500):

```bash
./pause-all.sh
# = restate -y invocations pause BackoffLoopService
# (or one: restate invocations pause <invocationId>; or one handler: .../run)
```

### 3. Fix the code

Open [`BackoffLoopService.java`](src/main/java/dev/restate/bp/bulkpause/BackoffLoopService.java) and
flip:

```java
static final boolean FIXED = false;   // <-- change to true
```

Rebuild + restart the app (`./gradlew run`). That's all that's needed — flipping a constant is a
logic-only change, so the endpoint's discovery manifest is unchanged and the same deployment serves
the fixed code to new and resumed invocations. (Re-registering would only matter if you changed the
services, handlers, or schemas.)

### 4. Bulk-resume

**UI (recommended):** back in the **Invocations** tab, select the `paused` rows and click **Resume**.

**CLI fallback:**

```bash
./resume-all.sh
# = restate -y invocations resume BackoffLoopService
```

Resumed invocations pick up on the fixed code and complete (`done: ...` in the app log).

## Key takeaways

- `restate invocations pause|resume <target>` works on a single id **or** a target prefix (bulk).
- Pause preserves state; use it during incidents instead of cancel/kill.
- Standard incident flow: **pause → diagnose → fix & redeploy → resume**.

## Docs

- Managing invocations: <https://docs.restate.dev/operate/invocation>
