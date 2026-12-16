from orbit_pypeline.lib.avscan import main as avscan
from orbit_pypeline.lib.common import env
from orbit_pypeline.lib.http import main as http
from orbit_pypeline.lib.nps import main as nps
from orbit_pypeline.lib.radar import main as radar
from orbit_pypeline.lib.signing import main as signing
from orbit_pypeline.lib.version import main as version
from orbit_pypeline import temp_folder
import argparse, logging, os
from logging.handlers import RotatingFileHandler

def main():
    # init
    parser = argparse.ArgumentParser(
        prog='orbit',
        description='Command line utilities for Orbit integrations.',
        epilog='Add the -h flag after a command to get more info.'
    )
    parser.add_argument(
        '-L',
        '--log-level',
        choices=['ERROR', 'WARNING', 'WARN', 'INFO', 'DEBUG'],
        default='ERROR',
        help='The logging level'
    )
    subparsers = parser.add_subparsers()
    # add parsers for each command
    avscan.add_parser(subparsers)
    http.add_parser(subparsers)
    nps.add_parser(subparsers)
    radar.add_parser(subparsers)
    signing.add_parser(subparsers)
    version.add_parser(subparsers)
    # parse cli args
    args = parser.parse_args()
    # set environment
    if 'environment' in args:
        if args.environment == 'prd':
            args.environment = 'prod'
        env.setenv(args.environment)
        del args.environment # type: ignore
    # configure logging
    orbit_folder = os.path.join(os.getenv('WORKSPACE', temp_folder), '.orbit')
    if not os.path.exists(orbit_folder):
        os.mkdir(orbit_folder)
    log_location = os.path.join(orbit_folder, "orbit-pypeline.log")
    logFormatter = logging.Formatter('[%(asctime)s-%(levelname)s-%(funcName)10s()]: %(message)s')
    logging.basicConfig(level=args.log_level)
    logger = logging.getLogger('orbit-pypeline')
    fileHandler = RotatingFileHandler(log_location, maxBytes=(5*1024*1024), backupCount=10)
    fileHandler.setFormatter(logFormatter)
    logger.addHandler(fileHandler)
    fs_logger = logging.getLogger('fs_client')
    fs_logger.setLevel(args.log_level)
    del args.log_level # type: ignore
    # invoke target
    if 'func' in args:
         #func must be set as a default in
         # the add_parser method for all subcommands
        func = args.func
        del args.func # type: ignore
        if 'split_args' in args:
            # set 'split_args' in parser.set_defaults
            # if you want every arg to be passed separately
            # to the target method, otherwise, by default,
            # it will be passed as an object
            del args.split_args # type: ignore
            kwargs = vars(args)
            func(**kwargs)
        else:
            func(vars(args))
    else:
        parser.print_help()
        exit(1)


if __name__ == "__main__":
    main()
