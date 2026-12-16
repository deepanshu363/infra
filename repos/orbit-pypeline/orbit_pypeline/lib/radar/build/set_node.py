from orbit_pypeline.lib.common import command
from orbit_pypeline.lib.radar.common import request


def add_parser(subparsers):
    parser = subparsers.add_parser(
        command.get_command_name(__file__),
        description='Create a node record'
    )
    parser.set_defaults(func=main)
    parser.add_argument(
        '-b',
        '--BuildRecordId',
        required=True,
        type=int,
        help="The Id of the node"
    )
    parser.add_argument(
        '-n',
        '--NodeName',
        required=True,
        help="The name of the node"
    )


def main(payload):
    print(request.post('build/node',payload))
