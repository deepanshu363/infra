from orbit_pypeline.lib.common import command
from orbit_pypeline.lib.radar.common import request


def add_parser(subparsers):
    parser = subparsers.add_parser(
        command.get_command_name(__file__),
        description='Set the eCM master record ID of a mocked record in eCM'
    )
    parser.set_defaults(func=main)
    parser.add_argument(
        '-b',
        '--BuildRecordId',
        type=int,
        required=True,
        help='The ID of the build for which to set the ecm mock master record'
    )
    parser.add_argument(
        '-r',
        '--EcmMockMasterRecordId',
        type=int,
        required=True,
        help='The ID of the eCM mock record'
    )


def main(payload):
    print(request.post('bom/ecmmockmasterrecord', payload))
