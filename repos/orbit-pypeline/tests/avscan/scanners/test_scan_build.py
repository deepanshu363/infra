from orbit_pypeline.lib.avscan.scanners import scan_build
from orbit_pypeline.lib.avscan.scanners.exceptions import AVScanError
from requests.exceptions import HTTPError
import pytest
from unittest.mock import patch, mock_open, Mock
import os
import hashlib
from tests import helpers


def test_scan_build_failed(monkeypatch, mocker, mock_get_artifacts, mock_download, mock_compute_sha256, mock_set_antivirus_dat_ver, mock_set_build_log, mock_set_avscan_status):
    monkeypatch.setenv('BUILD_RECORD_ID', "123")
    monkeypatch.setenv('AWS_BATCH_JOB_ID', "sample-batch-id")
    mock_get_artifacts.return_value = {
            "ArtifactoryInstanceId": 3,
            "ArtifactoryInstanceName": "TRELLIX_PROD",
            "ArtifactoryInstanceUrl": "https://artifactory.trellix.com/artifactory",
            "ArtifactoryCredentialId": "test",
            "Root": "isecg-test-appbuild-local/Signing_1.0.0/b1721/",
            "Url": "https://artifactory.trellix.com/artifactory/isecg-test-appbuild-local/Signing_1.0.0/b1721/",
            "Artifacts": [
                {
                    "Id": 2,
                    "Path": "test_1.exe",
                    "Checksum": "8d724712226275c86ba84b703647456c988dc8d10e34a265f17a91b2fa19556d"
                }
            ]
        }
    scan_location = mocker.patch(
        'orbit_pypeline.lib.avscan.scanners.scan_location.run',
        return_value={"ExitCode": 20,"HaveDetection": False,"DATVersion": "1234"}
    )
    mock_compute_sha256.return_value='8d724712226275c86ba84b703647456c988dc8d10e34a265f17a91b2fa19556d'
    mocker.patch('platform.system',return_value='Linux')

    getenv = mocker.patch(
            'orbit_pypeline.lib.common.env.getenv',
            return_value='prod'
        )

    artifactory_credentials = mocker.patch(
        'orbit_pypeline.lib.artifactory.artifactory_credentials.get',
        return_value={"Test": ("username", "password")}
    )

    with pytest.raises(Exception) as err_msg:
        scan_build.main({
            "buildRecordId":2,
            "productId": 2,
        })
    assert "AV scan returned non-zero exit code! Please check the avscan log for more information!" in str(err_msg)

    mock_get_artifacts.assert_called_once_with({'buildRecordId': 2, 'productId': 2})
    mock_set_avscan_status.assert_has_calls(
        [
            mocker.call({"BuildRecordId": 2, "Status": "In Progress"}),
            mocker.call({"BuildRecordId": 2, "Status": "Failed", "Error": "AV scan returned non-zero exit code! Please check the avscan log for more information!"})
        ])
    mock_set_antivirus_dat_ver.assert_called_once_with({"BuildRecordId": 2, "Version": "1234"})
    scan_location.assert_called_once_with([os.path.abspath('build_artifacts')], "/tmp/av_scan_sample-batch-id.log")
    mock_set_build_log.assert_called_once_with({"BuildRecordId": 2, "Messages": [{"Level": "Error", "Type": "Avscan",
    "Message": "AV scan returned non-zero exit code! Please check the avscan log for more information!", "Stage": "downstream", "Service": "Orbit-avscan"}]})
    artifactory_credentials.assert_called_once_with(f"prod/2/test", "TRELLIX_PROD")
    getenv.assert_called_once()


