# Orbit release regression suite: status and architecture

> **Read this first** when anything touches the release regression run, `masterjob-gchat`,
> `trigger_master_builds.py`, Radar Test-tab reporting, or epic **PDSBUIL-3858**.
> Last updated: 2026-12-14. Update the "Status log" section when work lands.

## 1. Goal

The validation team runs **every test, every Orbit release**: API regression, Jenkins pipeline-library
jobs, node fleet, end-to-end, and release-specific tests. The run is stamped with the release version and
reported to **Radar**, so the release's results are visible in one place. Environment: **QA**
(`jenkins-qa.orbit.corp.entsec.com`, `radar-qa.orbit.corp.entsec.com:8080`). Test products:
**ProTeTo** (Radar QA id 365) and **signing-tests-dev** (Radar QA id 524).

## 2. End-to-end flow (as built)

```
QA Jenkins: ProTeTo/Master_Job/test   (Jenkinsfile = masterjob-gchat)
  params: env, pdsval_branch, default, products, joblist, release_version
  top-level env.BUILDVERSION = release_version  ──►  pipeline-common node() → radar()
        creates Radar build record (Product ProTeTo, Component Master_Job,
        ComponentVersion = release)  → env.BUILD_RECORD_ID
  checks out pdsValidation @ pdsval_branch, venv, runs:
        python trigger_master_builds.py --env qa --default .. --products .. [--joblist ..]
           --release-version X --radar-build-record-id $BUILD_RECORD_ID --radar-url $BUILD_URL
           --orbit-user/--orbit-password  --radar-user/--radar-password   (all from pdsval_test)
                │
                ▼
  trigger_master_builds.py  (pdsValidation/ProTeTo/test/app/orbit/)
     fan out: ThreadPool per product, max_workers=10 jobs per product
     each job → runner/job_executor.py JobExecutor (trigger, poll 30s, caps below)
     fan-out parents (load_main_job) → runner/child_watcher.py tracks children
     classify failures (runner/classifier.py, abort_extractor.py)
     → report_to_radar(...)   runner/radar_test_report.py   (only if --release-version)
     → GChat card (post_summary); exit 1 if any job failed
                │
                ▼
  Radar QA: POST Test/TestRecord on the master BRID
     TestType "Orbit Release X" · suite per product · case per job
     failed case name = "<job path> [<STATUS>] - <one-line reason ≤300 chars>"
     → visible on ProTeTo › Master_Job › build (version X) › Test tab
```

## 3. Components and where they live

### 3.1 Master Jenkinsfile: `orbit-validation/MasterJob/masterjob-gchat`
- **Local only, uncommitted** in `repos/orbit-validation` (checked out on the unrelated branch
  `exp-test/setup-python-use-container-3.9`). Not pushed. The QA job `ProTeTo/Master_Job/test` uses it
  as a pasted inline pipeline script.
- Declarative, `agent { label 'mlos3_latest' }`, `timeout(2h)`.
- Top-level release validation: `release_version` must match `\d+\.\d+\.\d+(\.\d+)?`, otherwise `error`.
  `env.BUILDVERSION = release ?: "0.0.1"` is set top-level (before agent allocation) **and** in
  `environment{}`, because otherwise environment{} overrides it.
- Params: `env` (qa/prod), `pdsval_branch` (default `exp-test/radar-test-tab-reporting`), `default`
  (bool, false), `products` (default `proteto`), `joblist` (default `GeneralTesting/Artifactory_Test`),
  `release_version`. The GChat `webhook` param is commented out.
- `--radar-build-record-id` is passed only if `BUILD_RECORD_ID` is set AND the Jenkins host env
  (`jenkins-qa` ⇒ qa) == `params.env`.
- Credentials: **`pdsval_test`** (usernamePassword → ORBIT_USER/ORBIT_PASS) for Jenkins AND Radar.
  A Python urllib pre-check logs `Radar login pre-check ... HTTP <code>` (non-fatal).
  Do NOT use `svcpdsvaltestingokta`: Radar QA LDAP `Membership/Authenticate` rejects it (see failure-modes.md).
- Other master wrappers (older): `MasterJob{,Prod}/msteams_master`, see memory `reference_msteams_master_wrappers`.

