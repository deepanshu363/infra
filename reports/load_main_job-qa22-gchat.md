*ProTeTo NPS_Tests — Master Run #22 (QA)*
Link: https://jenkins-qa.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/NPS_Tests/job/load_main_job/22/

✅ 52 passed  |  ❌ 15 failed  |  🕐  stuck

*Failed:*

• *osx11p52-x11-orbit, osx11p65-x12-orbit, osx11p65-x12-skyhigh-orbit, osx12p5-x13-orbit, osx12p66-x14-trellix-orbit, osx12p66-x14-trellix-skyhigh-orbit, osx12p66-x14-unifiedendpoint-orbit, osx14p1-x15-orbit, osx15-x26-skyhigh-orbit, w11ARM64-orbit* — Artifactory / pip proxy. pip cannot install orbit_pypeline==2.15.0.1 → ProxyError (Cannot connect to proxy). Every downstream orbit.cmd then fails.
  `ERROR: No matching distribution found for orbit_pypeline==2.15.0.1`

• *w2k16-avengine-orbit, w2k16-bfa-orbit* — CDA machine deprecated. CDA rejected the createPod (HTTP 400). Machine deprecated as of 12/18/2025.
  `"userErrors":["ERROR: Machine Orbit - w2k16-avengine-orbit is deprecated as of 12/18/2025."]`

• *linux-mlos3-orbit, linux-mlos3-tie-orbit* — NPS provisioning failed. provisionMachineAsync() failed on pod B7E. State: ORBIT_PROV Failed.
  `Pod: B7E  Sub-step: provisionMachineAsync()`

• *osxarm-13p41-orbit* — Unknown failure. No known error pattern matched.
  `Caused: java.lang.RuntimeException: Failed to update the milestone in Radar.`


<details><summary>*Passed (52)*</summary>
Linux — amazon_linux2, amazon_linux2023, centos7_latest, debian10, debian11, debian9_latest, linux-centos6-orbit, linux-centos7x64-orbit-image-builder, linux-centos9x64-orbit-image-builder, linux-RHELS9x64-orbit-image-builder, linux-sles15sp6x64-orbit, linux-ubuntu22-orbit, linux-ubuntu24-orbit, mlos3_latest, oel6, ole7.9_latest, rhel7.9, rhel72, rhel76, rhel80, rhel81_latest, rhel9, sles12, sles15, ubuntu1404, ubuntu1604, ubuntu1804_latest, ubuntu2004, ubuntu2204
Windows — w2k16-base-orbit, w2k16-dlp-orbit, w2k16-DXL-orbit, w2k16-ens-orbit, w2k16-ensw-orbit, w2k16-latest-orbit, w2k16-orbit, w2k16-ovf-orbit, w2k16-unifiedendpoint-orbit, w2k16-vscore-fips-orbit, w2k16-vscore-orbit, w2k22-avengine-orbit, w2k22-DLPAgent-orbit, w2k22-docker-orbit, w2k22-DXL-orbit, w2k22-echelon-orbit, w2k22-ensw-orbit, w2k22-epo-orbit, w2k22-JCM-orbit, w2k22-oneDLP-orbit, w2k22-orbit, w2k22-scp-orbit, w2k22-siem-orbit
</details>

