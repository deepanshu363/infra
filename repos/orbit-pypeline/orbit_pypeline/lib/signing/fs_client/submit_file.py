from orbit_pypeline.lib.common import env
from orbit_pypeline.lib.common import requests, command
from orbit_pypeline.lib.signing.fs_client.utils import url, authenticate
from requests_toolbelt.multipart.encoder import MultipartEncoder
import json
import logging
import os
import socket

logger = logging.getLogger('orbit-pypeline')


def add_parser(subparsers):
    parser = subparsers.add_parser(
        command.get_command_name(__file__),
        description='Submit files for code signing'
    )
    parser.set_defaults(func=main)
    parser.add_argument(
        '-c',
        '--Sign_Cert',
        required=True,
        help='The certificate name'
    )
    parser.add_argument(
        '-t',
        '--Sign_Type',
        required=True,
        help='The signing type'
    )
    parser.add_argument(
        '-b',
        '--BuildRecordId',
        type=int,
        required=True,
        help='The build record id'
    )
    parser.add_argument(
        '-f',
        '--Files',
        action='append',
        required=True,
        help="The list of files to sign"
    )


def submit(payload):
    uuids = {}
    server = url.get_signing_server(payload['Sign_Type'])
    headers = authenticate.get_token(server)
    for file_path in payload['Files']:
        logger.info(f"Submitting file '{file_path}' for signing.")
        base_name = os.path.basename(file_path)
        params = {
            'sign_cert': payload['Sign_Cert'],
            'sign_type': payload['Sign_Type'],
            'host_name': socket.gethostname(),
            'environment': env.getenv(),
            'build_record_id': payload['BuildRecordId'],
        }
        with open(file_path, 'rb') as f:
            multipart_encoder = MultipartEncoder(
                fields={'file':(base_name, f, 'application/octet-stream')}
            )
            headers['Content-Type']= multipart_encoder.content_type
            try:
                with requests.post(url.geturl(server, 'signFile'), params=params, data=multipart_encoder, headers=headers) as response:
                    response.raise_for_status()
                    data = response.json()
                    uuid = data['content']['request_id']
                    logger.info(f"Submitted file '{base_name}' for signing with id '{uuid}'.")
                    uuids[uuid] = file_path
            except requests.HTTPError as e:
                raise RuntimeError(f"The signing server responded with status '{response.status_code}' and text '{response.text}'.") from e
            except requests.JSONDecodeError as e:
                raise RuntimeError(f"Invalid response '{response.text}' from the signing server for file '{base_name}'.") from e
    return uuids


def main(payload):
    uuids = submit(payload)
    print(json.dumps(uuids))
    return uuids
