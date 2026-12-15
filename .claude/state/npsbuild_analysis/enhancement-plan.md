# npsbuild.txt — Enhancement Plan

> **Scope:** This file is the workhorse of the nightly/hourly **fleet-smoke probe**: `TriggerJobs.txt` fans `npsbuild` out across ~40 build-node labels in parallel with `propagate: false`. A single bad commit lands on every node image simultaneously and a silent regression can hide indefinitely. Rank fixes accordingly: anything that surfaces *which* of 40 children broke, *where* in 7 stages it broke, and *why* — wins over cosmetic cleanups.
>
> Cross-refs: [[orbit-jenkinsfile-anatomy]] · [[groovy-vars]] · [[failure-modes]] · [[release-validation]] · [[test-suite-jobs]]

---

## 1. TL;DR — top fixes ranked by operator-experience impact

| # | Fix | Severity | Why it matters at 40-way fanout |
|---|---|---|---|
| **1** | **Use pipeline-common `stage(name, opts, onError)` for the 7 inner stages** (delete the dynamic outer `Testing started on ${label}` wrapper) | BLOCKER (observability) | Today the inner `stage()` resolves to `steps.stage` so **zero Radar BuildStep rows** are written. When `signingTest` fails on `osx12p66`, the parent sees one giant outer stage in Blue Ocean with no per-step row to localize the failure. This single change rebuilds the entire observability story. ([[orbit-jenkinsfile-anatomy]]:154) |
| **2** | **Wrap the body in `prebuild { } / compile { }`** (the mandatory Orbit lifecycle) | BLOCKER (contract) | `prebuild.groovy` is documented as *mandatory*; release-validation milestone audits flag jobs with no `Prebuild` Radar row as "no prebuild". The hand-rolled outer stage replaces, rather than wraps, prebuild. ([[orbit-jenkinsfile-anatomy]]:427) |
| **3** | **Delete `env.BUILD_SHA = "12345"`** (L60–62) | BLOCKER (contract) | Direct env-write bypasses `orbit.Store`'s set-once sentinel and **lies to every Radar/BOM/audit consumer** about provenance. Every child × every run × 40 nodes records the wrong SHA. ([[orbit-jenkinsfile-anatomy]]:215) |
| **4** | **Replace hand-rolled `retry(N) + sleep(20) + throw`** with `utils.exponentialRetry(N, 30, 5) { ... }` and drop default retryLimit `3 → 1` | MAJOR (efficiency + observability) | Worst-case today: systemic Artifactory 503 → 40 children × 7 stages × 3 attempts × 20 s = **4.6 build-node-hours of pure sleep** per parent run, blocking real product builds. Exponential + bounded total timeout + free `log.warn` per attempt. |
| **5** | **Self-identify children + emit per-stage telemetry into `currentBuild.description`** so `TriggerJobs.txt` can print a meaningful failure summary per label | MAJOR (observability) | Right now the parent log says `Job sles12 failed with result: FAILURE` with no hint *which* of the 7 stages broke. Setting `currentBuild.displayName = "#${BUILD_NUMBER} :: ${label}"` and stamping the failing stage into the description means triage drops from ~30 s/child to instant. |

Everything else (dedup git-clones, drop dead code, map-dispatch refactor) compounds these wins but is secondary.

---

## 2. Full enhancement catalog by severity

### BLOCKER

#### B1. `env.BUILD_SHA = "12345"` corrupts provenance — delete it
- **current:**
  ```groovy
  println env.BUILD_SHA
  env.BUILD_SHA = "12345"
  println env.BUILD_SHA
  ```
- **proposed:**
  ```groovy
  // BUILD_SHA is owned by orbit.Store and set by utils.checkoutBuildSHA via buildnode().
  // Direct env writes bypass the Store sentinel and lie to Radar/BOM/audit readers.
  log.debug("BUILD_SHA at start of node body: ${env.BUILD_SHA}")
  ```
- **rationale:** `orbit.groovy:78-97,185-191` enforces `Store.setBuildSha` as set-once; the env mirror is intended one-way. The "before/after" `println` pair reads like a deliberate probe but the right way is `orbit.buildSha("12345")` inside a try/catch that asserts `IllegalStateException`.
- See also: `[[orbit-jenkinsfile-anatomy]]` "Immutable build-metadata accessors" + `[[failure-modes]]` (append a new entry: *"Radar BOM rows show synthetic SHA 12345"*).

#### B2. Wrap the body in `prebuild { } / compile { }` — the lifecycle is mandatory
- **current:** `node(label) { buildProfile.addGIT(...); stage("Testing started on ...") { ... } }` — no `prebuild`, no `compile`, hand-rolled outer stage.
- **proposed:**
  ```groovy
  node(params.buildNodeLabel) {
      prebuild {
          buildProfile.addGIT(
              instance: 'trellix',
              project : '/trellix-utilities/secret-cm.git',
              branch  : SECRET_CM_SHA,
          )
      }
      compile {
          stages.each { stageName ->
              stage(stageName, [time: 30, unit: 'MINUTES'], 'ON_ERROR_CONTINUE') {
                  utils.exponentialRetry(retryLimit, 30, 5) {
                      commonTasks(stageName, params.buildNodeLabel)
                  }
              }
          }
      }
  }
  ```
- **rationale:** `prebuild.groovy:6-22` is documented as required; it sets `env.current_stage = 'Prebuild'` (crash attribution) and applies a 5-h default timeout around the SCM clone — currently unbounded. `compile.groovy:20-22` gives a stable outer stage name across all 40 children, making the Blue Ocean Stage-View columns finally align. The string on `buildKpi()` literally says *"Testing from inside of compile()"* — adopt `compile()` so that becomes true.

