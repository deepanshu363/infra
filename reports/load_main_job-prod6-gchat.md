ProTeTo NPS_Tests — Master Run #6 (PROD) — Final Update
Link: https://jenkins.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/NPS_Tests/job/load_main_job/6/

✅ 51 passed  |  15 failed  |  🕐 1 stuck (never got a node)  |  Total 67

15 of the 16 problem jobs are the exact same infra issue as PROD run #5 — nodes cannot install `orbit_pypeline==2.15.0.1` from Artifactory (network / proxy). 1 job is stuck because Jenkins never saw the provisioned VM come online. Not a product bug in any of them.

Why the 15 failed:

• 15 jobs — pip cannot reach Artifactory (`https://artifactory.trellix.com/artifactory/api/pypi/pds-pypi-virtual/simple`). Initial cached install works, but the follow-up `orbit version` command triggers a fresh install that fails. After that `No module named orbit_pypeline` cascades — every downstream `orbit.cmd` call dies, and `markBuildComplete` fails on Radar call. → Network / Artifactory / proxy team

Labels that failed with this error:
Linux — linux-centos7x64-orbit-image-builder, linux-centos9x64-orbit-image-builder, linux-mlos3-orbit, linux-mlos3-tie-orbit, linux-RHELS9x64-orbit-image-builder
OSX — osx11p52-x11-orbit, osx11p65-x12-orbit, osx11p65-x12-skyhigh-orbit, osx12p5-x13-orbit, osx12p66-x14-trellix-orbit, osx12p66-x14-trellix-skyhigh-orbit, osx12p66-x14-unifiedendpoint-orbit, osx14p1-x15-orbit, osx15-x26-skyhigh-orbit
Windows ARM64 — w11ARM64-orbit

Common error in all 15 logs:
Looking in indexes: https://artifactory.trellix.com/artifactory/api/pypi/pds-pypi-virtual/simple
WARNING: Retrying ... after connection broken by 'ConnectTimeoutError(...artifactory.trellix.com..., connect timeout=15)'                        # Linux
WARNING: Retrying ... after connection broken by 'ProxyError(Cannot connect to proxy., [Errno 8] nodename nor servname provided, or not known)'  # OSX
WARNING: Retrying ... after connection broken by 'ProxyError(Cannot connect to proxy., [Errno 11001] getaddrinfo failed)'                        # Windows ARM64
ERROR: Could not find a version that satisfies the requirement orbit_pypeline==2.15.0.1 (from versions: none)
ERROR: No matching distribution found for orbit_pypeline==2.15.0.1
python: No module named orbit_pypeline

Followed by (in all 15 logs):
Caused: java.lang.RuntimeException: Failed to get the artifactory instance record from Radar.
    at request.call(request.groovy:114)
    at radar.getArtifactoryInstanceByName(radar.groovy:789)
    at artifacts.getArtifactoryInfo(artifacts.groovy:522)
    at radar.markBuildComplete(radar.groovy:312)
Finished: FAILURE

Why the 1 is stuck:

• 1 job — CDA provisioned a node successfully, but the node never connected back to Jenkins as an online agent. Job is sitting there indefinitely waiting for the offline agent. → Infra team (CDA / node connectivity)

Label stuck:
Linux — linux-centos6-orbit

Evidence from log:
[Pipeline] readJSON
Provision node output : {"JobGuid": "78f14615-9d5c-462f-b565-88c3038f4734", "IpAddress": "10.17.0.71", "NodeName": "qnh-prod-20260710"}
[Pipeline] node
Still waiting to schedule task
`qnh-prod-20260710' is offline

The CDA JobGuid is `78f14615-9d5c-462f-b565-88c3038f4734`. Node `qnh-prod-20260710` (IP 10.17.0.71) was provisioned OK but is not reachable / not registered with Jenkins master. Someone needs to either kill this job manually or fix the agent-connect step for this node.

Summary of who to ping:
• All 15 pip/Artifactory failures → Network / Artifactory / proxy team (same issue from PROD #5, still not fixed)
• 1 stuck linux-centos6-orbit → Infra team to check why node `qnh-prod-20260710` did not come online
