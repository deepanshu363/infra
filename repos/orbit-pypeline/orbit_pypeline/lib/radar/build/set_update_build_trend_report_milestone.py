from orbit_pypeline.lib.common import command
from orbit_pypeline.lib.radar.common import request


def add_parser(subparsers):
    parser = subparsers.add_parser(
        command.get_command_name(__file__),
        description='Updates the Build Trends Report Milestone field for a record'
    )
    parser.set_defaults(func=main)
    parser.add_argument(
        '-i',
        '--Id',
        type=int,
        required=True,
        help="The Id of the build trend report"
    )
    parser.add_argument(
        '-m',
        '--Milestone',
        required=True,
        help="The Milestone to update to"
    )


def main(payload):
    print(request.post('build/updatebuildtrendreportmilestone',payload))