#### B3. Inner `stage(stageName)` binds to `steps.stage` — Radar telemetry is missing
- **current:** Inner `stage(stageName)` inside an outer `stage(...)` resolves to the native Jenkins step (no `@Library` annotation, name-collision with the outer). Result: **zero `markBuildStep` rows** per child, zero per-stage `catchError`, zero per-stage timeout.
- **proposed:** Shown above in B2 — call pipeline-common `stage(name, [time:30,unit:'MINUTES'], 'ON_ERROR_CONTINUE') { ... }`. Also see I1 below.
- **rationale:** `stage.groovy:24-69` wraps body in `timeout()` + `catchError()` and brackets it with `radar.markBuildStep IN_PROGRESS → SUCCESS/FAILED`. `'ON_ERROR_CONTINUE'` is the exact semantic we want for a smoke probe: a `Visual Studio` failure on a Linux node should still let `Add Artifactory` run, so the operator sees *all* breakage on one pass instead of one-failure-at-a-time across hourly runs.

#### B4. Add `@Library('pipeline-common@development') _`
- **current:** No `@Library`. Works only because Orbit Jenkins instances auto-load it.
- **proposed:** Add at top of file.
- **rationale:** Anatomy doc :55 — "writing it explicitly is portable across instances." One-line cost, zero downside, makes local-Jenkins reproduction possible.

---

### MAJOR

#### M1. Replace hand-rolled retry with `utils.exponentialRetry`
- **current:** `retry(retryLimit) { try { commonTasks(...) } catch (Exception e) { echo "[FAILURE ...]"; sleep 20; throw e } }` — 12 lines, flat 20 s backoff, no overall timeout.
- **proposed:** `utils.exponentialRetry(retryLimit, 30, 5) { commonTasks(stageName, params.buildNodeLabel) }`
- **rationale:** `utils.groovy:25-39` already wraps `retry(N)` in `timeout(N MINUTES)`, logs each attempt with `log.warn`, doubles sleep on each failure (5 → 10 → 20 s). Bounded total runtime + free structured logs. Default `stageRetryCount` should drop **3 → 1** for a smoke probe — retrying hides flakiness (see fanout cost in §4).

#### M2. Replace `echo`/`println` with `log.*` everywhere
- **current:** `println env.BUILD_SHA` (L60, L62), `println ">>>>>>"` (L119), `println "QwietAI not needed..."` (L125), `println "Error: ..."` (L297, L299), `println "Primary Java 17 found."` (L303), and the four bare `echo` lines L75-77 / L86-89.
- **proposed:**
  ```groovy
  log.debug("BUILD_SHA at entry: ${env.BUILD_SHA}")    // delete the mutation
  log.warn("[${stageName}] attempt failed: ${e.message}; retrying after backoff")
  log.info("Skipping Add Orbit: ORBIT_BUILD_ENV=${env.ORBIT_BUILD_ENV} (only runs on staging)")
  ```
- **rationale:** `log.groovy:11-135` reads `env.DEBUGLEVEL` (which `npsbuild` actually sets — the level gate is a lie today because `println` ignores it) and emits `[HH:mm:ss.SSS] LEVEL [npsbuild.commonTasks()] msg`, so when one of 40 children fails you can grep `[npsbuild.commonTasks()]` instead of guessing which child wrote `>>>>>>`.

#### M3. Map-dispatch instead of `if/else-if` chain in `commonTasks`
- **current:** 25-line if/else-if chain; typoing a stage name in `stages` yields a green build with zero work done (silent no-op default).
- **proposed:**
  ```groovy
  final Map<String, Closure> STAGE_DISPATCH = [
      'Build KPI'      : { String label -> buildKpi() },
      'QwietAI'        : { String label -> runQwietAI(label) },
      'Add Git'        : { String label -> addGit() },
      'Visual Studio'  : { String label -> runVisualStudio(label) },
      'Add Artifactory': { String label -> addArtifactory() },
      'Signing Test'   : { String label -> signingTest(label) },
      'Add Orbit'      : { String label -> runAddOrbit() },
      'Add Ecm'        : { String label -> runAddEcm(label) },
  ]

  def commonTasks(String stageName, String nodeLabel) {
      def handler = STAGE_DISPATCH[stageName]
      if (!handler) error("Unknown stage '${stageName}' — add to STAGE_DISPATCH or remove from stages list")
      handler(nodeLabel)
  }
  ```
- **rationale:** Eliminates the typo-into-silence class entirely, hoists per-stage gating into single-purpose helpers (`runVisualStudio`, `runQwietAI`, `runAddOrbit`, `runAddEcm`) where the magic-label lists live next to the work they gate.

#### M4. Centralize node-label config table
- **current:** Three different label exclusion/inclusion lists scattered across L104, L113, L123.
- **proposed:**
  ```groovy
  final NODE_CONFIG = [
      skipEcm        : ['sles12', 'sles15', 'linuxarm-al2023x64-orbit-image-builder',
                        'linuxarm-rh9x64-orbit-image-builder', 'linux-centos6-orbit',
                        'linux-RHELS9x64-orbit-image-builder'] as Set,
      vsBuildKpiWin  : ['w10_echelon_latest', 'w10_latest', 'w2k16-base-orbit',
                        'w2k16-dlp-orbit', 'w2k16_latest_bfa', 'w2k22-docker-orbit',
                        'w2k22-orbit'] as Set,
      qwietAiExcluded: ['w2k16-base-orbit', 'linux-centos6-orbit', 'rhel72', 'rhel9',
                        'sles12', 'sles15', 'ubuntu1404', 'w2k22-docker-orbit',
                        'w2k22-orbit'] as Set,
      armLinuxCsph   : ['linuxarm-rh9x64-orbit-image-builder',
                        'linuxarm-al2023x64-orbit-image-builder'] as Set,
  ]
  ```
