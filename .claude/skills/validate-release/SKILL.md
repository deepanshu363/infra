---
name: validate-release
description: End-to-end Orbit release-validation automation. Takes a release version (e.g. `4.19.0`) or a release-page URL, reads the dev-side release notes + QA-side testing doc, discovers all PDSBUIL tickets + their PRs, proposes a Jenkins validation plan (QA-doc baseline + LLM additions per PR), triggers approved jobs on QA Jenkins, monitors until done, then posts findings back to Jira + the QA Confluence page. Two human-approval gates: before triggering jobs, and before writing findings. Use when the user says "validate release X.Y.Z" or "/validate-release ...". NEVER runs against PROD Jenkins.
---

# validate-release

End-to-end release-validation orchestrator. Composes 7 skills behind 2 human gates.

## Inputs

- Bare version: `4.19.0` (assumed full release; checks `is_hotfix` from `confluence-release-page` and uses HF page-type if so).
- Or release-page URL (dev OR QA side): `https://enterprisetools.atlassian.net/wiki/spaces/PDS/pages/.../Orbit+4.19.0+Release+Notes` etc.
- Flags:
  - `--plan-only` — runs Phases 1–2 only, stops at the Gate-1 plan. No Jenkins triggers, no writes.
  - `--resume` — detects existing `.claude/state/releases/<version>/` and continues from the furthest-completed phase.
  - `--prod` — required (plus a confirmation prompt) before triggering anything against PROD Jenkins. Default refuses PROD URLs.
  - `--skip-deep-review` — skip the Phase-5 deep per-ticket writeups. The Phase-1 light pass still runs (Gate 1 depends on it).
  - `--refresh` — refresh-only mode. Re-fetches Jira state for every ticket in the existing release state dir (with comments + changelog), rotates the snapshot, regenerates per-ticket `## Progress` sections, and updates `<state-dir>/progress.md`. Does NOT re-do discovery, planning, triggers, or deep writeups. Run this any time you want to pull the latest Jira state into the rollup. See `deep-review/SKILL.md` "Refresh mode" for the workflow shape.

## Pre-flight (always)

Before any phase runs:

1. **Atlassian MCP auth**: call `mcp__atlassian__atlassianUserInfo`. On failure → `Atlassian MCP not authenticated. Run /mcp and re-authorize atlassian, then retry.` and stop.
2. **GitHub PAT**: check `$env:GITHUB_PAT` is set (loaded from `.claude/settings.local.json`). If missing → instruct user to fix.
3. **Jenkins token**: check `$env:JENKINS_TOKEN` is set. Run a quick `jenkins-job -Action whoami -Url $env:JENKINS_URL_QA/product/proteto` to validate. 401 → instruct user to rotate the token in `settings.local.json`.
4. **Version normalization**: if input is a URL, extract version from the page title. If a bare string, validate against `^\d+\.\d+\.\d+$`.
5. **State dir**: create `.claude/state/releases/<version>/` if missing. If existing AND `--resume` not passed, ask the user "Existing state for {version} found. Resume, restart fresh, or abort?"

## Procedure

### Phase 1: DISCOVER (read-only)

Goal: build `discovery.json` — every ticket, every PR, every diff for this release.

