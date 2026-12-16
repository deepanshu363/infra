import pytest
import responses
from unittest.mock import mock_open
from orbit_pypeline.lib.signing.fs_client import get_signed_file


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
def mock_get_signed_file(mocker):
    return mocker.patch(
        'orbit_pypeline.lib.signing.fs_client.get_signed_file.get_signed_file',
        return_value='mock_filename.bin'
    )


@responses.activate
def test_get_signed_file_content_disposition(mocker, mock_geturl, mock_authenticate, mock_file_write):
    responses.add(
        responses.GET,
        'https://MOCK_URL/?request_id=MOCK_UUID',
        body=b'MOCK_CONTENT',
        status=200,
        stream=True
    )
    get_signed_file.get_signed_file('MOCK_SERVER', 'MOCK_UUID', 'MOCK_FILENAME', 'MOCK_SIGN_TYPE')
    mock_file_write.assert_called_once_with('MOCK_FILENAME', 'wb')


@pytest.mark.parametrize("sign_type, input_name, expected_name", [
    ("masign", "mock_filename.xml", "mock_filename.sig"),
    ("sia_csr_sign", "mock_filename.csr", "mock_filename.pem.cer"),
    ("elf_sign", "mock_filename.elf", "mock_filename.elf.sig"),
    ("other_sign", "mock_filename.bin", "mock_filename.bin"),
])
@responses.activate
def test_get_signed_file_renaming(mocker, mock_geturl, mock_authenticate, mock_file_write, sign_type, input_name, expected_name):
    responses.add(
        responses.GET,
        'https://MOCK_URL/?request_id=MOCK_UUID',
        body=b'data',
        status=200,
        stream=True
    )
    get_signed_file.get_signed_file('MOCK_SERVER', 'MOCK_UUID', input_name, sign_type)
    mock_file_write.assert_called_once_with(expected_name, 'wb')


@responses.activate
def test_get_signed_file_http_error(mocker, mock_geturl, mock_authenticate):
    responses.add(
        responses.GET,
        'https://MOCK_URL/?request_id=MOCK_UUID',
        status=500,
        body='oops',
    )
    with pytest.raises(RuntimeError, match="The signing server responded with status '500' and text 'oops'"):
        get_signed_file.get_signed_file('MOCK_SERVER', 'MOCK_UUID', 'MOCK_FILENAME', 'MOCK_SIGN_TYPE')


@responses.activate
def test_get_signed_file_streaming_chunks(mocker, mock_geturl, mock_authenticate, mock_file_write):
    chunk1 = b'A' * 8192
    chunk2 = b'B' * 100
    responses.add(
        responses.GET,
        'https://MOCK_URL/?request_id=MOCK_UUID',
        body=chunk1 + chunk2,
        status=200,
        stream=True
    )
    get_signed_file.get_signed_file('MOCK_SERVER', 'MOCK_UUID', 'MOCK_FILENAME', 'MOCK_SIGN_TYPE')
    handle = mock_file_write()
    assert handle.write.call_count >= 1


def test_main(mocker, mock_get_signing_server, mock_get_signed_file):
    result = get_signed_file.main({
        'Filename': 'MOCK_FILENAME',
        'Sign_Type': 'MOCK_SIGN_TYPE',
        'Uuid': 'MOCK_UUID',
    })
    mock_get_signing_server.assert_called_once_with('MOCK_SIGN_TYPE')
    mock_get_signed_file.assert_called_once_with('MOCK_SERVER', 'MOCK_UUID', 'MOCK_FILENAME', 'MOCK_SIGN_TYPE')
