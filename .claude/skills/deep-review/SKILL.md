---
name: deep-review
description: Per-ticket QA writeup generator for an Orbit release. Two modes - `-Mode light` (pre-Gate-1 risk triage from filenames + Jira description, fast) and `-Mode deep` (post-execution code-read writeup with expert correctness opinion, cross-checks, and learning notes). Reads from a `validate-release` state dir; writes only to that state dir under `tickets/`. Never posts to Jira or Confluence.
---

# deep-review

Produces per-ticket writeups for an Orbit release validation, intended as a QA learning aid AND a cross-check on the dev's PR work. Composed by `validate-release` (Phase 1 step 7 for `light`, Phase 5 step 0 for `deep`) but can be invoked standalone for any ticket whose data exists in a release state dir.

## Inputs

- `-Ticket <KEY>` — required, e.g. `PDSBUIL-3632`
- `-StateDir <path>` — required, e.g. `.claude/state/releases/4.19.0` (must contain `prs.json`)
- `-Mode light|deep` — required
- `-MaxDiffLines <int>` — deep mode only, default 1500. Passed through to `pr-context -Action diff`.
- `-Force` — re-run even if the output file already exists. Default: skip if output present.

## Outputs

- Light: `<StateDir>/tickets/<KEY>-light.json`
- Deep: `<StateDir>/tickets/<KEY>.md` plus raw diffs spooled under `<StateDir>/tickets/<KEY>.diffs/<repo>-<num>.diff`
- Status line on stdout: `OK <path>` / `SKIP <reason>` / `ERR <reason>`

## How Claude orchestrates this skill

The PS scripts under `scripts/` are pure data manipulators — they don't call MCPs or LLMs. Claude does those parts. Per invocation:

### Light mode

1. **Read Jira ticket** via `mcp__atlassian__getJiraIssue` (cloudId `enterprisetools.atlassian.net`, fields `summary,description,status,assignee,components`). Extract `summary` and `status.name` to a temp string.
2. **Dispatch the heuristic**:
   ```powershell
   powershell -NoProfile -File .claude/skills/deep-review/scripts/run-light.ps1 `
     -Ticket <KEY> -StateDir <path> `
     -JiraSummary "<summary string>" -JiraStatus "<status name>" `
     [-Force]
   ```
   The script reads `<StateDir>/prs.json`, applies the heuristic, optionally reads `<StateDir>/plan.json` for `qa_test_suggestions`, writes the JSON, prints `OK <path>`.
3. Done. No subagent involved.

### Deep mode (4-stage cross-validated pipeline)

The deep pass is a **cross-validated multi-agent pipeline** per ticket, not a
single subagent call. Four stages, four prompt templates under `prompts/`:

1. **Fetch diffs** — `run-deep.ps1 -Action check` produces the bundle.json
   listing PRs to fetch. Claude (or the workflow agent) shells out to
   `pr-context/scripts/pr.ps1 -Action diff` for each, spooling to
   `<StateDir>/tickets/<KEY>.diffs/<repo>-<num>.diff`. Max 5 concurrent
   fetches per ticket (GHE quality-of-service).

2. **Primary review** (`prompts/primary-review.md`) — one subagent per ticket
   reads ALL the spooled diffs, the Jira ticket JSON, and the plan.json
   excerpt for this ticket, then produces the v1 markdown draft. Locked
   10-section shape. Prompted to be CONCRETE because two adversarial
   reviewers will dispute every claim.

3. **Adversarial cross-validation** (two prompts, run in parallel):
   - `prompts/crossval-correctness.md` — an independent reviewer re-reads
     the diffs from scratch and tries to REFUTE every claim. Returns JSON
     listing factual errors, hallucinated citations, weak verdicts,
     missing concerns.
   - `prompts/crossval-completeness.md` — an independent reviewer checks
     the writeup is USEFUL as a QA artifact: missing requirements, vague
     PR summaries, missing test steps, missing dev/QA questions, weak
     learning notes. Returns JSON.

4. **Synthesize** (`prompts/synthesize.md`) — final subagent takes the
   primary draft + both critiques + the diffs, produces the final
   `<KEY>.md`. Applies correctness fixes strictly (rewrite or remove
   hallucinations, soften weak verdicts), integrates completeness gaps,
   and appends a `## Review provenance` footer documenting the 3-stage
   process and final reviewer verdicts. Any unresolved high-severity
   correctness issues become a `## Verification warnings` footer.