def test_checksum_does_not_match(monkeypatch, mocker, mock_get_artifacts, mock_download, mock_compute_sha256, mock_set_antivirus_dat_ver, mock_set_build_log, mock_set_avscan_status):
    monkeypatch.setenv('BUILD_RECORD_ID', "123")
    monkeypatch.setenv('AWS_BATCH_JOB_ID', "sample-batch-id")
    mock_get_artifacts.return_value = {
            "ArtifactoryInstanceId": 3,
            "ArtifactoryInstanceName": "TRELLIX_PROD",
            "ArtifactoryInstanceUrl": "https://artifactory.trellix.com/artifactory",
            "ArtifactoryCredentialId": "test",
            "Root": "isecg-test-appbuild-local/Signing_1.0.0/b1721/",
            "Url": "https://artifactory.trellix.com/artifactory/isecg-test-appbuild-local/Signing_1.0.0/b1721/",
            "Artifacts": [
                {
                    "Id": 2,
                    "Path": "test_1.exe",
                    "Checksum": "8d724712226275c86ba84b703647456c988dc8d10e34a265f17a91b2fa19556d"
                }
            ]
        }
    scan_location = mocker.patch(
        'orbit_pypeline.lib.avscan.scanners.scan_location.run',
        return_value={"ExitCode": 20,"HaveDetection": False,"DATVersion": "1234"}
    )
    mock_compute_sha256.return_value='will-not-match'
    mocker.patch('platform.system',return_value='Linux')

    getenv = mocker.patch(
            'orbit_pypeline.lib.common.env.getenv',
            return_value='prod'
        )

    artifactory_credentials = mocker.patch(
        'orbit_pypeline.lib.artifactory.artifactory_credentials.get',
        return_value={"Test": ("username", "password")}
    )

    with pytest.raises(Exception) as err_msg:
        scan_build.main({
            "buildRecordId":2,
            "productId": 2
        })
    assert "Checksums for test_1.exe do not match! Failing AV Scan Process" in str(err_msg)

    mock_get_artifacts.assert_called_once_with({'buildRecordId': 2, 'productId': 2})
    mock_set_avscan_status.assert_has_calls(
        [
            mocker.call({"BuildRecordId": 2, "Status": "Failed", "Error": "Checksums for test_1.exe do not match! Failing AV Scan Process"})
        ])
    mock_set_build_log.assert_called_once_with({"BuildRecordId": 2, "Messages": [{"Level": "Error", "Type": "Avscan",
    "Message": "Checksums for test_1.exe do not match! Failing AV Scan Process", "Stage": "downstream", "Service": "Orbit-avscan"}]})
    artifactory_credentials.assert_called_once_with(f"prod/2/test", "TRELLIX_PROD")
    getenv.assert_called_once()


def test_build_has_no_artifacts(monkeypatch, mocker, mock_get_artifacts, mock_download, mock_compute_sha256, mock_set_antivirus_dat_ver, mock_set_build_log, mock_set_avscan_status):
    monkeypatch.setenv('BUILD_RECORD_ID', "123")
    monkeypatch.setenv('AWS_BATCH_JOB_ID', "sample-batch-id")
    mock_response = Mock()
    mock_response.status_code = 404
    mock_get_artifacts.side_effect = HTTPError(response=mock_response)
    mocker.patch('platform.system',return_value='Linux')
    getenv = mocker.patch(
        'orbit_pypeline.lib.common.env.getenv',
        return_value='prod'
    )

  
    scan_build.main({
        "buildRecordId":2,
        "productId": 2,
    })

    mock_get_artifacts.assert_called_once_with({'buildRecordId': 2, 'productId': 2})
    mock_set_avscan_status.assert_has_calls(
        [
            mocker.call({"BuildRecordId": 2, "Status": "Successful"})
        ])
    getenv.assert_called_once()


def test_artifact_not_found(monkeypatch, mocker, mock_get_artifacts, mock_download, mock_compute_sha256, mock_set_antivirus_dat_ver, mock_set_build_log, mock_set_avscan_status):
    monkeypatch.setenv('BUILD_RECORD_ID', "123")
    monkeypatch.setenv('AWS_BATCH_JOB_ID', "sample-batch-id")
    mock_get_artifacts.return_value = {
            "ArtifactoryInstanceId": 3,
            "ArtifactoryInstanceName": "TRELLIX_PROD",
            "ArtifactoryInstanceUrl": "https://artifactory.trellix.com/artifactory",
            "ArtifactoryCredentialId": "test",
            "Root": "isecg-test-appbuild-local/Signing_1.0.0/b1721/",
            "Url": "https://artifactory.trellix.com/artifactory/isecg-test-appbuild-local/Signing_1.0.0/b1721/",
            "Artifacts": [
                {
                    "Id": 2,
                    "Path": "test_1.exe",
                    "Checksum": "8d724712226275c86ba84b703647456c988dc8d10e34a265f17a91b2fa19556d"
                }
            ]
        }
    mock_download.side_effect = AVScanError(build_record_id='2', message="Could not find Artifact test_1.exe! Failing AV Scan Process")
    mock_compute_sha256.return_value='8d724712226275c86ba84b703647456c988dc8d10e34a265f17a91b2fa19556d'
    mocker.patch('platform.system',return_value='Linux')

    getenv = mocker.patch(
        'orbit_pypeline.lib.common.env.getenv',
        return_value='prod'
    )

    artifactory_credentials = mocker.patch(
        'orbit_pypeline.lib.artifactory.artifactory_credentials.get',
        return_value={"Test": ("username", "password")}
    )

    with pytest.raises(Exception) as err_msg:
        scan_build.main({
            "buildRecordId":2,
            "productId": 2,
        })
    assert "Could not find Artifact test_1.exe! Failing AV Scan Process" in str(err_msg)

    mock_get_artifacts.assert_called_once_with({'buildRecordId': 2, 'productId': 2})
    mock_set_avscan_status.assert_has_calls(
        [
            mocker.call({"BuildRecordId": 2, "Status": "Failed", "Error": "Could not find Artifact test_1.exe! Failing AV Scan Process"})
        ])
    mock_set_build_log.assert_called_once_with({"BuildRecordId": 2, "Messages": [{"Level": "Error", "Type": "Avscan",
    "Message": "Could not find Artifact test_1.exe! Failing AV Scan Process", "Stage": "downstream", "Service": "Orbit-avscan"}]})
    artifactory_credentials.assert_called_once_with(f"prod/2/test", "TRELLIX_PROD")
    getenv.assert_called_once()



