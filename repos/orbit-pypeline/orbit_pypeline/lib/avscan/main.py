from orbit_pypeline.lib.avscan.scanners import scan_location, scan_workspace, scan_build
from orbit_pypeline.lib.common.env import add_argument as add_environment


def help(parser):
    parser.print_help()
    exit(1)


def add_parser(subparsers):
    parser = subparsers.add_parser(
        'avscan',
        description='Commands for running antivirus scans'
    )
    add_environment(parser)
    parser.set_defaults(func=lambda _: help(parser))
    innerparsers = parser.add_subparsers()

    scan_location.add_parser(innerparsers)
    scan_workspace.add_parser(innerparsers)
    scan_build.add_parser(innerparsers)