1. Invoke `confluence-release-page -Version <X.Y.Z> -PageType dev` → dev page JSON (components, umbrella Jira keys, per-component Jira keys).
2. Invoke `confluence-release-page -Version <X.Y.Z> -PageType qa` (or `qa-hf`) → QA testing doc JSON (baseline tests).
3. Union of all Jira keys from dev page = `release_tickets[]`.
4. **Fan out per-ticket analysis** — for each ticket, spawn an `Agent` (Explore type, batches of up to 8 in parallel):
   - Agent input: ticket key.
   - Agent task: invoke `jira-to-validation` (read-only mode — pass `--no-test-execution` so it only enumerates PRs, doesn't try to run anything).
   - Agent output: `{ticket, summary, assignee, prs[{url, title, changed_files[]}]}` JSON.
5. Merge all agent outputs into `discovery.json`:
   ```json
   {
     "version": "4.19.0", "is_hotfix": false,
     "dev_page": { ... }, "qa_page": { ... },
     "tickets": [
       { "key": "PDSBUIL-3551", "summary": "...", "prs": [...] },
       ...
     ]
   }
   ```
6. Persist `discovery.json` to state dir.
7. **Light-pass risk triage** (Amendment A) — fan out `deep-review -Mode light` for every ticket in `discovery.tickets[]` (8 in parallel max). Per ticket: (a) fetch Jira summary + status via `mcp__atlassian__getJiraIssue`; (b) `powershell -NoProfile -File .claude/skills/deep-review/scripts/run-light.ps1 -Ticket <KEY> -StateDir <state-dir> -JiraSummary "<summary>" -JiraStatus "<status>"`. Each writes `<StateDir>/tickets/<KEY>-light.json`. Diffs are NOT fetched here — filename heuristics only, so this stays cheap.
8. **Aggregate** all `tickets/<KEY>-light.json` into `<StateDir>/tickets-light.json` (a flat array sorted by `risk_level` desc then by `ticket`). This is the input to Gate-1's risk-triage block.

**prs.json policy (Amendment C)**: `prs.json` stores **filenames only** — diffs are fetched **lazily** in Phase 5 by `deep-review -Mode deep`. Don't enrich upfront; pre-fetching diffs for 40+ PRs would multiply Phase 1 latency for data consumed only on tickets the user actually drills into.

### Phase 2: PLAN

1. Build the input JSON for `map-prs-to-validation`:
   - `baseline_tests` = `qa_page.tests_generic[]` (from discovery).
   - `prs` = flattened list of `(ticket, pr_url, changed_files[])` from discovery.
2. Invoke `map-prs-to-validation` → `plan.json` with the union of QA-doc baseline + rule matches + LLM proposals.
3. Persist `plan.json` to state dir.
4. **GATE 1** (Amendment B): present **risk triage first**, then the plan. Format:
   ```
   Release X.Y.Z — per-ticket risk triage (from tickets-light.json):
     [HIGH]  PDSBUIL-3632  Add jenkins svc accounts to provisioner
             why: terraform + Settings.cs change; cross-repo; no test files
             QA hints: Jenkins Server Provisioning, Terraform plan diff
     [MED]   PDSBUIL-3551  BOM Lifecycle API rev
             why: 22 files, single repo, has unit tests
     [LOW]   PDSBUIL-3416  (no PRs found — dev work not pushed?)
     ...

   Plan: N tickets, M PRs across K repos, J jobs to trigger
     Generic baseline (will fire):
       1. Jenkins Validation        — qa-doc
       2. Radar Validation          — qa-doc
       ...
     Rule-matched (will fire):
       1. BOM Lifecycle             — rule "radar-bom-api" — from PDSBUIL-3551 PR
       ...
     LLM-proposed (review carefully):
       1. Custom Vault Smoke        — llm 72% — BomService.cs touched
       ...

   Approve all and trigger? (yes / no / edit)
   ```
   Risk block ordering: HIGH first, then MED, then LOW. Per-ticket lines come from `tickets-light.json`: `summary`, `risk_reasons[]` (first 2), `qa_test_suggestions[]` (first 3).
   On `edit`, let the user paste a comma-separated list of job indices to **skip**, then re-confirm.
   On `--plan-only`, stop here.
   On `no`, abort.

### Phase 3: TRIGGER (post-Gate-1)

1. **PROD safety**: if any job URL contains `jenkins.orbit.corp.entsec.com` (no `-qa`), abort unless `--prod` flag was set AND user re-confirms with explicit "yes trigger PROD".
2. For each approved job in `plan.json`:
   - Invoke `jenkins-job -Action trigger -Url <job_url>`. Capture the queued build number.
   - In parallel; respect Jenkins's queue (don't fire more than 16 at once).
3. Persist `triggered.json` to state dir with `{job_url, build_number, triggered_at}` per entry.