- **rationale:** One PR location when fleet changes. `Set.contains()` is O(1) vs the long `||` chain. Eventually these getters belong on `global.groovy` (`global.ECM_EXCLUDED_NODES`, etc.) so every fleet probe shares the truth — file a follow-up pipeline-common PR.

#### M5. `Add Ecm` is dead — either restore it or delete the dispatch branch
- **current:** `commonTasks` has an `Add Ecm` branch but `stages` does not include `"Add Ecm"`. `addEcm()` is unreachable. Also `env.skipECM = true` (L5) would null it out anyway.
- **proposed:** Decide one way:
  - **(restore)** Add `"Add Ecm"` to `stages` AND delete `env.skipECM = true` so the helper actually fires.
  - **(delete)** Remove the `Add Ecm` branch, the `addEcm()` helper (L175-189), and the skip list.
- Default recommendation: **restore** — eCM is part of the documented fleet coverage; the probe is silently lying about it today.

#### M6. `Visual Studio` is gated on `EnableQwietAI` — almost certainly a copy-paste bug
- **current:**
  ```groovy
  } else if (stageName == "Visual Studio" && nodeLabel.startsWith('w')) {
      if (... long || chain ...) {
          if (params.EnableQwietAI == true) { buildKpiWin() }
      } else {
          if (params.EnableQwietAI == true) { visualStudio2015() }
      }
  }
  ```
  `TriggerJobs.txt` passes `EnableQwietAI=false` for every child. **The entire Visual Studio probe never executes.**
- **proposed:**
  ```groovy
  def runVisualStudio(String label) {
      if (!label.startsWith('w')) return
      if (label in NODE_CONFIG.vsBuildKpiWin) buildKpiWin() else visualStudio2015()
  }
  ```
- **rationale:** The QwietAI gate already exists in the QwietAI branch (L122). Today the file's headline contract — *"exercise Visual Studio across every Windows node"* — silently degrades. This is the single highest-impact correctness fix.

#### M7. Dedup `buildProfile.addGIT` calls of `secret-cm.git`
- **current:** L54 (top-of-node), L144-149 (inside `qwietAI`, different `target:`), L235-239 (`buildKpiWin`), L247-251 (`visualStudio2015`) — three of the four clone the **identical SHA into the same workspace**.
- **proposed:**
  ```groovy
  final String SECRET_CM_SHA = '2f5abcf34a8f6d193d02b9562c36a31786fa3cfc'
  // ...
  prebuild {
      buildProfile.addGIT(instance: 'trellix', project: '/trellix-utilities/secret-cm.git', branch: SECRET_CM_SHA)
  }
  // Delete addGIT calls inside buildKpiWin() and visualStudio2015().
  // Keep the one inside qwietAI() (different target: 'newQwiet' subdir) — or replace with dir('newQwiet') { unstash 'secret-cm' } if stashed.
  ```
- **rationale:** Each `addGIT` is ~8–15 s of credential lookup + LFS handshake. 3 redundant × 40 children = **16–30 wall-clock minutes** of executor capacity burned per parent run on a no-op. Also collapses 4 magic-SHA copies to 1.

#### M8. Dedup `addArtifactory` → `signingTest` digital-sign fetch
- **current:** `addArtifactory()` (L161-168) pulls `test.exe` from `sign_testfiles/digitalsign/`; `signingTest()` (L263-277) immediately re-fetches a superset of files from the same root.
- **proposed:** Drop `test.exe` from `addArtifactory()`; let `signingTest()` own the full digitalsign fixture set.
- **rationale:** 40 redundant Artifactory pulls per probe + 40 muddying Radar `addArtifactory` rows. Also burns the shared Artifactory rate-limit budget.

#### M9. Delete the three dead helpers (`getJavaHome`, `checkJavaVersions`, `isUnix(nodeLabels)`)
- **current:** L293-336 — 44 lines, zero callers, and the custom `isUnix(nodeLabels)` shadows the Jenkins-builtin `isUnix()` (no-args) — a CPS hazard for the next refactor.
- **proposed:** Delete. If Java-version validation is wanted, promote it to a real stage in `STAGE_DISPATCH` with a Radar BuildStep row.
- **rationale:** Dead code in a 40-way-fanout file = noise × 40. The hard-coded JDK paths (`/opt/apps/java/jdk-17.0.13+11`, `C:\Tools\OpenJDK\microsoft-jdk-17.0.13`) will 404 silently on the next image rotation.

#### M10. Hand-rolled timing banners — let `stage()` do it
- **current:** `finally { def end = System.currentTimeMillis(); ... echo "FINISHED STAGE: ..."; echo "DURATION: ..."; echo "----..." }`
- **proposed:** Delete the finally block once pipeline-common `stage()` is in use. Jenkins computes per-stage duration natively (Blue Ocean + Stage View) and `stage.groovy:36-57` already brackets the body with Radar telemetry.
- **rationale:** ASCII banners pollute the console-text rollups that `markBuildComplete` uploads to Artifactory without adding information you can't read from the Radar StepResult.

#### M11. Self-identify each child + emit failing-stage into `currentBuild.description`
- **current:** Parent `TriggerJobs.txt` log shows 40 identical job lines — operator clicks each to learn which label it tested. When one fails, no hint which of 7 stages broke.
- **proposed:**
  ```groovy
  currentBuild.displayName = "#${BUILD_NUMBER} :: ${params.buildNodeLabel}"
  currentBuild.description = "Fleet smoke on ${params.buildNodeLabel}; QwietAI=${params.EnableQwietAI}"
  // ... and per-stage on failure:
  catch (Throwable e) {
      currentBuild.description = "${currentBuild.description ?: ''}\nFAILED in stage: ${stageName} — ${e.message?.take(200)}"
      rethrow(e, "npsbuild ${stageName} on ${params.buildNodeLabel}", true)
  }
  ```
