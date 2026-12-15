# PDSBUIL-3573 - Remove the Jira defect-tracking integration from Radar (UI, backend, and Jenkins pipeline)

**Jira:** [PDSBUIL-3573](https://enterprisetools.atlassian.net/browse/PDSBUIL-3573) | Status: **Ready for Testing** | Updated: 2026-06-01T16:24:30.865-0400 | Refreshed: 2026-06-09T12:40:49Z

## Purpose
Strip out the now-unused Jira bug-tracking integration that Radar used to surface "open defects" against a build. Jira recently migrated to a new cloud instance and the team decided that rather than re-point the integration, the feature should be removed entirely. The PRs delete the Defects tab in the Radar UI, the corresponding redux slice/epic/types, the `OpenDefects` field flowing through the backend's `BuildsForComponent` table model, and the three `BugTracking*` fields that `pipeline-common`'s `radar.groovy` step used to push into the build record at queue time.

## Issue / Core problem
Quoting the Jira description: "After the enterprise Jira migration to the cloud instance, we should update our Jira integration to point to this new instance. Investigate actual usage, and based on usage, we will either resolve the integration with Jira or remove it as obsolete." The investigation evidently concluded "remove as obsolete" - every PR in this ticket is a deletion, with no replacement plumbing added.

## Requirements (what "done" means)
- The Radar UI no longer renders a Defects tab or any "Open defects" KPI on a build view (evidenced by deletions in `radar-client/src/routes/Build/index.tsx` and the whole `src/routes/Build/Defects/` tree).
- Build records sent to Radar by Jenkins no longer carry `BugTrackingComponents` / `BugTrackingProjectName` / `BugTrackingProjectVersion` (evidenced by `pipeline-common-737.diff` lines 22-24 deletions in `vars/radar.groovy`).
- The `OpenDefects` count is no longer projected in the per-component builds-list payload returned to the UI (evidenced by `radar-backend-886.diff` / `887.diff` deletions in `BuildsForComponentTableTools.cs` and `MappedHighLevelBuildReportsForComponent.cs`).
- Other repos' `.orbit/standard.groovy` files that still set `BugTracking*` env vars should be inventoried and cleaned up (radar-client's own is done in PR #702; others are not in scope of this ticket but become latent dead code).
- Any Confluence / internal documentation that references the Defects tab or "Open defects" KPI should be updated or retired.
- (inferred from PRs) No new endpoint or DB migration replaces the removed Jira fetch path - this is a true removal, not a rewrite.
- (inferred from PRs) Tests covering the deleted code are removed in lockstep so the suite still passes.

## What dev changed - per PR

### PR #737 [pipeline-common]: "[PDSBUIL-3573] Removed jira integration"
**Files touched:**
- `vars/git.groovy` - **doc-only**, no runtime effect. The sample-usage Groovydoc example branch was changed from `jira/BAAS-480` to `main` (diff line 9). Ignore for testing.
- `vars/radar.groovy` - removed three lines from the payload built in the `radar()` step that posts a build record to Radar: `BugTrackingComponents`, `BugTrackingProjectName`, `BugTrackingProjectVersion` (diff lines 22-24). Those env vars were set per-job in each repo's `.orbit/standard.groovy`.

**In plain English:** Stops every Jenkins build that uses the shared `radar()` step from telling Radar which Jira project/version/components the build was associated with - the receiving side no longer reads them (inferred, not directly verifiable from these diffs because the radar-backend ingest model isn't in this PR set).

### PR #886 [radar-backend]: "[PDSBUIL-3573] Removed jira defect count from builds list"
**Files touched:**
- `RadarBackend/Libraries/impl/BuildsForComponentTableTools.cs` - dropped `OpenDefects = row.OpenDefects,` from the `Format(...)` projection (diff line 9). Net effect: the per-component builds table no longer carries that column out to callers.
- `RadarBackend/Models/Local/Build/MappedHighLevelBuildReportsForComponent.cs` - removed the `public int? OpenDefects { get; set; }` property from the DTO (diff line 21).

**In plain English:** Removes the `OpenDefects` column from the model and the row-mapping that the per-component builds-list endpoint returns. Anything still asking the API for this field gets no value back. **Deploy coupling**: this PR must be deployed in coordination with radar-client PR #702 - if the new UI is loaded against a backend that still returns `OpenDefects`, TS silently drops the extra field (benign); if the old UI is loaded against a backend that no longer returns it, the UI is reading a now-undefined field through the deleted slice (also benign, but worth verifying in the rollout-order QA step).

### PR #887 [radar-backend]: "[PDSBUIL-3573] Removed jira defect count from builds list"
**Files touched:**
- Identical diff to PR #886 - same two files, same exact hunks.

**In plain English:** Byte-identical duplicate of PR #886. Both are listed as `merged` in the ticket's PR set. The second to be rebased and merged would have come in as an effective no-op (Git resolves the second diff to empty once the first is applied). This is a PR-hygiene smell, not a defect - flagged in "Questions for the dev" so QA confirms one of them wasn't actually intended for a different release branch or hotfix line.

### PR #702 [radar-client]: "[PDSBUIL-3573] Removed the jira integration"
**Files touched:**
- `.orbit/standard.groovy` - removed the block (diff lines 9-14) that, when `BUILDVERSION` matched `\d+\.\d+\.\d+`, set `env.BugTrackingProjectName = "PDS_Build"`, `env.BugTrackingProjectVersion = env.BUILDVERSION + " (Radar)"`, `env.BugTrackingComponents = "Radar UI"`. Pairs with the `radar.groovy` change in PR #737.
- `src/redux/epics/build/fetchDefectsEpic.ts` and `.test.ts` - deleted entirely (diff lines 53-74 and 19-52). This was the redux-observable epic that called `GET Jira/GetDefectsByBuildRecordID?BuildRecordId=...`.
- `src/redux/epics/build/index.ts` and `loadAllDataEpics.ts` (+ `.test.ts`) - removed the registration of `fetchDefectsEpic` and the conditional `FETCH_BUILD_DEFECTS` dispatch that fired when `state.build.report.data.OpenDefects !== null` (diff lines 75-94 and 129-151).
- `src/redux/slices/build/index.ts` (+ `.test.ts`) - removed the `defects` Fetch slice state, the three reducer cases (`FETCH_BUILD_DEFECTS` / `_FULFILLED` / `_REJECTED`), and the action exports (reducer cases around diff lines 282-296, action exports around 300-309); also removed `OpenDefects`, `OpenProductDefects`, `OpenProjectDefects` from `initialState` (diff lines 153-235 and 237-309).
- `src/redux/slices/build/types.ts` - removed the `Defect` type (diff lines 322-336), removed `OpenProductDefects` / `OpenProjectDefects` from `BuildRecord` (diff lines 344-345), and removed `OpenDefects` from `Build` (diff line 353). **Note**: `BugTrackingComponents`, `BugTrackingProjectName`, `BugTrackingProjectVersion` are NOT removed from `BuildRecord` - see Cross-check edges below.
- `src/routes/Build/Defects/*` - deleted the entire folder: `NoDefects.tsx`, `Summary.tsx`, `Table.tsx`, `index.tsx`, `index.test.ts`, and the snapshot file (diff lines 357-563).
- `src/routes/Build/index.tsx` and `index.test.ts` - removed the `<HashRoute title="Defects">â€¦<Defects /></HashRoute>` block (diff lines 599-605, which also dropped the `subtitle={state => state.build.report.data.OpenDefects ?? ''}` and `item='defect'` props) and its test (diff lines 563-608). Pages that used `#defects` will now fall through to whatever the router does with unknown hashes.
- `src/test/mocks/build.ts`, `src/test/network/build.ts` - removed `mock_defects`, the `Defect` import, the `Jira/GetDefectsByBuildRecordID` MSW handler, and the `OpenDefects` fields from `mock_build` / `mock_empty_build` / `mock_build_record` / `mock_empty_build_record` (diff lines 609-694).

**In plain English:** Deletes the whole Defects tab from the Radar build-detail view and rips out every redux/epic/type/test/mocks shred that referenced Jira defects.

## What LLM (me) thinks - assessment
Verdict: **minor gap (specify)** - the removal is correct as far as the diffs go, but there are a few loose threads.

- `pipeline-common-737.diff` lines 18-27: removing the three `BugTracking*` fields from the payload posted by `vars/radar.groovy` is consistent with the backend no longer needing them - but the diffs do NOT show the Radar ingest model. The C# default JSON binders (Newtonsoft.Json and System.Text.Json) silently ignore unknown JSON properties unless explicitly configured to reject them, so unless the backend is configured with strict binding (`MissingMemberHandling=Error` or System.Text.Json with `JsonSerializerOptions { ... UnmappedMemberHandling = JsonUnmappedMemberHandling.Disallow }`), stale Jenkinsfiles still sending `BugTracking*` will be tolerated. The narrow concern is: **verify the backend isn't configured with strict binding**. Default behavior is safe.
- `radar-client-702.diff` lines 599-605: removed the `<HashRoute title="Defects">` entry but the diff doesn't show a redirect or fallback added. If a user has the URL `â€¦/Build/<id>#defects` bookmarked, the diff doesn't reveal what they'll see. Probably benign - covered by the QA test plan, no need to ask the dev.
- `radar-client-702.diff` lines 237-309: removing the `defects` slice + reducer + action exports is clean - nothing in this PR's remaining files still imports `FETCH_BUILD_DEFECTS*` (the diff also strips the imports in `loadAllDataEpics.ts` and `index.test.ts`). Reassuringly, any leftover reference to `state.build.report.data.OpenDefects` after this PR merges would be a TS compile error because `OpenDefects` is removed from the `Build` type (line 353) - so the type system catches any missed deletions.
- `radar-backend-886.diff` and `887.diff`: byte-identical. Per the ticket's PR set, both are listed as merged. Whichever was rebased second merged as a no-op against the same lines. Not a defect, but a process smell - flagged in "Questions for the dev".
- Backend diff for PRs #886/#887 only removes the column from `MappedHighLevelBuildReportsForComponent`; the unchanged `Format(VHighLevelBuildReâ€¦` signature on line 5 indicates the SOURCE row type still has an `OpenDefects` accessor (`row.OpenDefects` was being read pre-change). What the underlying SQL view or table looks like is NOT verifiable from these diffs - this is a reasonable inference, not a fact about the DB.
- The radar-backend diffs only drop `OpenDefects` from the `MappedHighLevelBuildReportsForComponent` DTO. The `/Build/Report` endpoint payload that feeds `state.build.report.data` in the UI is NOT in these diffs, so if that endpoint's response model still returns `OpenDefects`, the field arrives at the client and is silently dropped by TS (benign, but extra payload bandwidth and a likely cleanup follow-up).

## Cross-check (security / errors / tests / edges)
- **Security**: No concern found. No new credentials, no widened IAM, no new endpoints. Removing the `Jira/GetDefectsByBuildRecordID` HTTP call (radar-client-702.diff line 691 - removed from `src/test/network/build.ts`) shrinks attack surface marginally. The corresponding backend controller is NOT removed in any of these PRs - flagged as a dev question and a QA test step.
- **Error handling**: One swallowed-by-removal path - the deleted `loadAllDataEpics.ts` block used to conditionally dispatch the defects fetch only when `state.build.report.data.OpenDefects !== null`. Since `OpenDefects` is now stripped from `Build` type, no code can re-trigger the fetch. Clean. Backend has no error-handling change to evaluate - it's pure field deletion.
- **Tests**: Tests were deleted (`fetchDefectsEpic.test.ts` whole file, `index.test.ts` for Defects whole file, the `FETCH_BUILD_DEFECTS*` cases in `slices/build/index.test.ts`) commensurate with the production code. No new tests added, which is appropriate for a pure deletion - there is nothing to assert except "the page is gone." The `Build/index.test.ts` test "should display empty build defects" was removed; nothing replaces it but nothing should. **Gap**: no test was added to verify the `radar()` Groovy step's payload no longer contains `OpenDefects` / `BugTracking*` - this would be a one-line Spock assertion under `PipelineCommonSpock`.
- **Edge cases**:
  - **Orphan type members in `BuildRecord`**: `BugTrackingComponents`, `BugTrackingProjectName`, `BugTrackingProjectVersion` remain on the TypeScript `BuildRecord` type after this PR. The deleted `Defects/Summary.tsx` (diff lines 388-392) was the only consumer of these three fields. The backend may still populate them in API responses (not verifiable from these diffs). These are dead type members worth a follow-up cleanup PR.
  - Backwards compat with stale Jenkinsfiles still sending `BugTracking*` env vars (see "What LLM thinks" bullet 1).
  - Bookmarked `#defects` deep-links - covered by QA test step 2.
  - **DB column lifecycle**: no migration in this PR set drops the underlying DB column behind `VHighLevelBuildReports`, nor the `BugTracking*` columns from the build-record table. If the view is a SQL view, that's fine; if it's a materialized table, dev may have a follow-up migration not in this ticket.
  - **Cross-repo consistency between sender and receiver**: `vars/radar.groovy` (sender) is in this PR set; the radar-backend ingest model that consumes the build-record payload is NOT. The plain-English claim that "the receiving side no longer needs them" is inferred, not verified.
  - **Deployment-order coupling**: see PR #886 plain-English note above - rollout ordering between radar-backend (#886/#887) and radar-client (#702) matters for transient UX during deploy.

## Questions for the dev
- PRs #886 and #887 (`radar-backend`) are byte-identical. Was one of them intended for a different branch (release branch, hotfix line) and accidentally merged to the same target, or were both intentionally merged to the same branch with the second a no-op? If they were not branch-divergent, one can be reverted as housekeeping.
- After removing `BugTracking*` fields from the `radar()` payload (`vars/radar.groovy` lines 22-24), how does the Radar backend's POST `/Build` (or equivalent) handler treat a payload that *still* contains those keys from a not-yet-updated repo's `.orbit/standard.groovy`? Specifically: is the deserializer left at default (silently ignores unknown fields) or configured to reject them?
- Is there a companion PR (not in this ticket's PR list) that removes the `Jira/GetDefectsByBuildRecordID` controller/route in radar-backend? PR #702 removes the only caller but the backend diffs don't show the route being deleted - is the endpoint orphaned, or in a follow-up ticket?
- Is there a DB migration in this release (or planned) to drop the `OpenDefects` column from the underlying tables/view behind `VHighLevelBuildReports`, and to drop the `BugTrackingProjectName/Version/Components` columns from the build-record table? Or are those columns permanently dead?
- What is the intended deployment order: must radar-backend (#886/#887) ship strictly before, after, or simultaneously with radar-client (#702)? Is there a feature flag bridging the gap?
- Are there any Jira webhooks, scheduled jobs, or service-account Jira API tokens in Vault that can now be retired? The credentials cleanup is not in any of these PRs.
- Does the new cloud Jira instance still receive any traffic from Radar/Orbit for OTHER purposes (release-notes automation, OpsGenie alerting, etc.), or is this PR set the final cut?

## What QA should test - concrete plan
1. On a Radar QA instance, open any existing build detail page (`â€¦/Build/<id>`). Confirm there is **no** "Defects" tab in the side navigation and no "Open defects" cell anywhere on the page.
2. Manually visit `â€¦/Build/<id>#defects`. Record what happens (blank panel, redirect, error). File a follow-up if behavior is user-hostile.
3. In Chrome DevTools Network tab on a build detail page, confirm `Jira/GetDefectsByBuildRecordID?BuildRecordId=â€¦` is **never** requested. Previously this fired conditional on `OpenDefects !== null`.
4. Trigger a build from a repo whose `.orbit/standard.groovy` already removed the `BugTracking*` env block (e.g. radar-client itself post-merge). In the build console search for `BugTrackingProjectName`. Confirm it is absent from the JSON payload posted to Radar.
5. Trigger a build from a repo whose `.orbit/standard.groovy` still sets `BugTrackingProjectName` / `BugTrackingProjectVersion` / `BugTrackingComponents` (find one via `git grep BugTrackingProjectName` across `repos/`). Verify the build still succeeds end-to-end and the resulting Radar build record is created without errors - this validates the backend's tolerance of stale senders. Capture the response status from the queue/create call.
6. Call the per-component builds-list endpoint used by the UI's component page (route via `RadarBackend/Libraries/impl/BuildsForComponentTableTools.cs`). Confirm response JSON does **not** contain an `OpenDefects` key on any row.
7. Run the Radar UI vitest suite (`yarn test` in `repos/radar-client/`) - verify no orphaned references to `Defect`, `defects`, `FETCH_BUILD_DEFECTS*`, or `Jira/GetDefectsâ€¦`. Grep the working tree for `OpenDefects` to confirm zero remaining references; the TS compiler would fail the build if any slipped through, so this is mostly confirmation.
8. Run the `radar-backend` test suite - confirm `RadarTests` has no remaining references to `OpenDefects` in `MappedHighLevelBuildReportsForComponent` assertions.
9. **Deployment-order check**: simulate the upgrade path. Deploy radar-backend with `OpenDefects` removed BEFORE radar-client UI update - load the (still-old) UI and visit a build page, confirm the Defects tab gracefully handles the now-missing field (no JS error, no infinite spinner). Then reverse: deploy new UI against an old backend that still returns `OpenDefects` - confirm the new UI ignores the extra field with no console warnings.
10. **DB / SQL-view side-effects**: inspect the `VHighLevelBuildReports` definition on the QA Radar DB (e.g. `SELECT definition FROM sys.sql_modules WHERE object_id = OBJECT_ID('VHighLevelBuildReports')`). Confirm whether `OpenDefects` is still computed there and, critically, whether it sources from a Jira-backed table that may now error on query. If so, file follow-up.
11. **Build-record POST**: after PR #737 merges to pipeline-common, trigger any Orbit build that uses `radar()` (e.g. `ProTeTo/Generic_Tests/RadarValidation`). Inspect the Radar `/Build` POST payload in the Jenkins console (look for the JSON body near `radar()` step output) and confirm absence of `BugTrackingProjectName`. Then query Radar DB/API for that build record - confirm it exists and the `BugTracking*` columns (if still in schema) are NULL/empty without error.
12. **Cross-repo grep for orphans**: run `git grep -n 'BugTrackingProjectName\|BugTrackingProjectVersion\|BugTrackingComponents'` across every `repos/*` and report matches in repo-local `.orbit/standard.groovy` or Jenkinsfiles. Each match is a candidate cleanup PR; capture the list as a follow-up.
13. **Snapshot tests in radar-client**: run `yarn test -u` in `repos/radar-client/` to regenerate snapshots and visually diff that NO build-page snapshot still embeds a "Defects" header/tab/link. Any snapshot still rendering "Defects" indicates a missed deletion.
14. **Storybook check** (if Radar UI has one): open Storybook for radar-client and confirm no story for a `Defects` component remains - any orphan story would build-fail or render a broken page.
15. **Jira controller still-present check**: hit `GET /api/Jira/GetDefectsByBuildRecordID?BuildRecordId=1` against the QA backend - is the controller route gone, or still present and just unused? If still present, confirm it doesn't 500 and doesn't expose any leftover Jira credentials in error responses.
16. **Manual viewport sanity**: inspect the Radar build-detail page side-navigation at 2-3 viewport widths (mobile, tablet, desktop) to confirm no empty gap or misaligned nav remains where the Defects tab used to sit.
17. **Manual component page click-through**: click through the "last 5 builds" on a component page in QA Radar UI to confirm no row renders "undefined" or "-" in a column that used to be Open Defects.
18. **Live Jenkins console scan**: trigger a build via the Jenkins UI (not just the API) for a known-good job and watch the live console for any WARN/ERROR lines mentioning BugTracking or Jira that might indicate stale code paths firing.
19. **HAR-export `jira` grep**: clear browser cache, load a build page, export the DevTools Network HAR, grep for `jira` (case-insensitive) - confirm zero matches.
20. Smoke-test BomLifecycle and Radar Validation jobs against a freshly built version to confirm no upstream payload contract was silently broken.

Jenkins jobs to consider: **Radar UI Smoke** (`ProTeTo/Generic_Tests/RadarUiSmoke`), **Radar Validation** (`ProTeTo/Generic_Tests/RadarValidation`), **pipeline-common Spock tests** (`ProTeTo/GeneralTesting/PipelineCommonSpock`), **NPS_Tests** (covers `vars/radar.groovy`), and **BOM Lifecycle** (transitively exercises build-record creation).

## Questions for QA (you / Deepanshu)
- Does an existing Jenkins job assert specific fields in the JSON posted by `vars/radar.groovy` to the Radar `/Build` endpoint? If not, the `BugTracking*` removal in PR #737 has no automated coverage and the right way to add it would be a Spock test under PipelineCommonSpock.
- Is there a Radar API contract test that pins the shape of the per-component builds-list response (i.e. that would fail when `OpenDefects` disappears)? If not, do we want one before sign-off, or is UI smoke sufficient?
- Does the QA testing doc already enumerate a "Jira-integration removed" item under the 4.19.0 acceptance criteria, or should I add one?
- Is there a dedicated Radar UI deep-link / hash-route test in the existing suite we can extend, or do we need a fresh Playwright/Cypress case for the `#defects` 404-ish behavior?
- Does the QA Radar instance share a Jira backend with PROD - i.e., if we test the removal on QA, are we still indirectly hitting the old Jira instance for any leftover code path?
- Is there an OpenAPI/Swagger contract file for the radar-backend API that should be regenerated and diffed as part of this validation (to catch removed-field-but-still-documented drift)?
- Do any downstream consumers (BomLifecycle dashboards, internal reporting jobs, Grafana panels) read `OpenDefects` from the Radar API? If so, those need a smoke-check too - is there an inventory anywhere?

## Learning notes for QA
The Defects feature lived at three layers that this ticket all touches. (1) **`pipeline-common/vars/radar.groovy`** is the shared Jenkins step that every Orbit-managed build calls at queue time to register a build record with Radar. It runs from each repo's `.orbit/standard.groovy` (or per-repo Jenkinsfile) via the standard "load shared lib (via `@Library('pipeline-common@<ref>')` at the top of a Jenkinsfile) â†’ call `radar()`" path that the pipeline-common library exposes (see `.claude/knowledge/groovy-vars.md`). The `@Library` annotation pins a specific ref - this matters here because older repos still pinned to a `pipeline-common` ref that pre-dates PR #737 will continue sending `BugTracking*` until they bump the pin; consumers that use a floating ref (`@main`) pick it up automatically on next build. The three `BugTracking*` env vars were set per-repo - radar-client's own `.orbit/standard.groovy` (now also stripped) was one such caller. (2) **`radar-backend`** persisted those values on the build record and produced a per-component view that included `OpenDefects`; `BuildsForComponentTableTools.Format(...)` is the DI-registered formatter that maps a row sourced from `VHighLevelBuildReports` into the DTO returned to the UI. (3) **`radar-client`** consumed that DTO and rendered a tab using a Redux Toolkit slice + redux-observable epic pair (`fetchDefectsEpic` â†’ `FETCH_BUILD_DEFECTS_*` actions â†’ `defects` slice state). The Defects tab was registered as a `HashRoute` under `routes/Build/index.tsx` so it appeared as `â€¦/Build/<id>#defects`.

**Operational rollout**: Orbit does not appear to use feature flags to bridge backend/UI deploys for this kind of change (none referenced in any of these diffs). The default mode is "deploy backend and UI close together," tolerating brief window where one side is ahead. For pure-deletion changes like this, ordering tends to matter less because JSON deserializers on both sides ignore unknown fields by default (TS on the client; default System.Text.Json on the server unless configured otherwise). Dead DB columns in Radar appear to linger across releases - dropping them is typically a separate housekeeping ticket, not bundled with the consuming-code removal.

Operationally this matters because the Jira-defect-count was historically how dev teams using Radar saw their open bug count at a glance per build - it was the only place in the Orbit UI that pulled live Jira data. Removing it means Radar is now fully self-contained for build-status data; no more cross-system call on every build-detail page-load. That removes a class of "Radar slow because Jira is slow" failure modes (worth checking `.claude/knowledge/failure-modes.md` for any entries that referenced Jira latency from Radar - they're now stale). The change does not touch NPS, CDA, ProTeTo job templates, or the build-node fleet - it's confined to the Radar UI/API and to one field in the build-record creation payload that goes into the standard Jenkins â†’ Radar path.

## Progress

_Last refreshed: 2026-06-09T12:40:49Z_

**Current state:**
- Jira status: **Ready for Testing**
- Risk (deep-review): **med**
- Correctness verdict: draft has minor issues
- Completeness verdict: usable but gappy
- Outstanding Questions for dev: **7**
- Outstanding Questions for QA: **7**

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
2. **Adversarial correctness reviewer** independently re-read the diffs and flagged 2 factual issues / 1 hallucinated citation / 3 weak verdicts / 3 missing concerns.
3. **Adversarial completeness reviewer** flagged 2 missing requirements / 3 weak PR summaries / 7 missing test steps / 5 missing dev-questions / 4 missing QA-questions.

Final verdicts:
- Correctness reviewer: draft has minor issues
- Completeness reviewer: usable but gappy




