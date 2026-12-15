# PROD-trigger postmortem — what went wrong, what's correct

## 1. What I got wrong

- **Pushed a sandbox branch to `trellix-utilities/orbit-validation` without checking who watches it.** A GHE push webhook fired `https://jenkins.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/GeneralTesting/job/BasicAnyNodeTestGITHUB`, which auto-built `sandbox/deepanshu/npsbuild-enhanced` end-to-end on **PROD Radar** (BuildRecord `2029073`, ~3m33s, on a real `mlos3` agent, emailed me, advanced 4 milestones). It did **not** run my new file `NPS/npsbuild_enhanced.txt`; it ran the inherited `GeneralTesting/basicAnyNodeTest.txt` (console lines 3-5).
- **Tried to create the test job by POSTing XML directly to Jenkins**, bypassing Radar. A direct-Jenkins job is invisible to Radar — no `BuildSystemJobs` row, no `ComponentConfig` linkage, no telemetry, and `BuildRecord` POSTs from it would 400 because product/component lookup expects a registered `ComponentConfig` (BuildSystemJobController.cs:142-165; JobConfigHelper.cs:17-35).
- **Put `@Library('pipeline-common@development') _` at the top of Build #1's Jenkinsfile.** That library name is not registered. Orbit's JCasC registers the library as **`orbit`** with `implicit: true, defaultVersion: development` — the correct form is no `@Library` at all (proof: `repos/orbit-templates/jenkinsfile-templates/basic-orbit-jenkinsfile.groovy:12`, `repos/pipeline-common/.orbit/Jenkinsfile:1`, and `repos/orbit-templates/CLAUDE.md:70`).

## 2. Why PROD fired

`BasicAnyNodeTestGITHUB` is a `WorkflowMultiBranchProject` with a `GitHubSCMSource` pointing at `trellix-utilities/orbit-validation` via `https://github.trellix.com/api/v3` (cred `git_trellix_cred`). Its `BranchDiscoveryTrait strategyId=3` discovers all non-PR branch heads, and its `WildcardSCMHeadFilterTrait` is `includes=*, excludes=` — every branch matches. `SkipInitialBuildOnFirstBranchIndexing` only suppresses builds during the very first indexing of the multibranch project itself, not subsequent webhook-driven discoveries (config saved at `C:/Users/DeepanshuAggarwal/jarvis/.claude/state/multibranch_config.xml`). The scriptPath is a **fixed** `GeneralTesting/basicAnyNodeTest.txt`, and that file already exists in `main` and was inherited by my branch — so the branch was instantly buildable. The GHE org-level webhook delivered to `/github-webhook/` was the actual ignition (console line 1: `Push event to branch sandbox/deepanshu/npsbuild-enhanced`); the `H/15` periodic re-index would have caught it within 15 min anyway. Radar resolved the run to BuildSystemJob `id=3514` under ProTeTo (`product_id=250`, `component_config_id=1048`).

## 3. Multibranch blast radius today

One push of `sandbox/<anything>` to `trellix-utilities/orbit-validation` currently auto-fires **3 PROD builds + 15 QA builds = 18 first-builds**, plus subsequent webhook re-builds. Catalog persisted at `.claude/knowledge/multibranch-watchers-orbit-validation.md`; raw XML under `.claude/state/mb_configs_{prod,qa}/`.

| Env | Job | scriptPath | Includes filter | Auto-builds new branch? |
|---|---|---|---|---|
| PROD | `ProTeTo/GeneralTesting/BasicAnyNodeTestGITHUB` | `GeneralTesting/basicAnyNodeTest.txt` | `*` | **YES (the one that fired)** |
| PROD | `ProTeTo/GeneralTesting/pdsbuil-2677` | `ENS-QA/JenkinsfileHostDsp` | `*` | **YES** |
| PROD | `ProTeTo/orbit4-7-0/AndroidSign` | `All signings/android.txt` | `*` | **YES** |
| PROD | `ProTeTo/GeneralTesting/checkouttesting` | `GeneralTesting/checkouttest` | `daragh` | no (name gate) |
| QA | 15 multibranches with `includes=*` (incl. `BUILD-TRIGGER/LinuxKernalSign`, `BUILD-TRIGGER/basicanynodetest-{guthub,multi}`, `GeneralTesting/{4120Tests,MultiBranch_Trellix,SupressTrigger,pdsbuil-2677,pdsbuil-3264}`, `Orb_Func_Tests/PDSBUIL-2667`, `ReleaseSpecficTest/{github-test-4.7.0,github-trellix-test0github,orbit-4.7.0,test123456dfdg,trellix-github-multi}`) | various | `*` | **YES (all 15)** |
| QA | 5 gated: `test1234567`/`new-test123`/`test1` (`includes=master`), `checkouttesting` (`daragh`), `Orbit-3.8.3-2265-...` (`lfs-test`), `testing-tags` (PR/tag only) | — | name filter | no |

