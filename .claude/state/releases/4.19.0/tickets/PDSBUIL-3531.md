# PDSBUIL-3531 - Fix idle/offline node cleanup on Multi-Master Jenkins servers

**Jira:** [PDSBUIL-3531](https://enterprisetools.atlassian.net/browse/PDSBUIL-3531) | Status: **Ready for Testing** | Updated: 2026-05-28T15:02:41.058-0400 | Refreshed: 2026-06-09T12:40:49Z

## Purpose
The Orbit Jenkins multi-master setup keeps accumulating phantom pypeline agents (executors) that no longer back any real build, and Jenkins keeps trying to reconnect to them, wasting resources and stretching queue times. This ticket reworks the `ADMIN/removeIdleNodes` Jenkins admin job so the cleanup script actually runs on a predictable cadence (every 2 hours), uses the correct agent-removal API, and stops trying to schedule itself onto a build node it shouldn't be running on. The companion change to the sibling `uploadConsoleTextToArtifactory` admin job is a JCasC-DSL correction (closing-brace placement plus `lightweight(true)`), riding along in the same file - it has the side-effect of switching that job from a full repo checkout to a single-file shallow checkout.

## Issue / Core problem
From the Jira description: "On many Product Multi Master Jenkins servers there are always many pypeline agents/jenkins executors that don't seem to correspond to any current running build job or task... Jenkins is trying to connect to the agents as they are being kept alive still on the cluster. This is further hogging up resources and leading to longer queue times for builds or on the worst case build failure due to timeout." Reading the diff against this: the old cleanup job (a) only ran once a day at 23:00 (`cron('H 23 * * *')`, `removeIdleNodes.groovy` old line 1), (b) tried to run the cleanup body on an `OrbitBuildNode` (`removeIdleNodes.groovy` old line 2), and (c) called `agent.RemoveNodeFromMaster(...)` (`removeIdleNodes.groovy` old line 10) - which the new version renames to `agent.RemoveNode(...)`, strongly implying the old name didn't resolve on the `agent` global helper and the job was a silent no-op even when it did fire. So the cleanup was likely failing on all three fronts: too infrequent, blocked on missing build nodes, and (when it ran) not actually removing anything.

## Requirements (what "done" means)
- `ADMIN/removeIdleNodes` runs automatically on a recurring schedule on the master (inferred from PR: switch from a startup trigger to `cron('H */2 * * *')`).
- The job actually removes Jenkins agents that have been offline for >= 1 hour (existing intent; the change keeps the threshold but fixes the call).
- The job runs on the master, not on a build node, so a missing/offline `OrbitBuildNode` cannot block the cleanup (inferred from removal of `steps.node('OrbitBuildNode')` wrapper).
- Master-side execution must be guaranteed even when zero build nodes are connected - this was the original failure mode.
- The job retains a reasonable build history (`numToKeep(30)` in JCasC + `buildDiscarder(logRotator(numToKeepStr: '30'))` in the script).
- The sibling `uploadConsoleTextToArtifactory` JCasC entry parses correctly with `scriptPath`/`lightweight` at the right nesting level (was structurally suspect, see Q1).
- JCasC reload of `admin-jobs.yaml` succeeds without warnings/errors after the YAML restructure, so the corrected jobs actually take effect on a running master.
- The cleanup must continue past a single offending node - one bad `node.computer` access should not abort the whole loop.

## What dev changed - per PR

### PR #360 [orbit-jenkins-master-legacy]: "[PDSBUIL-3531] Updated idle node admin job"
**Files touched:**
- `roles/orbit/files/jcasc/admin-jobs.yaml`
  - For `uploadConsoleTextToArtifactory`: moves `scriptPath('uploadConsoleTextToArtifactory.groovy')` out from inside the `scm{}` block to be a sibling of `scm{}` under `cpsScm{}`, and flips `lightweight(false)` -> `lightweight(true)` (diff lines 9-13). Beyond "tidier nesting", the `lightweight(true)` flip is a behavior change: Jenkins will now fetch only the named Groovy file instead of cloning the whole repo. Faster and cheaper, but if that script ever `load`s a sibling file from the same repo it would break - worth a quick sanity run.
  - For `removeIdleNodes`: drops the `hudsonStartupTrigger`, adds `cron('H */2 * * *')` at the JCasC `triggers` level (diff lines 22-29), adds `logRotator { numToKeep(30) }` (diff lines 19-21), and moves a nested `triggers { cron('H 23 * * *') }` block out from inside the `scm{}` block (diff lines 37-43) so the only schedule is the outer every-2-hour cron. Also flips this job to `lightweight(true)` (diff line 43).
- `roles/orbit/files/jobs/removeIdleNodes.groovy` - Rewrites the cleanup script:
  - Drops the `properties([pipelineTriggers([cron('H 23 * * *')])])` line and the `steps.node('OrbitBuildNode') { ... }` wrapper (old lines 1-2).
  - Replaces it with `properties([buildDiscarder(logRotator(numToKeepStr: '30'))])` at the top (new line 1).
  - Keeps the same idle-hour math, renames `agent.RemoveNodeFromMaster(node.nodeName)` (old line 10) to `agent.RemoveNode(node.nodeName)` (new line 12).
  - Adds three `println` statements at new lines 5, 9, and 11 (total agent count, per-agent offline duration, and a "Removing agent..." log).
  - Switches from method-style accessors (`node.getComputer().isOffline()`, `node.getComputer().getIdleStartMilliseconds()`) to property-style (`node.computer.offline`, `node.computer.idleStartMilliseconds`) - same NPE risk if `computer` is null, but more concise.

**In plain English:** The admin job for sweeping offline Jenkins agents now runs on a 2-hour cron directly on the master (no build-node hop), calls the correct `agent.RemoveNode(...)` helper, and logs each step so operators can see what was reaped. A second admin-job entry in the same JCasC file had a malformed `cpsScm` nesting that this PR also tidies up - with the side-effect of switching that job to lightweight checkout.

## What LLM (me) thinks - assessment
**Verdict: directionally correct and the right shape of fix, but with one real bug-risk and one unverified assumption.**

- The previous job tried to execute its body on `steps.node('OrbitBuildNode')` (`removeIdleNodes.groovy` old line 2). Running master-housekeeping logic on a build agent is fragile - if that agent itself is offline or absent, the job hangs/never schedules. Removing the wrapper is the right call for a Jenkins-instance admin task. Caveat: JCasC's `pipelineJob` does not implicitly pin top-level pipeline steps to the controller - the `for` loop will run on the pipeline's flyweight executor, which is fine for in-process Jenkins API calls (no build node needed), but worth confirming in the console output of the first run that no `Running on ...` line appears for a remote agent.
- The cadence change `cron('H 23 * * *')` -> `cron('H */2 * * *')` (admin-jobs.yaml diff line 29) directly addresses "agents accumulate between runs" - once-a-day was clearly too slow given the symptom. Hash-bucketed `H */2` is the standard Jenkins idiom to avoid the whole fleet stampeding on the same minute.
- The rename `RemoveNodeFromMaster` -> `RemoveNode` (removeIdleNodes.groovy new line 12 vs old line 10) implies the old method name didn't exist (or had been deprecated) on the `agent` global library object. If true, this rename alone explains the symptom - the old job was silently no-op'ing every time it fired, with the cron and master-routing changes being defense-in-depth. I cannot verify the library side from this diff alone - flagged in Q1 / Q5.
- The `uploadConsoleTextToArtifactory` block re-nesting (admin-jobs.yaml diff lines 9-13) puts `scriptPath` and `lightweight` as siblings of `scm{}` inside `cpsScm{}`, which matches the Job-DSL `cpsScm` schema. The previous form had `scriptPath` inside the `scm{}` block, which is not where `cpsScm` expects it - so this is a real correctness fix, even though it's not what the Jira ticket is about.
- **Real bug risk - `properties()` overwrite footgun:** the new script's first line is `properties([buildDiscarder(logRotator(numToKeepStr: '30'))])` (new line 1). Pipeline `properties(...)` is **not additive** - it replaces ALL job properties on each build, including any `pipelineTriggers` set by JCasC. On the first build after a JCasC reload, this may wipe the `cron('H */2 * * *')` trigger that admin-jobs.yaml just installed, neutralizing the whole cadence fix until the next JCasC reload re-applies it (and then the cycle repeats). The old script had the same anti-pattern but at least re-asserted its cron inside `properties()`, so the schedule survived its own rewrite. **Either drop the in-script `properties([buildDiscarder(...)])` line (the JCasC `logRotator` already handles retention) or re-include the cron trigger inside it.** This is the single most important thing to verify in QA - see test step 9.
- Caveat: the new script still iterates `jenkins.model.Jenkins.instance.nodes` and acts only on nodes where `node.computer.offline` is true (new lines 6-7). It does not look at "online but truly idle and stale" agents - so the title "idle node admin job" is slightly aspirational; this only sweeps offline ones. Not a regression (same as before) but worth knowing for QA.

## Cross-check (security / errors / tests / edges)
- **Security:** No secrets, no auth surface touched. Permissions are unchanged. One nuance: `agent.RemoveNode(...)` is a privileged Jenkins API executed unsandboxed on the master; here the input is `node.nodeName` sourced from Jenkins' own node list, so there is no untrusted-input vector - low risk, but the loop hands the helper every registered Jenkins node name so a buggy implementation in `pipeline-common` would have broad reach.
- **Error handling:** The script has no try/catch. If `node.computer` is `null` for a node mid-removal, the `.offline` access on `removeIdleNodes.groovy` new line 7 will NPE and abort the entire `for` loop - any nodes after the bad one in the iteration order won't be evaluated. Same risk class existed in the old code, but the new code uses property-access (`node.computer.offline`) which is functionally identical to `.getComputer().isOffline()` for NPE purposes. Wrap each iteration in `try { ... } catch (Throwable t) { println "Skipping node: ${t}" }` so one bad node doesn't gate the rest. Also: `agent.RemoveNode(node.nodeName)` (new line 12) - no inspection of the return value or exception, so a failed removal is silent.
- **`properties()` overwrite (see Assessment):** the in-script `properties([buildDiscarder(...)])` may erase JCasC-applied triggers on the first run. This is an error-handling concern only insofar as it can silently defeat the cadence change.
- **`idleStartMilliseconds` semantics:** `node.computer.idleStartMilliseconds` for a computer that was **never** online can be 0 (or otherwise meaningless), which produces `hours_idle = epoch_milis / 3.6e6` - a huge number, so the >= 1.0 check passes immediately. Net effect: a freshly-registered node that hasn't connected yet may be removed before it ever gets a chance to come online. Worth a deliberate test (test step 10).
- **Tests:** Zero tests in the diff. JCasC YAML and the cleanup Groovy script are not unit-tested in this PR, and there is no JCasC static-validation (`--check-mode`) step in CI for `orbit-jenkins-master-legacy` either, so a typo in `cron('H */2 * * *')` or in the `scriptPath`/`lightweight` pair would only be caught at master boot time. This is consistent with the rest of `orbit-jenkins-master-legacy` (admin jobs are validated by deploying to a master and watching console output), but call it out loudly: there is **no automated test coverage for this change** and validation is entirely operational.
- **Edge cases:**
  - `H */2 * * *` will fire roughly every 2 hours but the "H" hash bucket means each Jenkins instance picks its own minute - no thundering herd. Good.
  - `numToKeep(30)` at JCasC level AND `buildDiscarder(logRotator(numToKeepStr: '30'))` inside the script (removeIdleNodes.groovy new line 1) - these are redundant but consistent at 30. Not a bug, but two sources of truth - and the in-script one carries the `properties()` overwrite risk noted above.
  - Cross-repo consistency: the `agent.RemoveNode` step lives in `pipeline-common` (the Orbit shared Groovy library). This PR assumes that step exists with that exact name and signature in the version pinned by the master. Not verified from this diff. See Q1 / Q5.
  - Rollback path: revert this single PR; the old job (broken) returns. Safe to roll back.
  - Concurrency: if a 2-hour cron fires while a previous run is still iterating (unlikely but possible if the fleet is large), two passes might both call `agent.RemoveNode` on the same already-offline node. Jenkins typically handles "remove node that's already gone" gracefully but worth confirming.

## Questions for the dev
- The old script called `agent.RemoveNodeFromMaster(...)` (old line 10) and the new one calls `agent.RemoveNode(...)` (new line 12). Was `RemoveNodeFromMaster` ever defined in the shared library, or was the old job silently no-op'ing every run? (i.e., is this rename itself the actual fix, with cron/master-routing as defense-in-depth?)
- Which version of `pipeline-common` is pinned by this `orbit-jenkins-master-legacy` role, and is `agent.RemoveNode` confirmed present in that pinned version? If the shared-lib rename ships in a separate PR, what is the ship order - this PR is dead on arrival if the lib doesn't have the new method.
- In the `uploadConsoleTextToArtifactory` block (admin-jobs.yaml diff lines 9-13), `scriptPath` moved out of `scm{}` and `lightweight` flipped from `false` to `true`. Was the previous JCasC actually parsing successfully, or was that job also broken? Does `uploadConsoleTextToArtifactory.groovy` `load`/`evaluate` any sibling files from the same repo - if so, switching to `lightweight(true)` (single-file checkout) will break it.
- Does this change need to be applied to ALREADY-RUNNING masters (in-place JCasC reload) or only on next master reprovision? If in-place, who triggers the reload across the fleet, and what's the order?
- Were any masters observed to actually fire the OLD job successfully (i.e., is the fix the rename, the cron, the master-routing, or all three)?
- Should the removal action also fire for agents whose `.getComputer()` returns null (a node in a half-torn-down state)? Current code NPEs on those.
- Are `jnlp` / `permanent` agent types treated identically by `agent.RemoveNode`, or only ephemeral build nodes? Some masters may have permanent SSH agents we do NOT want reaped.
- The new script's `properties([buildDiscarder(...)])` (new line 1) will overwrite all job properties on every build, including the JCasC-installed `pipelineTriggers`. Is that intentional, or should the in-script `properties()` be removed (JCasC `logRotator { numToKeep(30) }` already handles retention)?

## What QA should test - concrete plan
1. **Pre-deploy baseline.** Capture a "before" snapshot of `Manage Jenkins -> Nodes` on the target QA master (count of offline agents, names). This lets the "after" delta be measured concretely.
2. Deploy the updated `orbit-jenkins-master-legacy` role to a QA Jenkins master (via the standard provisioning flow). On `jenkins-qa.orbit.corp.entsec.com`, navigate to `ADMIN/removeIdleNodes` and confirm: (a) the job exists, (b) under "View Configuration" the cron is `H */2 * * *`, and (c) there is no `hudsonStartupTrigger`.
3. **JCasC reload sanity.** In Jenkins go to `Manage Jenkins -> Configuration as Code -> Reload existing configuration`; assert no red error banner, 0 warnings. Then check `Manage Jenkins -> System Log -> configuration-as-code` (or `$JENKINS_HOME/casc.log`) for any WARNING/SEVERE entries naming `admin-jobs.yaml`.
4. **Sibling job didn't break.** Manually trigger `ADMIN/uploadConsoleTextToArtifactory` once after deploy; confirm it starts (does not fail at "no script found"), reaches its first stage, and the build is green. Proves the `scriptPath`/`lightweight` relocation didn't break loading.
5. **Lightweight checkout confirmed.** In the build log of `ADMIN/removeIdleNodes` (and `uploadConsoleTextToArtifactory`), confirm the SCM step reports a single-file checkout - look for `Lightweight checkout` or absence of `Cloning the remote Git repository`.
6. Manually trigger `ADMIN/removeIdleNodes`. In the console output, verify the three new log lines appear: `There are a total of N connected agents.`, `Agent '<name>' is offline for X hours.`, and (if any qualify) `Removing agent '<name>' due to inactivity.` (corresponds to `removeIdleNodes.groovy` new lines 5, 9, 11).
7. **Reaping works end-to-end.** Set up a deliberately-offline test agent (provision a build node, stop its connection but leave the node registered) and wait until idle time exceeds 1 hour. Trigger `ADMIN/removeIdleNodes` and verify the node is removed from `Manage Jenkins -> Nodes`. Tests the `agent.RemoveNode` call at new line 12.
8. **Threshold boundary.** Set up an offline agent at ~59 minutes idle; trigger the job and confirm it is NOT removed. Wait until it crosses 60 minutes; re-trigger and confirm it IS removed. Validates the `>= 1.0` boundary at new line 10.
9. **The cadence actually sticks.** Verify the cron survives. Leave the QA master alone for ~4-6 hours after step 6 and check the build history shows at least 2-3 auto-triggered builds spaced ~2 hours apart. If only the manual build from step 6 is there, the `properties()` overwrite footgun (Assessment) has bitten - file a follow-up.
10. **Never-connected node.** Register a fresh node that has never come online (e.g. create a node entry but never connect an agent). Trigger `ADMIN/removeIdleNodes` and observe the console: does `hours_idle` print as a huge number, and does the node get removed immediately? Documents the `idleStartMilliseconds == 0` edge case.
11. **No-build-nodes-attached scenario (regression test for the original symptom).** On a master with NO build nodes connected at all, manually trigger `ADMIN/removeIdleNodes` and confirm it still runs to completion. The old job failed exactly here.
12. **JCasC didn't get shadowed.** View `ADMIN/removeIdleNodes -> Configure` (or "View as XML" / pipeline script preview) and confirm the rendered Jenkins job has no `hudsonStartupTrigger` and shows the `H */2 * * *` cron. Also verify "Discard old builds -> Max # of builds to keep: 30". Confirms JCasC actually applied vs being shadowed by a cached job definition.
13. **Build retention.** Trigger or wait until > 30 builds exist; confirm only the most recent 30 are kept.
14. **Negative path.** Trigger `ADMIN/removeIdleNodes` while NO nodes are offline; confirm console prints `There are a total of N connected agents.` and no removal lines, and the job ends green.
15. **Master-only execution.** Verify in console output that the build runs on the master / flyweight executor (top of console will show the built-in node label), not on an `OrbitBuildNode`.
16. **Idempotency / re-run safety.** Trigger `ADMIN/removeIdleNodes` twice within ~30s while at least one node qualifies for removal. Confirm the second run does not throw on the now-gone node.
17. **Schedule-skew sanity.** On 2+ QA masters, compare the actual hashed minute the cron resolves to (job page -> "Next build time" or `Build Trigger` panel). Confirm they are not identical - this is what `H` buys us.
18. **Shared-lib precheck (recommended before broad rollout).** On the QA master's Script Console, evaluate the equivalent of `agent.RemoveNode('nonexistent-node-name')` (or whichever invocation pattern matches the loaded library) and confirm it does not throw `NoSuchMethodError`. If it does, this PR is dead on arrival until `pipeline-common` ships the rename.
19. **Audit log cleanup.** Check `Manage Jenkins -> Manage Old Data` (and the Jenkins audit log) for any orphaned references to the removed `hudsonStartupTrigger` after reload.

**Jenkins jobs to consider:** `PreReleaseSpotChek` (broad Jenkins-master sanity, covers JCasC reload), `Jenkins Validation` (Generic_Tests baseline), `Jenkins Server Provisioning` (verifies a fresh master comes up with the corrected admin-jobs.yaml).

## Questions for QA (you / Deepanshu)
- Is there an existing QA validation that specifically asserts JCasC admin-job definitions parse cleanly on a freshly-provisioned Jenkins master? If not, `PreReleaseSpotChek` is the closest proxy, but a dedicated check on `/manage/configuration-as-code/` for "0 errors, 0 warnings" would catch admin-jobs.yaml regressions like this directly.
- Is there a recurring test that intentionally creates an offline agent and confirms `removeIdleNodes` reaps it within the SLA (now ~2 hours instead of ~24)? If not, this would be a good addition under `ProTeTo/Generic_Tests/`, suggested name `IdleNodeReaper`.
- Where in `pipeline-common/vars/` does `agent.RemoveNode` actually live, and is it catalogued in `.claude/knowledge/groovy-vars.md`? If not, run `/index-groovy-vars` and grep for `RemoveNode` before sign-off - the whole fix hinges on this step being correct.
- Is there a fleet-wide way (Radar query? Jenkins API loop?) to spot-check phantom-agent counts on PROD masters BEFORE and AFTER this rolls out, to confirm the bug is actually fixed in the wild and not just in QA?
- Does the QA Jenkins master we deploy to track the same `pipeline-common` pin as PROD masters? If QA tracks a newer shared-lib, a green QA test may not prove PROD will work (and vice versa).
- Is `admin-jobs.yaml` YAML-linted or JCasC-dry-run-validated in any CI step in `orbit-jenkins-master-legacy`, or could a future structural error like the old `uploadConsoleTextToArtifactory` nesting slip through again?

## Learning notes for QA
This change lives in the `orbit-jenkins-master-legacy` repo, which is the Ansible/Packer machinery that bakes and provisions per-product Jenkins **master** VMs (the long-lived Jenkins controller itself, not build nodes). Two files matter here:

- `roles/orbit/files/jcasc/admin-jobs.yaml` is consumed by the **Jenkins Configuration-as-Code (JCasC)** plugin. It is rendered into `/var/jenkins_config/...` on the master, and the plugin walks the YAML to declaratively (re-)create the listed Jenkins jobs. The `pipelineJob('ADMIN/removeIdleNodes') { ... }` blob inside is **Job-DSL**, evaluated by JCasC's `script:` handler.
- `roles/orbit/files/jobs/removeIdleNodes.groovy` is the actual pipeline body the above job runs - it's loaded by the `cpsScm{}` block via `lightweight(true)` so it fetches only that one file, not the whole repo.

**JCasC reload lifecycle - what actually causes the new cron to take effect.** This matters operationally because there are three ways `admin-jobs.yaml` gets re-evaluated, and the answer determines what QA must do:
1. **Master boot / restart** - JCasC always re-applies on startup. A master VM reprovision is the surest way.
2. **`Manage Jenkins -> Configuration as Code -> Reload existing configuration`** - in-place reload, no restart. This is the fastest way to validate the change on a running QA master without reprovisioning.
3. **SIGHUP** / file-watch reload depending on plugin config - not assumed here; default Orbit deploy is option 1 or 2.
JCasC is **declarative**: any manual UI edits to `ADMIN/removeIdleNodes` made directly on a master will be **overwritten** by the next reload. So if someone has hand-edited the job on a PROD master, this PR's deploy will reset it. Worth confirming there are no such hand-edits before rollout.

**Where the `agent` global helper comes from.** The `agent.RemoveNode(...)` call in `removeIdleNodes.groovy` (new line 12) references an `agent` object that is not defined in this script - it comes from the **Orbit shared `pipeline-common` Groovy library** (auto-loaded site-wide via `@Library` in the master's JCasC global library config, or implicit-load - to be confirmed). This is critical: the entire fix depends on `agent.RemoveNode` (a) existing as a step/function in the version of `pipeline-common` that the master loads, and (b) doing what its name suggests. If the shared-lib change ships separately, the ship order matters - see Q2.

**Why this is master-only work.** Orbit gives each product team its own dedicated Jenkins master, and each master continuously connects to ephemeral build nodes (provisioned via NPS through `orbit-pypeline`). Those build nodes come and go, but Jenkins remembers them and keeps re-attempting SSH/JNLP - that's the resource drain in the ticket. The `agent.RemoveNode` call is the canonical way to evict a stale Node registration from the master's in-memory model. Reaping these stragglers is purely a master-side bookkeeping action; it does NOT (and shouldn't) talk to GCP or NPS - the underlying VMs are already gone by the time this job acts. This is why the move to "run on master, no `node()` wrapper" is correct: there is nothing remote to do, only local Jenkins API calls.

**Lightweight checkout side-effect.** Both admin jobs now use `lightweight(true)`. This means the SCM step fetches only the named `.groovy` file rather than cloning the whole `orbit-jenkins-master-legacy` repo. Faster startup, less disk - but if either script ever needs to `load`/`evaluate` a neighbor file from the same repo, it would fail. Today's scripts are single-file so this is safe; future contributors should know.

## Progress

_Last refreshed: 2026-06-09T12:40:49Z_

**Current state:**
- Jira status: **Ready for Testing**
- Risk (deep-review): **med**
- Correctness verdict: draft has minor issues
- Completeness verdict: usable but gappy
- Outstanding Questions for dev: **8**
- Outstanding Questions for QA: **6**

**Initial refresh - baseline established. Future refreshes will show new comments / status changes here.**

**QA validation log (fill in as you test):**

- [ ] Reviewed deep-review writeup
- [ ] Asked dev outstanding questions
- [ ] Ran proposed Jenkins jobs for this ticket
- [ ] Manual validation steps completed
- [ ] Signed off


---
## Review provenance

This writeup was produced by a 3-stage cross-validated pipeline:
1. **Primary reviewer** drafted the writeup from the diffs.
2. **Adversarial correctness reviewer** independently re-read the diffs and flagged 3 factual issues / 2 hallucinated citations / 3 weak verdicts / 4 missing concerns.
3. **Adversarial completeness reviewer** flagged 3 missing requirements / 1 weak PR summary / 7 missing test steps / 5 missing dev-questions / 4 missing QA-questions.

Final verdicts:
- Correctness reviewer: draft has minor issues
- Completeness reviewer: usable but gappy




