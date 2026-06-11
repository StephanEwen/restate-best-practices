package dev.restate.bp.review;

import dev.restate.sdk.Context;
import dev.restate.sdk.annotation.Handler;
import dev.restate.sdk.annotation.Service;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Best practice #5 — A DELIBERATELY non-deterministic service used to demonstrate reviewing for
 * non-determinism with the Restate Claude skill (and with a replay test).
 *
 * <p>Every numbered comment marks a real anti-pattern that breaks durable replay. This class
 * compiles and can be registered, but DO NOT rely on its output — it is the 'before' picture. See
 * the folder README and {@code review.md} for the expected findings and the deterministic fix.
 *
 * <p>The Restate plugin is already enabled for this project (see {@code .claude/settings.json}); ask
 * Claude to review BadOrderService.java for non-determinism and compare with {@code review.md}.
 */
@Service
public class BadOrderService {

  public record Order(String customer, double amount) {}

  @Handler
  public String process(Context ctx, Order order) {
    // (1) Non-deterministic id — use ctx.random().nextUUID() instead.
    String orderId = "order-" + UUID.randomUUID();

    // (2) Wall-clock read outside ctx.run — wrap in ctx.run(..., () -> System.currentTimeMillis()).
    long createdAt = System.currentTimeMillis();

    // (3) Math.random() — use ctx.random().nextDouble()/nextInt().
    double riskScore = Math.random();

    // (4) Native sleep — use ctx.sleep(Duration) (durable timer).
    try {
      Thread.sleep(500);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    }

    // (5) HashMap iteration order is unspecified; the resulting string varies between runs.
    //     Use an ordered map (LinkedHashMap/TreeMap) or sort before iterating.
    Map<String, Double> lineItems = new HashMap<>();
    lineItems.put("base", order.amount());
    lineItems.put("tax", order.amount() * 0.2);
    lineItems.put("shipping", 4.99);
    StringBuilder summary = new StringBuilder();
    for (Map.Entry<String, Double> e : lineItems.entrySet()) {
      summary.append(e.getKey()).append('=').append(e.getValue()).append(';');
    }

    // (6) Raw async / native futures escape the journal — use ctx.runAsync / DurableFuture / Select.
    double total = CompletableFuture.supplyAsync(() -> order.amount() * 1.2).join();

    return orderId
        + " created=" + createdAt
        + " risk=" + riskScore
        + " total=" + total
        + " items=" + summary;
  }
}
