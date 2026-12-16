from orbit_pypeline.lib.common import command
from orbit_pypeline.lib.radar.common import request


def add_parser(subparsers):
    parser = subparsers.add_parser(
        command.get_command_name(__file__),
        description='Updates the link to build artifacts for a particular build'
    )
    parser.set_defaults(func=main)
    parser.add_argument(
        '-b',
        '--BuildRecordID',
        type=int,
        required=True,
        help="BuildRecordID to update"
    )
    parser.add_argument(
        '-s',
        '--ArtifactoryServer',
        required=True,
        help="Artifactory Server"
    )
    parser.add_argument(
        '-r',
        '--ArtifactsRoot',
        required=True,
        help="Artifacts root in Artifactory"
    )
    parser.add_argument(
        '-u',
        '--ArtifactoryURL',
        required=True,
        help="Artifactory repository url"
    )
    parser.add_argument(
        '-a',
        '--ArtifactoryBuildURL',
        required=True,
        help="Build Artifacts URL in Artifactory"
    )


def main(payload):
    print(request.post('build/artifactoryurl', payload))

