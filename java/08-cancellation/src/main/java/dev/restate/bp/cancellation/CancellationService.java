package dev.restate.bp.cancellation;

import dev.restate.sdk.Context;
import dev.restate.sdk.annotation.Handler;
import dev.restate.sdk.annotation.Service;
import dev.restate.sdk.common.TerminalException;
import java.time.Duration;

/**
 * Best practice #8 — Cancellation.
 *
 * <p>Cancelling an invocation ({@code restate invocations cancel <target>}) cancels its children and
 * makes the next durable wait point (here, {@code ctx.sleep}) throw a {@link TerminalException} with
 * {@link TerminalException#CANCELLED_CODE}. Catch it to run compensation, then rethrow.
 *
 * <p><b>{@code serviceClient} vs {@code serviceSendClient}:</b>
 *
 * <ul>
 *   <li><b>Request-response</b> ({@code ChildServiceClient.fromContext(ctx).work(...).await()}): the
 *       child is part of this call tree, so cancelling the parent also cancels the in-flight child.
 *   <li><b>One-way send</b> ({@code ChildServiceClient.fromContext(ctx).send().work(...)}): the child
 *       is detached, so it keeps running even if the parent is cancelled.
 * </ul>
 *
 * <p><b>cancel vs kill:</b> {@code cancel} is graceful — it propagates the cancellation so handlers
 * can run compensation (requires the deployment to be reachable). {@code cancel --kill} (a.k.a.
 * {@code restate invocations kill}) is forceful — it stops everything immediately and skips
 * compensation; use it only when a deployment is unreachable.
 */
@Service
public class CancellationService {

  /** A long sleep that catches the cancellation TerminalException and compensates. */
  @Handler
  public String process(Context ctx, String input) {
    try {
      ctx.sleep(Duration.ofMinutes(10));
      return "completed: " + input;
    } catch (TerminalException e) {
      if (e.getCode() == TerminalException.CANCELLED_CODE) {
        ctx.run(
            "compensate",
            () -> System.out.println("[CancellationService] cancelled '" + input + "' — rolling back"));
      }
      throw e; // propagate so the caller (and the call tree) also unwinds
    }
  }

  /**
   * Fans out to the child both ways. Cancelling THIS invocation cancels the request-response child
   * ('rr') but NOT the detached one-way child ('oneway'), which continues to completion.
   */
  @Handler
  public String processWithChildren(Context ctx, String input) {
    // One-way: detached from this call tree — survives our cancellation.
    ChildServiceClient.fromContext(ctx).send().work("oneway-" + input);

    // Request-response: part of this call tree — cancelled when we are cancelled.
    return ChildServiceClient.fromContext(ctx).work("rr-" + input).await();
  }
}