### Phase 4: MONITOR

Use the `Monitor` tool with a per-job poll command that emits one event per state change and exits when all are settled:

```powershell
$jobs = Get-Content .claude/state/releases/<version>/triggered.json | ConvertFrom-Json
$state = @{}; $jobs | ForEach-Object { $state[$_.job_url] = $null }
while ($state.Values -contains $null -or $state.Values -contains 'BUILDING') {
    foreach ($j in $jobs) {
        $status = & .claude/skills/jenkins-job/scripts/jenkins.ps1 -Action status -Url $j.job_url -Build $j.build_number 2>$null
        # parse Result + Building from $status
        if ($state[$j.job_url] -ne $newState) {
            $state[$j.job_url] = $newState
            "{0}: {1}" -f $j.job_url, $newState   # emits one event per change
        }
    }
    Start-Sleep 30
}
```

For each FAILED job:
- Invoke `jenkins-job -Action console` to fetch the tail.
- Invoke `find-bug-source` with the failure signature to categorize (NEW failure vs known [failure-mode](.claude/knowledge/failure-modes.md)).

Persist `results.json` to state dir:
```json
{
  "version": "4.19.0",
  "completed_at": "...",
  "jobs": [
    { "job_url": "...", "build_number": 42, "result": "SUCCESS", "duration_s": 540 },
    { "job_url": "...", "build_number": 7, "result": "FAILURE", "duration_s": 60, "console_url": "...", "failure_category": "known: pip-index-stale" }
  ]
}
```

### Phase 5: REPORT

0. **Deep-pass writeups** (Amendment D) — unless `--skip-deep-review` was passed: for every ticket in `discovery.tickets[]`, generate a cross-validated deep writeup using the **4-stage pipeline** documented in `.claude/skills/deep-review/SKILL.md`.

   Use the Workflow tool to orchestrate (44 agents total for an 11-ticket release — pipelined so wall-clock ≈ slowest single ticket chain, not the sum). The canonical workflow script lives under each release's state dir after first invocation; for the inline form see `validate-release/SKILL.md` history or invoke `Workflow` with the per-ticket pipeline:

   ```
   pipeline(TICKETS,
     ticket  => agent(fetch_diffs_prompt(ticket)),        // Stage 1: fetch diffs
     fetched => agent(primary_review_prompt(fetched)),    // Stage 2: primary draft (uses prompts/primary-review.md)
     async (draft, ticket) => {                            // Stages 3+4
       const [correctness, completeness] = await parallel([
         () => agent(crossval_correctness_prompt(draft, ticket)),   // prompts/crossval-correctness.md → JSON
         () => agent(crossval_completeness_prompt(draft, ticket))   // prompts/crossval-completeness.md → JSON
       ])
       return agent(synthesize_prompt(draft, correctness, completeness, ticket))  // prompts/synthesize.md → writes <KEY>.md
     }
   )
   ```

   Pre-stages handled by helper scripts:
   - `run-deep.ps1 -Action check` shortcuts on `SKIP exists` / `STUB no-prs` / `STUB trivial-bumps` (script writes the stub directly — workflow skips that ticket).
   - `pr-context/scripts/pr.ps1 -Action diff -Ref <ref> -MaxDiffLines 1500` is the diff fetcher called by Stage 1 (max 5 concurrent per ticket for GHE QoS).

   Outputs per ticket:
   - `tickets/<KEY>.md` — final cross-validated writeup with 10 sections + `## Review provenance` footer documenting the 3-stage process + reviewer verdicts. Hallucinated citations and unreconciled high-severity correctness issues appear in a `## Verification warnings` footer.
   - `tickets/<KEY>.diffs/<repo>-<num>.diff` — raw diffs preserved for audit.

