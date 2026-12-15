---
name: master-run-report
description: Analyse a Jenkins fan-out parent build (e.g. ProTeTo NPS_Tests / load_main_job) — fetch all child jobs, classify each as passed / failed / stuck, extract known root causes for the failed and stuck ones, and produce a GChat-ready Markdown report. Use whenever the user pastes a load_main_job URL or asks "monitor / status / report on run #N".
---

# master-run-report

One shot: paste a `load_main_job/<N>/` URL (QA or PROD), get a paste-ready GChat report back.

## What it does

1. Reads the parent build console → extracts every `Starting building: <label> #<n>` line → list of children.
2. For each child, fetches the Jenkins API (result, duration, builtOn).
3. For every `FAILURE` / `ABORTED` / `BUILDING` child, downloads the console tail and matches known error patterns:
   - **Artifactory / pip proxy** — `Could not find a version that satisfies the requirement orbit_pypeline` + `Cannot connect to proxy` / `ConnectTimeout to artifactory.trellix.com`
   - **CDA machine deprecated** — HTTP 400 + `is deprecated as of <date>`
   - **CDA machine missing** — HTTP 404 + `CDA Machine not found`
   - **NPS provisioning failed** — `COMPLETED_WITH_ERROR` + `ORBIT_PROV Failed` (picks up `provisionMachineAsync` / `deployNRA` / `canProvision`)
   - **AWS SHA2 signing timeout** — `execute-api...amazonaws.com` + `--- [FAILURE IN Signing Test] ---`
   - **Mac signing server timeout** — `mac-fastsigningsvr` + `--- [FAILURE IN Mac OSX Signing] ---`
   - **STUCK: node offline** — building + `Still waiting to schedule task` + `<node> is offline`
   - **STUCK: hanging** — building with no clear reason
   - **ABORTED by parent** — parent killed the child mid-run
4. Groups failures by category (same error → one bullet with all labels), then writes the report to `reports/load_main_job-<env><build>-gchat.md`.

## Setup

Env vars auto-loaded from `.claude/settings.local.json` via `.claude/scripts/load-env.ps1`:
- `JENKINS_USER` (`svc-pdsval-test`)
- `JENKINS_TOKEN`

The script auto-detects QA vs PROD from the URL host (`jenkins-qa.*` → QA, anything else → PROD).

## Usage

Basic — analyse a run, write the default report file:
```powershell
powershell -NoProfile -File .claude/skills/master-run-report/scripts/master-run-report.ps1 `
  -Url https://jenkins.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/NPS_Tests/job/load_main_job/8/
```

Skip AWS SHA2 signing failures + Mac OSX signing failures (known infra issue the user often wants to hide):
```powershell
powershell -NoProfile -File .claude/skills/master-run-report/scripts/master-run-report.ps1 `
  -Url <parent-url> -IgnoreSigning
```

Write to a specific file:
```powershell
powershell -NoProfile -File .claude/skills/master-run-report/scripts/master-run-report.ps1 `
  -Url <parent-url> -OutFile reports/my-run.md
```

Fetch more console context (default 2000 lines) — useful when the failure marker is deep in a big log:
```powershell
powershell -NoProfile -File .claude/skills/master-run-report/scripts/master-run-report.ps1 `
  -Url <parent-url> -TailLines 4000
```

## Output

- Markdown report at `reports/load_main_job-<env><build>-gchat.md` (default) — paste directly into GChat.
- Raw console tails for each analysed child cached under `.claude/skills/master-run-report/scripts/_logs_<env><build>/` — inspect if the classifier picked the wrong bucket.
- Console summary printed with counts.

## When to invoke

- User pastes a `.../job/load_main_job/N/` URL — QA or PROD.
- User says "check master run", "status of run #N", "what failed in the last master run", "make a report", "post to GChat".
- User says "ignore signing" / "ignore AWS SHA2" → add `-IgnoreSigning`.

## Behaviour notes

- The report follows the format that worked in prior runs: header + counts, `*Failed:*` grouped by category (labels collapsed on the same bullet), `*Stuck:*` with node name / IP / JobGuid, optional collapsible passed list.
- PROD parent builds do not require confirmation to read (this skill is read-only — no build triggering).
- If the parent is still building, children still in `BUILDING` state are treated as stuck-candidates and classified from their console tail (a genuine mid-flight child usually shows as `STUCK: hanging` — user can decide whether to wait and re-run).
- If a new error pattern shows up, add it to the `Classify` function in the script — order matters (first match wins).
