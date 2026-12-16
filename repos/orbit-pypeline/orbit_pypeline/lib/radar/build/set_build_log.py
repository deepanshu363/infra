from orbit_pypeline.lib.common import command
from orbit_pypeline.lib.radar.common import request
from ast import literal_eval


def add_parser(subparsers):
    parser = subparsers.add_parser(
        command.get_command_name(__file__),
        description='Sets log messages associated with a build'
    )
    parser.set_defaults(func=main)
    parser.add_argument(
        '-b',
        '--BuildRecordId',
        required=True,
        type=int,
        help="The buildrecordID "
    )
    parser.add_argument(
        '-m',
        '--Messages',
        dest="Messages",
        type=messages,
        help="Message object {'Level': '', 'Type': '', 'Service': '', 'Message': '' <, 'Stage': ''> }",
        action='append')


def messages(message):
    message = literal_eval(message)
    if not 'Level' in message:
        print('Message definition does not have the "Level" property')
        raise ValueError()
    if not 'Type' in message:
        print('Message definition does not have the "Type" property')
        raise ValueError()
    if not 'Service' in message:
        print('Message definition does not have the "Service" property')
        raise ValueError()
    if not 'Message' in message:
        print('Message definition does not have the "Message" property')
        raise ValueError()
    return message


def run(payload):
    return request.post('build/buildlog', payload)

def main(payload):
    print(run(payload))
