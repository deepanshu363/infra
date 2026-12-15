*ProTeTo NPS_Tests — Master Run #14 (PROD)*
Link: https://jenkins.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/NPS_Tests/job/load_main_job/14/

✅ 57 passed  |  ❌ 7 failed  |  🕐 4 stuck

*Failed:*


• *w2k16-base-orbit, w2k16-DXL-orbit* — AWS SHA2 signing timeout. Signing Test step could not reach the AWS signing VPC endpoint (Errno 11001).
  `Endpoint: execute-api...amazonaws.com:443 (/create/new/sha2/Musarubra_792C9)`

• *osxarm-13p41-orbit, w2k22-csi-orbit* — Unknown failure. No known error pattern matched.

• *w11ARM64-orbit* — Artifactory / pip proxy. pip cannot install orbit_pypeline==2.15.0.1 → ProxyError (Cannot connect to proxy). Every downstream orbit.cmd then fails.
  `ERROR: No matching distribution found for orbit_pypeline==2.15.0.1`

*Stuck:*

• *linux-centos6-orbit* — Node 'nx1-prod-20260716' provisioned by CDA but never connected to Jenkins as agent.
  `Node: nx1-prod-20260716 (10.17.0.22)  JobGuid: 1f64f6a0-6e8d-415b-809e-6344128171e4`
• *linux-centos7x64-orbit-image-builder* — Node 'nw6-prod-20260716' provisioned by CDA but never connected to Jenkins as agent.
  `Node: nw6-prod-20260716 (10.17.1.44)  JobGuid: 45ab0d1c-c57e-41ea-89e1-0943f35e2268`
• *linux-mlos3-orbit* — Node 'nwp-prod-linux-mlos3-orbit-proteto-20260716' provisioned by CDA but never connected to Jenkins as agent.
  `Node: nwp-prod-linux-mlos3-orbit-proteto-20260716 (10.35.224.54)  JobGuid: f980d932-5150-4bcc-8a21-7253ce0ef387`
• *linux-mlos3-tie-orbit* — Node 'nw4-prod-linux-mlos3-tie-orbit-proteto-20260716' provisioned by CDA but never connected to Jenkins as agent.
  `Node: nw4-prod-linux-mlos3-tie-orbit-proteto-20260716 (10.35.224.104)  JobGuid: b9d8e810-b2bf-423a-8943-1488e888b73a`

The stuck jobs need someone to kill them (they hold CDA leases) and infra to investigate.

<details><summary>*Passed (57)*</summary>
Linux — amazon_linux2, amazon_linux2023, centos7_latest, debian10, debian11, debian9_latest, linux-centos9x64-orbit-image-builder, linux-RHELS9x64-orbit-image-builder, linux-sles15sp6x64-orbit, linux-ubuntu22-orbit, linux-ubuntu24-orbit, mlos3_latest, oel6, ole7.9_latest, rhel7.9, rhel72, rhel76, rhel80, rhel81_latest, rhel9, sles12, sles15, ubuntu1404, ubuntu1604, ubuntu1804_latest, ubuntu2004, ubuntu2204
OSX — osx11p52-x11-orbit, osx11p65-x12-orbit, osx11p65-x12-skyhigh-orbit, osx12p5-x13-orbit, osx12p66-x14-trellix-orbit, osx12p66-x14-trellix-skyhigh-orbit, osx12p66-x14-unifiedendpoint-orbit, osx14p1-x15-orbit, osx15-x26-skyhigh-orbit
Windows — w2k16-dlp-orbit, w2k16-ens-orbit, w2k16-ensw-orbit, w2k16-latest-orbit, w2k16-orbit, w2k16-ovf-orbit, w2k16-unifiedendpoint-orbit, w2k16-vscore-fips-orbit, w2k16-vscore-orbit, w2k22-avengine-orbit, w2k22-DLPAgent-orbit, w2k22-docker-orbit, w2k22-DXL-orbit, w2k22-echelon-orbit, w2k22-ensw-orbit, w2k22-epo-orbit, w2k22-JCM-orbit, w2k22-oneDLP-orbit, w2k22-orbit, w2k22-scp-orbit, w2k22-siem-orbit
</details>

