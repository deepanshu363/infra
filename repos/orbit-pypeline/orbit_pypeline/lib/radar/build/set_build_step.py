from orbit_pypeline.lib.common import command
from orbit_pypeline.lib.radar.common import request


def add_parser(subparsers):
    parser = subparsers.add_parser(
        command.get_command_name(__file__),
        description='Creates a build step'
    )
    parser.set_defaults(func=main)
    parser.add_argument(
        '-b',
        '--BuildRecordID',
        type=int,
        required=True,
        help="The build record ID to update"
    )
    parser.add_argument(
        '-n',
        '--StepName',
        required=True,
        help="The Step Name"
    )
    parser.add_argument(
        '-r',
        '--StepResult',
        required=True,
        help="The step result "
    )


def main(payload):
    print(request.post('build/buildstep', payload))
