from orbit_pypeline.lib.common import command
from orbit_pypeline.lib.radar.common import request


def add_parser(subparsers):
    parser = subparsers.add_parser(
        command.get_command_name(__file__),
        description='Add a symbol transaction id to a BOM'
    )
    parser.set_defaults(func=main)
    parser.add_argument(
        '-b',
        '--BuildRecordId',
        type=int,
        required=True,
        help='The ID of the build for which to add the symbols transaction'
    )
    parser.add_argument(
        '-t',
        '--TransactionId',
        required=True,
        help='The ID of the transaction to add to the BOM'
    )


def main(payload):
    print(request.post('bom/symboltransaction', payload))
