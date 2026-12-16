from orbit_pypeline.lib.common import command
from orbit_pypeline.lib.radar.common import request


def add_parser(subparsers):
    parser = subparsers.add_parser(
        command.get_command_name(__file__),
        description='Update the result of an InterOp test record'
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
        '-r',
        '--TestResult',
        required=True,
        choices=['Passed', 'Failed', 'Pending'],
        help='The test result'
    )


def main(payload):
    print(request.post('interop/interoptestrecordresult', payload))
