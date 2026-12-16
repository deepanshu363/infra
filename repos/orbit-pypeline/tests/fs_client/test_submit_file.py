import pytest
import responses
from unittest.mock import mock_open
from orbit_pypeline.lib.signing.fs_client import submit_file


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


@pytest.fixture
def mock_file_write(mocker):
    return mocker.patch('builtins.open', mock_open())


@pytest.fixture
def mock_get_signing_server(mocker):
    return mocker.patch('orbit_pypeline.lib.signing.fs_client.utils.url.get_signing_server', return_value='MOCK_SERVER')


@pytest.fixture
def mock_submit_file(mocker):
    return mocker.patch(
        'orbit_pypeline.lib.signing.fs_client.submit_file.submit',
        return_value='mock_filename.bin'
    )

@pytest.fixture
def mock_socket(mocker):
    return mocker.patch(
        'orbit_pypeline.lib.signing.fs_client.submit_file.socket.gethostname',
        return_value='MOCK_HOST'
    )

@pytest.fixture
def mock_env(mocker):
    return mocker.patch(
        'orbit_pypeline.lib.signing.fs_client.submit_file.env.getenv',
        return_value='MOCK_ENV'
    )

@pytest.fixture
def mock_multipart_encoder(mocker):
    mock_encoder = mocker.patch('orbit_pypeline.lib.signing.fs_client.submit_file.MultipartEncoder')
    mock_encoder.return_value.content_type = 'multipart/form-data; boundary=boundary'
    return mock_encoder


@responses.activate
def test_submit_success(mocker, mock_geturl, mock_authenticate, mock_get_signing_server, mock_file_write, mock_socket, mock_env, mock_multipart_encoder):
    responses.add(
        responses.POST,
        'https://MOCK_URL',
        json={'content': {'request_id': 'MOCK_UUID'}},
        status=200
    )
    payload = {
        'Sign_Type': 'MOCK_SIGN_TYPE',
        'Sign_Cert': 'MOCK_SIGN_CERT',
        'BuildRecordId': '123',
        'Files': ['/path/to/mock_filename.bin'],
    }
    result = submit_file.submit(payload)
    mock_get_signing_server.assert_called_once_with('MOCK_SIGN_TYPE')
    mock_file_write.assert_called_with('/path/to/mock_filename.bin', 'rb')
    assert result == {'MOCK_UUID': '/path/to/mock_filename.bin'}
    assert len(responses.calls) == 1
    req_params = responses.calls[0].request.params
    assert req_params['sign_cert'] == 'MOCK_SIGN_CERT'
    assert req_params['host_name'] == 'MOCK_HOST'


@responses.activate
def test_submit_multiple_files(mocker, mock_geturl, mock_authenticate, mock_get_signing_server, mock_file_write, mock_socket, mock_env, mock_multipart_encoder):
    responses.add(
        responses.POST,
        'https://MOCK_URL',
        json={'content': {'request_id': 'MOCK_UUID_1'}},
        status=200
    )
    responses.add(
        responses.POST,
        'https://MOCK_URL',
        json={'content': {'request_id': 'MOCK_UUID_2'}},
        status=200
    )
    result = submit_file.submit({
        'Sign_Type': 'MOCK_SIGN_TYPE',
        'Sign_Cert': 'MOCK_SIGN_CERT',
        'BuildRecordId': '123',
        'Files': ['mock_filename_1.bin', 'mock_filename_2.bin'],
    })
    assert result == {'MOCK_UUID_1': 'mock_filename_1.bin', 'MOCK_UUID_2': 'mock_filename_2.bin'}
    assert len(responses.calls) == 2


@responses.activate
def test_submit_http_error(mocker, mock_geturl, mock_authenticate, mock_get_signing_server, mock_file_write, mock_socket, mock_env, mock_multipart_encoder):
    responses.add(
        responses.POST,
        'https://MOCK_URL',
        body='oops',
        status=500
    )
    with pytest.raises(RuntimeError, match="The signing server responded with status '500' and text 'oops'"):
        submit_file.submit({
        'Sign_Type': 'MOCK_SIGN_TYPE',
        'Sign_Cert': 'MOCK_SIGN_CERT',
        'BuildRecordId': '123',
        'Files': ['bad_file.bin'],
    })


@responses.activate
def test_submit_json_decode_error(mocker, mock_geturl, mock_authenticate, mock_get_signing_server, mock_file_write, mock_socket, mock_env, mock_multipart_encoder):
    responses.add(
        responses.POST,
        'https://MOCK_URL',
        body='oops',
        status=200
    )
    with pytest.raises(RuntimeError, match="Invalid response 'oops' from the signing server for file 'mock_file.bin'"):
        submit_file.submit({
        'Sign_Type': 'MOCK_SIGN_TYPE',
        'Sign_Cert': 'MOCK_SIGN_CERT',
        'BuildRecordId': '123',
        'Files': ['mock_file.bin'],
    })


def test_main_returns_filename(mocker, mock_get_signing_server, mock_submit_file):
    payload = { 'Sign_Type': 'MOCK_SIGN_TYPE' }
    result = submit_file.main(payload)
    mock_submit_file.assert_called_once_with(payload)
    assert result == 'mock_filename.bin'
