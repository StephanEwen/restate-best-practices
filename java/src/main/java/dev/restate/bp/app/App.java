package dev.restate.bp.app;

import dev.restate.bp.bulkpause.BackoffLoopService;
import dev.restate.bp.cancellation.CancellationService;
import dev.restate.bp.cancellation.ChildService;
import dev.restate.bp.determinism.DeterminismService;
import dev.restate.bp.errors.FlakyApiService;
import dev.restate.bp.idempotency.SubscriptionService;
import dev.restate.bp.retention.CounterUtilObject;
import dev.restate.bp.retention.OrderWorkflow;
import dev.restate.bp.retries.RetryDemoService;
import dev.restate.bp.review.BadOrderService;
import dev.restate.bp.signing.PingService;
import dev.restate.bp.state.CounterObject;
import dev.restate.bp.versioning.GreeterSleeper;
import dev.restate.sdk.auth.signing.RestateRequestIdentityVerifier;
import dev.restate.sdk.endpoint.Endpoint;
import dev.restate.sdk.endpoint.definition.InvocationRetryPolicy;
import dev.restate.sdk.http.vertx.RestateHttpServer;
import java.time.Duration;

/**
 * Single entry point for all best-practice demos. It binds every service into one HTTP endpoint on
 * port 9080, so {@code restate deployments register http://localhost:9080} exposes them all.
 *
 * <p>Per-best-practice wiring lives here, set <b>in code</b> via each service's configurator — this
 * is the source of truth, applied on registration (the CLI {@code services config patch} is only a
 * temporary runtime override, reset on the next deployment):
 *
 * <ul>
 *   <li><b>BP1</b>: {@link SubscriptionService} sets its idempotency-key retention in code.
 *   <li><b>BP3</b>: {@link RetryDemoService} gets a per-service retry policy that PAUSEs after 5
 *       attempts (overriding the server default).
 *   <li><b>BP9</b>: {@link CounterUtilObject} sets its journal retention to zero in code.
 *   <li><b>BP11</b>: if {@code RESTATE_REQUEST_IDENTITY_KEY} is set (comma-separated {@code
 *       publickeyv1_...} keys), the endpoint verifies that requests are signed by the Restate
 *       server.
 * </ul>
 */
public class App {

  public static void main(String[] args) {
    Endpoint.Builder endpoint =
        Endpoint.builder()
            // BP1 — idempotency-key retention defined in code (default is 1 day).
            .bind(
                new SubscriptionService(),
                cfg -> cfg.idempotencyRetention(Duration.ofDays(3)))
            // BP2
            .bind(new FlakyApiService())
            // BP3 — per-service retry policy: give up after 5 attempts and PAUSE (not kill).
            .bind(
                new RetryDemoService(),
                cfg ->
                    cfg.invocationRetryPolicy(
                        InvocationRetryPolicy.builder()
                            .initialInterval(Duration.ofSeconds(1))
                            .exponentiationFactor(2.0)
                            .maxInterval(Duration.ofSeconds(5))
                            .maxAttempts(5)
                            .onMaxAttempts(InvocationRetryPolicy.OnMaxAttempts.PAUSE)
                            .build()))
            // BP4
            .bind(new DeterminismService())
            // BP5 (deliberately non-deterministic; registered but not exercised)
            .bind(new BadOrderService())
            // BP6
            .bind(new CounterObject())
            // BP7
            .bind(new BackoffLoopService())
            // BP8
            .bind(new CancellationService())
            .bind(new ChildService())
            // BP9 — journal retention defined in code: keep the workflow's journal (server
            // default), but set the chatty utility object's to zero.
            .bind(new OrderWorkflow())
            .bind(new CounterUtilObject(), cfg -> cfg.journalRetention(Duration.ZERO))
            // BP10
            .bind(new GreeterSleeper())
            // BP11
            .bind(new PingService());

    // BP11 — enable request identity verification when a public key is provided.
    String identityKey = System.getenv("RESTATE_REQUEST_IDENTITY_KEY");
    if (identityKey != null && !identityKey.isBlank()) {
      endpoint.withRequestIdentityVerifier(
          RestateRequestIdentityVerifier.fromKeys(identityKey.split(",")));
      System.out.println("Request identity verification ENABLED");
    }

    RestateHttpServer.listen(endpoint);
  }
}
