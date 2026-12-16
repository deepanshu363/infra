import os, re, platform, subprocess, shutil, logging, hashlib
from orbit_pypeline.lib.avscan.scanners import AV_BIN_PATH, AV_SCAN_FLAGS, AV_LOG_PATH
from . import datManager

logger = logging.getLogger('orbit-pypeline')


def getAvBinLocation():
    system = platform.system()
    # Check if AVSCAN_BIN_LOCATION is set and use it else return default value
    return os.getenv("AVSCAN_BIN_LOCATION", AV_BIN_PATH[system])


def getAvLogLocation():
    system = platform.system()
    return os.getenv("AVSCAN_LOG_LOCATION", AV_LOG_PATH[system]).replace("{JOB_ID}", os.getenv('AWS_BATCH_JOB_ID', ""))


def getAvscanFlags():
    system = platform.system()
    # Check if AVSCAN_FLAGS is set and use it else return default value
    return os.getenv("AVSCAN_FLAGS",  AV_SCAN_FLAGS[system])


def locationsExist(locations):
    for location in locations:
        logger.debug("Checking if location exists: " + location)
        if not os.path.exists(location):
            return False
    return True


def compute_sha256(file_path):
    '''Compute and return the hash of a file using the SHA256 algorithm.'''
    # Create a hash object
    hasher = hashlib.sha256()
    # Open the file in binary read mode
    with open(file_path, 'rb') as file:
        # Read and update hash in chunks to save memory
        for chunk in iter(lambda: file.read(4096*1024), b""):
            hasher.update(chunk)
    # Return the hexadecimal representation of the hash
    return hasher.hexdigest()


def executeScan(locations, logFile=getAvLogLocation()):
    DATInfo = datManager.resolveDat()
    logger.debug("Using DAT version " + DATInfo["DATVersion"])
    try:
        flags = getAvscanFlags().replace("{DATFILE}", DATInfo["DATLocation"]).replace("{LOGFILE}", logFile)
        command = getAvBinLocation() + ' ' + ' '.join(locations) + ' ' + flags
        logger.debug("Executing command: " + command)
        process = subprocess.run(command, shell=True)
        return {"ExitCode": process.returncode,"HaveDetection": haveDetection(logFile),"DATVersion": DATInfo["DATVersion"], 'logFile': logFile}
    finally:
        datManager.deleteOutdatedDats()
        shutil.rmtree(DATInfo["DATLocation"])

def haveDetection(logFile):
    if os.path.exists(logFile):
        f = open(logFile, "r")
        logContent = f.read()
        logger.info("log Content : " + logContent)
        #The string "Infected:"
        #followed by 0 or many "."
        #followed by 0 or many spaces
        #followed by a digit 1-9
        pattern = re.compile(r"Infected:[.\s]*[1-9]", re.IGNORECASE)
        return pattern.search(logContent) is not None
    else:
        return False
