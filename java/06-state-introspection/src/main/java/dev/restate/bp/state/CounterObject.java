package dev.restate.bp.state;

import dev.restate.sdk.ObjectContext;
import dev.restate.sdk.SharedObjectContext;
import dev.restate.sdk.annotation.Handler;
import dev.restate.sdk.annotation.Shared;
import dev.restate.sdk.annotation.VirtualObject;
import dev.restate.sdk.common.StateKey;

/**
 * Best practice #6 — A Virtual Object whose K/V state we introspect with the SQL endpoint, the UI
 * State tab, and the CLI.
 *
 * <p>Each object key (e.g. {@code page-views/home}) keeps its own durable {@code count}. The folder
 * scripts create many keys, query their state via {@code restate sql} over the state table, and
 * bulk-delete them via {@code restate state clear CounterObject}.
 */
@VirtualObject
public class CounterObject {

  private static final StateKey<Long> COUNT = StateKey.of("count", Long.class);

  /** Exclusive handler (writes): add to this object's counter and return the new total. */
  @Handler
  public long add(ObjectContext ctx, long amount) {
    long updated = ctx.get(COUNT).orElse(0L) + amount;
    ctx.set(COUNT, updated);
    return updated;
  }

  /** Shared handler (reads): return the current counter without taking the exclusive lock. */
  @Shared
  public long get(SharedObjectContext ctx) {
    return ctx.get(COUNT).orElse(0L);
  }

  /** Exclusive handler: clear all state for this object key. */
  @Handler
  public void reset(ObjectContext ctx) {
    ctx.clearAll();
  }
}
