from orbit_pypeline.lib.common import command
from orbit_pypeline.lib.nps.helpers import release_node
import logging

logger = logging.getLogger('orbit-pypeline')

def add_parser(subparsers):
    parser = subparsers.add_parser(
        command.get_command_name(__file__),
        description='Frees the lease of a build node provisioned using NPS',
    )
    parser.set_defaults(func=main)
    parser.add_argument(
        '-j',
        '--job-guid',
        required=True,
        help='The guid of the job to free the lease',
    )


def main(payload):
    return release_node(payload['job_guid'])
