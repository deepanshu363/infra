from orbit_pypeline.lib.common import command
from orbit_pypeline.lib.radar.common import request


def add_parser(subparsers):
    parser = subparsers.add_parser(
        command.get_command_name(__file__),
        description='Records a code checkout in the BOM'
    )
    parser.set_defaults(func=main)
    parser.add_argument(
        '-b',
        '--BuildRecordId',
        type=int,
        required=True,
        help='The ID of the build for which to add the code export'
    )
    parser.add_argument(
        '-t',
        '--BomType',
        required=True,
        help='The Bom Type'
    )
    parser.add_argument(
        '-s',
        '--ScmType',
        required=True,
        help='The source control type, e.g. SVN, GIT'
    )
    parser.add_argument(
        '-v',
        '--ScmVersion',
        required=True,
        help='The source control version'
    )
    parser.add_argument(
        '-p',
        '--ScmProtocol',
        required=True,
        help='The source control access protocol, e.g. https'
    )
    parser.add_argument(
        '-r',
        '--ScmServer',
        required=True,
        help='The source control server URL'
    )
    parser.add_argument(
        '-a',
        '--ScmPath',
        required=True,
        help='The path that was checked out of source control'
    )
    parser.add_argument(
        '-c',
        '--ScmCommit',
        required=True,
        help='The source control commit ID'
    )
    parser.add_argument(
        '-d',
        '--Credential',
        required=True,
        help='The source control credential used'
    )
    parser.add_argument(
        '-o',
        '--ScmOrder',
        type=int,
        required=True,
        help='The order in which this code export was checked out of Scm'
    )


def main(payload):
    print(request.post('bom/codeexport', payload))

