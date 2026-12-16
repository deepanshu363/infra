from orbit_pypeline.lib.common import command
from orbit_pypeline.lib.radar.common import request


def add_parser(subparsers):
    parser = subparsers.add_parser(
        command.get_command_name(__file__),
        description='Add an eCM dependency to the BOM'
    )
    parser.set_defaults(func=main)
    parser.add_argument(
        '-b',
        '--BuildRecordId',
        type=int,
        required=True,
        help='The ID of the build for which to add the eCM dependency'
    )
    parser.add_argument(
        '-t',
        '--BomType',
        required=True,
        help='The Bom Type'
    )
    parser.add_argument(
        '-m',
        '--EcmMasterId',
        required=True,
        help='The master record ID in ECM'
    )
    parser.add_argument(
        '-p',
        '--EcmProjectName',
        required=True,
        help='The project name in ECM'
    )
    parser.add_argument(
        '-n',
        '--EcmBuildNumber',
        required=True,
        help='The build number in ECM'
    )
    parser.add_argument(
        '-a',
        '--EcmPackageNumber',
        required=True,
        help='The package number (if relevant) in ECM.'
    )
    parser.add_argument(
        '-v',
        '--EcmVersion',
        required=True,
        help='The version of ECM at build time'
    )
    parser.add_argument(
        '-o',
        '--ScmOrder',
        required=True,
        type=int,
        help='The order in which this was checked out of Scm'
    )


def main(payload):
    print(request.post('bom/ecmdependency', payload))