- **rationale:** Single highest-leverage observability fix at 40-way fanout with `propagate:false`. Pair with the `TriggerJobs.txt` change to print `buildDetails.description` (see §4).

---

### MINOR

#### m1. Defensive parse of `stageRetryCount`
```groovy
int retryLimit = 1
try { retryLimit = Math.max(1, params.stageRetryCount.toInteger()) }
catch (NumberFormatException e) { log.warn("stageRetryCount='${params.stageRetryCount}' is not an integer; defaulting to 1") }
```
A typo via Rebuild today crashes the build before any stage runs.

#### m2. `Add Orbit` silent skip → explicit log
```groovy
} else if (stageName == "Add Orbit") {
    if (env.ORBIT_BUILD_ENV == "staging") addOrbit()
    else log.info("Skipping Add Orbit: ORBIT_BUILD_ENV=${env.ORBIT_BUILD_ENV} (only runs on staging)")
}
```
Today the stage runs and does nothing — operator sees green with zero output and can't tell skipped from executed.

#### m3. `env.skipECM` type + dead `DEBUGLEVEL` assignment
- `env.skipECM = true` (bool) → `env.skipECM = 'true'` (string) for consistency with `config.init`'s lowercase→`SKIP_ECM` mirror.
- `env.DEBUGLEVEL = '4'` (L6) is dead — L39 overwrites it. Fold into one: `env.DEBUGLEVEL = params.debuglevel ?: '4'`.

#### m4. `addGit()` clones `daggarwa-test` into same workspace as `secret-cm` — collision
Either add `target: 'daggarwa-test'` or remove the clone. Likely test scaffolding the previous owner forgot to clean up.

#### m5. Dedup `signingTest` branches
```groovy
def signingTest(String label) {
    buildProfile.addArtifactory(
        files: ['test.cab','test.cat','test.com','test.dll','test.exe','test.msi','test.ps1','test.psm1','test.sys'],
        root : 'isecg-test-appbuild-local/sign_testfiles/digitalsign/'
    )
    signing(files: ['test.exe'], type: label in NODE_CONFIG.armLinuxCsph ? 'sha2_csph' : 'sha2')
}
```
8 duplicated lines → 0.

#### m6. `BUILDVERSION = '0.0.1'` makes Radar history unreadable
`env.BUILDVERSION = "0.0.${BUILD_NUMBER}"` — disambiguates the per-product builds view; today all 40 children of every run collapse into a single visual cluster labeled `0.0.1`.

#### m7. `properties([parameters([...])])` rewrites `config.xml` on every build
40 concurrent children writing the job's config.xml at the same instant is a known Jenkins quirk. Guard:
```groovy
if (params.size() == 0) { properties([parameters([...])]) }
```
Or migrate to Job DSL / JCasC seed and remove the in-Jenkinsfile call.

---

### NIT

#### n1. Delete commented-out `addGIT` block (L285-291)
Comments-of-old-code are git history's job, not the file's.

#### n2. Delete `println ">>>>>>"` (L119) — leftover debug breadcrumb.

#### n3. Do **not** switch `node()` → `buildnode()`
`buildnode.groovy` is `@Deprecated(["node()"])` — a 7-line shim that prints a deprecation warning. Stay on `node()`; this is the documented direction even though `AMCoreSoak.groovy` and many older files still use `buildnode()`. Keep this decision in [[decisions]].

---

## 3. Pipeline-common idiom adoption summary

Skim-friendly list — every entry maps to one or more catalog items above.

| Idiom | What it replaces in npsbuild | Adopt? |
|---|---|---|
| `@Library('pipeline-common@development') _` | implicit lib loading | **YES** (B4) |
| `prebuild { } / compile { }` | bare `node{}` + dynamic outer stage | **YES** (B2) |
| `stage(name, [time,unit], onError)` override | `steps.stage` shadow | **YES** (B3) — `ON_ERROR_CONTINUE` is exactly right for a smoke probe |
| `log.info / debug / warn / error` | `echo` / `println` | **YES** (M2) |
| `utils.exponentialRetry(N, totalMin, baseSec)` | hand-rolled `retry/sleep/throw` | **YES** (M1) |
| `orbit.buildSha(v)` (via Store) | `env.BUILD_SHA = "..."` | **YES** (B1 — but the cleaner fix is *delete*, not *re-route*) |
| `rethrow(e, msg, includeStack)` | bare `throw e` | **YES** (M11) — preserves CauseChain for the failure email template |
| `utils.isNullOrEmptyString` | unguarded `.toInteger()` | **YES** (m1) |
| `utils.splitJenkinsJobName` | no product/component tagging in failure messages | **YES** — wire into the `rethrow` message + sets `env.BUILD_PARAM_PRODUCT` for `notify.notifyBuild` |
| `notify.notifyBuild('STARTED'/'PASSED'/'FAILED')` | nothing — no notification today | **YES** — pair with `env.EMAIL_ON_STARTED = 'false'` to suppress the 40-way STARTED storm |
| `global()` bootstrap | inline magic-label lists | **YES** in the long run (file pipeline-common PR adding `global.ECM_EXCLUDED_NODES` etc.); short-term hoist into `NODE_CONFIG` (M4) |
| `skipStage(name, skipIt)` | `if (!skipList.contains(label)) {...} else echo` | **PARTIAL** — its allowed-names case dispatcher (`Compile/Prepackage/Package/Predelivery/Delivery`, see `skipStage.groovy:41-87`) doesn't include `Add Ecm`/`QwietAI`/`Visual Studio`. File a pipeline-common ticket to extend; until then use plain `log.info` + don't enter `stage(){}` at all. |
| `buildnode(label)` | `node(label)` | **NO** — `@Deprecated`. Stay on `node()`. (n3) |
| `utils.getNodeVar` | not currently used | **NO** — `@Deprecated`. |
| Drop dead `getJavaHome/checkJavaVersions/isUnix` | 44 lines of orphan code | **YES** (M9) |

