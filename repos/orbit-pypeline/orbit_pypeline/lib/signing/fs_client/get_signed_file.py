from orbit_pypeline.lib.signing.fs_client.utils import url, authenticate
from orbit_pypeline.lib.common import requests, command
from pathlib import Path
import json
import logging
import os
import re

logger = logging.getLogger('orbit-pypeline')


def add_parser(subparsers):
    parser = subparsers.add_parser(
        command.get_command_name(__file__),
        description='Download a signed file'
    )
    parser.set_defaults(func=main)
    parser.add_argument(
        '-t',
        '--Sign_Type',
        required=True,
        help='The signing type'
    )
    parser.add_argument(
        '-f',
        '--Filename',
        required=False,
        help='The path to download the file to'
    )
    parser.add_argument(
        '-u',
        '--Uuid',
        required=True,
        help='The id of the file to download'
    )


def get_signed_file(server, uuid, file_path, sign_type):
    token = authenticate.get_token(server)
    endpoint = url.geturl(server, 'getFile')
    logger.info(f"Retrieving file with id '{uuid}' from signing server.")
    timeout = int(os.getenv('signing_timeout', 90)) * 10
    with requests.get(endpoint, params={ 'request_id': uuid }, headers=token, timeout=timeout, stream=True) as response:
        try:
            response.raise_for_status()
            if 'masign' in sign_type and file_path.endswith('.xml'):
                file_path = file_path.removesuffix('.xml') + '.sig'
            elif 'sia_csr_sign' in sign_type and file_path.endswith('.csr'):
                file_path = file_path.removesuffix('.csr') + '.pem.cer'
            elif 'elf_sign' in sign_type:
                file_path += '.sig'
            with open(file_path, 'wb') as f:
                for chunk in response.iter_content(chunk_size=8192):
                    if chunk:
                        f.write(chunk)
            return file_path
        except requests.HTTPError as e:
            raise RuntimeError(f"The signing server responded with status '{response.status_code}' and text '{response.text}'.") from e


def main(payload):
    server = url.get_signing_server(payload['Sign_Type'])
    get_signed_file(server, payload['Uuid'], payload['Filename'], payload['Sign_Type'])
