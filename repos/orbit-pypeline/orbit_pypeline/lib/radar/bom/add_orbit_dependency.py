from orbit_pypeline.lib.common import command
from orbit_pypeline.lib.radar.common import request


def add_parser(subparsers):
    parser = subparsers.add_parser(
        command.get_command_name(__file__),
        description='Add an Orbit dependency to the BOM'
    )
    parser.set_defaults(func=main)
    parser.add_argument(
        '-b',
        '--BuildRecordId',
        type=int,
        required=True,
        help='The ID of the build for which to add the Orbit dependency'
    )
    parser.add_argument(
        '-t',
        '--BomType',
        required=True,
        help='The Bom Type'
    )
    parser.add_argument(
        '-d',
        '--DependencyBuildRecordId',
        required=True,
        help='The build record ID of the dependent build'
    )
    parser.add_argument(
        '-o',
        '--ScmOrder',
        type=int,
        required=True,
        help='The order in which this was checked out of Scm'
    )


def main(payload):
    print(request.post('bom/orbitdependency', payload))