---

## 4. Fan-out impact analysis — why each fix matters ×40

This file is fired in parallel against ~40 build-node labels by `TriggerJobs.txt`, with `propagate: false`. Every per-child waste is a per-fleet-run waste **multiplied by 40**. Every per-child silence is a 40-way visibility black hole.

### 4.1 Wall-clock waste (per-child × 40 children × hourly runs)

| Source | Per-child cost | Per-probe cost (×40) | Per-day cost (×24 runs) |
|---|---|---|---|
| 3 redundant `secret-cm` clones (M7) | ~24-45 s (3 × 8-15 s) | 16-30 build-node-min | **6-12 build-node-hours/day** |
| Duplicate digitalsign Artifactory fetch (M8) | 1 extra round-trip | 40 fetches | ~hundreds of audit-log entries; Artifactory rate-limit pressure on real product builds |
| Hand-rolled `retry(3) × 20 s` on Artifactory 503 storm (M1) | 7 stages × 3 × 20 s = **420 s pure sleep** | 280 build-node-min (**~4.6 h**) | per outage; capacity blocked = real product builds queue |
| Pointless `Visual Studio` runs gated on `EnableQwietAI=false` (M6) | stage entry/exit + Radar row | 40 phantom rows | misleading green; real coverage gap is **invisible** |

### 4.2 Radar / observability blackholes that surface at 40-way fanout

| Gap | Today's behavior | Fix |
|---|---|---|
| **No per-stage Radar BuildStep rows** (B3) | When `sles12` fails, parent says `FAILURE` — operator clicks into 40 children's Blue Ocean, scrolls 7 stages each, finds the red one. **30 s/child × N failed children** | Pipeline-common `stage()` override writes `IN_PROGRESS → SUCCESS/FAILED` per call. Triage drops to *instant.* |
| **Dynamic outer stage name** (B2, M11) | 40 distinct stage names in Radar's `BuildStep` table → `WHERE stepName='Testing started'` is impossible; needs `LIKE '%'` scan. Blue Ocean comparison view is unusable. | Stable outer name `Compile`; label goes in `currentBuild.description` |
| **No notification on failure** | `propagate:false` suppresses parent failure; child sends nothing because `notify.notifyBuild()` is never called → **a broken node image can go unnoticed indefinitely** | Add `notify.notifyBuild('STARTED'/'PASSED'/'FAILED')` + `env.EMAIL_ON_STARTED='false'`. CauseChain in the email template will render `npsbuild Visual Studio on osx12p66` as the root, not bare `NumberFormatException`. |
| **Silent SKIP looks identical to PASS** (M5, m2) | `Add Ecm` skipped on sles12 → green stage with one `echo` line; `Add Orbit` skipped off-staging → green stage with zero output. Coverage gap invisible. | `log.info("Skipping ...")` on skip path; long-term wire into `skipStage()` so Stage-View shows `NOT_BUILT` (greyed). |
| **No parent-side aggregation** | 6 children failing for the SAME reason (Artifactory 503) print as 6 distinct exceptions | (TriggerJobs-side fix; see §6) bucket `failedJobs` by `status.message` sha1; print `Common failure mode hit by N labels: ...` |
| **No fleet-health artifact** | Every run's results ephemeral in the build log; "how often does sles12 fail" requires manual log-spelunking | (TriggerJobs-side fix) `writeJSON fleet-status-${BUILD_NUMBER}.json` + `archiveArtifacts`; bonus: POST to Radar via the new Radar MCP (per [[reference_radar_mcp]] + QA/PROD write policy in memory) |

### 4.3 Confluence noise (per-day at hourly cadence)

- `println env.BUILD_SHA` × 2 × 40 × 24 = **1,920 useless log lines/day** saying `<sha>` and `12345`.
- 40 phantom `Visual Studio` Radar rows × 24 = **~960 rows/day** of "stage ran, did nothing."
- 40 phantom `Add Orbit` rows × 24 = same again on non-staging instances.

---

## 5. Proposed final-form `npsbuild` (paste-ready)

> This applies every BLOCKER + MAJOR fix and most MINORs. Helper bodies (`buildKpi`, `qwietAI`, `addArtifactory`, `signingTest`, `buildKpiWin`, `visualStudio2015`, `addOrbit`, `addEcm`, `addGit`) are kept structurally as in the original but with: dedup'd `secret-cm` clones, hoisted SHA constant, `log.*` instead of `echo`/`println`, dedup'd `signingTest` branches, deleted `getJavaHome/checkJavaVersions/isUnix(nodeLabels)`, deleted commented dead block.

