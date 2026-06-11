package dev.restate.bp.signing;

import dev.restate.sdk.Context;
import dev.restate.sdk.annotation.Handler;
import dev.restate.sdk.annotation.Service;

/**
 * Best practice #11 — Request signing (request identity).
 *
 * <p>Request signing is configured at the ENDPOINT, not on an individual handler. This trivial
 * service just gives us something to call. When the app is started with the {@code
 * RESTATE_REQUEST_IDENTITY_KEY} environment variable set (see {@code App.java}), the endpoint
 * rejects any request that is not signed by the matching Restate server private key — so a raw
 * {@code curl} straight to {@code :9080} is refused, while calls routed through the Restate ingress
 * (which signs them) succeed.
 *
 * <p>See the folder README, {@code gen-keys.sh}, and {@code run-signed.sh}.
 */
@Service
public class PingService {

  @Handler
  public String ping(Context ctx, String message) {
    return "pong: " + message;
  }
}