### 3.2 Runner: `pdsValidation/ProTeTo/test/app/orbit/trigger_master_builds.py`
- Branch **`exp-test/radar-test-tab-reporting`** (pushed). It contains the older
  `exp-test/runner-timeout-and-stallguard` (PR1 runner) work. Production cron still uses `advance-monitoring`.
- Job set: `config/trigger_master_build_config.py` → `job_configs[env][product]` keyed by job path.
  `--default true` + `--joblist` merges joblist into **every** product's defaults (a job missing in a
  product gives HANDLER_ERROR / UnknownJob). `--default false` runs only joblist.
- QA defaults: **proteto 11 jobs**: AllSigningJob/KickOffSignings, GeneralTesting/{ArtifactoryUploadDownload,
  DockerImageUpload, DockerImageUploadARM, SymbolServerTest, Artifactory_Test, AVScanStatusAPI},
  Notarization/Trellix_Notarization_job, NPS_Tests/load_main_job, Orb_Func_Tests/{linux,windows};
  **signing-tests-dev 1 job**: AllSigningQA/KickOffSignings. Job details: `test-suite-jobs.md`.
- Radar args: `--release-version`, `--radar-build-record-id` (int; 0 ⇒ per-job fallback),
  `--radar-platform` (linux), `--radar-architecture` (x86|x64, default x64), `--radar-url` (default $BUILD_URL),
  `--radar-token` (**local commit only**, see status log).
- Timeouts (`runner/job_executor.py`): 25 min provisioning cap (STUCK_PROVISIONING), 60 min overall cap
  (ABORTED_OVERALL_TIMEOUT), runner outer wait 90 min (`OUTER_WAIT_TIMEOUT_SECONDS=5400`).
  Provisioning is "done" when the console shows `INFO [node()] Running on node: <non-pypeline>` or `Scheduling project:`.
  **Since 4dc517f:** time spent on `Waiting for next available executor on '<label>'` is excluded from
  the 25 min clock (still counted in the 60 min cap; the message names the label).
- Statuses: SUCCESS, FAILURE, UNSTABLE, ABORTED, STUCK_PROVISIONING, ABORTED_OVERALL_TIMEOUT,
  ABORTED_RUNNER_BUDGET, HANDLER_ERROR, ERROR. Radar maps SUCCESS→Passed, everything else→Failed.

### 3.3 Radar reporting code (pdsValidation)
- `ProTeTo/test/app/orbit/runner/radar_test_report.py`: `build_consolidated_payload`, `build_per_job_payload`,
  `report_to_radar()` (never raises; skips with a warning if RadarApi has no valid token).
  Case reason preference: `smart_error_line` → runner-abort explanation (first line of error_message) →
  last error_message line.
- `ProTeTo/lib/radar/api/endpoints/test_endpoint.py` (`TestEndpoint.post_test_record`),
  `config.py: post_test_record_url = 'Test/TestRecord'`, `services.py: RadarApi.post_test_record()`.
- RadarApi quirk: failed login stores int `1` as the token, so every later call dies on `'Bearer ' + 1`.
  `report_to_radar` guards this.
- Uncommitted user InterOp code (`interop_endpoint.py`, InterOp URLs/methods) sits in the working tree.
  It is **not** part of the pushed branch (the user asked to keep it out).

### 3.4 Radar Test API contract (verified on QA)
- `POST /v1/api/Test/TestRecord` (one call):
  `{BuildRecordID, TestType ≤100, Platform (lowercased, OS-taxonomy validated; "linux" OK), Architecture x86|x64,
  URL ≤1000, Result Passed|Failed|Pending, Suites:[{TestSuiteName ≤500, TotalNumberOfTests,
  TestCases:[{TestCaseName ≤1000, TestCaseResult}]}]}` → `{TestRecordId}`.
- `GET Test/TestResults?buildRecordId=`. Radar returns results UPPERCASE. radar-client counts a case by
  prefix `pass`/`fail`/`skip` (case-insensitive), anything else = Pending.
- **No error/log field** on cases. Reasons go in the case name. `POST Build/BuildLog` stores unlimited
  text but **radar-client never displays it**. The Radar "Logs" tab = `Build/ConsoleLog` (Jenkins console proxy).
