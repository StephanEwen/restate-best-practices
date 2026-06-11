package dev.restate.bp.retries;

import dev.restate.sdk.Context;
import dev.restate.sdk.annotation.Handler;
import dev.restate.sdk.annotation.Service;
import dev.restate.sdk.common.RetryPolicy;
import dev.restate.sdk.common.TerminalException;
import java.time.Duration;

/**
 * Best practice #3 — Retry policies and their interaction.
 *
 * <p>There are three places a retry policy can live, from broadest to narrowest:
 *
 * <ol>
 *   <li><b>Server default</b> — {@code [default-retry-policy]} in the server config (see {@code
 *       server-config.toml}). Governs retries of a <i>failing handler invocation</i> and decides
 *       what happens when {@code max-attempts} is exhausted: on-max-attempts = pause (the
 *       1.6 default) or kill.
 *   <li><b>Per-service / per-handler</b> — advertised by the SDK in the discovery manifest. In this
 *       project it is set on {@code RetryDemoService} in {@code App.java} via {@code
 *       cfg.invocationRetryPolicy(...)} with {@code onMaxAttempts(PAUSE)}. This OVERRIDES the server
 *       default for this service.
 *   <li><b>Per {@code ctx.run} step</b> — a {@link RetryPolicy} passed to a single durable step (see
 *       {@link #processWithRunPolicy}). When this policy is exhausted the step throws a {@link
 *       TerminalException} (= fail), which is then handled like any terminal failure.
 * </ol>
 *
 * <p><b>Interaction:</b> the narrowest policy wins for what it covers. A {@code ctx.run} policy only
 * controls retries of that step; if it gives up it raises a terminal error. Retries of the whole
 * handler (e.g. a plain exception thrown straight from the handler) are governed by the
 * service/handler policy, falling back to the server default.
 */
@Service
public class RetryDemoService {

  // ┌────────────────────────────────────────────────────────────────────────────┐
  // │  BP3: This is the line to fix. Flip to `false`, then rebuild + restart the   │
  // │  app — no re-registration needed (logic-only change, same manifest). Then    │
  // │  `restate invocations resume RetryDemoService` lets paused runs finish.      │
  // └────────────────────────────────────────────────────────────────────────────┘
  static final boolean SIMULATE_BUG = true;

  /**
   * Throws a RETRYABLE exception straight from the handler. Retries are therefore governed by the
   * per-service policy configured in App.java ({@code maxAttempts=5}, {@code onMaxAttempts=PAUSE}).
   * After 5 attempts the invocation PAUSES (it is not lost) and waits for you to resume it.
   */
  @Handler
  public String process(Context ctx, String input) {
    if (SIMULATE_BUG) {
      // A plain exception => retryable. The service policy decides when to give up (and to PAUSE).
      throw new RuntimeException("transient failure processing '" + input + "' (simulated bug)");
    }
    return "processed: " + input;
  }

  /**
   * Demonstrates a per-step {@link RetryPolicy} on a single {@code ctx.run}. When the policy is
   * exhausted the step raises a {@link TerminalException} — i.e. this step FAILS rather than pausing
   * the invocation. Use this when a specific step has its own retry budget.
   */
  @Handler
  public String processWithRunPolicy(Context ctx, String input) {
    RetryPolicy stepPolicy =
        RetryPolicy.defaultPolicy()
            .setInitialDelay(Duration.ofSeconds(1))
            .setExponentiationFactor(2.0f)
            .setMaxDelay(Duration.ofSeconds(5))
            .setMaxAttempts(5);

    return ctx.run(
        "flaky-step",
        String.class,
        stepPolicy,
        () -> {
          if (SIMULATE_BUG) {
            throw new RuntimeException("transient step failure (simulated bug)");
          }
          return "processed by step: " + input;
        });
  }
}
