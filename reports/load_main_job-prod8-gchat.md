*ProTeTo NPS_Tests — Master Run #8 (PROD)*
Link: https://jenkins.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/NPS_Tests/job/load_main_job/8/

✅ 57 passed  |  ❌ 6 failed  |  🕐 4 stuck

*Failed:*

• *w2k16-ens-orbit, w2k16-ensw-orbit, w2k16-latest-orbit* — AWS SHA2 signing service timeout at Signing Test stage.
Endpoint: `69xsb7z4nj-vpce-064b07ecdfd28c11d.execute-api.us-west-2.amazonaws.com:443` (`/prod/create/new/sha2/Musarubra_792C9`)
Error:
`TimeoutError: [WinError 10060] A connection attempt failed because the connected party did not properly respond`
`Max retries exceeded with url: /prod/create/new/sha2/Musarubra_792C9`
`--- [FAILURE IN Signing Test] ---`

• *w11ARM64-orbit* — pip cannot install `orbit_pypeline` (proxy unreachable).
`ProxyError: Cannot connect to proxy. [Errno 11001] getaddrinfo failed`
`ERROR: Could not find a version that satisfies the requirement orbit_pypeline==2.15.0.1`
`No module named orbit_pypeline`

• *w2k16-bfa-orbit* — CDA rejected node request. Machine deprecated. 
`HTTP 400: Machine Orbit - w2k16-bfa-orbit is deprecated as of 7/10/2026`

• *w2k16-unifiedendpoint-orbit* — NPS provisioning failed at PROD.
`canProvision() failed on Pod SBD-PROD-w2k16-unifiedendpoint-orbit-ProTeTo-20260713 → ORBIT_PROV Failed`

*Stuck:*

• *linux-centos6-orbit* — node `sbq-prod-20260713` (10.17.0.42) provisioned but offline in Jenkins
• *linux-mlos3-orbit* — node `sbm-prod-linux-mlos3-orbit-proteto-20260713` (10.35.224.45) provisioned but offline
• *linux-mlos3-tie-orbit* — node `sc0-prod-linux-mlos3-tie-orbit-proteto-20260713` (10.35.224.87) provisioned but offline
• *w2k22-csi-orbit* — node online but hanging on `orbit.cmd http` Radar call


