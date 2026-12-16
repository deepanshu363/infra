from orbit_pypeline.lib.common import command
from orbit_pypeline.lib.radar.common import request


def add_parser(subparsers):
    parser = subparsers.add_parser(
        command.get_command_name(__file__),
        description='Create a code coverage result'
    )
    parser.set_defaults(func=main)
    parser.add_argument(
        '-b',
        '--BuildRecordId',
        type=int,
        required=True,
        help='The ID of the build'
    )
    parser.add_argument(
        '-f',
        '--FunctionCoverage',
        type=float,
        help='Function Coverage'
    )
    parser.add_argument(
        '-s',
        '--UncoveredFunctions',
        type=int,
        help='Uncovered Functions'
    )
    parser.add_argument(
        '-d',
        '--DecisionCoverage',
        type=float,
        help='Decision Coverage'
    )
    parser.add_argument(
        '-n',
        '--UncoveredDecision',
        type=int,
        help='Uncovered Decisions'
    )
    parser.add_argument(
        '-t',
        '--CoverageType',
        required=True,
        help='Coverage Type'
    )
    parser.add_argument(
        '-l',
        '--CoverageTool',
        required=True,
        help='Coverage Tool'
    )
    parser.add_argument(
        '-v',
        '--CoverageToolVersion',
        required=True,
        help='The ID of the build for which to get the milestone history'
    )
    parser.add_argument(
        '-u',
        '--URL',
        required=True,
        help='URL'
    )


def main(payload):
    print(request.post('codecoverage/codecoverageresults', payload))