```groovy
@Library('pipeline-common@development') _

// ---- imports / globals --------------------------------------------------
buildProfile = new org.mcafee.orbitbuild()

// secret-cm is pinned to a known-good SHA to make the smoke probe reproducible
// across the 40-way fleet (a moving branch would mask node breakage as content
// breakage). Bump only after validating against ProTeTo/Sandbox/Smoke.
final String SECRET_CM_SHA = '2f5abcf34a8f6d193d02b9562c36a31786fa3cfc'

// Centralized node-label configuration. One place to PR when fleet changes.
// Long-term: lift into pipeline-common global.groovy as getters
// (global.ECM_EXCLUDED_NODES, etc.) so every fleet probe shares the truth.
final NODE_CONFIG = [
    skipEcm        : ['sles12', 'sles15',
                      'linuxarm-al2023x64-orbit-image-builder',
                      'linuxarm-rh9x64-orbit-image-builder',
                      'linux-centos6-orbit',
                      'linux-RHELS9x64-orbit-image-builder'] as Set,
    vsBuildKpiWin  : ['w10_echelon_latest', 'w10_latest', 'w2k16-base-orbit',
                      'w2k16-dlp-orbit', 'w2k16_latest_bfa',
                      'w2k22-docker-orbit', 'w2k22-orbit'] as Set,
    qwietAiExcluded: ['w2k16-base-orbit', 'linux-centos6-orbit', 'rhel72', 'rhel9',
                      'sles12', 'sles15', 'ubuntu1404',
                      'w2k22-docker-orbit', 'w2k22-orbit'] as Set,
    armLinuxCsph   : ['linuxarm-rh9x64-orbit-image-builder',
                      'linuxarm-al2023x64-orbit-image-builder'] as Set,
]

// ---- env header ---------------------------------------------------------
env.BUILDVERSION         = "0.0.${env.BUILD_NUMBER}"  // disambiguate Radar history
env.EMAIL_ONLY_ON_FAILURE = 'true'   // modern key; legacy EMAILONLYONFAILURE also honored
env.EMAIL_ON_STARTED     = 'false'   // suppress 40-way STARTED email storm
env.ORBIT_TEST_JOB       = 'true'
env.skipECM              = 'true'    // string for consistency with config.init's mirror

// ---- job parameters (only declared on first build) ----------------------
if (params.size() == 0) {
    properties([
        parameters([
            string(name: 'buildNodeLabel', defaultValue: '',  description: 'Build node label to exercise'),
            string(name: 'payload',        defaultValue: '',  description: 'Reserved'),
            booleanParam(name: 'EnableQwietAI', defaultValue: false, description: 'Run QwietAI stage on this child'),
            string(name: 'debuglevel',     defaultValue: '4', description: 'log.* level: 0 silent .. 5 debug'),
            string(name: 'stageRetryCount',defaultValue: '1', description: 'Retries per stage on transient failure'),
        ])
    ])
}

env.DEBUGLEVEL = params.debuglevel ?: '4'

// Defensive parse of stageRetryCount — operator typo via Rebuild must not crash all 40 children
int retryLimit = 1
try {
    retryLimit = Math.max(1, params.stageRetryCount.toInteger())
} catch (NumberFormatException e) {
    log.warn("stageRetryCount='${params.stageRetryCount}' is not an integer; defaulting to 1")
}

// ---- stage catalog ------------------------------------------------------
def stages = [
    'Build KPI',
    'QwietAI',
    'Add Git',
    'Visual Studio',
    'Add Artifactory',
    'Add Ecm',          // restored — was unreachable before; env.skipECM gating now lives in runAddEcm
    'Signing Test',
    'Add Orbit',
]

// Map dispatch: typoing a stageName surfaces as error() instead of silent no-op
final Map<String, Closure> STAGE_DISPATCH = [
    'Build KPI'       : { String label -> buildKpi() },
    'QwietAI'         : { String label -> runQwietAI(label) },
    'Add Git'         : { String label -> addGit() },
    'Visual Studio'   : { String label -> runVisualStudio(label) },
    'Add Artifactory' : { String label -> addArtifactory() },
    'Signing Test'    : { String label -> signingTest(label) },
    'Add Orbit'       : { String label -> runAddOrbit() },
    'Add Ecm'         : { String label -> runAddEcm(label) },
]

def commonTasks(String stageName, String nodeLabel) {
    def handler = STAGE_DISPATCH[stageName]
    if (!handler) {
        error("Unknown stage '${stageName}' -- add to STAGE_DISPATCH or remove from stages list")
    }
    handler(nodeLabel)
}

// ---- main lifecycle -----------------------------------------------------
node(params.buildNodeLabel) {
    // Self-identify so the parent TriggerJobs log can localize 40 children at a glance
    currentBuild.displayName = "#${env.BUILD_NUMBER} :: ${params.buildNodeLabel}"
    currentBuild.description = "Fleet smoke on ${params.buildNodeLabel}; QwietAI=${params.EnableQwietAI}"

    try {
        notify.notifyBuild('STARTED')   // no-op via env.EMAIL_ON_STARTED='false'

        prebuild {
            // ONE clone of secret-cm. All later helpers consume from the same workspace.
            buildProfile.addGIT(
                instance: 'trellix',
                project : '/trellix-utilities/secret-cm.git',
                branch  : SECRET_CM_SHA,
            )
            log.debug("BUILD_SHA at end of prebuild: ${env.BUILD_SHA}")
        }

        compile {
            stages.each { stageName ->
                stage(stageName, [time: 30, unit: 'MINUTES'], 'ON_ERROR_CONTINUE') {
                    try {
                        utils.exponentialRetry(retryLimit, 30, 5) {
                            commonTasks(stageName, params.buildNodeLabel)
                        }
                    } catch (Throwable e) {
                        // Stamp failing stage into description so TriggerJobs.txt can surface it
                        currentBuild.description = "${currentBuild.description ?: ''}\nFAILED in ${stageName}: ${e.message?.take(200)}"
                        rethrow(e, "npsbuild ${stageName} on ${params.buildNodeLabel}", true)
                    }
                }
            }
        }

        notify.notifyBuild(currentBuild.currentResult ?: 'PASSED')
    } catch (Throwable e) {
        notify.notifyBuild('FAILED')
        throw e
    }
}

// =========================================================================
// Per-stage helpers — magic-label gating lives next to the work it gates
// =========================================================================

def buildKpi() {
    log.info('Build KPI: testing from inside compile().')
    // ... existing buildKpi body kept verbatim (minus the println ">>>>>>") ...
}

def runQwietAI(String label) {
    if (label in NODE_CONFIG.qwietAiExcluded) {
        log.info("QwietAI not applicable for node ${label}")
        return
    }
    if (!params.EnableQwietAI) {
        log.info("QwietAI disabled by parameter (EnableQwietAI=false)")
        return
    }
    qwietAI()
}

def runVisualStudio(String label) {
    if (!label.startsWith('w')) {
        log.info("Visual Studio is Windows-only; skipping on ${label}")
        return
    }
    // NOTE: the original gated this on EnableQwietAI -- that was a copy-paste bug.
    // Visual Studio coverage is the headline contract of this probe and must run.
    if (label in NODE_CONFIG.vsBuildKpiWin) buildKpiWin() else visualStudio2015()
}

def runAddOrbit() {
    if (env.ORBIT_BUILD_ENV == 'staging') {
        addOrbit()
    } else {
        log.info("Skipping Add Orbit: ORBIT_BUILD_ENV='${env.ORBIT_BUILD_ENV}' (only runs on staging)")
    }
}

def runAddEcm(String label) {
    if (label in NODE_CONFIG.skipEcm) {
        log.info("Skipping Add Ecm: ${label} is on the skipEcm list")
        return
    }
    addEcm()
}

// ---- worker functions (bodies unchanged structurally) -------------------

def addArtifactory() {
    buildProfile.addArtifactory(files: ['SecureAssist-release-unsigned.apk'],
                                root : 'isecg-test-appbuild-local/sign_testfiles/apksign/')
    buildProfile.addArtifactory(files: ['MDCC_5.3.1.zip'],
                                root : 'isecg-test-appbuild-local/epoExtSigning/')
    // digitalsign/test.exe is now owned by signingTest() -- dedup'd to save 40 round-trips/probe
}

def signingTest(String label) {
    buildProfile.addArtifactory(
        files: ['test.cab','test.cat','test.com','test.dll','test.exe','test.msi','test.ps1','test.psm1','test.sys'],
        root : 'isecg-test-appbuild-local/sign_testfiles/digitalsign/'
    )
    String sigType = label in NODE_CONFIG.armLinuxCsph ? 'sha2_csph' : 'sha2'
    signing(files: ['test.exe'], type: sigType)
}

def buildKpiWin() {
    // Workspace already has secret-cm from prebuild() -- DO NOT re-clone.
    // ... rest of original buildKpiWin body ...
}

def visualStudio2015() {
    // Workspace already has secret-cm from prebuild() -- DO NOT re-clone.
    // ... rest of original visualStudio2015 body ...
}

def qwietAI() {
    // qwietAI legitimately needs a separate target subdir
    buildProfile.addGIT(
        instance: 'trellix',
        project : '/trellix-utilities/secret-cm.git',
        branch  : 'master',
        target  : 'newQwiet',
    )
    // ... rest of original qwietAI body ...
}

def addOrbit() { /* ... existing body ... */ }
def addEcm()   { /* ... existing body ... */ }
def addGit()   {
    // Was a test clone of daggarwa-test into the same workspace as secret-cm -- collision.
    // Use a target: subdir to keep them separate.
    buildProfile.addGIT(
        instance: 'trellix',
        project : '/daggarwa/daggarwa-test.git',
        branch  : 'master',
        target  : 'daggarwa-test',
    )
}

// (DELETED: getJavaHome / checkJavaVersions / isUnix(nodeLabels) -- dead code,
//  44 lines, plus isUnix(nodeLabels) shadowed the Jenkins-builtin isUnix().)
// (DELETED: commented-out AVEngine addGIT block.)
```

