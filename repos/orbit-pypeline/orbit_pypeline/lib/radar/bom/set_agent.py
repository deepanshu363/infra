from orbit_pypeline.lib.common import command
from orbit_pypeline.lib.radar.common import request


def add_parser(subparsers):
    parser = subparsers.add_parser(
        command.get_command_name(__file__),
        description='Set build agents for a BOM record'
    )
    parser.set_defaults(func=main)
    parser.add_argument(
        '-b',
        '--BuildRecordId',
        type=int,
        required=True,
        help='The ID of the build for which to set the agent'
    )
    parser.add_argument(
        '-a',
        '--AgentId',
        action='append',
        type=int,
        required=True,
        help='The ID of the agent to set for the BOM'
    )


def main(payload):
    agentIds = payload['AgentId']
    del payload['AgentId']
    payload['Agents'] = []
    for agentId in agentIds:
        payload['Agents'].append({ 'AgentId': agentId })
    print(request.post('bom/agent', payload))
