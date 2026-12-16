from orbit_pypeline.lib.avscan.scanners import scanner
import logging
import sys

logger = logging.getLogger('orbit-pypeline')

def add_parser(subparsers):
    parser = subparsers.add_parser('scan_location')
    parser.set_defaults(func=main)

    parser.add_argument(
        '-l',
        '--locations',
        action='append',
        required=True,
        help="List of locations to perform the AV scan on"
    )

    parser.add_argument(
        '-o',
        '--logLocation',
        required=True,
        help="The location of the log file"
    )

def run(locations, logLocation):
    logger.info("Executing avscan")
    avScanResult = {}
    if not scanner.locationsExist(locations):
        raise ValueError("One or more of the specified locations don't exist.")
    #Execute scanners and return result
    return scanner.executeScan(locations, logLocation)

def main(payload):
    AVScanResult = run(payload["locations"], payload["logLocation"])
    if AVScanResult["HaveDetection"]:
        logger.fatal("AV scan found a potential threat! Please check the avscan log for more information!")
        sys.exit(42)
    elif AVScanResult["ExitCode"] != 0:
        raise RuntimeError("AV scan returned non-zero exit code! Please check the avscan log for more information!")
    else:
        logger.info("AV scan completed successfully!")