- Test records **cannot be deleted**: use fake releases (0.0.9x) on throw-away builds for experiments.
- Auth: `POST Membership/Authenticate` (LDAP) → Token. A user JWT also works as Bearer.
  `AuthenticateService` = Radar-local service accounts.
- radar-uploader (`test -xml=junit`) hits the same controller. It's only a CLI convenience, not needed.
- InterOp controller exists too (`reference_radar_interop_reporting`). The **Test tab was chosen** instead (2026-12-02).

### 3.5 Tools
- `scratch/radar_test_tab_probe.py`: builds the runner's exact payload from sample jobs (incl. failure
  reasons), `--dry-run`, `--via-radarapi`, `--mode consolidated|per-job`, `--env qa|prod` (+`--yes-prod`).
  Creds: `RADAR_TOKEN`, or `RADAR_USER` + `RADAR_PASS` (locally map `RADAR_PASS=$RADAR_PASSWORD`, the Radar MCP env vars).
  QA base: `https://radar-qa.orbit.corp.entsec.com:8080/v1/api/` (env `RADAR_URL_QA` lacks port/path).
- `scratch/stalltest/check_executor_wait.py`: detector + simulated poll-loop tests for the executor-wait fix.
- Radar MCP (`.claude/mcp/radar-mcp/`) may fail to connect. Fall back to REST with the same creds.

## 4. Verified runs (QA)

| When | Run | Result |
|---|---|---|
| 2026-12-02 | probe on BRID 2113418 | records 19575/19576 (fake releases 0.0.99/0.0.98) |
| 2026-12-03 | Master_Job/test #2, release 0.0.96 | BRID 2113481 → record **19577** (end-to-end OK) |
| 2026-12-03 | #3 | failed: `pdsval_branch` was the old branch → `unrecognized arguments --release-version` |
| 2026-12-04 | #4, release 0.4.0, default=true, 13 jobs | BRID 2113523 → record **19578**. Only 1/13 passed: 6 jobs STUCK_PROVISIONING (queued on `mlos3_latest`, ~3 pods cap; runner aborted them), AVScan 60 min timeout (downstream build "Not started"), joblist leftover HANDLER_ERROR on signing-tests-dev |
| 2026-12-10 | probe on BRID 2113418, release 0.0.90 | record **19583**: failure reasons in case names verified |

Next run to do: `#5` with the executor-wait fix + reasons: `default=true`, **empty joblist**,
`products=proteto signing-tests-dev`, new `release_version`.

## 4a. Run checklist (before triggering `Master_Job/test`)

