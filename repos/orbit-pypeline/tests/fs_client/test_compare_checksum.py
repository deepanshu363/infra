from orbit_pypeline.lib.signing.fs_client import compare_checksum
import responses
import pytest


@pytest.fixture
def mock_geturl(mocker):
    return mocker.patch(
        'orbit_pypeline.lib.signing.fs_client.utils.url.geturl',
        return_value='https://MOCK_URL'
    )


@pytest.fixture
def mock_authenticate(mocker):
    return mocker.patch(
        'orbit_pypeline.lib.signing.fs_client.utils.authenticate.get_token',
        return_value={'Authorization': 'Bearer MOCK_TOKEN'}
    )


@responses.activate
def test_compare_checksum_http_error(mocker, mock_geturl, mock_authenticate):
    responses.add(responses.GET, 'https://MOCK_URL?request_id=MOCK_UUID', status=500, body='oops')
    with pytest.raises(RuntimeError, match="The signing server responded with status '500' and text 'oops'"):
        compare_checksum.compare_checksum('MOCK_SERVER', 'MOCK_UUID', 'MOCK_FILENAME')


@responses.activate
def test_compare_checksum_json_error(mocker, mock_geturl, mock_authenticate):
    responses.add(responses.GET, 'https://MOCK_URL?request_id=MOCK_UUID', body='oops')
    with pytest.raises(RuntimeError, match="Invalid response 'oops' from the signing server for request 'MOCK_UUID'."):
        compare_checksum.compare_checksum('MOCK_SERVER', 'MOCK_UUID', 'MOCK_FILENAME')


@responses.activate
def test_compare_checksum_key_error(mocker, mock_geturl, mock_authenticate):
    responses.add(responses.GET, 'https://MOCK_URL?request_id=MOCK_UUID', json={})
    with pytest.raises(RuntimeError, match="Failed to retrieve the checksum for request 'MOCK_UUID'."):
        compare_checksum.compare_checksum('MOCK_SERVER', 'MOCK_UUID', 'MOCK_FILENAME')


@responses.activate
def test_compare_checksum_os_error(mocker, mock_geturl, mock_authenticate):
    responses.add(responses.GET, 'https://MOCK_URL?request_id=MOCK_UUID', json={'content':{'checksum':'MOCK_CHECKSUM'}})
    with pytest.raises(RuntimeError, match="Unable to calculate checksum of file 'MOCK_FILENAME' for request 'MOCK_UUID'"):
        compare_checksum.compare_checksum('MOCK_SERVER', 'MOCK_UUID', 'MOCK_FILENAME')


@responses.activate
def test_compare_checksum_not_same(mocker, mock_geturl, mock_authenticate):
    responses.add(responses.GET, 'https://MOCK_URL?request_id=MOCK_UUID', json={'content':{'checksum':'MOCK_CHECKSUM'}})
    mocker.patch("builtins.open", mocker.mock_open(read_data=b'MOCK_CONTENT'))
    with pytest.raises(RuntimeError, match=r"Checksum of the downloaded file '\w+' does not match the checksum of the signed file 'MOCK_CHECKSUM'"):
        compare_checksum.compare_checksum('MOCK_SERVER', 'MOCK_UUID', 'MOCK_FILENAME')


@responses.activate
def test_compare_checksum_success(mocker, mock_geturl, mock_authenticate):
    responses.add(responses.GET, 'https://MOCK_URL?request_id=MOCK_UUID', json={'content':{'checksum':'78d7b5e4a400ec6d164813e479389ff9'}})
    mocker.patch("builtins.open", mocker.mock_open(read_data=b'MOCK_CONTENT'))
    compare_checksum.compare_checksum('MOCK_SERVER', 'MOCK_UUID', 'MOCK_FILENAME')


def test_main(mocker):
    mock_get_server = mocker.patch(
        'orbit_pypeline.lib.signing.fs_client.utils.url.get_signing_server',
        return_value='MOCK_SERVER'
    )
    mock_compare_checksum = mocker.patch('orbit_pypeline.lib.signing.fs_client.compare_checksum.compare_checksum')
    payload = {
        'Sign_Type': 'MOCK_SIGN_TYPE',
        'Uuid': 'MOCK_UUID',
        'Filename': 'MOCK_FILENAME'
    }
    compare_checksum.main(payload)
    mock_get_server.assert_called_once_with('MOCK_SIGN_TYPE')
    mock_compare_checksum.assert_called_once_with(
        'MOCK_SERVER',
        'MOCK_UUID',
        'MOCK_FILENAME'
    )
