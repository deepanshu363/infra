from orbit_pypeline.lib.common import command
from orbit_pypeline.lib.signing.common import monitoring
from orbit_pypeline.lib.radar.build import get_build_record
from orbit_pypeline.lib.signing.fs_client import get_sign_status, get_signed_file, submit_file, compare_checksum
from orbit_pypeline.lib.signing.fs_client.utils import url
import logging

logger = logging.getLogger('orbit-pypeline')


def add_parser(subparsers):
    parser = subparsers.add_parser(
        command.get_command_name(__file__),
        description='Perform code signing on files'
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
        '-n',
        '--Build_Node',
        type=int,
        required=True,
        help='The ID of the build node'
    )
    parser.add_argument(
        '-f',
        '--Files',
        action='append',
        required=True,
        help="The list of files to sign"
    )


def main(payload):
    get_build_record.run(payload['BuildRecordId'])
    server = url.get_signing_server(payload['Sign_Type'])
    certificate_identity = payload['Sign_Cert'] + '-' + payload['Sign_Type']
    uuids = submit_file.submit(payload)
    get_sign_status.get_request_statuses(server, uuids)
    for uuid, file_path in uuids.items():
        try:
            signed_file_path = get_signed_file.get_signed_file(server, uuid, file_path, payload['Sign_Type'])
            compare_checksum.compare_checksum(server, uuid, signed_file_path)
            monitoring.add_signing(
                payload['BuildRecordId'],
                certificate_identity,
                'TrellixSigningServer',
                None,
                file_path,
                payload['Build_Node'],
                'Success',
                None
            )
        except Exception as e:
            monitoring.add_signing(
                payload['BuildRecordId'],
                certificate_identity,
                'TrellixSigningServer',
                None,
                file_path,
                payload['Build_Node'],
                'Failure',
                str(e)
            )
            raise
