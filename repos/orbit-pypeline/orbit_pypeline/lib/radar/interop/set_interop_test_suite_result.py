from orbit_pypeline.lib.common import command
from orbit_pypeline.lib.radar.common import request


def add_parser(subparsers):
    parser = subparsers.add_parser(
        command.get_command_name(__file__),
        description='Update the result of an InterOp test suite'
    )
    parser.set_defaults(func=main)
    parser.add_argument(
        '-t',
        '--TestRecordID',
        type=int,
        required=True,
        help='The ID of the overall InterOp test record to associate this result with'
    )
    parser.add_argument(
        '-s',
        '--TestSuiteName',
        required=True,
        help='The name of the test suite that this test is from'
    )
    parser.add_argument(
        '-p',
        '--Passed',
        type=int,
        required=True,
        help='The number of passed test cases'
    )
    parser.add_argument(
        '-f',
        '--Failed',
        type=int,
        required=True,
        help='The number of failed test cases'
    )
    parser.add_argument(
        '-r',
        '--Result',
        required=True,
        choices=['Passed', 'Failed', 'Pending'],
        help='The test suite result'
    )


def main(payload):
    print(request.post('interop/interoptestsuiteresult', payload))