def test_scan_build_positive(monkeypatch, mocker, mock_get_artifacts, mock_download, mock_compute_sha256, mock_set_antivirus_dat_ver, mock_set_build_log, mock_set_avscan_status):
    monkeypatch.setenv('BUILD_RECORD_ID', "123")
    monkeypatch.setenv('AWS_BATCH_JOB_ID', "sample-batch-id")
    mock_get_artifacts.return_value = {
        "ArtifactoryInstanceId": 3,
        "ArtifactoryInstanceName": "TRELLIX_PROD",
        "ArtifactoryInstanceUrl": "https://artifactory.trellix.com/artifactory",
        "ArtifactoryCredentialId": "test",
        "Root": "isecg-test-appbuild-local/Signing_1.0.0/b1721/",
        "Url": "https://artifactory.trellix.com/artifactory/isecg-test-appbuild-local/Signing_1.0.0/b1721/",
        "Artifacts": [
            {
                "Id": 2,
                "Path": "test_1.exe",
                "Checksum": "8d724712226275c86ba84b703647456c988dc8d10e34a265f17a91b2fa19556d"
            }
        ]
    }
    mock_compute_sha256.return_value = "8d724712226275c86ba84b703647456c988dc8d10e34a265f17a91b2fa19556d"
    scan_location = mocker.patch(
        'orbit_pypeline.lib.avscan.scanners.scan_location.run',
        return_value={"ExitCode": 20,"HaveDetection": True,"DATVersion": "1234"}
    )
    mocker.patch('platform.system',return_value='Linux')
    getenv = mocker.patch(
        'orbit_pypeline.lib.common.env.getenv',
        return_value='prod'
    )

    artifactory_credentials = mocker.patch(
        'orbit_pypeline.lib.artifactory.artifactory_credentials.get',
        return_value={"Test": ("username", "password")}
    )
    with pytest.raises(AVScanError) as err_msg:
        scan_build.main({"buildRecordId":2, 'productId': 2})
    assert "AV scan found a potential threat! Please check the avscan log for more information!" in str(err_msg)
    mock_get_artifacts.assert_called_once_with({'buildRecordId': 2, 'productId': 2})
    mock_set_avscan_status.assert_has_calls(
        [mocker.call({"BuildRecordId": 2, "Status": "In Progress"}),
         mocker.call({"BuildRecordId": 2, "Status": "Positive", "Error": "AV scan found a potential threat! Please check the avscan log for more information!"})])
    mock_set_antivirus_dat_ver.assert_called_once_with({"BuildRecordId": 2, "Version": "1234"})
    scan_location.assert_called_once_with([os.path.abspath('build_artifacts')], "/tmp/av_scan_sample-batch-id.log")
    mock_set_build_log.assert_called_once_with({"BuildRecordId": 2, "Messages": [{"Level": "Error", "Type": "Avscan",
    "Message": "AV scan found a potential threat! Please check the avscan log for more information!", "Stage": "downstream", "Service": "Orbit-avscan"}]})
    artifactory_credentials.assert_called_once_with(f"prod/2/test", "TRELLIX_PROD")
    getenv.assert_called_once()
    mock_compute_sha256.assert_called_once()