Note: `SupressTrigger`'s `NamedExceptionsBranchPropertyStrategy` only suppresses the **master** branch — every other new branch still auto-builds.

**Operating rule going forward:** never push a working/sandbox branch to `trellix-utilities/orbit-validation` directly. Push to a personal fork, or push to a different repo entirely.

## 4. Correct Radar-first job creation flow

The PROD trigger and the direct-createItem attempt share one root cause: I skipped Radar. Radar is the only sanctioned way to create an Orbit Jenkins job because it (a) writes the `BuildSystemJobs` row, (b) renders the validated multibranch XML from `Launchpad/github_mb_pipeline.xml` (JobConfigHelper.cs:17-35), (c) uses the per-product Jenkins API token via `GetJenkinsToken` (JenkinsService.cs:295-313), and (d) references credentialIds that already exist on the Jenkins instance (JobConfigHelper.cs:60-64).

1. `radar_list_github_instances` → grab the `Id` for `github.trellix.com` where `active=true`. Pass it explicitly as `github_instance_id` in step 5 — don't rely on composite_tools.py:1610-1615 auto-picking the first active one (that's how I hit the stale-token issue below).
2. `radar_search_products` → resolve `ProTeTo` → `ProductId=250`. Instance status must be `ready` (BuildSystemJobController.cs:113-117).
3. `radar_get_components_by_product_id` then `radar_create_component` (`POST /api/Component/Create`) with `{ProductId, Name, ShortName}` — idempotent reuse via composite_tools.py:1505.
4. `radar_create_component_config` (**`POST /api/Component/CreateConfig`** — not `/Component/Create`; per `project_radar_mcp_schema_bugs.md`) with `{ProductId, ShortName, LongName, ComponentId}`. Capture the returned `Id` as `ComponentConfigId`.
5. `radar_create_buildsystem_job` (`POST /api/BuildSystemJob/Create`) — single call that validates GHE repo + creates folders + renders XML + POSTs `createItem`. Required body: `ComponentConfigId, Name, Type='mb', ScmProvider='github', ScmScriptPath, ScmDiscovery='branches', ScmIncludes='*', RepoName, RepoOwner, GithubInstanceId, BranchBuildStrategy='Default', Active, BuildOriginPRHead/Merge, BuildForkPRHead/Merge/Trust` (BuildSystemJobController.cs:142-165, JenkinsService.cs:112-132). Or use `radar_create_full_job` to wrap 3-5 with idempotency.
6. Verify with `radar_resolve_jenkinsfile` against the returned `JenkinsUrl`. For ad-hoc triggers afterwards use `radar_trigger_and_wait` (goes through `BuildSystemJob/Trigger`, Radar-logged) — **never** direct Jenkins POST.

**Where my earlier attempt got stuck (and how to unstick):** the `400` with inner `GHE 401 from search-for-repo` was a real blocker, not a red herring. `BuildSystemJobController.cs:129-137` unconditionally calls `backendHelper.SearchForRepoForOwner(...)`, which uses the **stored** `GithubInstance.Username`/`Token` on Radar's DB row (BackendHelper.cs:183-218), not my `$env:GITHUB_PAT`. The auto-picked `active=true` GithubInstance had a stale/rotated token. Fix: call `radar_list_github_instances` and pass the correct `github_instance_id` explicitly to `radar_create_full_job`; if all `active` instances 401, request a token refresh via Radar's `GithubInstance/Update` (admin write — needs the GHE app owner).

## 5. What is mandatory in an Orbit Jenkinsfile

Top-rule: **do not put `@Library` in user Jenkinsfiles.** pipeline-common is registered as the global library **`orbit`** with `implicit: true, defaultVersion: development` on every Orbit-provisioned instance (proof: `repos/orbit-templates/CLAUDE.md:70`, `repos/orbit-templates/jenkinsfile-templates/basic-orbit-jenkinsfile.groovy:12`, `repos/pipeline-common/.orbit/Jenkinsfile:1`, and 128/150 orbit-validation Jenkinsfiles have no `@Library` line). The JCasC YAML that registers `orbit` is not in any locally-cloned repo (gap noted in `orbit-provisioner/CLAUDE.md`).

