ProTeTo NPS_Tests — Master Run #7 (PROD) — Final Report
Link: https://jenkins.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/NPS_Tests/job/load_main_job/7/

✅ 35 passed  |  ❌ 2 real failures  |  ⚠️ 20 aborted (killed by parent)
(AWS SHA2 signing failures ignored — known infra issue.)

Only 2 real problems in this run:

• 1 job — pip cannot reach Artifactory via proxy (same issue from PROD #5 and #6, still not fixed). → Network / Artifactory / proxy team
Label:
Windows ARM64 — w11ARM64-orbit
Error from log:
WARNING: Retrying ... after connection broken by 'ProxyError(Cannot connect to proxy., [Errno 11001] getaddrinfo failed)'
ERROR: Could not find a version that satisfies the requirement orbit_pypeline==2.15.0.1 (from versions: none)
ERROR: No matching distribution found for orbit_pypeline==2.15.0.1
python: No module named orbit_pypeline
Caused: java.lang.RuntimeException: Failed to get the artifactory instance record from Radar.

• 1 job — CDA rejected the createPod request. Machine has been deprecated. → CDA config owner
Label:
Windows — w2k16-bfa-orbit
Error from log:
POST https://eportal.corp.entsec.com/Services/Provisioning/CDAAPI/createPod → HTTP 400
{"Status":"Error","Message":{"userErrors":["ERROR: Machine Orbit - w2k16-bfa-orbit is deprecated as of 7/10/2026."]}}
requests.exceptions.HTTPError: 400 Client Error: Bad Request

Aborted jobs (20) — not real failures:

Parent job hit `ERROR: Load Testing Failed: One or more child jobs failed.` at the end and killed all children that were still provisioning. These 20 did not fail on their own — they were killed mid-run. They just need a rerun.

Labels aborted:
Linux — linux-centos6-orbit, linux-centos9x64-orbit-image-builder, linux-sles15sp6x64-orbit, rhel72, ubuntu2204
OSX — osx11p65-x12-orbit, osx11p65-x12-skyhigh-orbit, osx15-x26-skyhigh-orbit
Windows — w2k16-base-orbit, w2k16-DXL-orbit, w2k16-ens-orbit, w2k16-ensw-orbit, w2k16-latest-orbit, w2k16-unifiedendpoint-orbit, w2k16-vscore-fips-orbit, w2k22-avengine-orbit, w2k22-csi-orbit, w2k22-echelon-orbit, w2k22-epo-orbit, w2k22-oneDLP-orbit

Common ending in all 20 aborted logs:
[Pipeline] End of Pipeline
org.jenkinsci.plugins.workflow.actions.ErrorAction$ErrorId: <uuid>
Finished: ABORTED

Actions:
• w11ARM64-orbit → Network / Artifactory / proxy team. Same issue from PROD #5 and #6.
• w2k16-bfa-orbit → CDA config owner. Machine marked deprecated on 7/10/2026 — either re-activate or remove from the Jenkinsfile list.
• 20 aborted → rerun those.
