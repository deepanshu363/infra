from orbit_pypeline.lib.common import command
from orbit_pypeline.lib.radar.common import request
from ast import literal_eval


def add_parser(subparsers):
    parser = subparsers.add_parser(
        command.get_command_name(__file__),
        description='Set coverity results for a build'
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
        '-z',
        '--FilesAnalyzed',
        type=int,
        required=True,
        help='The number of files that were analyzed'
    )
    parser.add_argument(
        '-t',
        '--TotalLOCAnalyzed',
        type=int,
        required=True,
        help='The number of lines of code analyzed'
    )
    parser.add_argument(
        '-a',
        '--FunctionsAnalyzed',
        type=int,
        required=True,
        help='The number of functions analyzed'
    )
    parser.add_argument(
        '-p',
        '--PathsAnalyzed',
        type=int,
        required=True,
        help='The number of paths analyzed'
    )
    parser.add_argument(
        '-d',
        '--Duration',
        required=True,
        help='The duration of the scan'
    )
    parser.add_argument(
        '-u',
        '--URL',
        required=True,
        help='The URL of this report in Coverity'
    )
    parser.add_argument(
        '-n',
        '--NewDefectsFound',
        type=int,
        required=True,
        help='The number of new defects found'
    )
    parser.add_argument(
        '-o',
        '--OutstandingDefects',
        type=int,
        required=True,
        help='Defects in Coverity with a status of \'new\' or \'triaged\''
    )
    parser.add_argument(
        '-l',
        '--BuildTarget',
        required=False,
        help='The build target, e.g: Release_x86, 64-bit, noarch'
    )
    parser.add_argument(
        '-m',
        '--DefectsList',
        action='append',
        type=coverity_defect,
        help="The defect list, where each is formatted as follows: {'Cid': 123, 'Severity': 'sample', 'Classification': 'sample', 'Impact': 'sample', 'File': 'sample', 'Category': 'sample', 'Type': 'sample'}",
    )


def coverity_defect(defect):
    defect = literal_eval(defect)
    if not 'Cid' in defect:
        print('Defect definition does not have the "Cid" property')
        raise ValueError()
    if not 'Severity' in defect:
        print('Defect definition does not have the "Severity" property')
        raise ValueError()
    if not 'Classification' in defect:
        print('Defect definition does not have the "Classification" property')
        raise ValueError()
    if not 'Impact' in defect:
        print('Defect definition does not have the "Impact" property')
        raise ValueError()
    if not 'File' in defect:
        print('Defect definition does not have the "File" property')
        raise ValueError()
    if not 'Category' in defect:
        print('Defect definition does not have the "Category" property')
        raise ValueError()
    if not 'Type' in defect:
        print('Defect definition does not have the "Type" property')
        raise ValueError()
    return defect


def main(payload):
    print(request.post('coverity/coverityresults', payload))
