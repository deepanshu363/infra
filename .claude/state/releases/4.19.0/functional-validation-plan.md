# Orbit 4.19.0 — Functional Validation Master Plan

State dir: `.claude/state/releases/4.19.0/`
Generated: 2026-06-10
Source inputs: discovery.json, plan.json, deep-review writeups (14/14), `.claude/knowledge/test-suite-jobs.md`, `.claude/knowledge/build-node-labels.md`

---

## 1. TL;DR

- **52 functional test cases** drafted across **13 tickets with code** (PDSBUIL-3293 ... 3663). Ticket PDSBUIL-3416 has no diff and is MANUAL-only.
- **Wall-clock validation budget: ~28 hours of operator attention** (1,680 minutes). Highest cost concentrated in 4 provisioning tickets: PDSBUIL-3612 (240m), 3515 (240m), 3605 (240m), 3293 (240m).
- **Execution mix:**
  - **JENKINS-only**: 6 cases — fire a job, read result. No follow-up reads. (~80m total)
  - **RADAR-only**: 5 cases — direct REST/MCP reads or POSTs against Radar QA. (~50m)
  - **HYBRID**: 23 cases — fire a job, then assert via Radar/SSH/GCP. Bulk of the work. (~960m)
  - **MANUAL**: 18 cases — eyes-on, SSH, browser DevTools, ansible-vault, GCP console. (~590m)
- **6 HIGH-risk tickets driving the plan**: 3462, 3605, 3612, 3627, 3632, 3663 (3 of these have NO PRs — manual scope confirm required first).
- **Hard blocker to clear before any provisioning case runs**: PDSBUIL-3663 (Proteto provisioning broken in QA). If still red, kill cases under 3515, 3605, 3612, 3627, 3632, 3416, 3462 happy-paths and run them later.
- **Deploy-order constraints already known** (must be obeyed when firing Jenkins jobs):
  - 3515 PR #367 (template_name label) must deploy BEFORE 3612 PR #197 (multi-template /image/all).
  - 3605 backend migration `ServerVmNameIsNotNull` will fail if any `Servers.VMName` row is null — pre-check before firing the migrate job.
  - 3573 backend (`#886/#887`) and client (`#702`) require lenient JSON deserializer; backend MUST deploy before pipeline-common bump or vice-versa — confirm with dev.
  - 3293 PermissionsReset migration — must verify it doesn't lock the root admin out on QA snapshot before applying to PROD-shaped DB.

---

## 2. Phase 1 — Quick Wins (JENKINS-only, no setup)

Fire-and-forget Jenkins jobs whose pass/fail tells you the change works. Run these first in parallel. ~80 minutes of wall-clock, mostly waiting on builds.

| # | Ticket | Case | Job |
|---|---|---|---|
| 1 | 3357 | `mincov-uniform-enforcement-clover-regression` | filtered set of clover callers — only after mincov sweep |
| 2 | 3515 | `edge-pipeline-common-checkoutBuildSHA-global-regression` | `ProTeTo/GeneralTesting/PipelineCommonSpock` then `PreReleaseSpotChek` (both with `PIPELINE_COMMON_VERSION=development`) |
| 3 | 3531 | `cadence-persistence-properties-overwrite-footgun` | `ADMIN/removeIdleNodes` (manual trigger, then wait 5h for timer) |
| 4 | 3531 | `no-build-nodes-attached-regression` | `ADMIN/removeIdleNodes` (zero-agent precondition) |
| 5 | 3531 | `sibling-uploadConsoleTextToArtifactory-still-loads` | `ADMIN/uploadConsoleTextToArtifactory` |
| 6 | 3504 | `radar-ui-smoke-regression-guard` | `ProTeTo/Generic_Tests/RadarUiSmoke` |

These are the cheapest signals — start them first, let them bake while you prep the rest.

---

## 3. Phase 2 — Radar Assertions (post-build reads to confirm state)

