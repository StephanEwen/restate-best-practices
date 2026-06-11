# 04 · Non-determinism (when in doubt, wrap in `ctx.run`)

**Goal:** keep handlers replay-safe. Restate recovers a handler by **replaying it against its
journal**. Every step must produce the *same* result on replay, so anything that could differ
between runs must be made durable.

## The two tools

1. **`ctx.run(name, T.class, () -> ...)`** — runs the block once, **journals the result**, and on
   replay returns the journaled value instead of re-running the block. Use it for *any* side effect
   or external read: HTTP calls, DB queries, reading the clock, file I/O. **When in doubt, wrap it.**

2. **Built-in deterministic helpers** — prefer these when they fit:
   - `ctx.random()` → `nextUUID()`, `nextInt()`, `nextDouble()`, … Seeded from the **invocation id**,
     so it replays identically.
   - `ctx.sleep(Duration)` → a **durable timer**: survives crashes and lets the runtime *suspend* the
     invocation (freeing resources) while it waits.

### Why prefer the built-ins over `ctx.run`?

Both are correct, but the built-ins are **cheaper and clearer**:

- `ctx.random()` derives values from the invocation seed, so it needs **no extra journal entry per
  value**. Wrapping `Math.random()` in `ctx.run` would journal every single value.
- `ctx.sleep()` is a first-class timer the runtime can suspend on. `ctx.run(() -> Thread.sleep(...))`
  would block a thread and is not a real durable timer.

There is **no built-in clock**, so reading the current time *is* a side effect — journal it with
`ctx.run(() -> System.currentTimeMillis())`.

## The service

[`DeterminismService.demo`](src/main/java/dev/restate/bp/determinism/DeterminismService.java) shows
the non-deterministic anti-patterns (commented out) next to their deterministic replacements:

```java
// ❌ String requestId = UUID.randomUUID().toString();
// ❌ int dice = new java.util.Random().nextInt(6) + 1;
// ❌ long now = System.currentTimeMillis();

UUID requestId = ctx.random().nextUUID();                          // ✅ built-in random
int dice = ctx.random().nextInt(6) + 1;                            // ✅ built-in random
long now = ctx.run("read-clock", Long.class, () -> System.currentTimeMillis());  // ✅ journaled
ctx.sleep(Duration.ofMillis(200));                                 // ✅ durable timer
```

## Run it

In the UI (<http://localhost:9070>), open **DeterminismService → `demo` → Playground** and send
`"hello"`. (CLI fallback: `curl -s http://localhost:8080/DeterminismService/demo --json '"hello"'`.)

The returned `requestId`, `dice`, and `timestampMillis` are **stable across retries and replays**,
because each is either built-in-deterministic or journaled. If you instead used the commented-out
non-deterministic lines, those values would change on every replay — corrupting state and (often)
causing a journal mismatch.

> See [05 · review for non-determinism](../05-review-non-determinism/README.md) for catching these
> mistakes automatically.

## Key takeaways

- Replay must reproduce the journal. Anything non-deterministic must be **journaled** (`ctx.run`) or
  **built-in deterministic** (`ctx.random`, `ctx.sleep`).
- **When in doubt, wrap it in `ctx.run`.**
- Prefer the built-ins where they fit — they're cheaper (no per-value journaling) and enable
  suspension.

## Docs

- Durable steps: <https://docs.restate.dev/develop/java/durable-steps>
- Timers: <https://docs.restate.dev/develop/java/durable-timers>
