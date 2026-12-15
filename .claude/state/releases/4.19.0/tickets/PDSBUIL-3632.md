# PDSBUIL-3632 - Provision Jenkins VMs under a dedicated GCP service account so their logs/metrics can be written to GCP

**Jira:** [PDSBUIL-3632](https://enterprisetools.atlassian.net/browse/PDSBUIL-3632) | Status: **Ready for Testing** | Updated: 2026-06-03T15:04:00.711-0400 | Refreshed: 2026-06-09T12:40:49Z

## Purpose
This ticket wires up a per-environment GCP service account (`orbit-jenkins-<env>-sa`) and forces every Jenkins server VM that the dotnet Provisioner creates to run as that service account, instead of inheriting whatever service account happens to be on the source instance template. The Jira parent goal is "Upload jenkins application logs into gcp" - the SA carries `roles/logging.logWriter` and `roles/monitoring.metricWriter` (`repos/orbit-terraform/resources/service-accounts.tf`, appended `for_each` IAM block at the end of the file) so the GCP ops-agent on each Jenkins VM has identity to push logs/metrics. This is the SA-plumbing half of the work; the actual ops-agent config lands in sibling ticket PDSBUIL-3612.

**Important user-visible caveat:** on its own, this ticket changes the SA email attached to *newly provisioned* Jenkins VMs and nothing else. Until PDSBUIL-3612's ops-agent configuration is also deployed, QA will NOT see Jenkins application logs appear in Cloud Logging from this change alone. Before this ticket, no Jenkins application logs were shipped to GCP at all - they stayed on the VM. The before/after delta visible from PDSBUIL-3632 alone is: `gcloud compute instances describe <new-jenkins-vm>` shows `serviceAccounts[0].email = orbit-jenkins-<env>-sa@...` instead of whatever the source template carried.

## Issue / Core problem
Jira description is null, so this is inferred from the diffs and the ticket summary. Before this change, the Provisioner's `TemplateUtils.BuildInstance` either left the new VM's service-account list empty (PR #199 / #200 added a short-lived copy-from-template loop) or copied whatever service accounts were declared on the GCE instance template. There was no guarantee a Jenkins VM was running as an SA that holds `logWriter` / `metricWriter` IAM, which the GCP ops-agent needs to ship Jenkins logs to Cloud Logging. The fix: create a dedicated `orbit-jenkins-<env>-sa` in Terraform, grant it logging+monitoring writer roles, and have the Provisioner explicitly attach **only** that SA (clearing any others) to every Jenkins VM it builds.

## Requirements (what "done" means)
- A new `orbit-jenkins-<env>-sa` service account exists in each GCP project (`repos/orbit-terraform/resources/service-accounts.tf` lines 29-33 of the diff, the new `google_service_account.orbit_jenkins_service_account` block).
- That SA has `roles/logging.logWriter` and `roles/monitoring.metricWriter` (`repos/orbit-terraform/resources/service-accounts.tf`, the appended `google_project_iam_member.orbit_jenkins_service_account_roles` block with the `for_each = toset([...])` near the end of the file).
- The pre-existing Radar app SA (`google_service_account.radar_app_service_account`, declared elsewhere in the same module - this PR only references it) can `actAs` the new Jenkins SA via `roles/iam.serviceAccountUser` (`repos/orbit-terraform/resources/service-accounts.tf`, the appended `google_service_account_iam_member.radar_service_account_can_use_jenkins_service_account` block at the very end of the file).
- Provisioner reads the SA email from config key `AppSettings__ServiceAccountEmail` (`Provisioner/appsettings.json`, new key `ServiceAccountEmail`; `Provisioner/Libraries/ISettings.cs`, new `string ServiceAccountEmail { get; }`).
- The orbit-delivery ansible role injects the right per-env value into the provisioner systemd unit's env file (`roles/provisioner/files/provisioner.env.j2` line `+AppSettings__ServiceAccountEmail={{ provisioner_service_account_email }}`).
- When the Provisioner builds a VM from a template, the resulting `InstanceResource` runs as exactly that SA with `cloud-platform` scope, regardless of what the source instance template specified (`Provisioner/Libraries/impl/TemplateUtils.cs`, replaced `// Copy the service account information` block with `// Add the service account` -> `Clear()` + single `Add()`).
- Per-env ansible group_vars all set `provisioner_service_account_email` (dev: `group_vars/dev/provisioner.yml`; qa: `group_vars/qa/provisioner.yml`; prod: `group_vars/prod/provisioner.yml`).

**Deployment-ordering prerequisites (implied, not enforced by code):**
- The new SA must be created (terraform apply of PR #5) BEFORE the provisioner ansible deploy (PR #32) runs in each env - otherwise the provisioner will start up referencing an SA email whose target SA doesn't yet exist, and `instances.insert` calls will fail with 404/permission errors.
- The pre-existing `radar_app_service_account` resource must already exist in each terraform env when PR #5 applies - otherwise the new `radar_service_account_can_use_jenkins_service_account` IAM binding will fail at plan/apply time.
- The provisioner binary version pinned in each env's group_vars MUST contain PR #201's code: dev shows `provisioner_version: 2.0.0.58`, qa shows `2.0.0.50`, prod shows `1.18.0.9` (unchanged in this diff). Whichever binary version a given env runs at deploy time has to be one that includes the new `required ServiceAccountEmail` field, otherwise either (a) the binary doesn't know the field and ignores it (still copy-from-template, ticket goal not met) or (b) the binary requires the field and crashes on startup. Prod's version was NOT bumped in PR #32, so verify the `1.18.0.9` artifact actually contains PR #201's commit.

## What dev changed - per PR

### PR #32 [orbit-delivery]: "[PDSBUIL-3632] Added jenkins service accounts to provisioner"
**Files touched:**
- `group_vars/dev/provisioner.yml` - adds `provisioner_service_account_email: 'orbit-jenkins-dev-sa@svc-orbit-dev-11.iam.gserviceaccount.com'`. `provisioner_version` is `2.0.0.58` (pre-existing, not bumped here).
- `group_vars/prod/provisioner.yml` - same, prod project: `orbit-jenkins-prod-sa@svc-orbit-prod-11.iam.gserviceaccount.com`. `provisioner_version` stays at `1.18.0.9`.
- `group_vars/qa/provisioner.yml` - `orbit-jenkins-qa-sa@svc-orbit-dev-11.iam.gserviceaccount.com` (QA's `gcp_project_id` is the dev project `svc-orbit-dev-11`; this is pre-existing topology, not introduced here). `provisioner_version` `2.0.0.50`.
- `roles/provisioner/files/provisioner.env.j2` - exports `AppSettings__ServiceAccountEmail={{ provisioner_service_account_email }}` into the provisioner service's env file so dotnet Settings binding picks it up.

**In plain English:** Adds one ansible variable per env and pipes it into the provisioner systemd environment so the dotnet Provisioner knows which GCP SA to assign to Jenkins VMs. Note that the provisioner binary version is NOT bumped here, so the matching code change in PR #201 must already be in the artifacts pinned by each env's group_vars - especially prod (still on `1.18.0.9`).

### PR #5 [orbit-terraform]: "[PDSBUIL-3632] Added jenkins service account"
**Files touched (substantive):**
- `resources/service-accounts.tf` - new `google_service_account.orbit_jenkins_service_account` block (id `orbit-jenkins-${var.env}-sa`, inserted after the pre-existing `orbit_proxy_service_account` block).
- `resources/service-accounts.tf` (end of file) - new `google_project_iam_member.orbit_jenkins_service_account_roles` block grants the new SA `roles/logging.logWriter` and `roles/monitoring.metricWriter` at project scope via `for_each = toset([...])`.
- `resources/service-accounts.tf` (end of file) - new `google_service_account_iam_member.radar_service_account_can_use_jenkins_service_account` grants the pre-existing `google_service_account.radar_app_service_account` (declared elsewhere in the module - not in this diff) the `roles/iam.serviceAccountUser` role on the new SA, i.e. the Radar runtime can impersonate / spawn VMs as the Jenkins SA.

**Files touched (cosmetic, no behavior change):**
- `env/dev/main.tf` - re-indent of three commented-out PSC lines.
- `resources/variables.tf` - trailing whitespace fix on `radardb_psc_address.id`.
- `static/file-server/terraform/{data,main,network,providers}.tf` - whitespace-only reformat (4-space -> 2-space indent).

**In plain English:** Creates the per-env Jenkins SA in GCP with the IAM it needs to write logs/metrics, and authorizes the existing Radar SA to launch VMs as that SA. The IAM binding has a hard dependency on `radar_app_service_account` already existing in this terraform module (it's referenced, not declared, here). Whitespace reformat of the file-server terraform is bundled in but unrelated.

### PR #201 [orbit-provisioner]: "[PDSBUIL-3632] Explicitly set the jenkins service account"
**Files touched:**
- `Provisioner/Libraries/ISettings.cs` - adds `string ServiceAccountEmail { get; }` to the settings interface.
- `Provisioner/Libraries/impl/Settings.cs` - adds the matching `required` setter on the concrete settings record.
- `Provisioner/Libraries/impl/TemplateUtils.cs` (diff hunk `@@ -63,6 +63,14 @@`, insertion lands roughly at lines 66-74 of the new file) - replaces the "copy SAs from the template" loop (added in #199/#200) with: `instanceResource.ServiceAccounts.Clear()` then `.Add(new ServiceAccount { Email = settings.ServiceAccountEmail, Scopes = { "https://www.googleapis.com/auth/cloud-platform" } })`.
- `Provisioner/appsettings.json` - default `ServiceAccountEmail` = `orbit-jenkins-dev-sa@svc-orbit-dev-11.iam.gserviceaccount.com` for local/dev runs.

**In plain English:** Makes the Provisioner ignore whatever SAs the source instance template carries and instead attach exactly one SA (the env-specific Jenkins SA) with full `cloud-platform` scope to every Jenkins VM it spawns.

### PR #200 [orbit-provisioner]: "[PDSBUIL-3632] Copy service accounts from instance template to vm"
**Files touched:**
- `Provisioner/Libraries/impl/TemplateUtils.cs` (hunk `@@ -63,6 +63,14 @@`) - adds a null-checked loop that copies each `ServiceAccount` from `instanceTemplate.Properties.ServiceAccounts` onto the new `instanceResource`.

**In plain English:** A short-lived intermediate step: started copying SAs from the source template. Immediately superseded by #201 which throws this loop away and hard-sets a single SA instead. Practical implication for QA: this copy-from-template behavior was never the deployed behavior in a release build that also contains PR #201; don't go looking for it in QA.

### PR #199 [orbit-provisioner]: "[PDSBUIL-3632] Copy service accounts from instance template to vm"
**Files touched:**
- `Provisioner/Libraries/impl/TemplateUtils.cs` - identical to PR #200 (same diff, same `b93da9b..d3dc688` blob hashes; both diffs are byte-for-byte the same patch).

**In plain English:** A byte-identical twin of PR #200. From the spooled diffs alone we cannot tell which of #199/#200 actually merged to main vs. which was opened-but-not-merged - that needs to be checked in GitHub's PR/merge history. Either way, both got fully superseded by #201 in the same release. The practical state of `main` is determined by #201, not by which of #199/#200 landed.

## What LLM (me) thinks - assessment
**Verdict: minor gap (specify).** The implementation is logically coherent and the cross-repo wiring lines up; concerns below are about safety net behavior, test coverage, and deploy-ordering, not correctness of the happy path.

- **Hard-set, not append.** The replacement block in `TemplateUtils.cs` calls `instanceResource.ServiceAccounts.Clear()` before adding the one SA. This is intentional - the previous behavior in #199/#200 was rejected - but on this specific code path (Jenkins VM provisioning) there is no in-diff evidence that any other consumer relies on multiple SAs. The flag is therefore mild: behavior change vs. literally hours-old code, no observed downstream breakage.
- **`Clear()` on a potentially-null collection.** The previous code had a `if (instanceTemplate.Properties.ServiceAccounts != null)` guard. The new code calls `instanceResource.ServiceAccounts.Clear()` unconditionally on the freshly constructed `Instance`. If the Google.Cloud.Compute.v1 SDK initializes that collection to a non-null empty list, this is fine; if it leaves it null on a brand-new `Instance` object, this NREs. Worth a quick check or a smoke test against the SDK behavior on Day-1.
- **Required setter, no test-fixture updates.** `Settings.cs` declares `ServiceAccountEmail` as `required string`. Good - a missing config key causes the binder to throw at startup rather than silently provisioning VMs with no SA. The risk this introduces: any existing `ProvisionerTests/` fixture or DI registration that constructs `Settings` directly without setting this new field will fail to compile / throw at test runtime. The diffs do not touch any test files, so a CI red-build on the provisioner repo is plausible.
- **Scope is `cloud-platform`, which is broad.** `TemplateUtils.cs` sets `Scopes = { "https://www.googleapis.com/auth/cloud-platform" }`. The SA itself only has `logWriter`+`metricWriter` IAM, so the effective permission is the intersection: narrow. This is the GCP-recommended modern pattern (scopes are legacy, prefer IAM). Caveat: if anyone ever grants this SA an additional IAM role for log-shipping convenience later, the VM will be able to exercise it immediately without a scope change - the broad scope widens future blast radius. Acceptable today; worth a one-liner in the runbook.
- **PR #199 and #200 are byte-identical duplicates.** Both diffs use the same `b93da9b..d3dc688` blob hashes and the same one-file patch. The spooled diffs carry no merge-timestamp metadata so we cannot say from this evidence alone which actually landed - that lives in GitHub. Doesn't affect current `main` (whichever one landed second was a no-op fast-forward, and both are fully superseded by #201), but the duplicate-merge pattern is worth flagging on the QA report.
- **QA group_vars points at the dev GCP project.** `group_vars/qa/provisioner.yml` sets `provisioner_service_account_email` to `orbit-jenkins-qa-sa@svc-orbit-dev-11.iam.gserviceaccount.com`; the `gcp_project_id: svc-orbit-dev-11` line was already there pre-change. This is a pre-existing topology decision (QA and dev share a GCP project), not anything introduced by this ticket. Listed here as context for the QA reader, not as a finding against this PR. Mechanically, terraform must be applied against `svc-orbit-dev-11` with `var.env="qa"` to produce that SA in the dev project.

## Cross-check (security / errors / tests / edges)
- **Security**: New SA grants only `logging.logWriter` + `monitoring.metricWriter` at project scope - narrow and appropriate for an ops-agent. The `iam.serviceAccountUser` grant lets the Radar SA impersonate the Jenkins SA, which is the correct minimum for "Radar provisions VMs that run as the Jenkins SA." Scope `cloud-platform` on the VM is broad but is GCP's recommended modern pattern (IAM-gated, not scope-gated). The SA email is not a secret. No plaintext secrets added.
- **Error handling**: `Settings.cs` uses `required` - if config is missing, dotnet binder throws at startup. `TemplateUtils.cs` no longer null-checks because it's hard-setting from `settings`, not reading from `instanceTemplate.Properties.ServiceAccounts`. The new `instanceResource.ServiceAccounts.Clear()` call assumes the collection is non-null on a freshly constructed `Instance`; if it is null the call NREs (see assessment).
- **Tests**: **Zero test files in any of the five diffs.** No unit test for the new `TemplateUtils.BuildInstance` SA assignment, no test that `Settings` deserializes the new field. The provisioner repo has `ProvisionerTests/Libraries/` but nothing was added or updated. In particular, any pre-existing fixture that hand-constructs `Settings` without `ServiceAccountEmail` will fail at compile-time or runtime against PR #201 - this is a likely red-build risk on the provisioner CI. Validation has to happen entirely at the integration level (i.e., your Jenkins Server Provisioning job in QA).
- **Edge cases**:
  - Cross-repo name consistency: ansible variable is `provisioner_service_account_email`, env var is `AppSettings__ServiceAccountEmail`, C# property is `ServiceAccountEmail`. Chain is consistent end-to-end.
  - SA name pattern: terraform creates `orbit-jenkins-${var.env}-sa`, ansible hardcodes `orbit-jenkins-{dev,prod,qa}-sa`. Match.
  - **Merge ordering**: PR #201 builds on top of #199/#200 (TemplateUtils.cs hunk shows index `d3dc688..c328e6f`). If a release artifact were cut from a branch that included #199 or #200 but NOT #201, the deployed Provisioner would still be copying SAs from the template - the opposite of the ticket goal. Release-cut sanity check: confirm PR #201 is the tip-most touch of `TemplateUtils.cs` in the build that lands.
  - **Rollback**: removing `provisioner_service_account_email` from group_vars leaves `Settings` binding failure at startup - the change is not gracefully degradable. A VM that has already been provisioned with the new SA cannot have its SA changed at runtime (GCE constraint); re-provisioning the Jenkins master is destructive (loses build history).
  - **Idempotency**: Re-running provisioner on an existing VM is moot - VM SA is set at create time only.
  - **Existing Jenkins VMs**: this only affects newly-provisioned VMs. Pre-existing Jenkins masters keep whatever SA they had. If the parent epic's goal is "all Jenkins servers ship logs", pre-existing VMs will need a separate migration or re-provision. Not addressed in this ticket.

## Questions for the dev
- PR #199 and PR #200 have identical diffs (`b93da9b..d3dc688`, same single-file patch). Which one actually landed on `main`? Is the other safe to revert from PR history, or should we leave both?
- `TemplateUtils.cs`'s replacement block calls `instanceResource.ServiceAccounts.Clear()` unconditionally before adding the single SA. Are we confident no current GCE instance template (Jenkins or otherwise) consumed by this `BuildInstance` path relies on multiple SAs - and is the `ServiceAccounts` collection guaranteed non-null on a freshly constructed `Instance` from the Google.Cloud.Compute SDK (so the `Clear()` doesn't NRE)?
- `appsettings.json` defaults `ServiceAccountEmail` to the dev SA - if a future env (e.g. a new "stage") deploys without setting this in group_vars, the binder would silently provision Jenkins VMs as the dev SA. Should this default be `""` so the `required` binder throws instead?
- Pre-existing Jenkins VMs (provisioned before this change) won't get the new SA - is there a separate plan to re-provision or migrate them, or is "new VMs only" the explicit scope?
- **Cross-PR ordering:** Was PR #5 (terraform) applied to all envs BEFORE PR #32 (orbit-delivery ansible) was deployed in each env? If terraform hasn't run in prod when ansible deploys, the prod provisioner will try to assign a non-existent SA and `instances.insert` will 404.
- **Pre-change baseline:** What SA were Jenkins VMs running as BEFORE this change - the default Compute Engine SA, the provisioner SA, or something else? Knowing the baseline tells QA which permissions the new SA is LOSING and whether any existing Jenkins functionality (GCS reads, Secret Manager fetches, instance lists from the Jenkins master) depended on the old SA's permissions.
- **Jenkins-master GCP API calls:** The new SA has only `logWriter` + `metricWriter`. Does the Jenkins master VM make any other GCP API calls today? If so, those will start failing under the narrowed SA - any plan to add the needed IAM, or has every caller been audited?
- **Rollback plan:** If a freshly-provisioned Jenkins master immediately can't perform a critical GCP operation under the new SA, what's the documented procedure? Re-provisioning the master is destructive. Is there a documented `gcloud compute instances set-service-account` runbook step?
- **Prod binary contains PR #201?** Prod `provisioner_version` stays at `1.18.0.9` in PR #32. Does the `1.18.0.9` artifact include PR #201? If not, prod's provisioner will either ignore the new env var (silently keeping the copy-from-template behavior) or crash on startup once the binary gets the `required` field.

## What QA should test - concrete plan
1. **Verify GCP SAs exist.** In GCP console for `svc-orbit-dev-11` (dev+qa) and `svc-orbit-prod-11` (prod), confirm three service accounts named `orbit-jenkins-dev-sa`, `orbit-jenkins-qa-sa`, `orbit-jenkins-prod-sa`. For each, confirm `roles/logging.logWriter` and `roles/monitoring.metricWriter` are bound at project scope (matches the appended `for_each` IAM block in PR #5's `service-accounts.tf`). Verify **only those two roles** are bound - terraform module defaults shouldn't have silently added more.
2. **Verify Radar SA can impersonate.** On each Jenkins SA, check IAM bindings include `roles/iam.serviceAccountUser` granted to the Radar app SA (matches the appended `google_service_account_iam_member` block in PR #5).
3. **Verify provisioner env file on a QA Provisioner host.** SSH the QA provisioner VM, locate the provisioner systemd env file (per `provisioner.env.j2`), and grep for `AppSettings__ServiceAccountEmail=orbit-jenkins-qa-sa@svc-orbit-dev-11.iam.gserviceaccount.com`.
4. **Verify provisioner startup, all envs.** On each env's provisioner host run `systemctl status provisioner` and `journalctl -u provisioner -n 200` immediately after deploy. Confirm no `MissingRequiredMemberException`, `OptionsValidationException`, or Settings binding errors. This is the smoke test for the `required` field landing safely.
5. **Trigger Jenkins Server Provisioning end-to-end.** Run `https://jenkins-qa.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/Generic_Tests/job/JenkinsServerProvisioning/`. After the build finishes, in GCP console find the resulting Compute Engine VM and confirm under "Identity and API access" that the service account email is exactly `orbit-jenkins-qa-sa@svc-orbit-dev-11.iam.gserviceaccount.com` and access scopes are "Allow full access to all Cloud APIs" (the `cloud-platform` scope).
6. **Verify the SA list has exactly one entry.** Same VM, `gcloud compute instances describe <vm>` and confirm `serviceAccounts:` is a list of length 1, no inherited SAs from the source instance template. This validates the `Clear()` call.
7. **Inspect outbound API payload.** Either enable GCE audit logging or capture the Provisioner's debug logs during a JenkinsServerProvisioning run and grep for the SA email in the outbound `instances.insert` request body - confirms the Provisioner is actually putting the SA on the wire, not relying on a GCP-side default.
8. **Pre- vs. post-change VM drift.** `gcloud compute instances describe` a pre-PR-3632 Jenkins VM and a post-PR-3632 one. Diff the output. The only meaningful difference should be `serviceAccounts[].email` and `serviceAccounts[].scopes` - no metadata, labels, network tags, or disk config drift.
9. **End-to-end Jenkins build under the new SA (regression).** After provisioning a fresh Jenkins master with the new SA, trigger a sample ProTeTo build on it. Confirm the build completes - in particular that any GCP API calls the Jenkins master makes (reading from GCS, fetching from Secret Manager, listing instances, etc.) still succeed under the narrower SA (`logWriter` + `metricWriter` only).
10. **Verify log shipment (only if PDSBUIL-3612 is also in this release).** On the new Jenkins VM, after a few minutes confirm log entries appear in GCP Cloud Logging with `resource.type="gce_instance"` and `resource.labels.instance_id=<new vm id>`. If PDSBUIL-3612 is NOT in this release, skip this step - this ticket alone does not produce Cloud Logging output.
11. **Missing-config negative test.** On a QA provisioner host, remove `AppSettings__ServiceAccountEmail` from the env file, `systemctl restart provisioner`, confirm it fails to start due to the `required` binding. Restore.
12. **`actAs` permission gate.** In QA, temporarily revoke `roles/iam.serviceAccountUser` on `orbit-jenkins-qa-sa` from the Radar SA, trigger JenkinsServerProvisioning, confirm it fails with a 403 / "Permission iam.serviceAccounts.actAs denied" error. Restore the binding and confirm the next run succeeds.
13. **Terraform plan is additive-only.** Before applying PR #5 in QA, run `terraform plan` and verify the plan output shows ONLY additions (the three new resources) - no `~` updates or `-/+` replacements on `orbit_proxy_service_account` or any pre-existing IAM bindings. The pre-existing Jenkins master SA (whatever it was) must not be destroyed.
14. **ansible idempotency.** On the QA provisioner host, run the orbit-delivery ansible role twice. Confirm the second run reports `changed=0` for the provisioner.env template task.
15. **Pre-existing VM check.** Pick a Jenkins VM that existed before this release. `gcloud compute instances describe` and confirm its SA was NOT silently changed (it shouldn't be - this only affects new provisions).

**Jenkins jobs to consider:** Jenkins Server Provisioning (primary), Jenkins Validation (downstream Jenkins-master health), PreReleaseSpotChek (broad sanity). Also consider a Radar-side smoke test (create-server API -> poll until ready -> describe) since the Radar SA gained a new `serviceAccountUser` grant.

## Questions for QA (you / Deepanshu)
- Is there an existing QA validation that asserts "newly provisioned Jenkins VM has SA = X and writes to Cloud Logging"? If not, propose adding one to `Jenkins Server Provisioning` (or a child job) that does `gcloud compute instances describe` + a Cloud Logging query for that VM.
- Is there an existing QA mechanism to assert the GCP IAM bindings on a service account match an expected list (a `gcloud projects get-iam-policy ... --flatten` snapshot diff or similar)? Without one, validating PR #5 is purely manual gcloud/console inspection.
- Do you have read access to GCP Cloud Logging for `svc-orbit-dev-11` to actually verify Jenkins logs are arriving once PDSBUIL-3612 lands? If not, what's the request path?
- Does the QA Jenkins instance `jenkins-qa.orbit.corp.entsec.com` itself run in `svc-orbit-dev-11`, and would it receive a new SA if its own master is ever re-provisioned? In other words, is QA-Jenkins at risk of breakage during validation of its own validation tooling?
- The terraform changes are unmatched by `rules.json` (per `plan.json` unmatched_files_sample). Should we add a path rule for `repos/orbit-terraform/resources/service-accounts.tf` -> some "GCP IAM sanity" or terraform-plan job? Without it, future SA changes will route only to the catch-all "Jenkins Server Provisioning" entry.
- The plan routes this ticket only to Jenkins Server Provisioning. Given the Radar SA gained `serviceAccountUser` on a new SA, should Vault Validation / Auth Validation or a Radar create-server smoke test also run to catch any IAM-related regression in the Radar->Provisioner path?
- Are pre-existing Jenkins VMs in QA in scope for this release's testing (do they need re-provisioning), or is "verify new provisions only" sufficient sign-off?

## Learning notes for QA
The Orbit Provisioner is a dotnet 8 service that lives in `repos/orbit-provisioner/`; it consumes RabbitMQ messages from Radar (sent by `RadarBackend/Services/impl/ProvisioningService.cs`) and creates GCE VMs that host per-product Jenkins masters. The class touched here, `TemplateUtils.BuildInstance` (`Provisioner/Libraries/impl/TemplateUtils.cs`), is the function that translates a "source GCE instance template" + an "OrbitTemplate spec" into the `InstanceResource` object that gets handed to the GCE Instances API. It runs once per provision in the `ProvisionProcessor` path. The SA assignment happens at the moment the VM is created - there is no API to retroactively change a running VM's SA, so any change to this code only affects VMs created after deploy. The settings come in via standard dotnet `IOptions<>` binding: `appsettings.json` defaults are overridden by env vars prefixed `AppSettings__` (see `provisioner.env.j2` in orbit-delivery), which is how per-environment values reach the service.

**GCP access scopes vs. IAM roles** (worth keeping in mind for this ticket): on a GCE VM the *effective* permission a workload has is the *intersection* of the OAuth access scope on the VM and the IAM roles bound to the SA. Scopes are the outer bound (legacy mechanism, coarse), IAM is the inner bound (modern mechanism, fine-grained). Setting scope to `cloud-platform` looks scary because the name implies "everything", but in practice it just removes scope as a constraint and lets IAM decide. Since the new Jenkins SA only has `logWriter` + `metricWriter`, the workload can do exactly those two things - the broad scope doesn't widen the surface unless someone later grants the SA additional IAM. GCP's own docs recommend exactly this pattern (broad scope + narrow IAM) for new workloads.

Where this fits in Orbit operationally: the dedicated Jenkins SA exists to give the GCP ops-agent (configured separately in PDSBUIL-3612's orbit-delivery role updates) identity to push Jenkins app logs to Cloud Logging - that's the parent epic. In the Orbit topology this is **not** a build-node SA (build nodes come from NPS via `orbit-pypeline`); it's the Jenkins **master** VM SA, i.e. the host that runs Jenkins itself and that ProTeTo/CDA pipelines connect to.

**Deploy-ordering checklist (what must be true in each env at deploy time):**
1. `repos/orbit-terraform` -> `terraform apply` against the env's GCP project, creating `orbit-jenkins-<env>-sa` plus its IAM bindings. Prereq: the `radar_app_service_account` resource is already declared in this module and exists.
2. `repos/orbit-provisioner` -> the binary artifact pinned in the env's `group_vars/<env>/provisioner.yml` (dev: 2.0.0.58, qa: 2.0.0.50, prod: 1.18.0.9) MUST contain PR #201's commit. Without it the binary either ignores the new env var or rejects it as unknown.
3. `repos/orbit-delivery` -> ansible playbook against the env's provisioner host, writing `AppSettings__ServiceAccountEmail` into the provisioner env file.
4. `systemctl restart provisioner` -> the next `JenkinsServerProvisioning` job sees the new behavior.

If any step is skipped you'll see a specific failure mode: skipping (1) -> Provisioner gets a 404 / permission-denied on `instances.insert` because the target SA doesn't exist; skipping (2) -> Provisioner silently keeps the old copy-from-template behavior, ticket goal not met; skipping (3) -> Provisioner crashes on startup with a Settings binding error; skipping (4) -> no change visible until the next restart.

## Progress

_Last refreshed: 2026-06-09T12:40:49Z_

**Current state:**
- Jira status: **Ready for Testing**
- Risk (deep-review): **high**
- Correctness verdict: draft has minor issues
- Completeness verdict: usable but gappy
- Outstanding Questions for dev: **9**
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
2. **Adversarial correctness reviewer** independently re-read the diffs and flagged 4 factual issues / 3 hallucinated citations / 4 weak verdicts / 4 missing concerns.
3. **Adversarial completeness reviewer** flagged 3 missing requirements / 3 weak PR summaries / 7 missing test steps / 5 missing dev-questions / 4 missing QA-questions.

Final verdicts:
- Correctness reviewer: draft has minor issues
- Completeness reviewer: usable but gappy




