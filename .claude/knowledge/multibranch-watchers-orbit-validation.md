# Multibranch jobs watching `trellix-utilities/orbit-validation`

**Generated**: 2026-06-11. **Source**: Audited via Jenkins config.xml across both Jenkins instances. Re-run with `.claude/state/crawl_multibranch.ps1` + `.claude/state/extract_mb_v2.ps1` to refresh.

## Why this matters

A push of a new branch to `trellix-utilities/orbit-validation` will, within ~15 minutes, be auto-discovered by every multibranch job in this catalog whose branch-discovery filter accepts that branch name — and (unless filtered) auto-build #1 of that branch will fire. This includes PROD Jenkins. **This is how the BasicAnyNodeTestGITHUB build #2 on PROD got triggered by the `sandbox/deepanshu/npsbuild-enhanced` push.**

Why `SkipInitialBuildOnFirstBranchIndexing` does NOT save you: that build strategy only suppresses builds during the very first indexing of the multibranch project itself (when the job is created). It does NOT suppress builds for newly discovered branches during subsequent re-indexings. Source: <https://github.com/jenkinsci/basic-branch-build-strategies-plugin>.

## Discovery + auto-trigger anatomy

Every job in the catalog uses the same trigger pattern:
- `<PeriodicFolderTrigger spec="H/15 * * * *">` — re-scans the remote every ~15 min
- GitHub webhook from GHE (if configured at the org/repo) — instant
- Discovery filter via `WildcardSCMHeadFilterTrait` (includes/excludes glob on branch name)
- Discovery mode: GitHubSCMSource uses `strategyId` (1 = exclude PR branches, 2 = only PRs, 3 = all). GitSCMSource discovers all branches matching the wildcard.
- Auto-build: by default, every newly discovered head builds once. Can only be suppressed by:
  - `NamedBranchBuildStrategy` / `BranchRegexBuildStrategyImpl` build strategies (NONE present)
  - `NoTriggerBranchProperty` via `NamedExceptionsBranchPropertyStrategy` (named branch only — `SupressTrigger` job uses this for `master` ONLY, not for new branches)
  - Disabling the job (`<disabled>True</disabled>`) — none disabled
  - Restrictive `WildcardSCMHeadFilterTrait` includes that exclude new branch names

## PROD watchers (4)

| Job URL | scriptPath | Branch discovery | Auto-build on new branch |
|---|---|---|---|
| `https://jenkins.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/GeneralTesting/job/BasicAnyNodeTestGITHUB/` | `GeneralTesting/basicAnyNodeTest.txt` | GitHubSCMSource, strategyId=3 (all branches incl PR-source), includes=`*`, periodic H/15 | **YES** — fired on `sandbox/deepanshu/npsbuild-enhanced` |
| `https://jenkins.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/GeneralTesting/job/checkouttesting/` | `GeneralTesting/checkouttest` | GitHubSCMSource, strategyId=3, includes=`daragh` | **NO** — branch name must contain `daragh` |
| `https://jenkins.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/GeneralTesting/job/pdsbuil-2677/` | `ENS-QA/JenkinsfileHostDsp` | GitHubSCMSource, strategyId=3, includes=`*`, periodic H/15 | **YES** |
| `https://jenkins.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/orbit4-7-0/job/AndroidSign/` | `All signings/android.txt` | GitHubSCMSource, strategyId=3 + Origin-PR-discovery, includes=`*`, periodic H/15 | **YES** |

**PROD auto-firing on new branch push: 3 of 4 watchers.**

## QA watchers (20)

