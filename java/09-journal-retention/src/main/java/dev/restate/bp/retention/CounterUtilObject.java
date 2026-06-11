package dev.restate.bp.retention;

import dev.restate.sdk.ObjectContext;
import dev.restate.sdk.annotation.Handler;
import dev.restate.sdk.annotation.VirtualObject;
import dev.restate.sdk.common.StateKey;

/**
 * Best practice #9 — A small utility Virtual Object (a sequence counter) used by {@link
 * OrderWorkflow}.
 *
 * <p>This is the kind of high-frequency helper whose per-invocation journals are pure noise once
 * the call returns. The folder's {@code set-retention.sh} sets its journal retention to ZERO
 * ({@code restate services config patch CounterUtilObject --journal-retention 0}), overriding the
 * 7-day server default so its completed invocations keep only status, not journal entries.
 */
@VirtualObject
public class CounterUtilObject {

  private static final StateKey<Long> SEQ = StateKey.of("seq", Long.class);

  /** Increment the sequence and return the new value. */
  @Handler
  public long increment(ObjectContext ctx) {
    long next = ctx.get(SEQ).orElse(0L) + 1;
    ctx.set(SEQ, next);
    return next;
  }
}
