from orbit_pypeline.lib.common import command
from orbit_pypeline.lib.radar.common import request


def add_parser(subparsers):
    parser = subparsers.add_parser(
        command.get_command_name(__file__),
        description='Create a BOM for a build record'
    )
    parser.set_defaults(func=main)
    parser.add_argument(
        '-b',
        '--BuildRecordId',
        type=int,
        required=True,
        help='The ID of the build for which to create the BOM'
    )
    parser.add_argument(
        '-t',
        '--BomType',
        required=True,
        help='The Bom Type'
    )
    parser.add_argument(
        '-s',
        '--BuildSystem',
        required=True,
        help='The build system that built this record'
    )
    parser.add_argument(
        '-v',
        '--BuildSystemVersion',
        required=True,
        help='The version of the build system'
    )


def main(payload):
    print(request.post('bom/bom', payload))
