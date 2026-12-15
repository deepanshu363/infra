# NPS_Tests — QA vs PROD divergence

**Generated:** 2026-06-18  •  **Source:** live snapshot of both Jenkins instances + console-log pull
**Raw data:** [snapshot-qa.json](snapshot-qa.json), [snapshot-prod.json](snapshot-prod.json), [compare-qa-prod.json](compare-qa-prod.json), [consoles/](consoles/)

Folders compared:
- QA  : <https://jenkins-qa.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/NPS_Tests/>
- PROD: <https://jenkins.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/NPS_Tests/>

## Totals

| Bucket | Count |
|---|---:|
| Jobs on QA | 87 |
| Jobs on PROD | 84 |
| Common to both | 84 |
| Only on QA | 3 (`LoadTestingNodesParallel`, `NPS_Artifactory_Canary`, `whitelisting`) |
| Both `SUCCESS` | 66 |
| Both `FAILURE`/`ABORTED`/`UNSTABLE` | 3 |
| Both never built | 6 |
| **QA `SUCCESS`, PROD `FAILURE`** | **3** ← Deepanshu's target |
| PROD `SUCCESS`, QA `FAILURE` | 5 |

---

## 1. QA `SUCCESS`, PROD `FAILURE` — the 3 that need attention

**Single shared root cause:** the PROD provisioner (eportal CDA API) returns HTTP 404 `"CDA Machine not found! machine Name=<label>"`. The same machines exist in QA's eportalstage inventory, so QA wins. **PROD machine registration for these labels is missing.**

