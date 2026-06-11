package dev.restate.bp.retention;

import dev.restate.bp.retention.CounterUtilObjectClient;
import dev.restate.sdk.WorkflowContext;
import dev.restate.sdk.annotation.Workflow;
import java.time.Duration;

/**
 * Best practice #9 — A workflow that interacts with the utility {@link CounterUtilObject}.
 *
 * <p>Retention knobs (all configurable per service via {@code restate services config patch} or the
 * admin API, defaulting to the server config values):
 *
 * <ul>
 *   <li><b>journal-retention</b> — how long the step-by-step journal is kept after completion (for
 *       debugging / replay). Server default here: 7 days (see {@code server-config.toml}).
 *   <li><b>idempotency-retention</b> — how long an idempotency key + cached response is kept; CAPS
 *       journal retention for keyed requests.
 *   <li><b>workflow-completion-retention</b> — how long a finished workflow's result, state and
 *       promises stay queryable; CAPS journal retention for the workflow {@code run} handler.
 * </ul>
 */
@Workflow
public class OrderWorkflow {

  @Workflow
  public String run(WorkflowContext ctx, String orderId) {
    // Use the utility VO to assign a global sequence number.
    long seq = CounterUtilObjectClient.fromContext(ctx, "orders").increment().await();

    // Some durable work.
    ctx.sleep(Duration.ofSeconds(1));

    return "order " + orderId + " assigned sequence #" + seq;
  }
}