Direct Radar REST/MCP reads. No Jenkins needed. ~50 minutes total. Use the `radar-qa` MCP wherever possible (faster than crafting curl + auth).

| # | Ticket | Case | Endpoint(s) |
|---|---|---|---|
| 1 | 3416 | `radar-instance-reachability-smoke` | `GET /health` + one authenticated low-cost read on the new Radar URL |
| 2 | 3504 | `disable-nonexistent-product-returns-404` | `POST /api/product/disable` with bogus ProductId |
| 3 | 3504 | `unauthorized-user-blocked-at-backend` | `POST /api/product/disable` with unprivileged JWT |
| 4 | 3573 | `per-component-builds-api-no-OpenDefects-field` | `GET /v1/api/BuildRecord/GetBuildsForComponent` |
| 5 | 3573 | `jira-controller-orphan-and-no-credential-leak` | `GET /api/Jira/GetDefectsByBuildRecordID?BuildRecordId=1` (expect 404) |
| 6 | 3605 | `deleted-ip-pool-endpoints-return-404` | `GET /v1/api/Provisioning/UnassignedIPs` + `POST /v1/api/Provisioning/RemoveIpFromServer` (both expect 404) |
| 7 | 3612 | `multi-template-name-grouping-and-prod-snapshot-filter` | `/image/all` via radar-proxy on QA AND prod (prod = read-only) |

---

## 4. Phase 3 — Hybrid (fire-then-assert)

Bulk of the plan — trigger a Jenkins job, then read Radar / SSH / gcloud to confirm the state mutation actually landed. ~960 minutes total. Group by provisioner-dependent (gated by 3663 resolution) vs. independent.

### 4a. Independent of provisioning (can run anytime)
| # | Ticket | Case | Wall-clock |
|---|---|---|---|
| 1 | 3293 | `ldap-login-persists-user-and-mints-token` | 30m |
| 2 | 3293 | `sso-callback-prod-forced-signup-vs-qa-honors-flag` | 60m |
| 3 | 3293 | `buildrecord-without-jira-fields-still-works` | 30m |
| 4 | 3293 | `migrations-clean-apply-and-permissions-reset-non-destructive` | 60m |
| 5 | 3357 | `radar-backend-cobertura-ci-happy-path` | 30m |
| 6 | 3357 | `groovy-formula-vs-uploader-formula-numeric-drift` | 30m |
| 7 | 3504 | `happy-path-disable-product-end-to-end` | 30m |
| 8 | 3531 | `happy-path-reap-stale-offline-agent` | 30m |
| 9 | 3531 | `threshold-boundary-59-vs-61-minutes` | 45m |
| 10 | 3561 | `happy-path-radar-backend-log-reaches-gcp-as-structured-json` | 25m |
| 11 | 3561 | `negative-unauthenticated-request-does-not-crash-log-pipeline` | 20m |
| 12 | 3561 | `edge-iradarexception-severity-and-status-matrix` | 30m |
| 13 | 3561 | `regression-bom-graph-endpoint-survives-bomrepo-exception-bubble` | 25m |
| 14 | 3573 | `radar-step-payload-no-BugTracking-fields` | 30m |
| 15 | 3573 | `backend-tolerates-stale-jenkinsfile-sending-BugTracking` | 30m |

