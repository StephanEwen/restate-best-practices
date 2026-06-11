# 05 · Reviewing for non-determinism (with the Restate Claude skill)

**Goal:** catch the [non-determinism](../04-non-determinism/README.md) mistakes *before* they reach
production — both by AI review and by a replay test.

## The Restate skill is already installed

This project was scaffolded by `restate example`, which wired in the official Restate plugin. See
[`.claude/settings.json`](../.claude/settings.json):

```json
{
  "extraKnownMarketplaces": { "restatedev-plugin": { "source": { "source": "github", "repo": "restatedev/skills" } } },
  "enabledPlugins": { "restatedev@restatedev-plugin": true }
}
```

The plugin ships the **`building-restate-services`** skill, whose Java determinism checklist is
mirrored locally at [`.aiassistant/rules/java-api-and-pitfalls.md`](../.aiassistant/rules/java-api-and-pitfalls.md).
(If it isn't enabled in your Claude Code, run `/plugin marketplace add restatedev/skills` then
`/plugin install restatedev@restatedev-plugin`.)

## The bad code

[`BadOrderService.java`](src/main/java/dev/restate/bp/review/BadOrderService.java) is a deliberately
non-deterministic handler. It compiles and can be registered, but it is the "before" picture — every
numbered comment marks a real anti-pattern.

## Do the review

In Claude Code, from this project, ask:

```
Review 05-review-non-determinism/src/main/java/dev/restate/bp/review/BadOrderService.java
for non-determinism using the Restate guidelines.
```

The skill will flag the issues below. Compare its output with [`review.md`](review.md), which lists
the expected findings and the deterministic fix.

## Catch it with a replay test, too

Reviews catch a lot; a **replay test** catches the rest. The Restate test framework
(`dev.restate:sdk-testing`, Testcontainers) runs handlers against a real server. Force the server to
suspend + replay every step so non-deterministic handlers fail loudly:

```bash
# Requires Docker (Testcontainers).
RUN_DOCKER_TESTS=true RESTATE_WORKER__INVOKER__INACTIVITY_TIMEOUT=0m ./gradlew test
```

With inactivity timeout `0m`, the server suspends after each step and replays from the journal — a
handler whose replayed values differ (random/time/iteration order) produces a journal mismatch and
the test fails. A deterministic handler passes.

## Key takeaways

- The determinism rules are encoded in a skill that ships with the project — use it in code review.
- Pair AI review with a forced-replay test (`INACTIVITY_TIMEOUT=0m`) in CI.
- The fixes are mechanical: random→`ctx.random()`, time→`ctx.run`, sleep→`ctx.sleep`, ordered
  collections, and `ctx.runAsync`/`DurableFuture` instead of native futures.

## Docs

- Skills repo: <https://github.com/restatedev/skills>
- Testing: <https://docs.restate.dev/develop/java/testing>
