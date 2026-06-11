# 06 · State introspection with the SQL endpoint

**Goal:** see and manage Virtual Object / Workflow state operationally — from the UI, the SQL API,
and the CLI — and bulk-delete it.

Restate exposes its internal data (state, invocations, journals, deployments) as **read-only SQL
tables** through the admin endpoint (`:9070`). The handy one for K/V state is the **`state`** table.

## The Virtual Object

[`CounterObject`](src/main/java/dev/restate/bp/state/CounterObject.java) keeps a `count` per object
key (`add`, `get`, `reset`).

## 1. Populate some state

Invoke `add` on a few object keys from the UI — **CounterObject → `add` → Playground**, set the key
(e.g. `home`) and a number — or use the script to create a dozen keys at once:

```bash
./populate.sh         # creates ~12 CounterObject keys with random counts (calls run in background)
```

## 2. Inspect it

### Restate UI — State tab

Open the UI at <http://localhost:9070> → **State** tab. Pick `CounterObject` to browse every key and
its `count`; you can edit/delete individual values here too.

### CLI — `restate sql`

```bash
./query-state.sh
```

```bash
# All CounterObject state
restate sql "SELECT service_name, service_key, key, value_utf8 FROM state \
             WHERE service_name = 'CounterObject' ORDER BY service_key"

# One object's state
restate sql "SELECT key, value_utf8 FROM state \
             WHERE service_name = 'CounterObject' AND service_key = 'home'"

# JSON-lines output for piping into jq
restate sql --jsonl "SELECT service_key FROM state WHERE service_name = 'CounterObject'"
```

You can query other system tables the same way, e.g. `SELECT id, target, status FROM sys_invocation`.

### Admin SQL over HTTP

The same engine is available at `POST :9070/query`:

```bash
curl -s http://localhost:9070/query \
  -H 'content-type: application/json' \
  --json '{"query":"SELECT service_key, value_utf8 FROM state WHERE service_name = '\''CounterObject'\''"}'
```

> Note: the SQL endpoint is **read-only** (introspection). To change/delete state, use the CLI / UI /
> admin API below — not SQL `DELETE`.

## 3. Bulk-delete Virtual Object state

In the **State** tab you can delete individual keys (or edit values) interactively. To clear state in
bulk, use the CLI:

```bash
./bulk-delete.sh

# Clear ALL keys of a Virtual Object
restate state clear CounterObject
# Clear a single object key
restate state clear CounterObject/home
```

Re-open the State tab (or re-run `query-state.sh`) afterwards — the rows are gone.

> To delete *invocations* (not state) in bulk, see `restate invocations purge` and
> [07 · bulk pause & resume](../07-bulk-pause-resume/README.md).

## Key takeaways

- State, invocations and journals are queryable as SQL tables on the admin port — great for
  debugging and dashboards.
- The UI **State** tab is the quick interactive view.
- `restate state clear <VO>` (or `<VO>/<key>`) bulk-deletes object state; the SQL API itself is
  read-only.

## Docs

- Introspection SQL: <https://docs.restate.dev/operate/introspection>
- Manage state: <https://docs.restate.dev/operate/state>
