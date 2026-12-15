---
name: groovy-lib-lookup
description: Look up a Groovy step or function in the Orbit shared Jenkins library and explain what it does, its parameters, and its callers. Use when a Jenkinsfile calls a function and the user needs to understand its behavior.
---

# groovy-lib-lookup

Index over the shared Jenkins Groovy library so Claude can answer "what does `orbitDeploy(...)` actually do?"

## Inputs

- A function/step name (e.g. `orbitDeploy`, `validateConfig`).
- Optional: paste of the calling Jenkinsfile line for context.

## Procedure

1. **Locate the lib repo.** Default: `repos/orbit-groovy-shared-lib/`. Confirmed via top-level `CLAUDE.md`.
2. **Search precedence** inside the lib:
   - `vars/<name>.groovy` (global pipeline step — most common)
   - `src/**/*.groovy` matching the class/method name
   - `resources/` if it's a template lookup
3. **Read the file.** Pull the function signature, defaults, any `@param` doc, and the body.
4. **Find callers** (optional, if user asks "who uses this"): grep across `repos/` for the function name.
5. **Report.**
   - Signature with defaults
   - One-paragraph plain-English description of what it does
   - Side effects (writes to Jenkins env, calls external API, mutates workspace)
   - Common pitfalls (anything the body suggests is failure-prone)

## Guardrails

- Never modify the shared library from this skill — read-only.
- If multiple matches, list them all rather than guessing.
