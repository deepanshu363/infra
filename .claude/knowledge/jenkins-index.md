# Jenkins Topology Index

**How to update**: Re-run `/index-jenkins` to refresh. Manual edits get overwritten — put notes about specific jobs in `failure-modes.md` or `decisions.md` instead.

**Last refreshed**: 2026-06-08

---

## Hosts

- **QA**: `https://jenkins-qa.orbit.corp.entsec.com/`
- **PROD**: `https://jenkins.orbit.corp.entsec.com/` *(not yet crawled — re-run `/index-jenkins` with PROD URL)*

**Topology note**: path-multiplexed — multiple Jenkins instances live under one host, separated by URL path like `/product/<name>/`. Root `/api/json` returns 404 by design.

## Known instances

### QA `/product/proteto/`

Top-level folders (under `ProTeTo/`):

| Folder | Purpose (inferred) | Notable leaves / sub-folders |
|---|---|---|
| `AllSigningJob/` | All code-signing variants (Android, Apple, Windows, FIPS, etc.) | 29 leaf signing jobs: AndroidSign, mac_osx_signing, Sha2_Signing, EpoFipsExtensionSigning, Ev-Signing, HlkSigning, Ovf-signing, PlatformSign, KickOffSignings, bulk-signing, etc. |
| `BUILD-TRIGGER/` | Build trigger pipelines + LinuxKernalSign multi-branch | LinuxKernalSign multibranch (`master` failed); basicanynodetest-multi (`master` failed) |
| `GeneralTesting/` | Catch-all for ad-hoc + branch-coverage tests | MultiBranch_Trellix, BullsEye (75+ branches per multi-branch jobs), Coverity, DockerLinux, DockerWindows, NSM, ProtexScan, addEcmTestLinux/Osx/Windows, avscan, qwietAIMulti, SupressTrigger |
| `Master_Job/` | Master orchestrator | MsteamsMaster |
| `NPS_Test_CDA_U89/` | CDA U8.9 NPS regression on specific OS | w2k8_latest |
| `NPS_Tests/` | Node Provisioning Service tests across all OSes | 50+ OS variants: rhel7-9, ubuntu14-24, sles12-15, w2k16/22, mlos3, debian9-11, osx11p23 through osxarm-13p41, ENS/DLP/OVF/SkyHigh variants |
| `Node-Clean-Up/` | Node cleanup utility | node-clean-up |
| `Notarization/` | Apple notarization for Trellix + SkyHigh | SkyHigh_Notarization_Job, Trellix_Notarization_job, triggerNotarization |
| `Orb_Func_Tests/` | Orbit functional tests by OS | linux, osx, windows + PDSBUIL-2667 |
| `Orbit_Soak_Tests/` | Long-running soak tests | ENSL_AL, ENSM_msc_entr, HostATP, uniedr |
| `PreReleaseSpotChek/` | Pre-release spot-check Hello-World per OS | Hello-World-Linux/Mac/Windows + TriggerSpotChek + kill-job |
| `Products/` | Per-product test wrappers | Stinger |
| `QwietAI/` | QwietAI static analysis per OS | TriggerQwietAI + linux-mlos3, mlos3_latest, osx11p65, osx12p5, w2k16 variants |
| `ReleaseSpecficTest/` | Release-version-specific test pipelines | Orbit-3.x.y-<feature> jobs, trellix-github-multi multibranch (`master` SUCCESS), githubsharedsimple, gitpersonalrepotest |
| `SigningRegression/` | Per-platform signing regression | CustomSigning, JarSigning, Osx_custom_sign, Osx_jar_sign, Osx_windows_auth_signing, WindowsAuthSigning, Windows_custom_sign, Windows_jar_sign, Windows_windows_auth_signing, skyhigh_osx_signing, trellix_osx_signing |
| `Tools_Validation/` | Tooling tests | VisualStudioTest |
| `docker_jobs/` | Docker image jobs | docker_jobs |
| `testing-3123-test/` | (empty/scratch) | — |

**Most-recently-active observation**: only two jobs had non-`no-builds` status — `BUILD-TRIGGER/basicanynodetest-multi/master` (#1 FAILURE) and `ReleaseSpecficTest/trellix-github-multi/master` (#1 SUCCESS). Most jobs are dormant or trigger-only.

**Skipped during crawl**: `ADMIN/` folder (admin tooling, not relevant for validation work).

---

## How to look up a job

- **Building a URL by hand**: `https://jenkins-qa.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/<top-folder>/job/<sub-folder>/job/<leaf>/`
- **For API**: append `/api/json` or `/lastBuild/api/json` or `/<N>/consoleText`
- **Programmatic**: use the `jenkins-job` skill — `-Action jobs` against any folder URL, `-Action status` or `console` against any leaf.

## Outstanding

- Crawl PROD (`https://jenkins.orbit.corp.entsec.com/`) — re-run `/index-jenkins` and add a section here.
- Multibranch jobs (BullsEye, MultiBranch_Trellix, SupressTrigger, trellix-github-multi) generate 20-75+ child branches each — those branch lists are largely noise; the relevant entry is the multibranch job itself.
