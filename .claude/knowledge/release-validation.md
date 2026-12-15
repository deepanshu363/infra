# Release-Validation Automation — Operator Handbook

**Audience**: Deepanshu + future validation team members. **Source of truth** for how `/validate-release` works in practice. Keep this current as the workflow evolves.

Cross-refs: the 4 skills are at `.claude/skills/{validate-release, confluence-release-page, map-prs-to-validation, release-writeback}/`. The orchestrator's per-release state lives in `.claude/state/releases/<version>/`.

---

## TL;DR

```
/validate-release 4.19.0
```

Then watch for two prompts:
1. **Gate 1** — "Here's the plan, N jobs. Approve all?" (Jenkins triggers)
2. **Gate 2** — "Here's the report + diff preview. Apply?" (Jira + Confluence writes)

PROD Jenkins is blocked by default. Need `--prod` plus an extra confirmation.

---

## What it does, end to end

| Phase | What | Skill | Output |
|---|---|---|---|
| Pre-flight | Verify MCP/Jenkins/GHE auth + writable state dir | `validate-release/scripts/preflight.ps1` | exit 0/1 |
| 1 Discover | Read dev release-notes + QA testing-doc; fan out per-ticket via Agent | `confluence-release-page`, `jira-to-validation`, `pr-context` | `discovery.json` |
| 2 Plan | Merge QA baseline + path-rule matches + LLM proposals | `map-prs-to-validation` | `plan.json` → Gate 1 |
| 3 Trigger | Fire all approved jobs on QA Jenkins (parallel, capped) | `jenkins-job -Action trigger` | `triggered.json` |
| 4 Monitor | Poll jobs until all settle; classify failures | `jenkins-job -Action status/console`, `find-bug-source` | `results.json` |
| 5 Report | Build human-readable report + writeback preview | (orchestrator) + `release-writeback -Mode preview` | `report.md`, `writeback-preview.md` → Gate 2 |
| 6 Writeback | Post Jira comments + update QA Confluence page | `release-writeback -Mode apply` | `writeback-applied.json` |

All state under `.claude/state/releases/<version>/` is the audit trail. Keep it for any release worth re-tracing.

---

## When to use `--plan-only`

First time validating a release? Run `/validate-release X.Y.Z --plan-only` to get just the plan without firing anything. Sanity-check that:
- The discovered tickets match what's actually in the dev release-notes page (eyeball the count).
- The proposed jobs make sense (no obviously-wrong LLM picks).
- The plan covers what the QA testing doc already lists as Generic Validation.

If the plan looks off, edit `.claude/skills/map-prs-to-validation/rules.json` to add a new path rule, or fix the QA page baseline. Then re-run.

---

## How to extend the path → jobs mapping

The file `.claude/skills/map-prs-to-validation/rules.json` is editable without touching code. Add an entry to `rules[]`:

```json
{
  "id": "your-new-rule-id",
  "pattern": "^repos/some-repo/path/to/.+\\.cs$",
  "jobs": [
    { "job_url": "https://jenkins-qa.../proteto/job/ProTeTo/job/.../job/YourJob/", "name": "Your Job" }
  ],
  "confidence": 85,
  "why": "One-line reason that will show up in the Gate 1 plan output"
}
```

After editing, run `/validate-release <prior-version> --plan-only` against an old release that touched those files to verify the mapping fires correctly.

The path pattern is a regex matched against paths relative to the workspace root (e.g. `repos/radar-backend/RadarBackend/Controllers/BuildController.cs`). Anchor with `^` to avoid surprise matches.

---

## How to recover from mid-run failures

### MCP token expires mid-run

Symptom: orchestrator stops in Phase 1 (discovery) or Phase 5 (writeback preview) with `Atlassian MCP not authenticated`.

Fix: run `/mcp atlassian` in the session, then `/validate-release X.Y.Z --resume`. The skill detects existing state and continues from where it stopped.

### Jenkins token rotated

Symptom: pre-flight fails with `Jenkins QA reachability failed (401)`.

