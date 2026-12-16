from orbit_pypeline.lib.signing.fs_client.utils import authenticate
import requests
import responses
import pytest


@responses.activate
def test_authenticate_http_error(mocker):
    mocker.patch(
        'orbit_pypeline.lib.common.auth.get_credentials_from_environment',
        return_value=('MOCK_USERNAME', 'MOCK_PASSWORD')
    )
    geturl = mocker.patch(
        'orbit_pypeline.lib.signing.fs_client.utils.url.geturl',
        return_value='https://MOCK_URL'
    )
    responses.add(responses.POST, 'https://MOCK_URL', status=500)

    with pytest.raises(requests.exceptions.HTTPError, match="Internal Server Error"):
        authenticate.get_token('MOCK_SERVER')


@responses.activate
def test_authenticate_success(mocker):
    mocker.patch(
        'orbit_pypeline.lib.common.auth.get_credentials_from_environment',
        return_value=('MOCK_USERNAME', 'MOCK_PASSWORD')
    )
    geturl = mocker.patch(
        'orbit_pypeline.lib.signing.fs_client.utils.url.geturl',
        return_value='https://MOCK_URL'
    )
    responses.add(responses.POST, 'https://MOCK_URL', status=200, json={"access_token": "MOCK_TOKEN"})

    result = authenticate.get_token('MOCK_SERVER')
    # despite multiple invocations the assert below is for one call
    # through to geturl as the token value is cached
    result = authenticate.get_token('MOCK_SERVER')
    assert result == { 'Authorization': 'Bearer MOCK_TOKEN' }
    geturl.assert_called_once_with("MOCK_SERVER", "token")
