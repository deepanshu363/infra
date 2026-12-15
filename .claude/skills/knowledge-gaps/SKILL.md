---
name: knowledge-gaps
description: List things we don't know yet — TBDs in memory, knowledge/, and per-repo CLAUDE.md files. Suggests which skill would fill each gap. Use when the user says "/knowledge-gaps" or "what don't we know?"
---

# knowledge-gaps

Makes ignorance visible. The SessionStart hook also calls a subset of this — but this skill goes deeper.

## Procedure

1. **Run** `scripts/gaps.ps1` — greps the knowledge directories for `TBD`, `TODO`, `<unknown>`, `?`, `(populated by`.

2. **Group results** by file, then by topic:
   - Repo ownership gaps (rows with `TBD` in `people.md`)
   - Empty knowledge files (`failure-modes.md`, etc.)
   - Per-repo CLAUDE.md sections marked TBD
   - Memory entries with `<unknown>` placeholders

3. **For each gap**, suggest the filling skill:
   - Repo owner missing → run `/learn-repo <name>` (may find it in README)
   - Failure-mode catalog empty → mention "fills over time via `/find-bug-source`"
   - Jenkins index outdated → run `/index-jenkins`
   - Groovy vars catalog outdated → run `/index-groovy-vars`

4. **Rank** by blocking-ness (gaps that block common workflows first; nice-to-haves last). Heuristic: an unknown owner of a repo Deepanshu touches weekly > an unknown owner of a repo he touches monthly.

5. **Print** as a short, action-oriented list. Each gap = one line: `[file:line] — gap → suggested skill`.

## Guardrails

- Read-only. Never edits files to "fill" gaps automatically — that's the job of the specific filling skill.
- Don't include gaps that are deliberately empty by design (e.g. `failure-modes.md` starts empty — note it once, don't list every missing row).
