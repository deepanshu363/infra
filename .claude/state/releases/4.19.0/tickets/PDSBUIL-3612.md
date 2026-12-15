# PDSBUIL-3612 - Rewrite the Google-delivered orbit-provisioner into a clean .NET service and rework Jenkins-template build / deploy

**Jira:** [PDSBUIL-3612](https://enterprisetools.atlassian.net/browse/PDSBUIL-3612) | Status: **Ready for Testing** | Updated: 2026-05-28T15:27:01.041-0400 | Refreshed: 2026-06-09T12:40:49Z

## Purpose
The orbit-provisioner is the service that **Radar invokes (via a RabbitMQ queue) when a user clicks "Provision Jenkins" in the Radar UI** to spin up, configure, restart, or destroy a per-product Jenkins controller VM in GCP. Google originally delivered it as five separate Docker images (api, provision, configure, destroy, restart) glued together via RabbitMQ, with global static utility classes and copy-paste code throughout.

This ticket consolidates that into a single .NET 8 service with proper dependency injection, adds a Serilog/GCP-formatted log pipeline, replaces vSphere/govmomi assumptions with native GCP plumbing (instance templates, address management, multi-template naming), refactors the SSH/SFTP path behind a mockable factory, ships GCP Ops Agent + logrotate on the Jenkins master itself, and updates Ansible/packer plumbing to match the new single-image deployment.

It is also the **foundational refactor for the rest of 4.19.0**: PDSBUIL-3627 (artifactory creds), PDSBUIL-3632 (jenkins service accounts), and PDSBUIL-3605 (drop static IPs) all build directly on the rewritten DI'd settings/SSH/template code. Jira summary calls it a refactor ("delivered by google could do with some refactoring"), but the diff is closer to a rewrite.

## Issue / Core problem
The vendor-delivered provisioner was structurally hard to evolve: vSphere-era config (`govmomi_url`, `provision_pool`, `accepted_ips`) still lived in group_vars; logic lived in `static` utility classes (`GceUtils`, `GcpAuth`, `TemplateUtils`, `VmSshScp`) that could not be mocked; templates were assumed to belong to a single hard-coded `orbit-jenkins` family with the label `version` only; five docker images had to be built and orchestrated for what is effectively one queue worker; and Jenkins master logs were not being shipped to GCP. Bug fixes and feature work were all blocked on this refactor landing first.

## Requirements (what "done" means)
- Single `orbit-provisioner/provisioner` Docker image replaces the five legacy images (orbit-provisioner-189.diff:17-66 collapses 5 image builds into 1; `BUILDVERSION` bumped `1.18.0` â†’ `2.0.0`).
- `GcpProvisioner` is a DI-instantiated class implementing `IProvisioner` with constructor-injected `IGceTemplateUtils`, `IGceInstanceUtils`, `IGceAddressUtils`, `ISsh`, `IRadar`, `ISettings`, `ILogger` (orbit-provisioner-189.diff:1213).
- All static `GceUtils`/`GcpAuth`/`TemplateUtils` calls replaced with injected interfaces (orbit-provisioner-189.diff:511 deletes `GceUtils.cs`, :1170 deletes `GcpAuth.cs`).
- Serilog with a GCP-format JSON formatter (orbit-provisioner-189.diff:1340 new `Helpers/GcpLogFormatter.cs`).
- Instance templates discovered by both `name` and `version` labels, so more than one family can coexist (orbit-provisioner-197.diff:33-90 `ParseTemplates` group-by-name; orbit-jenkins-master-legacy-367.diff:18-30 `template_name` packer var).
- Jenkins master VM ships `/var/log/jenkins/*.log` to GCP via the google_cloud_ops_agent role and rotates logs daily (orbit-jenkins-master-legacy-368.diff:67-105 ops-agent config, :136-151 logrotate, :157-194 jenkins user/group/log dir).
- SSH path is factored behind `ISshFactory` with retry + timeout (orbit-provisioner-198.diff:74-179 new factory; :360-368 `SshTimeout` setting).
- New AppSettings env-var contract (`AppSettings__SshKeyPath`, `AppSettings__MaxRetries`, `AppSettings__SshTimeout`, `AppSettings__SshDelaySeconds`, plus the LDAP/BMPM/Radar creds) wired through the Ansible `provisioner.env.j2` (orbit-delivery-22.diff:754-820); the SSH key location on the provisioner host must match `orbit_key_location`.
- Ansible deploys one provisioner systemd unit instead of five (orbit-delivery-22.diff:882-913 single `Restart provisioner` handler; :940 single `Copy provisioner service definitions`; :69 deletes `provisioner_services.yml`).
- New `rabbitmq.env.j2` splits RabbitMQ env from `provisioner.env`; the rabbitmq systemd unit's `--env-file` points at the new file (orbit-delivery-22.diff:861-869). Existing hosts must reload/restart `rabbitmq.service` to pick up the new path.
- Old per-service systemd units / docker containers are explicitly torn down on upgrade (orbit-delivery-22.diff:1007-1039 new `uninstall-old-provisioner.sh`).
- Unit-test coverage carried through the refactor (orbit-provisioner-190.diff adds Mocks.cs, AuthenticationMiddlewareTests, ExceptionHandlingMiddlewareTests; orbit-provisioner-198.diff:373-404 SshFactoryTests, :462-559 rewritten SshTests).
- **Deployment completeness gap**: `provisioner_version` is bumped to `0.0.0.3612.6` only in `group_vars/dev/provisioner.yml` (orbit-delivery-22.diff:107). `group_vars/qa/` (:544) and `group_vars/prod/` (:333) still pin `1.18.0.9` â€” the legacy multi-service version. As written, the playbook will not actually flip QA or prod to the new single-image service. Either the bumps were forgotten or QA/prod rollout is deferred to a follow-up.

## What dev changed - per PR

### PR #189 [orbit-provisioner]: "Provisioner refactoring"
**Headline:** The five legacy services collapse into one `GcpProvisioner` class with DI'd helpers. **Breaking contract change:** queue constants moved from `Utils.Constants` to `Config.Queues` â€” confirm with the dev that the queue *names* themselves are preserved verbatim so Radar (the producer) still talks to the new consumer.

**Files touched:**
- `Jenkinsfile` â€” collapses five `buildAndDeployDockerImage` calls into one `docker.build("orbit-docker-local/orbit-provisioner/provisioner:" + env.BUILDVERSION + "." + env.ORBIT_BUILD_NUMBER)`; bumps `BUILDVERSION` from `1.18.0` to `2.0.0` (orbit-provisioner-189.diff:17-66).
- `Provisioner/Api/ProvisionerController.cs` â€” controller switches from static `ValidatorUtils`/`ProvisionerLogging`/`Message.Serialize*` to injected `IValidator`/`ILogger`/`JsonSerializer`; queue constants move from `Utils.Constants` to `Config.Queues` (orbit-provisioner-189.diff:99-213).
- `Provisioner/Config/PollSettings.cs`, `Provisioner/Config/Queues.cs`, `Provisioner/Config/VmConfiguration.cs` â€” new central config types replacing scattered string consts and the static `VmSize â†’ (HDD, MachineType)` switch (orbit-provisioner-189.diff:234-310).
- `Provisioner/Configure/*.cs`, `Provisioner/Destroy/*.cs`, plus the four `Provision/`, `Restart/` directories â€” entire per-action classes deleted; their bodies fold into `GcpProvisioner.ConfigureVM/DestroyVM/ProvisionVM/RebootVM` (orbit-provisioner-189.diff:311-502 deletions, :1198-1338 rewrite).
- `Provisioner/GCP/GceUtils.cs`, `Provisioner/GCP/GcpAuth.cs` â€” 653-line god-class plus the static GCP-auth helper deleted; replaced by `Libraries/Gce/impl/GceAddressUtils.cs`, `GceInstanceUtils.cs`, `GceTemplateUtils.cs` (orbit-provisioner-189.diff:511-1196 deletions, :1490+ new Gce interface/impl files).
- `Provisioner/Helpers/GcpLogFormatter.cs` â€” new Serilog `ITextFormatter` writing one-line JSON with `severity`/`timestamp`/`httpRequest` blocks tailored to GCP Cloud Logging (orbit-provisioner-189.diff:1340-1485).
- `Provisioner/IProvisioner.cs` (rename) and many `Provisioner/Libraries/I*.cs` + `impl/*.cs` â€” interface-and-impl pattern applied wholesale (`ICda`, `IHash`, `IKubernetes`, `IRadar`, `IRequest`, `ISettings`, `ISigning`, `ISsh`, `ITemplateUtils`, `IValidator`).
- `Provisioner/Models/*` reorganized; `Provisioner/RabbitMQ/AmqpWrapper.cs` moved to `Libraries/impl/AmqpWrapper.cs`; `appsettings.json` and `Provisioner.csproj` updated.
- `ProvisionerTests/**` â€” mirrors the new layout (one xUnit class per impl, `AutoSubstitute` for DI).

### PR #190 [orbit-provisioner]: "Updated unit tests and fixed csharpier integration"
**Headline:** Rebuilds the test tree so the PR-189 refactor is actually covered, wires up `AuthenticationMiddleware` so the controller is now gated (QA needs to know the configured token / header name to call the API directly), introduces typed exceptions, and fixes the wrong-string bug from PR-189 in the configure error path. csharpier pre-commit hook now blocks unformatted commits â€” anyone contributing tests must run it.

**Files touched:**
- `.husky/pre-commit`, `Dockerfile`, `.gitignore` â€” formatting/build hardening (csharpier hook).
- `Provisioner/Libraries/IFileUtils.cs`, `impl/FileUtils.cs` â€” wrapper around `File.Exists` so the key-existence check is mockable.
- `Provisioner/Libraries/ISettings.cs` / `impl/Settings.cs` â€” adds `MaxRetries`, with appsettings default `"MaxRetries": 5` (orbit-provisioner-190.diff:674, 766, 1430).
- `Provisioner/Exceptions/{IProvisionerException, impl/BadRequestException, impl/NotFoundException}.cs`, `Provisioner/Middlewares/ExceptionHandlingMiddleware.cs` â€” typed exceptions â†’ standardized JSON error responses.
- `Provisioner/Models/ProvisionerError.cs`, `Provisioner/Middlewares/AuthenticationMiddleware.cs` â€” auth middleware now active and unit-tested.
- `Provisioner/GCP/GcpProvisioner.cs` â€” fixes the wrong-message error path: PR #189 wrote `"Failed to destroy virtual machine"` in the configure catch (orbit-provisioner-189.diff:1311); #190 corrects it to `"Failed to configure virtual machine."` (orbit-provisioner-190.diff:474).
- `Provisioner/Libraries/impl/Ssh.cs` â€” uses `IFileUtils` to validate `SshKeyPath` and `factory.CreateSshClient(...)` to dial. **HostKey trust-everything preserved with a FIXME:** `client.HostKeyReceived += (sender, e) => e.CanTrust = true;` (orbit-provisioner-190.diff:840) with the explicit comment `// FIXME: are we really going to blindly trust the server fingerprint?` (:839).
- A long list of `ProvisionerTests/**` files â€” new `Mocks.cs`, `JsonAssert.cs`, full coverage for middlewares + processors + libraries.

### PR #197 [orbit-provisioner]: "Provisioner update"
**Headline:** Template discovery stops being hard-coded to `orbit-jenkins` â€” the `/image/all` response shape **changes from a single hard-coded family to a list grouped by `name` label**. Any Radar UI / backend consumer that assumed `response[0]` is the orbit-jenkins family must be updated. The prod-vs-non-prod template filter (orbit-provisioner-197.diff:63-78) means prod sees only released templates while dev/qa see released + snapshot.

**Files touched:**
- `Provisioner/GCP/GcpProvisioner.cs` â€” (a) reports `StandBy` to Radar in the inactive-instance branch (orbit-provisioner-197.diff:9); (b) `ConfigureVM` now captures the configure.py output: `var result = await ssh.Execute(...)` and logs `Output:\n{result}` (:18, :21).
- `Provisioner/Libraries/Gce/impl/GceTemplateUtils.cs` â€” `ParseTemplates` now requires both `name` and `version` labels, groups by `name`, sorts each group's versions, and returns one `OrbitTemplate` per group with snapshots-vs-released decided per environment (orbit-provisioner-197.diff:30-90).
- `Provisioner/Libraries/ISsh.cs`, `impl/Ssh.cs` â€” `Execute` becomes `Task<string>` and uses `Renci.SshNet`'s async `ExecuteAsync()`; the failure message gains separated STDOUT/STDERR (:126, 153-168).
- `Provisioner/Libraries/ITemplateUtils.cs` / `impl/TemplateUtils.cs` â€” `ConfigureInstanceResource` now copies template labels onto the spawned instance and tags it with `environment = {prod/qa/dev}` (:181-207).
- `ProvisionerTests/Libraries/GceTemplateUtilsTests.cs` â€” covers multi-name grouping including the "no name label" filter case (:209-336).

### PR #198 [orbit-provisioner]: "Refactored ssh integration"
**Headline:** SSH ownership moves out of `Ssh` and into `SshFactory`, commands and connections become independently mockable, SCP is replaced with SFTP, and `configure.py` output gets a persistent `/tmp/configure.log` copy on the target VM. **Behaviour change:** `Ssh.ExecuteAsync` now opens a fresh SSH connection per call via `using var client = await factory.CreateSshClient(ip)`, so `ConfigureVM` now does **three separate SSH handshakes** (upload, chmod, configure) instead of one connect-and-run-many. **Regression note:** the PR-190 `HostKeyReceived += CanTrust = true` hook is silently dropped from the new factory clients â€” see Cross-check.

**Files touched:**
- `Provisioner/Factories/ISshCommand.cs` + `impl/SshCommand.cs` (new) â€” wraps `Renci.SshNet.SshCommand` so `ExecuteAsync` can be substituted in tests (orbit-provisioner-198.diff:6-62).
- `Provisioner/Factories/ISshFactory.cs` + `impl/SshFactory.cs` â€” owns SSH lifecycle: key-file check (`GetKey()`), connection-info build (`GetConnectionInfo()`), retry loop with `MaxRetries`/`SshDelaySeconds` (`ConnectAsync`), and per-protocol `CreateSshClient` / `CreateSfptClient` [sic â€” typo, see questions] (orbit-provisioner-198.diff:74-179).
- `Provisioner/Libraries/ISsh.cs`, `impl/Ssh.cs` â€” `Ssh` is now a much smaller class: `ExecuteAsync(ip, cmd)` opens a fresh SSH connection per call and `UploadAsync(ip, data)` uses an SFTP client instead of the prior `ScpClient` (orbit-provisioner-198.diff:261-356).
- `Provisioner/Libraries/{ISettings.cs, impl/Settings.cs}` and `appsettings.json` â€” new `SshTimeout` (seconds) wires `cmd.CommandTimeout` and `sftp.OperationTimeout` (:213, 240, 368).
- `Provisioner/GCP/GcpProvisioner.cs` â€” `ConfigureVM` is now three calls: `ssh.UploadAsync(ip, vm)` â†’ `ssh.ExecuteAsync(ip, "chmod 600 â€¦")` â†’ `ssh.ExecuteAsync(ip, "cd /home/orbit && ./configure.py | tee /tmp/configure.log")` (orbit-provisioner-198.diff:196-202).
- `ProvisionerTests/Factories/SshFactoryTests.cs`, `ProvisionerTests/Libraries/SshTests.cs` (rewritten), `ProvisionerTests/GCP/GcpProvisionerTests.cs`, `ProvisionerTests/Libraries/SigningTest.cs` â€” tests refactored; the previously broken `ScpClient` real-network call is gone.

### PR #367 [orbit-jenkins-master-legacy]: "Added the `template_name` label"
**Headline:** Packer-built Jenkins images now carry the `name` label that PR #197's `ParseTemplates` requires. **This is a strict cross-repo dependency**: if the new provisioner (PR #197) is deployed before any packer image has been rebuilt with this PR's changes, `ParseTemplates` filters out every old image and `/image/all` returns zero templates â€” all provision requests fail.

**Files touched:**
- `Jenkinsfile` â€” renames the packer var from `version` to `template_version` (orbit-jenkins-master-legacy-367.diff:9-12).
- `packer.pkr.hcl` â€” adds a `template_name` var defaulting to `orbit-jenkins`, builds image as `${local.template_name}-${local.template_version}`, sets two GCP labels `name=â€¦,version=â€¦` instead of just `version=â€¦` (:18-49).

### PR #368 [orbit-jenkins-master-legacy]: "Upload jenkins logs to gcp"
**Headline:** Jenkins controllers now ship `jenkins.log` to GCP Cloud Logging with parsed severity/timestamp, and locally rotate it daily. Requires the `orbit-pypeline` submodule to be available during packer build (Jenkinsfile change). Worth noting: continuous log shipping at scale will add **non-trivial GCP Cloud Logging cost** vs the prior "logs stay on the VM" baseline.

**Files touched:**
- `Jenkinsfile` â€” enables submodule checkout so `orbit-pypeline` is available during the packer build (orbit-jenkins-master-legacy-368.diff:23-33).
- `playbook.yml` â€” sets `JENKINS_LOG=/var/log/jenkins/jenkins.log` env for the geerlingguy.jenkins role and adds the new `agent` role to the run (:42-54).
- `requirements.yml` â€” adds Ansible galaxy role `googlecloudplatform.google_cloud_ops_agents` (:62-66).
- `roles/agent/{files/config.yaml, handlers/main.yml, tasks/main.yml}` (new) â€” install GCP Ops Agent, ship `/var/log/jenkins/*.log` with a Java-multiline + regex parser, restart on config change (:67-135).
- `roles/jenkins/files/jenkins.logrotate` (new) â€” `daily, rotate 7, copytruncate, compress, missingok, create 640 jenkins jenkins` (:136-151).
- `roles/jenkins/tasks/main.yml` â€” ensures `jenkins` user/group exist before geerlingguy role runs and creates `/var/log/jenkins` owned `jenkins:jenkins` mode 0750 (:157-193).

### PR #22 [orbit-delivery]: "Dotnet provisioner deployment"
**Headline:** Ansible deploys one .NET service instead of five Go services, vSphere config is fully removed, and a one-shot script tears down the legacy footprint. **Coordination needed:** `radar-proxy/files/proxy.conf` renames `provisioner-api.service` â†’ `provisioner.service` (:976-998); if `radar-proxy` is upgraded before the new provisioner is up, `/provisioner/*` routes return 502. Vault-encrypted `provisioner_secrets` files in dev/qa/prod appear re-encrypted; confirm with dev they still decrypt with the existing vault password and contain expected new keys.

**Files touched:**
- `group_vars/all/provisioner.yml` â€” removes `radar_api_error`, `radar_api_success`, `email_notification` (orbit-delivery-22.diff:5-10).
- `group_vars/all/provisioner_services.yml` (deleted) â€” eliminates the five-service loop variable (:69-99).
- `group_vars/{dev,qa,prod}/provisioner.yml` â€” drop vSphere keys (`accepted_ips`, `api_lookup_folders`, `full_folder`, `govmomi_url`, `logical_folder`, `provision_datastore`, `provision_pool`, `vm_folder`), add `gcp_project_id/region/zone`, add `vm_prefix_name: jenkins-`. **Dev** bumps `provisioner_version` to `0.0.0.3612.6` (:107); **prod and qa stay at the legacy `1.18.0.9`** (:333, :544).
- `group_vars/dev/radar.yml` â€” bumps `backend_version` to `0.0.0.3605.1` (:322-323); piggybacks in this PR.
- `roles/provisioner/files/provisioner.env.j2` â€” completely rewritten as `AppSettings__*` keys feeding the .NET configuration binder (:754-820). **Two value swaps:** `AppSettings__BmpmServiceAccPassword={{ orbit_bmpm_service_acc_username }}` and `AppSettings__BmpmServiceAccUsername={{ orbit_bmpm_service_acc_password }}` (:801-802); same pattern for `LdapBindPassword/LdapBindUsername` (:813-814). See "What LLM thinks".
- `roles/provisioner/files/provisioner.service.j2` â€” drops `serviceName` env, drops the `{{ item.* }}` loop indirection, runs the single `provisioner:{{ provisioner_version }}` image (:821-847).
- `roles/provisioner/files/rabbitmq.env.j2` (new) â€” splits rabbitmq env into its own file; `rabbitmq.service.j2` switches `--env-file` to point at it (:851-859, :861-869).
- `roles/provisioner/handlers/main.yml` â€” five per-service `Restart provisioner-*` handlers collapse to one `Restart provisioner` (:873-915).
- `roles/provisioner/tasks/main.yml` â€” `loop: provisioner_services` removed; one image pulled, one systemd unit copied + started; `provisioner.env`'s notify changes from `Restart rabbitmq` (which was wrong) to `Restart provisioner` (:917-975).
- `roles/radar-proxy/files/proxy.conf` and `radar-proxy.service.j2` â€” `provisioner-api.service` rewritten to `provisioner.service` (:976-998).
- `uninstall-old-provisioner.sh` (new, executable) â€” stops/disables/removes the five legacy systemd units and docker containers, then `docker system prune -a --volumes` (:1003-1039). **No idempotency guard or `creates:` marker visible** â€” runs every play.

## What LLM (me) thinks - assessment

**Verdict: real problem (specify) â€” two credential-key swaps in `provisioner.env.j2`, a public-API method-name typo, a silently-dropped HostKey trust hook, and a QA/prod version-bump gap that means the playbook ships without actually switching QA/prod to the new service.**

The refactor itself is solid (DI, mockable factories, GCP-flavoured logging, single-image deploy). The bugs I'm flagging are narrow but high-impact:

- **Swapped credential values in `roles/provisioner/files/provisioner.env.j2` (orbit-delivery-22.diff:801-802 and :813-814).** `AppSettings__BmpmServiceAccPassword={{ orbit_bmpm_service_acc_username }}` and `AppSettings__BmpmServiceAccUsername={{ orbit_bmpm_service_acc_password }}` are crossed; same for `LdapBindPassword`/`LdapBindUsername`. The variable suffixes say `password`/`username` on both sides and they don't match. The downstream C# property names (`BmpmServiceAccPassword`, `LdapBindUsername`) match the `AppSettings__*` keys via the .NET configuration binder, so the keyâ†’property wiring is fine â€” it is the *values* on the right of `=` that are swapped. Net effect at runtime: BMPM password = username string, BMPM username = password string, and same for LDAP. Either authentication will fail outright (most likely outcome â€” LDAP bind will throw "invalid credentials"), or in a worst case a username is logged as a password. **Must be fixed before this ships.**

- **Silently dropped HostKey trust hook between PR #190 and PR #198.** PR #190 preserved the legacy `client.HostKeyReceived += (sender, e) => e.CanTrust = true;` with an explicit `// FIXME: are we really going to blindly trust the server fingerprint?` (orbit-provisioner-190.diff:839-840). PR #198's new `SshFactory.CreateSshClient` / `CreateSfptClient` (orbit-provisioner-198.diff:155-172) have **no `HostKeyReceived` hook at all**. Two possibilities, both worth confirming with the dev: (a) `Renci.SshNet` defaults to trust-anything and the MITM exposure persists invisibly (worse â€” the FIXME is gone but the unsafe behaviour isn't), or (b) it defaults to reject-unknown and the SSH flow will fail on first connect to any freshly provisioned VM. Without confirmation either way, this is a blocker.

- **QA/prod version-bump gap (orbit-delivery-22.diff:107, :333, :544).** Only `group_vars/dev/provisioner.yml` bumps to `0.0.0.3612.6`. `group_vars/prod/` and `group_vars/qa/` still pin `1.18.0.9` â€” the OLD multi-service version. When this PR ships, qa/prod playbook runs will pull the legacy image, run `uninstall-old-provisioner.sh` against it (destructive), and re-install the same legacy image. The "single .NET service" switch will not actually happen in qa/prod without a follow-up version bump. Either intentional (a follow-up rollout ticket) or forgotten; dev should clarify.

- **Public factory method typo `CreateSfptClient` (orbit-provisioner-198.diff:31, :166, :354, :546).** Should be `CreateSftpClient`. The compiler doesn't care, but every test, every future caller, and every grep will trip over this. Cheap to fix now, expensive later because it's a public interface method.

- **`Thread.Sleep(10000); // FIXME: Are we really doing it this way?` in `ProvisionVM` (orbit-provisioner-189.diff:1244).** Blocking sleep in an async method, with a self-aware FIXME comment from the dev. Still present after #197 and #198 (those diffs touch `ConfigureVM`, not the sleep). Real latency in the provisioning happy-path and a code smell â€” should be a `gceInstanceUtils.WaitForRunning(vm.VMName)` poll.

- **PR #197 line 9 `ReportSuccessAsync(vm.Id, "StandBy", ip, "provisioning")` inconsistency.** Adjacent calls pass `vm.VMName` in the third position (e.g. orbit-provisioner-189.diff:1242 `(vm.Id, "Provisioning", vm.VMName, vm.IP, "provisioning")` â€” 5 args), and the post-#198 call site at orbit-provisioner-198.diff:430 is `(123, "Configuring", null, "configuring")` â€” 4 args. The `IRadar` signature is clearly evolving between PRs 189 â†’ 197 â†’ 198, but the spooled diffs don't show the interface declaration change explicitly. Worth dev confirmation: is the 4-arg signature `(id, status, vmName, operation)` (in which case PR #197 is passing `ip` where it should pass `vm.VMName`), or `(id, status, ip, operation)` (in which case the earlier multi-arg version was wrong)?

## Cross-check (security / errors / tests / edges)

- **Security**:
  - The two credential mis-mappings (above) are the dominant concern.
  - The HostKey trust hook regression (above) is the second-largest concern.
  - New `appsettings.json` ships empty strings for `LdapBindPassword`, `KubernetesToken` etc â€” correct default (filled from env).
  - The new logger writes `cmd.Result` (configure.py stdout) into a `LogDebug` (orbit-provisioner-197.diff:21). I have not verified what `configure.py` actually echoes; worth confirming with dev that it never prints Vault tokens / credentials before they reach the JSON sink.
  - Vault-encrypted secrets files in orbit-delivery-22 are re-encrypted (the AES256 ciphertext lines look like normal ansible-vault output) â€” confirm they still decrypt with the current vault password.
- **Error handling**:
  - The PR-189 "Failed to destroy virtual machine" wrong-string in configure (orbit-provisioner-189.diff:1311) was fixed in PR #190 (orbit-provisioner-190.diff:474).
  - The new `try { â€¦ } catch (Exception err) { logger.LogError(err, "Failed to X"); await radar.ReportErrorAsync(...) }` pattern is itself uncaught â€” if `radar.ReportErrorAsync` throws (Radar down), the consumer crashes. No retry on `ReportErrorAsync`.
  - The SSH retry loop (orbit-provisioner-198.diff:121-145) re-throws on the final attempt â€” good.
  - `Thread.Sleep(10000)` in `ProvisionVM` (orbit-provisioner-189.diff:1244) hides what should be a `gceInstanceUtils.WaitForRunning(vm.VMName)` poll.
  - `uninstall-old-provisioner.sh` has **no idempotency guard** and runs every play â€” `docker system prune -a --volumes` will keep wiping unrelated image cache on every Ansible apply, not just the first. Add a `creates:` marker file or an early-exit guard.
- **Tests**:
  - PR #189 by itself ships broken/old tests â€” the test directory it leaves behind references types that no longer exist; BOM markers at the top of `SigningTest.cs` (orbit-provisioner-198.diff:458) and `SshTests.cs` (:467) (`?using â€¦`) further suggest test files had encoding issues.
  - PR #190 substantially rebuilds the suite (new `Mocks.cs`, `JsonAssert.cs`, middleware tests).
  - After PR #198, `SshTests` is reduced to three tests (`ExecuteAsync_Success`, `ExecuteAsync_Failure`, `UploadAsync_Success`) â€” minimal but real.
  - `GceTemplateUtilsTests` for the new grouping (orbit-provisioner-197.diff:209-336) covers the "no name label" filter case and the prod-vs-dev split.
  - **Gap:** no `SettingsTests.cs` anywhere in the new suite â€” no test asserts the `AppSettings__*` env-var â†’ `ISettings` property binding. The credential-swap bug above is exactly the kind of bug a binder unit test or an Ansible-template lint would catch.
  - No tests touch the env.j2 â†’ C# property mapping; only an integration smoke (or LDAP-login post-provision) would catch the swap.
- **Edge cases**:
  - QA file extension drift: `group_vars/qa/provisioner_secrets.yaml` (`.yaml`) where dev/prod use `.yml` â€” pre-existing, just reaffirmed here.
  - Template discovery: PR #197's `ParseTemplates` filters out any template missing a `name` label (orbit-provisioner-197.diff:43-48). Any old images built before PR #367 become invisible after upgrade. **No migration helper.** Deployment order is strict: PR #367 packer build must run first, then PR #197 provisioner deploy.
  - `vm_prefix_name: jenkins-` is set in all three envs (orbit-delivery-22.diff:127, :349, :565); `GcpProvisioner.ProvisionVM` (orbit-provisioner-189.diff:1227-1230) builds the VM name as `(settings.VmNamePrefix + vm.ProductName + "-" + timestamp).ToLower()` â€” so `ProductName=ProTeTo` becomes `jenkins-proteto-20260603120000`. Probably fine; the new `environment` label (orbit-provisioner-197.diff:196) is the only env signal on the VM itself.
  - `uninstall-old-provisioner.sh` runs `docker system prune -a --volumes` (orbit-delivery-22.diff:1038) which is destructive on the host â€” confirm provisioner host is single-purpose with no other containers worth keeping.

## Questions for the dev
- The `provisioner.env.j2` lines `AppSettings__BmpmServiceAccPassword={{ orbit_bmpm_service_acc_username }}` (orbit-delivery-22.diff:801) and `AppSettings__BmpmServiceAccUsername={{ orbit_bmpm_service_acc_password }}` (:802) â€” these are swapped (password = username variable, vice-versa). Same on lines 813-814 for LDAP. Intentional or typo?
- The HostKey trust hook (`client.HostKeyReceived += (sender, e) => e.CanTrust = true;` from orbit-provisioner-190.diff:840) is **gone** in PR #198's new `SshFactory.CreateSshClient` and `CreateSfptClient` (orbit-provisioner-198.diff:155-172). Was that an intentional security hardening (in which case fresh-VM SSH connects will fail until host keys are pre-populated) or was the hook accidentally dropped (in which case the MITM exposure is still live but the FIXME is now hidden)?
- `provisioner_version` is only bumped to `0.0.0.3612.6` in `group_vars/dev/provisioner.yml` (orbit-delivery-22.diff:107). QA and prod still show `1.18.0.9` (:544, :333). Is QA/prod rollout intentionally deferred to a follow-up ticket, or are these bumps simply forgotten?
- PR #190 introduces `AuthenticationMiddleware` as a wired-up middleware. What header/token does it validate, and is the existing `AppSettings__ApiToken` value the one to use? Does Radar's existing call config already include the right auth, or does Radar also need an update?
- PR #189 moves RabbitMQ queue constants into `Config/Queues.cs`. Were the queue NAMES preserved verbatim? If Radar still publishes to the old queue names and the new consumer subscribes to renamed queues, messages will pile up unconsumed.
- The `/image/all` response shape changed from a single hard-coded family to a multi-template list (PR #197). Has the Radar frontend / Radar backend been updated to handle the new shape in 4.19.0, or is that a separate ticket?
- Was the `radar-proxy/files/proxy.conf` endpoint rename (`provisioner-api.service` â†’ `provisioner.service`) coordinated with a same-time Radar deploy? If radar-proxy upgrades first, `/provisioner/*` routes return 502 until the new provisioner is up.
- `ISshFactory.CreateSfptClient` (orbit-provisioner-198.diff:31, :166, :354, :546) â€” spelling. Did you mean `CreateSftpClient`?
- `Thread.Sleep(10000); // FIXME: Are we really doing it this way?` in `ProvisionVM` (orbit-provisioner-189.diff:1244) â€” is the FIXME going to be picked up in a follow-up ticket, or should we file one now?
- `ReportSuccessAsync(vm.Id, "StandBy", ip, "provisioning")` in PR #197 (orbit-provisioner-197.diff:9) â€” third arg is `ip` here but is `vm.VMName` in adjacent 5-arg calls (orbit-provisioner-189.diff:1242). After the signature shrunk to 4 args (visible at orbit-provisioner-198.diff:430), is the third arg supposed to be the VM name or the IP?
- `uninstall-old-provisioner.sh` (orbit-delivery-22.diff:1007) â€” (a) `docker system prune -a --volumes` at the end is host-wide; is the provisioner VM guaranteed not to run any other container with persistent volumes? (b) No idempotency guard visible â€” is the intent to run it once via operator command, or is it wired into the playbook to run every apply?
- Are `MaxRetries=5`, `SshTimeout`, `SshDelaySeconds` defaults in `appsettings.json` safe production defaults, or should they be tuned per environment via the env file?
- PR #198 makes `Ssh.ExecuteAsync` open a fresh `SshClient` per call (via factory). For `ConfigureVM` this is now 3 separate SSH handshakes (upload + chmod + configure). Intended, or should we maintain a single connection for the configure sequence?
- Vault-encrypted `provisioner_secrets` files in dev/qa/prod appear re-encrypted. Were new keys added (e.g. for any new `AppSettings__*` values not in the diff), and is the vault password unchanged?

## What QA should test - concrete plan
1. **Smoke a fresh end-to-end provision in QA.** Trigger `https://jenkins-qa.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/Generic_Tests/job/JenkinsServerProvisioning/` with a small VM. Watch the console for "Started virtual machine provisioning" / "Done provisioning, calling configure service." / "Completed virtual machine configuration." in that order.
2. **Verify the credential-mapping bug.** After step 1, SSH into the new Jenkins master VM and `cat /home/orbit/payload.json` (or wherever `Ssh.UploadAsync` writes the configure payload). Confirm each `*Password` field is the actual password string and each `*Username` field is the username; if the bug is live, BMPM and LDAP fields will be swapped.
3. **LDAP login test on the freshly provisioned Jenkins.** Try logging in to the new Jenkins master with an LDAP user. If credential keys are swapped (per Q1), LDAP bind in Jenkins JCasC will fail and the login screen will reject all users. Fastest way to surface the env.j2 bug end-to-end.
4. **Deployment-ordering test (cross-cutting PR #197 + PR #367).** On QA, deploy the new provisioner (`0.0.0.3612.6`) **without** first rebuilding a Jenkins-master packer image with PR #367. Call `GET /image/all` (via the radar-proxy `/provisioner/image/all`). Confirm the response is empty â€” proves the `name` label filter is active. Then rebuild a packer image with PR #367 changes and confirm `/image/all` now returns the expected entry.
5. **Multi-template name check.** On QA, build one packer image with `template_name=orbit-jenkins` (default) and a second with `template_name=orbit-jenkins-test`. Confirm `GET /image/all` returns two `OrbitTemplate` entries with separate `Name` fields.
6. **AuthenticationMiddleware check (PR #190).** From the provisioner host, `curl http://localhost:<port>/api/provisioner/provision` with no auth header â€” confirm 401. Then with the configured `AppSettings__ApiToken` in the expected header â€” confirm accepted.
7. **HostKey trust regression check (PR #198).** On the QA provisioner, after a successful provision, capture the new VM's IP and SSH from the provisioner to that IP as `orbit` user using the same key the provisioner uses. If Renci.SshNet defaults to reject-unknown, the provisioner's first SSH attempt should fail and surface in logs. Either confirm a successful connect (in which case `Renci.SshNet` is trust-anything by default and the FIXME concern persists) or confirm the failure (in which case the new factory needs a HostKey hook).
8. **GCP Ops Agent on Jenkins master.** SSH into a newly built Jenkins master VM, confirm `systemctl status google-cloud-ops-agent` is active. In GCP Cloud Logging filter `resource.type="gce_instance"` + `logName=~"jenkins"`; tail-test with `echo "TEST_MARK_$(date)" >> /var/log/jenkins/jenkins.log` and confirm arrival within ~60s.
9. **Logrotate config.** `cat /etc/logrotate.d/jenkins` on the VM matches `roles/jenkins/files/jenkins.logrotate` (orbit-jenkins-master-legacy-368.diff:136-151).
10. **GCP log severity mapping (PR #189).** Trigger one each of `LogDebug` / `LogInformation` / `LogWarning` / `LogError` / `LogCritical` from the provisioner and confirm the GCP Cloud Logging entries arrive with `severity=DEBUG/INFO/WARNING/ERROR/CRITICAL` (per `GcpLogFormatter` mapping at orbit-provisioner-189.diff:1450-1458). A wrong mapping silently breaks on-call alerting.
11. **`uninstall-old-provisioner.sh` happy path.** Run it on a pre-upgrade QA VM that actually has the five legacy units. Confirm afterward that `systemctl list-units 'provisioner-*'` returns nothing, `docker images | grep orbit-provisioner` shows zero legacy images (provision/configure/destroy/restart/api), no `/etc/systemd/system/provisioner-*.service` files remain, and the playbook can land cleanly.
12. **`uninstall-old-provisioner.sh` idempotency.** Run the script **twice** on the same upgraded host. Confirm second run is a no-op (or at least doesn't break the already-running new provisioner) and that `docker system prune -a --volumes` on the second run doesn't delete anything useful from the now-running new provisioner.
13. **Provisioner unit-status post-deploy.** On a provisioner host, `systemctl status provisioner` shows one active service (not five); `docker ps` shows one `orbit-provisioner/provisioner:<ver>` container.
14. **RabbitMQ env-file split landed cleanly (PR #22).** On a freshly upgraded QA provisioner host, `cat /etc/systemd/system/rabbitmq.env` exists with `RABBITMQ_DEFAULT_USER/PASS/VHOST`. `systemctl status rabbitmq` shows it started against the new env file (`journalctl -u rabbitmq | grep env-file`).
15. **Restart/reboot flow (PR #189).** From Radar, trigger restart on a running Jenkins master VM. Watch provisioner logs for "Started virtual machine restart." â†’ StopInstance â†’ StartInstance â†’ "Completed virtual machine restart.". Confirm Radar status transitions Restarting â†’ Ready.
16. **SFTP upload path replaces SCP correctly (PR #198).** On a fresh provision, after `Ssh.UploadAsync` runs, SSH to the target VM and `ls -la /home/orbit/payload.json` (or wherever the configure payload lives) and confirm the file exists, is owned by `orbit:orbit`, and contents are valid JSON.
17. **Labels propagate to provisioned instances (PR #197).** After a provision in QA, run `gcloud compute instances describe <vmName> --zone=<zone> --format='value(labels)'` and confirm labels include `environment=qa`, `name=<template-name>`, `version=<template-version>` (from `ConfigureInstanceResource` in orbit-provisioner-197.diff:181-207).
18. **configure.py output capture (PRs #197 + #198).** After a provision, SSH to the new Jenkins master and `cat /tmp/configure.log` â€” confirm `configure.py` stdout was teed there (per orbit-provisioner-198.diff:200). Confirm the same content appears in provisioner GCP logs at debug level with the "Output:" prefix.
19. **Destroy flow.** Trigger destroy for the VM from step 1 and confirm GCP no longer lists the instance, Radar has dropped the IP, and logs show "Completed virtual machine destruction."
20. **Negative path â€” SSH key missing.** On a dev provisioner, temporarily rename `/home/orbit/.ssh/id_rsa` and trigger configure. Confirm Radar gets a `ReportErrorAsync` with `"Failed to configure virtual machine."` (i.e., the PR #190 fix landed) and not `"Failed to destroy virtual machine."`.

**Jenkins jobs to consider:**
- `https://jenkins-qa.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/Generic_Tests/job/JenkinsServerProvisioning/` (primary â€” provision + configure + destroy end-to-end).
- `https://jenkins-qa.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/PreReleaseSpotChek/` (Jenkins-master sanity, since orbit-jenkins-master-legacy changed).
- `https://jenkins-qa.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/Generic_Tests/job/JenkinsValidation/` (Jenkins-baseline smoke).

## Questions for QA (you / Deepanshu)
- Does pdsValidation have an end-to-end provisioner test that exercises the full RabbitMQ â†’ provision â†’ configure â†’ destroy cycle, or does our existing coverage stop at `/image/all`? If only API-level, this rewrite warrants a new e2e test under `pdsValidation/<area>/test_provisioner_e2e.py`.
- Is there an existing validation test that asserts the `payload.json` written to `/home/orbit/` on a freshly provisioned Jenkins master matches expected Vault-derived field values (i.e., would catch a env.j2 key/value swap)? If not, propose adding one under `pdsValidation/<area>/test_provisioner_payload.py` that SSHs to the provisioned VM, reads payload.json, and asserts each `*Password` field doesn't equal the corresponding `*Username` field.
- Is there a Jenkins job under `ProTeTo/Generic_Tests/` that does an actual LDAP login (or any auth bind) post-provision? If yes, run that as part of this ticket's validation; if no, this ticket's release is a good prompt to add one.
- The new provisioner exposes `/image/all` returning multi-template `OrbitTemplate[]`. Is there a Radar UI smoke test that hits this endpoint? With the shape change (was single hard-coded `orbit-jenkins`, now N templates grouped by name), any consumer expecting exactly one entry needs to be re-verified.
- The QA-doc baseline for 4.19.0 already has `BomLifecycle`, `RadarValidation`, `JenkinsServerProvisioning`, `VaultValidation`, `AuthValidation` (plan.json:14-39). Coverage looks sufficient; confirm whether `NPS_Tests` should also be added given that NPS provisioning interacts with newly provisioned Jenkins masters.
- Do we have a known-good "previous provisioner version still running on a VM" target for testing `uninstall-old-provisioner.sh`, or do we need to first re-deploy a 1.18.x build to a sacrificial VM?
- Is there a QA Jenkins job specifically for the upgrade path (1.18.x â†’ new) on a provisioner host, including running `uninstall-old-provisioner.sh`? If not, this should be a one-time manual step documented in the QA testing doc.
- Do we have access (creds + URL) to the GCP Cloud Logging console for the QA project to verify Ops Agent shipping and Serilog severity mapping? If not, we can only verify locally via `systemctl status`.
- The Jenkins-master image change (PRs #367/#368) only takes effect on NEW packer builds. Do we trigger a packer rebuild in QA as part of this ticket's validation, or does that happen via a separate scheduled build?

## Learning notes for QA

**Runtime data flow.** The orbit-provisioner is the C# service that lives on the **provisioner host VM** (one per environment â€” dev/qa/prod) and owns the lifecycle of every per-product Jenkins controller VM in GCP. It consumes RabbitMQ messages (`provision`/`configure`/`destroy`/`restart`) published by Radar (`RadarBackend/Services/impl/ProvisioningService.cs`) when a user clicks "Provision Jenkins" in Radar, then translates each message into GCP Compute Engine API calls: pick the right instance template via `IGceTemplateUtils.GetInstanceTemplate(name + "-" + version)`, reserve an IP via `IGceAddressUtils.InsertAddressDetails`, create the instance via `IGceInstanceUtils.CreateInstanceFromTemplate`, SSH in once it's RUNNING, upload `/home/orbit/payload.json`, and run `./configure.py` (which itself wires up JCasC/credentials/etc inside the master). Ansible (`orbit-delivery/roles/provisioner/`) installs the .NET service as a single `systemd` unit pulling `orbit-docker-local/orbit-provisioner/provisioner:<ver>` from Artifactory. The Jenkins master image itself is baked by **orbit-jenkins-master-legacy** (the packer build run from its `Jenkinsfile`) â€” PR #367 in this ticket bakes the `template_name` label, and PR #368 bakes in the Ops Agent + logrotate.

**.NET configuration binding (for QA readers unfamiliar with .NET).** The Ansible env file uses keys like `AppSettings__BmpmServiceAccPassword=<value>`. .NET's configuration binder reads environment variables and treats `__` (double underscore) as a section separator â€” so `AppSettings__BmpmServiceAccPassword` binds to `Settings.BmpmServiceAccPassword` (where `Settings` is the class registered as `IOptions<AppSettings>` at startup). When debugging "value didn't reach the C# code", the chain to check is: `provisioner.env.j2` (rendered to `/etc/systemd/system/provisioner.env` on the host) â†’ `EnvironmentFile=` directive in `provisioner.service` â†’ `Environment=` variables visible inside the container â†’ .NET binder reads them via the `AppSettings__` prefix. The credential-swap bug above is on the *Ansible side* (wrong Jinja variable on the right-hand side); the .NET binding itself is fine.

**Systemd dependency order on the provisioner host.** `docker.service` â†’ `rabbitmq.service` (now using `rabbitmq.env` after the split) â†’ `provisioner.service`. The `ExecStart` wrapper (`ensure-rabbitmq.sh`, called from the provisioner service) waits for RabbitMQ to be reachable before launching the .NET app â€” if you see the provisioner crash-looping on first deploy, check whether `rabbitmq.service` is `active`.

**Ansible role execution order matters.** In `orbit-jenkins-master-legacy/playbook.yml`, the `jenkins` role must run before the new `agent` role â€” `jenkins` creates `/var/log/jenkins` (owned `jenkins:jenkins`, mode `0750`) and the `agent` role's Ops Agent config starts tailing that directory. If you ever see "missing logs in GCP" but logs exist locally, check role order first.

**Operational impact of the 5â†’1 service collapse.** During upgrade, the host must run `uninstall-old-provisioner.sh` once to tear down the five legacy systemd units. **This is operator-driven** â€” the playbook ships the script but doesn't appear to invoke it; do it manually before re-running ansible against an existing 1.18.x host. If the script isn't run, the new `provisioner.service` will start alongside the old ones and the two will both try to consume the same RabbitMQ queues â€” at best you get duplicate Radar reports, at worst a destroy is double-issued. Per the QA/prod version gap above, you may also need to manually bump `provisioner_version` in `group_vars/qa/` and `group_vars/prod/` before the rollout reaches those envs.

**Manual steps you'll likely need to do as a release operator.**
1. Run `uninstall-old-provisioner.sh` on every existing provisioner host (dev/qa/prod) **before** the new ansible playbook lands.
2. Manually rebuild the orbit-jenkins-master-legacy packer image at least once in QA (and later prod) so the `name` label exists on the template before the new provisioner is asked to list it.
3. Manually verify GCP Ops Agent service status (`systemctl status google-cloud-ops-agent`) on a newly built Jenkins master â€” first-boot can fail silently if the metadata server is unreachable during install.
4. Manually decrypt and inspect `provisioner_secrets.yml` in each environment (`ansible-vault view <path>`) to confirm vault re-encryption succeeded and the file still contains the same secret values.
5. Manually verify the new auth header/token the provisioner expects (per `AuthenticationMiddleware`) is the one configured in Radar's outbound call config â€” there's no automated cross-service auth test.
6. Manually re-attempt a provision after deliberately stopping `rabbitmq.service` to confirm `ensure-rabbitmq.sh` wait/retry logic still works under the new env-file split.

**Operationally**, this ticket is the foundation for everything else in 4.19.0: PDSBUIL-3627 (artifactory creds), PDSBUIL-3632 (jenkins service accounts), PDSBUIL-3605 (drop static IPs) all build on top of the rewritten DI'd settings/SSH/template code. The new GCP Ops Agent + log formatter means Jenkins-master logs and provisioner logs both land in GCP Cloud Logging with `severity` mapped correctly (Serilog `Information` â†’ GCP `INFO`, `Fatal` â†’ `CRITICAL`; orbit-provisioner-189.diff:1450-1458), so on-call should now be able to filter by severity without parsing prefixes. The label discipline introduced (PR #197 `environment=`, `name=`, plus copied template labels) is what makes cost-allocation and "which images are in use" reports possible downstream â€” broken labels here break GCP cost dashboards too.

## Progress

_Last refreshed: 2026-06-09T12:40:49Z_

**Current state:**
- Jira status: **Ready for Testing**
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
2. **Adversarial correctness reviewer** independently re-read the diffs and flagged 3 factual issues / 4 hallucinated citations / 3 weak verdicts / 4 missing concerns.
3. **Adversarial completeness reviewer** flagged 4 missing requirements / 7 weak PR summaries / 10 missing test steps / 8 missing dev-questions / 6 missing QA-questions.

Final verdicts:
- Correctness reviewer: draft has minor issues
- Completeness reviewer: usable but gappy




