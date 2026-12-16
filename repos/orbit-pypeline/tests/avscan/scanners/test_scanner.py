from orbit_pypeline.lib.avscan.scanners.scanner import getAvBinLocation, getAvscanFlags, \
    locationsExist, executeScan, haveDetection
import os

def test_get_av_bin_location_from_env(monkeypatch, mocker):
    # Using environment variable
    system = mocker.patch(
        'platform.system',
        return_value="Linux"
    )

    monkeypatch.setenv('AVSCAN_BIN_LOCATION', '/dummy_location/avscan')
    assert getAvBinLocation() == '/dummy_location/avscan'

    system.assert_called_once()

def test_get_av_bin_location_default(monkeypatch, mocker):
    # Using environment variable
    system = mocker.patch(
        'platform.system',
        return_value="Linux"
    )
    if (os.getenv('AVSCAN_BIN_LOCATION') is not None):
        monkeypatch.delenv('AVSCAN_BIN_LOCATION')
    assert getAvBinLocation() == '/opt/apps/uvscan/uvscan'
    system.assert_called_once()

def test_get_avscan_flags_from_env(monkeypatch, mocker):
    system = mocker.patch(
        'platform.system',
        return_value="Linux"
    )
    # Using environment variable
    monkeypatch.setenv('AVSCAN_FLAGS', '-f -d')
    assert getAvscanFlags() == '-f -d'

    system.assert_called_once()

def test_get_avscan_flags_default(monkeypatch, mocker):
    # Using environment variable
    system = mocker.patch(
        'platform.system',
        return_value="Linux"
    )
    if (os.getenv('AVSCAN_FLAGS') is not None):
        monkeypatch.delenv('AVSCAN_FLAGS')
    assert getAvscanFlags() == '--afc 1024 --summary --recursive --unzip --dat {DATFILE} > {LOGFILE}'
    system.assert_called_once()

def test_locations_not_exist(monkeypatch, mocker):
    # Using environment variable
    pathExists = mocker.patch(
        'os.path.exists',
        return_value=False
    )
    assert locationsExist(["DoesNotExist"]) == False
    pathExists.assert_called_once_with("DoesNotExist")

def test_locations_exist(monkeypatch, mocker):
    # Using environment variable
    pathExists = mocker.patch(
        'os.path.exists',
        return_value=True
    )
    assert locationsExist(["LocationExists"]) == True
    pathExists.assert_called_once_with("LocationExists")


def test_execute_scan(monkeypatch, mocker):
    resolveDat = mocker.patch(
        'orbit_pypeline.lib.avscan.scanners.datManager.resolveDat',
        return_value={"DATLocation": "/tmp/dats", "DATVersion": "1234"}
    )

    deleteDat = mocker.patch(
        'orbit_pypeline.lib.avscan.scanners.datManager.deleteOutdatedDats',
        return_value=True
    )

    getAvscanFlags = mocker.patch(
        'orbit_pypeline.lib.avscan.scanners.scanner.getAvscanFlags',
        return_value="-f -d"
    )

    getAvBinLocation = mocker.patch(
        'orbit_pypeline.lib.avscan.scanners.scanner.getAvBinLocation',
        return_value="/var/avscan"
    )

    haveDetection = mocker.patch(
        'orbit_pypeline.lib.avscan.scanners.scanner.haveDetection',
        return_value=False
    )

    mock_process = mocker.MagicMock()
    getAvscanFlags = mocker.patch(
        'subprocess.run',
        return_value=mock_process
    )
    rmtree = mocker.patch(
        'shutil.rmtree'
    )
    mock_process.returncode = 0

    assert executeScan({"location1", "location2"}, "file.log") == {"ExitCode": 0,"HaveDetection": False,"DATVersion": "1234", "logFile" : "file.log"}

    resolveDat.assert_called_once()
    deleteDat.assert_called_once()
    getAvscanFlags.assert_called_once()
    getAvBinLocation.assert_called_once()
    rmtree.assert_called_once_with("/tmp/dats")
    haveDetection.assert_called_once_with("file.log")



def test_have_detection_clean(monkeypatch, mocker):
    fileMock = mocker.MagicMock()
    openMock = mocker.patch('builtins.open', return_value=fileMock)
    fileMock.read = mockLogFileNoDetection
    pathExists = mocker.patch(
        'os.path.exists',
        return_value=True
    )
    assert haveDetection("/var/file.log") is False

    openMock.assert_called_once_with("/var/file.log", "r")
    pathExists.assert_called_once_with("/var/file.log")

def test_have_detection_infected(monkeypatch, mocker):
    fileMock = mocker.MagicMock()
    openMock = mocker.patch('builtins.open', return_value=fileMock)
    fileMock.read = mockLogFileDetection
    pathExists = mocker.patch(
        'os.path.exists',
        return_value=True
    )
    assert haveDetection("/var/file.log") is True

    openMock.assert_called_once_with("/var/file.log", "r")
    pathExists.assert_called_once_with("/var/file.log")

def test_have_detection_no_file(monkeypatch, mocker):
    pathExists = mocker.patch(
        'os.path.exists',
        return_value=False
    )
    assert haveDetection("/var/file.log") is False

    pathExists.assert_called_once_with("/var/file.log")

def mockLogFileNoDetection():
    return '''McAfee VirusScan Command Line for Linux64 Version: 6.1.5.312
Copyright (C) 2020 McAfee, Inc.
(408) 988-3832 LICENSED COPY - July 26 2022

AV Engine version: 6200.9189 for Linux64.
Dat set version: 99999 created Oct 11 2022
Scanning for 0 viruses, trojans and variants.

Summary Report on /home/jenkins/agent/workspace
File(s)
        Total files:...................     4040
        Clean:.........................     4040
        Not Scanned:...................     0
        Possibly Infected:.............     0


Time: 00:00:02
'''

def mockLogFileDetection():
    return '''McAfee VirusScan Command Line for Linux64 Version: 6.1.5.312
Copyright (C) 2020 McAfee, Inc.
(408) 988-3832 LICENSED COPY - July 26 2022

AV Engine version: 6200.9189 for Linux64.
Dat set version: 99999 created Oct 11 2022
Scanning for 0 viruses, trojans and variants.

/home/jenkins/agent/workspace/samples/dummy.pdf [MD5:883422943c87f03b7d659abcfb6736d6] ... Found the EngineDummyTest trojan !!!
/home/jenkins/agent/workspace/samples/dummy.txt [MD5:b963a61e0650342a9685fdd187a189f4] ... Found the EngineDummyTest trojan !!!


Summary Report on /home/jenkins/agent/workspace
File(s)
        Total files:...................     4040
        Clean:.........................     4038
        Not Scanned:...................     0
        Possibly Infected:.............     2


Time: 00:00:02
'''