def test_scan_build_upload(monkeypatch, mocker, mock_get_artifacts, mock_download, mock_compute_sha256, mock_set_antivirus_dat_ver, mock_set_build_log, mock_set_avscan_status):
    monkeypatch.setenv('AWS_BATCH_JOB_ID', "sample-batch-id")
    mock_get_artifacts.return_value = {
        "ArtifactoryInstanceId": 3,
        "ArtifactoryInstanceName": "TRELLIX_PROD",
        "ArtifactoryInstanceUrl": "https://artifactory.trellix.com/artifactory",
        "ArtifactoryCredentialId": "test",
        "Root": "isecg-test-appbuild-local/Signing_1.0.0/b1721/",
        "Url": "https://artifactory.trellix.com/artifactory/isecg-test-appbuild-local/Signing_1.0.0/b1721/",
        "Artifacts": [
            {
                "Id": 2,
                "Path": "test_1.exe",
                "Checksum": "8d724712226275c86ba84b703647456c988dc8d10e34a265f17a91b2fa19556d"
            }
        ]
    }
    scan_location = mocker.patch(
        'orbit_pypeline.lib.avscan.scanners.scan_location.run',
        return_value={"ExitCode": 0,"HaveDetection": False,"DATVersion": "1234"}
    )
    artifactoryRequest = mocker.patch(
        'orbit_pypeline.lib.artifactory.artifactory_request.upload'
    )
    mock_compute_sha256.return_value = "8d724712226275c86ba84b703647456c988dc8d10e34a265f17a91b2fa19556d"
    osPathExists = mocker.patch('os.path.exists',return_value=True)
    mocker.patch('platform.system',return_value='Linux')
    getenv = mocker.patch(
        'orbit_pypeline.lib.common.env.getenv',
        return_value='prod'
    )

    artifactory_credentials = mocker.patch(
        'orbit_pypeline.lib.artifactory.artifactory_credentials.get',
        return_value={"Test": ("username", "password")}
    )
    scan_build.main({"buildRecordId":2, 'productId': 2})

    mock_get_artifacts.assert_called_once_with({'buildRecordId': 2, 'productId': 2})
    mock_set_avscan_status.assert_has_calls(
        [mocker.call({"BuildRecordId": 2, "Status": "In Progress"}),
         mocker.call({"BuildRecordId": 2, "Status": "Successful"})])

    mock_set_antivirus_dat_ver.assert_called_once_with({"BuildRecordId": 2, "Version": "1234"})
    osPathExists.assert_has_calls(
        [
            mocker.call("build_artifacts"),
        ]
    )
    scan_location.assert_called_once_with([os.path.abspath('build_artifacts')], "/tmp/av_scan_sample-batch-id.log")
    artifactory_credentials.assert_called_once_with(f"prod/2/test", "TRELLIX_PROD")
    getenv.assert_called_once()
    mock_compute_sha256.assert_called_once()


def test_scan_build_success(monkeypatch, mocker, mock_get_artifacts, mock_download, mock_compute_sha256, mock_set_antivirus_dat_ver, mock_set_build_log, mock_set_avscan_status):
    monkeypatch.setenv('AWS_BATCH_JOB_ID', "sample-batch-id")
    mock_get_artifacts.return_value = {
        "ArtifactoryInstanceId": 3,
        "ArtifactoryInstanceName": "TRELLIX_PROD",
        "ArtifactoryInstanceUrl": "https://artifactory.trellix.com/artifactory",
        "ArtifactoryCredentialId": "test",
        "Root": "isecg-test-appbuild-local/Signing_1.0.0/b1721/",
        "Url": "https://artifactory.trellix.com/artifactory/isecg-test-appbuild-local/Signing_1.0.0/b1721/",
        "Artifacts": [
            {
                "Id": 2,
                "Path": "test_1.exe",
                "Checksum": "8d724712226275c86ba84b703647456c988dc8d10e34a265f17a91b2fa19556d"
            }
        ]
    }
    mock_compute_sha256.return_value = "8d724712226275c86ba84b703647456c988dc8d10e34a265f17a91b2fa19556d"
    scan_location = mocker.patch(
        'orbit_pypeline.lib.avscan.scanners.scan_location.run',
        return_value={"ExitCode": 0,"HaveDetection": False,"DATVersion": "1234"}
    )
    mocker.patch('platform.system',return_value='Linux')
    getenv = mocker.patch(
        'orbit_pypeline.lib.common.env.getenv',
        return_value='prod'
    )

    artifactory_credentials = mocker.patch(
        'orbit_pypeline.lib.artifactory.artifactory_credentials.get',
        return_value={"Test": ("username", "password")}
    )
    scan_build.main({"buildRecordId":2, 'productId': 2})

    mock_get_artifacts.assert_called_once_with({'buildRecordId': 2, 'productId': 2})
    mock_set_avscan_status.assert_has_calls(
        [mocker.call({"BuildRecordId": 2, "Status": "In Progress"}),
         mocker.call({"BuildRecordId": 2, "Status": "Successful"})])
    mock_set_antivirus_dat_ver.assert_called_once_with({"BuildRecordId": 2, "Version": "1234"})
    scan_location.assert_called_once_with([os.path.abspath('build_artifacts')], "/tmp/av_scan_sample-batch-id.log")
    artifactory_credentials.assert_called_once_with(f"prod/2/test", "TRELLIX_PROD")
    getenv.assert_called_once()
    mock_compute_sha256.assert_called_once()