### 4b. Provisioning-dependent (gated by PDSBUIL-3663 being green)
| # | Ticket | Case | Wall-clock |
|---|---|---|---|
| 16 | 3416 | `radar-instance-connected-to-jenkins-fleet` | 30m |
| 17 | 3504 | `disable-cascades-or-doesnt-to-server-teardown` | 30m |
| 18 | 3515 | `happy-path-end-to-end-template-bake-and-provision` | 90m |
| 19 | 3605 | `provision-vm-gcp-assigns-ip-radar-persists` | 60m |
| 20 | 3605 | `request-id-round-trips-radar-to-provisioner-logs` | 45m |
| 21 | 3605 | `provision-active-false-no-configure-enqueued` | 60m |
| 22 | 3605 | `ssh-retry-honors-new-SshDelaySeconds-setting` | 60m |
| 23 | 3612 | `qa-end-to-end-provision-configure-destroy` | 60m |
| 24 | 3612 | `configure-error-path-uses-correct-message-and-radar-receives-it` | 45m |
| 25 | 3627 | `happy-path-provision-jenkins-master-and-pull-pypeline` | 45m |
| 26 | 3627 | `negative-empty-token-yields-deterministic-failure` | 45m |
| 27 | 3627 | `edge-provisioner-build-with-authenticated-docker-login` | 30m |
| 28 | 3627 | `edge-go-vs-dotnet-payload-key-parity` (skip if only one in-flight) | 30m |
| 29 | 3632 | `fresh-jenkins-vm-runs-as-new-sa` | 45m |
| 30 | 3632 | `clear-wipes-template-inherited-sas` | 30m |
| 31 | 3632 | `regression-jenkins-master-functional-under-narrow-sa` | 45m |

---

## 5. Phase 4 — MANUAL (human-only, schedule explicitly)

Eyes-on items: SSH/journal grep, browser DevTools, ansible-vault decrypt, GCP IAM mutations, scope-confirm conversations with assignees. ~590 minutes. **Deepanshu must batch these into dedicated focused blocks; do not interleave with passive Jenkins waits.**

| # | Ticket | Case | Why MANUAL | Wall-clock |
|---|---|---|---|---|
| 1 | 3293 | `backend-boots-with-current-appsettings-and-fails-fast-on-missing-key` | requires intentional appsettings.json mutation + container restart | 60m |
| 2 | 3357 | `uploader-opencover-dispatch-nilpanic` | local go build + run; not a Jenkins target | 30m |
| 3 | 3357 | `mincov-flag-type-widening-regression-sweep` | GHE search-API enumeration across orgs | 60m |
| 4 | 3416 | `confirm-work-scope-with-assignee` | **DO THIS FIRST** — ticket has no PR; talk to assignee | 15m |
| 5 | 3416 | `radar-tls-and-auth-rejection` | TLS probe + cert inspection | 15m |
| 6 | 3462 | `confirm-work-scope-with-assignee` (implicit — same as 3416 pattern) | **DO THIS FIRST** — no PR | 15m |
| 7 | 3462 | `reverse-proxy-fronts-jenkins-qa-happy-path` | DNS + openssl + browser whoami | 20m |
| 8 | 3462 | `tls-cert-renewal-and-non-sni-clients` | openssl probes + ask dev about cert-manager | 20m |
| 9 | 3462 | `websocket-and-long-poll-paths` | browser DevTools + long-running build console watch | 30m |
| 10 | 3462 | `old-proxy-decommissioned-no-stale-routing` | curl --resolve + grep configs | 15m |
| 11 | 3504 | `ef-migration-applies-idempotently` | DB snapshot + re-apply test | 30m |
| 12 | 3515 | `manual-secret-hygiene-and-provisioner-acceptance` | SSH build-node + GCP image-family check + run configure.py | 60m |
| 13 | 3561 | `edge-provisioner-container-app-label-not-empty` | SSH provisioner VM + docker inspect + GCP Logs query | 20m |
| 14 | 3573 | `defects-deeplink-hash-route-graceful` | browser test of #defects hash | 10m |
| 15 | 3573 | `ui-defects-tab-gone-on-build-detail` | browser visual sweep + DevTools Network | 15m |
| 16 | 3612 | `credential-env-binding-swap-check` | ansible-vault decrypt + LDAP login probe | 30m |
| 17 | 3612 | `authentication-middleware-blocks-unauth-and-allows-auth` | SSH provisioner host + curl | 20m |
| 18 | 3612 | `gcp-ops-agent-and-log-severity-mapping-on-new-jenkins-master` | SSH + gcloud logging read | 30m |
| 19 | 3612 | `uninstall-old-provisioner-idempotency-and-blast-radius` | sacrificial VM + double-run script | 60m |
| 20 | 3627 | `edge-no-plaintext-token-in-provisioner-logs` | journalctl + grep + Jenkins console scan | 30m |
| 21 | 3632 | `provisioner-required-binding-fails-without-env-var` | SSH + edit env + restart unit | 20m |
| 22 | 3632 | `radar-cannot-actas-jenkins-sa-rejection` | gcloud IAM mutate + restore | 30m |

