# 01 · Idempotency keys (from the ingress)

**Goal:** make a request safe to retry from the *outside* — a network blip, a double click, an
at-least-once message broker — without running the work twice.

When you send an invocation **through the ingress** with an `Idempotency-Key`, Restate de-duplicates
it: the first request runs the handler and stores the response; any later request with the **same
key** (and same target) gets the **stored response back without re-executing the handler**. The key
is remembered for the *idempotency retention* window (24h by default).

> **Scope:** this best practice is only about the **ingress** (HTTP, Kafka, SDK ingress client).
> You do **not** need idempotency keys for handler-to-handler calls — Restate already gives every
> internal call a deterministic invocation id and de-duplicates it for you.

## The service

[`SubscriptionService.subscribe`](src/main/java/dev/restate/bp/idempotency/SubscriptionService.java)
returns a fresh, invocation-scoped `subscriptionId` (from `ctx.random().nextUUID()`) and runs a
side effect. Because the id is tied to the invocation, the cache is visible: a replayed (cached)
response carries the *same* id; a brand-new invocation carries a *new* one.

## Run it — in the UI

Prereqs: app + server running and registered (see the [root README](../README.md)).

1. Open the UI at <http://localhost:9070> → **SubscriptionService → `subscribe` → Playground**.
2. Set the **Idempotency key** (e.g. `signup-alice`) and send `{"user":"alice","plan":"pro"}`. Note
   the returned `subscriptionId`.
3. Send the **same request with the same key** again → the **same** `subscriptionId` comes back; the
   handler is not re-run.
4. Change the key (e.g. `signup-alice-RETRY`) and send again → a **new** `subscriptionId`.

In the **Invocations** tab you'll see one invocation per *distinct* key — the repeated call attaches
to the cached result instead of creating a new invocation. The `provisioning …` line in the app log
prints once per distinct key, never on a cache hit.

### Or from the CLI / scripts (fallback)

```bash
./run.sh        # same three steps via curl
```

```bash
ING=http://localhost:8080
# same key twice -> identical subscriptionId; different key -> new one
curl -s $ING/SubscriptionService/subscribe -H 'idempotency-key: signup-alice' \
  --json '{"user":"alice","plan":"pro"}'
curl -s $ING/SubscriptionService/subscribe -H 'idempotency-key: signup-alice' \
  --json '{"user":"alice","plan":"pro"}'
```

### From the Java ingress client

The SDK ingress `Client` carries the key as a request option instead of a header:

```java
import dev.restate.client.Client;

Client restate = Client.connect("http://localhost:8080");

var result = SubscriptionServiceClient.fromClient(restate)
    .subscribe(new SubscriptionService.SubscribeRequest("alice", "pro"),
               opt -> opt.idempotencyKey("signup-alice-2026-06-02"));
```

## Tuning retention — in code

How long the key + cached response are kept (default 24h) is the **idempotency retention**. Define it
**in code** on the service, so it's part of the deployment and applied on registration. This project
sets it in [`App.java`](../src/main/java/dev/restate/bp/app/App.java):

```java
.bind(new SubscriptionService(), cfg -> cfg.idempotencyRetention(Duration.ofDays(3)))
```

Verify it in the UI (the service's config) or with `restate services config view SubscriptionService`.

> **Temporary override only:** `restate services config patch SubscriptionService
> --idempotency-retention 3days` changes it at runtime, but it's reset to the code value on the next
> deployment. Use it for a quick experiment, not as the source of truth.

(See [09 · journal retention](../09-journal-retention/README.md) for how this interacts with journal
retention.)

## Key takeaways

- Attach an `Idempotency-Key` header (or `opt.idempotencyKey(...)`) to **ingress** calls that must be
  exactly-once from the caller's perspective.
- Same key → cached response, handler not re-run; new key → fresh execution.
- Don't bother with idempotency keys for handler-to-handler calls.

## Docs

- Idempotency: <https://docs.restate.dev/invoke/http#invoke-a-handler-idempotently>
- Clients: <https://docs.restate.dev/services/invocation/clients>
