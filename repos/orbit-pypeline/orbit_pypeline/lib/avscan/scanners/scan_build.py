from orbit_pypeline.lib.radar.build import set_avscan_status, set_antivirus_dat_ver, set_build_log, get_artifacts
from orbit_pypeline.lib.avscan.scanners import scan_location
from orbit_pypeline.lib.avscan.scanners.scanner import getAvLogLocation, compute_sha256
from orbit_pypeline.lib.artifactory import artifactory_request, artifactory_credentials
from orbit_pypeline.lib.avscan.scanners.exceptions import AVScanError
from orbit_pypeline.lib.common import env
import logging, os
from requests.exceptions import HTTPError


logger = logging.getLogger('orbit-pypeline')



def add_parser(subparsers):
    parser = subparsers.add_parser('scan_build')
    parser.set_defaults(func=main)

    parser.add_argument(
        '-i',
        '--buildRecordId',
        type=int,
        required=True,
        help="The Radar build record id"
    )
    parser.add_argument(
        '-p',
        '--productId',
        type=int,
        required=True,
        help="The Radar product id"
    )


def main(payload):
    logger.info("Executing avscan on build")
    build_record_id = payload['buildRecordId']
    product_id = payload['productId']
    e = env.getenv()
    if e in ('prd', 'prod'):
        e = 'prod'
    try:
        log_file_location = getAvLogLocation()

        # Download the files from Artifactory
        if not os.path.exists('build_artifacts'):
            os.mkdir('build_artifacts')
        scan_location_path = os.path.abspath('build_artifacts')
        try:
            artifacts_response = get_artifacts.run(payload)
        except HTTPError as e:
            if e.response.status_code == 404:
                logger.warning(f"No Artifacts found. Error : {str(e.response.content)}")
                avscanStatusPayload = {"BuildRecordId": build_record_id, "Status": "Successful"}
                set_avscan_status.run(avscanStatusPayload)
                return
            raise e
        build_artifactory_root = artifacts_response['Url']
        artifacts_data = artifacts_response['Artifacts']
        build_root = artifacts_response['Root']
        credentials =  artifactory_credentials.get(f"{e}/{product_id}/{artifacts_response['ArtifactoryCredentialId']}", artifacts_response['ArtifactoryInstanceName'])

        for artifact in artifacts_data:
            root_artifact_path = build_root + artifact['Path']
            downloaded_file = artifactory_request.download(artifacts_response['ArtifactoryInstanceUrl'], root_artifact_path , scan_location_path, credentials)
            checksum = compute_sha256(downloaded_file)
            if not artifact['Checksum']==checksum:
                logger.error(f"Checksums do not match! Calculated : {checksum}. Received from Radar : {artifact['Checksum']}")
                avscan_error = f"Checksums for {artifact['Path']} do not match! Failing AV Scan Process"
                raise AVScanError(build_record_id, message=avscan_error)
                
        # set avscan status to In Progress
        logger.info("Setting avscan status to In Progress")
        avscanStatusPayload = {"BuildRecordId": build_record_id, "Status": "In Progress"}
        set_avscan_status.run(avscanStatusPayload)

        # Run avscan, set DAT version.
        AVScanResult = scan_location.run([scan_location_path], log_file_location)
        avscanStatusPayload = {"BuildRecordId": build_record_id, "Version": AVScanResult["DATVersion"]}
        logger.info("Setting avscan Dat Version : " + str(avscanStatusPayload))
        set_antivirus_dat_ver.run(avscanStatusPayload)
        
        # Upload log to Artifactory only on Failure
        if AVScanResult["HaveDetection"]:
            avscan_error = "AV scan found a potential threat! Please check the avscan log for more information!"
            if os.path.exists(log_file_location):
                artifactory_request.upload(build_artifactory_root, log_file_location, credentials)
            raise AVScanError(build_record_id, status='Positive', message=avscan_error)
        elif AVScanResult["ExitCode"] != 0:
            avscan_error = "AV scan returned non-zero exit code! Please check the avscan log for more information!"
            if os.path.exists(log_file_location):
                artifactory_request.upload(build_artifactory_root, log_file_location, credentials)
            raise AVScanError(build_record_id, message=avscan_error)
        else:           
            avscanStatusPayload = {"BuildRecordId": build_record_id, "Status": "Successful"}
            set_avscan_status.run(avscanStatusPayload)
            logger.info("AV scan completed successfully!")
    except AVScanError as e:
        logger.exception(e, stack_info=True)
        avscanStatusPayload = {"BuildRecordId": build_record_id, "Status": e.status, "Error" : str(e)}
        set_avscan_status.run(avscanStatusPayload)
        build_log_payload = {"BuildRecordId": build_record_id, "Messages": [{"Level": "Error", "Type": "Avscan", "Message": e.message, "Stage": "downstream", "Service": "Orbit-avscan"}]}
        logger.info("Build Log : " + str(build_log_payload))
        set_build_log.run(build_log_payload)
        raise e
    except Exception as e:
        logger.exception(e, stack_info=True)
        avscanStatusPayload = {"BuildRecordId": build_record_id, "Status": "Failed", "Error" : str(e)}
        set_avscan_status.run(avscanStatusPayload) 
        build_log_payload = {"BuildRecordId": build_record_id, "Messages": [{"Level": "Error", "Type": "Avscan", "Message": str(e), "Stage": "downstream", "Service": "Orbit-avscan"}]}
        logger.info("Build Log : " + str(build_log_payload))
        set_build_log.run(build_log_payload)
        raise e


