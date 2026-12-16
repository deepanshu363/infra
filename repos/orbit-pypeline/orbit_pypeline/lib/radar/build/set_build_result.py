from orbit_pypeline.lib.common import command
from orbit_pypeline.lib.radar.common import request


def add_parser(subparsers):
    parser = subparsers.add_parser(
        command.get_command_name(__file__),
        description='Update the final build result for the given build'
    )
    parser.set_defaults(func=main)
    parser.add_argument(
        '-b',
        '--BuildRecordId',
        type=int,
        required=True,
        help="Build record to update"
    )
    parser.add_argument(
        '-r',
        '--BuildResult',
        required=True,
        help="Build Result, Passed/Failed etc."
    )
    parser.add_argument(
        '-c',
        '--BuildComment',
        required=False,
        help="Build Comment"
    )


def main(payload):
    print(request.post('build/buildresult', payload))

