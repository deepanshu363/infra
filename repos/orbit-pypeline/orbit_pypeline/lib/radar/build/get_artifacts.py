from orbit_pypeline.lib.common import command
from orbit_pypeline.lib.radar.common import request


def add_parser(subparsers):
    parser = subparsers.add_parser(
        command.get_command_name(__file__),
        description='Get the artifact record from Radar for a given build'
    )
    parser.set_defaults(func=main)
    parser.add_argument(
        '-i',
        '--BuildRecordId',
        required=True,
        type=int,
        help="The Id of the BuildRecord"
    )

def run(payload):
    return request.get('artifacts/artifacts', {"buildRecordId": payload["buildRecordId"]})

def main(payload):
    print(run(payload))
