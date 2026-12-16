from orbit_pypeline.lib.common import command
from orbit_pypeline.lib.radar.common import request


def add_parser(subparsers):
    parser = subparsers.add_parser(
        command.get_command_name(__file__),
        description='Updates build record whitelist status'
    )
    parser.set_defaults(func=main)
    parser.add_argument(
        '-s',
        '--WhitelistingStatus',
        required=True,
        help="The whitelisting status",
        choices = ['GetClean','Submitted','Received','Successful','Failed']
    )
    parser.add_argument(
        '-b',
        '--BuildRecordID',
        type=int,
        required=True,
        help="The BuildRecordID"
    )


def main(payload):
    print(request.post('build/updatewhiteliststatus', payload))
