ProTeTo NPS_Tests — Master Run #5 (PROD)
Link: <https://jenkins.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/NPS_Tests/job/load_main_job/5/|load_main_job #5>

✅ 46 passed  |  9 failed  |  🕐 12 still running

All 9 failures are the same infra issue — build nodes cannot install `orbit_pypeline==2.15.0.1` from Artifactory (network / proxy problem). Not a product bug.

Why the 9 failed:

• 9 jobs — pip cannot reach Artifactory. Nodes fail to install `orbit_pypeline==2.15.0.1` from `https://artifactory.trellix.com/artifactory/api/pypi/pds-pypi-virtual/simple`. After that, the pipeline's `markBuildComplete` step tries a Radar call which also fails → job dies. → Network / Artifactory / proxy team

Labels that failed with this error:
Linux — linux-centos7x64-orbit-image-builder, linux-centos9x64-orbit-image-builder, linux-mlos3-orbit, linux-mlos3-tie-orbit, linux-RHELS9x64-orbit-image-builder
OSX — osx11p52-x11-orbit, osx12p5-x13-orbit, osx14p1-x15-orbit
Windows ARM64 — w11ARM64-orbit

Common error in all 9 logs:
Looking in indexes: https://artifactory.trellix.com/artifactory/api/pypi/pds-pypi-virtual/simple
WARNING: Retrying ... after connection broken by 'ConnectTimeoutError(...artifactory.trellix.com..., connect timeout=15)'   # Linux
WARNING: Retrying ... after connection broken by 'ProxyError(Cannot connect to proxy., [Errno 8] nodename nor servname)'    # OSX / Windows
ERROR: Could not find a version that satisfies the requirement orbit_pypeline==2.15.0.1 (from versions: none)
ERROR: No matching distribution found for orbit_pypeline==2.15.0.1

Followed by (in all 9 logs):
Caused: java.lang.RuntimeException: Failed to get the artifactory instance record from Radar.
    at request.call(request.groovy:114)
    at radar.getArtifactoryInstanceByName(radar.groovy:789)
    at artifacts.getArtifactoryInfo(artifacts.groovy:522)
    at radar.markBuildComplete(radar.groovy:312)
Finished: FAILURE
