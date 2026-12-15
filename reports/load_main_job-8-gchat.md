*ProTeTo NPS_Tests — Master Run #8 (QA)*
Link: <https://jenkins-qa.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/NPS_Tests/job/load_main_job/8/|load_main_job #8>

*✅ 28 passed  |  ❌ 29 failed  |  🕐 9 OSX still running*
(Mac OSX failures excluded for now.)

*Why the 29 failed:*

*• 24 jobs — STAGE VM pool broken.* CDA could not give machines. All pods (A3V, A40, A42–A54) failed with `ORBIT_PROV Failed`. → *CDA / infra team, urgent.*
Labels:
Linux — linux-centos6-orbit, linux-centos7x64-orbit-image-builder, linux-RHELS9x64-orbit-image-builder, linux-sles15sp6x64-orbit, linux-ubuntu22-orbit, linux-ubuntu24-orbit
Windows — w2k16-DXL-orbit, w2k16-orbit, w2k16-unifiedendpoint-orbit, w2k16-vscore-fips-orbit, w2k16-vscore-orbit, w2k22-avengine-orbit, w2k22-csi-orbit, w2k22-DLPAgent-orbit, w2k22-docker-orbit, w2k22-DXL-orbit, w2k22-echelon-orbit, w2k22-ensw-orbit, w2k22-epo-orbit, w2k22-JCM-orbit, w2k22-oneDLP-orbit, w2k22-orbit, w2k22-scp-orbit, w2k22-siem-orbit
Common error in all 24 logs:
```
RuntimeError: Job completed with errors '{
  'Job_Status': 'COMPLETED_WITH_ERROR',
  'Pod_Number': 'A??',
  'Comments': 'Failed to Provision provisionMachineAsync() failed on A??-STAGE-20260705',
  'State_Description': 'ORBIT_PROV Failed' }'
```

*• 4 jobs — AWS signing service timeout* from these node subnets: mlos3, mlos3-tie, w2k16-avengine, w2k16-base. → *Network team.*
Common error in all 4 logs:
```
Starting new HTTPS connection: o76io6vdg7-vpce-085c0ce15955a410e.execute-api.us-west-2.amazonaws.com:443
TimeoutError: [Errno 110] Connection timed out       # Linux
TimeoutError: [WinError 10060]                       # Windows
Max retries exceeded with url: /qa//create/new/sha2/Musarubra_792C9
--- [FAILURE IN Signing Test] ---
```

*• 1 job — machine name missing in CDA config:* linux-centos9x64-orbit-image-builder. → *CDA config owner.*

Not a product bug — all infra. Ping me for details.
