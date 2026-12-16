from orbit_pypeline.lib.common import command
from orbit_pypeline.lib.radar.common import request


def add_parser(subparsers):
    parser = subparsers.add_parser(
        command.get_command_name(__file__),
        description='Updates build to specified milestone'
    )
    parser.set_defaults(func=main)
    parser.add_argument(
        '-b',
        '--BuildRecordId',
        required=True,
        type=int,
        help="The build record to update"
    )
    parser.add_argument(
        '-m',
        '--BuildMilestone',
        required=True,
        help="The build milestone to update to"
    )
    parser.add_argument(
        '-c',
        '--Comment',
        required=False,
        help="Comment"
    )
    parser.add_argument(
        '-t',
        '--TagGithub',
        action='store_true',
        help="Boolean whether to tag github, do not use if false, requires no input"
    )


def main(payload):
    print(request.post('build/buildmilestone', payload))