---

## 6. Per-ticket Matrix

| Ticket | Change Class | # Cases | Wall-clock | Execution Mix (J / R / H / M) | Risk |
|---|---|---|---|---|---|
| PDSBUIL-3293 | mixed (auth refactor + migrations) | 5 | 240m | 0 / 0 / 4 / 1 | HIGH |
| PDSBUIL-3357 | mixed (coverage toolchain) | 5 | 180m | 1 / 0 / 2 / 2 | MED |
| PDSBUIL-3416 | config-change (no PRs) | 4 | 45m | 0 / 1 / 1 / 2 | HIGH (no diff) |
| PDSBUIL-3462 | config-change (no PRs) | 5 | 45m | 0 / 1 / 0 / 4 | HIGH (no diff) |
| PDSBUIL-3504 | new-feature | 6 | 90m | 1 / 2 / 2 / 1 | MED |
| PDSBUIL-3515 | mixed (packer GCP migration) | 5 | 240m | 1 / 0 / 2 / 2 | HIGH |
| PDSBUIL-3531 | bugfix | 5 | 90m | 3 / 0 / 2 / 0 | LOW |
| PDSBUIL-3561 | mixed (structured logging) | 5 | 120m | 0 / 0 / 4 / 1 | MED |
| PDSBUIL-3573 | mixed (Jira removal) | 6 | 90m | 0 / 2 / 2 / 2 | MED |
| PDSBUIL-3605 | mixed (IP pool removal) | 5 | 240m | 0 / 1 / 4 / 0 | HIGH |
| PDSBUIL-3612 | mixed (provisioner rewrite) | 7 | 240m | 0 / 1 / 2 / 4 | HIGH |
| PDSBUIL-3627 | mixed (artifactory auth) | 5 | 180m | 0 / 0 / 4 / 1 | HIGH |
| PDSBUIL-3632 | mixed (per-env GCP SA) | 5 | 180m | 0 / 0 / 3 / 2 | HIGH |
| PDSBUIL-3663 | (provisioning fix — gating) | TBD | TBD | TBD | BLOCKER |
| **Totals** | | **52** (+3663 TBD) | **~1,680m** | **6 / 8 / 23 / 18** | |

J = JENKINS-only, R = RADAR-only, H = HYBRID, M = MANUAL.

---

## 7. Recommended Execution Order

Rank by (risk × cheap-first × unblocks-others). Fire in this sequence:

