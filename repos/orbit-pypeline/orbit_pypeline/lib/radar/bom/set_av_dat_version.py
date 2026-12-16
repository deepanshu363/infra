from orbit_pypeline.lib.common import command
from orbit_pypeline.lib.radar.common import request


def add_parser(subparsers):
    parser = subparsers.add_parser(
        command.get_command_name(__file__),
        description='Sets the Antivirus DAT version for a BOM'
    )
    parser.set_defaults(func=main)
    parser.add_argument(
        '-b',
        '--BuildRecordId',
        type=int,
        required=True,
        help='The ID of the build for which to set the AV DAT version'
    )
    parser.add_argument(
        '-v',
        '--AntiVirusDatVer',
        required=True,
        help='The AV DAT version to set for the build'
    )


def main(payload):
    print(request.post('bom/antivirusdatver', payload))