1. Compose human-readable findings → `<state-dir>/report.md`:
   - Top: summary `{N pass, M fail, K skipped}`.
   - Per-ticket breakdown: which jobs ran for which ticket, results, console links for failures.
   - **Per-ticket embedded sections** (Amendment D): for each ticket whose `tickets/<KEY>.md` exists, embed its `## Expert correctness opinion`, `## Questions for the dev`, `## What QA should test`, and `## Questions for QA (you)` sections inline, followed by a footer `→ full writeup: tickets/<KEY>.md`. The Questions sections are surfaced in the top-level report because they are the most actionable items — things that block sign-off until answered.
   - Per-failure detail: signature + `find-bug-source` analysis + suggested next step.
2. Invoke `release-writeback -Mode preview -Version <X.Y.Z>` → fetches current Confluence page, emits a unified diff of what would be written.
3. **GATE 2**: show the user `report.md` + the writeback preview. Ask:
   ```
   Apply findings to:
     - {N} Jira tickets ({list of keys})
     - QA Confluence page "Orbit Release X.Y.Z - Testing Document"
   
   Show diff? (already saved to writeback-preview.md)
   Apply? (yes / no / jira-only / confluence-only)
   ```

### Phase 6: WRITEBACK (post-Gate-2)

Invoke `release-writeback -Mode apply` with the user's selected scope. On success, surface:
- Confluence page URL (now updated)
- Count of Jira comments posted (with keys)
- Path to `report.md` + `writeback-applied.json`

## Guardrails (non-negotiable)

- **PROD Jenkins refused by default.** Trigger phase aborts on any URL containing `jenkins.orbit.corp.entsec.com` without the explicit `--prod` flag PLUS a second user confirmation.
- **Two gates are mandatory.** Even with `--resume`, the gates re-fire if their phase is being entered (vs skipped).
- **MCP auth checked before each MCP-touching phase**, not just at startup. (Tokens can expire mid-run.)
- **Confluence page title regex must match** before writeback even gets a diff preview.
- **All Jenkins triggers are on QA Jenkins (`jenkins-qa.orbit.corp.entsec.com`) by default.**
- **Resume safety**: if state dir has `triggered.json` but no `results.json`, on resume jump directly to Phase 4 (monitor). Don't re-trigger.
- **Never auto-creates Jira tickets.** If a failure looks like a new bug, surface it as a suggestion in `report.md` with text the user can paste into Jira themselves.
- **`deep-review` never posts.** The per-ticket writeups in `tickets/*.md` are local-only by design. `release-writeback` reads `report.md` only — it never picks up `tickets/*.md`. (Contract test: writeback preview must contain zero text from `tickets/*.md`.)

## Output paths after a successful run

```
.claude/state/releases/<version>/
├── discovery.json
├── tickets-light.json          ← Phase 1 step 8 aggregate (Gate 1 input)
├── plan.json
├── triggered.json
├── results.json
├── tickets/                    ← deep-review outputs
│   ├── PDSBUIL-3632-light.json
│   ├── PDSBUIL-3632.md         ← Jira-link header + Progress section + cross-validated writeup
│   ├── PDSBUIL-3632.diffs/
│   │   ├── orbit-provisioner-201.diff
│   │   └── ...
│   └── ...
├── jira-snapshot.json          ← latest fetched Jira state (status + comments + changelog per ticket)
├── jira-snapshot.prev.json     ← previous snapshot (for delta on next refresh)
├── progress.md                 ← living release-level rollup (run with --refresh to update)
├── report.md                   ← embeds per-ticket Expert opinion + What to test
├── writeback-preview.md
└── writeback-applied.json
```

These are auditable artifacts. Keep them in git if the release validation is significant; otherwise periodic cleanup via `memory-review`.

## Common scenarios

**First run on a new release**:
```
/validate-release 4.19.0
```

**Want to see the plan only, no jobs yet**:
```
/validate-release 4.19.0 --plan-only
```

**Resume after a network hiccup mid-monitor**:
```
/validate-release 4.19.0 --resume
```

**Run against a specific URL instead of the bare version** (useful for HF releases or odd page titles):
```
/validate-release https://enterprisetools.atlassian.net/wiki/spaces/PDS/pages/1074823186/Orbit+4.18.2+Release+Notes
```
