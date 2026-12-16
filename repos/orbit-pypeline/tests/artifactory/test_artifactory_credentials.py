from orbit_pypeline.lib.artifactory import artifactory_credentials
from unittest.mock import patch

def test_get_success(mocker):
    get_secret = mocker.patch(
        'orbit_pypeline.lib.aws.secrets.get_secret',
        return_value=('testAWSUser','testAWSPass')
    )

    orbit_user = mocker.patch(
        'orbit_pypeline.lib.common.auth.get_credentials_from_environment',
        return_value=("testOrbitUser","testOrbitPass")
    )
    result = artifactory_credentials.get("testCredId", "TEST")
    get_secret.assert_called_once_with("testCredId")
    orbit_user.assert_called_once_with("ARTIFACTORY_USERNAME_TEST", "ARTIFACTORY_PASSWORD_TEST")
    assert result == {
        'awsCredentials': ('testAWSUser','testAWSPass'), 
        'orbitCredentials':('testOrbitUser','testOrbitPass')
    }


def test_get_exception(mocker):
    get_secret = mocker.patch(
        'orbit_pypeline.lib.aws.secrets.get_secret',
        side_effect = Exception("Mocked Exception")
    )
    orbit_user = mocker.patch(
        'orbit_pypeline.lib.common.auth.get_credentials_from_environment',
        return_value=("testOrbitUser","testOrbitPass")
    )
    result = artifactory_credentials.get("testCredId", "TEST")
    get_secret.assert_called_once_with("testCredId")
    orbit_user.assert_called_once_with("ARTIFACTORY_USERNAME_TEST", "ARTIFACTORY_PASSWORD_TEST")
    assert result == {
        'orbitCredentials':('testOrbitUser','testOrbitPass')
    }