1. **PDSBUIL-3663 status check.** Talk to the on-call provisioner dev. If still broken, every provisioning-dependent case in Phase 4b is dead in the water. Resolve or note as blocker before continuing.
2. **PDSBUIL-3416 + 3462 scope-confirm (MANUAL #4, #6).** 15 min each, blocks knowing what to actually test. Do these conversations first thing.
3. **Phase 1 fire-and-forget** (Section 2). Start all 6 builds in parallel. Most take 5-15 min.
4. **Phase 2 Radar reads** (Section 3). Quick 404/200 sweep — knock out 7 cases in 50 min.
5. **PDSBUIL-3531 hybrid pair** (`happy-path-reap-stale-offline-agent`, `threshold-boundary-59-vs-61-minutes`). Lowest risk + smallest blast radius — proves the harness end-to-end. ~75m.
6. **PDSBUIL-3293 migration + login battery** (Phase 4a #1-4). 180m. High-risk auth + DB surface; do this with full attention.
7. **PDSBUIL-3561 logging battery** (Phase 4a #10-13). 100m. Independent of provisioning. Confirms ops-agent + new exception middleware before anyone trusts the new logs.
8. **PDSBUIL-3573 Jira-removal battery** (Phase 4a #14, #15 + Phase 4 MANUAL #14, #15). 85m. Cosmetic but high user-visibility; UI checks easy.
9. **PDSBUIL-3504 disable-product battery** (Phase 4a #7 + MANUAL #11). 60m. New-feature + EF migration — combine before provisioning chunk.
10. **PDSBUIL-3357 coverage battery** (Phase 4a #5, #6 + MANUAL #2, #3). 150m. Spans repos; mincov sweep (#3) may surface release blockers in other teams.
11. **PROVISIONING BLOCK — only if 3663 green.** Order strictly:
    - 3515 happy-path (#18, #12) → bakes the new image
    - 3612 happy-path (#23, #16, #17, #18, #19) → exercises new provisioner
    - 3632 (#29, #30, #31, #21, #22) → confirms SA attach works on top of new provisioner
    - 3627 (#25, #26, #27, #28, #20) → confirms artifactory creds reach VM
    - 3605 (#19, #20, #21, #22) → confirms IP path
    - 3416 and 3462 remaining hybrid/manual cases
12. **PDSBUIL-3293 backend-boots-with-current-appsettings** (Phase 5 MANUAL #1). Save for last — it intentionally crashes a backend container. Do not interleave.

---

## 8. Jenkins Job Inventory

Every Jenkins build this plan asks you to fire. All on `https://jenkins-qa.orbit.corp.entsec.com/`. Use `.claude/skills/jenkins-job/scripts/jenkins.ps1 build -Instance qa -Job <path> -Parameters @{...}`.

| Ticket | Job path | Params | Phase |
|---|---|---|---|
| 3293 | `/product/proteto/job/ProTeTo/job/Generic_Tests/job/AuthValidation/` | default (or SSO-specific child) | Hybrid |
| 3293 | `/product/proteto/job/ProTeTo/job/Generic_Tests/job/BomLifecycle/` | default, test product | Hybrid |
| 3357 | radar-backend standard build job | branch=4.19.0 commit, no extra params | Hybrid |
| 3357 | (filtered set — depends on mincov sweep output) | `-mincov=<existing>` per repo | Jenkins |
| 3504 | `/product/proteto/job/ProTeTo/job/Generic_Tests/job/RadarUiSmoke/` | default (radar-qa target) | Jenkins |
| 3515 | `/product/proteto/job/orbit-jenkins-master-legacy/job/ubuntu2404/` | `image_tag=qa-3515-smoke` | Hybrid |
| 3515 | `/product/proteto/job/orbit-jenkins-master-legacy/` (main Jenkinsfile) | default (runs on `packer_and_gcloud` agent) | Hybrid |
| 3515 | `/product/proteto/job/ProTeTo/job/Generic_Tests/job/JenkinsServerProvisioning/` | `family=orbit-jenkins-server` | Hybrid |
| 3515 | `/product/proteto/job/ProTeTo/job/GeneralTesting/job/PipelineCommonSpock/` | `PIPELINE_COMMON_VERSION=development` | Jenkins |
| 3515 | `/product/proteto/job/ProTeTo/job/PreReleaseSpotChek/` | `PIPELINE_COMMON_VERSION=development` | Jenkins |
| 3515 | `/product/proteto/job/orbit-jenkins-master-legacy/` (with invalid cred) | `gcp_service_account_invalid` | Jenkins |
| 3531 | `/job/ADMIN/job/removeIdleNodes/` | (none — manual trigger) | Jenkins |
| 3531 | `/job/ADMIN/job/uploadConsoleTextToArtifactory/` | (none — manual trigger) | Jenkins |
| 3573 | `/product/proteto/job/ProTeTo/job/Generic_Tests/job/RadarValidation/` | default (confirm @Library pin is ≥PR #737) | Hybrid |
| 3573 | (legacy-pinned job for stale-pipeline-common test) | identify via `radar_resolve_jenkinsfile` | Hybrid |
| 3605 | `/product/proteto/job/ProTeTo/job/Generic_Tests/job/JenkinsServerProvisioning/` | default + Active=true | Hybrid |
| 3605 | same as above | Active=false + unique VmName=`jenkins-qa-3605-inactive-<ts>` | Hybrid |
| 3612 | `/product/proteto/job/ProTeTo/job/Generic_Tests/job/JenkinsServerProvisioning/` | `VmSize=Small`, `ProductName=ProTeTo-validation-3612` | Hybrid |
| 3612 | orbit-provisioner CI job (find via jenkins-index.md) | release branch | Hybrid |
| 3627 | `/product/proteto/job/ProTeTo/job/Generic_Tests/job/JenkinsServerProvisioning/` | fresh master, default product | Hybrid |
| 3632 | `/product/proteto/job/ProTeTo/job/Generic_Tests/job/JenkinsServerProvisioning/` | disposable/test product slot | Hybrid |
| 3632 | `/product/proteto/job/ProTeTo/job/PreReleaseSpotCheck/` | target the new SA-bound master | Hybrid |

---

## 9. Radar Endpoint Inventory

Every Radar read/POST the plan asks for. Prefer `radar-qa` MCP where a tool exists; fall back to curl for unmapped endpoints. PROD reads are noted explicitly and require user OK each time per QA/PROD policy.

| Ticket | Verb + Path | Assertion |
|---|---|---|
| 3293 | `POST /api/Membership/Authenticate` | 200; JWT body; `userId` matches Users.Id |
| 3293 | radar-qa MCP `radar_users_search` (or equiv) by username | Step 1: absent; Step 4: present (1 row); Step 6: COUNT=1 |
| 3293 | `POST /api/Build/BuildRecord` with varied BugTrackingProjectName | 200; no `jira*` field in response |
| 3293 | (SQL) `SELECT * FROM BuildMilestones WHERE BuildMilestoneName='BUILD ABORTED'` | 1 row, `PromotionState=0` |
| 3293 | (SQL) `SELECT * FROM sys.indexes WHERE object_id=OBJECT_ID('Users')` | `IX_Users_Username` present, no `_Unique` suffix |
| 3357 | radar-qa MCP `radar_get_build` for the CI build | `FunctionCoverage`, `DecisionCoverage` are floats |
| 3416 | `GET <new-radar-url>/health` | 200 |
| 3416 | `GET /v1/api/BuildSystemJob` or `GET /v1/api/Product?top=1` on new URL | 200, schema-conformant |
| 3416 | `GET /v1/api/Build?productId=<id>` | new record appears within 60s of test Jenkins job start |
| 3504 | `POST /api/product/disable` body `{"ProductId":99999999}` | **404** (NotFoundException shape) |
| 3504 | `POST /api/product/disable` with unprivileged JWT | **403** |
| 3504 | `POST /api/product/disable` happy-path | **204**; followup `radar_get_product_by_id` returns Active=0 |
| 3504 | radar-qa MCP `radar_get_servers_by_product_id <pid>` (before + 60s + 10m after disable) | document whether servers cascade to Active=0 / Destroyed |
| 3561 | GCP Logs Explorer `jsonPayload.app="radar-backend" AND jsonPayload.buildRecordId="<id>"` | 1 entry within 10s; `severity=INFO`; `httpRequest.latency` formatted as `"<n.nnn>s"`; `userName` + `tokenId` non-empty |
| 3561 | GCP Logs Explorer `jsonPayload.app="radar-backend" AND severity=ERROR` (unauth probe window) | NO `LogEventEnricher.Enrich`/`ClaimHandler` NRE; request-summary entries with empty userName |
| 3561 | per-exception probe (BadRequest/Conflict/Forbidden/NotFound/PropertyInModel) | status+severity matrix matches Severity declarations |
| 3573 | `GET /v1/api/BuildRecord/GetBuildsForComponent?ComponentId=<id>` | no row has `OpenDefects` key |
| 3573 | `GET /api/Jira/GetDefectsByBuildRecordID?BuildRecordId=1` | **404** preferred; 200+empty acceptable; 500 = FAIL |
| 3573 | `POST /Build` with legacy `BugTracking*` keys | 200/201 with BuildRecordId; backend lenient |
| 3605 | `GET /v1/api/Provisioning/UnassignedIPs` | **404** |
| 3605 | `POST /v1/api/Provisioning/RemoveIpFromServer?serverId=999999` | **404** |
| 3605 | radar-qa MCP `radar_get_server <id>` post-provision | `.IP` matches `gcloud compute instances describe ... networkInterfaces[0].networkIP` exactly |
| 3605 | (SQL) `INFORMATION_SCHEMA` for `ServerIpConfig` | 0 rows (table dropped) |
| 3605 | radar-qa product RENAME (PUT `/v1/api/Product`) | response carries `X-Request-Id` header that surfaces in provisioner GCP logs within 60s |
| 3612 | `/image/all` (via radar-proxy) | ≥2 distinct OrbitTemplate entries grouped by `name` label; old unlabeled images absent |
| 3612 | radar-prod `/image/all` (**READ-ONLY, requires user OK**) | returns only `released` versions (no snapshot) |
| 3627 | radar-qa MCP `get_build` on orbit-provisioner CI build | artifact path contains `ORBIT_TEST-local/ORBIT-PROVISIONER-1.18.1` |
| 3632 | radar-qa MCP for Server record | `Status=Ready` after provisioning under new SA |

Curl template for ad-hoc Radar reads:
```bash
curl -sk -H "Authorization: Bearer $env:RADAR_QA_TOKEN" \
     "https://radar-qa.<host>/<path>" | jq .
```

Negative-status probe (expect 404):
```bash
curl -sk -o /dev/null -w '%{http_code}\n' \
     -H "Authorization: Bearer $env:RADAR_QA_TOKEN" \
     "https://radar-qa.<host>/v1/api/Provisioning/UnassignedIPs"
```

POST template for disable / negative tests:
```bash
curl -sk -X POST -H "Authorization: Bearer $env:RADAR_QA_TOKEN" \
     -H "Content-Type: application/json" \
     -d '{"ProductId": 99999999}' \
     "https://radar-qa.<host>/api/product/disable"
```

GCP Logs Explorer (run from a host with `gcloud` + project read):
```bash
gcloud logging read \
  'jsonPayload.app="radar-backend" AND jsonPayload.buildRecordId="<id>"' \
  --limit 5 --project=<qa-project> --format=json
```

---

## Notes for Deepanshu

- **Save evidence as you go.** Each case's pass/fail + console URL + Radar response should land in `.claude/state/releases/4.19.0/results/<TICKET>/<case-name>.md`. `release-writeback` will pick those up at Gate 2.
- **3416 and 3462 are wildcards.** If the assignee can't point to a repo/PR within a day, mark them `requires-diff-read-by-human` in the writeback and move out of fixVersion 4.19.0 — do not delay the release on undiscovered work.
- **Cap Phase 4b at the 3663 fix.** Don't burn 240m on PDSBUIL-3612 happy-path if provisioning is still red — it will fail for the wrong reason.
- **Capture every new failure signature** into `.claude/knowledge/failure-modes.md` (per project workflow rule). The IP-pool removal (3605), Artifactory auth (3627), and per-env SA (3632) cases will produce signatures worth indexing.
- **PROD writes**: zero PROD writes in this plan. Two PROD READS (3612 `/image/all`, 3462 hostname probe) — both require user OK per the QA/PROD write policy.
