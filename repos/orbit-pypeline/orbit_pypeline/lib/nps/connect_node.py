from orbit_pypeline.lib.common import command
from orbit_pypeline.lib.common.proxy_exceptions import no_proxy
import requests
import logging

logger = logging.getLogger('orbit-pypeline')


def add_parser(subparsers):
    parser = subparsers.add_parser(
        command.get_command_name(__file__),
        description='Connects a windows build node to jenkins',
    )
    parser.set_defaults(func=main)
    parser.add_argument(
        '-n',
        '--node-name',
        required=True,
        help='The name of the node to connect',
    )
    parser.add_argument(
        '-i',
        '--ip-address',
        required=True,
        help='The IP address of the node',
    )
    parser.add_argument(
        '-u',
        '--jenkins-url',
        required=True,
        help='The URL of the Jenkins instance to connect the node to',
    )
    parser.add_argument(
        '-j',
        '--jnlp-secret',
        required=True,
        help='The JNLP secret for the connection',
    )


def main(payload):
    url = f"http://{payload['ip_address']}:9092/v1.0/execute"
    command = [
        'C:\\windows\\system32\\cmd.exe',
        '/c',
        'start',
        'C:\\Users\\Orbit\\Desktop\\connect-agent-to-jenkins.cmd',
        payload['jenkins_url'],
        payload['node_name'],
        payload['jnlp_secret'],
    ]
    return requests.post(url, data=' '.join(command), proxies=no_proxy())
