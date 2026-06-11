package dev.restate.bp.determinism;

import dev.restate.sdk.Context;
import dev.restate.sdk.annotation.Handler;
import dev.restate.sdk.annotation.Service;
import java.time.Duration;
import java.util.UUID;

/**
 * Best practice #4 — Non-determinism: when in doubt, wrap it in {@code ctx.run}.
 *
 * <p>Restate recovers a handler by <i>replaying</i> it against its journal. Every step must produce
 * the same result on replay, so any value that could differ between runs (time, randomness, network
 * I/O, DB reads) must be made durable. Two tools:
 *
 * <ol>
 *   <li><b>{@code ctx.run(...)}</b> — runs the block once, journals the result, and returns the
 *       journaled value on replay. Use it for arbitrary side effects / external reads.
 *   <li><b>Built-in deterministic helpers</b> — {@code ctx.random()} and {@code ctx.sleep()}. Prefer
 *       these when they fit: {@code ctx.random()} is seeded from the invocation id, so it needs NO
 *       per-value journal entry (cheaper than wrapping {@code Math.random()} in {@code ctx.run}),
 *       and {@code ctx.sleep()} is a durable timer that lets the runtime suspend the invocation
 *       instead of holding a thread.
 * </ol>
 */
@Service
public class DeterminismService {

  public record Result(String requestId, int dice, long timestampMillis, String note) {}

  @Handler
  public Result demo(Context ctx, String input) {
    // ❌ NON-DETERMINISTIC — a different value every replay → journal mismatch / wrong results:
    //   String requestId = UUID.randomUUID().toString();
    //   int dice = new java.util.Random().nextInt(6) + 1;
    //   long now = System.currentTimeMillis();
    //
    // ✅ DETERMINISTIC equivalents below.

    // Built-in random: seeded from the invocation id, replays identically, no extra journal entry.
    UUID requestId = ctx.random().nextUUID();
    int dice = ctx.random().nextInt(6) + 1;

    // No built-in clock: reading the wall clock is a side effect, so journal it with ctx.run.
    long now = ctx.run("read-clock", Long.class, () -> System.currentTimeMillis());

    // Durable timer: survives crashes and lets the runtime suspend the invocation while waiting.
    ctx.sleep(Duration.ofMillis(200));

    return new Result(
        requestId.toString(),
        dice,
        now,
        "input='" + input + "'; values are stable across retries and replays");
  }
}