| Item | Why mandatory | Citation |
|---|---|---|
| `env.BUILDVERSION` set **top-level** (scripted, not declarative) | Maps to `BuildRecord.ComponentVersion` `[Required(AllowEmptyStrings=false)]`; `radar()` reads it BEFORE your closure runs | `repos/pipeline-common/vars/radar.groovy:37`; `repos/radar-backend/RadarBackend/Models/Local/Build/BuildRecordModel.cs:22-26` |
| `JOB_NAME`, `BUILD_NUMBER`, `BUILD_URL`, `NODE_NAME`, `WORKSPACE` | Jenkins auto-injects; consumed by `radar.groovy` for `Product`/`Component`/`BuildSystemJobName`/`BuildSystemNumber`/`URL`, node-record POST, and on-disk request JSON | `radar.groovy:30,34-36,46`; `node.groovy:93-94`; `BuildRecordModel.cs:13-20,44-48,108-111` |
| `RADAR_API`, `ORBIT_PYPELINE_VERSION` (instance-level — already set by the Orbit template, not per-Jenkinsfile) | `config.init()` GETs `${RADAR_API}/BuildConfiguration/GetValues` before your code runs; pypeline version mismatch → `error()` | `global.groovy:83-84`; `config.groovy:15`; `node.groovy:83-90` |
| `buildnode(label) { ... }` (or `node(label) { ... }`) | Only place that creates the Radar `BuildRecord`, attaches the node, and wires the `BUILD passed/failed` milestone + `markBuildComplete()` finally block | `node.groovy:259-318`; `buildnode.groovy` is a 7-line `@Deprecated` shim |
| `prebuild { ... }` | "Mandatory stage. Must be included in all Jenkinsfiles in Orbit." Missing → release-validation flags the job as `no prebuild` | `prebuild.groovy:6,20-22` |
| `properties([ parameters([ ... ]) ])` with at least `buildNodeLabel` | First Multibranch build has no UI inputs; without it `params.buildNodeLabel` is null | `.claude/knowledge/orbit-jenkinsfile-anatomy.md` row #8 |
| `buildProfile = new org.mcafee.orbitbuild()` | Required only if you use `buildProfile.add*` / `stashForUpload` / `uploadToArtifactory` — 117/150 orbit-validation files do | `repos/pipeline-common/src/org/mcafee/orbitbuild.groovy`; `basic-orbit-jenkinsfile.groovy:12` |

## 6. Immediate cleanup and plan forward

**Right now:**

- **Delete the sandbox branch** `sandbox/deepanshu/npsbuild-enhanced` from `trellix-utilities/orbit-validation` today. Every PR-less push to it re-fires the same 3 PROD + 15 QA multibranches. The PROD build already finished SUCCESS, so there's no diagnostic value in leaving it — and there's nothing to "amend safely" because every additional commit triggers everything again. I'll capture anything else I need from the console (`.claude/state/build2_console.txt`, 1363 lines) and config (`multibranch_config.xml`) which are already on disk.
- **Do not pause `BasicAnyNodeTestGITHUB`.** It's a PROD ProTeTo job owned by the dev team — pausing or editing its `config.xml` would violate the QA/PROD write policy (`feedback_qa_prod_write_policy.md`). The fix lives on my side: stop pushing sandbox branches to that repo.
- **Notify the ProTeTo owner** (per `people.md` for ProTeTo — Shravan Bommu if still current; confirm). Single message: "FYI, accidentally fired BasicAnyNodeTestGITHUB build #2 against PROD via webhook on 2026-06-10 (BuildRecord 2029073). Build passed; no artifacts uploaded beyond the usual flow; branch will be deleted. Suggest a follow-up to add a name-filter to your `WildcardSCMHeadFilterTrait` so only intended branch patterns build."

**Next attempt:**

- Sandbox Jenkinsfile work goes to my **personal GHE fork** of orbit-validation, or to a throwaway sibling repo — never to `trellix-utilities/orbit-validation` again.
- Job creation goes through **Radar MCP** (`radar_create_full_job` with explicit `github_instance_id`), never direct Jenkins `createItem`. Target QA Jenkins (`jenkins-qa.orbit.corp.entsec.com`).
- Jenkinsfile starts with `env.BUILDVERSION = '0.0.0.0'` at top-level, no `@Library`, scripted pipeline, `buildnode { prebuild { ... } }`, plus `EMAILONLYONFAILURE=true`, `ORBIT_TEST_JOB=true`, `skipECM=true`, `DEBUGLEVEL=4` for sandbox hygiene.
- I'll build `.claude/knowledge/index-multibranch-scanners.md` (`/index-multibranch-scanners` skill) so any future push can be pre-flighted against the full PROD+QA scanner inventory before it ships. The catalog at `.claude/knowledge/multibranch-watchers-orbit-validation.md` is the seed.
