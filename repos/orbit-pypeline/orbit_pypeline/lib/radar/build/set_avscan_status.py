from orbit_pypeline.lib.common import command
from orbit_pypeline.lib.radar.common import request


def add_parser(subparsers):
    parser = subparsers.add_parser(
        command.get_command_name(__file__),
        description=' Update AV Scan status for a node'
    )
    parser.set_defaults(func=main)
    parser.add_argument(
        '-i',
        '--NodeId',
        type=int,
        required=True,
        help="The Id of the node"
    )
    parser.add_argument(
        '-s',
        '--Status',
        required=True,
        help="The AVScan status"
    )

def run(payload):
    return request.post('build/avscanstatus', payload)

def main(payload):
    print(run(payload))
