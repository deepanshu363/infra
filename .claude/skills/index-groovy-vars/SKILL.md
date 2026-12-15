---
name: index-groovy-vars
description: Catalog every step/function in repos/pipeline-common/vars/ — name, signature, one-line purpose. Writes .claude/knowledge/groovy-vars.md. Use when the user says "/index-groovy-vars" or asks to map / refresh the Groovy library.
---

# index-groovy-vars

Builds a searchable catalog of the shared Jenkins library so future chats don't re-read all 50+ vars files to answer "what does `orbitDeploy()` do?"

## Procedure

1. **Locate** `repos/pipeline-common/vars/` — if missing, surface and stop.

2. **List all `.groovy` files** in that directory. Each file is one step.

3. **Fan-out reading** — for each file, extract:
   - **name**: filename minus `.groovy`
   - **signature**: signature of `call(...)` or any documented entry. If multiple `call` overloads, list them on one line.
   - **doc comment**: the leading `/** ... */` block if present.
   - **one-line purpose**: synthesized from the doc comment + body. Keep to one sentence.
   - **side effects**: notable ones — does it write files, call external APIs, set Jenkins env, mutate workspace? Tag as `[fs] [net] [env] [sh]` in a tags column.

   Use 2-3 parallel Explore agents, each handling a batch of ~20 files. Reading one file at a time would be too slow — but reading them all in one agent context might be tight, hence the batching.

4. **Sort alphabetically by name.**

5. **Write** the table to `.claude/knowledge/groovy-vars.md` between the `## Steps` and `## Notes` markers. Preserve the header + Notes section.

6. **Update** `Last refreshed:` stamp.

7. **Report** to the user: count of steps catalogued, any vars files that had no `call()` (probably helpers), anything notably surprising (steps that shell out heavily, steps with no docs).

## Output row format

```markdown
| Name | Signature | Tags | One-line purpose |
|---|---|---|---|
| `orbitDeploy` | `call(Map config)` | [net][env] | Deploys a built artifact to the named environment via CDA, sets `${env.DEPLOY_URL}`. |
```

## Guardrails

- Read-only against pipeline-common.
- If a `call()` signature can't be parsed (unusual Groovy syntax), still create a row and put `?` in the signature column.
- One-line purpose stays at one line — push deeper notes into the `## Notes` section of `groovy-vars.md`.
