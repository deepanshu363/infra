from orbit_pypeline.lib.common import command
from orbit_pypeline.lib.radar.common import request
from ast import literal_eval


def add_parser(subparsers):
    parser = subparsers.add_parser(
        command.get_command_name(__file__),
        description='Set verdir results for a build'
    )
    parser.set_defaults(func=main)
    parser.add_argument(
        '-b',
        '--BuildRecordID',
        type=int,
        required=True,
        help='The build record ID for which to set the verdir results'
    )
    parser.add_argument(
        '-n',
        '--BuildNumber',
        type=int,
        required=True,
        help='The build number'
    )
    parser.add_argument(
        '-a',
        '--FilesAnalyzed',
        type=int,
        required=True,
        help='The number of files that were analyzed'
    )
    parser.add_argument(
        '-f',
        '--FailureCount',
        type=int,
        required=True,
        help='The number of files that have failed the check'
    )
    parser.add_argument(
        '-s',
        '--Status',
        required=True,
        help='The overall status of the VerDir scan, i.e. Pass or Fail'
    )
    parser.add_argument(
        '-l',
        '--FailureList',
        required=True,
        type=verdir_data,
        action='append',
        help="The test suites being executed, formatted as follows: {'File': 'myfile', 'Errors': ['error1, 'error2'']}",
    )


def verdir_data(failure):
    failure = literal_eval(failure)
    if not 'File' in failure:
        print('Failure definition does not have the "File" property')
        raise ValueError()
    if not 'Errors' in failure:
        print('Failure definition does not have the "Errors" property')
        raise ValueError()
    if not isinstance(failure['Errors'], list):
        print('"Errors" property of the Failure definition is not a list')
        raise ValueError()
    return failure


def main(payload):
    print(request.post('verdir/verdirresults', payload))
