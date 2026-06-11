package dev.restate.bp.errors;

import dev.restate.sdk.Context;
import dev.restate.sdk.annotation.Handler;
import dev.restate.sdk.annotation.Service;
import dev.restate.sdk.common.TerminalException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/**
 * Best practice #2 — Exception handling: when to throw {@link TerminalException}.
 *
 * <p>Rule of thumb for calls to external APIs:
 *
 * <ul>
 *   <li><b>Retryable</b> (throw a normal exception, let Restate retry): network errors, timeouts,
 *       HTTP 429 (rate limited) and 5xx (server-side, transient).
 *   <li><b>Terminal</b> (throw {@link TerminalException}, stop retrying): most 4xx client errors —
 *       400, 401, 403, 404, 422 — retrying can never succeed because the request itself is wrong.
 * </ul>
 *
 * <p>Both handlers below GET a URL that returns <b>404</b> (the Restate ingress itself returns 404
 * for an unknown service, so this demo needs no external network):
 *
 * <ul>
 *   <li>{@link #callNaive} rethrows <i>everything</i> as a normal exception, so the 404 is treated
 *       as retryable and the invocation retries forever (watch the logs / UI).
 *   <li>{@link #callClassified} runs the response through {@link #classify}, which turns the 404
 *       into a {@link TerminalException} and fails fast.
 * </ul>
 */
@Service
public class FlakyApiService {

  /** Unknown path on the Restate ingress → reliably returns HTTP 404, no external network needed. */
  private static final String NON_EXISTENT_API = "http://fjhgjshgfkjsd.com";

  /** v1 — NAIVE: every failure (including the 404) is retryable → retries forever. */
  @Handler
  public String callNaive(Context ctx, String ignored) {
    return ctx.run(
        "call-naive",
        String.class,
        () -> {
          HttpResponse<String> res = get(NON_EXISTENT_API);
          if (res.statusCode() >= 300) {
            // BUG: a 404 will never succeed, but we keep retrying it anyway.
            throw new RuntimeException("HTTP " + res.statusCode() + " from " + NON_EXISTENT_API);
          }
          return res.body();
        });
  }

  /** v2 — CLASSIFIED: only transient failures are retried; 4xx become terminal. */
  @Handler
  public String callClassified(Context ctx, String ignored) {
    return ctx.run(
        "call-classified",
        String.class,
        () -> {
          HttpResponse<String> res = get(NON_EXISTENT_API);
          return classify(res, NON_EXISTENT_API);
        });
  }

  /**
   * Selectively converts a response into either a returned value, a retryable exception, or a
   * {@link TerminalException}. This is the function you apply to filter errors.
   */
  static String classify(HttpResponse<String> res, String url) {
    int code = res.statusCode();
    if (code < 300) {
      return res.body();
    }
    // 429 + 5xx are transient → throw a normal exception so Restate retries with backoff.
    if (code == 429 || code >= 500) {
      throw new RuntimeException("Transient HTTP " + code + " from " + url + " — will retry");
    }
    // Any other 4xx (400/401/403/404/422 ...) is non-retryable → terminal, stop immediately.
    throw new TerminalException(code, "Non-retryable HTTP " + code + " from " + url);
  }

  private static HttpResponse<String> get(String url) throws Exception {
    HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    HttpRequest request =
        HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(5)).GET().build();
    return client.send(request, HttpResponse.BodyHandlers.ofString());
  }
}