Per-ticket cost: 4 agent invocations (1 primary + 2 cross-val + 1 synth).
For an 11-ticket release: 44 agents, ideally pipelined so wall-clock is
dominated by the slowest single ticket chain, not the sum.

The pipeline is driven by a workflow script — see `scripts/run-pipeline.js`
for the canonical orchestration, or `validate-release/SKILL.md` Phase 5
which embeds the same logic into the release orchestrator.

## Light-pass JSON schema (locked)

```json
{
  "ticket": "PDSBUIL-3632",
  "generated_at": "2026-06-09T14:22:11Z",
  "mode": "light",
  "summary": "One-sentence plain-English purpose from Jira summary + PR titles.",
  "jira_status": "Ready for Testing",
  "risk_level": "low|med|high",
  "risk_reasons": [
    "touches Settings.cs (settings/secrets path)",
    "no test files in any PR",
    "spans 3 repos (orbit-provisioner, orbit-terraform, orbit-delivery) - integration risk"
  ],
  "pr_count": 5,
  "merged_pr_count": 5,
  "open_pr_count": 0,
  "top_changed_areas": [
    "orbit-provisioner/Libraries (3 files)",
    "orbit-terraform/resources (2 files)",
    "orbit-delivery/group_vars (3 files)"
  ],
  "qa_test_suggestions": [
    "Jenkins Server Provisioning",
    "Terraform plan diff on env/dev"
  ],
  "notes_for_deep_pass": "Cross-repo: check that service-account name in .tf matches the value Provisioner reads from appsettings.json."
}
```

## Risk-level heuristic (deterministic; auditable)

Applied in order; first match wins:

- **high** if ANY:
  - changed_files match `(?i)(/auth/|/security/|/crypto/|Credential|Vault|/Secret|secrets\.ya?ml|\.env(\.|$|\.j2$)|\.tf$|terraform/|service-account)` (strong signals only - infra-as-code, secrets material, auth surfaces; deliberately NOT `appsettings|Settings|Permissions` which are too common in this codebase)
  - `pr_count == 0` AND `jira_status` is in `{Done, Ready for Testing, In Testing, Closed}` (dev claims done, but no PRs visible)
  - any single repo has > 10 files AND zero filenames match `(?i)test|spec`
- **med** if ANY:
  - distinct repos count >= 2 (cross-repo integration risk)
  - total changed files > 20
  - changed_files match `(?i)Jenkinsfile|pipeline-common/vars/|\.groovy$`
- **low** otherwise.

## Tickets with no PRs

Light: emit `risk_level: "high"`, `risk_reasons[0]` = `"No PRs linked - dev code not pushed, ticket mis-linked, or work in a repo not crawled"`, `qa_test_suggestions` = `["Confirm with assignee before signing off release"]`.

Deep: write a stub `.md` with only `## Purpose`, `## Issue`, and `## Status` sections (no fabricated `## What dev changed`). No subagent invoked.

## Trivial dependency bumps

If every PR's changed_files match ONLY `^(package\.json|package-lock\.json|.*\.csproj|requirements\.txt|go\.mod|go\.sum|Gemfile\.lock|poetry\.lock|pnpm-lock\.yaml|yarn\.lock)$`, deep mode writes a 1-paragraph stub directly (no subagent invocation). The stub lists the bumped package names per PR if extractable from PR title.

## Deep-review subagent prompt template

The literal template lives at `prompts/deep-review-subagent.md`. Variables substituted at dispatch time:
- `{{ticket_key}}` — e.g. `PDSBUIL-3632`
- `{{jira_json}}` — JSON blob of the ticket
- `{{pr_diffs_paths}}` — newline-list of absolute paths to spooled `.diff` files
- `{{plan_json_excerpt}}` — JSON array of jobs in plan.json that mention this ticket in `why`

The template enforces 8 rules; see `prompts/deep-review-subagent.md`.

## Markdown shape (locked - the aggregator depends on section order)

