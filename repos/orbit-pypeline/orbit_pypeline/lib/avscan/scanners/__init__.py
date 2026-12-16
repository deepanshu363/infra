#Http location for dat files
HTTP_DAT_UPDATE = 'av-dat-cache.orbit.corp.entsec.com'
DAT_NAI_URL_BASE= "https://update.nai.com/products/commonupdater/current/vscandat1000/dat/0000/"

#Map for dats temp directory for each os
DAT_CACHE_PATHS = {
    "Windows" : "C:\\Temp\\Dats",
    "Linux" : "/tmp/dats",
    "Darwin" : "/tmp/dats"
}
#Map for avscan binaries for each os
AV_BIN_PATH = {
    "Windows" : "C:\\Tools\\cls\\scan.exe",
    "Linux" : "/opt/apps/uvscan/uvscan",
    "Darwin" : "/opt/apps/uvscan/uvscanv"
}

#Map for avscan logs for each os
AV_LOG_PATH = {
    "Windows" : "C:\\Temp\\av_scan_{JOB_ID}.log",
    "Linux" : "/tmp/av_scan_{JOB_ID}.log",
    "Darwin" : "/tmp/av_scan_{JOB_ID}.log"
}

#Map for avscan flags for each os
AV_SCAN_FLAGS = {
    "Windows" : "/AFC 512 /UNZIP /SUB /WINMEM /ALL /REPORT {LOGFILE} /DRIVER {DATFILE}",
    "Linux" : "--afc 1024 --summary --recursive --unzip --dat {DATFILE} > {LOGFILE}",
    "Darwin" : "--afc 512 --summary --recursive --unzip --engine /Library/Frameworks --dat {DATFILE} > {LOGFILE}"
}
#1 day in seconds for maximum dat file age in cache
DAT_MAX_AGE = 86400
