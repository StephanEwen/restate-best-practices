# 08 · Cancellation

**Goal:** stop a running invocation cleanly — letting it undo partial work — and understand how
cancellation flows (or doesn't) to the things it called.

## What cancellation does

When you cancel an invocation, Restate:

1. cancels its **children** (recursively),
2. makes the invocation's next durable wait point (a `ctx.sleep`, an awaited call, an awakeable)
   throw a **`TerminalException` with `TerminalException.CANCELLED_CODE`**.

Your handler can **catch** that exception, run compensation, and rethrow — so cancellation becomes a
clean, consistent unwind instead of an abrupt stop.

```java
try {
  ctx.sleep(Duration.ofMinutes(10));
  return "completed: " + input;
} catch (TerminalException e) {
  if (e.getCode() == TerminalException.CANCELLED_CODE) {
    ctx.run("compensate", () -> rollback(input));   // undo partial work
  }
  throw e;                                           // propagate so the call tree unwinds
}
```

## `serviceClient` vs `serviceSendClient` — how cancellation propagates

[`CancellationService.processWithChildren`](src/main/java/dev/restate/bp/cancellation/CancellationService.java)
calls [`ChildService`](src/main/java/dev/restate/bp/cancellation/ChildService.java) both ways:

| Call style | Code | On parent cancel |
| ---------- | ---- | ---------------- |
| **Request-response** (`serviceClient`) | `ChildServiceClient.fromContext(ctx).work(x).await()` | child **is** part of the call tree → **cancelled** too |
| **One-way** (`serviceSendClient`) | `ChildServiceClient.fromContext(ctx).send().work(x)` | child is **detached** → keeps running |

So if you need a child to be torn down with its parent, call it request-response. If it should
outlive the parent (fire-and-forget), `send()` it.

## cancel vs kill

| Command | Behavior |
| ------- | -------- |
| `restate invocations cancel <target>` | **graceful** — propagates cancellation so handlers run compensation. Needs the deployment reachable. |
| `restate invocations cancel --kill <target>` (a.k.a. `restate invocations kill`) | **forceful** — stops immediately, **no** compensation. Use only when the deployment is unreachable. |

Both accept a single invocation id or a target prefix (bulk).

## Run it — in the UI

1. Open the UI (<http://localhost:9070>) → **CancellationService → `process` → Playground** and send
   `"payment-123"`. It parks on the long sleep (status `running`/`suspended`).
2. Go to the **Invocations** tab, select that invocation, and click **Cancel**.
3. Watch the app log (`.run/app.log`): the `…rolling back` compensation line prints — cancellation
   threw a `TerminalException` (`CANCELLED_CODE`) at the sleep, which the handler caught.

Try **Kill** instead on another run: the invocation stops immediately and the compensation line does
**not** print.

CLI fallback: `./cancel.sh` (starts the invocation, then `restate invocations cancel <id>`; it also
prints the `--kill` variant).

## Key takeaways

- Cancellation surfaces as a `TerminalException` (`CANCELLED_CODE`) at the next wait point — catch it
  to compensate, then rethrow.
- Request-response children are cancelled with the parent; one-way (`send`) children are not.
- Prefer `cancel` (graceful) over `kill` (forceful); reach for `kill` only when the deployment can't
  be reached.

## Docs

- Cancel invocations: <https://docs.restate.dev/operate/invocation#canceling-invocations>
- Service communication: <https://docs.restate.dev/develop/java/service-communication>
