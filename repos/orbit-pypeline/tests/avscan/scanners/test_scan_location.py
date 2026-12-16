from orbit_pypeline.lib.avscan.scanners import scan_location
import pytest
from tests import helpers
import logging

def test_scan_location_error(monkeypatch, mocker):
    locationsExist = mocker.patch(
        'orbit_pypeline.lib.avscan.scanners.scanner.locationsExist',
        return_value=False
    )

    with pytest.raises(ValueError) as err_msg:
        scan_location.run(["location1", "location2"], "/var/avscan.log")
    assert "One or more of the specified locations don't exist." in str(err_msg)

    locationsExist.assert_called_once_with(["location1", "location2"])


def test_scan_success(monkeypatch, mocker):
    locationsExist = mocker.patch(
        'orbit_pypeline.lib.avscan.scanners.scanner.locationsExist',
        return_value=True
    )

    executeScan = mocker.patch(
        'orbit_pypeline.lib.avscan.scanners.scanner.executeScan',
        return_value={"ExitCode": 0,"HaveDetection": False,"DATVersion": "1234"}
    )

    assert scan_location.run(["location1", "location2"],"/var/avscan.log") == {"ExitCode": 0,"HaveDetection": False,"DATVersion": "1234"}

    locationsExist.assert_called_once_with(["location1", "location2"])
    executeScan.assert_called_once_with(["location1", "location2"], "/var/avscan.log")

def test_main_success(monkeypatch, mocker):
    run = mocker.patch(
        'orbit_pypeline.lib.avscan.scanners.scan_location.run',
        return_value={"ExitCode": 0,"HaveDetection": False,"DATVersion": "1234"}
    )

    scan_location.main({"locations":["/test/location"],"logLocation":"test/avscan.log"})

    run.assert_called_once_with(["/test/location"], "test/avscan.log")

def test_main_detection(monkeypatch, mocker):
    run = mocker.patch(
        'orbit_pypeline.lib.avscan.scanners.scan_location.run',
        return_value={"ExitCode": 2,"HaveDetection": True,"DATVersion": "1234"}
    )
    logger = logging.getLogger('orbit-pypeline')
    mock_fatal = mocker.patch.object(logger, 'fatal')
    with pytest.raises(SystemExit):
        scan_location.main({"locations":["/test/location"],"logLocation":"test/avscan.log"})
    mock_fatal.assert_called_once_with('AV scan found a potential threat! Please check the avscan log for more information!')

    run.assert_called_once_with(["/test/location"], "test/avscan.log")

def test_main_failed(monkeypatch, mocker):
    run = mocker.patch(
        'orbit_pypeline.lib.avscan.scanners.scan_location.run',
        return_value={"ExitCode": 20,"HaveDetection": False,"DATVersion": "1234"}
    )

    with pytest.raises(RuntimeError) as err_msg:
        scan_location.main({"locations":["/test/location"],"logLocation":"test/avscan.log"})
    assert "AV scan returned non-zero exit code! Please check the avscan log for more information!" in str(err_msg)


    run.assert_called_once_with(["/test/location"], "test/avscan.log")


def test_scan_locations_callback(mocker):
    helpers.assert_callback(
        mocker,
        scan_location,
        'orbit_pypeline.lib.avscan.scanners.scan_location.main',
        [
            'scan_location',
            '-l', 'test/test',
            '-o', 'test/avscan.log'
        ],
        {
            'locations': ["test/test"],
            'logLocation': "test/avscan.log"
        }
    )