def test_scan_build_with_jobId(monkeypatch, mocker, mock_get_artifacts, mock_download, mock_compute_sha256, mock_set_antivirus_dat_ver, mock_set_build_log, mock_set_avscan_status):
    monkeypatch.setenv('AWS_BATCH_JOB_ID', "sample-batch-id")
    mock_get_artifacts.return_value = {
        "ArtifactoryInstanceId": 3,
        "ArtifactoryInstanceName": "TRELLIX_PROD",
        "ArtifactoryInstanceUrl": "https://artifactory.trellix.com/artifactory",
        "ArtifactoryCredentialId": "test",
        "Root": "isecg-test-appbuild-local/Signing_1.0.0/b1721/",
        "Url": "https://artifactory.trellix.com/artifactory/isecg-test-appbuild-local/Signing_1.0.0/b1721/",
        "Artifacts": [
            {
                "Id": 2,
                "Path": "test_1.exe",
                "Checksum": "8d724712226275c86ba84b703647456c988dc8d10e34a265f17a91b2fa19556d"
            }
        ]
    }
    mock_compute_sha256.return_value = "8d724712226275c86ba84b703647456c988dc8d10e34a265f17a91b2fa19556d"
    scan_location = mocker.patch(
        'orbit_pypeline.lib.avscan.scanners.scan_location.run',
        return_value={"ExitCode": 0,"HaveDetection": False,"DATVersion": "1234"}
    )
    mocker.patch('platform.system',return_value='Linux')
    getenv = mocker.patch(
        'orbit_pypeline.lib.common.env.getenv',
        return_value='prod'
    )

    artifactory_credentials = mocker.patch(
        'orbit_pypeline.lib.artifactory.artifactory_credentials.get',
        return_value={"Test": ("username", "password")}
    )
    scan_build.main({"buildRecordId":2, 'productId': 2})

    mock_get_artifacts.assert_called_once_with({'buildRecordId': 2, 'productId': 2})
    mock_set_avscan_status.assert_has_calls(
        [mocker.call({"BuildRecordId": 2, "Status": "In Progress"}),
         mocker.call({"BuildRecordId": 2, "Status": "Successful"})])
    mock_set_antivirus_dat_ver.assert_called_once_with({"BuildRecordId": 2, "Version": "1234"})
    scan_location.assert_called_once_with([os.path.abspath('build_artifacts')], "/tmp/av_scan_sample-batch-id.log")
    artifactory_credentials.assert_called_once_with(f"prod/2/test", "TRELLIX_PROD")
    getenv.assert_called_once()
    mock_compute_sha256.assert_called_once()


@patch("builtins.open", new_callable=mock_open, read_data="data".encode())
def test_mock_compute_sha256(monkeypatch, mocker):
    actual_hash = scan_build.compute_sha256('/path/to/file')
    sha256 = hashlib.sha256()
    sha256.update("data".encode())
    expected_hash = sha256.hexdigest()
    assert actual_hash == expected_hash


def test_scan_build_callback(mocker):
    helpers.assert_callback(
        mocker,
        scan_build,
        'orbit_pypeline.lib.avscan.scanners.scan_build.main',
        [
            'scan_build',
            '-i', '123',
            '-p', '123',
        ],
        {
            'buildRecordId': 123,
            'productId': 123,
        }
    )

