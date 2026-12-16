from orbit_pypeline.lib.common import command
from orbit_pypeline.lib.radar.common import request
from ast import literal_eval


def add_parser(subparsers):
    parser = subparsers.add_parser(
        command.get_command_name(__file__),
        description='Create a new test record in the database'
    )
    parser.set_defaults(func=main)
    parser.add_argument(
        '-b',
        '--BuildRecordID',
        type=int,
        required=True,
        help='The build record ID related to this test'
    )
    parser.add_argument(
        '-t',
        '--TestType',
        required=True,
        help='The type of test (BVT, etc.)'
    )
    parser.add_argument(
        '-p',
        '--Platform',
        required=True,
        help='The platform the test is being run on'
    )
    parser.add_argument(
        '-a',
        '--Architecture',
        required=True,
        help='The architecture of the platform'
    )
    parser.add_argument(
        '-u',
        '--URL',
        required=False,
        help='The URL to the full testing results'
    )
    parser.add_argument(
        '-r',
        '--Result',
        required=False,
        choices=['Passed', 'Failed', 'Pending'],
        help='The result of this test record'
    )
    parser.add_argument(
        '-s',
        '--Suites',
        required=True,
        type=test_suite_data,
        action='append',
        help="The test suites being executed, formatted as follows: {'TestSuiteName': 'mysuite', 'TotalNumberOfTests': 123}",
    )


def test_suite_data(suite):
    suite = literal_eval(suite)
    if not 'TestSuiteName' in suite:
        print('Suite definition does not have the "TestSuiteName" property')
        raise ValueError()
    if not 'TotalNumberOfTests' in suite:
        print('Suite definition does not have the "TotalNumberOfTests" property')
        raise ValueError()
    try:
        suite['TotalNumberOfTests'] = int(suite['TotalNumberOfTests'])
    except Exception as e:
        print('The "TotalNumberOfTests" property of the test suite is not numeric')
        raise
    return suite


def main(payload):
    print(request.post('test/testrecord', payload))
