# PDSBUIL-3605 - Remove IP allocation/management from Radar; let GCP assign Jenkins VM IPs

**Jira:** [PDSBUIL-3605](https://enterprisetools.atlassian.net/browse/PDSBUIL-3605) | Status: **Ready for Testing** | Updated: 2026-05-28T16:14:10.970-0400 | Refreshed: 2026-06-09T12:40:49Z

## Purpose
Stop Radar+Provisioner from reserving and tracking static internal IPv4 addresses for Jenkins server VMs. GCP already hands out an IP inside the configured subnet on instance creation, so the provisioner now creates the VM, reads back the IP that GCP assigned, and reports it to Radar. Radar persists the IP on the `Server` row (no separate `ServerIpConfig` table) and the entire IP-pool/allocation surface in Radar disappears.

Per Jira: "GCP will handle IP allocation's now that we provision all Jenkins machines into a defined subnet. When provisioning a VM, GCP should report the IP address back to radar and we should save it in the servers table."

**Why now / context for QA:** this is an internal hygiene + drift-elimination change, not a customer-visible feature. It is, however, a prerequisite for the broader GCP-migration posture (see `.claude/knowledge/orbit-architecture.md`) where the per-product Jenkins-server subnet is the authoritative source of internal IPs. From a product team's perspective the provisioning UX is unchanged; from QA's perspective the wire format on RabbitMQ, the Radar DB schema, the Radar REST surface, and the provisioner image all change in one release.

## Issue / Core problem
Two systems were managing the same fact. Radar maintained a pool of free internal IPs and "reserved" one before each provision; the provisioner then forced GCP to use that exact address (via a pre-inserted `Address` resource bound to the subnet) and pushed the IP back into Radar with every status callback. This duplicates what the GCP subnet itself does (auto-assign from the subnet's range), is a source of drift (Radar's notion of "in use" vs GCP reality), and forces the provisioner to call `gceAddressUtils` and round-trip an `Address` object through every layer (`TemplateProvision.IP`, `ConfigureInstanceResource(..., Address)`, `populateInstanceResourceWithNetworkInterface`). The historical stuck-provision pattern was Radar saying "in use" while GCP said "free" (or vice-versa), tripping the `if (address.Status == "IN_USE") throw` line in the provisioner. The cleanup removes the Radar pool, the provisioner address layer, and the `IP` field on the inbound request models, replacing them with a single post-creation `GetIpAddress(vmName)` lookup.

## Requirements (what "done" means)
- Radar no longer exposes endpoints for managing IP pools (`GET UnassignedIPs`, `POST RemoveIpFromServer` deleted from `ProvisioningController`).
- The `ServerIpConfig` table/entity is removed from Radar's EF model and a migration drops it (`20260501142036_DroppedIpConfig`).
- A second migration enforces `Server.VMName` as non-null (`20260514181629_ServerVmNameIsNotNull`) - VMName now becomes the durable identity for a server in lieu of pre-reserved IP. **Pre-deploy prereq:** every existing `Servers` row must already have a populated `VMName` before this migration applies in QA/PROD; ops must backfill any nulls or the migration fails.
- The provisioner deletes the `GceAddressUtils` / `IGceAddressUtils` classes and removes `gceAddressUtils.InsertAddressDetails` / `GetAddressDetails` from the provision path.
- `TemplateProvision.IP` / `VMDestroy` / `VMProvision` request types are deleted; new `MachineProvisionRequest` / `MachineConfigureRequest` / `MachineOperationRequest` (all carrying `RequestId`) replace them. The IP is no longer an input.
- After `CreateInstanceFromTemplate`, the provisioner calls `gceInstanceUtils.GetIpAddress(vm.VMName)` and reports the GCP-assigned IP to Radar (`Provisioner/GCP/GcpProvisioner.cs`, in the rewritten `ProvisionVM`).
- Radar `SuccessPayload` no longer has `VmName`; `IP` becomes nullable.
- Dev environment is rolled to provisioner `2.0.0.10` / backend `0.0.0.834` and the stale `vm_prefix_name` ansible var is dropped (orbit-delivery PR #27).
- QA and PROD rollouts of the same backend `0.0.0.834` and provisioner `2.0.0.10` versions are an implicit but unstated release bar - the dev orbit-delivery PR does not promote them. Define the rollout ordering (Radar migration must apply before the provisioner restarts, so the new message shape is what the new consumer pulls).
- The new GCP ops-agent `provisioner_log` pipeline must successfully ingest container logs into GCP Logging under `jsonPayload.app="orbit-provisioner"`.
- A `RequestId` must round-trip end-to-end: Radar HTTP controller -> RabbitMQ payload -> provisioner log line scope (`MessageListener` adds `requestId = payload.RequestId` to the scope).
- The new `SshDelaySeconds` setting on `ISettings` must be configured in dev/QA/PROD env files (the diff adds the field but does not show a value being set in `provisioner.env.j2`).

## What dev changed - per PR

### PR #883 [radar-backend]: "[PDSBUIL-3605] Removed static ip allocation"
**Caveat:** prs.json lists 28 files for this PR. The spooled diff on disk contains 8 of them (truncated at line 1502). The 20 missing files include the central pieces of the ticket (`IMessageQueue`/`MessageQueue` signature changes, `IProvisioningRepository`/`ProvisioningService` removals, deletion of `Models/Entities/ServerIpConfig.cs`, and the second migration `20260514181629_ServerVmNameIsNotNull`). QA cannot fully sign off on this PR from the spool alone - those files need to be inspected in the source repo.

**Files visible in the spool:**
- `.orbit/standard.groovy` - Adds an `artifactory.trellix.com` docker-login block using the `artifactory_trellix_cred` credential before the `compile` stage. The build now logs into Trellix Artifactory before doing the Docker build/push.
- `RadarBackend/Controllers/ProductController.cs` - Injects `ITrace` and passes `trace.GetTraceId()` + `server.VMName` to `messageQueue.ReconfigureServerAsync(...)`; the previous `server.IP` positional argument is removed. The rename-product path now identifies the server by name + trace id, not IP.
- `RadarBackend/Controllers/ProvisioningController.cs` - Deletes `GET UnassignedIPs` and `POST RemoveIpFromServer`. Public API of the Radar provisioning controller loses both IP-pool operations.
- `RadarBackend/Data/BaseContext.cs` - Removes the `DbSet<ServerIpConfig> ServerIpConfigs` property and the entity-builder block that wired its PK + Server FK. The EF model no longer knows about `ServerIpConfig`.
- `RadarBackend/Dependencies.cs` - Adds `builder.Services.AddScoped<ITrace, Trace>();` so `ITrace` can be DI-injected.
- `RadarBackend/Libraries/ITrace.cs` and `impl/Trace.cs` - New: a one-method abstraction `string GetTraceId()` over `IHttpContextAccessor.TraceIdentifier`, falling back to a fresh GUID.
- `RadarBackend/Migrations/20260501142036_DroppedIpConfig.*` - EF Core migration that drops the `ServerIpConfig` table; the `Designer.cs` snapshot fills the remainder of the spooled diff.

**In plain English:** Radar gives up the IP-pool concept entirely. It no longer exposes `UnassignedIPs` or `RemoveIpFromServer`, no longer has a `ServerIpConfig` table, and now stamps every outbound provisioning message with an HTTP trace id so the provisioner-side logs can be correlated.

### PR #192 [orbit-provisioner]: "[PDSBUIL-3605] Removed static ip management"
**Caveat:** the spooled diff is truncated at line 1500 of 2544. All test-file diffs (`ProvisionerControllerTest.cs`, `GcpProvisionerTests.cs`, `SshTests.cs`, `ValidatorTests.cs`, `ValidatorUtilsTests.cs`, `*ProcessorTests.cs`) listed in prs.json are absent from the spool. QA cannot judge test coverage from the spool; re-fetch the full diff or inspect the test directory directly in the source repo.

**The headline change** is a wire-format change for the RabbitMQ queue: every provisioner message now uses the new `WithTrace` -> `MachineOperationRequest` -> `MachineConfigureRequest` / `MachineProvisionRequest` hierarchy with a required `RequestId`. Any in-flight queue messages of the old shape (`TemplateProvision`, `VMProvision`, `VMDestroy`) at deploy time will be incompatible with the new consumer and will become poison messages.

**Files (key ones):**
- `Dockerfile` - Publish stage now derives from `test` (not `build`), guaranteeing tests must pass before the publish image is created.
- `Jenkinsfile` - Adds explicit `docker login` against Artifactory in `prebuild`, computes `version = BUILDVERSION + . + ORBIT_BUILD_NUMBER_ONLY` (was `ORBIT_BUILD_NUMBER` before), builds via raw `sh "docker build -t $image ."` and pushes in a separate new `delivery` block. Drops the `docker.build`/`docker.withRegistry` Groovy DSL path. QA should confirm the image is actually published to Artifactory with the expected `2.0.0.10` tag before dev/QA can pull it.
- `Provisioner/Api/ProvisionerController.cs` - Each of the four endpoints now: (1) returns `void` (not `ActionResult`), (2) stamps `model.RequestId = trace.GetRequestId()` first, (3) calls a void-returning `validator.ValidateProvision/ValidateConfigure/ValidateOperation` that throws `ValidationException` instead of returning an error string. New `ITrace` dep is injected. The Provision/Configure paths now take `MachineProvisionRequest` / `MachineConfigureRequest`; Destroy and Reboot take `MachineOperationRequest`.
- `Provisioner/Exceptions/impl/ValidationException.cs` - File renamed from `BadRequestException.cs`. Same `HttpStatusCode.BadRequest` + `Information` severity; the parameterless constructor with default message "Bad request" is dropped, message is now mandatory.
- `Provisioner/GCP/GcpProvisioner.cs` - Core rewrite of the IP-handling logic:
  - Removes `IGceAddressUtils`, `ISettings`, and `TimeProvider` from the constructor; adds `IValidator`.
  - Removes the entire IP-pool dance from `ProvisionVM`: no more `GetAddressDetails(vmName)`, the "IP in use" check (`if (address.Status == "IN_USE") throw`), `InsertAddressDetails`, no manufactured `VmNamePrefix + ProductName + timestamp` vm-name, no `Thread.Sleep(10000)`, no `GetInstance(...).Status == "RUNNING"` post-poll. Replacement: validate, report "Provisioning" (no IP yet), `GetInstanceTemplate`, `CreateInstanceFromTemplate(vm.VMName, vm.VMSize, instanceTemplate)`, then `gceInstanceUtils.GetIpAddress(vm.VMName)`, report "Provisioning" again with the IP, and conditionally enqueue CONFIGURE only when `vm.Active`.
  - `DestroyVM` removes the `radar.RemoveIpFromServerAsync(vm.Id)` call.
  - `ConfigureVM` now resolves the IP at the moment of configure with `gceInstanceUtils.GetIpAddress(vm.VMName)` (a synchronous GCP Compute API call per configure - extra latency and quota consumption for reconfigure/rename traffic) and passes it into `ssh.Connect(ip)` and `ssh.UploadAsync(client, vm, ip)`.
  - `ReportSuccessAsync` signatures lose the `vmName` parameter (`Radar.cs`, `IRadar.cs`, `SuccessPayload.cs` - `VmName` removed, `IP` becomes `string?`).
- `Provisioner/Libraries/Gce/IGceAddressUtils.cs` + `impl/GceAddressUtils.cs` - **deleted entirely**, including `DeleteAddress`, `GetAddressDetails`, `InsertAddressDetails`. The dead-code `DeleteAddress` (had a FIXME "no references") goes with them.
- `Provisioner/Libraries/Gce/IGceInstanceUtils.cs` + `impl/GceInstanceUtils.cs` - Adds `string GetIpAddress(string instanceName)` (returns `instance.NetworkInterfaces.FirstOrDefault().NetworkIP`, throws `ApplicationException` if null/empty). `CreateInstanceFromTemplate` signature drops the `Address` param and now takes `(string name, string size, InstanceTemplate)`.
- `Provisioner/Libraries/ISettings.cs` + `impl/Settings.cs` - Drops `VmNamePrefix`. Adds `int SshDelaySeconds`.
- `Provisioner/Libraries/ISsh.cs` + `impl/Ssh.cs` - `Connect(int id, string product, string ip)` becomes `async Task<ISshClient> Connect(string ip)`. New retry loop uses `client.ConnectAsync(new CancellationTokenSource().Token)` + `Task.Delay(settings.SshDelaySeconds * 1000)` on non-final attempts (replacing the old `Thread.Sleep(1000)`); removes the blind `client.HostKeyReceived += (sender, e) => e.CanTrust = true;` line (the FIXME warning about it is gone). `UploadAsync` now takes `(client, MachineConfigureRequest model, string ip)` and stamps `IpAddress = ip` on the SSH payload instead of `data.IP`.
- `Provisioner/Libraries/ITemplateUtils.cs` + `impl/TemplateUtils.cs` - `ConfigureInstanceResource` no longer takes `Address`. Both private helpers `populateInstanceResourceWithNetworkInterface` (which used to set `networkInterface.NetworkIP = address.Address_`) and `populateInstanceResourceWithDisk` are inlined into `ConfigureInstanceResource`. The network interface now does `AccessConfigs.Clear()` then `instanceResource.NetworkInterfaces.Insert(0, networkInterface)` - the VM keeps the template's subnet binding but no external/access config and no forced IP. **Note:** `AccessConfigs.Clear()` strips any external/public-IP attachment from the template; if any Jenkins server VM type needed an external IP for direct internet ingress, this regresses.
- `Provisioner/Libraries/ITrace.cs` + `impl/Trace.cs` - New abstraction `string GetRequestId()` over `IHttpContextAccessor`. **Note: not identical to Radar's ITrace** - Radar exposes `GetTraceId()` while the provisioner exposes `GetRequestId()`. The two services have parallel but distinct trace APIs.
- `Provisioner/Libraries/IValidator.cs` + `impl/Validator.cs` - Returns `void` (throws `ValidationException`) instead of `string?`. Required fields now include `RequestId`. `IP` is no longer validated. `ValidateDestroy` collapses into the generic `ValidateOperation` (Id + VMName only).
- `Provisioner/Models/Operations/*` - New request hierarchy: `WithTrace` (RequestId) -> `MachineOperationRequest` (+Id, VMName) -> `MachineConfigureRequest` (+ProductName, ProductId, VMSize, Token, Action) -> `MachineProvisionRequest` (+Name, Version, Active). The old `TemplateProvision.IP`, `ProvisionIP`, `VMName` properties and `VMDestroy` / `VMProvision` are deleted. `ConfigurationSshPayload` and `ConfigurationSecretsPayload` convert all fields to `required` - callers must set every field or compilation/runtime fails.
- `Provisioner/Processors/*` - `IProcessor<T> where T : WithTrace` - every queue payload must now carry a trace id. The per-processor `Validate(...)` method is removed (validation already happens inside `Provision/Configure/Destroy/Reboot VM`), and the `IValidator` constructor dependency is dropped from `ConfigureProcessor`, `DestroyProcessor`, `ProvisionProcessor`, `RestartProcessor`. `MessageListener` now scopes the log with `requestId = payload.RequestId` and drops its previously self-generated `traceId`. **The per-message `if (string.IsNullOrEmpty(error))` branch is gone**, so a payload that fails validation now throws out of `processor.Action(payload)`; whether the queue acks or redelivers depends on the surrounding `try` (not in visible diff) - a poison-message loop is possible if the queue redelivers on exception.

**In plain English:** the provisioner stops pre-reserving an IP and instead lets GCP pick one when it creates the instance, then reads it back from the instance object. The big knock-on effect is the introduction of a per-request `RequestId` that flows from the HTTP controller through the queue payload to the processors, and a switch from "validator returns error string" to "validator throws ValidationException". The wire format on RabbitMQ changes shape, so in-flight messages are a deploy-time concern.

### PR #27 [orbit-delivery]: "[PDSBUIL-3605] Dotnet provisioner update"
This PR rolls **dev only** to provisioner `2.0.0.10` + backend `0.0.0.834`. QA and PROD promotion is not part of this PR and is a follow-up ops action.

**Files:**
- `group_vars/dev/provisioner.yml` - Bumps `provisioner_version` from `0.0.0.3612.6` to `2.0.0.10` (semver jump - the `2.0.0.x` line is the dotnet provisioner deployment introduced by PR #22 / PDSBUIL-3612) and **removes** `vm_prefix_name: jenkins-`. Dev's provisioner is being replaced with a new versioning scheme, and the per-environment VM-name prefix is no longer used (matches the `ISettings.VmNamePrefix` removal).
- `group_vars/dev/radar.yml` - Bumps `backend_version` from `0.0.0.3605.1` to `0.0.0.834`.
- `roles/provisioner/files/provisioner.env.j2` - Drops `AppSettings__VmNamePrefix={{ vm_prefix_name }}`. **Fixes a previous variable swap bug**: `LdapBindPassword` was being set to `{{ ldap_bind_username }}` and `LdapBindUsername` to `{{ ldap_bind_password }}`. Now corrected. Independent of the IP-removal work but rides along.
- `roles/provisioner/files/provisioner.service.j2` - Adds `--user "{{ orbit_id.stdout }}"` to the `docker run` of the provisioner container. The container no longer runs as root.
- `roles/provisioner/tasks/main.yml` - New task `Capture orbit uid and gid string` (`shell: "grep orbit /etc/passwd | cut -d : -f 3,4"`, `register: orbit_id`, `changed_when: false`) that feeds the previous line.
- `roles/radar/files/ops-agent.yaml` - Adds an `exclude_logs` filter named `filter_provisioner` (`jsonPayload.app != "orbit-provisioner"`) and a new `provisioner_log` pipeline (receivers: `docker_logs`; processors: `parse_docker`, `ensure_app_field`, `filter_provisioner`, `parse_json_log`, `promote_gcp_fields`). The orbit-provisioner container now has dedicated GCP ops-agent log ingestion.
- `roles/system/files/orbit.key` - Ansible-vault-encrypted file is re-encrypted (different ciphertext, much shorter - 26 vs 174 ciphertext blocks). Cannot inspect plaintext from the diff. The length change is suspicious but ansible-vault re-encryption can legitimately produce very different ciphertext lengths depending on parameters; needs out-of-band verification with dev that the underlying private key was not rotated.

**In plain English:** dev gets the new provisioner build, the host-uid-mapped provisioner container, a dedicated GCP log pipeline for the provisioner, and the stale `vm_prefix_name` setting is retired. A small but real bug in the LDAP env-var mapping is fixed as a side effect.

## What LLM (me) thinks - assessment
**Verdict: minor gap (specify)** - the design is coherent and the cleanup is large but disciplined; my concerns cluster around (a) deploy-time behavior under in-flight queue messages and the migration-ordering of the second `VMName NOT NULL` migration, (b) the dropped `client.HostKeyReceived` blind-trust callback, whose impact depends on a `SshFactory.CreateSshClient` wrapper not visible in the spool, and (c) the orbit.key ciphertext length change, which is most plausibly a benign re-encrypt but cannot be verified from the diff alone.

- **`GcpProvisioner.ProvisionVM` IP read immediately after instance create** - after `CreateInstanceFromTemplate(vm.VMName, vm.VMSize, instanceTemplate)`, the next line is `gceInstanceUtils.GetIpAddress(vm.VMName)`. There is no wait/poll between instance create and IP read. The previous code at least had a `Thread.Sleep(10000)` + `GetInstance` status poll. GCP's `Insert` returns when the operation is accepted, not when the instance is `RUNNING`; the network interface IP is typically assigned at insert-time, but **uncertain** whether the `Get` call immediately after `Insert` is guaranteed to see `NetworkInterfaces[0].NetworkIP` populated. If `CreateInstanceFromTemplate` awaits `Insert(...).PollUntilCompletedAsync(...)` internally, this is fine - but the impl is truncated from the spool. Ask the dev.

- **`Ssh.cs` HostKeyReceived removal** - the new `client.ConnectAsync(...)` call no longer attaches a `HostKeyReceived` blind-trust handler. **Uncertain** whether this is a regression: Renci.SshNet by default raises `HostKeyReceived` with `e.CanTrust = true` in most versions, so behavior may be unchanged - but if a `SshFactory.CreateSshClient` wrapper (not in the diff) was relying on the explicit attachment for a real trust policy, this regresses. Either way, the removal of the explicit blind-trust line is a *positive* security signal in principle, but requires confirming the wrapper's behavior. Flag to dev.

- **`Ssh.cs` retry-loop hygiene** - the retry loop creates `new CancellationTokenSource()` for each `ConnectAsync` call. The token is never cancelled and the `CTS` is never disposed; passing `CancellationToken.None` would be equivalent and avoid the leak. Minor IDisposable hygiene issue. Also the delay only fires on non-final failed attempts inside the catch - no delay before the first attempt - which is the intended pattern but worth knowing when interpreting logs. If `client.ConnectAsync` returns without exception but `client.IsConnected` is false, the loop exits and the code falls through to `throw new ApplicationException` below.

- **`RadarBackend/Controllers/ProvisioningController.cs`** removes `RemoveIpFromServer` cleanly with no callers left in the visible diff, and the provisioner-side `Radar.RemoveIpFromServerAsync` call in `DestroyVM` is removed in lockstep. Cross-side consistency holds.

- **`Validator.cs ValidateProvision`** now requires `model.VMName` to be non-empty. Previously the provisioner *generated* the VM name (`settings.VmNamePrefix + vm.ProductName + "-" + timestamp`). The naming responsibility has therefore moved upstream to Radar (which now must provide `VMName` when posting `/image/provision`). **Uncertain** whether Radar's `MessageQueue.ProvisionAsync` (one of the 20 files truncated from the spool) actually sets a `VMName` on the outbound message. If it doesn't, every provision request 400s.

- **`20260501142036_DroppedIpConfig` migration** - the up-migration drops `ServerIpConfig`. There is no visible reference to a backfill of `Servers.IP` from `ServerIpConfig` before drop. The migration body file (not the Designer) is not in the spool. If the migration is a hard drop, any historic IP-pool data is lost. Whether that matters depends on whether anything relied on it post-cutover (likely not, given the new flow). Rollback requires a manual EF down migration plus DB restore.

- **`Active=false` branch** - the new `if (vm.Active)` check in `ProvisionVM` conditionally enqueues CONFIGURE only when active. When `Active` is false the VM is provisioned and the code logs "Leaving inactive instance in stand by" without calling `ReportSuccessAsync("StandBy")`. The old code had a `StandBy` status report - but that old report was tied to `instance.Status != "RUNNING"` after the 10s sleep (i.e., a "not yet running" path), not specifically to a deliberate `Active=false` flag. The mapping is not 1:1, but the consequence is: any Radar UI / consumer that polled for a "StandBy" status will now never see one. Worth flagging to dev.

- **`orbit.key` re-encryption** - ciphertext shrank from ~174 to ~26 lines. This is suspicious but plausibly a benign re-encrypt (different cipher params, padding, or encoding can produce drastically different lengths). Worth asking dev out-of-band whether the underlying key actually rotated - if it did, every Jenkins VM provisioned with the old public key becomes unreachable until its `authorized_keys` is updated. Not a "real risk" without evidence; a question to confirm.

## Cross-check (security / errors / tests / edges)

- **Security:**
  - The `client.HostKeyReceived += (sender, e) => e.CanTrust = true;` removal is a *positive* security change in principle (no longer blind-trusting any host key), conditional on a deliberate trust policy in the `SshFactory` wrapper (not visible). If nothing replaces it and Renci's default is also to trust, behavior is unchanged; if Renci's default rejects unknown keys, this breaks first-SSH.
  - `roles/system/files/orbit.key` re-encrypts the private key. Cannot verify plaintext is unchanged from the diff. Concrete verification step: after deploy, SSH from the new provisioner container into a pre-4.19.0 dev Jenkins VM as the `orbit` user using key auth - success confirms the plaintext is unchanged.
  - Adding `--user "{{ orbit_id.stdout }}"` to `docker run` is good for de-privileging, but `orbit_id` is captured via `grep orbit /etc/passwd | cut -d : -f 3,4`. If `/etc/passwd` lookups return no row (freshly-bootstrapped host where the orbit user creation hasn't happened yet, or tasks ordered wrong), `orbit_id.stdout` is empty and `--user ""` either errors or silently runs as root. The ansible role should guarantee user creation before this task, or add a defensive `failed_when: orbit_id.stdout == ''`.
  - Trace id is `HttpContext.TraceIdentifier` or `Guid.NewGuid()` - not sensitive, no PII leak risk.

- **Error handling:**
  - `GcpProvisioner.ProvisionVM` wraps everything in `try { ... } catch (Exception err)`. The new `GetIpAddress` throws `ApplicationException` if no IP - bubbles into the existing catch.
  - `validator.ValidateXxx` now throws `ValidationException` (mapped to 400) **inside** the controller before any queue publish. But `validator.ValidateProvision` is *also* called again inside `GcpProvisioner.ProvisionVM` after the message has already been popped from the queue. If validation fails there, the catch reports to Radar via `radar.ReportErrorAsync`. Double validation but defensive - fine.
  - `MessageListener.ProcessMessageAsync` drops the wrapping `if (string.IsNullOrEmpty(error)) ... else logger.LogError` - there is no per-message `Validate` call anymore. Failures will now throw out of `processor.Action(payload)`. If the queue is configured to redeliver on uncaught exception, an invalid message becomes a poison message that loops forever. The surrounding `try` (not in visible diff) determines ack/nack semantics - confirm with dev.
  - `MachineConfigureRequest.Action` is `required string`. Old `TemplateProvision.Action` was default-empty. Any existing in-flight queue message that doesn't have an `Action` field will now fail to deserialize - a deployment-ordering concern: in-flight messages from the old format become poison messages on the new consumer.
  - `ConfigurationSshPayload` and `ConfigurationSecretsPayload` convert every property to `required`. If any caller fails to set every single field, construction will throw. Worth confirming `UploadAsync` sets every required field (especially the new `IpAddress = ip` mapping).

- **Tests:** prs.json lists test files for the provisioner (`ProvisionerControllerTest.cs`, `GcpProvisionerTests.cs`, `SshTests.cs`, `ValidatorTests.cs`, `ValidatorUtilsTests.cs`, `*ProcessorTests.cs`) and for radar-backend (`ProductControllerTest.cs`, `ProvisioningControllerTest.cs`, `ProvisioningServiceTest.cs`, `MessageQueueTest.cs`). **None of the test diffs are present in the spooled diff on disk** (the provisioner spool ends at line 1500 of 2544; the radar-backend spool ends mid-migration designer). Cannot judge test coverage from evidence. **Action for QA before sign-off:** re-fetch the full diffs (or browse the source repo on `github.trellix.com`) to inspect `tests/` directories in both repos, looking specifically for coverage of the new `MachineXxxRequest` types, the new `Validator` behavior, and the new `GetIpAddress` path.

- **Edge cases:**
  - **Cross-repo consistency:** Radar now passes `VMName` to `ReconfigureServerAsync(...)` (`ProductController.cs`) and the provisioner's `MachineOperationRequest.VMName` is `required` - these align. Radar drops `server.IP` from the call args; provisioner no longer needs it. Consistent.
  - **Idempotency / rollback:** there is no rollback path for the deleted `ServerIpConfig` table beyond a manual EF down-migration. Once 4.19.0 is deployed, returning to 4.18 requires schema restore from snapshot.
  - **Concurrency:** removing the IP-reservation step removes the race window where two parallel provisions could grab the same IP from the Radar pool. GCP subnet auto-assign handles its own concurrency. Net win.
  - **Subnet exhaustion:** without Radar's pool, an exhausted subnet now manifests as a GCP `Insert` failure rather than a Radar-side "no IP available" error. Operators should confirm the dev/QA/PROD Jenkins-server subnets have enough free primary-range IPs before the cutover.
  - **External IP regression:** `TemplateUtils.ConfigureInstanceResource` does `networkInterface.AccessConfigs.Clear()`. Any VM type whose template included an `AccessConfig` for an external/public IP loses it - the resulting VM is internal-only. Confirm no Jenkins server flavor needs an external IP.
  - **Ordering in CI:** the new `delivery` block in the provisioner Jenkinsfile pushes the image **after** compile but separately. Relies on `buildProfile.checkoutBuildSHA` and `delivery {}` semantics from pipeline-common - assumed fine but not verified.
  - **Active=false consumer impact:** new `if (vm.Active)` branch - when `Active` is false the VM is left without a CONFIGURE enqueue and without a "StandBy" status report. May break upstream consumers polling for "StandBy". Flag to dev.

## Questions for the dev
- **Rolling-deploy sequence:** must Radar `0.0.0.834` be deployed before provisioner `2.0.0.10` (so the new message shape is what's enqueued), or vice versa? What happens to in-flight queue messages of the old shape if the provisioner restarts first? Is the queue topology (exchange / routing key / queue name) stable, or does the topology also change so a queue rebuild is required?
- **`CreateInstanceFromTemplate` LRO completion:** does the impl (not in the visible diff) await `Insert(...).PollUntilCompletedAsync(...)` before returning, or does it kick off the LRO and return? If the latter, the immediately-following `GetIpAddress` can race against GCP's IP assignment.
- **`Ssh.cs` HostKeyReceived removal:** does `SshFactory.CreateSshClient` install its own host-key acceptance policy, or is the implicit expectation that Renci's default-trust applies? What's the host-key trust model post-change?
- **`VMName` generation responsibility:** old code generated the name from `settings.VmNamePrefix + ProductName + timestamp`. Where does `VMName` get generated now - in Radar's `MessageQueue.ProvisionAsync`? Confirm there's no path where Radar enqueues a provision without a `VMName`, and confirm the naming scheme won't collide with existing GCP instance names.
- **`Active=false` status reporting:** old code reported `Status = "StandBy"` in the (related) "not yet running" branch; the new code logs "Leaving inactive instance in stand by" but does not call `ReportSuccessAsync` with that status. Was "StandBy" intentionally dropped? Does any Radar UI / external consumer poll for it?
- **`orbit.key` re-encryption:** is this a re-encrypt of the same plaintext or an actual key rotation? If rotated, what is the migration plan for existing Jenkins VMs whose `authorized_keys` still has the old public key?
- **Provisioner version jump:** the bump from `0.0.0.3612.6` to `2.0.0.10` aligns with the `2.0.0.x` dotnet-provisioner line from PDSBUIL-3612. Confirm dev rollout intent (this isn't a fresh semver-major decision, just continuation of the dotnet rewrite).
- **`MessageListener` poison-message behavior:** with per-message `Validate` removed, failing payloads now throw out of `processor.Action`. Does the surrounding `try` ack-and-discard, nack-with-requeue, or dead-letter? Confirm no infinite redelivery loop.
- **Validation suite drift:** has dev grep'd `repos/orbit-validation/` and `repos/pdsValidation/` for callers of `/UnassignedIPs` or `/RemoveIpFromServer`? Those tests will break on 4.19.0.
- **QA / PROD rollout:** the orbit-delivery PR is dev-only. What is the planned QA and PROD release ticket for this provisioner+backend combo, and are QA/PROD subnets configured for GCP auto-assignment the same way the dev subnet is?

## What QA should test - concrete plan
1. **Pre-deploy DB pre-check.** On the QA Radar SQL Server run `SELECT COUNT(*) FROM Servers WHERE VMName IS NULL;` BEFORE applying migrations. If non-zero, the `20260514181629_ServerVmNameIsNotNull` migration will fail. Run the same on a prod-data snapshot prior to PROD release; backfill any nulls.
2. **Pre-deploy: snapshot the Radar SQL Server DB** so a rollback restore is available (the `ServerIpConfig` drop is irreversible without restore).
3. **Pre-deploy: drain RabbitMQ.** Before bouncing the provisioner, check RabbitMQ management UI for non-zero depth on the provision/configure/destroy/restart queues; drain or document the discard before restart, since the message shape changes (`RequestId` required, `IP` field removed, new `Machine*` types).
4. **Provision a Jenkins VM end-to-end via Radar UI in dev** (post-deploy of 4.19.0 dev builds). Verify in the Radar DB `Servers` row that `IP` is populated. Run `gcloud compute instances describe <vm> --format='value(networkInterfaces[0].networkIP)'` and confirm it matches `Servers.IP` exactly.
5. **Confirm `ServerIpConfigs` table is gone.** On the dev Radar DB run `SELECT * FROM INFORMATION_SCHEMA.TABLES WHERE TABLE_NAME='ServerIpConfigs';` - expect zero rows.
6. **Hit the deleted Radar endpoints to confirm they're 404:** `GET https://radar-dev.orbit.corp.entsec.com:8080/v1/api/Provisioning/UnassignedIPs` and `POST .../api/Provisioning/RemoveIpFromServer?serverId=<any>`. Expect 404, not 500.
7. **End-to-end trace-id correlation.** Trigger a provision from the Radar UI; capture the `X-Request-Id` (or `TraceIdentifier`) returned by the Radar controller response headers; `docker logs orbit-provisioner.service` and grep for that exact value to confirm `RequestId` propagates through RabbitMQ.
8. **Trigger a Product RENAME** (PUT `/api/Product`) and tail the provisioner container logs for a structured `requestId=...` field on the reconfigure message - confirms `ProductController.cs` is propagating the trace id.
9. **Destroy a provisioned VM** and confirm: GCP instance gone, no call to a non-existent `RemoveIpFromServer` endpoint shows up in the provisioner logs, and no leftover IP reservation in GCP `Addresses`.
10. **`SshDelaySeconds` honored.** Set `AppSettings__SshDelaySeconds=5` in the dev provisioner env, trigger a configure against a VM with sshd temporarily stopped, and confirm the retry interval in logs is 5s (not the old hardcoded 1s) and that `MaxRetries` caps the loop.
11. **Provision with `Active=false`.** Send a provision request with `Active=false`; confirm the VM exists in GCP, the `Servers` row exists with the GCP IP, NO CONFIGURE message is enqueued in RabbitMQ, and capture what Radar UI shows as the resulting server status (document the new expected behavior since "StandBy" appears to no longer be reported).
12. **Validator rejects malformed messages.** POST to the provisioner `/provision` endpoint with a body missing `RequestId` and confirm HTTP 400 with a `ValidationException` body.
13. **Provisioner container runs as orbit uid, not root.** After PR #27 deploys to dev, run `docker inspect orbit-provisioner.service --format '{{.Config.User}}'` and `docker exec orbit-provisioner.service id` - expect non-root, matching the orbit user's uid:gid.
14. **GCP ops-agent `provisioner_log` pipeline ingests logs.** In GCP Logs Explorer filter `jsonPayload.app="orbit-provisioner"` against the dev project after deploy; confirm new log entries appear within 1 minute of a triggered provision.
15. **Confirm orbit.key plaintext unchanged.** SSH from the new provisioner container (running as orbit uid) into one existing pre-4.19.0 dev Jenkins VM as the `orbit` user using key auth - success confirms the re-encryption didn't change the underlying private key.
16. **LDAP credential-swap fix doesn't regress.** Trigger any provisioner flow that performs an LDAP bind (configure of a Jenkins VM that joins via LDAP) and confirm no auth failures in the dev orbit-provisioner logs.
17. **Rollback dry-run.** On a throwaway QA DB copy, apply the up migration, then apply the EF down migration (`dotnet ef database update <previous>`), and confirm the schema is restored. Document that row data is not recoverable.
18. **Apply both migrations in QA** against a copy of prod data: confirm `20260501142036_DroppedIpConfig` succeeds, then confirm `20260514181629_ServerVmNameIsNotNull` succeeds.
19. **Confirm provisioner env-file shape.** Read the dev provisioner container logs at startup and confirm both `AppSettings__SshDelaySeconds` is consumed and the absence of `AppSettings__VmNamePrefix` does not produce warnings.
20. **Subnet capacity sanity-check.** Confirm dev (and later QA/PROD) Jenkins-server subnets have enough free primary-range IPs for expected churn; without Radar's pool an exhausted subnet manifests as a GCP `Insert` failure.

**Jenkins jobs to consider** (from `plan.json`): `Jenkins Server Provisioning` (`/product/proteto/job/ProTeTo/job/Generic_Tests/job/JenkinsServerProvisioning/`) is the canonical end-to-end test for this ticket; `Radar Validation` (`.../Generic_Tests/job/RadarValidation/`) covers the controller-level changes. `PreReleaseSpotCheck`, `BOM Lifecycle`, and `Auth & SSO Validation` were auto-included by the rules engine but are less directly relevant - QA should consider whether to deselect them.

## Questions for QA (you / Deepanshu)
- Is there an existing validation case that asserts `Server.IP` matches the GCP instance's `networkIP` after provisioning? If not, propose adding a case `validate-server-ip-matches-gcp` under `repos/orbit-validation/jenkinsprovisioning/`.
- Is there an existing validation that hits the Radar `RemoveIpFromServer` or `UnassignedIPs` endpoints? If so, delete/skip before this release ships - they'll start 404'ing. Also grep `repos/pdsValidation/` for the same.
- Is there a known QA dataset (test products / test servers) in dev whose `VMName` is null and would block the second migration?
- Does the orbit-validation suite already have a way to assert RabbitMQ message shape (e.g., for the new `RequestId` field), or is queue-payload shape historically untested? If it does, it needs updating to the new `Machine*` request types.
- For the dropped `client.HostKeyReceived` blind-trust callback: is there a known reusable validation in orbit-validation that proves a fresh VM is SSH-reachable from the provisioner on first attempt? This is the test most likely to catch a regression.
- We don't have a known QA test for "provision with `Active=false`". Should one be added, or is that an unused code path?
- Is there a Jenkins job in QA that drains/rebuilds the provisioner RabbitMQ queues? Should it run as part of release deploy to flush old-shape messages?
- Does QA have a GCP Logs Explorer saved query for provisioner logs, or does one need to be created as part of this release?
- What is the QA process for verifying an ansible-vault re-encrypted file? Do we have an out-of-band way to confirm the plaintext matches, or do we rely solely on dev's word + an SSH smoke test?

## Learning notes for QA
The Orbit "provisioner" service is the C#/.NET RabbitMQ consumer that owns the lifecycle of per-product Jenkins **server** VMs in GCP (distinct from build-node provisioning, which is NPS/CDA via orbit-pypeline - see `.claude/knowledge/orbit-architecture.md`). It lives in `repos/orbit-provisioner/Provisioner/`, with controllers under `Api/`, the GCP-specific implementation under `GCP/`, the cross-cutting abstractions under `Libraries/`, and the per-queue handlers under `Processors/`. The flow is HTTP POST to `ProvisionerController` -> publish to RabbitMQ -> `MessageListener<T,P>` pulls the message -> `IProcessor<T>.Action` is invoked -> which delegates to `IProvisioner` (`GcpProvisioner` in our case). DI is wired in `Program.cs` (not in this diff) and the abstractions plus impls follow the `I*` / `impl/*` convention. The companion Radar service (`repos/radar-backend/RadarBackend/`) owns the SQL Server data model (`Data/BaseContext.cs`, `Models/Entities/`), receives status callbacks via `Controllers/ProvisioningController.cs`, and is the single source for a Jenkins server's identity (`Server` table) and provisioning history.

The third repo in this ticket - **orbit-delivery** - is the ansible-driven host-configuration layer for the orbit-app VMs that host the Radar service and provisioner container. It is distinct from orbit-pypeline (which provisions build nodes); orbit-delivery applies templated systemd units and env files to the orbit-app boxes. The Docker image for the provisioner is built by the orbit-provisioner Jenkinsfile, pushed to `artifactory.trellix.com`, then pulled by the orbit-delivery `provisioner.service.j2` systemd unit using the version pinned in `group_vars/<env>/provisioner.yml`. Radar applies its EF Core migrations on startup (the `20260501142036_DroppedIpConfig` and `20260514181629_ServerVmNameIsNotNull` files in `RadarBackend/Migrations/` are the migration scripts; their `Designer.cs` files are EF's serialized model snapshots used by the migrations tooling - do not edit by hand).

Three identifiers are now in play and worth distinguishing: (a) ASP.NET's `HttpContext.TraceIdentifier`, (b) Radar's new `ITrace.GetTraceId()` (returns `TraceIdentifier` or fresh GUID), and (c) the provisioner's new `ITrace.GetRequestId()` (same shape, different method name). Radar stamps `GetTraceId()` onto the outbound `ReconfigureServerAsync` call; the provisioner stamps `GetRequestId()` onto the inbound request models. Whether these two ids ever match end-to-end depends on whether Radar's `MessageQueue.*` methods serialize the Radar trace id into the queue payload that the provisioner controller then receives (one of the truncated files - confirm). There is no separate `pipeline-common` correlation id being threaded here; Jenkins-side correlation is independent.

The new request hierarchy on the RabbitMQ wire is `WithTrace` (`{ "RequestId": "..." }`) -> `MachineOperationRequest` (adds `Id`, `VMName`) -> `MachineConfigureRequest` (adds `ProductName`, `ProductId`, `VMSize`, `Token`, `Action`) -> `MachineProvisionRequest` (adds `Name`, `Version`, `Active`). A typical provision JSON now looks roughly like `{"RequestId":"<guid>","Id":42,"VMName":"jenkins-proteto-1","Name":"...","Version":"...","Active":true,"ProductName":"proteto","ProductId":7,"VMSize":"e2-standard-4","Token":"...","Action":"PROVISION"}` (exact field set may vary - confirm against the source).

Operationally, this ticket matters because IP-allocation drift between Radar's idea of "reserved" IPs and GCP's actual subnet state has historically been a source of stuck provisions. After 4.19.0, GCP's subnet auto-assignment is the single source of truth, Radar simply records what GCP reported, and the entire `ServerIpConfig` pool table is gone. The Radar Validation and Jenkins Server Provisioning jobs in `/product/proteto/job/ProTeTo/job/Generic_Tests/` are your end-to-end smoke. Migration ordering matters: `20260501142036_DroppedIpConfig` must apply before `20260514181629_ServerVmNameIsNotNull` (which makes `Server.VMName` non-null) - if there is any historic `Server` row with `VMName IS NULL`, the second migration will fail in prod. Pre-check the prod DB before the release.

## Progress

_Last refreshed: 2026-06-09T12:40:49Z_

**Current state:**
- Jira status: **Ready for Testing**
- Risk (deep-review): **high**
- Correctness verdict: draft has minor issues
- Completeness verdict: usable but gappy
- Outstanding Questions for dev: **10**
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
2. **Adversarial correctness reviewer** independently re-read the diffs and flagged 8 factual issues / 5 hallucinated citations / 4 weak verdicts / 8 missing concerns.
3. **Adversarial completeness reviewer** flagged 5 missing requirements / 4 weak PR summaries / 12 missing test steps / 9 missing dev-questions / 7 missing QA-questions.

Final verdicts:
- Correctness reviewer: draft has minor issues
- Completeness reviewer: usable but gappy




