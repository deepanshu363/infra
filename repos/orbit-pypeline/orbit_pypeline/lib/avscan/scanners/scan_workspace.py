from orbit_pypeline.lib.radar.build import set_avscan_status, set_antivirus_dat_ver, set_build_log
from orbit_pypeline.lib.common.env import add_argument as add_environment
from orbit_pypeline.lib.common import machine
from orbit_pypeline.lib.avscan.scanners import scan_location
from orbit_pypeline.lib.artifactory import artifactory_request
from orbit_pypeline.lib.nps import release_node
import logging, os

def add_parser(subparsers):
    parser = subparsers.add_parser('scan_workspace')
    parser.set_defaults(func=main)

    parser.add_argument(
        '-i',
        '--nodeId',
        type=int,
        required=True,
        help="The Id of the node on Radar"
    )

    parser.add_argument(
        '-w',
        '--workspace',
        required=True,
        help="The location of the workspace"
    )

    parser.add_argument(
        '-o',
        '--logLocation',
        required=True,
        help="The location of the log file"
    )

    parser.add_argument(
        '-j',
        '--jobGuid',
        help='The Id of the job created in CDA by running createPod'
    )

    parser.add_argument(
        '-a',
        '--artifactoryRepository',
        help='The artifactory repository where the av scan log will be stored'
    )

    parser.add_argument(
        '-k',
        '--keepFailedNode',
        type=bool,
        default=False,
        help='If set to true the node will be kept on failed avscan'
    )

def main(payload):
    logger = logging.getLogger('orbit-pypeline')
    logger.info("Executing avscan on workspace")
    build_record_id = os.getenv("BUILD_RECORD_ID")
    # set avscan status to In Progress
    logger.debug("Setting avscan status to In Progress")
    avscanStatusPayload = {"NodeId": payload["nodeId"], "Status": "In Progress"}
    set_avscan_status.main(avscanStatusPayload)

    # Run avscan
    AVScanResult = scan_location.run([payload["workspace"]], payload["logLocation"])
    avscanStatusPayload = {"NodeId": payload["nodeId"], "AntiVirusDatVer": AVScanResult["DATVersion"]}
    set_antivirus_dat_ver.main(avscanStatusPayload)
    # Upload log to Artifactory only if there is no detection

    if "artifactoryRepository" in payload and payload["artifactoryRepository"] is not None and os.path.exists(payload["logLocation"]):
        artifactory_request.upload(payload["artifactoryRepository"], payload["logLocation"])

    if AVScanResult["HaveDetection"]:
        avscanStatusPayload = {"NodeId": payload["nodeId"], "Status": "Positive"}
        set_avscan_status.main(avscanStatusPayload)
        avscan_error = "AV scan found a potential threat! Please check the avscan log for more information!"
        build_log_payload = {"BuildRecordId": build_record_id, "Messages": [{"Level": "Error", "Type": "Avscan", "Message": avscan_error, "Stage": "downstream", "Service": "Orbit-avscan"}]}
        set_build_log.main(build_log_payload)
        #Isolate node in vSphere - future development
        #This is just a temporary fix until the NPS API is available
        machine.power_off()
        raise RuntimeError(avscan_error)
    elif AVScanResult["ExitCode"] != 0:
        avscanStatusPayload = {"NodeId": payload["nodeId"], "Status": "Failed"}
        set_avscan_status.main(avscanStatusPayload)
        avscan_error = "AV scan returned non-zero exit code! Please check the avscan log for more information!"
        build_log_payload = {"BuildRecordId": build_record_id, "Messages": [{"Level": "Error", "Type": "Avscan", "Message": avscan_error, "Stage": "downstream", "Service": "Orbit-avscan"}]}
        set_build_log.main(build_log_payload)

        # Isolate node in vSphere - future development
        # This is just a temporary fix until the NPS API is available
        if(payload["keepFailedNode"]):
            machine.power_off()
        elif "jobGuid" in payload:
            release_node.main({ "job_guid": payload["jobGuid"] })
        raise RuntimeError(avscan_error)
    else:
        avscanStatusPayload = {"NodeId": payload["nodeId"], "Status": "Successful"}
        set_avscan_status.main(avscanStatusPayload)
        logger.info("AV scan completed successfully!")

    #free lease if jobGuid is available
    if "jobGuid" in payload:
        release_node.main({ "job_guid": payload["jobGuid"] })
