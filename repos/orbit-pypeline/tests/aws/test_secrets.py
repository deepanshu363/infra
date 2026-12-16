from unittest.mock import patch, MagicMock
from orbit_pypeline.lib.aws import secrets
import pytest

def test_get_secret_success(mocker):
    secretmanager = MagicMock()
    secretmanager.get_secret_value.return_value = {
        'SecretString': 'testPassword'
    }
    secretmanager.describe_secret.return_value = {
        'Tags': [
            {'Key': 'jenkins:credentials:username', 'Value': 'testUsername'}
        ]
    }
    mocker.patch(
        'boto3.client',
        return_value  = secretmanager
    )
    result = secrets.get_secret("testId")
    assert result == ('testUsername', 'testPassword')
    secretmanager.get_secret_value.assert_called_once_with(SecretId="testId")
    secretmanager.describe_secret.assert_called_once_with(SecretId="testId")

def test_get_secret_error(mocker):
    secretmanager = MagicMock()
    secretmanager.get_secret_value.return_value = {
        'SecretString': 'testPassword'
    }
    mocker.patch(
        'boto3.client',
        return_value  = secretmanager
    )
    with pytest.raises(ValueError) as err_msg:
        secrets.get_secret("testId")
    assert "The username has no value or is missing." in str(err_msg)


    