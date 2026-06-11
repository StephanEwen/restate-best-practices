# Expected review findings for `BadOrderService.java`

A non-determinism review (the `building-restate-services` skill, or
`.aiassistant/rules/java-api-and-pitfalls.md`) should flag all six:

| # | Anti-pattern in the handler | Why it breaks replay | Fix |
| - | --------------------------- | -------------------- | --- |
| 1 | `"order-" + UUID.randomUUID()` | new id every replay | `"order-" + ctx.random().nextUUID()` |
| 2 | `System.currentTimeMillis()` | wall clock differs every run | `ctx.run("now", Long.class, () -> System.currentTimeMillis())` |
| 3 | `Math.random()` | non-deterministic sequence | `ctx.random().nextDouble()` |
| 4 | `Thread.sleep(500)` | blocks a thread, not a durable timer | `ctx.sleep(Duration.ofMillis(500))` |
| 5 | iterating a `HashMap` | iteration order is unspecified → output varies | use `LinkedHashMap`/`TreeMap`, or sort keys first |
| 6 | `CompletableFuture.supplyAsync(...).join()` | native async escapes the journal | `ctx.runAsync(...)` / `DurableFuture.all(...)` / `Select` |

## The deterministic version

```java
@Handler
public String process(Context ctx, Order order) {
  String orderId = "order-" + ctx.random().nextUUID();                              // (1)
  long createdAt = ctx.run("created-at", Long.class, () -> System.currentTimeMillis()); // (2)
  double riskScore = ctx.random().nextDouble();                                     // (3)

  ctx.sleep(Duration.ofMillis(500));                                                // (4)

  // (5) ordered map → stable iteration order
  Map<String, Double> lineItems = new LinkedHashMap<>();
  lineItems.put("base", order.amount());
  lineItems.put("tax", order.amount() * 0.2);
  lineItems.put("shipping", 4.99);
  StringBuilder summary = new StringBuilder();
  for (var e : lineItems.entrySet()) summary.append(e.getKey()).append('=').append(e.getValue()).append(';');

  // (6) journaled instead of a native future
  double total = ctx.run("total", Double.class, () -> order.amount() * 1.2);

  return orderId + " created=" + createdAt + " risk=" + riskScore + " total=" + total + " items=" + summary;
}
```

Every value is now either built-in-deterministic (`ctx.random`) or journaled (`ctx.run` /
`ctx.sleep`), so replay reproduces the exact same journal.
