from orbit_pypeline.lib.common.env import add_argument as add_environment
from orbit_pypeline.lib.nps import provision_node, connect_node, release_node


def help(parser):
    parser.print_help()
    exit(1)


def add_parser(subparsers):
    parser = subparsers.add_parser(
        'nps',
        description='Integration with NPS for node provisioning'
    )
    add_environment(parser)
    parser.set_defaults(func=lambda _: help(parser))
    innerparsers = parser.add_subparsers()
    provision_node.add_parser(innerparsers)
    connect_node.add_parser(innerparsers)
    release_node.add_parser(innerparsers)
