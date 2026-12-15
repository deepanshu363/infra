from orbit_pypeline.lib.common.env import add_argument as add_environment
from orbit_pypeline.lib.signing.signers import sign_file
from orbit_pypeline.lib.signing.fs_client import fs_client


def help(parser):
    parser.print_help()
    exit(1)


def add_parser(subparsers):
    parser = subparsers.add_parser(
        'signing',
        description='Commands for running signing'
    )
    add_environment(parser)
    parser.set_defaults(func=lambda _: help(parser))
    innerparsers = parser.add_subparsers()
    sign_file.add_parser(innerparsers)
    fs_client.add_parser(innerparsers)
