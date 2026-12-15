ProTeTo NPS_Tests — Master Run #10 (QA)
Link: <https://jenkins-qa.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/NPS_Tests/job/load_main_job/10/|load_main_job #10>

✅ 51 passed  |  6 failed  |  🕐 10 OSX stucked

6 infra failures now.

Why the 6 failed:

• 4 jobs — AWS signing service timeout from these node subnets: linux-mlos3-orbit, linux-mlos3-tie-orbit, w2k16-base-orbit, w2k16-avengine-orbit. → Network team
Labels:
Linux — linux-mlos3-orbit, linux-mlos3-tie-orbit
Windows — w2k16-base-orbit, w2k16-avengine-orbit
Common error in all 4 logs:
Starting new HTTPS connection: o76io6vdg7-vpce-085c0ce15955a410e.execute-api.us-west-2.amazonaws.com:443
TimeoutError: [Errno 110] Connection timed out       # Linux
TimeoutError: [WinError 10060]                       # Windows
Max retries exceeded with url: /qa//create/new/sha2/Musarubra_792C9
--- [FAILURE IN Signing Test] ---

• 1 job — Mac signing server timeout. Cloud signing passed, then Mac OSX Signing step could not reach mac-fastsigningsvr-qa. → Mac signing server owner
Labels:
Windows ARM64 — w11ARM64-orbit
Common error in the log:
Starting new HTTPS connection: mac-fastsigningsvr-qa.corp.entsec.com:4567
TimeoutError: [WinError 10060]
ConnectTimeoutError: Connection to mac-fastsigningsvr-qa.corp.entsec.com timed out
Max retries exceeded with url: /token
--- [FAILURE IN Mac OSX Signing] ---

• 1 job — machine name missing in CDA config: linux-centos9x64-orbit-image-builder. → CDA config owner (same issue from run #8, still not fixed)

orbit-pypeline:{"Status":"Error","Message":"CDA Machine not found! machine Name=linux-centos9x64-img-orbit"}
