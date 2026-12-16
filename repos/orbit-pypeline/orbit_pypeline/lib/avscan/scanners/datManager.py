import platform, requests, re, os, time, zipfile, tempfile, logging, shutil
from orbit_pypeline.lib.avscan.scanners import DAT_CACHE_PATHS, DAT_MAX_AGE, DAT_NAI_URL_BASE
from requests.exceptions import HTTPError


logger = logging.getLogger('orbit-pypeline')


def getCacheFolderPath():
    system = platform.system()
    return os.getenv("AVSCAN_DAT_CACHE_FOLDER", DAT_CACHE_PATHS[system])


def getDownloadFolderPath():
    system = platform.system()
    return os.path.join(DAT_CACHE_PATHS[system], 'tmp')


def resolveDat():
    resolveCacheFolder()
    dat = checkCache()
    if dat is None:
        dat = downloadDat() 
    if dat is None:
        logger.warning("Failed to download updated DAT files. Reusing available DAT in cache.")
        dat = checkCache(any=True)
    if dat is None:
        raise Exception("No DAT files available.")
    return {"DATLocation": extractDatToTemp(dat), "DATVersion": getDatVersionFromText(dat)}


def checkCache(any=False):
    cacheFolder = getCacheFolderPath()
    currentTime = time.time()
    files = [f for f in os.listdir(cacheFolder) if re.match('^avvdat-(.*?).zip', f)]
    if not files:
        return None
    filePath = os.path.join(cacheFolder, files[0])
    lastModified = os.path.getmtime(filePath)
    for file in files:
        currentfilePath = os.path.join(cacheFolder, file)
        currentLastModified = os.path.getmtime(filePath)
        if currentLastModified > lastModified:
            filePath = currentfilePath
            lastModified = currentLastModified
    if any:
        logger.warning("returning any available DAT file as ANY parameter set to True")
        return filePath
    elif lastModified > (currentTime - DAT_MAX_AGE):
        logger.info("Found a suitable DATs file version in the cache: " + filePath)
        return filePath
    logger.info("No suitable DATs file version found in the cache")
    return None


def deleteOutdatedDats():
    cacheFolder = getCacheFolderPath()
    files = [f for f in os.listdir(cacheFolder) if re.match('^avvdat-(.*?).zip', f)]
    if len(files)==1:
        logger.info("DAT cache already optimized.")
        return True
    filePath = os.path.join(cacheFolder, files[0])
    previousLastModified = os.path.getmtime(filePath)
    for file in files:
        filePath = os.path.join(cacheFolder, file)
        currentLastModified = os.path.getmtime(filePath)
        if currentLastModified <= previousLastModified:
            logger.info("Removing DAT file version in the cache: " + file)
            os.remove(filePath) 
    return True


def downloadDat():
    cacheFolder = getCacheFolderPath()
    downloadFolder = getDownloadFolderPath()
    try:
        ini_url = DAT_NAI_URL_BASE + "avvdat.ini"
        r = requests.get(ini_url)
        r.raise_for_status()
        filename = re.findall("FileName=(avvdat.+.zip)\r", r.text)[0]
        download_url = DAT_NAI_URL_BASE + filename
        logger.info(f"Downloading DAT from {download_url}")
        response = requests.get(download_url)
        response.raise_for_status()
        downloadLocation = os.path.join(downloadFolder, filename)
        cachedFileLocation = os.path.join(cacheFolder, filename)
        with open(downloadLocation, 'wb') as f:
            for chunk in response.iter_content(chunk_size=8192):
                f.write(chunk)
        logger.debug("Download complete")
        shutil.move(downloadLocation, cachedFileLocation)
        return cachedFileLocation
    except HTTPError as e:
        logger.error("Could not download DAT. Error : "+ str(e))
        return None
    

def resolveCacheFolder():
    cacheFolder = getCacheFolderPath()
    downloadFolder = getDownloadFolderPath()
    if os.path.exists(cacheFolder) is not True:
        logger.info("DATs cache folder not found. Creating " + cacheFolder)
        os.makedirs(cacheFolder)
    if os.path.exists(downloadFolder) is not True:
        logger.info("DATs download folder not found. Creating " + downloadFolder)
        os.makedirs(downloadFolder)


def extractDatToTemp(file):
    path = tempfile.mkdtemp()
    logger.info("Extracting DATs file to " + path)
    with zipfile.ZipFile(file, 'r') as zip_ref:
        zip_ref.extractall(path)
    logger.debug("Extraction complete")
    return path


def getDatVersionFromText(text):
    p = re.compile("avvdat-(\\d+).zip", re.IGNORECASE)
    return p.findall(str(text))[-1]
