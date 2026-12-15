# Orbit QA Workspace

You are working with **Deepanshu**, a QA / validation engineer responsible for validating **Orbit**, the company's internal CI/CD automation platform built on Jenkins. Dev teams provision dedicated Jenkins instances through Orbit and reuse a shared Groovy library.

This file is the map. Each repo has its own `CLAUDE.md` with detail.

## Repo map

All under the `trellix-utilities` org on `github.trellix.com`.

| Path | Purpose | Language | Owner |
|---|---|---|---|
| `repos/orbit-validation/` | **Primary validation suite (Groovy-based)** | Groovy | QA / Deepanshu |
| `repos/pdsValidation/` | **PDS Validation framework (Python)** | Python | QA / Deepanshu |
| `repos/pipeline-common/` | Shared Jenkins pipeline steps — used by every team's Jenkinsfile | Groovy | dev team |
| `repos/orbit-templates/` | Code samples / templates for the Orbit platform | Groovy | dev team |
| `repos/orbit-pypeline/` | Orbit Python pipeline helpers | Python | dev team |
| `repos/orbit-provisioner/` | **RETIRED** (PDSBUIL-3653, 2026-07): used to provision per-product Jenkins controllers via RabbitMQ. Now done in-process by radar-backend `GcpProvisioner`. Build nodes = K8s or NPS/CDA | C# (.NET 8) | dev team |
| `repos/radar-backend/` | Orbit Radar backend service | C# | dev team |
| `repos/radar-client/` | Orbit Radar UI | TypeScript | dev team |

When you need to know *how* to build/test/run a repo, open its own `CLAUDE.md`.

## External systems

- **GitHub Enterprise**: `github.trellix.com` — corp network blocks `gh` CLI download, so all GHE access goes through REST: `https://github.trellix.com/api/v3/...` with `Authorization: Bearer $env:GITHUB_PAT`. See `.claude/skills/pr-context/scripts/pr.ps1` for the canonical wrapper.
- **Atlassian Cloud** (`enterprisetools.atlassian.net`) — Jira AND Confluence both via the single `atlassian` MCP (`https://mcp.atlassian.com/v1/mcp/authv2`, `type: http`). One OAuth flow covers both.
  - Jira project keys: `PDSVAL`, `PDSBUIL`, `ORST`
  - Confluence spaces: `PDSI` (Product Development Services Internal) — primary, owns Orbit release testing docs authored by Deepanshu. `PDS` (Product Development Services) — Orbit release notes.
- **Jenkins**: two main instances reachable with the same service-account token (`svc-pdsval-test` / `$env:JENKINS_TOKEN`):
  - **PROD**: `https://jenkins.orbit.corp.entsec.com/` — never trigger builds here without explicit user OK
  - **QA**:   `https://jenkins-qa.orbit.corp.entsec.com/` — default target for testing the `jenkins-job` skill

## Conventions

- Validation test files live under `repos/orbit-validation/<area>/test_*.py` (update once confirmed).
- Branch naming: `<TODO: e.g. user/jira-key-short-desc>`.
- PR titles include the Jira key in brackets: `[ORBIT-1234] ...`.

## Workflows quick-ref

| User says... | Use |
|---|---|
| "validate the whole release X.Y.Z" / "run release validation" | `/validate-release <version-or-url>` — end-to-end. 2 human gates (jobs / writebacks). See [release-validation.md](.claude/knowledge/release-validation.md). |
| "what's on this release page?" / dev release notes URL | `/confluence-release-page <url>` — read-only parser, used internally by `/validate-release` |
| "which jobs should I run for this PR diff?" | `/map-prs-to-validation` — proposes Jenkins jobs from file paths (rules + LLM) |
| "post my findings to Jira/Confluence" (after a validation run) | `/release-writeback` — dry-run by default; `-Mode apply` to write |
| "validate ORBIT-1234" / Jira link | `/jira-to-validation` |
| "what does this PR change?" / PR link | `/pr-context` |
| "why is this failing?" + paste error | `/find-bug-source` |
| "what does `<groovyFn>` do?" | `/groovy-lib-lookup` (check `.claude/knowledge/groovy-vars.md` first) |
| "check build / show console log" | `/jenkins-job` |
| "monitor / status / report on load_main_job #N" / paste `load_main_job` URL | `/master-run-report` — GChat-ready pass/fail/stuck report with per-category root cause. Add `-IgnoreSigning` to hide AWS SHA2 / Mac signing failures. |
| "run the test/suite" | `/run-validation` |
| "onboard yourself to this repo" | `/learn-repo <name>` |
| "refresh Jenkins / Groovy library map" | `/index-jenkins`, `/index-groovy-vars` |
| "what don't we know?" | `/knowledge-gaps` |
| "review what was saved recently" | `/memory-review` |

## Knowledge index

Structured, on-demand knowledge files in `.claude/knowledge/` — read these before re-exploring:

