from orbit_pypeline.lib.avscan.scanners import scan_workspace
import pytest
from tests import helpers


def test_scan_workspace_failed(monkeypatch, mocker):
    monkeypatch.setenv('BUILD_RECORD_ID', "123")
    set_avscan_status = mocker.patch(
        'orbit_pypeline.lib.radar.build.set_avscan_status.main'
    )

    scan_location = mocker.patch(
        'orbit_pypeline.lib.avscan.scanners.scan_location.run',
        return_value={"ExitCode": 20,"HaveDetection": False,"DATVersion": "1234"}
    )

    set_antivirus_dat_ver = mocker.patch(
        'orbit_pypeline.lib.radar.build.set_antivirus_dat_ver.main'
    )

    release_node = mocker.patch(
        'orbit_pypeline.lib.nps.release_node.main'
    )

    set_build_log = mocker.patch(
        'orbit_pypeline.lib.radar.build.set_build_log.main'
    )

    with pytest.raises(RuntimeError) as err_msg:
        scan_workspace.main({
            "nodeId":2,
            "workspace":"/test/workspace",
            "logLocation":"/test/avscan.log",
            "keepFailedNode": False,
            "jobGuid": "1234-1234-1234-1234",
        })
    assert "AV scan returned non-zero exit code! Please check the avscan log for more information!" in str(err_msg)


    set_avscan_status.assert_has_calls(
        [mocker.call({"NodeId": 2, "Status": "In Progress"}),
         mocker.call({"NodeId": 2, "Status": "Failed"})])

    set_antivirus_dat_ver.assert_called_once_with({"NodeId": 2, "AntiVirusDatVer": "1234"})

    scan_location.assert_called_once_with(["/test/workspace"], "/test/avscan.log")

    set_build_log.assert_called_once_with({"BuildRecordId": "123", "Messages": [{"Level": "Error", "Type": "Avscan",
    "Message": "AV scan returned non-zero exit code! Please check the avscan log for more information!", "Stage": "downstream", "Service": "Orbit-avscan"}]})

    release_node.assert_called_once_with({'job_guid': '1234-1234-1234-1234'})

def test_scan_workspace_failed_keep_node(monkeypatch, mocker):
    monkeypatch.setenv('BUILD_RECORD_ID', "123")
    set_avscan_status = mocker.patch(
        'orbit_pypeline.lib.radar.build.set_avscan_status.main'
    )

    scan_location = mocker.patch(
        'orbit_pypeline.lib.avscan.scanners.scan_location.run',
        return_value={"ExitCode": 20,"HaveDetection": False,"DATVersion": "1234"}
    )

    set_antivirus_dat_ver = mocker.patch(
        'orbit_pypeline.lib.radar.build.set_antivirus_dat_ver.main'
    )

    power_off = mocker.patch(
       'orbit_pypeline.lib.common.machine.power_off'
    )

    set_build_log = mocker.patch(
        'orbit_pypeline.lib.radar.build.set_build_log.main'
    )

    with pytest.raises(RuntimeError) as err_msg:
        scan_workspace.main({"nodeId":2,"workspace":"/test/workspace","logLocation":"/test/avscan.log", "keepFailedNode": True})
    assert "AV scan returned non-zero exit code! Please check the avscan log for more information!" in str(err_msg)


    set_avscan_status.assert_has_calls(
        [mocker.call({"NodeId": 2, "Status": "In Progress"}),
         mocker.call({"NodeId": 2, "Status": "Failed"})])

    set_antivirus_dat_ver.assert_called_once_with({"NodeId": 2, "AntiVirusDatVer": "1234"})

    scan_location.assert_called_once_with(["/test/workspace"], "/test/avscan.log")

    set_build_log.assert_called_once_with({"BuildRecordId": "123", "Messages": [{"Level": "Error", "Type": "Avscan",
    "Message": "AV scan returned non-zero exit code! Please check the avscan log for more information!", "Stage": "downstream", "Service": "Orbit-avscan"}]})

    power_off.assert_called_once()

def test_scan_workspace_success(monkeypatch, mocker):
    set_avscan_status = mocker.patch(
        'orbit_pypeline.lib.radar.build.set_avscan_status.main'
    )

    scan_location = mocker.patch(
        'orbit_pypeline.lib.avscan.scanners.scan_location.run',
        return_value={"ExitCode": 0,"HaveDetection": False,"DATVersion": "1234"}
    )
    set_antivirus_dat_ver = mocker.patch(
        'orbit_pypeline.lib.radar.build.set_antivirus_dat_ver.main'
    )

    scan_workspace.main({"nodeId":2,"workspace":"/test/workspace","logLocation":"/test/avscan.log"})


    set_avscan_status.assert_has_calls(
        [mocker.call({"NodeId": 2, "Status": "In Progress"}),
         mocker.call({"NodeId": 2, "Status": "Successful"})])

    set_antivirus_dat_ver.assert_called_once_with({"NodeId": 2, "AntiVirusDatVer": "1234"})

    scan_location.assert_called_once_with(["/test/workspace"], "/test/avscan.log")


