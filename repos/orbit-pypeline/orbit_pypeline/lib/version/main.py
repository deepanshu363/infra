import pkg_resources


def add_parser(subparsers):
    parser = subparsers.add_parser('version')
    parser.set_defaults(func=main, split_args=True)


def main():
    print(pkg_resources.require('orbit_pypeline')[0].version)