| Job URL | scriptPath | Includes | Discovery | Auto-build on new branch |
|---|---|---|---|---|
| `.../BUILD-TRIGGER/job/LinuxKernalSign/` | `All signings/linuxKernalSign.txt` | `*` | GitHub strategyId=3 | YES |
| `.../BUILD-TRIGGER/job/basicanynodetest-guthub/` | `GeneralTesting/basicAnyNodeTest.txt` | `*` | GitHub strategyId=3 | YES |
| `.../BUILD-TRIGGER/job/basicanynodetest-multi/` | `GeneralTesting/basicAnyNodeTest.txt` | `*` | GitSCMSource | YES |
| `.../GeneralTesting/job/4120Tests/` | `GeneralTesting/avscan` | `*` | GitHub strategyId=3 + Origin-PR | YES |
| `.../GeneralTesting/job/MultiBranch_Trellix/` | `ENS-QA/JenkinsfileHostDsp` | `*` | GitSCMSource | YES |
| `.../GeneralTesting/job/SupressTrigger/` | `All signings/android.txt` | `*` | GitSCMSource + `NoTriggerBranchProperty` on `master` only | YES for new branches (only master is suppressed) |
| `.../GeneralTesting/job/checkouttesting/` | `GeneralTesting/checkouttest` | `daragh` | GitSCMSource | NO (filter) |
| `.../GeneralTesting/job/pdsbuil-2677/` | `ENS-QA/JenkinsfileHostDsp` | `*` | GitHub strategyId=3 | YES |
| `.../GeneralTesting/job/pdsbuil-3264/` | `All signings/android.txt` | `*` | GitHub strategyId=3 + Origin-PR + Tags | YES |
| `.../GeneralTesting/job/test1234567/` | `All signings/android.txt` | `master` | GitHub strategyId=3 + Origin-PR | NO (filter) |
| `.../GeneralTesting/job/testing-tags/` | `All signings/android.txt` | `*` | Origin-PR + Tag discovery + ChangeRequest strategy | YES (for branches matched as PRs/tags) |
| `.../Orb_Func_Tests/job/PDSBUIL-2667/` | `ENS-QA/JenkinsfileHostDsp` | `*` | GitHub strategyId=3 | YES |
| `.../ReleaseSpecficTest/job/Orbit-3.8.3-2265-gitlfs-without-Lfsrepo-in-node-github/` | `ReleaseSpecificTest/Orbit-3.8.3-2265-gitlfs-without-Lfsrepo-in-node` | `lfs-test` | GitHub strategyId=3 + Origin-PR + Fork-PR | NO (filter) |
| `.../ReleaseSpecficTest/job/github-test-4.7.0/` | `All signings/android.txt` | `*` | GitHub strategyId=3 + Origin-PR | YES |
| `.../ReleaseSpecficTest/job/github-trellix-test0github/` | `All signings/android.txt` | `*` | GitHub strategyId=3 + Origin-PR + Fork-PR | YES |
| `.../ReleaseSpecficTest/job/new-test123/` | `All signings/android.txt` | `master` | GitSCMSource | NO (filter) |
| `.../ReleaseSpecficTest/job/orbit-4.7.0/` | `All signings/android.txt` | `*` | GitHub strategyId=3 + Origin-PR | YES |
| `.../ReleaseSpecficTest/job/test1/` | `All signings/android.txt` | `master` | GitHub strategyId=3 + Origin-PR + Fork-PR | NO (filter) |
| `.../ReleaseSpecficTest/job/test123456dfdg/` | `All signings/android.txt` | `*` | GitHub strategyId=3 + Origin-PR | YES |
| `.../ReleaseSpecficTest/job/trellix-github-multi/` | `All signings/android.txt` | `*` | GitSCMSource | YES |

(All QA URLs start with `https://jenkins-qa.orbit.corp.entsec.com/product/proteto/job/ProTeTo`.)

**QA auto-firing on new branch push: 15 of 20 watchers.** Filter-only-master/daragh/lfs-test save 5 of them.

## How to push a sandbox branch WITHOUT triggering PROD

Pick a branch name that none of the wildcard `*` watchers can match — but `*` matches everything. There is no name-based escape against the `*` watchers. Options:

1. **Don't push the branch to `trellix-utilities/orbit-validation` at all.** Use a personal fork or a different repo for sandbox experiments.
2. **Push to a branch name** that triggers extra grief at most one PROD job: use a name containing `daragh` — that single token gates the only filtered PROD watcher (`checkouttesting`). All 3 `*` watchers still fire. So this does not actually help.
3. **Edit the 3 PROD `*` watchers** to add an excludes pattern like `sandbox/*` (requires Jenkins admin + user approval — out of scope for this audit).
4. **Push the branch to a different repo entirely** (e.g. a fork under your own GHE namespace). Multibranch jobs are pinned to `trellix-utilities/orbit-validation` — nothing else.

For now, option (1) is the right answer. Sandbox work for the `npsbuild-enhanced` exploration should not be pushed to the canonical orbit-validation repo.

## Raw artifacts

- URL lists: `.claude/state/multibranch_qa.txt`, `.claude/state/multibranch_prod.txt`
- Full configs: `.claude/state/mb_configs_qa/*.xml`, `.claude/state/mb_configs_prod/*.xml`
- Parsed JSON: `.claude/state/mb_details2_qa.json`, `.claude/state/mb_details2_prod.json`
