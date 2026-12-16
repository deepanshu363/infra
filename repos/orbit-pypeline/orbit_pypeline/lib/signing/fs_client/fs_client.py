from orbit_pypeline.lib.signing.fs_client import sign_file, submit_file, get_sign_status, get_signed_file, compare_checksum
from orbit_pypeline.lib.common import command


def help(parser):
    parser.print_help()
    exit(1)


def add_parser(subparsers):
    parser = subparsers.add_parser(
        command.get_command_name(__file__),
        description='Client for the on-prem code signing server'
    )

    parser.set_defaults(func=lambda _: help(parser))
    inner_parsers = parser.add_subparsers()

    sign_file.add_parser(inner_parsers)
    submit_file.add_parser(inner_parsers)
    get_sign_status.add_parser(inner_parsers)
    get_signed_file.add_parser(inner_parsers)
    compare_checksum.add_parser(inner_parsers)
