from orbit_pypeline.lib.signing.fs_client.utils import url, authenticate
from orbit_pypeline.lib.common import requests, command
from time import sleep
import json
import logging
import os


logger = logging.getLogger('orbit-pypeline')


def add_parser(subparsers):
    parser = subparsers.add_parser(
        command.get_command_name(__file__),
        description='Check the status of a signing operation'
    )
    parser.set_defaults(func=main)
    parser.add_argument(
        '-t',
        '--Sign_Type',
        required=True,
        help='The signing type'
    )
    parser.add_argument(
        '-u',
        '--Uuid',
        required=True,
        action='append',
        help='The id of the request to check'
    )
    parser.add_argument(
        '-w',
        '--Wait',
        required=False,
        action='store_true',
        help='Whether to wait until the signing operation is complete'
    )


def get_request_status(server, uuid):
    token = authenticate.get_token(server)
    endpoint = url.geturl(server, 'getSignStatus')
    try:
        logger.debug(f"Checking status of file with id '{uuid}' from signing server.")
        with requests.get(endpoint, params={ 'request_id': uuid }, headers=token) as response:
            response.raise_for_status()
            json = response.json()
            if json['message'] == "Signing Complete":
                return 'SIGNING_COMPLETE'
            elif json['message'] == "Signing is under Process":
                return 'UNDER_PROCESS'
            elif json['message'] == "File submitted for signing":
                return 'SUBMITTED'
            else:
                return 'UNKNOWN'
    except requests.HTTPError as e:
        raise RuntimeError(f"The signing server responded with status '{response.status_code}' and text '{response.text}'.") from e
    except requests.JSONDecodeError as e:
        raise RuntimeError(f"Invalid response '{response.text}' from the signing server for request '{uuid}'.") from e


def get_request_statuses(server, uuids):
    responses = {}
    max_loop_range = int(os.getenv('signing_timeout', 90))
    logger.debug(f"Signing client timeout is {max_loop_range * 10} seconds.")
    for uuid in uuids:
        for _ in range(max_loop_range):
            response = get_request_status(server, uuid)
            if response == "SIGNING_COMPLETE":
                responses[uuid] = response
                break
            logger.debug(f"Request with id {uuid} is at status '{response}'...")
            sleep(10)
        else:
            raise TimeoutError(f"Timed out while waiting for signing request with id {uuid}.")
    return responses


def main(payload):
    server = url.get_signing_server(payload['Sign_Type'])
    responses = {}
    if payload['Wait']:
        responses = get_request_statuses(server, payload['Uuid'])
    else:
        for uuid in payload['Uuid']:
            responses[uuid] = get_request_status(server, uuid)
    print(json.dumps(responses))
    return responses
