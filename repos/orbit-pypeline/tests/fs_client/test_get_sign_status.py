from orbit_pypeline.lib.signing.fs_client import get_sign_status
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


@pytest.fixture
def mock_sleep(mocker):
    return mocker.patch('orbit_pypeline.lib.signing.fs_client.get_sign_status.sleep')


@pytest.fixture
def mock_os_getenv(mocker):
    return mocker.patch('os.getenv', return_value='90')


@pytest.fixture
def mock_get_request_statuses(mocker):
    return mocker.patch('orbit_pypeline.lib.signing.fs_client.get_sign_status.get_request_statuses')


@pytest.fixture
def mock_get_request_status(mocker):
    return mocker.patch('orbit_pypeline.lib.signing.fs_client.get_sign_status.get_request_status')


@pytest.fixture
def mock_get_signing_server(mocker):
    return mocker.patch('orbit_pypeline.lib.signing.fs_client.utils.url.get_signing_server', return_value='MOCK_SERVER')


@responses.activate
def test_get_request_status_http_error(mocker, mock_geturl, mock_authenticate):
    responses.add(responses.GET, 'https://MOCK_URL?request_id=MOCK_UUID', status=500, body='oops')
    with pytest.raises(RuntimeError, match="The signing server responded with status '500' and text 'oops'"):
        get_sign_status.get_request_status('MOCK_SERVER', 'MOCK_UUID')


@responses.activate
def test_get_request_status_json_error(mocker, mock_geturl, mock_authenticate):
    responses.add(responses.GET, 'https://MOCK_URL?request_id=MOCK_UUID', body='oops')
    with pytest.raises(RuntimeError, match="Invalid response 'oops' from the signing server for request 'MOCK_UUID'"):
        get_sign_status.get_request_status('MOCK_SERVER', 'MOCK_UUID')


@pytest.mark.parametrize("message, status", [
    ("Signing Complete", "SIGNING_COMPLETE"),
    ("Signing is under Process", "UNDER_PROCESS"),
    ("File submitted for signing", "SUBMITTED"),
    ("Anything 123", "UNKNOWN"),
])
@responses.activate
def test_get_request_status_success(mocker, mock_geturl, mock_authenticate, message, status):
    responses.add(responses.GET, 'https://MOCK_URL?request_id=MOCK_UUID', json={ 'message': message })
    result = get_sign_status.get_request_status('MOCK_SERVER', 'MOCK_UUID')
    assert result == status


def test_get_request_statuses_success(mocker, mock_get_request_status, mock_sleep):
    mock_get_request_status.return_value = "SIGNING_COMPLETE"
    uuids = ['MOCK_UUID_1', 'MOCK_UUID_2']
    result = get_sign_status.get_request_statuses('MOCK_SERVER', uuids)
    assert result == {'MOCK_UUID_1': "SIGNING_COMPLETE", 'MOCK_UUID_2': "SIGNING_COMPLETE"}
    assert mock_get_request_status.call_count == 2
    mock_sleep.assert_not_called()


def test_get_request_statuses_polling(mocker, mock_get_request_status, mock_sleep):
    mock_get_request_status.side_effect = ['SUBMITTED', 'UNDER_PROCESS', 'SIGNING_COMPLETE']
    uuids = ['MOCK_UUID_1']
    result = get_sign_status.get_request_statuses('MOCK_SERVER', uuids)
    assert result == {'MOCK_UUID_1': 'SIGNING_COMPLETE'}
    assert mock_get_request_status.call_count == 3
    assert mock_sleep.call_count == 2
    mock_sleep.assert_called_with(10)


def test_get_request_statuses_timeout(mocker, mock_get_request_status, mock_sleep, mock_os_getenv):
    mock_os_getenv.return_value = '2'
    mock_get_request_status.return_value = "UNDER_PROCESS"
    uuids = ['MOCK_UUID']
    with pytest.raises(TimeoutError, match='Timed out while waiting for signing request with id MOCK_UUID'):
        get_sign_status.get_request_statuses('MOCK_SERVER', uuids)
    assert mock_get_request_status.call_count == 2
    assert mock_sleep.call_count == 2


def test_main_wait_true(mocker, mock_get_signing_server, mock_get_request_statuses, mock_get_request_status):
    mock_get_request_statuses.return_value = {
        'MOCK_UUID_1': 'SIGNING_COMPLETE',
        'MOCK_UUID_2': 'SIGNING_COMPLETE',
    }
    result = get_sign_status.main({
        'Sign_Type': 'MOCK_SIGN_TYPE',
        'Wait': True,
        'Uuid': ['MOCK_UUID_1', 'MOCK_UUID_2'],
    })
    mock_get_signing_server.assert_called_once_with('MOCK_SIGN_TYPE')
    mock_get_request_statuses.assert_called_once_with('MOCK_SERVER', ['MOCK_UUID_1', 'MOCK_UUID_2'])
    mock_get_request_status.assert_not_called()
    assert result == {'MOCK_UUID_1': 'SIGNING_COMPLETE', 'MOCK_UUID_2': 'SIGNING_COMPLETE'}


def test_main_wait_false(mocker, mock_get_signing_server, mock_get_request_statuses, mock_get_request_status):
    mock_get_request_status.side_effect = ['UNDER_PROCESS', 'SUBMITTED']
    result = get_sign_status.main({
        'Sign_Type': 'MOCK_SIGN_TYPE',
        'Wait': False,
        'Uuid': ['MOCK_UUID_1', 'MOCK_UUID_2'],
    })
    mock_get_signing_server.assert_called_once_with('MOCK_SIGN_TYPE')
    mock_get_request_statuses.assert_not_called()
    assert mock_get_request_status.call_count == 2
    mock_get_request_status.assert_has_calls([
        mocker.call('MOCK_SERVER', 'MOCK_UUID_1'),
        mocker.call('MOCK_SERVER', 'MOCK_UUID_2'),
    ])
    assert result == {'MOCK_UUID_1': 'UNDER_PROCESS', 'MOCK_UUID_2': 'SUBMITTED'}
