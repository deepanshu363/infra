---
name: learn-repo
description: Deep-dive onboarding for one repo in repos/. Reads README + build configs + top folders + Jenkinsfile + .orbit/, writes a repos/<name>/CLAUDE.md, and contributes glossary terms + owners to .claude/knowledge/. Use when the user says "/learn-repo <name>" or "onboard yourself to <repo>".
---

# learn-repo

Goal: produce a `repos/<name>/CLAUDE.md` that lets any future chat skip "what is this repo?" exploration.

## Input

A repo directory name under `repos/` (e.g. `orbit-validation`, `pdsValidation`, `pipeline-common`, `radar-backend`).

## Procedure

1. **Verify** `repos/<name>/` exists and is a git checkout. If not, surface and stop.

2. **Fan out reading** — launch 2 Explore agents in parallel for repos with >100 files, otherwise read directly:
   - **Agent A (architecture)**: Read `README*`, `CONTRIBUTING*`, top-level dir names, language-specific manifest (`package.json`, `pyproject.toml`, `setup.py`, `requirements.txt`, `build.gradle`, `settings.gradle`, `*.sln`, `*.csproj`). Identify: language, framework, entry points, build/test commands, runtime dependencies that point at *other Orbit repos or services* (Radar, CDA, ECM, etc).
   - **Agent B (Orbit integration)**: Read any `Jenkinsfile`, `.orbit/*.groovy`, `.orbit/README*`. Identify: which `pipeline-common` vars this repo calls, what jobs build it, where artifacts go.

3. **Synthesize** the agents' reports + your own quick scan into a per-repo CLAUDE.md following the template below.

4. **Side-effects** — update three other files:
   - **Glossary** (`.claude/knowledge/glossary.md`): any Orbit-specific term in the README that isn't already there → add a row alphabetically.
   - **People** (`.claude/knowledge/people.md`): any name with a role (`Lead`, `Owner`, `Maintainer`, etc.) → add a row. Flip the repo's row from `TBD` to the discovered owner.
   - **Decisions** (`.claude/knowledge/decisions.md`): any "we chose X because Y" in the README → add an entry dated today.

5. **Report back** to the user: 1-paragraph summary + the list of side-effects you applied.

## Per-repo CLAUDE.md template

```markdown
# <repo-name>

**Language**: <lang> — **Primary purpose**: <one line>
**Orbit role**: <where in the Orbit/Radar/Validation picture this sits>

## Architecture

<3-6 lines: entry points, key subsystems, runtime topology>

## Build & test

| Action | Command | Notes |
|---|---|---|
| Build | <cmd> | |
| Test | <cmd> | |
| Lint | <cmd> | |

## Key files / folders

- `<path>` — <why it matters>

## Dependencies on other Orbit repos / services

- <repo or service> — <how this repo uses it>

## Gotchas

- <anything that would surprise a new reader>

## Owners

<from people.md — name + how to reach>
```

## Guardrails

- Read-only inside the repo; never modify files in `repos/<name>/` except create/update its `CLAUDE.md`.
- If the repo has >500 files, cap exploration at top 2 dir levels + key files — don't try to read everything.
- If you can't find any meaningful info (empty README, no manifest), say so honestly in the CLAUDE.md rather than padding.
