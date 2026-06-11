package dev.restate.bp.cancellation;

import dev.restate.sdk.Context;
import dev.restate.sdk.annotation.Handler;
import dev.restate.sdk.annotation.Service;
import dev.restate.sdk.common.TerminalException;
import java.time.Duration;

/**
 * Best practice #8 — A child invoked by {@link CancellationService} to show how cancellation
 * propagates differently for request-response vs one-way (send) calls.
 */
@Service
public class ChildService {

  @Handler
  public String work(Context ctx, String tag) {
    try {
      // Long-running work. If the parent cancels a request-response call to this child, the sleep
      // throws a TerminalException with CANCELLED_CODE at this point.
      ctx.sleep(Duration.ofMinutes(5));
      System.out.println("[ChildService] completed work '" + tag + "'");
      return "child done: " + tag;
    } catch (TerminalException e) {
      if (e.getCode() == TerminalException.CANCELLED_CODE) {
        ctx.run("child-compensate", () -> System.out.println("[ChildService] cancelled '" + tag + "' — compensating"));
      }
      throw e;
    }
  }
}
