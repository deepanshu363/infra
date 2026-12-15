# PDSBUIL-3515 - Migrate the Orbit Jenkins master template build from vSphere/CentOS to GCP/Rocky Linux (Packer HCL)

**Jira:** [PDSBUIL-3515](https://enterprisetools.atlassian.net/browse/PDSBUIL-3515) | Status: **Done** | Updated: 2026-05-28T15:02:07.071-0400 | Refreshed: 2026-06-09T12:40:49Z | Assignee: Rouslan Placella

## Purpose
This ticket rewires the CI/CD pipeline that bakes the Orbit Jenkins **master template** - the golden image that `orbit-provisioner` (the C# service under `repos/orbit-provisioner/Provisioner/GCP/GcpProvisioner.cs`) clones every time someone provisions a new per-product Jenkins server through Orbit Radar. The old pipeline used Packer's JSON syntax to build a CentOS Stream 9 VM on the on-prem `interop-vc01` vSphere cluster; the new pipeline uses Packer HCL to build a Rocky Linux 9 image on GCP under project `svc-orbit-dev-11`, registers an instance template via `gcloud`, and switches the executor from `ubuntu_with_packer` to a new `packer_and_gcloud` build node whose Dockerfile is added under `ubuntu2404/`. The sibling pipeline-common PR is a small submodule-handling fix for `checkoutBuildSHA` so the new Jenkinsfile (which depends on submodules for `orbit_pypeline`) actually pulls them.

Critically, this image is consumed downstream by `orbit-provisioner`. The provisioner must already know (or be updated separately) to look up GCP `compute instance-templates` in family `orbit-jenkins-server` instead of the legacy vSphere `OrbitJenkinsMasterRef/snapshot` template - whether that wire-up is part of PDSBUIL-3612/3605/3632 or a separate ticket is a deployment-ordering question worth confirming. Until the provisioner side is consuming the new template, this image will sit unused.

## Issue / Core problem
The Jira description is one line: "Modify the existing ansible pipeline to use the new dotnet provisioner service." The PR title is more honest: "Cumulative update for gcp template builds." The on-prem vSphere builder is being retired as part of the GCP migration tracked elsewhere in 4.19.0 (PDSBUIL-3612/3605/3632). Without this PR the Jenkins master template can no longer be rebuilt - the vSphere creds, ISOs, kickstart, datastore, and network are all going away. A secondary problem: `pipeline-common`'s `utils.groovy:checkoutBuildSHA` did not configure git submodules, so the new Jenkinsfile (which expects `roles/orbit/files/orbit_pypeline` to be populated via submodule) would have checked out an empty directory.

## Requirements (what "done" means)
- Jenkins master VM template is built on GCP, not vSphere.
- Packer config moves from JSON (`packer/centos.json`) to HCL (`packer.pkr.hcl`) using the `googlecompute` plugin.
- The build is driven from a new build node image (`ubuntu2404`) that ships Packer 1.15.0, the `googlecompute v1.2.1` + `ansible` Packer plugins, and `google-cloud-cli`.
- The new `packer_and_gcloud` Docker image **must be built and published first** (via the `ubuntu2404/Jenkinsfile`), and at least one Jenkins agent must carry the `packer_and_gcloud` label before the master-legacy Jenkinsfile can be run. Order matters: ubuntu2404 image build -> agent labelled and online -> master-legacy Jenkinsfile.
- GCP credentials `gcp_service_account` and `github_token_for_packer_plugins` must be provisioned as Jenkins string credentials in every environment (QA and PROD) before this Jenkinsfile can succeed - one-time bootstrap not visible in the diff.
- The build node's container service account must have IAP-tunnel access (`roles/iap.tunnelResourceAccessor`) and network reachability to subnet `svc-orbit-dev-11-subnet-provision-us-central1-01`, because `use_iap = true` + `omit_external_ip = true` make IAP the only ingress path to the builder VM.
- After the image is baked, a GCP instance template (`orbit-jenkins-<version-with-dashes>`) is registered automatically.
- The ansible-galaxy role rename from `it-compliance` -> `compliance` (per README change) must be reflected in `requirements.yml` and the role must actually resolve.
- The `orbit_pypeline` submodule must be clonable via HTTPS - either anonymously on `github.trellix.com` or via creds the build node has wired into git config.
- `checkoutBuildSHA` in pipeline-common honours git submodules and pulls LFS objects.
- The Jenkins build SHA reaches the build instead of an arbitrary `SOURCE` branch param.
- The new template VM has the `orbit` user, sudo NOPASSWD, `orbit.key.pub` authorized for `orbit` and `root`, and `PermitRootLogin prohibit-password`.

## What dev changed - per PR

### PR #363 [orbit-jenkins-master-legacy]: "[PDSBUIL-3515] Cumulative update for gcp template builds"

This is effectively a two-stage release inside a single PR: (a) build the new Docker build-node image and publish it (via the new `ubuntu2404/Jenkinsfile`), and (b) repoint the master-legacy Jenkinsfile at the new agent label and a fully GCP-native Packer flow. (a) must land in QA Jenkins first or (b) will queue forever with "no node matches label `packer_and_gcloud`".

**Files touched (full diff inspected):**
- `.gitmodules` (diff line 9) - `orbit_pypeline` submodule URL switched from SSH (`git@github.trellix.com:...`) to HTTPS (`https://github.trellix.com/trellix-utilities/orbit-pypeline.git`) to match build-node creds.
- `Jenkinsfile` - heavy rewrite:
  - `env.BUILDVERSION='4.18.0'` is unchanged (diff line 18). This same value flows into `VERSION = env.BUILDVERSION + '.' + env.ORBIT_BUILD_NUMBER` (diff line 74) and ends up in the GCP image name as `orbit-jenkins-4-18-0-<build>` even though the PR ships in 4.19.0. Likely a missed bump - flagged to dev below.
  - `node('ubuntu_with_packer')` -> `node('packer_and_gcloud')` (diff line 52).
  - `SOURCE` parameter removed; replaced by `buildProfile.checkoutBuildSHA('.')` (diff line 59) - relies on the pipeline-common change in PR #729.
  - `DEBUGLEVEL` promoted from hard-coded env to a build parameter; new `PACKER_LOG` parameter added (diff lines 34-43).
  - All HTTP proxy env vars (`WEB_GATEWAY`, `NO_PROXY`, etc.) removed - GCP build nodes have direct egress (diff lines 67-69 old, 82-84 old).
  - vSphere creds (`interop_vsphere`) and `artifactory_trellix_cred` removed; replaced with `github_token_for_packer_plugins` (string, diff lines 111-114) and `gcp_service_account` (string, diff lines 115-118).
  - Adds `writeFile(file: 'gcp-creds.json', text: env.GCP_SERVICE_ACCOUNT_JSON)` (diff line 121) then `gcloud auth activate-service-account --key-file=gcp-creds.json` and `gcloud config set project "svc-orbit-dev-11"` (diff lines 122-123).
  - Packer command changes from `packer validate/build ... packer/centos.json` to `packer init/validate/build ... packer.pkr.hcl` (diff lines 127-129). `vm_name` var dropped, `version` var added.
- `README.md` - prunes the entire vSphere/secrets/gpg-decrypt section. Two non-cosmetic notes: the role `it-compliance` is renamed to `compliance` (diff line 203 new) - confirm `requirements.yml` matches; and the runtime-provisioning section silently drops the `ADMIN_PASS` env-var requirement (old diff lines around 209-218 removed), implying `configure.py` no longer needs that env at runtime. That is a behaviour change in the run-time provisioning contract, not just docs.
- `packer.pkr.hcl` (new, 92 lines) - declares `googlecompute` source `orbit-jenkins`. Key constants in the `locals` block (diff lines 247-254): project `svc-orbit-dev-11`, region `us-central1`, zone `us-central1-a`, network `svc-orbit-dev-11-purple-localvpc1`, subnet `svc-orbit-dev-11-subnet-provision-us-central1-01`, hard-coded resource-manager tag `tagKeys/281484344845531=tagValues/281480726804098`. The variable is `gcp_credentials_json` (not `gcp_service_account_json`) and is marked `sensitive = true` at diff line 242. Source image is `rocky-linux-9` from `rocky-linux-cloud` (diff lines 275-276); machine type `e2-medium`; 40 GiB pd-balanced root; `use_iap = true`, `use_internal_ip = true`, `omit_external_ip = true`. Output image labelled `released = "false"`; `enable-oslogin = "true"` metadata. Packer SSHes in as `ssh_username = "rocky"` (diff line 278); the ansible provisioner also runs as `user = "rocky"` (diff line 305). The post-processor (`shell-local`, diff lines 313-324) shells out to `gcloud compute instance-templates create` to register the template in the same region.
- `packer/centos.json` (deleted, 80 lines) - the entire vSphere builder including `interop-vc01.beaeng.mfeeng.org` and the CentOS-Stream-9 ISO path.
- `packer/ks.cfg` (deleted, 49 lines) - kickstart file no longer needed because the GCP source image is a pre-baked Rocky Linux 9 cloud image.
- `playbook.yml` - removes `artifactory_user/_pass`, all `jenkins_proxy_*` vars, and the entire `environment:` proxy block (diff lines 472-500). Note: the diff drops `artifactory_user`/`artifactory_pass` from the playbook but does not touch the geerlingguy.jenkins / orbit role files - if those roles still reference these vars via `lookup`, they will now receive empty values. Worth grepping the roles before signoff.
- `roles/centos/files/dev.pub` and `m2m.pub` deleted (RSA m2m+dev keys); new single ed25519 key `orbit.key.pub` added at diff lines 515-521 (`jenkins@orbit.corp.entsec.com`).
- `roles/centos/tasks/main.yml` - replaces the old "add m2m & dev keys, upgrade all yum packages" tasks with: create `orbit` group (diff lines 531-534), create `orbit` user with `password: "{{ lookup('env','ADMIN_PASS') | password_hash('sha512') }}"` (the password line itself is at diff line 546, full task block diff lines 543-550), authorize `orbit.key.pub` for both `orbit` (diff lines 556-564) and `root` (diff lines 566-575), drop a sudoers file `/etc/sudoers.d/orbit` with `orbit ALL=(ALL) NOPASSWD:ALL` mode `0440` validated by `visudo -cf` (diff lines 583-588). New task forces `PermitRootLogin prohibit-password` in sshd_config - regexp at diff line 599, the `line:` directive at diff line 600 (task block diff lines 596-601).
- `roles/orbit/files/jcasc/aws-secrets.j2` renamed to `aws-secrets.yaml`; the `clientConfiguration.proxyHost/proxyPort/nonProxyHosts` block is stripped (diff lines 613-620). Corresponding `template:` task "set aws nonProxyHosts" removed from `roles/orbit/tasks/main.yml` (diff lines 639-645). Because the `.j2` -> `.yaml` rename strips all Jinja substitution capability, any other call site that referenced `aws-secrets.j2` will now miss the file - confirm by grepping the repo for `aws-secrets.j2`.
- `roles/orbit/files/orbit_pypeline` submodule bumped from `bcd2ceda` -> `88bf552c` (diff line 629).
- `roles/orbit/tasks/main.yml` adds (diff lines 653-667): create `/usr/local/orbit/python/bin/` directory and symlink `/usr/bin/python` -> `/usr/local/orbit/python/bin/python` so `orbit_pypeline` finds a Python interpreter at the path it expects.
- `ubuntu2404/Dockerfile` (new, 25 lines, diff starts line 677) - based on `artifactory.trellix.com/orbit-docker-local/orbit-slave/ubuntu2404:v1.2.0`. Downloads Packer 1.15.0 (pinned), installs `googlecompute v1.2.1` (pinned) + `ansible` (unpinned) plugins as the `orbit` user, symlinks python->python3, installs `google-cloud-cli` and `ansible` via apt **without version pins**. The Dockerfile keeps `HTTP_PROXY=http://proxy.ess.gslb.entsec.com:9090` set at build time (diff lines 682-683) even though the Jenkinsfile strips proxy at runtime - intentional? Build happens behind corp proxy, run happens in GCP.
- `ubuntu2404/Jenkinsfile` (new, 29 lines, diff starts line 708) - one-shot `orbitDocker` build using the `orbit_image_builder` agent and a `image_tag` parameter. No tests/lint.
- `ubuntu2404/README.md` (new, 5 lines) - one-line description.

**In plain English:** Retire the vSphere/CentOS path entirely - new pipeline builds the Jenkins master template as a Rocky Linux 9 image inside GCP project `svc-orbit-dev-11` using Packer HCL, then registers it as a `gcloud compute instance-template`. A purpose-built Ubuntu 24.04 Docker build node carrying Packer + gcloud is added in the same PR and must be published first.

### PR #729 [pipeline-common]: "trim trailing whitespace / make submodules recursive in checkoutBuildSHA"

This is a tiny pipeline-common patch with a global blast radius. The `git.groovy` change is cosmetic (trailing commas in `gitClone`'s extension list at diff lines 5-15) - but the file itself, `gitClone`, already had submodule recursion. So the real change in `utils.groovy:checkoutBuildSHA` brings `checkoutBuildSHA` into parity with `gitClone`'s existing behaviour. That parity is what unblocks the new master-legacy Jenkinsfile.

**Files touched (full diff inspected):**
- `vars/git.groovy` diff lines 5-15 - cosmetic: adds trailing commas after `trackingSubmodules: false` and after the `[...]` extension entry inside `gitClone`. No behaviour change.
- `vars/utils.groovy` diff lines 20-37 - the substantive change. Inside `checkoutBuildSHA`, the `extensions: scm.extensions + [...]` list grows from `[CloneOption, CheckoutOption]` to also include `GitLFSPull` and a `SubmoduleOption` with `disableSubmodules: false, parentCredentials: true, recursiveSubmodules: true, trackingSubmodules: false`. This is what makes the new master-legacy Jenkinsfile's `buildProfile.checkoutBuildSHA('.')` actually pull `roles/orbit/files/orbit_pypeline` - and what makes every other consumer of `checkoutBuildSHA` start recursing submodules and pulling LFS.

**In plain English:** Tiny pipeline-common patch so `checkoutBuildSHA` recurses into git submodules and pulls LFS objects, which the new orbit-jenkins-master-legacy Jenkinsfile depends on. Brings `checkoutBuildSHA` into parity with `gitClone`'s existing behaviour, but at the cost of changing behaviour for every other caller.

## What LLM (me) thinks - assessment

Verdict: **minor gap (specify)** - the implementation is internally coherent and matches the larger 4.19.0 GCP migration, but several things make me twitchy.

- `Jenkinsfile:121` writes `gcp-creds.json` to the workspace and never deletes it. `writeFile(file: 'gcp-creds.json', text: env.GCP_SERVICE_ACCOUNT_JSON)` leaves the raw service-account JSON on the build node workspace after the stage; if the workspace isn't wiped on every build (Jenkins default does not clean workspace unless configured), the next job to land on `packer_and_gcloud` will see the file. Recommend either `sh 'rm -f gcp-creds.json'` in a `finally` block or wrapping the whole thing in `dir(tempfile())`.
- `Jenkinsfile:18` still says `env.BUILDVERSION='4.18.0'`. This PR ships in 4.19.0, and the value flows into the GCP image name. Either the constant should be bumped, or the version derivation should not come from a hardcoded env literal in the first place.
- `packer.pkr.hcl` diff line 254 hard-codes the GCP resource-manager tag `tagKeys/281484344845531=tagValues/281480726804098`. Tag IDs are project-scoped and opaque - if this template is ever pointed at a non-dev project the tag application will 404 or fail. Uncertain - need to verify whether the tag is intentionally pinned because the builder is dev-only.
- `roles/centos/tasks/main.yml` diff line 546 creates the `orbit` user with `password: "{{ lookup('env','ADMIN_PASS') | password_hash('sha512') }}"`. The password is read from env at *image-bake* time, so every Jenkins server provisioned from this template starts with the same `orbit` password hash. Combined with `PermitRootLogin prohibit-password` (diff line 600) and the orbit-key trusted for both `orbit` and `root`, key-based login is the only path in - which is fine - but rotating that password requires a full template rebuild. Worth confirming the team knows.
- `Jenkinsfile:127` runs `packer init packer.pkr.hcl`. The Dockerfile already pre-installs the `googlecompute v1.2.1` and `ansible` plugins as the `orbit` user. The `init` will re-resolve from `releases.hashicorp.com` over the network on every build. Whether the pre-bake was meant as an offline guarantee or just a build-speed optimization is unclear from the code; either way, `init` defeats any offline benefit on every run. Not a defect, an observation.
- The pipeline-common PR #729 cleanly enables submodules in `checkoutBuildSHA`. The risk it introduces is global: *every* caller of `checkoutBuildSHA` will now recurse submodules and run LFS pull. Repos with no submodules: no-op. Repos with broken/deleted submodule refs or no git-lfs installed will now hard-fail the checkout. Worth a Spock run plus a smoke per major consumer.

## Cross-check (security / errors / tests / edges)

- **Security**:
  - `gcp-creds.json` left in workspace after build (`Jenkinsfile:121`) - minor leak risk; see above.
  - Service-account JSON is sourced from a Jenkins string credential (`gcp_service_account`, `Jenkinsfile:115-118`) - correct, not in plaintext in SCM.
  - `roles/centos/tasks/main.yml` diff line 546 uses `ADMIN_PASS` from env at bake time and `password_hash('sha512')` - hash, not plaintext, ends up in `/etc/shadow`. Acceptable.
  - `gcp_credentials_json` Packer variable marked `sensitive = true` (`packer.pkr.hcl` diff line 242) - good, Packer logs should mask it. Verify masking actually happens when the variable is sourced from `env("GCP_SERVICE_ACCOUNT_JSON")`.
  - New `orbit.key.pub` is ed25519 from `jenkins@orbit.corp.entsec.com` - replaces the old m2m+dev RSA keys. No private key in the diff (correct).
  - Packer SSHes in as `rocky` (diff lines 278, 305) - the default Rocky 9 cloud user with sudo NOPASSWD by default. Required for `become: true` in `playbook.yml` (diff line 473). Means anyone who hijacks the build process has full root on the in-flight VM. Not a defect, but the attack surface during bake is the `rocky` user, not `orbit`.
- **Error handling**:
  - No `try/finally` cleanup around `gcp-creds.json` - if Packer crashes the file stays.
  - `gcloud config set project "svc-orbit-dev-11"` hard-codes the project name; if the SA's JSON points at a different project there is no validation.
  - The submodule URL switch in `.gitmodules` (diff line 9) to HTTPS relies on the build node having either anonymous read or Jenkins-stored creds for `github.trellix.com`. If the build node can't read anonymously this will hard-fail.
  - No pre-check for the existence of `orbit-jenkins-<version>` before `gcloud compute instance-templates create` runs - duplicate name will fail the create. Question for dev.
- **Tests**:
  - **Zero test files** in either diff. No Spock test for the `utils.groovy` submodule change; no smoke for Packer HCL syntax. The new `ubuntu2404/Jenkinsfile` ships with no test/lint step. The PR is purely infra. The QA plan must cover this externally - flagged in the plan.json as "pipeline-common Spock tests" and "PreReleaseSpotChek".
- **Edge cases**:
  - Image-name math: `local.version = replace(var.version, ".", "-")` produces `4-18-0-<build>` (because of the BUILDVERSION bug). `image_name = "orbit-jenkins-<version-dashes>"`. For current build numbers this is ~25 chars - well under GCP's 63-char limit. If build numbers grow past 5-6 digits *and* the version prefix grows, the limit could matter; for current dimensions it is safe.
  - Old Jenkinsfile had a `master` branch fork in the template name (`SOURCE.split('@')[1] == "master" ? ...`). New flow uses one naming scheme and the `SOURCE` param is gone, so multi-branch builds via this pipeline aren't supported - the README does not call out the loss.
  - `use_iap = true` + `omit_external_ip = true` means the build container needs IAP-tunnel reachable to the builder VM. If the `packer_and_gcloud` container's service account lacks `roles/iap.tunnelResourceAccessor` this will fail with `Error connecting to IAP`.
  - pipeline-common change is **global** - every existing consumer of `checkoutBuildSHA` gets submodule + LFS recursion. Some build nodes may not have `git-lfs` installed; some repos may have stale submodule refs that previously failed silently. Both will surface as hard failures now.
  - The post-processor's `gcloud compute instance-templates create` will fail on duplicate name on rebuild of the same `<version>.<build>`. No cleanup or `--quiet` `delete` is present.

## Questions for the dev

- `Jenkinsfile:121` writes `gcp-creds.json` to the workspace and never cleans it up - intentional, or should it move into a `try { ... } finally { sh 'rm -f gcp-creds.json' }` block?
- `Jenkinsfile:18` still hardcodes `env.BUILDVERSION='4.18.0'` even though this PR ships in 4.19.0. Missed bump, or is `BUILDVERSION` deliberately decoupled from the release version?
- `packer.pkr.hcl` diff line 254 hard-codes `tagKeys/281484344845531=tagValues/281480726804098` - is this dev-only by design, or should it lift to a variable so prod/qa templates can use their own tags?
- pipeline-common PR #729 enables submodule recursion + LFS pull in `checkoutBuildSHA` globally - has anyone audited the other ~20 callers to confirm none of them have broken submodule refs or build nodes without `git-lfs` installed?
- The `orbit` user password (`roles/centos/tasks/main.yml` diff line 546) is baked into the image from `ADMIN_PASS` at build time - is there an operational plan to rotate it, or is the expectation "key-only access, password is dead"?
- `Jenkinsfile:127` runs `packer init` on every build even though the Dockerfile already pre-installs the plugins - is this defensive or should it be skipped to keep builds offline-capable?
- Does `gcloud compute instance-templates create orbit-jenkins-<version>` fail on duplicate name? What happens on a re-build of the same `<version>.<build>` - is there cleanup, or do we need to handle this manually?
- What is the expected promotion path for `released=false` -> `released=true`? Is there a separate Jenkins job, a manual gcloud command, or is this label vestigial?
- The `ansible` Packer plugin is pinned to `~> 1` (loose) while `googlecompute` is pinned to `= 1.2.1` (strict). Is the loose pin intentional?
- The Dockerfile installs `google-cloud-cli` and `ansible` via apt with no version pin - is image reproducibility a concern, or is each `ubuntu2404` image build expected to drift?
- `HTTP_PROXY` is set in the Dockerfile (diff lines 682-683) but stripped from the runtime Jenkinsfile - confirm the proxy is needed for the *image build* but not for the *image runtime* (which is what the diff implies).
- Has the `compliance` role (README new diff line 203, renamed from `it-compliance`) been published under that exact name?
- Will the old vSphere `OrbitJenkinsMasterRef/snapshot` template be left in place, deleted, or marked deprecated? If left in place, what prevents the provisioner from accidentally using it?
- The image-name pattern is `orbit-jenkins-<version-with-dashes>`. Does the provisioner look up by family (`orbit-jenkins-server`) or by exact name? Family lookup gets the latest image which may be `released=false` - is that desired?

## What QA should test - concrete plan

1. **Build the new build-node image first.** Trigger the `ubuntu2404` job on `jenkins-qa.orbit.corp.entsec.com`. Confirm it pushes `orbit-pipelines/ubuntu2404:<image_tag>` to `artifactory.trellix.com/orbit-docker-local/`. Verify the `orbit` user inside the image has `~/.packer.d/plugins/github.com/hashicorp/googlecompute/` populated (`docker run --rm <image> ls /home/orbit/.packer.d/plugins/github.com/hashicorp/`).
2. **Reproducibility check.** Re-run the `ubuntu2404` job a second time with no changes and confirm the resulting image digest differs only by metadata. Note that `google-cloud-cli` and `ansible` are installed via apt without pins, so drift is expected over time.
3. **Verify a `packer_and_gcloud` Jenkins build node label exists** in QA Jenkins. Open `jenkins-qa.orbit.corp.entsec.com/computer/` and confirm at least one online node carries the `packer_and_gcloud` label. If absent, the master-legacy Jenkinsfile (`Jenkinsfile:52`) will never start.
4. **Run the orbit-jenkins-master-legacy template build** on QA Jenkins. In the console log search for:
   - `Activated service account credentials for: [svc-orbit-...@...iam.gserviceaccount.com]` from `gcloud auth activate-service-account`.
   - `packer init packer.pkr.hcl` followed by `packer validate` success.
   - `googlecompute: Creating instance...` and an internal IP only (no external).
   - Packer SSHes in as `rocky` user, the ansible provisioner runs and creates `orbit` user during the bake.
   - Final `gcloud compute instance-templates create orbit-jenkins-4-18-0-<build>` succeeding (or `4-19-0-...` if the BUILDVERSION bug is fixed before release).
5. **Verify the resulting GCP artifacts** in `svc-orbit-dev-11`:
   - `gcloud compute images list --project svc-orbit-dev-11 --filter="family=orbit-jenkins-server"` shows the new image with label `released=false`.
   - `gcloud compute instance-templates list --project svc-orbit-dev-11 --filter="name~orbit-jenkins-4-1"` shows the registered template.
   - Hard-coded resource-manager tag is actually applied: `gcloud compute instance-templates describe orbit-jenkins-<v> --format='value(properties.resourceManagerTags)'` should show the tag binding, not be silently dropped.
6. **Promotion path smoke.** Try `gcloud compute images add-labels orbit-jenkins-<v> --project svc-orbit-dev-11 --labels=released=true` to confirm the label flip works - or document which separate Jenkins job owns this promotion and run that.
7. **Provisioner end-to-end (the true acceptance test).** Trigger an Orbit Radar "New Jenkins Server" provisioning request that targets template family `orbit-jenkins-server` and confirm a working Jenkins VM comes up. Until this passes, everything else is unit-of-infrastructure.
8. **Smoke a Jenkins server from that template** and confirm:
   - The provisioned VM has the `orbit` user (`ssh orbit@<ip>` using `orbit.key`).
   - SSH as `root` using `orbit.key` works (key-based root login allowed by `PermitRootLogin prohibit-password`); SSH as `root` with a password is rejected.
   - `PermitRootLogin prohibit-password` is present in `/etc/ssh/sshd_config`.
   - `/etc/sudoers.d/orbit` exists with mode `0440` and `visudo -cf /etc/sudoers.d/orbit` returns clean.
   - `/usr/local/orbit/python/bin/python` is a symlink.
   - `roles/orbit/files/orbit_pypeline` content exists on disk (proves submodule was checked out at bake time).
   - Run `/home/orbit/configure.py` end-to-end without setting `ADMIN_PASS` (README says it's no longer required) and confirm JCasC bootstrap completes.
9. **Verify workspace hygiene.** SSH onto the build node after a successful build and `find <workspace>/orbit-jenkins-master-legacy/ -name gcp-creds.json` - if present, file the leak as a follow-up. Also test whether a manual `gcloud auth revoke` is needed at end-of-job.
10. **Negative tests:**
    - Point the Jenkinsfile at a missing `gcp_service_account` credential (or a SA without `roles/iap.tunnelResourceAccessor`) and verify the failure is loud, not silent.
    - Delete a previously-baked `orbit-jenkins-<version>` image and instance-template, then re-trigger to confirm the clean first-time-publish path. Then re-trigger again immediately to see what happens on duplicate-name create.
    - Kill the `shell-local` post-processor mid-run (or simulate gcloud failure) and confirm cleanup: either the image is rolled back or the failure is loud enough that QA knows a stale image+template pair exists.
11. **Validate ansible role rename.** Grep `requirements.yml` in orbit-jenkins-master-legacy for the role name; run `ansible-galaxy install --force -p roles -r requirements.yml` on the build node and confirm `roles/compliance/` is populated (or whichever name actually resolves).
12. **Submodule HTTPS clonability.** Manually attempt to clone the `orbit_pypeline` submodule from a fresh checkout on the build node (no Jenkins creds in env) to confirm whether HTTPS anonymous access works on github.trellix.com or if creds are silently picked up from a global git config.
13. **Test pipeline-common #729 in isolation.** Run **pipeline-common Spock tests** in QA. Then trigger one job per consumer category of `checkoutBuildSHA` (radar-backend, radar-client, orbit-provisioner) to confirm none broke under recursive submodule + LFS.
14. **Per-environment isolation for pipeline-common.** Confirm `PIPELINE_COMMON_VERSION` is opt-in. Run one job that pins `PIPELINE_COMMON_VERSION=development` (gets #729) and one that pins to a prior stable version, to prove the change can be backed out per-consumer.
15. **LFS dereference check.** After running any consumer of `checkoutBuildSHA` post-#729 against a repo with LFS, run `git lfs ls-files` in the workspace and confirm pointers were dereferenced. Confirm `git-lfs` is installed on all relevant build nodes.

**Jenkins jobs to consider:**
- `pipeline-common Spock tests` (https://jenkins-qa.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/GeneralTesting/job/PipelineCommonSpock/)
- `PreReleaseSpotChek` (https://jenkins-qa.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/PreReleaseSpotChek/)
- `Jenkins Server Provisioning` (https://jenkins-qa.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/Generic_Tests/job/JenkinsServerProvisioning/)
- `Jenkins Validation` (https://jenkins-qa.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/Generic_Tests/job/JenkinsValidation/)

## Questions for QA (you / Deepanshu)

- Does QA have GCP console access to project `svc-orbit-dev-11` to verify image and instance-template land? If not, all evidence comes from build logs - no out-of-band verification.
- Is there a QA-side equivalent of `svc-orbit-dev-11` (e.g. `svc-orbit-qa-11`) that we should rebuild against, or does this Jenkinsfile only ever target the dev project? If the latter, what is QA's strategy when prod-style configs need testing?
- Is there an existing Jenkins job that *only* exercises the Packer-based template-build flow end-to-end (build image -> register template -> provision from it)? If not, propose `ProTeTo/Generic_Tests/JenkinsTemplateBake`.
- What is the Orbit Radar / orbit-provisioner test harness that exercises "provision a new Jenkins server from a freshly-baked template"? Is it `JenkinsServerProvisioning` or something else?
- Does QA have a documented check for "build node workspace not leaking secrets"? The `gcp-creds.json` write at `Jenkinsfile:121` is the kind of thing a periodic workspace audit would catch but a functional smoke would not.
- The `ubuntu2404` build-node image is the vehicle for this entire pipeline. Do we have a `BasicAnyNodeTest`-style smoke that runs *on the `packer_and_gcloud` label specifically*? If not, add one to the baseline.
- The plan.json maps PDSBUIL-3515 only to `pipeline-common Spock tests` (rule `pipeline-common-other`). It does not propose any of the Jenkins template-bake jobs. Should `JenkinsServerProvisioning` and `PreReleaseSpotChek` be explicitly noted as covering this ticket too? Should `.claude/skills/map-prs-to-validation/rules.json` get a rule for `packer.pkr.hcl` / `**/*.hcl` paths?
- Does QA have a way to verify the `GitLFSPull` change doesn't make any Spock test slower or time out on a fresh checkout? Some build nodes may not have `git-lfs` installed at all.
- Is there a smoke for "orbit_pypeline submodule HTTPS clone works on the build node" that runs independently of the master-legacy build? If `github_token_for_packer_plugins` is also being used for git, this is a credential-availability question.

## Learning notes for QA

The Orbit Jenkins **master template** is the golden image cloned by `orbit-provisioner` (the C# service in `repos/orbit-provisioner/Provisioner/GCP/GcpProvisioner.cs`, see `.claude/knowledge/orbit-architecture.md`) every time someone provisions a new per-product Jenkins server through Orbit Radar. Before this PR that template was a CentOS VM living in vSphere; now it is a GCP `compute image` in project `svc-orbit-dev-11`, family `orbit-jenkins-server`, plus a matching `instance-template` registered by the post-processor at `packer.pkr.hcl` diff line 313.

The runtime order of the bake is:

1. Packer brings up a fresh Rocky 9 cloud image as the default `rocky` user, IAP-only ingress, no external IP.
2. `centos` role runs: creates `orbit` group + `orbit` user (password hashed from `ADMIN_PASS` env at bake time), authorizes `orbit.key.pub` for both `orbit` and `root`, drops `/etc/sudoers.d/orbit` with NOPASSWD, hardens sshd to `PermitRootLogin prohibit-password`. Other tasks lower in the same role (lines past the diff window) handle the AddressFamily inet line and cert downloads.
3. `jenkins` + `geerlingguy.jenkins` roles install Jenkins 2.541.1 on port 8080.
4. `orbit` role drops jcasc configs (now including the un-templated `aws-secrets.yaml` - copied as-is via the `copy` task at `roles/orbit/tasks/main.yml` lines 47-56, NOT via the removed `template:` task), the orbit_pypeline submodule contents, and the python symlink at `/usr/local/orbit/python/bin/python`.
5. Packer's shell-local post-processor runs `gcloud compute instance-templates create` to register the template.

Why `aws-secrets.j2` became `aws-secrets.yaml`: the only substituted Jinja value in that file was the AWS SDK's `nonProxyHosts` list. Once the proxy block is gone, there's nothing left to template, so the file becomes a static YAML copied as-is. The old `template:` task is replaced by the `copy` task already in `roles/orbit/tasks/main.yml`. If a future change needs to substitute anything in this file, the `.j2` extension and the `template:` task would both have to come back.

Runtime per-instance config happens later via `configure.py` (referenced in `README.md:14` new) which the provisioner SSHes in and runs. Note the README also dropped the `ADMIN_PASS` env-var requirement for `configure.py`, implying that script no longer needs that env at runtime.

The pipeline-common piece (#729) is much smaller scope but much broader blast radius: `pipeline-common/vars/utils.groovy:checkoutBuildSHA` is called by virtually every Orbit Jenkinsfile (see `.claude/knowledge/groovy-vars.md`). Before #729 it ignored submodules; after #729 it recurses them and pulls LFS - bringing it into parity with `gitClone`'s already-existing behaviour. The change is correct and required for master-legacy to work, but it is a global behaviour change for every consumer. Operationally this lands inside the standard Orbit build lifecycle (NPS provisions build node -> pypeline kicks off -> Jenkinsfile runs `checkoutBuildSHA`) documented in `.claude/knowledge/orbit-lifecycle.md`. The Spock suite under pipeline-common is the only fast feedback loop; PreReleaseSpotChek is the slower full-fleet sanity.

## Progress

_Last refreshed: 2026-06-09T12:40:49Z_

**Current state:**
- Jira status: **Done**
- Risk (deep-review): **high**
- Correctness verdict: draft has minor issues
- Completeness verdict: usable but gappy
- Outstanding Questions for dev: **14**
- Outstanding Questions for QA: **9**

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
2. **Adversarial correctness reviewer** independently re-read the diffs and flagged 5 factual issues / 0 hallucinated citations / 3 weak verdicts / 5 missing concerns.
3. **Adversarial completeness reviewer** flagged 5 missing requirements / 4 weak PR summaries / 9 missing test steps / 8 missing dev-questions / 6 missing QA-questions.

Final verdicts:
- Correctness reviewer: draft has minor issues
- Completeness reviewer: usable but gappy




