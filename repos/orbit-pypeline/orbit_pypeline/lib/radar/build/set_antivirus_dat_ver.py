from orbit_pypeline.lib.common import command
from orbit_pypeline.lib.radar.common import request


def add_parser(subparsers):
    parser = subparsers.add_parser(
        command.get_command_name(__file__),
        description='Update a node record with Av dat version'
    )
    parser.set_defaults(func=main)
    parser.add_argument(
        '-i',
        '--NodeId',
        required=True,
        type=int,
        help="The Id of the node"
    )
    parser.add_argument(
        '-v',
        '--AntiVirusDatVer',
        required=True,
        help="The dat version"
    )


def run(payload):
    return request.post('build/antivirusdatver', payload)

def main(payload):
    print(run(payload))