def test_scan_workspace_positive(monkeypatch, mocker):
    monkeypatch.setenv('BUILD_RECORD_ID', "123")
    set_avscan_status = mocker.patch(
        'orbit_pypeline.lib.radar.build.set_avscan_status.main'
    )

    scan_location = mocker.patch(
        'orbit_pypeline.lib.avscan.scanners.scan_location.run',
        return_value={"ExitCode": 20,"HaveDetection": True,"DATVersion": "1234"}
    )

    power_off = mocker.patch(
        'orbit_pypeline.lib.common.machine.power_off'
    )

    set_antivirus_dat_ver = mocker.patch(
        'orbit_pypeline.lib.radar.build.set_antivirus_dat_ver.main'
    )

    set_build_log = mocker.patch(
        'orbit_pypeline.lib.radar.build.set_build_log.main'
    )
    with pytest.raises(RuntimeError) as err_msg:
        scan_workspace.main({"nodeId":2,"workspace":"/test/workspace","logLocation":"/test/avscan.log"})
    assert "AV scan found a potential threat! Please check the avscan log for more information!" in str(err_msg)


    set_avscan_status.assert_has_calls(
        [mocker.call({"NodeId": 2, "Status": "In Progress"}),
         mocker.call({"NodeId": 2, "Status": "Positive"})])

    set_antivirus_dat_ver.assert_called_once_with({"NodeId": 2, "AntiVirusDatVer": "1234"})

    scan_location.assert_called_once_with(["/test/workspace"], "/test/avscan.log")

    set_build_log.assert_called_once_with({"BuildRecordId": "123", "Messages": [{"Level": "Error", "Type": "Avscan",
    "Message": "AV scan found a potential threat! Please check the avscan log for more information!", "Stage": "downstream", "Service": "Orbit-avscan"}]})

    power_off.assert_called_once()

def test_scan_workspace_upload(monkeypatch, mocker):
    set_avscan_status = mocker.patch(
        'orbit_pypeline.lib.radar.build.set_avscan_status.main'
    )

    scan_location = mocker.patch(
        'orbit_pypeline.lib.avscan.scanners.scan_location.run',
        return_value={"ExitCode": 0,"HaveDetection": False,"DATVersion": "1234"}
    )
    set_antivirus_dat_ver = mocker.patch(
        'orbit_pypeline.lib.radar.build.set_antivirus_dat_ver.main'
    )

    artifactoryRequest = mocker.patch(
        'orbit_pypeline.lib.artifactory.artifactory_request.upload'
    )

    osPathExists = mocker.patch(
        'os.path.exists',
        return_value=True
    )

    scan_workspace.main({"nodeId":2,"workspace":"/test/workspace","logLocation":"/test/avscan.log","artifactoryRepository":"http://testurl"})


    set_avscan_status.assert_has_calls(
        [mocker.call({"NodeId": 2, "Status": "In Progress"}),
         mocker.call({"NodeId": 2, "Status": "Successful"})])

    set_antivirus_dat_ver.assert_called_once_with({"NodeId": 2, "AntiVirusDatVer": "1234"})
    artifactoryRequest.assert_called_once_with("http://testurl","/test/avscan.log")
    osPathExists.assert_called_once_with("/test/avscan.log")
    scan_location.assert_called_once_with(["/test/workspace"], "/test/avscan.log")

def test_scan_workspace_success(monkeypatch, mocker):
    set_avscan_status = mocker.patch(
        'orbit_pypeline.lib.radar.build.set_avscan_status.main'
    )

    scan_location = mocker.patch(
        'orbit_pypeline.lib.avscan.scanners.scan_location.run',
        return_value={"ExitCode": 0,"HaveDetection": False,"DATVersion": "1234"}
    )
    set_antivirus_dat_ver = mocker.patch(
        'orbit_pypeline.lib.radar.build.set_antivirus_dat_ver.main'
    )

    scan_workspace.main({"nodeId":2,"workspace":"/test/workspace","logLocation":"/test/avscan.log"})


    set_avscan_status.assert_has_calls(
        [mocker.call({"NodeId": 2, "Status": "In Progress"}),
         mocker.call({"NodeId": 2, "Status": "Successful"})])

    set_antivirus_dat_ver.assert_called_once_with({"NodeId": 2, "AntiVirusDatVer": "1234"})

    scan_location.assert_called_once_with(["/test/workspace"], "/test/avscan.log")

def test_scan_workspace_with_jobId(monkeypatch, mocker):
    set_avscan_status = mocker.patch(
        'orbit_pypeline.lib.radar.build.set_avscan_status.main'
    )

    scan_location = mocker.patch(
        'orbit_pypeline.lib.avscan.scanners.scan_location.run',
        return_value={"ExitCode": 0,"HaveDetection": False,"DATVersion": "1234"}
    )
    set_antivirus_dat_ver = mocker.patch(
        'orbit_pypeline.lib.radar.build.set_antivirus_dat_ver.main'
    )
    release_node = mocker.patch(
        'orbit_pypeline.lib.nps.release_node.main'
    )
    scan_workspace.main({"nodeId":2,"workspace":"/test/workspace","logLocation":"/test/avscan.log", "jobGuid": "jobGuidTest"})


    set_avscan_status.assert_has_calls(
        [mocker.call({"NodeId": 2, "Status": "In Progress"}),
         mocker.call({"NodeId": 2, "Status": "Successful"})])

    set_antivirus_dat_ver.assert_called_once_with({"NodeId": 2, "AntiVirusDatVer": "1234"})
    scan_location.assert_called_once_with(["/test/workspace"], "/test/avscan.log")
    release_node.assert_called_once_with({"job_guid": "jobGuidTest"})


def test_scan_workspace_callback(mocker):
    helpers.assert_callback(
        mocker,
        scan_workspace,
        'orbit_pypeline.lib.avscan.scanners.scan_workspace.main',
        [
            'scan_workspace',
            '-i', '123',
            '-w', 'test/test',
            '-o', 'test/avscan.log',
            '-j', '1234',
            '-a', 'http://exampleurl',
        ],
        {
            'nodeId': 123,
            'workspace': "test/test",
            'logLocation': "test/avscan.log",
            'jobGuid': "1234",
            "artifactoryRepository": "http://exampleurl",
            "keepFailedNode": False
        }
    )
