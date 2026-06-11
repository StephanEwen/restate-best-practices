# 11 · Request signing (request identity)

**Goal:** make your service endpoint reject any request that didn't come from *your* Restate server
— important when the service is reachable on a network others can reach too.

## How it works

Restate signs every request it sends to a service deployment with an **ED25519 private key**. The
SDK endpoint is given the matching **public key** and verifies the signature on every incoming
request. A request without a valid signature (e.g. a stray `curl` straight to `:9080`) is rejected;
requests routed through the Restate ingress (which Restate signs) pass.

```
client → Restate ingress (:8080) → [signs request] → your endpoint (:9080) [verifies signature] ✅
attacker ───────────────────────── raw request ────→ your endpoint (:9080) [no signature]      ❌ 401
```

The public key is **not secret** — it's safe to commit in code/config.

## Server side: the signing key

Generate an ED25519 key and point the server at it:

```bash
openssl genpkey -algorithm ed25519 -outform pem -out private.pem
RESTATE_REQUEST_IDENTITY_PRIVATE_KEY_PEM_FILE=private.pem restate-server
```

On startup the server logs its public key in compact form:

```
publickeyv1_w7YHemBctH5Ck2nQRQ47iBBqhNHy4FV7t2Usbye2A6f
```

(Equivalent server config keys: `request-identity-private-key-pem-file` /
`request-identity-public-key-pem-file`.)

## SDK side: verify the signature

This project adds the `dev.restate:sdk-request-identity` dependency and wires the verifier in
[`App.java`](../src/main/java/dev/restate/bp/app/App.java) — gated on an env var so the rest of the
demos can run unsigned:

```java
import dev.restate.sdk.auth.signing.RestateRequestIdentityVerifier;

String identityKey = System.getenv("RESTATE_REQUEST_IDENTITY_KEY");   // "publickeyv1_..."
if (identityKey != null && !identityKey.isBlank()) {
  endpoint.withRequestIdentityVerifier(
      RestateRequestIdentityVerifier.fromKeys(identityKey.split(",")));  // accepts multiple keys
}
```

[`PingService`](src/main/java/dev/restate/bp/signing/PingService.java) is just something to call.

## Run it

> This restarts the server (with the key) and the app (with the public key) on the default ports, so
> stop the plain demo instances first (see the root README's stop steps).

```bash
./gen-keys.sh      # creates .run/identity/private.pem
./run-signed.sh    # starts a signed server + app, registers, and shows the verification
```

`run-signed.sh` demonstrates:

```bash
# Direct, UNSIGNED request to the service endpoint -> rejected (401)
curl -i http://localhost:9080/PingService/ping --json '"hi"'

# Through the Restate ingress (Restate signs it) -> works
curl -s http://localhost:8080/PingService/ping --json '"hi"'   # -> "pong: hi"
```

Equivalently in the UI: **PingService → `ping` → Playground** works (the Playground calls through the
Restate ingress, which signs the request), while the raw `curl` straight to `:9080` is rejected.

## Key takeaways

- Request signing authenticates that requests to your endpoint originate from your Restate server.
- Server: ED25519 private key via `RESTATE_REQUEST_IDENTITY_PRIVATE_KEY_PEM_FILE`; it logs the
  `publickeyv1_...`.
- SDK (Java): `dev.restate:sdk-request-identity` +
  `withRequestIdentityVerifier(RestateRequestIdentityVerifier.fromKeys("publickeyv1_..."))`.
- The public key isn't secret; rotate by registering new keys (the verifier accepts several).

## Docs

- Security / request identity: <https://docs.restate.dev/operate/security>
- Java serving: <https://docs.restate.dev/develop/java/serving>
