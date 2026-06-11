# 02 · Terminal vs retryable errors

**Goal:** retry the failures that *can* succeed later, and stop immediately on the ones that never
will.

Restate's rule is simple:

| You throw…                                   | Restate does…                                  |
| -------------------------------------------- | ---------------------------------------------- |
| a normal exception (`RuntimeException`, `IOException`, …) | **retries** with exponential backoff |
| `dev.restate.sdk.common.TerminalException`   | **stops** — fails the step/invocation permanently |

So the decision you make in code is: *"is this failure transient or permanent?"* For HTTP calls to
an API, a good default classifier is:

- **Retryable** (throw a normal exception): connection errors, timeouts, **HTTP 429**, **HTTP 5xx**.
- **Terminal** (throw `TerminalException`): the other **4xx** (400, 401, 403, **404**, 422) — the
  request is wrong, retrying can't fix it.

## The service

[`FlakyApiService`](src/main/java/dev/restate/bp/errors/FlakyApiService.java) GETs a URL that always
returns **404** (it points at an unknown path on the Restate ingress itself, so no external network
is needed):

- **`callNaive`** rethrows *every* failure as a normal exception → the 404 is treated as retryable
  and the invocation **retries forever**.
- **`callClassified`** passes the response through `classify(...)`, which turns the 404 into a
  `TerminalException(404, ...)` → it **fails fast**.

The interesting bit is the classifier you apply inside `ctx.run`:

```java
static String classify(HttpResponse<String> res, String url) {
  int code = res.statusCode();
  if (code < 300) return res.body();
  if (code == 429 || code >= 500)                 // transient → retry
    throw new RuntimeException("Transient HTTP " + code + " from " + url + " — will retry");
  throw new TerminalException(code, "Non-retryable HTTP " + code + " from " + url);  // 4xx → stop
}
```

## Run it — in the UI

Open the UI at <http://localhost:9070> → **FlakyApiService**.

1. **`callClassified` → Playground**, send `""`. It **fails immediately** with a `TerminalException`
   (the 404 is non-retryable) — no retries.
2. **`callNaive` → Playground**, send `""`. Switch to the **Invocations** tab: this one is **stuck
   retrying** (status `backing-off`, `retry-count` climbing, a `next-retry-at` in the future). It
   keeps going until the server's `max-attempts` (then pauses). Open the invocation to read the
   failing journal entry.
3. **Cancel** the stuck `callNaive` invocation right from the Invocations tab (select it → **Cancel**)
   to clean up.

### Or from the CLI / scripts (fallback)

```bash
./run.sh
# clean up the stuck retrying invocation:
restate -y invocations cancel FlakyApiService/callNaive
```

## Key takeaways

- Default to **retryable** (a normal exception) and only throw `TerminalException` when you are sure
  retrying is pointless — e.g. validation errors, auth failures, 404s.
- Wrap the external call in `ctx.run` so a *successful* result is journaled and never repeated.
- `new TerminalException(code, message)` lets you carry a meaningful status back to the caller.

## Docs

- Error handling: <https://docs.restate.dev/guides/error-handling>
- Java errors & retries: <https://docs.restate.dev/develop/java/error-handling>