> If you keep the `compile { ... }` lifecycle, the per-stage `[time: 30, unit: 'MINUTES']` value is per-stage — `compile` itself uses the default 5 h timeout. You can also drop the explicit time arg if 30 min/stage feels arbitrary; `stage(name, onError)` is overloaded.

---

## 6. Rollout & safety plan

Single Jenkinsfile × 40 parallel children × hourly cadence × `propagate:false` = **any bad change ships fleet-wide on the next hourly trigger and may be silently masked.** Land in phases.

### Phase 0 — Pre-flight (no behavior change)
1. Snapshot current Radar baseline: pull last 7 days of npsbuild `BuildRecord` rows via the Radar MCP (`radar_*` list tools) — capture per-label pass rate, per-stage duration distribution. Save to `.claude/state/npsbuild_analysis/baseline-pre.json`. This is the regression-detector for Phases 1-3.
2. File the pipeline-common follow-up tickets:
   - Add `ECM_EXCLUDED_NODES` / `QWIETAI_EXCLUDED_NODES` / `VS_BUILDKPI_WIN` getters to `global.groovy` (so future fleet probes share the truth — see M4).
   - Extend `skipStage.groovy`'s case dispatcher to allow custom names (so we can use `skipStage("Add Ecm", ...)` instead of `log.info` + early return).

### Phase 1 — Land on a feature branch, gate behind a label
1. Branch: `daggarwa/npsbuild-v2`.
2. Create a *new* Jenkins job `npsbuild_v2` pointing at the branch (do NOT touch the production `npsbuild` job).
3. Add a guarded canary in `TriggerJobs.txt` for the next 24 h: fire `npsbuild_v2` against **two safe labels only** — pick one Linux (e.g. `centos7`) and one Windows (e.g. `w10_latest`). Leave `npsbuild` (the prod job) firing against all 40 as today, so the fleet-smoke contract is unbroken.
4. Watch Radar BuildSteps for the canaries:
   - All 8 stages appear as Radar `BuildStep` rows? (validates B3 + B2.)
   - Per-stage durations within ±20% of baseline? (validates M1 — exponentialRetry not introducing pathological backoff.)
   - `FAILED in ...` text appears in `currentBuild.description` on injected failure? (validates M11.)
