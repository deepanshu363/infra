from orbit_pypeline.lib.common import command
from orbit_pypeline.lib.radar.common import request, stdin
import json


def add_parser(subparsers):
    parser = subparsers.add_parser(
        command.get_command_name(__file__),
        description='Creates a build record. If you would like to record the build parameters, pipe them in through STDIN as JSON.'
    )
    parser.set_defaults(func=main)
    parser.add_argument(
        '-j',
        '--BuildSystemJobName',
        required=True,
        help="The job name in the build system"
    )
    parser.add_argument(
        '-n',
        '--BuildSystemNumber',
        type=int,
        required=True,
        help="The job number in the build system"
    )
    parser.add_argument(
        '-p',
        '--Product',
        required=True,
        help="The product name"
    )
    parser.add_argument(
        '-c',
        '--Component',
        required=True,
        help="The component name"
    )
    parser.add_argument(
        '-v',
        '--ComponentVersion',
        required=True,
        help="The component version"
    )
    parser.add_argument(
        '-b',
        '--Branch',
        required=True,
        help="The branch in the SCM"
    )
    parser.add_argument(
        '-m',
        '--BuildMilestone',
        required=True,
        help="The build milestone achieved by build"
    )
    parser.add_argument(
        '-u',
        '--URL',
        required=True,
        help="The build url in the build system"
    )
    parser.add_argument(
        '-s',
        '--Solution',
        required=True,
        help="The solution name"
    )
    parser.add_argument(
        '-o',
        '--SolutionVersion',
        required=True,
        help="The solution version"
    )
    parser.add_argument(
        '-y',
        '--ProductVersion',
        required=True,
        help="The product version"
    )
    parser.add_argument(
        '-k',
        '--KickOffComment',
        required=False,
        help="The build comment"
    )
    parser.add_argument(
        '-r',
        '--UserInfo',
        required=False,
        help="The user who kicked off the build"
    )
    parser.add_argument(
        '-t',
        '--Type',
        required=False,
        help="The build type (Build/Package/BuildAndPackage)"
    )
    parser.add_argument(
        '-a',
        '--BugTrackingProjectName',
        required=False,
        help="The bug tracking Project Name"
    )
    parser.add_argument(
        '-q',
        '--BugTrackingProjectVersion',
        required=False,
        help="The bug tracking Project Version"
    )
    parser.add_argument(
        '-x',
        '--BugTrackingComponents',
        required=False,
        help="The bug tracking Components"
    )
    parser.add_argument(
        '-w',
        '--PackageToBuildNumber',
        required=False,
        help="The Package to build number"
    )
    parser.add_argument(
        '-i',
        '--PackageToLatestBuildMilestone',
        required=False,
        help="The Package to latest build milestone"
    )
    parser.add_argument(
        '-f',
        '--PackageType',
        required=False,
        help="The Package type"
    )
    parser.add_argument(
        '-g',
        '--GUID',
        required=False,
        help="The GUID of the build"
    )


def main(payload):
    # Only read STDIN if something was piped into it
    if not stdin.get().isatty():
        try:
            lines = stdin.get().readlines()
            # Strip the newline from every line of STDIN
            lines = map(lambda line: line.rstrip(), lines)
            # Remove all empty lines
            lines = list(filter(None, lines))
            # Only try to parse parameters if there are some non-empty lines left over
            if len(lines) > 0:
                text = '\n'.join(lines)
                params = json.loads(text)
                payload['Parameters'] = params
        except Exception as e:
            raise ValueError('Failed to parse build parameters as JSON from STDIN') from e
    print(request.post('build/buildrecord', payload))
