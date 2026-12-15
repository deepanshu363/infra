from orbit_pypeline.lib.common import command
from orbit_pypeline.lib.nps import helpers
import logging
import json

logger = logging.getLogger('orbit-pypeline')


def add_parser(subparsers):
    parser = subparsers.add_parser(
        command.get_command_name(__file__),
        description='Provisions a build node using NPS',
    )
    parser.set_defaults(func=main)
    parser.add_argument(
        '-l',
        '--label',
        required=True,
        help='The machine label',
    )
    parser.add_argument(
        '-p',
        '--product-name',
        required=True,
        help='The product name in Orbit',
    )
    parser.add_argument(
        '-o',
        '--os',
        required=True,
        help='The OS type: Windows, Linux, OSX or OSXARM',
        choices = ['Windows','Linux','OSX','OSXARM'],
    )
    parser.add_argument(
        '-v',
        '--vsphere-folder',
        required=True,
        help='The folder to put the machine into: DEV, STAGE, PROD or TEST',
        choices=['DEV', 'STAGE', 'PROD', 'TEST'],
    )
    parser.add_argument(
        '-u',
        '--cpu',
        help="The number of CPUs to provision for the node",
        type=int,
    )
    parser.add_argument(
        '-m',
        '--memory',
        help="The amount of memory to provision for the node",
        type=int,
    )
    parser.add_argument(
        '--cpu-arc',
        help="The CPU architecture for the machine (AMD, INTEL or ANY)",
        default='ANY',
        choices=['AMD', 'INTEL', 'ANY'],
    )
    parser.add_argument(
        '-b',
        '--build-system-login',
        help="The build system login of the user",
    )


def main(payload):
    job_guid = helpers.create_pod(payload)
    helpers.wait_for_node(job_guid)
    helpers.extend_lease(job_guid)
    node_info = helpers.get_node_info(job_guid)
    value = {
        "JobGuid": job_guid,
        "IpAddress": node_info["machines"][0]["ip"],
        "NodeName": node_info["machines"][0]["name"],
    }
    print(json.dumps(value))