- `orbit-regression-suite.md` — **Start here for the release regression run**: masterjob-gchat → `trigger_master_builds.py` → Radar Test tab (contract, code, branches/commits, verified runs, known issues, NPS fleet job review, target architecture + roadmap for PDSBUIL-3858).
- `orbit-platform-deep-dive.md` — **Extreme-detail learning / interview guide** that connects every layer: Radar control plane (auth, in-process GcpProvisioner, reverse proxy, orbit-delivery), controller image (Packer+Ansible) → configure.py, `node()` routing, K8s (kubeadm/GKE/EKS, pod specs, capacity math), Terraform/Ansible kubeadm build, NPS/CDA VM sequence and lease leaks, credentials flow, end-to-end regression-run trace, scaling-limits table, risks, 25 Q&A. Newest source; its §14 lists corrections to older docs.
- `release-validation.md` — Operator handbook for `/validate-release`: phases, gates, recovery, how to extend `rules.json`, what state-dir contents mean. Read before running a release for the first time.
- `orbit-architecture.md` — Orbit platform overview: components, full repo catalog (~40), the 4 template concepts, orbit-provisioner internals, build-node fleet, promotion states, credentials model, GCP migration map. Start here when onboarding to a new area.
- `orbit-lifecycle.md` — End-to-end build flow: trigger → NPS provision → Radar build record → stages → milestone advance → CDA deploy. Includes the orbit-pypeline CLI subcommand tree and stage-to-milestone mapping.
- `orbit-node-execution.md` — What happens on a build node: two-agent dance (pypeline container + actual node), connect mechanisms per OS, the `orbit` user, workspace layout, lifecycle/teardown including `KeepFailedNode` semantics.
- `orbit-credentials.md` — Vault (AWS Secrets Manager backend), end-to-end credential flow, full service-account census, BYOC onboarding checklist, per-environment differences. Read this when touching anything auth-related.
- `radar-api.md` — Full Radar REST API surface (36 controllers), grouped by responsibility, with high-traffic endpoint cheat sheet and UI → backend route map.
- `glossary.md` — Orbit terms, abbreviations, proper nouns (PDS, NPS, ProTeTo, CDA, ECM, BOM, AVScan, Radar, RTQA, BYOC, YAD, ...)
- `people.md` — who owns/maintains what, how to reach them
- `jenkins-index.md` — live map of Jenkins instances → folders → leaf jobs (refresh via `/index-jenkins`)
- `multibranch-watchers-orbit-validation.md` — catalog of every PROD + QA Multibranch Pipeline job that auto-builds on pushes to `trellix-utilities/orbit-validation` (3 PROD + 15 QA wildcard-* watchers). **Read before pushing any branch to orbit-validation — a sandbox push otherwise fires real PROD builds.**
- `build-node-labels.md` — catalog of the 43 build-node labels the fleet-smoke probe targets (NPS/TriggerJobs.txt). Per-label VM-vs-Docker classification, OS family, health status, known caveats (mlos3 git/python/7z baselines, rhel81 missing hostname, etc). **Read before picking `buildNodeLabel` for a new job.**
- `groovy-vars.md` — catalog of every step in `pipeline-common/vars/` (refresh via `/index-groovy-vars`)
- `orbit-jenkinsfile-anatomy.md` — structural reference for Orbit Jenkinsfiles: required header, decorator load-order, the 5-stage lifecycle, block menu by function, 3 skeleton examples (smoke/product/signing), anti-patterns, frequency-of-use table. Read this before writing a new Jenkinsfile.
- `build-log-anatomy.md` — annotated walkthrough of a real Jenkins console log (NPS_Tests/debian11 K8s build). 13 phases from trigger to teardown, Radar API call sequence with timestamps, env var reference table, common log patterns. **Read this when debugging a build log or tracing provisioning flow.**
- `failure-modes.md` — known failure signature → root cause → fix (grows from `/find-bug-source`)
- `decisions.md` — architecture/process decisions, with reasoning

Per-repo CLAUDE.md (`repos/<name>/CLAUDE.md`) — built by `/learn-repo`. Loaded automatically when working in that repo.

## Workflow patterns — how to behave

1. **Reference before re-discover** — before grepping the codebase or probing Jenkins, check `.claude/knowledge/`. If the answer is there, cite the file path.
2. **Capture on discovery** — when a tool call reveals something non-obvious that isn't already in `.claude/knowledge/` or memory, save it immediately (no asking permission) and mention the save in the response. The `/memory-review` skill is the periodic cleanup; in-flow saving is the norm.
3. **Glossary-on-first-mention** — if an Orbit term appears in a chat that isn't in `glossary.md`, ask once: "Should I add `<term>` to the glossary? My understanding: …".
4. **Failure-mode reuse** — every time a root cause is confirmed via `/find-bug-source`, append to `failure-modes.md`. On future symptoms, grep that file first.
5. **People-aware suggestions** — when work touches a repo with a known owner (`people.md`), mention them once: "ProTeTo work — Shravan Bommu owns this."

## Operating notes

- **Secrets** live only in `.claude/settings.local.json` (gitignored) or `$env:*` — never commit.
- **MCPs**: at session start, expect `atlassian` and `github` to be live. If not, run `/mcp` and authenticate.
- **Destructive ops** (force-push, prod deploys, `rm -rf`) are blocked by `.claude/hooks/guard-bash.ps1` — surface to user.
- When Deepanshu corrects an approach, save it to memory (auto-memory is on). Don't re-learn the same lesson twice.