Fix: rotate the token in `.claude/settings.local.json` per the comment there. Re-run.

### Jenkins job triggered but you killed the session before monitoring

Symptom: `triggered.json` exists, no `results.json`.

Fix: `/validate-release X.Y.Z --resume`. Skill jumps directly into Phase 4 (monitor). Does not re-trigger.

### Confluence page got hand-edited while we were running

Symptom: Phase 6 aborts with "Confluence page version changed mid-flight; falling back to dry-run."

Fix: open `writeback-preview.md` in the state dir, paste the relevant cells manually. Or re-run Phase 5–6 after the human edit settles.

### A job we triggered keeps timing out

This is real test feedback, not a skill bug. Investigate the Jenkins console (`jenkins-job -Action console -Url <job_url>`). If it's the pip-index-stale failure mode we documented in `failure-modes.md`, fix the K8s pod template config (not Radar's BuildConfiguration — we corrected that earlier).

---

## What this automation does NOT do (intentional)

- **No PROD Jenkins triggers** — refused even with the `--prod` flag unless the user re-confirms in a separate prompt.
- **No milestone promotion** — does not advance any build past its current state (RTQA, RC, etc.). That stays manual.
- **No UI screenshot regression** — "validate the UI" means fire the existing UI smoke jobs and trust their results. No visual diffing.
- **No auto-Jira-ticket-creation** — if a failure looks like a new bug worth filing, `report.md` includes suggested ticket text but does not file it.
- **No cross-release correlation** — each run is one version.
- **No mid-run editing of in-flight test runs** — once triggered, jobs run to completion; the skill doesn't try to kill or restart them.

---

## Maintenance schedule

| Trigger | What to do |
|---|---|
| Every Orbit release | Run `/validate-release <version>`; archive the state dir if results were significant. |
| Every quarter | Run `/memory-review` on `.claude/state/releases/` and prune state dirs for releases >90 days old (unless they were significant). |
| Every quarter | Review `rules.json` for stale patterns (file paths that no longer exist; jobs that have been retired). |
| When new validation jobs are added on Jenkins | Add a rule entry mapping the relevant code paths to that job. |
| When a path-rule fires the wrong job | Tighten the regex; lower the confidence; or split into multiple narrower rules. |
| When the QA testing doc structure changes | Update `confluence-release-page/scripts/parse-page.ps1` to match the new HTML shape. |

---

## State directory contents (per release)

```
.claude/state/releases/<version>/
├── discovery.json           # Phase 1 — every ticket, every PR, every diff
├── plan.json                # Phase 2 — final approved job list (with provenance per entry)
├── triggered.json           # Phase 3 — {job_url, build_number, triggered_at}
├── results.json             # Phase 4 — {job_url, build_number, result, console_url, failure_category}
├── report.md                # Phase 5 — human-readable findings
├── writeback-preview.md     # Phase 5 — diff of what would be written to Jira/Confluence
└── writeback-applied.json   # Phase 6 — log of what was actually written (commentIds + page version)
```

Each file is self-contained JSON or markdown. Safe to share or paste into a ticket.

---

## Known limitations / things to improve later

1. **Parser is HTML-fragile** — if the dev or QA page template changes (someone re-styles the component-version table), `parse-page.ps1` may need updating. Fail-loud is built in (parser returns `parsed: false` rather than guessing) but you'll need to extend the parser.
2. **The LLM-proposal pass in `map-prs-to-validation` is non-deterministic** — same diff might yield different proposals on different runs. Trust the confidence score; require manual approval at Gate 1.
3. **No retry budget on Jenkins triggers** — if a trigger fails (queue full, etc.) the orchestrator surfaces it; you re-run.
4. **No partial-success state** — if 8 of 10 Confluence row updates land and the 9th fails (page version race), the whole write rolls back to dry-run. Better than partial corruption but means re-work.
5. **Auth tokens are not auto-refreshed** — MCP token expiry happens silently and is only detected when a call fails. A periodic preflight job could keep them warm.
