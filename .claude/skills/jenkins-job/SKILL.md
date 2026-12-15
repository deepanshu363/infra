---
name: jenkins-job
description: Query or trigger a Jenkins job on any Orbit-managed Jenkins instance using the service-account API token. Supports whoami, jobs-list (works on instance root or any folder), last-build status, console log tail, job config, and build triggering. Use when the user asks about a Jenkins job, folder, build, console log, or pipeline failure.
---

# jenkins-job

Wraps Jenkins REST via PowerShell against Orbit Jenkins instances.

## Orbit Jenkins topology (important)

Jenkins on Orbit is **path-multiplexed**, not host-multiplexed. Multiple instances live under each hostname:

- **QA** host: `https://jenkins-qa.orbit.corp.entsec.com/`
  - Instance: `/product/proteto/` ← currently the only one known
- **PROD** host: `https://jenkins.orbit.corp.entsec.com/`

Inside each instance, jobs are organized in **folders** (the Folders plugin). A "job" URL like `/product/proteto/job/ProTeTo/job/NPS_Tests/` is a folder containing more jobs. Leaves are actual jobs you can build / read console logs from.

**Build any API URL by appending `/api/json` to the path-as-shown-in-browser.**

## Setup

Env vars auto-loaded from `.claude/settings.local.json` (via `.claude/scripts/load-env.ps1`):
- `JENKINS_USER` (`svc-pdsval-test`)
- `JENKINS_TOKEN`
- `JENKINS_URL_QA`, `JENKINS_URL_PROD`

## Inputs

- `-Url <full-url>` — paste any Jenkins URL the user gives you (instance root, folder, or job). Defaults to `$env:JENKINS_URL_QA` if omitted.
- Optional `-Build <N>` (defaults to `lastBuild`)
- Action: `whoami` | `jobs` | `status` | `console` | `config` | `trigger`

## Actions

```powershell
# Confirm auth (use first time in a session)
powershell -NoProfile -File .claude/skills/jenkins-job/scripts/jenkins.ps1 -Action whoami `
  -Url https://jenkins-qa.orbit.corp.entsec.com/product/proteto

# List children at the current URL (instance root, folder, or multibranch parent)
powershell -NoProfile -File .claude/skills/jenkins-job/scripts/jenkins.ps1 -Action jobs `
  -Url https://jenkins-qa.orbit.corp.entsec.com/product/proteto/job/ProTeTo

# Status of last build (or pass -Build 42 for a specific number)
powershell -NoProfile -File .claude/skills/jenkins-job/scripts/jenkins.ps1 -Action status `
  -Url https://jenkins-qa.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/NPS_Tests/job/<leaf-job>

# Console log (last 200 lines by default; pass -ConsoleTail 0 for full)
powershell -NoProfile -File .claude/skills/jenkins-job/scripts/jenkins.ps1 -Action console `
  -Url <leaf-job-url> -Build 42

# Trigger a build (REQUIRES USER CONFIRMATION FIRST — never assume)
powershell -NoProfile -File .claude/skills/jenkins-job/scripts/jenkins.ps1 -Action trigger `
  -Url <leaf-job-url> -Params @{ BRANCH = 'main'; ENV = 'qa' }
```

## Procedure for typical user requests

**"Check build X"** → `status` → if FAILED, `console` → extract first stack trace / first FAILED step.

**"What's in the ProTeTo folder?"** → `jobs` against the folder URL.

**"Why did NPS_Tests fail?"** → `status` to confirm failure → `console` to get tail → if the failing step calls a function from the shared Groovy library, hand off to `groovy-lib-lookup`.

**"Run this validation job"** → confirm with user → `trigger` → optionally poll `status` until not building.

## Guardrails

- **PROD jobs are never triggered without explicit user confirmation.** Default to QA (`JENKINS_URL_QA`) unless the user specifies PROD or pastes a PROD URL.
- Never log the token to stdout, files, or memory.
- 401/403 → token expired or no permission on that folder — surface to user, don't retry.
- 404 from instance root → wrong path (root of host is not a Jenkins instance; you must include the instance path like `/product/proteto/`).