```
# <KEY> - <summary>

## Purpose
One paragraph in plain English: what the ticket aims to accomplish.

## Issue
One paragraph: the bug or gap motivating the change. Quote Jira description if useful.

## What dev changed
### PR #N <repo> - "<PR title>"
**Files:**
- `path/to/File.cs` - one-line plain-English what-and-why
- ...
**Plain English:** one-sentence net effect of this PR on the system.

(repeat per PR)

## Expert correctness opinion
Verdict: <looks correct | minor gap | real problem>
- bullet, citing file:line
- bullet, citing file:line

## Cross-check
- **Security**: finding (or "no concern found")
- **Error handling**: finding
- **Tests**: count + adequacy
- **Edge cases**: cross-repo consistency, idempotency, rollback path

## Questions for the dev
Things the reviewer noticed in the diff but cannot resolve from the diff alone.
One concrete question per line that the dev can answer in a sentence.
Single-line "None - ..." if nothing.

## What QA should test
1. Concrete imperative step (verifiable)
2. ...
Jenkins jobs to consider: <list>

## Questions for QA (you)
Things the reviewer doesn't know about the Orbit validation setup that you
(Deepanshu) need to answer or research. Common shapes:
- "Is there already a Jenkins job for X? If not, create one called Y that does Z."
- "Do we test API `GET /api/foo`? If not, add it to pipeline-common smoke suite."
Single-line "None - existing baseline coverage should be sufficient." if nothing.

## Learning notes for QA
Two paragraphs teaching the area: where files live, runtime flow, why this matters.
```

## Guardrails

- Skill never writes outside `<StateDir>/tickets/` (enforced by every script's path-prefix assertion).
- Never calls `mcp__atlassian__addCommentToJiraIssue`, `mcp__atlassian__updateConfluencePage`, or any `release-writeback` action.
- If `<StateDir>/prs.json` is missing the ticket entry → write a "no-PR" stub and exit 0 (not error). Same as the no-PR-found branch.
- Diff fetch failures (404, network) recorded as `> WARN: diff unavailable for <PR>` lines in the writeup; the writeup still renders with whatever diffs did succeed.
- The deep subagent prompt is forbidden from inventing code it didn't see (rule 1); the orchestrator grep-validates cited paths.

## Reuses (do not reimplement)

- `pr-context` — fetches PR diffs. Deep mode shells out to it.
- Atlassian MCP — for Jira ticket reads.
- `jira-to-validation` is NOT called by this skill (it would duplicate the PR-link work already done by `validate-release` Phase 1).

## Refresh mode (Jira progress tracking)

Beyond light + deep, a third orchestration mode keeps the writeups alive after Jira state changes (dev answers a question, status flips, new comment posted).

**How it works:**

1. **Workflow fans out 14 parallel Jira fetchers** — one agent per ticket, each calls `mcp__atlassian__getJiraIssue` with `expand: "comment,changelog"` and returns structured JSON (summary, description, status, assignee, comments[], updated).
2. **Snapshot writer** saves the merged result to `<StateDir>/jira-snapshot.json`, rotating any existing snapshot to `<StateDir>/jira-snapshot.prev.json`.
3. **PS updater** (`scripts/update-progress.ps1`) runs deterministically:
   - **Per ticket .md**: prepends/replaces a `**Jira:** [KEY](url) | Status: ... | Updated: ... | Refreshed: ...` header line right after the H1. Inserts/replaces a `## Progress` section before the `## Review provenance` footer with current state, deltas vs. prev snapshot (new comments, status changes), outstanding question counts (parsed from the .md itself), and a QA validation checklist.
   - **Release-level `<StateDir>/progress.md`**: living rollup with per-ticket status table (sorted HIGH→LOW), blockers section (HIGH risk + not Done), recent Jira activity, how-to-use footer.

**Refresh is idempotent and re-runnable.** Each run rotates the snapshot, so deltas always compare against the previous refresh. First refresh on a release establishes the baseline (no deltas to show).

**Standalone PS invocation** (no Jira refetch — just regenerate Progress sections + progress.md from current snapshot):

```
powershell -NoProfile -File .claude/skills/deep-review/scripts/update-progress.ps1 -StateDir .claude/state/releases/<version>
```

## Standalone invocation

Direct usage outside `validate-release`:

```
/deep-review -Ticket PDSBUIL-3632 -StateDir .claude/state/releases/4.19.0 -Mode deep
```

The state dir must already contain `prs.json` (built by `validate-release` Phase 1).
