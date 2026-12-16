from orbit_pypeline.lib.common import command
from orbit_pypeline.lib.radar.common import request


def add_parser(subparsers):
    parser = subparsers.add_parser(
        command.get_command_name(__file__),
        description='Gets a build by build record id'
    )
    parser.set_defaults(func=main)
    parser.add_argument(
        '-b',
        '--BuildRecordId',
        type=int,
        required=True,
        help='The build record id'
    )


def run(id):
    return request.get('build/buildrecord', { "buildRecordId": id })


def main(payload):
    print(run(payload['BuildRecordId']))
