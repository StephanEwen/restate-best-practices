# 10 · Versioning & safe deployments

**Goal:** roll out new code without breaking invocations that are still in flight.

## The model: immutable deployments

Each time you register an endpoint, Restate records an **immutable deployment**. An invocation that
**started** on deployment *v1* always continues to **replay against v1**, even after you register
*v2*. New invocations go to the latest deployment. This is why you register a *new* endpoint per
release rather than mutating one in place.

## The danger: non-deterministic changes to in-flight invocations

[`GreeterSleeper.greet`](src/main/java/dev/restate/bp/versioning/GreeterSleeper.java) sleeps for
minutes, so invocations are typically *still running* when you deploy again. Replay must reproduce
the exact journal:

```java
ctx.run("step-1-welcome", ...);
ctx.sleep(Duration.ofMinutes(3));     // invocation parks here across a redeploy
// ✅ SAFE to change between versions: the BODY of an existing ctx.run, constants, the return expr.
// ❌ BREAKING: adding/removing/REORDERING ctx.* steps above this point. Inserting:
//        ctx.run("step-1b-audit", ...);   // shifts every later journal entry
//    makes an in-flight invocation replay on new code, find the wrong step, and fail (journal mismatch).
ctx.run("step-2-reminder", ...);
```

**Safe vs breaking, in short:**

| Safe | Breaking (non-deterministic) |
| ---- | ---------------------------- |
| change the body inside an existing `ctx.run` | add / remove / reorder `ctx.*` steps |
| change constants, logging, return value shape (compatibly) | change the number or order of calls / sleeps / state ops |
| add a brand-new handler | change a handler's step sequence while invocations are in flight |

## Safe rollout procedure

For a breaking change, deploy it as a **new deployment** and let the old one drain. The **Deployments**
tab in the UI (<http://localhost:9070>) is the place to do this:

1. Deploy the NEW code to a NEW endpoint (e.g. `:9081`), then **Deployments → Register deployment** and
   enter `http://localhost:9081` (do **not** tick *overwrite* — you want a new deployment, not to
   replace the old one).
2. New invocations now use the new deployment; the **Deployments** tab shows both, and you can see
   in-flight invocations still finishing on the old one.
3. When the old deployment shows no in-flight invocations, remove it from the Deployments tab.

CLI fallback:

```bash
restate -y deployments register http://localhost:9081   # new endpoint = new deployment
restate deployments list
restate deployments remove <old-deployment-id>           # once drained
```

For purely additive/safe changes during local dev, re-registering the same endpoint with `--force`
is fine. For breaking changes, **do not** force-overwrite an endpoint that still has in-flight
invocations — give the new code a new address.

If an invocation is parked and you must change its code, you can also **pause → redeploy → resume**
it onto the new deployment (see [BP3](../03-retry-policies/README.md) / [BP7](../07-bulk-pause-resume/README.md)).

## Kubernetes Operator

In production this is automated by the **Restate Kubernetes Operator**. Its `RestateDeployment` CRD
wraps a Deployment + Service, registers each new version with Restate, and **keeps old ReplicaSets
alive until their in-flight invocations drain** before scaling them down — exactly the safe rollout
above, managed for you.

- Operator: <https://github.com/restatedev/restate-operator>
- Kubernetes deployment docs: <https://docs.restate.dev/deploy/kubernetes>

## Key takeaways

- Deployments are immutable; in-flight invocations always replay on the deployment they started on.
- Changing the *sequence* of `ctx.*` steps is a breaking, non-deterministic change — ship it as a
  new deployment and drain the old one.
- The K8s Operator automates versioned rollout + draining via the `RestateDeployment` CRD.

## Docs

- Versioning: <https://docs.restate.dev/operate/versioning>
