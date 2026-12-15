import json
from orbit_pypeline.lib.common import env, config, command
from orbit_pypeline.lib.common.auth import get_credentials_from_environment
from orbit_pypeline.lib.radar.signing import configuration as signing_configuration
from orbit_pypeline.lib.signing.common import monitoring, signer, exceptions
from orbit_pypeline.lib.signing.fs_client import sign_file
from time import sleep
import logging
import os
import socket



logger = logging.getLogger('orbit-pypeline')


def add_parser(subparsers):
    parser = subparsers.add_parser(
        command.get_command_name(__file__),
        description='Signs files using on-prem or cloud signing service'
    )
    parser.set_defaults(func=main)
    parser.add_argument(
        '-b',
        '--BuildRecordId',
        type=int,
        required=True,
        help='The ID of the build'
    )
    parser.add_argument(
        '-c',
        '--Sign_Cert',
        required=True,
        help='The certificate'
    )
    parser.add_argument(
        '-t',
        '--Sign_Type',
        required=True,
        help='The certificate type'
    )
    parser.add_argument(
        '-f',
        '--Files',
        action='append',
        required=True,
        help="List of files to sign"
    )
    parser.add_argument(
        '-n',
        '--Build_Node',
        type=int,
        required=True,
        help='The ID of the build node'
    )
    parser.add_argument(
        '-r',
        '--Remove_Existing_Signatures',
        action="store_true",
        help='A switch to remove existing signatures on the files for sha2 and sha2_ph signing on AWS'
    )
    parser.add_argument(
        '--props-file',
        dest='PropertiesFile',
        type=str,
        default='',
        help='Path to a JSON file of sign-type specific properties (e.g. eposign46 operation/xmlName/licenseType)'
    )


def cloud_sign(args):
    """Performs signing for a given set of Files passed via the args parameter

    :param args: The arguments dict for the signing process
    """
    status = ""
    previous_status = ""
    request_objs = []
    created_request = signer.create_signing_request(args["Sign_Type"], args["Sign_Cert"], args['Files'], args['BuildRecordId'], args['Build_Node'], args["Remove_Existing_Signatures"], args["Properties"])
    group = created_request['group']
    file_diff = created_request['file_difference']
    while status.lower() != 'complete':
        status, request_objs = signer.get_signing_status(group)
        if status != previous_status:
            logger.info(f"Group signing status is '{status}'.")
            previous_status = status
        else:
            # the status hasn't changed,
            # let's wait a few seconds before checking again.
            sleep(5)
        if status in signer.FAILED_SIGNING_STATUS_LIST:
            logger.error(f"Signing request failed for group '{group}'.")
            errored_requests = list(filter(lambda x: x['status'].lower() in signer.FAILED_SIGNING_STATUS_LIST, request_objs))
            logger.error(str(errored_requests))
            raise exceptions.SigningError(f"Error with ids : {', '.join(x['id'] for x in errored_requests)}")

    # Signing Status - Complete
    for request in request_objs:
        file_object = list(filter(lambda x : x['id']==request['id'] , created_request['files']))[0]
        filepath = file_object['filepath']
        filepath = signer.download_signed_file(url=request['download_url'], filepath=filepath, file_difference=file_diff)
        logger.debug(filepath)


def onprem_sign(payload):
    sign_file.main(payload)


def main(args):
    try:
        # check if files in args exist
        signer.filesExist(args["Files"])
        props_file = args.get("PropertiesFile")
        if props_file:
            try:
                with open(props_file) as fh:
                    args["Properties"] = json.load(fh)
            except (OSError, json.JSONDecodeError) as e:
                raise exceptions.SigningError(f"Invalid --props-file: {e}") from e
        else:
            args["Properties"] = {}
        if not isinstance(args["Properties"], dict):
            raise exceptions.SigningError("--props-file must contain a JSON object")
        service_details = signing_configuration.get_service_from_type(sign_type=args['Sign_Type'])
        if service_details["IsCloud"]:
            os.environ['SIGNING_SERVICE_API_BASE'] = service_details['Url']
            cloud_sign(args)
        else:
            onprem_sign(args)
    except FileNotFoundError as e:
        logger.error(f'The file(s) was not found : {str(e)} , {e.args}')
        raise e
    except exceptions.SigningError as e:
        logger.error(f'An issue occurred with Signing Service from orbit-pypeline : {e.args}')
        raise e
    except Exception as e:
        logger.error('An issue occurred while signing from orbit-pypeline')
        raise e
