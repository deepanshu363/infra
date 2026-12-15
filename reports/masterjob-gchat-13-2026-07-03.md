# masterjob-gchat #13 — validation report
**Environment:** QA
**Master job:** [ProTeTo/Master_Job/masterjob-gchat #13](https://jenkins-qa.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/Master_Job/job/masterjob-gchat/13/)
**pdsValidation branch:** `exp-test/runner-timeout-and-stallguard`
**Product:** proteto
**Started:** 2026-07-03 04:06:43 UTC
**Ended:** 2026-07-03 05:08:02 UTC (duration 64m 39s)
**Master result:** FAILURE

---

## TL;DR

Under the two fan-out parents (`AllSigningJob/KickOffSignings` and `NPS_Tests/load_main_job`) 89 child builds were fired, and 8 top-level jobs failed on top of that.

**Single biggest cause today:** the QA linux fast-signing server (`linux-fastsigningsvr-qa.corp.entsec.com:4567`) cannot log into its Fortanix HSM. It returns HTTP 500 on every kernel-module signing request. This one server killed the top-level `AllSigningJob/LinuxKernalSign` and every NPS child that reaches its Linux-Kernel-Signing stage (~50 of the 67 NPS jobs).

---

## Failing top-level jobs (8 of 11)

| # | Job | Master status | Duration | Real reason | Reference |
|---|---|---|---|---|---|
| 1 | Orb_Func_Tests/linux | FAILURE | 2m37s | ECM DNS lookup failed | [console](https://jenkins-qa.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/Orb_Func_Tests/job/linux/54/consoleText) |
| 2 | GeneralTesting/DockerImageUpload | FAILURE | 6m19s | Corp proxy DNS unresolvable inside Dockerfile apt | [console](https://jenkins-qa.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/GeneralTesting/job/DockerImageUpload/2/consoleText) |
| 3 | Orb_Func_Tests/windows | FAILURE | 7m01s | CDA 404 — label `w2k16-latest-orbit-obsolete` not registered | [console](https://jenkins-qa.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/Orb_Func_Tests/job/windows/57/consoleText) |
| 4 | GeneralTesting/DockerImageUploadARM | ABORTED | 25m59s | CDA gave a node, node never came online in Jenkins | [console](https://jenkins-qa.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/GeneralTesting/job/DockerImageUploadARM/3/consoleText) |
| 5 | GeneralTesting/SymbolServerTest | FAILURE | 31m13s | SMB share `\\beaenglib1.corp.entsec.com\devsymserv\ORBIT` unreachable | [console](https://jenkins-qa.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/GeneralTesting/job/SymbolServerTest/2/consoleText) |
| 6 | AllSigningJob/KickOffSignings (parent) | FAILURE | 20m22s | 21 of 22 children passed; LinuxKernalSign killed the parent | [console](https://jenkins-qa.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/AllSigningJob/job/KickOffSignings/3/consoleText) |
| 7 | NPS_Tests/load_main_job (parent) | FAILURE | 32m00s | All 67 children failed | [console](https://jenkins-qa.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/NPS_Tests/job/load_main_job/5/consoleText) |
| 8 | Notarization/Trellix_Notarization_job | ABORTED_OVERALL_TIMEOUT | 60m53s | Parent stuck 59 min polling Radar for a child build Radar never created | [console](https://jenkins-qa.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/Notarization/job/Trellix_Notarization_job/2/consoleText) |

---

## Failure clusters, grouped by root cause

### Cluster A — QA linux fast-signing server cannot log into its Fortanix HSM
**Impact: LinuxKernalSign top-level + ~50 of the 67 NPS children. This is by far the largest cause.**

**What is happening:** Every request to `https://linux-fastsigningsvr-qa.corp.entsec.com:4567/getSignStatus` comes back HTTP 500. The signing server's PKCS#11 login to the Fortanix HSM is failing because the config file it needs is not on disk on the signer.

**Evidence — the same line appears in every failing console:**

```
requests.exceptions.HTTPError: 500 Server Error: for url:
  https://linux-fastsigningsvr-qa.corp.entsec.com:4567/getSignStatus?request_id=...

RuntimeError: The signing server responded with status '500' and text
  '{"status":false,"message":"Error while Signing","content":{"status":"fail",
   "error":"STDERR: [\"Login failed Login to token failed, returning NULL...
   PKCS11_get_private_key returned NULL
   SSL error:26096080:engine routines:ENGINE_load_private_key:failed loading private key
   sign-file: pkcs11:object=KernelModuleSignKey?pin-value=file:///etc/fortanix/pkcs11.conf:
   No such file or directory
   Linux Kernel Signing Verification failed"]"}}'.
```

**Where to look:**
- Top-level: [AllSigningJob/LinuxKernalSign #3](https://jenkins-qa.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/AllSigningJob/job/LinuxKernalSign/3/consoleText) — cleanest reference log.
- NPS children (every one that runs the "Linux Kernel Signing" stage): all 67 NPS `*-orbit` builds under `load_main_job #5`. Same stack trace verbatim in all of them.

**What needs to happen:** Put `/etc/fortanix/pkcs11.conf` back on `linux-fastsigningsvr-qa.corp.entsec.com`. The file has either been deleted, renamed, or has the wrong ownership so the signing service user can't read it. Once that file is available the PKCS#11 token login should succeed and the retry loops will start passing.

**Who to escalate to:** Signing infra / Fortanix HSM admin.

---

### Cluster B — OSX build nodes cannot install `orbit_pypeline` (pip → corp proxy times out)
**Impact: 5 NPS macOS labels — osx11p52-x11-orbit, osx11p65-x12-orbit, osx11p65-x12-skyhigh-orbit, osx12p5-x13-orbit, osx14p1-x15-orbit, osx15-x26-skyhigh-orbit.**

**What is happening:** On every provisioned Mac node, `pip install orbit_pypeline==2.15.0.1` hangs and eventually times out on `proxy.ess.gslb.entsec.com`. Because the install never completes, every subsequent call to the `orbit` CLI crashes with `ModuleNotFoundError: No module named 'orbit_pypeline'`.

**Evidence (representative, from [osx11p52-x11-orbit #5](https://jenkins-qa.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/NPS_Tests/job/osx11p52-x11-orbit/5/consoleText)):**

```
WARNING: Retrying (Retry(total=4, ...)) after connection broken by
  'NewConnectionError('...proxy.ess.gslb.entsec.com...timeout')' :
  /simple/orbit-pypeline/

ERROR: Could not install packages due to an OSError:
  HTTPSConnectionPool(host='proxy.ess.gslb.entsec.com', port=443): Max retries exceeded

...
ModuleNotFoundError: No module named 'orbit_pypeline'
```

**Who to escalate to:** Mac fleet / network — the Mac build nodes cannot reach the corp proxy that fronts Artifactory. Either the proxy is down for the Mac subnet, or the Mac nodes' proxy config is stale.

---

### Cluster C — CDA / eportalstage keeps handing out nodes that never come online
**Impact: 5-6 NPS macOS labels + 1 Windows label (w2k16-bfa-orbit) + top-level DockerImageUploadARM.**

**What is happening:** `nps provision-node` succeeds — CDA returns a JobGuid and an IP address. But the node never registers with Jenkins as an agent. The pipeline sits in `Still waiting to schedule task` / `<node> is offline` for 20-26 minutes until the runner's stall guard aborts it.

**Evidence (from [DockerImageUploadARM #3](https://jenkins-qa.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/GeneralTesting/job/DockerImageUploadARM/3/consoleText)):**

```
[04:21:20.388] Provision node output: {"JobGuid": "b67b5df9-...",
                                       "IpAddress": "10.244.11.220",
                                       "NodeName": "b3h-stage-linuxarm-al2023x64-orbit-image-builder-proteto-20260702"}
...
Still waiting to schedule task
'b3h-stage-linuxarm-al2023x64-orbit-image-builder-proteto-20260702' is offline
...
[04:32:58.611] Aborted by svc-pdsval-test
```

**Who to escalate to:** CDA / NPS provisioning team — the VMs are being created but never JNLP-back to Jenkins. Something in the post-provision boot / Jenkins-agent-join step is broken.

---

### Cluster D — CDA does not have a machine registered for the label the job asked for
**Impact: 2 jobs — `Orb_Func_Tests/windows` (label `w2k16-latest-orbit-obsolete`) and NPS `linux-centos9x64-orbit-image-builder`.**

**What is happening:** `POST /Services/Provisioning/CDAAPI/createPod` returns HTTP 404 with body `"CDA Machine not found! machine Name=<label>"`. The build-node label the Jenkinsfile is asking for does not exist in CDA at all.

**Evidence (from [Orb_Func_Tests/windows #57](https://jenkins-qa.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/Orb_Func_Tests/job/windows/57/consoleText)):**

```
+ /usr/local/orbit/pypeline/orbit -L DEBUG nps -E qa provision-node
    --label w2k16-latest-orbit-obsolete --product-name ProTeTo --vsphere-folder STAGE --os Windows

POST /Services/Provisioning/CDAAPI/createPod HTTP/1.1  404
{"Status":"Error","Message":"CDA Machine not found! machine Name=w2k16-latest-orbit-obsolete"}
```

**What needs to happen:** The label `w2k16-latest-orbit-obsolete` literally has "obsolete" in its name and is not registered — the Jenkinsfile is pointing at a machine that was removed. Either register it back in CDA (unlikely, given the name) or update `ProTeTo/Orb_Func_Tests/windows` Jenkinsfile to use a current label. Same for `linux-centos9x64-orbit-image-builder` in NPS.

**Who to escalate to:** Job owner for those two labels — this is a stale Jenkinsfile / stale trigger list, not an infra outage.

---

### Cluster E — Corp DNS / internal hostname reachability from build nodes
**Impact: 3 top-level jobs.**

Three separate hostnames, three separate jobs — but the shape of the failure is identical (DNS lookup fails from inside the build container/node):

| Job | Hostname | Where |
|---|---|---|
| [Orb_Func_Tests/linux #54](https://jenkins-qa.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/Orb_Func_Tests/job/linux/54/consoleText) | `ecmapi.corpzone.internalzone.com` | `ecm.getBuildOrPackageJobDetails(ecm.groovy:143)` — `java.net.UnknownHostException` |
| [DockerImageUpload #2](https://jenkins-qa.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/GeneralTesting/job/DockerImageUpload/2/consoleText) | `proxy.ess-gslb.internalzone.com` | inside Dockerfile `RUN apt-get install …` → `Could not resolve 'proxy.ess-gslb.internalzone.com'` → exit 100 |
| [SymbolServerTest #2](https://jenkins-qa.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/GeneralTesting/job/SymbolServerTest/2/consoleText) | `beaenglib1.corp.entsec.com` | `net use N: \\beaenglib1.corp.entsec.com\devsymserv\ORBIT` → `System error 53 — The network path was not found` |

**Who to escalate to:** Network / DNS team, per hostname. It's possible these are three separate outages, but they're all `.internalzone.com` / `.corp.entsec.com` hosts and all failing from the same QA build fleet, so worth checking together.

---

### Cluster F — Signing endpoints in AWS unreachable from Windows/mlos3 nodes
**Impact: 2 NPS jobs — `w2k16-base-orbit`, one mlos3 outlier.**

**What is happening:** The Windows node makes outbound HTTPS to the AWS API-Gateway VPC endpoint used by orbit-pypeline signing — every connection times out (`WinError 10060`, no TCP handshake).

**Evidence (from [w2k16-base-orbit #5](https://jenkins-qa.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/NPS_Tests/job/w2k16-base-orbit/5/consoleText)):**

```
TimeoutError: [WinError 10060] A connection attempt failed because the connected party
  did not properly respond after a period of time, or established connection failed
  because connected host has failed to respond

urllib3.exceptions.MaxRetryError: HTTPSConnectionPool(
  host='o76io6vdg7-vpce-085c0ce15955a410e.execute-api.us-west-2.amazonaws.com', port=443)
```

**Who to escalate to:** Network team — VPC endpoint reachability from the Windows build subnet.

---

### Cluster G — Windows 11 ARM64 cannot reach the Mac fast-signing server
**Impact: 1 NPS job — `w11ARM64-orbit`.**

`Mac OSX Signing` stage failed after 3 retries — Windows 11 ARM64 build node could not TCP-connect to `mac-fastsigningsvr-qa.corp.entsec.com:4567`. Same shape as cluster F, different destination.

Reference: [w11ARM64-orbit #5](https://jenkins-qa.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/NPS_Tests/job/w11ARM64-orbit/5/consoleText).

---

### Cluster H — Notarization parent stuck 59 minutes on a Radar build that was never created
**Impact: 1 top-level — `Notarization/Trellix_Notarization_job #2`.**

**What is happening:** At 04:09:11 the parent triggered its child job (`MAC_Notarization/Notarization_Job`) via `radar.triggerOrbitBuild`. Radar accepted the trigger and returned GUID `c69b66eb-404a-4a5a-908b-4f33394c0057`. The parent then entered the standard 3600-second wait loop, polling `GET /v1/api/Build/GetBuildByGuid` every ~60 s. **Every single one of the 59 polls over the next hour returned HTTP 404** — Radar had accepted the trigger but never actually registered the build.

**Evidence (from [Trellix_Notarization_job #2](https://jenkins-qa.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/Notarization/job/Trellix_Notarization_job/2/consoleText)):**

```
[04:09:11.816] Triggered job https://jenkins-qa.orbit.corp.entsec.com/product/notarization/job/Notarization/job/MAC_Notarization/job/Notarization_Job/
[04:09:11.828] Waiting for job to complete. orbitGUID c69b66eb-404a-4a5a-908b-4f33394c0057
[04:09:11.840] Setting timeout to 3600 seconds.
...
{"Error":"The build with guid 'c69b66eb-404a-4a5a-908b-4f33394c0057' was not found."}
...
[05:07:50.285] Still waiting on the build with GUID c69b66eb... Current job status is "Not started"
[05:08:01.902] Aborted by svc-pdsval-test
```

The pipeline's own 3600 s timeout would have fired at ~05:09:11, about 73 s after the runner's 60-min ceiling killed it, so the outcome would have been FAILURE either way.

**What needs to happen:** Check the actual child job [Notarization/MAC_Notarization/Notarization_Job](https://jenkins-qa.orbit.corp.entsec.com/product/notarization/job/Notarization/job/MAC_Notarization/job/Notarization_Job/) — did Jenkins ever receive the trigger from Radar around 04:09 UTC? If it did not, the Radar → Jenkins dispatch path is broken. If it did but never made it back into Radar, there's a bug in whichever service is supposed to register the build against that GUID.

**Who to escalate to:** Radar team + notarization job owner.

---

## Signing subtree breakdown (`AllSigningJob/KickOffSignings #3` — 22 children)

One child failed and dragged the parent down; the rest were fine. Failing child:

- [LinuxKernalSign #3](https://jenkins-qa.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/AllSigningJob/job/LinuxKernalSign/3/consoleText) — cluster A (pkcs11.conf missing).

The parent's own last line: `ERROR: One or more signing jobs failed / Job 'LinuxKernalSign' failed with error: Job failed with result: FAILURE`.

## NPS subtree breakdown (`NPS_Tests/load_main_job #5` — 67 children, 0 passed)

All 67 NPS children failed. Root-cause distribution:

- **Cluster A (pkcs11.conf on QA linux fast-signing server)**: ~50 jobs, everything that runs the `Linux Kernel Signing` stage.
- **Cluster B (OSX pip → corp proxy)**: 5 jobs — osx11p52-x11-orbit, osx11p65-x12-orbit, osx11p65-x12-skyhigh-orbit, osx12p5-x13-orbit, osx14p1-x15-orbit, osx15-x26-skyhigh-orbit.
- **Cluster C (CDA hand-out but no Jenkins registration)**: 4-5 jobs — several osx labels + w2k16-bfa-orbit.
- **Cluster D (CDA 404 — label not registered)**: 1 job — linux-centos9x64-orbit-image-builder.
- **Cluster F (AWS signing VPC endpoint unreachable)**: 1 job — w2k16-base-orbit.
- **Cluster G (W11 ARM64 → Mac signing server unreachable)**: 1 job — w11ARM64-orbit.

Every one of the 67 NPS child consoles is under `https://jenkins-qa.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/NPS_Tests/job/<label>/5/consoleText` — replace `<label>` with the NPS job name.

---

## What to do next

Ranked by blast radius:

1. **Fix `/etc/fortanix/pkcs11.conf` on `linux-fastsigningsvr-qa.corp.entsec.com`.** This one file gates ~50 of today's failures. Signing infra team.
2. **Investigate Mac fleet → corp proxy reachability** (`proxy.ess.gslb.entsec.com`). 5 OSX labels are blocked.
3. **Investigate why nodes provisioned via CDA never register with Jenkins** (5-6 labels + DockerImageUploadARM). Post-provision boot / JNLP handshake broken.
4. **Fix the Notarization → Radar → child-build dispatch** (Cluster H). One trigger returned success but Radar never created the build.
5. **Retire the two dead labels**: `w2k16-latest-orbit-obsolete` (Orb_Func_Tests/windows) and `linux-centos9x64-orbit-image-builder` (NPS). Either register the machines or update the Jenkinsfiles.
6. **Look at the three DNS/reachability failures** in cluster E (`ecmapi.corpzone.internalzone.com`, `proxy.ess-gslb.internalzone.com`, `beaenglib1.corp.entsec.com`). Possibly related, possibly three separate outages.

If cluster A gets fixed in isolation and we re-run, we should expect the NPS pass-rate to jump from 0/67 to something like 55-60/67, and the signing subtree to go 22/22.
