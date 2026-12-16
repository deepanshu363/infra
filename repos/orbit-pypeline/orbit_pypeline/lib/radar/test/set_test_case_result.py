from orbit_pypeline.lib.common import command
from orbit_pypeline.lib.radar.common import request


def add_parser(subparsers):
    parser = subparsers.add_parser(
        command.get_command_name(__file__),
        description='Set the results of individual test case'
    )
    parser.set_defaults(func=main)
    parser.add_argument(
        '-t',
        '--TestRecordId',
        type=int,
        required=True,
        help='The ID of the overall test record to associate this result with'
    )
    parser.add_argument(
        '-s',
        '--TestSuiteName',
        required=True,
        help='The name of the test suite that this test is from'
    )
    parser.add_argument(
        '-n',
        '--TestCaseName',
        required=True,
        help='The name of the test case'
    )
    parser.add_argument(
        '-c',
        '--TestCaseResult',
        required=True,
        help='The result of this test case'
    )


def main(payload):
    print(request.post('test/testcaseresult', payload))
