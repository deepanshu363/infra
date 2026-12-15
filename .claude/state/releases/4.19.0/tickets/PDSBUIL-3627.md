# PDSBUIL-3627 - Wire artifactory credentials through the new dotnet provisioner so newly provisioned Jenkins masters can pull orbit-pypeline

**Jira:** [PDSBUIL-3627](https://enterprisetools.atlassian.net/browse/PDSBUIL-3627) | Status: **Ready for Testing** | Updated: 2026-05-28T16:12:15.214-0400 | Refreshed: 2026-06-09T12:40:49Z

## Purpose
Make the new C# provisioner (which replaced the legacy golang one in 4.18/4.19) ship Artifactory username + token down to every freshly provisioned Jenkins VM as part of the provisioner-injected secrets payload. Without those creds present on the box, the `orbit-pypeline` bootstrap on the master cannot authenticate to `artifactory.trellix.com` to download the pypeline tarball / Python deps, so the Jenkins server is functionally dead on first boot. Orbit 4.18.1 already added this for the legacy go provisioner; this ticket ports the same fix into the dotnet provisioner and ansible delivery so 4.19.0 is at parity.

The user-visible failure mode this prevents: in pre-fix 4.19.0, a Jenkins master would provision successfully (Radar reports green, VM is up, sshable), but the very first pypeline-driven job kicked off on it would fail in the bootstrap step with a `401 Unauthorized` against `artifactory.trellix.com` when fetching the orbit-pypeline tarball. Spot this in the wild via `journalctl` on the master or the Jenkins job console: look for `401` on a `curl`/`pip install` line aimed at `artifactory.trellix.com`.

## Issue / Core problem
Quoting the Jira description: "Orbit 4.18.1 shipped an update to the old golang provisioner for injecting the artifactory credentials that are required to download orbit-pypeline into jenkins. Orbit 4.19.0 must include the same fix for the new dotnet provisioner." The dotnet provisioner's `ConfigurationSecretsPayload` was missing the two new keys (`PYPELINE_ARTIFACTORY_USERNAME`, `PYPELINE_ARTIFACTORY_TOKEN`), the `Settings` / `appsettings.json` had no slots for them, ansible's `provisioner.env.j2` did not export them, and the per-environment ansible-vault secret bundles did not contain the values - so the provisioner could not pass them to the VM even if it wanted to.

## Requirements (what "done" means)
- Dotnet provisioner reads `AppSettings__PypelineArtifactoryToken` / `AppSettings__PypelineArtifactoryUsername` from environment (Settings.cs + appsettings.json).
- Those values are placed into the JSON `ConfigurationSecretsPayload` sent to the newly provisioned VM under keys `PYPELINE_ARTIFACTORY_TOKEN` / `PYPELINE_ARTIFACTORY_USERNAME` (matching whatever the VM-side consumer expects).
- Ansible role for the provisioner exports these two env vars from vault-encrypted vars `pypeline_artifactory_token` / `pypeline_artifactory_username` (vault var names are *inferred* from the j2 template at `roles/provisioner/files/provisioner.env.j2:20-21` - the actual ciphertext cannot be read without the vault password).
- All three envs (dev/qa/prod) have the corresponding vault entries, and they must be present *and non-empty* before the provisioner service is (re)started, else env binding silently produces empty strings.
- JSON key naming stays identical (`PYPELINE_ARTIFACTORY_TOKEN` / `PYPELINE_ARTIFACTORY_USERNAME`) between the legacy go payload (`lib/model.go`) and the new dotnet payload (`Provisioner/Models/ConfigurationSecretsPayload.cs`) so the VM-side consumer is provisioner-agnostic during the transition window.
- The orbit-provisioner Jenkinsfile successfully `docker login`s to `artifactory.trellix.com` during `prebuild` using the `artifactory_trellix_cred` Jenkins credential, so the provisioner CI build itself keeps working once Artifactory enforces auth on docker pulls. **This is a hard dependency**, not optional - if 1.18.1 ships without it the next provisioner build itself breaks.
- `env.BUILDVERSION` bump `1.18.0 -> 1.18.1` is reflected in the published artifact path `ORBIT_TEST-local/ORBIT-PROVISIONER-1.18.1` and consumed by downstream deploy automation.
- Newly added secrets are NOT logged in plaintext by the provisioner's startup config dump, the `Ssh.UploadAsync` log lines, or any DI/Settings logger.
- Newly provisioned Jenkins boxes can successfully run `orbit-pypeline` commands and pull from Artifactory (the QA verification goal called out in the Jira description).

## What dev changed - per PR

### PR #29 [orbit-delivery]: "[PDSBUIL-3627] Added pypeline artifactory credentials"
Ansible-vault secrets per environment + the env-template that wires those secrets into the systemd EnvironmentFile consumed by the provisioner service.

**Files touched:**
- `group_vars/dev/provisioner_secrets.yml` - re-encrypted ansible-vault file (entire ciphertext body replaced, `orbit-delivery-29.diff:6-192`). Cannot read the plaintext but the file grew from 90 to 98 ciphertext lines (header `@@ -1,90 +1,98 @@` at line 5), consistent with two new key/value pairs being added. Because the diff is ciphertext-only, QA cannot verify by reading the PR what plaintext keys were added - QA must either decrypt locally (`ansible-vault view group_vars/dev/provisioner_secrets.yml --vault-password-file <pwfile>`) or trust correlation with the .j2 template.
- `group_vars/prod/provisioner_secrets.yml` - same pattern, also re-encrypted from 90 to 98 lines (`orbit-delivery-29.diff:198-384`).
- `group_vars/qa/provisioner_secrets.yaml` - same pattern, 90 -> 98 lines (`orbit-delivery-29.diff:390-576`). Note: qa uses `.yaml` extension; dev/prod use `.yml`. Pre-existing inconsistency, not introduced here.
- `roles/provisioner/files/provisioner.env.j2` - adds two lines: `AppSettings__PypelineArtifactoryToken={{ pypeline_artifactory_token }}` and `AppSettings__PypelineArtifactoryUsername={{ pypeline_artifactory_username }}` (`orbit-delivery-29.diff:585-586`).

**In plain English:** Ansible now writes two new environment variables into the provisioner service's env file at deploy time, sourced from per-env ansible-vault secrets that this PR also added.

### PR #194 [orbit-provisioner]: "[PDSBUIL-3627] Pass artifactory creds into jenkins configuration payload"
The new C#/.NET 8 provisioner: add settings contract + impl, populate the payload object in `Ssh.UploadAsync`, add the JSON DTO fields with the exact upper-snake-case JSON property names, and provide empty defaults in `appsettings.json` so the configuration binder always has a slot to bind into.

**Files touched:**
- `Provisioner/Libraries/ISettings.cs` - adds `string PypelineArtifactoryToken { get; }` and `string PypelineArtifactoryUsername { get; }` to the settings contract (`orbit-provisioner-194.diff:9-10`).
- `Provisioner/Libraries/impl/Settings.cs` - concrete impl with `required` setters, so DI binding from `AppSettings__*` env vars will populate them (`orbit-provisioner-194.diff:22-23`). The .NET configuration binding convention is: any env var prefixed `AppSettings__<PropName>` (double-underscore acts as the section separator) gets bound to the matching property on the `Settings` class that's registered under the `AppSettings` configuration section. That's why setting `AppSettings__PypelineArtifactoryToken` populates `Settings.PypelineArtifactoryToken` without any extra wiring code in the diff.
- `Provisioner/Libraries/impl/Ssh.cs` - inside `UploadAsync`, copies `settings.PypelineArtifactoryToken` / `Username` into the `ConfigurationSecretsPayload` being built (`orbit-provisioner-194.diff:35-36`).
- `Provisioner/Models/ConfigurationSecretsPayload.cs` - adds two `required` properties with `[JsonPropertyName("PYPELINE_ARTIFACTORY_TOKEN")]` and `[JsonPropertyName("PYPELINE_ARTIFACTORY_USERNAME")]`, so the JSON sent to the VM contains those exact keys (`orbit-provisioner-194.diff:48-52`).
- `Provisioner/appsettings.json` - adds empty defaults `"PypelineArtifactoryToken": ""` / `"PypelineArtifactoryUsername": ""` (`orbit-provisioner-194.diff:65-66`).

**In plain English:** The dotnet provisioner now reads two new settings from env, packs them into the secrets JSON it scp's over SSH to a fresh Jenkins VM, with the JSON field names matching what the VM-side payload consumer (orbit-pypeline bootstrap on the master) presumably reads.

### PR #193 [orbit-provisioner]: "[PDSBUIL-3626] Pass artifactory creds into jenkins configuration payload"
Same wiring change as PR #194 but in the **legacy golang provisioner** tree, plus a Jenkinsfile bump that adds an authenticated `docker login` to Artifactory in `prebuild`. Important context: the orbit-provisioner repo houses **both** the legacy go provisioner (`lib/*.go`) and the new dotnet provisioner (`Provisioner/*.cs`) in the same tree, which is why PR #193 and PR #194 live in the same repo with overlapping intent.

**Files touched:**
- `Jenkinsfile` - bumps `env.BUILDVERSION` from `1.18.0` to `1.18.1` (`orbit-provisioner-193.diff:9-10`) and adds a `withCredentials([usernamePassword(credentialsId: 'artifactory_trellix_cred', ...)])` block in `prebuild` that runs `echo "$ARTIFACTORY_PASSWORD" | docker login -u "$ARTIFACTORY_USERNAME" --password-stdin artifactory.trellix.com` (`orbit-provisioner-193.diff:18-25`). Required so the build pod can pull base images from a now-authenticated Artifactory; if this block is missing, the next 1.18.1 build breaks.
- `lib/constants.go` - adds `envPypelineArtifactoryUsername = "PYPELINE_ARTIFACTORY_USERNAME"` and `envPypelineArtifactoryToken = "PYPELINE_ARTIFACTORY_TOKEN"` (`orbit-provisioner-193.diff:38-39`).
- `lib/model.go` - adds two fields to the legacy go `ConfigurationSecretsPayload` struct with matching JSON tags (`orbit-provisioner-193.diff:51-52`).
- `lib/ssh.go` - in `uploadPayload`, populates the new fields with `os.Getenv(envPypelineArtifactoryUsername/Token)` (`orbit-provisioner-193.diff:64-65`).

**In plain English:** Same change as PR #194 but in the legacy golang provisioner, plus a required Jenkinsfile change that adds docker-login to Artifactory in the prebuild step. The legacy code path apparently still exists and ships in parallel during the transition; this keeps it at parity with the dotnet path. Note: PR title says `PDSBUIL-3626` even though prs.json files it under PDSBUIL-3627 (see Questions).

## What LLM (me) thinks - assessment
Verdict: **looks correct** for the dotnet/ansible pieces; **minor gap (specify)** on (a) the PR #193 ticket-key mismatch and (b) no automated tests added.

- The two new property names align cleanly across the four layers: ansible variable `pypeline_artifactory_token` -> env var `AppSettings__PypelineArtifactoryToken` (`orbit-delivery-29.diff:585`) -> .NET property `Settings.PypelineArtifactoryToken` (`orbit-provisioner-194.diff:22`) -> JSON key `PYPELINE_ARTIFACTORY_TOKEN` (`orbit-provisioner-194.diff:48`). Same chain holds for the username pair. No typos in the bridge.
- `appsettings.json` ships empty-string defaults (`orbit-provisioner-194.diff:65-66`). Because the C# props are marked `required` (`orbit-provisioner-194.diff:22-23`), the standard `ConfigurationBinder` will populate them with the empty string from `appsettings.json` even when the env var is unset - the `required` modifier on a `string` property is satisfied by *presence* of a config key, not by non-emptiness. The runtime behavior also depends on whether the host enables `OptionsBuilder.ValidateDataAnnotations` / `ValidateOnStart()` (neither is visible in this diff), so the strict "is this fail-fast?" answer can't be determined from the diff alone. Practical takeaway: the provisioner will likely ship empty creds to the VM if vault values are missing, which will then fail at orbit-pypeline pull time. Flagged as something QA should explicitly verify post-deploy.
- PR #193 carries the title `[PDSBUIL-3626]` (not visible in the diff itself - this metadata comes from `prs.json` which is not part of the diff bundle) but is grouped under PDSBUIL-3627 in prs.json. The code in its `lib/*.go` files is on-topic for 3627. Could be a typo in the PR title; calling it out below.
- The `withCredentials` block added in PR #193's Jenkinsfile (`orbit-provisioner-193.diff:18-25`) is for the provisioner *build pipeline* logging into Artifactory to pull docker images - it has nothing to do with the runtime secret being passed to Jenkins masters, but it is a hard dependency for the 1.18.1 build itself to keep working. Belongs in this PR.
- The two new payload fields are added in different orders between the two PRs: PR #194 (C#) has `PypelineArtifactoryToken` first then `PypelineArtifactoryUsername` (`orbit-provisioner-194.diff:48-52`), while PR #193 (Go) has `Pypeline_artifactory_username` first then `Pypeline_artifactory_token` (`orbit-provisioner-193.diff:51-52`). Functionally irrelevant since JSON property names carry the contract, but tells you the two patches were authored independently without coordinated review.
- Also cosmetic: the new Go field identifiers `Pypeline_artifactory_username` / `Pypeline_artifactory_token` use a snake_case-y form (`orbit-provisioner-193.diff:51-52`) that's inconsistent with the surrounding PascalCase-with-underscores style like `Orbit_Bmpm_Service_Acc_Username` in the same struct. Doesn't affect wire format (JSON tags drive that) but a future Go linter pass may want to clean it up.
- Zero unit-test files in any of the three diffs. The legacy go code path (`lib/ssh.go`) has no Go-test coverage in this diff. The C# `Ssh.UploadAsync` change has no corresponding test update in this PR. Beyond "missing coverage", there's also a concrete compile-time risk worth flagging: because the four new C# properties are `required` (`orbit-provisioner-194.diff:22-23`, `48-52`), any pre-existing test or factory code that instantiates `Settings` or `ConfigurationSecretsPayload` via an object initializer without supplying these two fields will produce a CS9035 ("Required member 'X' must be set") compile error. The diff does not show any such call sites being updated, so either no test/factory exists or there's untested update work needed.
- **Security check on the docker-login**: the new Jenkinsfile block uses `echo "$ARTIFACTORY_PASSWORD" | docker login ... --password-stdin` inside a `withCredentials` block (`orbit-provisioner-193.diff:18-25`). The `withCredentials` step masks the credential values in the Jenkins console by default, and `--password-stdin` keeps the password off the process command line. This is the canonical safe pattern; just verify in the live console that the password value doesn't appear in plaintext when the build runs.

## Cross-check (security / errors / tests / edges)
- **Security**:
  - No plaintext secrets in the repo. The three `provisioner_secrets.*` files are valid `$ANSIBLE_VAULT;1.1;AES256` ciphertext (`orbit-delivery-29.diff:6, 198, 390`).
  - The C# properties are stored with `required` getters/setters - no `[JsonIgnore]` for logging suppression visible in the diff. If the provisioner has any "dump settings on startup" or DI-options logger, the token will be logged in plaintext. The diff does not include that code so I can't confirm either way; QA should grep the running service journal for the token value after deploy (see test plan).
  - The legacy go path uses `os.Getenv` (`orbit-provisioner-193.diff:64-65`) which is fine.
  - The new Jenkinsfile `docker login` uses `withCredentials` + `--password-stdin` - canonical safe pattern; verify in the live console run that nothing leaks.
  - No widened IAM, no auth bypass.
- **Error handling**: If `pypeline_artifactory_token` ansible-vault var is missing on a particular host, ansible templating will render the env line as `AppSettings__PypelineArtifactoryToken=` (empty), the .NET binder will load the empty-string default from `appsettings.json` into the `required` prop without throwing, and the provisioner will ship empty creds in the payload. The VM-side orbit-pypeline bootstrap will then fail at `curl` / `pip install` time. No retry. No detection. **No fail-fast for empty creds anywhere in the diff.**
- **Tests**:
  - Counted zero test files in the three diffs. The `repos/orbit-provisioner/ProvisionerTests/` tree exists per prs.json but received no updates for PR #194 or #193. For wiring-only changes this is defensible but means the contract between `Settings` -> `ConfigurationSecretsPayload` is unverified.
  - Concrete compile risk (not just coverage): the four new C# `required` members may break any existing object-initializer callsite for `Settings` or `ConfigurationSecretsPayload`. If the project still builds clean, those callsites either don't exist or were updated elsewhere - worth confirming.
- **Edge cases**:
  - qa uses `provisioner_secrets.yaml` while dev/prod use `provisioner_secrets.yml` (`orbit-delivery-29.diff:385` vs `5` / `193`). Pre-existing; not introduced. Worth noting that ansible loads both extensions, but a future cleanup typo could lose qa values silently.
  - Cross-repo key naming is consistent: JSON key `PYPELINE_ARTIFACTORY_TOKEN` is identical between the new C# payload (`orbit-provisioner-194.diff:48`) and the legacy go payload (`orbit-provisioner-193.diff:51`). So a VM-side consumer that reads either field name will work whichever provisioner shipped the payload.
  - Field declaration order differs between Go and C# DTOs (Go: username then token; C#: token then username). JSON wire-equivalent, but a sign of uncoordinated authoring on a parity-focused change.
  - Idempotency: re-running ansible just re-templates `provisioner.env.j2` - safe. Re-provisioning a VM rewrites the secrets payload - safe. But the ansible role must restart the systemd unit after templating, otherwise the running provisioner process keeps its stale env until next restart.
  - Rollback path: if 4.19.0 needs to be rolled back to 4.18.x with the new dotnet provisioner active, the old `ConfigurationSecretsPayload` model lacks the new fields - the VM-side consumer behavior when keys are missing is not visible in this diff. Uncertain - need to verify what the VM-side consumer does when the keys are missing.

## Questions for the dev
- PR #193 title says `[PDSBUIL-3626]` (per prs.json) but the file changes (constants/model/ssh adding pypeline artifactory creds in the legacy go path) line up with PDSBUIL-3627's stated goal. The Jira PDSBUIL-3626 ticket should be checked to disambiguate, but at the dev level: is the PR title a typo, or is there a separate PDSBUIL-3626 that this PR was filed under and got grouped here by accident?
- What is the file path the **VM-side consumer** reads the secrets payload from (so QA can verify the keys actually landed on the new master), and what process writes/consumes it - orbit-pypeline bootstrap script or a systemd unit?
- Is there a backfill story for Jenkins masters already provisioned before 4.19.0 - do they need to be re-provisioned, or will an ansible-replay against existing masters inject the creds, or is there an out-of-band script?
- Did the ansible vault password rotate as part of the re-encryption in PR #29, or was the existing vault password reused? If rotated, all consumers (CI, QA workstations, automation) need the new password.
- The legacy go path (PR #193) and dotnet path (PR #194) are both shipping in 4.19.0 - which one is actually used by 4.19.0 provisioning runs in prod? Is there a feature flag or version-pin selecting between them?
- What is the rollback plan if a Jenkins master is provisioned with a bad/expired `pypeline_artifactory_token` in prod - re-trigger provisioning, or hot-patch the VM?
- Does the orbit-provisioner Jenkinsfile's new `docker login` in `prebuild` depend on `artifactory_trellix_cred` already existing as a Jenkins credential on every Jenkins instance that builds the provisioner? If a new build farm is added, this is a hidden prerequisite.
- Are the qa/dev/prod `pypeline_artifactory_*` values the same Artifactory service account, or distinct credentials per env? (Affects blast radius if one leaks.)
- `appsettings.json` defaults the two new keys to empty string (`orbit-provisioner-194.diff:65-66`). Should the provisioner fail-fast at startup if these are empty in a non-dev environment, or is the current "ship empty, let the VM fail later" behavior intentional?
- Is there a Settings logger or DI-options dump anywhere that would write these values to a log line? If yes, please confirm `PypelineArtifactoryToken` is masked.

## What QA should test - concrete plan

**Pre-flight (do once before the run):**
- Confirm I have the ansible-vault password available (check `.claude/settings.local.json` or 1Password) so I can decrypt and verify the vault-only PR #29 changes.
- Confirm `artifactory_trellix_cred` is configured at the right scope on the QA Jenkins instance that builds orbit-provisioner.
- Note the currently-deployed provisioner `BUILDVERSION` on the QA provisioner host (service banner / deployed binary metadata) so I can confirm the upgrade to 1.18.1 actually rolled out.

**Verification steps:**

1. **Vault contents (PR #29):** On the ansible controller, decrypt and inspect each env's secrets file: `ansible-vault view group_vars/qa/provisioner_secrets.yaml --vault-password-file <pwfile>` and assert lines `pypeline_artifactory_token: <non-empty>` and `pypeline_artifactory_username: <non-empty>` are present. Repeat for dev and prod. Also decrypt the *pre-merge* version of the file and diff plaintexts to confirm only the two new keys were added and no existing secret value was rotated/dropped (re-encrypted-blob diffs hide accidental key deletion).
2. **Provisioner build (PR #193):** Trigger the orbit-provisioner Jenkins build on QA, watch the `prebuild` stage console for `Login Succeeded` against `artifactory.trellix.com`, and confirm the produced artifact path is `ORBIT_TEST-local/ORBIT-PROVISIONER-1.18.1`. Confirm the masked password value does not appear in plaintext anywhere in the console.
3. **Provisioner service env after ansible deploy (PR #29):** Deploy the new provisioner build to a QA host via ansible. SSH onto the provisioner host, then run `sudo grep -E '^AppSettings__PypelineArtifactory(Token|Username)=' /etc/orbit/provisioner.env` and assert both lines exist with values of length > 0 (not `=` followed by EOL). Path `/etc/orbit/provisioner.env` is inferred from the `provisioner.env.j2` template + the `provisioner` role - verify the actual deployed path against the role.
4. **Provisioner *process* env (live):** If the ansible role doesn't auto-restart the systemd unit, restart it manually. Then confirm the running process has the new vars: `sudo cat /proc/$(pgrep -f Provisioner)/environ | tr '\0' '\n' | grep PypelineArtifactory`.
5. **Trigger a provision (PR #194):** Trigger `Jenkins Server Provisioning` on `jenkins-qa.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/Generic_Tests/job/JenkinsServerProvisioning/` (URL from plan.json:21). Watch the build through to a successful VM-up status in Radar.
6. **Payload JSON (PR #194):** With `DEBUGLEVEL=4` (already set in the Jenkinsfile), tail the provisioner log during the provision. Confirm the `ConfigurationSecretsPayload` JSON sent over SSH contains the keys `PYPELINE_ARTIFACTORY_TOKEN` and `PYPELINE_ARTIFACTORY_USERNAME` - or, on the VM side, inspect the dropped secrets file (path TBD - ask dev question above): `jq '.PYPELINE_ARTIFACTORY_TOKEN, .PYPELINE_ARTIFACTORY_USERNAME' <file>` should return both non-empty values.
7. **No plaintext token in logs (security):** Run `sudo journalctl -u orbit-provisioner --since '1 hour ago' | grep -iE 'pypelineartifactorytoken|PYPELINE_ARTIFACTORY_TOKEN' | grep -v '\*\*\*'` and assert no plaintext token value appears. If it does, that's a sec defect - raise it.
8. **End-to-end pypeline pull (canonical Jira goal):** On the new Jenkins master, run a job that exercises `orbit-pypeline` (any standard Orbit pipeline). Confirm the pypeline bootstrap successfully pulls from `artifactory.trellix.com` - look in the console for a `200 OK` on the tarball download and absence of `401 Unauthorized`. As an additional spot check, ssh in and run `curl -u $PYPELINE_ARTIFACTORY_USERNAME:$PYPELINE_ARTIFACTORY_TOKEN -I https://artifactory.trellix.com/<pypeline-path>` and assert HTTP 200.
9. **Transition-window parity (PR #193 vs #194):** If both legacy-go and dotnet provisioner builds are still in service for 4.19.0, provision one VM via each, then diff the resulting secrets file on each VM - the two `PYPELINE_ARTIFACTORY_*` lines must be byte-identical in key naming. (See dev question about which provisioner is active in prod.)
10. **Negative test (regression alarm):** Temporarily blank the `pypeline_artifactory_token` in QA vault, redeploy provisioner, re-provision a VM, and document the exact failure signature (provisioner log line, VM-side log line, Radar status). Then restore the vault entry. Current expectation per assessment: silent empty creds, VM-side pypeline call fails with auth error.
11. **Regression on adjacent paths:** Run `BOM Lifecycle` (plan.json:14) and `Radar Validation` (plan.json:140) on the new provisioner build to confirm the wiring change didn't break upstream paths.
12. **Evidence capture:** Screenshot (a) successful provision in Radar, (b) successful pypeline pull in Jenkins console, (c) provisioner journal showing no plaintext token - for the Confluence testing doc.

Jenkins jobs to consider: **Jenkins Server Provisioning** (Generic_Tests, plan.json:21) - primary; **PreReleaseSpotChek** (plan.json:133) - broad Jenkins-master sanity; **Vault Validation** (plan.json:28) - because we're adding a new vault-sourced secret to the pipeline (caveat: clarify whether this case targets ansible-vault or HashiCorp/AWS Secrets Manager - see QA question below).

## Questions for QA (you / Deepanshu)
- Is there an existing validation case that specifically asserts an orbit-pypeline pull from Artifactory on a freshly provisioned Jenkins master? If not, propose adding one under `ProTeTo/Generic_Tests/JenkinsServerProvisioning/` post-provision step called `verify-pypeline-pull` that runs the pypeline bootstrap and asserts a non-401 response from `artifactory.trellix.com`.
- The legacy go provisioner still ships per PR #193. Is QA still validating both provisioner code paths in 4.19.0, or has the legacy path been disabled in QA? If both, we need parity proof from both.
- Does the QA-side `Orbit Release 4.19.0 - Testing Document` in PDSI already have a dedicated row for "artifactory creds present in newly provisioned Jenkins master"? If not, add one citing this ticket.
- The `appsettings.json` defaults the new creds to `""`. Does QA's `Vault Validation` case check that no provisioner setting was deployed with a default-empty secret value? If not, this is a meta-coverage gap. Related: is `Vault Validation` (plan.json:28) actually targeting ansible-vault secret presence, or HashiCorp Vault / AWS Secrets Manager? Clarifying this determines whether it's even relevant coverage for this ticket.
- Do I have the ansible-vault password on my workstation, and is the documented location for it `.claude/settings.local.json` or somewhere in 1Password?
- Does the QA Jenkins instance already have `artifactory_trellix_cred` configured at the right scope for the orbit-provisioner job, or do I need to add it before triggering the 1.18.1 build?
- What is the expected `BUILDVERSION` of the dotnet provisioner currently deployed on QA before this release, and how do I confirm the upgrade to 1.18.1 actually rolled out (service version endpoint, journalctl banner, deployed image tag)?
- Is there a deterministic way to inspect the JSON payload after it lands on the new VM (i.e. is the secrets file kept on disk post-bootstrap, or wiped) or do I need to add temporary logging to capture it?
- If the empty-string fallback ships to a VM in prod, is there a Radar alert / dashboard widget that surfaces "master provisioned but pypeline pull failed", or do I need to write a synthetic monitor?
- Coordination: do I need to coordinate with the dev/team owner before redeploying QA provisioner mid-release, since concurrent provision jobs would race the restart?

## Learning notes for QA
The dotnet provisioner is the .NET 8 service in `repos/orbit-provisioner/Provisioner/` (per `CLAUDE.md` repo map). It coexists in the same repo with the legacy go provisioner at `repos/orbit-provisioner/lib/*.go` - which is why PR #193 and PR #194 land in the same repo with overlapping intent.

**The full deploy chain for this ticket, end to end:**
1. **Ansible-vault** (`group_vars/<env>/provisioner_secrets.{yml,yaml}`) holds the encrypted vault var `pypeline_artifactory_token`.
2. **Ansible role** at `roles/provisioner/` in `repos/orbit-delivery/` templates `provisioner.env.j2` into the systemd service's EnvironmentFile, expanding `{{ pypeline_artifactory_token }}` into `AppSettings__PypelineArtifactoryToken=<value>`. The role should restart the unit after templating; if it doesn't, the new env vars aren't picked up until the next restart - worth confirming on first deploy.
3. **.NET configuration binder** loads env vars at host startup. The double-underscore (`__`) in `AppSettings__PypelineArtifactoryToken` is the section separator: the var binds to the `PypelineArtifactoryToken` property on whichever class is registered under the `AppSettings` section (here, `Settings`). This is the standard `ConfigurationBuilder` convention and is why no explicit binding code appears in the diff.
4. **DI** hands `ISettings` to `Ssh.UploadAsync`, which builds a `ConfigurationSecretsPayload`, serializes it to JSON using the `[JsonPropertyName]` attributes (so the wire keys are `PYPELINE_ARTIFACTORY_TOKEN` and `PYPELINE_ARTIFACTORY_USERNAME` regardless of the C# property casing), and scp's it to the newly provisioned VM as part of the post-provision configuration step.
5. **VM-side**: orbit-pypeline bootstrap reads those keys (file path TBD from dev) and uses them to authenticate `pip install` / `curl` against `artifactory.trellix.com`.

**Why it matters operationally:** every per-product Jenkins master is provisioned through this flow (NPS/CDA do build-node provisioning; the Jenkins master itself is provisioned by orbit-provisioner via Radar's provisioning controller). The master needs orbit-pypeline available to run anything - it's the Python wrapper that drives the actual pipeline stages (see `.claude/knowledge/orbit-lifecycle.md` for the pypeline CLI subcommand tree). Until 4.18.1, orbit-pypeline was either pre-baked into the image or pulled anonymously; the move to authenticated Artifactory means the provisioner is now on the critical path for masters being able to bootstrap at all. A bad `pypeline_artifactory_token` in any env will not break the provisioner itself (it'll happily ship empty values), but it will brick every newly provisioned Jenkins master in that env at first job execution - so the dev-side fix and QA's "confirm pypeline pulls work" check together are the safety net.

## Progress

_Last refreshed: 2026-06-09T12:40:49Z_

**Current state:**
- Jira status: **Ready for Testing**
- Risk (deep-review): **high**
- Correctness verdict: draft is solid
- Completeness verdict: usable but gappy
- Outstanding Questions for dev: **10**
- Outstanding Questions for QA: **10**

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
2. **Adversarial correctness reviewer** independently re-read the diffs and flagged 2 factual issues / 0 hallucinated citations / 3 weak verdicts / 4 missing concerns.
3. **Adversarial completeness reviewer** flagged 5 missing requirements / 3 weak PR summaries / 9 missing test steps / 7 missing dev-questions / 6 missing QA-questions.

Final verdicts:
- Correctness reviewer: draft is solid
- Completeness reviewer: usable but gappy