1. **Branch**: `pdsval_branch` = a branch that has the Radar code (`exp-test/radar-test-tab-reporting`).
   An old branch fails at once with `unrecognized arguments: --release-version` (run #3).
2. **Version**: `release_version` must be new (test records can't be deleted) and match `x.y.z[.w]`.
   For experiments use `0.0.x` / `0.4.x`. Never reuse a real release number for a test run.
3. **Job set**: `default=true` → leave **`joblist` empty**; otherwise joblist entries go into every product
   and fail as HANDLER_ERROR where they don't exist (run #4).
4. **Credentials**: the Jenkinsfile binds `pdsval_test` only. If the log shows
   `Radar login pre-check ... HTTP 401/400`, fix the credential before waiting 90 min for a run that can't report.
5. **Capacity**: if many jobs share one label (`mlos3_latest`), expect queueing; check the QA queue first.
6. **Environment**: `params.env` must match the Jenkins host (`jenkins-qa` ⇒ `qa`), or the master BRID is
   not passed and reporting falls back to per-job records.

## 4b. Troubleshooting (symptom → cause → fix)

| Symptom in console | Cause | Fix |
|---|---|---|
| `unrecognized arguments: --release-version ...` | `pdsval_branch` lacks the Radar code | point it at `exp-test/radar-test-tab-reporting` |
| `Error occurred in authentication` then `'Bearer ' + 1` / `can only concatenate str (not "int")` | Radar login failed (e.g. `svcpdsvaltestingokta`); RadarApi stores int 1 as token | use `pdsval_test`; reporting now skips with a clear warning |
| many jobs `STUCK_PROVISIONING` at ~1510s, child consoles end `Waiting for next available executor on 'X'` | label at capacity; runner aborted queued jobs | fixed in `4dc517f` (queue time excluded); still check capacity |
| `ABORTED_OVERALL_TIMEOUT ... still waiting for an executor on 'X'` | label had no free executor for 60 min | reduce parallelism / raise pod cap / run later |
| `HANDLER_ERROR` + `UnknownJob: '<product>/<path>'` | job path doesn't exist in that product (joblist merge) | empty joblist or fix the path |
| AVScan `Still waiting on the build with GUID ... "Not started"` + Radar 404 | downstream build never started (capacity or trigger problem) | check the downstream job's queue; not a runner bug |
| `[RadarTest] POST Test/TestRecord failed ... 400` | payload rejected: Platform not in taxonomy (`windows` invalid on QA), arch not x86/x64, field too long | use `linux`/`osx`, `x64`; limits in §3.4 |
| No `[RadarTest]` lines at all | `--release-version` empty (reporting is skipped by design) | set `release_version` |
| `Could not open requirements file` in setup | old, harmless setup_env.py message | ignore |

## 5. Status log (commits)

pdsValidation `exp-test/radar-test-tab-reporting` (pushed tip `6a2d46a`):
- `68a405f`: report release results to the Radar Test tab (TestEndpoint, radar_test_report, runner args)
- `4dc517f`: don't count executor-queue time as a provisioning stall
- `6a2d46a`: one-line error reason in failed Radar test cases
- local only, NOT pushed: `--radar-token` support (bearer-token fallback; commit sits on top of 6a2d46a,
  hash changes when rebased). Unused now that pdsval_test works. Ask before pushing.

orbit-validation: `MasterJob/masterjob-gchat` changes are local/uncommitted. **Never push branches to
trellix-utilities/orbit-validation** (3 PROD + 15 QA multibranch watchers auto-fire). Go through the
user's fork + PR. Branch names there must start with `exp-test`.

## 6. Known issues / open gaps

1. **QA capacity**: `mlos3_latest` K8s pods ~3 concurrent on ProTeTo QA. Waiting jobs now wait instead
   of being killed, but may still hit the 60 min / 90 min caps. Ask the Orbit team for the pod cap.
2. **child_watcher.py** still has its own 25 min stall cap without the executor-wait exclusion, so
   load_main_job children queued for capacity get aborted.
3. `max_workers=10` per product, with no per-label throttling.
4. `--default true` + joblist adds the joblist to every product (HANDLER_ERROR when the job doesn't exist there).
5. Fan-out parents report as ONE case (load_main_job ≈ 70 labels × ~8 stages hidden).
6. API regression tests (`pdsValidation/ProTeTo/test/app/radar/api/*`, `cda/cda_eportal_api_regression`,
   `cda/regression_tests/*`) and UI tests (`radar/portal/*`) are **not** in the master run.
7. Radar QA ProTeTo has ~280 jobs / 18 components (GeneralTesting 81, NPS_Tests 84, ReleaseSpecficTest 37,
   AllSigningJob 30, SigningRegression 11, Orbit_Soak_Tests 9, QwietAI 7, …); the run covers 12.
8. **Per-check reporting** (manager ask, 2026-12-14): Radar should show *which checks* each job ran, not one
   case per job. Facts for the design: `orbit-jenkins-master-legacy/plugins.yml` does **not** list the
   `junit` plugin, so don't rely on Jenkins `/testReport`. Use an archived JSON artifact (core
   `archiveArtifacts`) instead. Radar MCP returned 401 on 2026-12-14, so the job inventory was pulled via
   REST (`scratch/regsuite/radar_dump.py` → `jobs.json`). signing-tests-dev (524) has 29 jobs, all in
   AllSigningQA, 27 duplicating ProTeTo AllSigningJob but on branch `signing-changes`.
9. **New-product constraints** (for the planned dedicated regression product, 2026-12-14):
   - Radar `Taxonomy.NamesRegEx` `^[a-zA-Z0-9 _-]*$` applies to product and component names. Component
     short names can't contain spaces. Job names follow `JobNameRegEx` `^[a-zA-Z0-9._-]*$`.
   - Product short name, lowercased, becomes the Jenkins URL `/product/<slug>`. Renaming restarts the controller.
   - `Product/Create` defaults: `MaxVmsize=small`, `CanKeepNodeOnFailure=false`, cost center taken from the creator.
     No server exists until `Provisioning/Provision` runs (template `OrbitJenkins`).
   - BYOC vault creds must be added per product (orbit-credentials.md checklist).
   - Radar `SigningConfig` has no product id (global). Whether the signing *service* allowlists products is
     still unconfirmed.
10. **OrbitRegression product CREATED on Radar QA (2026-12-14)**: product id **554**
    ("Orbit Platform Regression Suite"), created through REST by `scratch/regsuite/create_product.py`
    (idempotent; ids saved in `orbitregression_qa_ids.json`). Component config ids:
    Suites 738, NodeProvisioning 739, SourceAcquisition 740, BuildLifecycle 741, RadarIntegration 742,
    Dependencies 743, Artifactory 744, Signing 745, Notarization 746, DockerImages 747, SymbolServer 748,
    AvScan 749, CodeScans 750, Toolchains 751, Credentials 752, EndToEnd 753, ReleaseSpecific 754.
    **No server provisioned yet.** Template name is `orbit-jenkins` (not "OrbitJenkins"). ProTeTo QA runs
    `orbit-jenkins 4.24.1.2`, `medium`. The new product has MaxVMSize `small`.
    Gotchas:
    - **Radar Test `Platform` enum** (Enumerates domain 10; no endpoint lists it): on QA `linux` and
      `osx` are valid. `windows`/`win`/`win64`/`w2k16`/`mac`/`macos` and others are rejected. Probe it
      without creating a record by sending `Result:"Bogus"`: platform is validated first, so an
      "invalid result" error means the platform is valid. Case `TestCaseResult` is NOT validated,
      so `Skipped` works and radar-client counts it as skipped.
    - `Component/CreateConfig` throws a null-reference error if `whitelistingExclusions` is omitted. Send `[]`.
    - Use `Product/GetAllProducts` (not QueryProducts). Its fields are `ProductID` and `ProductShortName`.
    - Component list fields are `ComponentName` and `ComponentConfigId`.
11. **orbit-regression repo written locally (2026-12-14)**: `repos/orbit-regression/` (git init, branch
    `initial-structure`, nothing committed or pushed; the GHE repo doesn't exist yet). It contains
    17 components, 87 jobs (+14 `_RunAll`), 331 checks (smoke 18 jobs, full 83 jobs), ported from ProTeTo
    and signing-tests-dev by 6 agents.
    - Key files: `lib/OrbitRegression.groovy` (`reg.check/require/skipped/passedWithNote/record/finish`,
      per-check `timeoutMinutes`, results JSON, per-build Radar Test record), `lib/SuiteRunner.groovy`,
      `tools/catalog.py` (validate/render), `tools/suite.py`, `tools/sync_radar.py`.
    - Gotchas found while writing it:
      - pipeline-common `request.*` does **not** prefix `RADAR_API`. Use `"${env.RADAR_API}/<path>"`.
        Only `global.radarUrl.*` entries are prefixed (`global.groovy:126`).
      - `getClass()` is sandbox-blocked.
      - `utils.splitJenkinsJobName` is private.
      - The local pipeline-common checkout was 62 commits behind `origin/development`.
      - The GHE PAT (`$GITHUB_PAT`) returns 401. Git over HTTPS still works through the credential helper.
    - Not ported: Radar `Api_Regression`. The pdsValidation radar/api "suite" is 2020 scripts against a
      dead host, with creds in a `.pyc`.

### NPS fleet job (`orbit-validation/NPS/TriggerJobs.txt` = load_main_job, `NPS/npsbuild.txt` = per-label child)
- Parent fans out ~70 labels in parallel (`build job: <label>, propagate:false`), `error()` if any failed.
- Child (master version, 2026-07-13): up to 10 stages (Build KPI, QwietAI, Add Git, Visual Studio,
  Add Artifactory, AWS SHA2 / Mac / Android / Linux-kernel signing, Add Orbit), OS-filtered, each with
  `retry(3)` + `catchError`, plus a Summary stage with a per-stage table (`stageResults` map).
- Problems: no-op stages report SUCCESS (QwietAI/Visual Studio when EnableQwietAI=false, which is the default;
  Add Orbit unless ORBIT_BUILD_ENV=staging); retries hide flakiness; `BUILDVERSION` hardcoded `0.0.1`;
  dead code (`Add Ecm`, Java checks); `def isUnix(nodeLabels)` shadows the Jenkins `isUnix()` step.
- Proposed: SKIPPED status + attempt counts, a `releaseVersion` param, and a one-line
  `ORBIT_STAGE_RESULTS_JSON: {...}` in Summary. The runner then parses it into a "Fleet" record
  (suite per OS family, case per `label :: stage`).

## 7. Target architecture (agreed direction, 2026-12-10)

Layers run by the single orchestrator (`trigger_master_builds.py`), triggered by masterjob-gchat with `release_version` + tier:

| Layer | Content | State |
|---|---|---|
| L0 Pre-flight gate | Jenkins/Radar/CDA up, per-label capacity probe, creds. Abort "environment not ready" | to build |
| L1 API regression | Radar API, CDA ePortal API, pypeline; pytest/unittest → JUnit → Test cases; wrap as Jenkins job `ProTeTo/ApiRegression/*` (PDSBUIL-3895, Anurag) | to build |
| L2 Pipeline-library steps | signing, notarization, artifactory, docker, symbols, avscan, addOrbit, trustedCerts… | partly in run |
| L3 Node fleet | NPS_Tests/load_main_job, label × stage matrix | in run (1 case) |
| L4 End-to-end / soak | Orb_Func_Tests, Orbit_Soak_Tests | partly in run |
| L5 Release-specific | per-ticket jobs from `/validate-release` + `/map-prs-to-validation` | manual |

Design decisions:
- **Catalog as data** (PDSBUIL-3919/3921): manifest per job with product, component, layer, tier
  (`smoke`/`hf`/`full`), labels, expected duration, owner, params. Drift check vs Radar
  `GET BuildSystemJob/GetBuildSystemJobsByProductId`.
- **Scheduling**: per-label concurrency limits from the manifest, longest jobs first, one auto-retry only
  for environment failures (STUCK_*, executor starvation), never for real failures.
- **Radar**: one Test record per layer on the master BRID ("Orbit Release X – API / – Pipeline / – Fleet"),
  fan-out jobs expanded into child cases, suites by capability (12-component taxonomy: NodeProvisioning,
  SourceAcquisition, BuildLifecycle, Artifactory, Signing, Notarization, Symbols, DockerImages, AvScan,
  RadarApi, Delivery, Credentials).
- **Products**: keep signing-tests-dev as a second tenant (different Jenkins master/creds/Radar product),
  reported as its own suite; merge only duplicated signing jobs into ProTeTo (PDSBUIL-3922).
- **Release flow**: release notes → `/validate-release` (tickets → PRs → L5 jobs) → full tier on QA →
  triage → rerun failed only (`--rerun-from <BRID>`, to build) → `/release-writeback` → sign-off.
  Hotfix = `hf` tier. Nightly smoke under TestType "Orbit Nightly". Later: read-only PROD smoke after deploy
  (needs explicit OK each time).

Roadmap: **Phase 1 done** (release-stamped run, Test tab, reasons, executor-queue fix) →
**Phase 2 reliability** (pre-flight, per-label limits, env-only retry, joblist guard, child_watcher fix) →
Phase 3 coverage (manifest + tiers, ApiRegression job, fan-out expansion, per-layer records, NPS JSON summary) →
Phase 4 release automation (L5, rerun-failed, writeback, cross-release trend view) → Phase 5 PROD smoke.

## 8. Related
- **`orbit-platform-deep-dive.md`**: learning and interview guide covering the Radar control plane, controller provisioning, K8s capacity (why mlos3 queues), NPS/CDA VM flow, Terraform/Ansible/Packer, credentials, an end-to-end trace of this regression run, a table of scaling limits, and Q&A.
- Epic **PDSBUIL-3858** + sub-tasks 3919–3926 (memory `project_orbit_regression_suite_epic`; note it predates the InterOp→Test switch).
- `test-suite-jobs.md` (job catalog), `release-validation.md` (`/validate-release` handbook),
  `failure-modes.md` (svcpdsvaltestingokta auth, executor starvation), `build-node-labels.md`,
  `multibranch-watchers-orbit-validation.md`.
- Memory: `reference_radar_test_tab_reporting`, `reference_trigger_master_builds`, `reference_msteams_master_wrappers`.
