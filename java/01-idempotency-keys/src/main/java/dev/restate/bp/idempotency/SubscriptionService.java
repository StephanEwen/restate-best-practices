package dev.restate.bp.idempotency;

import dev.restate.sdk.Context;
import dev.restate.sdk.annotation.Handler;
import dev.restate.sdk.annotation.Service;

import java.time.Duration;

/**
 * Best practice #1 — Idempotency keys (from the ingress).
 *
 * <p>This handler produces an observable, invocation-specific result: a fresh {@code
 * subscriptionId} generated with the deterministic {@code ctx.random()}. Because the id is tied to
 * the invocation, you can SEE idempotency at work:
 *
 * <ul>
 *   <li>Two ingress requests carrying the <b>same</b> {@code idempotency-key} return the <b>same</b>
 *       subscriptionId — Restate replays the cached response instead of re-running the handler.
 *   <li>A request with a <b>new</b> key (or no key) is a brand-new invocation → a <b>new</b>
 *       subscriptionId, and the side effect runs again.
 * </ul>
 *
 * <p>See the folder README for how to pass the key over HTTP and via the Java ingress client. We
 * intentionally do NOT cover handler-to-handler idempotency here: Restate already de-duplicates
 * internal calls via their deterministic invocation id.
 */
@Service
public class SubscriptionService {

  public record SubscribeRequest(String user, String plan) {}

  public record SubscribeResult(String subscriptionId, String user, String plan) {}

  @Handler
  public SubscribeResult subscribe(Context ctx, SubscribeRequest req) {
    // Deterministic, invocation-scoped id (survives retries/replay).
    String subscriptionId = "sub-" + ctx.random().nextUUID();

    ctx.sleep(Duration.ofSeconds(60));

    // A real side effect (charge card / provision account). Journaled so it runs at most once
    // per invocation. On an idempotency-key cache hit, the whole handler is skipped entirely.
    ctx.run(
        "provision-subscription",
        () ->
            System.out.printf(
                "[SubscriptionService] provisioning %s for user=%s plan=%s%n",
                subscriptionId, req.user(), req.plan()));

    return new SubscribeResult(subscriptionId, req.user(), req.plan());
  }
}
