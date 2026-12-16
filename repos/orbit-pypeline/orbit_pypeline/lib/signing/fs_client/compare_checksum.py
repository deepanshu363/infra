from orbit_pypeline.lib.signing.fs_client.utils import url, authenticate
from orbit_pypeline.lib.common import requests, command
import hashlib
import logging
import requests

logger = logging.getLogger('orbit-pypeline')


def add_parser(subparsers):
    parser = subparsers.add_parser(
        command.get_command_name(__file__),
        description='Validate the checksum of a file downloaded from the signing server'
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
        help='The id of the request to check'
    )
    parser.add_argument(
        '-f',
        '--Filename',
        required=True,
        help='The downloaded file to check'
    )


def compare_checksum(server, uuid, file_path):
    # Get the expected checksum from the signing server
    endpoint = url.geturl(server, 'checksum')
    token = authenticate.get_token(server)
    try:
        response = requests.get(endpoint, params= {'request_id': uuid}, headers=token)
        response.raise_for_status()
        data = response.json()
        expected_checksum = data['content']['checksum']
    except requests.HTTPError as e:
        raise RuntimeError(f"The signing server responded with status '{response.status_code}' and text '{response.text}'.") from e
    except requests.JSONDecodeError as e:
        raise RuntimeError(f"Invalid response '{response.text}' from the signing server for request '{uuid}'.") from e
    except KeyError as e:
        raise RuntimeError(f"Failed to retrieve the checksum for request '{uuid}'.") from e
    # Calculate the checksum of the downloaded file
    try:
        md5_hash = hashlib.md5()
        with open(file_path, "rb") as f:
            while chunk := f.read(65536):
                md5_hash.update(chunk)
        actual_checksum = md5_hash.hexdigest()
    except OSError as e:
        raise RuntimeError(
            f"Unable to calculate checksum of file '{file_path}' for request '{uuid}'."
        ) from e
    # Compare the checksums
    if expected_checksum == actual_checksum:
        logger.debug("Successfully validated the checksum of the downloaded file.")
    else:
        raise RuntimeError(
            f"Checksum of the downloaded file '{actual_checksum}' does not match the "
            f"checksum of the signed file '{expected_checksum}'."
        )


def main(payload):
    server = url.get_signing_server(payload['Sign_Type'])
    compare_checksum(server, payload['Uuid'], payload['Filename'])
