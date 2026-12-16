# Environment-specific configurations
env = {
    "qa": "https://jenkins-qa.orbit.corp.entsec.com",
    "prod": "https://jenkins.orbit.corp.entsec.com"
}

# ---------------------------------------------------------------------------
# Runner timeout policy (PR1i)
#
# Per Deepanshu's 2026-06-26 spec, the runner enforces TWO uniform hard
# caps on every parent, child, and normal job:
#
#   * 25 min PROVISIONING cap : if no past-provisioning marker
#                                (Orbit Build Record ID OR non-pypeline
#                                 'Running on' line) appears, the runner
#                                calls build.stop() and reports
#                                STUCK_PROVISIONING with last 10 console
#                                lines so the operator sees where it was
#                                stuck without opening Jenkins.
#
#   * 60 min OVERALL cap      : if the build is still running for ANY
#                                reason past 60min, runner calls
#                                build.stop() and reports
#                                ABORTED_OVERALL_TIMEOUT with last 10
#                                console lines.
#
# Both caps are uniform -- no per-class differences. Per-entry override
# knobs (`timeout_minutes`, `stall_threshold_minutes`) are still accepted
# as an escape hatch by trigger_master_builds.py._resolve_job_timeouts,
# but none of the entries below set them: we run on defaults uniformly.
#
# Why uniform?
#   * Predictable: any job over 60min gets killed -- prevents the 2-5h
#     master_job hangs we saw before PR1.
#   * Strong signal: BuildRecord-ID never created in 25min is overwhelming
#     evidence of provisioning failure (typical envelope: 2-10min).
#   * Cross-validates: if the strong signal misses (declarative pipeline
#     etc.), the 60min cap catches it anyway.
# ---------------------------------------------------------------------------
PDSVAL_GCHAT_WEB_HOOK = {
    "qa": "https://chat.googleapis.com/v1/spaces/AAAA9mCMR3c/messages?key=AIzaSyDdI0hCZtE6vySjMm-WEfRq3CPzqKqqsHI&token=NI-FJbNboTbHdER_8Jh05qENC_HojX5eAYhOPse45qg",
    "prod": "https://chat.googleapis.com/v1/spaces/AAAAzW16iao/messages?key=AIzaSyDdI0hCZtE6vySjMm-WEfRq3CPzqKqqsHI&token=7oOwPKm39YmYiQEWhTE2Z5sV3YAdmCqmvSv9C65HoT0"
}
# Job configurations
job_configs = {
    "qa": {
        "proteto": {
            "AllSigningJob/KickOffSignings": {
                "url": "ProTeTo/AllSigningJob/KickOffSignings",
                "description": "Initiates all signing processes"
            },
            "GeneralTesting/ArtifactoryUploadDownload": {
                "url": "ProTeTo/GeneralTesting/ArtifactoryUploadDownload",
                "description": "Test Artifactory upload and download functionality"
            },
            "Notarization/Trellix_Notarization_job": {
                "url": "ProTeTo/Notarization/Trellix_Notarization_job",
                "description": "Test to check trellix notarization functionality"
            },
            "GeneralTesting/DockerImageUpload": {
                "url": "ProTeTo/GeneralTesting/DockerImageUpload",
                "description": "Test to check docker image upload functionality"
            },
            "GeneralTesting/DockerImageUploadARM": {
                "url": "ProTeTo/GeneralTesting/DockerImageUploadARM",
                "description": "Test to check docker image arm upload functionality"
            },
            "GeneralTesting/SymbolServerTest": {
                "url": "ProTeTo/GeneralTesting/SymbolServerTest",
                "description": "Test to check symbol server functionality"
            },
            "GeneralTesting/Artifactory_Test": {
                "url": "ProTeTo/GeneralTesting/Artifactory_Test",
                "description": "Test to check artifactory speed"
            },
            "GeneralTesting/AVScanStatusAPI": {
                "url": "ProTeTo/GeneralTesting/AVScanStatusAPI",
                "description": "Test to check AVScan Status"
            },
            "NPS_Tests/load_main_job": {
                "url": "ProTeTo/NPS_Tests/load_main_job",
                "description": "Test to check NPS functionality"
            },
            "Orb_Func_Tests/linux": {
                "url": "ProTeTo/Orb_Func_Tests/linux",
                "description": "Test the functionality on linux"
            },
            "Orb_Func_Tests/windows": {
                "url": "ProTeTo/Orb_Func_Tests/windows",
                "description": "Test the functionality on windows"
            },
            #  "Orb_Func_Tests/osx": {
            #     "url": "ProTeTo/Orb_Func_Tests/osx",
            #     "description": "Test the functionality on osx"
            # },
            # "GeneralTesting/AddGit": {
            #     "url": "ProTeTo/GeneralTesting/AddGit",
            #     "description": "Test the add git funcionality on all platforms"
            # },
        },
        "signing-tests-dev": {
            "signing-tests-dev/AllSigning/KickOffSignings": {
                "url": "signing-tests-dev/AllSigningQA/KickOffSignings",
                "description": "Test all new signing calls"
            }
        }
        # Add more products for QA if needed
    },
    "prod": {
        "proteto": {
            "GeneralTesting/BasicAnyNodeTest": {
                "url": "ProTeTo/GeneralTesting/BasicAnyNodeTest",
                "description": "Basic test to verify functionality across any node"
            },
            # "AllSigningJob/KickOffSignings": {
            #     "url": "ProTeTo/AllSigningJob/KickOffSignings",
            #     "description": "Initiates all signing processes"
            # },
            "GeneralTesting/ArtifactoryUploadDownload": {
                "url": "ProTeTo/GeneralTesting/ArtifactoryUploadDownload",
                "description": "Test Artifactory upload and download functionality"
            },
            "Notarization/Trellix_Notarization_job": {
                "url": "ProTeTo/Notarization/Trellix_Notarization_job",
                "description": "Test to check trellix notarization functionality"
            },
            "GeneralTesting/addOrbitProd": {
                "url": "ProTeTo/GeneralTesting/addOrbitProd",
                "description": "Test to check add orbit functionality"
            },
            "GeneralTesting/Artifactory_Test": {
                "url": "ProTeTo/GeneralTesting/Artifactory_Test",
                "description": "Test to check artifactory speed"
            },
            "GeneralTesting/DockerImageUpload": {
                "url": "ProTeTo/GeneralTesting/DockerImageUpload",
                "description": "Test to check docker image upload functionality"
            },
            "GeneralTesting/DockerImageUploadARM": {
                "url": "ProTeTo/GeneralTesting/DockerImageUploadARM",
                "description": "Test to check docker image arm upload functionality"
            },
            "GeneralTesting/AVScanStatusAPI": {
                "url": "ProTeTo/GeneralTesting/AVScanStatusAPI",
                "description": "Test to check AVScan Status"
            },
            "GeneralTesting/SymbolServerTest": {
                "url": "ProTeTo/GeneralTesting/SymbolServerTest",
                "description": "Test to check symbol server functionality"
            },
            "NPS_Tests/load_main_job": {
                "url": "ProTeTo/NPS_Tests/load_main_job",
                "description": "Test to check NPS functionality"
            }
        },
        "signing-tests-dev": {
            "signing-tests-dev/AllSigning/KickOffSignings": {
                "url": "signing-tests-dev/AllSigning/KickOffSignings",
                "description": "Test all new signing calls"
            }
        }
        # Add more products for prod if needed
    }
}
