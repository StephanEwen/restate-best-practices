package dev.restate.bp.bulkpause;

import dev.restate.sdk.Context;
import dev.restate.sdk.annotation.Handler;
import dev.restate.sdk.annotation.Service;

/**
 * Best practice #7 — Bulk pause and resume.
 *
 * <p>This handler simulates a downstream dependency that is down: it always throws a retryable
 * exception, so every invocation gets stuck in the server's exponential backoff-retry loop. Launch
 * many of them ({@code spawn.sh}), then bulk-pause them from the UI or CLI ({@code restate
 * invocations pause BackoffLoopService}) so they stop consuming retry attempts while you
 * investigate.
 *
 * <p>The fix is the same shape as BP3: flip {@link #FIXED} to {@code true}, rebuild + restart the app
 * (no re-registration needed — logic-only change, same manifest), then bulk-resume ({@code restate
 * invocations resume BackoffLoopService}). Resumed invocations pick up on the new code and complete.
 */
@Service
public class BackoffLoopService {

  // BP7: flip to `true`, rebuild + restart the app, then bulk-resume to drain the paused invocations.
  static final boolean FIXED = false;

  @Handler
  public String run(Context ctx, String input) {
    ctx.run(
        "call-downstream",
        () -> {
          if (!FIXED) {
            throw new RuntimeException("downstream unavailable for '" + input + "'; backing off");
          }
          System.out.println("[BackoffLoopService] downstream OK for '" + input + "'");
        });
    return "done: " + input;
  }
}
