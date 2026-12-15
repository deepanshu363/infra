*ProTeTo NPS_Tests — Master Run #20 (QA)*
Link: https://jenkins-qa.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/NPS_Tests/job/load_main_job/20/

✅ 21 passed  |  ❌ 31 failed  |  🕐 16 stuck

*Failed:*

• *w2k16-base-orbit, w2k16-dlp-orbit, w2k16-ens-orbit, w2k16-ensw-orbit, w2k16-latest-orbit, w2k16-orbit, w2k16-ovf-orbit, w2k16-vscore-fips-orbit, w2k16-vscore-orbit, w2k22-avengine-orbit, w2k22-DLPAgent-orbit, w2k22-docker-orbit, w2k22-DXL-orbit, w2k22-echelon-orbit, w2k22-ensw-orbit, w2k22-epo-orbit, w2k22-JCM-orbit, w2k22-oneDLP-orbit, w2k22-orbit, w2k22-scp-orbit, w2k22-siem-orbit* — AWS SHA2 signing timeout. Signing Test step could not reach the AWS signing VPC endpoint (Errno 11001).
  `Endpoint: execute-api...amazonaws.com:443 (/create/new/sha2/Musarubra_792C9)`

• *osx11p52-x11-orbit, osx11p65-x12-orbit, osx12p66-x14-trellix-orbit, osx12p66-x14-trellix-skyhigh-orbit, osx12p66-x14-unifiedendpoint-orbit, osx14p1-x15-orbit* — Artifactory / pip proxy. pip cannot install orbit_pypeline==2.15.0.1 → ProxyError (Cannot connect to proxy). Every downstream orbit.cmd then fails.
  `ERROR: No matching distribution found for orbit_pypeline==2.15.0.1`

• *linux-mlos3-orbit, linux-mlos3-tie-orbit* — NPS provisioning failed. provisionMachineAsync() failed on pod B4P. State: ORBIT_PROV Failed.
  `Pod: B4P  Sub-step: provisionMachineAsync()`

• *w2k16-avengine-orbit, w2k16-bfa-orbit* — CDA machine deprecated. CDA rejected the createPod (HTTP 400). Machine deprecated as of 12/18/2025.
  `"userErrors":["ERROR: Machine Orbit - w2k16-avengine-orbit is deprecated as of 12/18/2025."]`

*Stuck:*

• *debian11* — Node 'debian11-debian11-latest-ns0gt' provisioned by CDA but never connected to Jenkins as agent.
  `Node: debian11-debian11-latest-ns0gt ()  JobGuid: `
• *osx11p65-x12-skyhigh-orbit* — Job is still running but making no progress. Check node health and the last Radar/orbit.cmd call in the console.
• *osx12p5-x13-orbit* — Job is still running but making no progress. Check node health and the last Radar/orbit.cmd call in the console.
• *osx15-x26-skyhigh-orbit* — Job is still running but making no progress. Check node health and the last Radar/orbit.cmd call in the console.
• *osxarm-13p41-orbit* — Node 'b4t-stage-osxarm-13p41-orbit-proteto-20260715' provisioned by CDA but never connected to Jenkins as agent.
  `Node: b4t-stage-osxarm-13p41-orbit-proteto-20260715 (10.35.224.188)  JobGuid: 54c5222d-c4b8-40ef-b80f-4d6ffa4a212c`
• *rhel72* — Node 'rhel72-245rk' provisioned by CDA but never connected to Jenkins as agent.
  `Node: rhel72-245rk ()  JobGuid: `
• *rhel76* — Job is still running but making no progress. Check node health and the last Radar/orbit.cmd call in the console.
• *rhel80* — Node 'rhel80-4thzt' provisioned by CDA but never connected to Jenkins as agent.
  `Node: rhel80-4thzt ()  JobGuid: `
• *rhel9* — Job is still running but making no progress. Check node health and the last Radar/orbit.cmd call in the console.
• *ubuntu1404* — Job is still running but making no progress. Check node health and the last Radar/orbit.cmd call in the console.
• *ubuntu1604* — Job is still running but making no progress. Check node health and the last Radar/orbit.cmd call in the console.
• *ubuntu2004* — Node 'ubuntu20-ubuntu20-latest-ubuntu2004-kz4w6' provisioned by CDA but never connected to Jenkins as agent.
  `Node: ubuntu20-ubuntu20-latest-ubuntu2004-kz4w6 ()  JobGuid: `
• *w11ARM64-orbit* — Job is still running but making no progress. Check node health and the last Radar/orbit.cmd call in the console.
• *w2k16-DXL-orbit* — Job is still running but making no progress. Check node health and the last Radar/orbit.cmd call in the console.
• *w2k16-unifiedendpoint-orbit* — Job is still running but making no progress. Check node health and the last Radar/orbit.cmd call in the console.
• *w2k22-csi-orbit* — Node 'b5a-stage-20260715' provisioned by CDA but never connected to Jenkins as agent.
  `Node: b5a-stage-20260715 (10.17.160.146)  JobGuid: 845a799e-bc81-4a49-8ecf-bed2f956a6a6`

The stuck jobs need someone to kill them (they hold CDA leases) and infra to investigate.

<details><summary>*Passed (21)*</summary>
Linux — amazon_linux2, amazon_linux2023, centos7_latest, debian10, debian9_latest, linux-centos6-orbit, linux-centos7x64-orbit-image-builder, linux-centos9x64-orbit-image-builder, linux-RHELS9x64-orbit-image-builder, linux-sles15sp6x64-orbit, linux-ubuntu22-orbit, linux-ubuntu24-orbit, mlos3_latest, oel6, ole7.9_latest, rhel7.9, rhel81_latest, sles12, sles15, ubuntu1804_latest, ubuntu2204
</details>

