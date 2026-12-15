---
name: pr-context
description: Pull a GitHub Enterprise PR's metadata, diff, file list, CI status, and linked Jira ticket via REST. Use when the user provides a PR URL/number, or when another skill (jira-to-validation) needs PR data.
---

# pr-context

Fast PR readout for GitHub Enterprise (`github.trellix.com`) using the REST API directly via PowerShell.

Uses `scripts/pr.ps1` — no `gh` CLI dependency (corp network blocks the `gh` binary download).

## Setup expectation

Env vars (loaded from `.claude/settings.local.json`):
- `GITHUB_PAT` — your GHE personal access token
- `GHE_HOST` — `github.trellix.com`
- `JIRA_PROJECT_KEYS` — comma-separated, e.g. `PDSVAL,PDSBUIL,ORST` (used by `linkedJira` action)

## Inputs

Any of these forms:
- Full PR URL: `https://github.trellix.com/<owner>/<repo>/pull/<N>`
- Shorthand: `<owner>/<repo>#<N>`
- Bare `-Ref <owner>/<repo> -Number <N>`

## Procedure

Dispatch to `scripts/pr.ps1`:

```powershell
# Full metadata + CI roll-up
powershell -NoProfile -File .claude/skills/pr-context/scripts/pr.ps1 -Action view -Ref <ref>

# File list sorted by churn
powershell -NoProfile -File .claude/skills/pr-context/scripts/pr.ps1 -Action files -Ref <ref>

# Unified diff (capped at 2000 lines by default; pass -MaxDiffLines to change)
powershell -NoProfile -File .claude/skills/pr-context/scripts/pr.ps1 -Action diff -Ref <ref>

# CI check details per context
powershell -NoProfile -File .claude/skills/pr-context/scripts/pr.ps1 -Action checks -Ref <ref>

# Linked Jira keys (extracted from title/body/branch using JIRA_PROJECT_KEYS)
powershell -NoProfile -File .claude/skills/pr-context/scripts/pr.ps1 -Action linkedJira -Ref <ref>
```

## Report shape

For `view`:
- Title, author, base→head, files-changed count, CI state, mergeable
- Body (often contains the Jira ref)

For `files`:
- Top-of-list files are the most churned — prioritize reading these for context

For `diff`:
- Full unified diff up to `-MaxDiffLines`; if larger, surface only file-list + cherry-pick the most touched files via `Read`

## Guardrails

- This skill is read-only. Never call `POST/PATCH/PUT/DELETE` endpoints from here.
- If a request returns 401/403/404, surface it — don't retry.
- For very large PRs (>2k diff lines), prefer `files` + targeted `Read` over loading full diff into context.
