# Orbit build-node labels

Canonical catalog of the 43 build-node labels the fleet-smoke probe fans out across (`.claude/state/npsbuild_analysis/TriggerJobs.txt`, fetched 2026-06-10 from `orbit-validation` master). One row per label, with VM-vs-Docker dispatch, health status, and known caveats.

Companion reads: [[orbit-architecture]] (fleet topology, the 4 template concepts, vsphere `MasterImage/Stage/Prod` folders), [[orbit-node-execution]] (two-agent dance, OSX provisioning, `KeepFailedNode`), [[failure-modes]] (live failure signatures by label), [[orbit-jenkinsfile-anatomy]].

## TL;DR — opinionated defaults

- **Linux signing probe canary** → default to `mlos3_latest`. Confirmed end-to-end signing success on QA on 2026-06-12 (NpsEnhancedCanary #3, BuildRecord 2085604, `.claude/state/canary3_console.txt:6013, :6369, :6692`). Pip-config stall resolved on QA 2026-06-11; PROD pod template may not yet be refreshed — re-verify before relying on it there (`failure-modes.md:19`).
- **Linux generic CI (pip install, modern git, modern Python)** → default to `rhel81_latest`. Confirmed orbit_pypeline 2.15.0.1 + Radar BOM init clean (`failure-modes.md:19`). Watch for the missing-`hostname` trap (`failure-modes.md:17`) — use `uname -n` instead.
- **Windows VS / product overlay testing** → default to `w2k22-orbit` (modern base) or `w2k22-docker-orbit` if you specifically need a Windows container. The `w2k16-*-orbit` family is fine for legacy product-overlay testing (ENS, DLP, UnifiedEndpoint, OVF).
- **macOS** → match Xcode/OS to the product under test. There is no Docker option for macOS — always NPS-VM via Mac Mini / vsphere ESX (`orbit-node-execution.md`).
- **Avoid** `mlos3_latest` for jobs needing modern `git` (ships 1.8.3.1), modern Python (3.6.8), or the `7z` binary (only `7za` present). Evidence: `.claude/state/canary3_console.txt:4830, :4965, :5097-5101`. Use `rhel81_latest` instead — modulo the hostname caveat.
- **Avoid** the bare-distro EOL labels (`oel6`, `ubuntu1404`, `ubuntu1604`, `centos7_latest`, `debian9_latest`, `rhel72`, `rhel76`) for new work — they exist only for legacy-coverage matrices.

## The 43 labels at a glance

| Label | VM/Docker | OS family | Health | Notes |
|---|---|---|---|---|
| `amazon_linux2` | VM | amazon-linux | ? | Bare distro name; likely NPS AMI from orbit-ec2-image-builder. |
| `amazon_linux2023` | VM | amazon-linux | ? | Next-gen AL; same provisioning pattern as AL2. |
| `centos7_latest` | ? | mainstream-linux | ⚠ | EOL upstream (Jun 2024). Legacy coverage only. |
| `debian9_latest` | ? | mainstream-linux | ⚠ | Debian Stretch, EOL upstream. Legacy coverage only. |
| `debian10` | VM | mainstream-linux | ? | Buster, bare name → likely NPS template. |
| `debian11` | VM | mainstream-linux | ? | Bullseye, bare name → likely NPS template. |
| `linux-centos6-orbit` | ? | mainstream-linux | ⚠ | CentOS 6 EOL 2020. `-orbit` suffix but distro is dead. |
| `linux-centos9x64-orbit-image-builder` | Docker | mainstream-linux | ✅ | Image-builder pod template (paired with RHEL9 sibling). Matches CDA_TEMPLATES `orbit-image-builder` rewrite. |
| `linux-mlos3-orbit` | Docker | special-linux | ✅ | Modern `linux-*-orbit` naming; same family as the confirmed-Docker `mlos3_latest`. |
| `linux-RHELS9x64-orbit-image-builder` | Docker | mainstream-linux | ✅ | Image-builder pod template. Note: `orbit-architecture.md:254` lists it under a "Linux VM" header — header is miscategorising; the `-image-builder` suffix is the k8s pod-template convention. |
| `mlos3_latest` | Docker | special-linux | ⚠ | Signing works end-to-end; tooling probes fail (git 1.8.3.1, Python 3.6.8, no `7z`). Pip-config stall **resolved** on QA 2026-06-11. PROD may still be broken — re-verify. (`canary3_console.txt:4830, :4965, :5097-5101`; `failure-modes.md:19`) |
| `osx11p52-x11-orbit` | VM | osx | ✅ | macOS Big Sur 11.5.2 / Xcode 11. NPS VM (no Docker for macOS). Confirmed in `jenkins-index.md:29` (NPS_Tests). |
| `osx11p65-x12-orbit` | VM | osx | ? | macOS Big Sur 11.6.5 / Xcode 12, base. |
| `osx11p65-x12-skyhigh-orbit` | VM | osx | ? | macOS 11.6.5 / Xcode 12, Skyhigh flavor. |
| `osx12p5-x13-orbit` | VM | osx | ? | macOS Monterey 12.5 / Xcode 13, base. |
| `osx12p66-x14-trellix-orbit` | VM | osx | ? | macOS 12.6.6 / Xcode 14, Trellix flavor. |
| `osx12p66-x14-trellix-skyhigh-orbit` | VM | osx | ? | macOS 12.6.6 / Xcode 14, combined Trellix+Skyhigh toolchain. |
| `osx12p66-x14-unifiedendpoint-orbit` | VM | osx | ? | macOS 12.6.6 / Xcode 14, UEP flavor. |
| `oel6` | VM | mainstream-linux | ⚠ | Oracle Enterprise Linux 6, EOL. Legacy coverage. |
| `ole7.9_latest` | VM | mainstream-linux | ? | Oracle Linux Enterprise 7.9 (note `ole` vs `oel6` spelling inconsistency). |
| `rhel72` | VM | mainstream-linux | ⚠ | RHEL 7.2, very old. Legacy coverage. |
| `rhel76` | VM | mainstream-linux | ⚠ | RHEL 7.6. Legacy coverage. |
| `rhel7.9` | VM | mainstream-linux | ? | Last 7.x release. |
| `rhel80` | VM | mainstream-linux | ? | RHEL 8.0 bare name → NPS template. |
| `rhel81_latest` | Docker | mainstream-linux | ⚠ | **K8s pod template** on `qa-k8s-worker-rhel-0` (`failure-modes.md:17,:19`). orbit_pypeline installs clean; **missing `hostname`** — use `uname -n`. Assume only coreutils + bash. |
| `rhel9` | ? | mainstream-linux | ? | Could be NPS or a short alias to the RHEL9 image-builder pod. |
| `sles12` | VM | sles | ? | SLES 12 bare name → NPS vsphere template. |
| `sles15` | ? | sles | ? | Modern SLES; `orbit-architecture.md:254` cites `linux-sles15sp6x64-orbit` as a VM example. Bare `sles15` likely VM. |
| `ubuntu1404` | VM | mainstream-linux | ⚠ | Trusty, EOL 2019. Legacy coverage. |
| `ubuntu1604` | VM | mainstream-linux | ⚠ | Xenial, EOL. Legacy coverage. |
| `ubuntu1804_latest` | ? | mainstream-linux | ? | Bionic LTS. |
| `ubuntu2004` | ? | mainstream-linux | ? | Focal LTS; bare name, ambiguous dispatch. |
| `ubuntu2204` | ? | mainstream-linux | ? | Jammy LTS; bare name, ambiguous dispatch. |
| `w2k16_latest` | VM | windows | ⛔ | Win Server 2016, latest channel. **RETIRED in QA** — CDA_TEMPLATES rewrites it to `w2k16-latest-orbit-obsolete` and QA CDA returns 404 `CDA Machine not found` at `createPod`; build dies during provisioning before any stage. Use `w2k16_stable` (→ `w2k16-orbit`) or `w2k16-ens-orbit` instead. (`failure-modes.md`, 2026-07-31) |
| `w2k16_latest_bfa` | VM | windows | ? | BFA product/team flavor (suffix meaning unconfirmed). Maps via CDA_TEMPLATES key `w2k16-latest-bfa` → `w2k16-bfa-orbit`. |
| `w2k16_stable` | VM | windows | ? | Win Server 2016, stable channel pin. CDA_TEMPLATES: `w2k16-stable` → `w2k16-orbit`. |
| `w2k16-base-orbit` | ? | windows | ? | Modern base Win2016 template; could be K8s or vsphere. |
| `w2k16-dlp-orbit` | ? | windows | ? | DLP product overlay. |
| `w2k16-ens-orbit` | ? | windows | ? | ENS product overlay. |
| `w2k16-ovf-orbit` | ? | windows | ? | OVF image flavor. |
| `w2k16-unifiedendpoint-orbit` | ? | windows | ? | UEP product overlay. |
| `w2k22-docker-orbit` | Docker | windows | ✅ | Explicit `-docker-` segment → Windows container via k8s/YAD. |
| `w2k22-orbit` | ? | windows | ? | Modern Win Server 2022 base. `orbit-architecture.md:172,:252` warns same name may exist in BOTH K8s AND vsphere — confirm at runtime. |

Counts: windows 10, osx 7, mainstream-linux 21, amazon-linux 2, sles 2, special-linux 2. **No ARM labels** appear in TriggerJobs.txt — ARM coverage (if any) is a follow-up read against Radar `CDA_TEMPLATES` or k8s pod-template config.

## VM vs Docker — how dispatch is decided

The discriminator is **runtime, not naming**. Decision path in `pipeline-common/vars/node.groovy`:

1. `mapLabel(label)` (`node.groovy:31` → impl `node.groovy:231-239`) consults Radar config-group `CDA_TEMPLATES` and rewrites legacy keys to canonical template names (23 rewrites confirmed on radar-qa 2026-06-12; see [How to refresh](#how-to-refresh) for the dump).
2. `utils.getCloudTemplateDetails(guestLabel)` (`utils.groovy:1319-1329`) queries the live Jenkins `kubernetes` cloud for a pod template whose `.label` (whitespace-split) contains the label.
3. Branch at `node.groovy:48`:
   - `if (!cloudTemplateDetails || (cloudTemplateDetails && runOnDockerhost))` → **NPS-VM path**: hop to a `pypeline` agent, call `pypeline.provisionNode(label, <Win/OSXARM/OSX/Linux>, options)` → `orbit nps provision-node` → CDA clones a vsphere/GCE template.
   - else `node.groovy:112` (`if (agent.isKubernetes(env.NODE_NAME))`) → **K8s/Docker path**: run inside a `build-container` of the pod.

**Key nuance** (`orbit-architecture.md:172`): the same label name can exist in BOTH the Jenkins K8s cloud AND vsphere. So a label is "Docker" only if a K8s pod template binds it on the specific Jenkins instance; otherwise it falls through to NPS-VM. **One pod template can bind many labels** via its `.label` whitespace list — direct evidence on QA: `.claude/state/npsbuild_analysis/build_2_console.txt:63` shows pod `mlos3-mlos3-latest-mlos3-latest-old-mlos3-stable-zf43z` provisioned from template `mlos3 mlos3_latest mlos3_latest-old mlos3_stable` (one template, four labels).

### Docker indicators (heuristic — verify at runtime)
- `getCloudTemplateDetails != null` on the target Jenkins (**only reliable signal**).
- `-orbit` suffix on Linux labels (`orbit-architecture.md:251-254`). Caveat: same name may also exist in vsphere.
- `-image-builder` suffix → dedicated image-builder pod template.
- Legacy `*_latest` / `*_stable` Linux labels that the platform team has migrated onto a k8s pod template via the `.label` whitespace list (confirmed for `mlos3*` family and `rhel81_latest`).
- Explicit `-docker-` segment (`w2k22-docker-orbit`).
- Confluence guidance: "Use Docker containers for Linux unless you really need a VM" (`orbit-architecture.md:255`).

### VM indicators
- `getCloudTemplateDetails == null` on the target Jenkins.
- Bare-distro legacy names with no `-orbit` and no `_latest` k8s binding: `oel6`, `rhel72`, `rhel76`, `rhel80`, `sles12`, `ubuntu1404`, `ubuntu1604`, `debian10`, `debian11`.
- All `osx*` — no macOS container runtime in Jenkins K8s, so `node.groovy:62-64` (`label.startsWith('osx')`) routes to `pypeline.provisionNode('OSX')` regardless of `-orbit` suffix.
- Windows labels without `-docker-`: routed via `node.groovy:55-58` to `pypeline.provisionNode('Windows')` when no k8s pod template exists.

## Known issues

| Label | Failure mode | Workaround | Evidence |
|---|---|---|---|
| `mlos3*` family (pip-config) | Stale pip config pointed at `pds-pypi-copy-dnu-virtual` (DNU mirror, tops at 2.14.3.4) → `orbit_pypeline==2.15.0.1` install failed → `bom.initBOM` died with misleading "Failed to initialize BOM in Radar". Per-template, not per-instance. | **RESOLVED on QA** 2026-06-11. PROD may still be broken — fall back to `rhel81_latest` until platform team rebuilds container with corrected `/etc/pip.conf`. | `failure-modes.md:19`; QA re-test BuildRecord 2085337 |
| `rhel81_latest` (missing `hostname`) | Minimal RHEL container does not ship `/usr/bin/hostname` → `sh 'hostname'` fails with exit 127. Same class for `which`, `host`, `dig`, `nslookup`, `vim`. | Use `uname -n`, `$HOSTNAME`, or `cat /etc/hostname`. Add `set -eux` at top of multi-command `sh` blocks. Assume only coreutils + bash. | `failure-modes.md:17` (sandbox/deepanshu/smoke-jenkinsfile #6) |
| `mlos3_latest` (old tooling) | git 1.8.3.1 (need ≥2.30), Python 3.6.8, no `7z` binary (only `7za`). NpsEnhancedCanary #3 tooling probes FAILED while signing probes PASSED on same pod. | Don't pick `mlos3_latest` for jobs needing modern git/Python/`7z`. For signing-only, it's fine — Jenkins SCM uses its own git (2.47.3 / 2.52.0). Prefer `rhel81_latest` for modern tooling. | `canary3_console.txt:4830` (git), `:4965` (Python), `:5097-5101` (`7z`) |

### Healthy labels (confirmed live)

- **`mlos3_latest`** for signing + full pipeline-common lifecycle — all 3 signing probes PASSED on QA 2026-06-12 (BuildRecord 2085604): android-sign `:6013`, linux-kernel-sign `:6369`, mac-osx-sign `:6692`. Pod `mlos3-mlos3-latest-mlos3-latest-old-mlos3-stable-p8wf0`, template binding `mlos3 mlos3_latest mlos3_latest-old mlos3_stable`, pipeline-common 2.37.0 end-to-end against radar-qa.
- **`mlos3`** (template `mlos3 mlos3_latest mlos3_stable`) — PROD BasicAnyNodeTestGITHUB #2 (BuildRecord 2029073) full pipeline-common 2.36.1 end-to-end SUCCESS against PROD radar (`.claude/state/build2_console.txt:1286-1362`).
- **`rhel81_latest`** for orbit_pypeline install / Radar BOM init — QA side-by-side AndroidSign #1 on 2026-06-09 (`failure-modes.md:19`).

## Tooling baseline caveats by label class

- **`mlos3_latest` container:** git 1.8.3.1, Python 3.6.8, p7zip 16.02 with only `7za` (no `7z`). Past Python EOL (Dec 2021). Incompatible with modern wheels, `pip` resolver, f-string `=` syntax, `dataclasses.field(kw_only=True)`. (`canary3_console.txt:4830, :4965, :5097-5101`)
- **`rhel81_latest` container:** minimal RHEL — no `hostname`, likely no `which`, `host`, `dig`, `nslookup`, `vim`. Stick to coreutils + bash. (`failure-modes.md:17`)
- **All pipeline-common Jenkinsfiles:** `pipeline-common` shadows the built-in `node` step. `agent any` / bare `node { ... }` throws `No signature of method: node.call() is applicable for argument types: (CpsClosure2)`. Always pass an explicit label. (`failure-modes.md:18`)
- **Scripted Jenkinsfiles:** top-level `final Map FOO = [...]` / `def FOO = ...` is invisible from method bodies. Use bare `FOO = [...]` (script binding) or `@Field`. Affects label-aware NODE_CONFIG maps. (`failure-modes.md:16`)
- **Health is per-pod-template, not per-Jenkins-instance.** A QA fix does NOT imply PROD is fixed. Per [[qa-prod-write-policy]] (memory `feedback_qa_prod_write_policy`), default selection from this catalog is QA — PROD writes require explicit user confirmation each time.

## How to refresh this catalog

The catalog has three independent inputs that should each be re-pulled when stale:

### 1. Refresh the label universe (TriggerJobs.txt, ~43 labels)

```powershell
# Fetch the canonical fleet-smoke trigger list from orbit-validation master via GHE REST.
$headers = @{ Authorization = "Bearer $env:GITHUB_PAT"; Accept = 'application/vnd.github.v3.raw' }
Invoke-WebRequest `
  -Uri 'https://github.trellix.com/api/v3/repos/trellix-utilities/orbit-validation/contents/NPS/TriggerJobs.txt?ref=master' `
  -Headers $headers `
  -OutFile c:\Users\DeepanshuAggarwal\jarvis\.claude\state\npsbuild_analysis\TriggerJobs.txt
```

### 2. Refresh CDA_TEMPLATES (Radar legacy-alias map, 23 entries as of 2026-06-12)

```powershell
$env:PYTHONPATH = 'c:\Users\DeepanshuAggarwal\jarvis\.claude\mcp\radar-mcp\src'
py -V:3.14 c:\Users\DeepanshuAggarwal\jarvis\.claude\state\get_cda_templates.py `
  > c:\Users\DeepanshuAggarwal\jarvis\.claude\state\cda_templates_dump.txt
```

Script mirrors `resolve_one.py`: constructs `RadarConfig` / `AuthManager` / `RadarCache` / `AuditLogger` / `RadarClient` against radar-qa using `$env:RADAR_URL_QA` + `$env:RADAR_USER` / `$env:RADAR_PASSWORD`. Hits `GET /api/BuildConfiguration/GetValues` (127 rows total, 17 group memberships). Row shape: `{Key, Value, Description, Groups[]}` — `Groups` is a LIST. `node.groovy`'s `config.group('CDA_TEMPLATES')` filters rows whose Groups list contains `"CDA_TEMPLATES"`.

Notes:
- `uv` is not on PATH; Python 3.8 in PATH is too old for radar-mcp's `>=3.11` requirement. Use the `py -V:3.14` launcher.
- `AuthManager` first tries `/api/Membership/AuthenticateService` (401 expected, harmless), then succeeds on `/api/Membership/Authenticate`. Token cached ~18h.

### 3. Refresh K8s pod-template bindings (the "is this label Docker?" question)

CDA_TEMPLATES only covers the 23 legacy-rewrite shims — labels in TriggerJobs.txt that already match a template name directly do NOT appear there. To get the full picture:

```powershell
# Enumerate Jenkins K8s cloud pod templates on QA. Each pod template's `label` is whitespace-split
# and may bind multiple labels (e.g. "mlos3 mlos3_latest mlos3_latest-old mlos3_stable").
c:\Users\DeepanshuAggarwal\jarvis\.claude\skills\jenkins-job\scripts\jenkins.ps1 `
  -Instance qa -Action raw -Path '/computer/api/json?tree=computer[displayName,offline,assignedLabels[name]]'

# Then check the Kubernetes cloud config:
c:\Users\DeepanshuAggarwal\jarvis\.claude\skills\jenkins-job\scripts\jenkins.ps1 `
  -Instance qa -Action raw -Path '/manage/configureClouds/'
```

For runtime confirmation on a specific label, trigger a 1-stage probe and grep the console for `Agent <pod-name> is provisioned from template <label-list>` (Docker) vs `pypeline.provisionNode` (VM).

### 4. Diff strategy after a refresh

1. Diff TriggerJobs.txt (43 labels) against CDA_TEMPLATES key set (23) — labels NOT in CDA_TEMPLATES are presumed already-canonical template names.
2. Read `pipeline-common/vars/node.groovy:mapLabel` to confirm pass-through behavior for labels not in CDA_TEMPLATES.
3. Read `pipeline-common/vars/utils.groovy:getCloudTemplateDetails` (line 1319) to confirm dispatch logic.
4. Cross-reference the single `CDA_NODE_CONFIG` row (group count=1) — likely defines a default node, worth grabbing on the next refresh.
5. Update the Health column from `failure-modes.md` deltas since the previous refresh.

## Open follow-ups

- Confirm BFA suffix meaning on `w2k16_latest_bfa` — grep `pipeline-common/vars` for `bfa` or check Radar CDA_TEMPLATES Description field for key `w2k16-latest-bfa`.
- Resolve VM-vs-Docker for the 18 `?` rows by pulling Jenkins K8s pod-template config (step 3 above).
- Verify `mlos3*` pip-config fix has propagated to PROD before recommending `mlos3_latest` as a PROD default.
- Reconcile `oel6` (Oracle) vs `ole7.9_latest` (Oracle) spelling — pick one canonical form.
- ARM coverage: TriggerJobs.txt has zero `osxarm*` / `arm*` / `aarch64*` labels. Confirm whether ARM lives in a separate trigger file or has been retired.