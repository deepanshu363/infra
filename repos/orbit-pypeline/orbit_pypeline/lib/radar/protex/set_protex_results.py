from orbit_pypeline.lib.common import command
from orbit_pypeline.lib.radar.common import request


def add_parser(subparsers):
    parser = subparsers.add_parser(
        command.get_command_name(__file__),
        description='Set protex results for a build'
    )
    parser.set_defaults(func=main)
    parser.add_argument(
        '-b',
        '--BuildRecordID',
        type=int,
        required=True,
        help='The build record ID for which to set the protex results'
    )
    parser.add_argument(
        '-a',
        '--FilesAnalyzed',
        type=int,
        required=True,
        help='The number of files that were analyzed'
    )
    parser.add_argument(
        '-s',
        '--FilesSkipped',
        type=int,
        required=True,
        help='The number of files that were skipped'
    )
    parser.add_argument(
        '-p',
        '--PendingID',
        type=int,
        required=True,
        help='The number of files pending identification'
    )
    parser.add_argument(
        '-n',
        '--NoDiscoveries',
        type=int,
        required=True,
        help='The number of no discoveries'
    )
    parser.add_argument(
        '-i',
        '--ProjectID',
        required=True,
        help='The ID of the project in Protex Server'
    )
    parser.add_argument(
        '-u',
        '--URL',
        required=True,
        help='The URL of this report in Protex'
    )
    parser.add_argument(
        '-r',
        '--RepoScanned',
        required=True,
        help='The name of the repository for which Protex Scan is done'
    )
    parser.add_argument(
        '-d',
        '--DiscoveredComponents',
        type=int,
        required=True,
        help='Discovered Components of the repository for which Protex Scan is done'
    )
    parser.add_argument(
        '-t',
        '--TotalComponents',
        type=int,
        required=True,
        help='Total components of the repository Protex Scan is done'
    )
    parser.add_argument(
        '-l',
        '--TotalLicenses',
        type=int,
        required=True,
        help='Total Licenses of the repository for which Protex Scan is done'
    )
    parser.add_argument(
        '-e',
        '--PendingReview',
        type=int,
        required=True,
        help='Pending Review of the repository for which Protex Scan is done'
    )
    parser.add_argument(
        '-v',
        '--LicenseViolations',
        type=int,
        required=True,
        help='License Violations of the repository for which Protex Scan is done'
    )


def main(payload):
    print(request.post('protex/protexresults', payload))
