package dev.restate.bp.versioning;

import dev.restate.sdk.Context;
import dev.restate.sdk.annotation.Handler;
import dev.restate.sdk.annotation.Service;
import java.time.Duration;

/**
 * Best practice #10 — Versioning and safe deployments.
 *
 * <p>This greeter sleeps long enough that invocations are typically still in-flight when you deploy
 * a new version. Restate deployments are immutable: an in-flight invocation always replays against
 * the SAME deployment it started on. The danger is editing code in a way that changes the SEQUENCE
 * of journaled steps — replay then disagrees with the journal (a non-deterministic change), and the
 * invocation gets stuck with a journal mismatch.
 *
 * <p>See the inline comments for which edits are safe vs breaking, and the folder README for the
 * roll-out procedure and the Kubernetes Operator.
 */
@Service
public class GreeterSleeper {

  @Handler
  public String greet(Context ctx, String name) {
    // Journaled step #1.
    String greetingId = ctx.random().nextUUID().toString();
    ctx.run("step-1-welcome", () -> System.out.println("[GreeterSleeper] welcome " + greetingId));

    // ── This long sleep keeps the invocation alive across a redeploy. ───────────────────────────
    ctx.sleep(Duration.ofMinutes(3));

    // ✅ SAFE to change between versions: the BODY inside an existing ctx.run (the result is
    //    journaled, not the code), constants, logging, and the final return expression.
    //
    // ❌ BREAKING (non-deterministic) change for in-flight invocations: adding, removing, or
    //    reordering ctx.* steps ABOVE this point. For example, inserting a new step here:
    //        ctx.run("step-1b-audit", () -> audit(name));   // <-- shifts every later journal entry
    //    An invocation that already passed the sleep on the OLD code will replay on the NEW code,
    //    find step "step-1b-audit" where it expected "step-2-reminder", and fail with a journal
    //    mismatch. Roll such changes out as a NEW deployment and drain the old one instead.
    ctx.run("step-2-reminder", () -> System.out.println("[GreeterSleeper] reminder " + greetingId));

    return "Hi " + name + "! (" + greetingId + ")";
  }
}
