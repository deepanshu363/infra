from unittest.mock import patch
import pytest


@pytest.fixture()
def mock_onprem_sign_type():
    with patch("orbit_pypeline.lib.radar.signing.configuration.get_service_from_type") as mock_configuration:
        mock_configuration.return_value={
            "Id": 2,
            "Name": "fast",
            "Url": "http://example.com/",
            "Description": "on prem signing",
            "IsCloud": False,
        }
        yield mock_configuration


@pytest.fixture()
def mock_cloud_sign_type():
    with patch("orbit_pypeline.lib.radar.signing.configuration.get_service_from_type") as mock_configuration:
        mock_configuration.return_value={
            "Id": 1,
            "Name": "aws",
            "Url": "https://y71duu81a4.execute-api.us-west-2.amazonaws.com/dev",
            "Description": "cloud signing",
            "IsCloud": True,
        }
        yield mock_configuration