5. Inject a deliberate failure: temporarily change `signingTest` to throw on `w10_latest`. Confirm the parent `TriggerJobs.txt` log surfaces the failing stage name in one line — no clicking into Blue Ocean.

### Phase 2 — Widen to one OS family
1. After 24 h of green canary, expand `npsbuild_v2` to all Windows labels (~10).
2. Keep `npsbuild` (prod) firing against the remaining 30. **Compare per-stage pass rates side-by-side for 48 h.**
3. Decision gate: if `npsbuild_v2` Windows pass rate is within noise of `npsbuild` Windows pass rate, advance. Otherwise: roll back, diagnose, restart.

### Phase 3 — Swap
1. PR `daggarwa/npsbuild-v2` → master.
2. `TriggerJobs.txt` flips back to a single `npsbuild` job firing against all 40 labels.
3. Snapshot Radar again: `.claude/state/npsbuild_analysis/baseline-post.json`. Side-by-side delta is the artifact for the writeup.

### Phase 4 — TriggerJobs-side observability (follow-up PR)
The npsbuild-side fixes only solve half the story. The other half lives in `TriggerJobs.txt` and is a separate PR:
1. After the parallel block, bucket `failedJobs` by `status.message` sha1; print `Common failure mode hit by N labels: <labels> — <message>` (collapses 6 Artifactory-503 failures into 1 line).
2. Classify each label into a family (`w*` → windows, `osx*` → macos, etc.); print end-of-build family summary table.
3. `writeJSON fleet-status-${BUILD_NUMBER}.json` + `archiveArtifacts`; also POST to Radar via the Radar MCP (per QA/PROD write policy — **QA writes auto-OK, PROD writes require user confirmation each time**, see memory `feedback_qa_prod_write_policy`).
4. Print `buildDetails.description` (now populated by M11) alongside `buildDetails.result` per child.

### Safety nets
- **Rollback:** revert the branch swap; `npsbuild` is a single-file Jenkinsfile — `git revert` is the rollback. Pin Jenkins to a known-good commit via `properties([pipelineTriggers(...)])` SCM polling pause if the regression is acute.
- **Blast-radius limiter:** during Phase 1-2, keep an explicit canary-only label list in `TriggerJobs.txt` controlled by a single parameter (`CANARY_LABELS`); flipping back means clearing the param.
- **Append a [[failure-modes]] entry** for each new mode caught during canary: `"Radar BOM rows show synthetic SHA 12345"` (B1), `"Visual Studio stage silently skipped on Windows when EnableQwietAI=false"` (M6) — both are real today.

### What we explicitly are **not** changing in this PR
- Will not switch `node()` → `buildnode()` (deprecated; see n3 + record in [[decisions]]).
- Will not adopt `skipStage()` for `Add Ecm`/`QwietAI`/`Visual Studio` until the pipeline-common ticket lands (its case-dispatcher rejects those names today).
- Will not touch `params.payload` (declared, never read) — leave for a follow-up cleanup; touching it may break an undocumented external trigger.

---

## Appendix — files referenced

- `c:\Users\DeepanshuAggarwal\jarvis\.claude\state\npsbuild_analysis\npsbuild.txt`
- `c:\Users\DeepanshuAggarwal\jarvis\.claude\state\npsbuild_analysis\TriggerJobs.txt`
- `c:\Users\DeepanshuAggarwal\jarvis\.claude\state\npsbuild_analysis\BullsEye.txt`
- `c:\Users\DeepanshuAggarwal\jarvis\.claude\knowledge\orbit-jenkinsfile-anatomy.md`
- `c:\Users\DeepanshuAggarwal\jarvis\.claude\knowledge\groovy-vars.md`
- `c:\Users\DeepanshuAggarwal\jarvis\.claude\knowledge\failure-modes.md`
- `c:\Users\DeepanshuAggarwal\jarvis\.claude\knowledge\release-validation.md`
- `c:\Users\DeepanshuAggarwal\jarvis\.claude\knowledge\test-suite-jobs.md`
- `c:\Users\DeepanshuAggarwal\jarvis\repos\pipeline-common\vars\stage.groovy`
- `c:\Users\DeepanshuAggarwal\jarvis\repos\pipeline-common\vars\prebuild.groovy`
- `c:\Users\DeepanshuAggarwal\jarvis\repos\pipeline-common\vars\compile.groovy`
- `c:\Users\DeepanshuAggarwal\jarvis\repos\pipeline-common\vars\utils.groovy`
- `c:\Users\DeepanshuAggarwal\jarvis\repos\pipeline-common\vars\log.groovy`
- `c:\Users\DeepanshuAggarwal\jarvis\repos\pipeline-common\vars\orbit.groovy`
- `c:\Users\DeepanshuAggarwal\jarvis\repos\pipeline-common\vars\notify.groovy`
- `c:\Users\DeepanshuAggarwal\jarvis\repos\pipeline-common\vars\rethrow.groovy`
- `c:\Users\DeepanshuAggarwal\jarvis\repos\pipeline-common\vars\skipStage.groovy`
- `c:\Users\DeepanshuAggarwal\jarvis\repos\pipeline-common\vars\global.groovy`
- `c:\Users\DeepanshuAggarwal\jarvis\repos\pipeline-common\vars\buildnode.groovy` (deprecated — do not adopt)