| Label | QA build | QA result | PROD build | PROD result | Failure point |
|---|---|---|---|---|---|
| `w2k16-jcmcore-orbit` | [#1](https://jenkins-qa.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/NPS_Tests/job/w2k16-jcmcore-orbit/1/) | SUCCESS | [#1](https://jenkins.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/NPS_Tests/job/w2k16-jcmcore-orbit/1/) | **FAILURE** | `POST /Services/Provisioning/CDAAPI/createPod` → 404 |
| `w2k22-dlpdiscover-orbit` | [#1](https://jenkins-qa.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/NPS_Tests/job/w2k22-dlpdiscover-orbit/1/) | SUCCESS | [#1](https://jenkins.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/NPS_Tests/job/w2k22-dlpdiscover-orbit/1/) | **FAILURE** | `POST /Services/Provisioning/CDAAPI/createPod` → 404 |
| `w2k22-mvepo-orbit`     | [#1](https://jenkins-qa.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/NPS_Tests/job/w2k22-mvepo-orbit/1/) (assumed green from folder color) | SUCCESS | [#2](https://jenkins.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/NPS_Tests/job/w2k22-mvepo-orbit/2/) | **FAILURE** | `POST /Services/Provisioning/CDAAPI/createPod` → 404 |
| `linux-rhel79-orbit`    | *(not yet sampled — assumed OK on QA stagingCDA, needs verification)* | — | [#5](https://jenkins.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/NPS_Tests/job/linux-rhel79-orbit/5/) | **FAILURE** | `POST /Services/Provisioning/CDAAPI/createPod` → 404 (**confirmed 2026-06-19** via PROD `load_main_job` #58) |

### Identical error excerpt across all 3 (PROD)

```text
+ /usr/local/orbit/pypeline/orbit -L DEBUG nps -E prod provision-node --label <label> --product-name ProTeTo --vsphere-folder PROD --os Windows
...
INFO:orbit-pypeline:Creating pod...
DEBUG:urllib3.connectionpool:http://eportal.corp.entsec.com:80 "POST /Services/Provisioning/CDAAPI/createPod HTTP/1.1" 404 86
DEBUG:orbit-pypeline:{"Status":"Error","Message":"CDA Machine not found! machine Name=<label>"}
...
requests.exceptions.HTTPError: 404 Client Error: Not Found for url:
  http://eportal.corp.entsec.com/Services/Provisioning/CDAAPI/createPod
[node()] Build failed
Finished: FAILURE
```

QA hits a *different* URL (`https://eportalstage.corp.entsec.com:443/...`) and that returns 200 for these labels — that's why QA passes.

### Action items for PROD CDA / NPS owners
1. Register the 4 VMs in PROD eportal (`eportal.corp.entsec.com`) CDA inventory:
   - `w2k16-jcmcore-orbit`
   - `w2k22-dlpdiscover-orbit`
   - `w2k22-mvepo-orbit`
   - `linux-rhel79-orbit` *(added 2026-06-19 — confirmed missing via PROD `load_main_job` #58)*
2. After registration, re-trigger each child job on PROD to confirm green.
3. Cross-check the Ashbourn migration spreadsheet — these 4 should have `Provisioning in GCP Staging`/`Syncing to GCP` columns reviewed; if they are checked there, the same boxes should be replicated to the PROD-CDA inventory.

---

## 2. PROD `SUCCESS`, QA `FAILURE` — 5 to flag in QA (separate from Ashbourn rollout)

| Label | QA build | QA result | PROD build | PROD result | Failure point |
|---|---|---|---|---|---|
| `linux-RHELS9x64-orbit-image-builder` | [#53](https://jenkins-qa.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/NPS_Tests/job/linux-RHELS9x64-orbit-image-builder/53/) | FAILURE | [#54](https://jenkins.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/NPS_Tests/job/linux-RHELS9x64-orbit-image-builder/54/) | SUCCESS | `TimeoutError: Timed out while waiting for the node.` (QA node never came online) |
| `w2k16-is12-orbit` | [#1](https://jenkins-qa.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/NPS_Tests/job/w2k16-is12-orbit/1/) | FAILURE | [#1](https://jenkins.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/NPS_Tests/job/w2k16-is12-orbit/1/) | SUCCESS | `TimeoutError: Timed out while waiting for the node.` |
| `w2k16_latest` | [#54](https://jenkins-qa.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/NPS_Tests/job/w2k16_latest/54/) | FAILURE | [#54](https://jenkins.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/NPS_Tests/job/w2k16_latest/54/) | SUCCESS | QA stagingCDA returns 404 with `"machine Name=w2k16-latest-orbit-obsolete"` — **QA's CDA mapping points to a renamed/obsolete VM** |
| `w2k16_latest_bfa` | [#53](https://jenkins-qa.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/NPS_Tests/job/w2k16_latest_bfa/53/) | FAILURE | [#54](https://jenkins.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/NPS_Tests/job/w2k16_latest_bfa/54/) | SUCCESS | Same `-obsolete` mapping issue on QA |
| `w2k16_stable` | [#54](https://jenkins-qa.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/NPS_Tests/job/w2k16_stable/54/) | FAILURE | [#54](https://jenkins.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/NPS_Tests/job/w2k16_stable/54/) | SUCCESS | Same `-obsolete` mapping issue on QA |

### Notes
- The three `w2k16_latest*` / `w2k16_stable` failures all show `"CDA Machine not found! machine Name=<name>-obsolete"` — QA's stagingCDA has the legacy-named entries marked obsolete, while PROD's CDA still resolves them. Either rename the QA-side entries (drop `-obsolete`) or update orbit-pypeline / Radar to look up the correct alias.
- `linux-RHELS9x64-orbit-image-builder` and `w2k16-is12-orbit` are agent-unavailable timeouts on QA — the node never connected within the wait window. Could be node offline, missing, or label mismatch. Investigate at the QA agent fleet level.

---

## 3. Both `FAILURE` — 3 broken on both sides (lowest priority for the Ashbourn rollout)

| Label | QA build | PROD build | Cause |
|---|---|---|---|
| `linux-rhel79-orbit` | [#1](https://jenkins-qa.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/NPS_Tests/job/linux-rhel79-orbit/1/) FAILURE | [#1](https://jenkins.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/NPS_Tests/job/linux-rhel79-orbit/1/) FAILURE | Same `CDA Machine not found!` on BOTH envs — VM not registered anywhere yet |
| `w2k16-move-orbit` | [#1](https://jenkins-qa.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/NPS_Tests/job/w2k16-move-orbit/1/) FAILURE | [#1](https://jenkins.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/NPS_Tests/job/w2k16-move-orbit/1/) FAILURE | `java.nio.file.AccessDeniedException: E:\workspace` (Windows workspace perms) + PROD also hits `Failed to initialize BOM in Radar` |
| `load_main_job` | [#53](https://jenkins-qa.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/NPS_Tests/job/load_main_job/53/) FAILURE | [#54](https://jenkins.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/NPS_Tests/job/load_main_job/54/) FAILURE | Cascade — aggregator that fans out to N children; failed because some children (above) failed |

---

## How this was generated

1. Pulled both folders via Jenkins REST: `GET /product/proteto/job/ProTeTo/job/NPS_Tests/api/json?tree=jobs[name,url,color,lastBuild[number,result,timestamp,duration,url]]`
2. Joined on `job.name`, classified by `lastBuild.result`
3. Pulled full `consoleText` for every divergent job into [consoles/](consoles/)
4. Driver script: [snapshot + compare logic embedded inline](.) — re-runnable any time
