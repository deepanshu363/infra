from orbit_pypeline.lib.common import command
from orbit_pypeline.lib.radar.common import request
from ast import literal_eval

def add_parser(subparsers):
    parser = subparsers.add_parser(
        command.get_command_name(__file__),
        description='Creates a build record'
    )
    parser.set_defaults(func=main)
    parser.add_argument(
        '-p',
        '--ProductName',
        required=True,
        help="The product name"
    )
    parser.add_argument(
        '-c',
        '--ComponentName',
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
        '-n',
        '--BuildNumber',
        required=True,
        type=int,
        help="The build number"
    )
    parser.add_argument(
        '-z',
        '--PackageNumber',
        required=False,
        type=int,
        help="The Package number"
    )
    parser.add_argument(
        '-b',
        '--Branch',
        required=False,
        help="The branch in github"
    )
    parser.add_argument(
        '-m',
        '--BuildMilestone',
        required=True,
        help="The build milestone achieved by build"
    )
    parser.add_argument(
        '-y',
        '--BuildMilestoneHistory',
        required=False,
        action='append',
        type=build_milestone_history,
        help="The build milestone history"
    )
    parser.add_argument(
        '-u',
        '--BuildUrl',
        required=True,
        help="The build url"
    )
    parser.add_argument(
        '-r',
        '--BuildResult',
        required=True,
        help="The build result"
    )
    parser.add_argument(
        '-t',
        '--Type',
        required=False,
        help="The build type, Default/Build/Package/BuildAndPackage"
    )
    parser.add_argument(
        '-s',
        '--BuildSystemName',
        required=True,
        help="The build system name"
    )
    parser.add_argument(
        '-k',
        '--BuildSystemVersion',
        required=True,
        help="The build system version"
    )
    parser.add_argument(
        '-o',
        '--BomLocked',
        required=False,
        type=bool,
        help="Locked Bom flag"
    )
    parser.add_argument(
        '-i',
        '--OriginalIdentifier',
        required=True,
        type=int,
        help="The original build id"
    )
    parser.add_argument(
        '-a',
        '--BuildArtifactArtifactory',
        required=False,
        type=build_artifact_artifactory,
        help="The artifactory repository"
    )
    parser.add_argument(
        '-f',
        '--BuildArtifactFileshare',
        required=False,
        type=build_artifact_fileshare,
        help="The artifacts fileshare"
    )

def build_milestone_history(data):
    data = literal_eval(data)
    if not 'BuildMilestone' in data:
        print('Milestone history definition does not have the "BuildMilestone" property')
        raise ValueError()
    if not 'Comment' in data:
        print('Milestone history definition definition does not have the "Comment" property')
        raise ValueError()
    if not 'Timestamp' in data:
        print('Milestone history definition definition does not have the "Timestamp" property')
        raise ValueError()
    if not 'Username' in data:
        print('Milestone history definition definition does not have the "Username" property')
        raise ValueError()
    return data

def build_artifact_artifactory(data):
    data = literal_eval(data)
    if not 'ArtifactoryServer' in data:
        print('Artifactory definition does not have the "ArtifactoryServer" property')
        raise ValueError()
    if not 'ArtifactoryURL' in data:
        print('Artifactory definition does not have the "ArtifactoryURL" property')
        raise ValueError()
    if not 'ArtifactoryBuildURL' in data:
        print('Artifactory definition does not have the "ArtifactoryBuildURL" property')
        raise ValueError()
    if not 'ArtifactsRoot' in data:
        print('Artifactory definition does not have the "ArtifactsRoot" property')
        raise ValueError()
    return data

def build_artifact_fileshare(data):
    data = literal_eval(data)
    if not 'Server' in data:
        print('Fileshare definition does not have the "Server" property')
        raise ValueError()
    if not 'RelativePath' in data:
        print('Fileshare definition does not have the "RelativePath" property')
        raise ValueError()
    return data

def main(payload):
    print(request.post('build/create', payload))
