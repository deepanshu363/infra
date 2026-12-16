from orbit_pypeline.lib.avscan.scanners import scan_build
from orbit_pypeline.lib.radar.build import set_avscan_status, set_antivirus_dat_ver, set_build_log, get_artifacts
from unittest.mock import patch
import pytest
import uuid


@pytest.fixture()
def mock_logger():
    with patch.object(scan_build.logger) as mock_logger:
        yield mock_logger


@pytest.fixture()
def mock_compute_sha256():
    with patch.object(scan_build, "compute_sha256") as mock_compute_hash:
        yield mock_compute_hash


@pytest.fixture()
def mock_download():
    with patch("orbit_pypeline.lib.artifactory.artifactory_request.download") as mock_download:
        mock_download.return_value='temp-file'
        yield mock_download


@pytest.fixture()
def mock_get_artifacts():
    with patch.object(get_artifacts, "run") as mock_get_artifacts:
        yield mock_get_artifacts


@pytest.fixture()
def mock_set_antivirus_dat_ver():
    with patch.object(set_antivirus_dat_ver, "run") as mock_set_antivirus_dat_ver:
        yield mock_set_antivirus_dat_ver
        
        
@pytest.fixture()
def mock_set_build_log():
    with patch.object(set_build_log, "run") as mock_set_build_log:
        yield mock_set_build_log
        
        
@pytest.fixture()
def mock_get_artifacts():
    with patch.object(get_artifacts, "run") as mock_get_artifacts:
        yield mock_get_artifacts


@pytest.fixture()
def mock_set_avscan_status():
    with patch.object(set_avscan_status, "run") as mock_set_avscan_status:
        yield mock_set_avscan_status


