import pytest
from orbit_pypeline.lib.signing.fs_client.sign_file import main


@pytest.fixture
def mock_get_build_record(mocker):
    return mocker.patch('orbit_pypeline.lib.radar.build.get_build_record.run')


@pytest.fixture
def mock_get_signing_server(mocker):
    return mocker.patch('orbit_pypeline.lib.signing.fs_client.utils.url.get_signing_server', return_value='MOCK_SERVER')


@pytest.fixture
def mock_submit_file(mocker):
    return mocker.patch('orbit_pypeline.lib.signing.fs_client.submit_file.submit', return_value={'MOCK_UUID': 'MOCK_FILENAME'})


@pytest.fixture
def mock_get_sign_status(mocker):
    return mocker.patch('orbit_pypeline.lib.signing.fs_client.get_sign_status.get_request_statuses')


@pytest.fixture
def mock_get_signed_file(mocker):
    return mocker.patch('orbit_pypeline.lib.signing.fs_client.get_signed_file.get_signed_file', return_value='MOCK_SIGNED_FILENAME')


@pytest.fixture
def mock_compare_checksum(mocker):
    return mocker.patch('orbit_pypeline.lib.signing.fs_client.compare_checksum.compare_checksum')


@pytest.fixture
def mock_monitoring(mocker):
    return mocker.patch('orbit_pypeline.lib.signing.common.monitoring.add_signing')


def test_main_success(
    mocker,
    mock_get_build_record,
    mock_get_signing_server,
    mock_submit_file,
    mock_get_sign_status,
    mock_get_signed_file,
    mock_compare_checksum,
    mock_monitoring
):
    payload = {
        'BuildRecordId': '123',
        'Sign_Type': 'MOCK_SIGN_TYPE',
        'Sign_Cert': 'MOCK_SIGN_CERT',
        'Build_Node': '234',
    }
    main(payload)

    mock_get_build_record.assert_called_once_with('123')
    mock_get_signing_server.assert_called_once_with('MOCK_SIGN_TYPE')
    mock_submit_file.assert_called_once_with(payload)
    mock_get_sign_status.assert_called_once_with('MOCK_SERVER', {'MOCK_UUID': 'MOCK_FILENAME'})
    mock_get_signed_file.assert_called_once_with('MOCK_SERVER', 'MOCK_UUID', 'MOCK_FILENAME', 'MOCK_SIGN_TYPE')
    mock_compare_checksum.assert_called_once_with('MOCK_SERVER', 'MOCK_UUID', 'MOCK_SIGNED_FILENAME')
    mock_monitoring.assert_called_once_with(
        '123', 'MOCK_SIGN_CERT-MOCK_SIGN_TYPE', 'TrellixSigningServer', None, 'MOCK_FILENAME', '234', 'Success', None
    )

def test_main_failure(
    mocker,
    mock_get_build_record,
    mock_submit_file,
    mock_get_sign_status,
    mock_get_signed_file,
    mock_compare_checksum,
    mock_monitoring
):
    mock_submit_file.submit.return_value = {'MOCK_UUID': 'MOCK_FILENAME'}
    mock_get_signed_file.side_effect = Exception('oops')

    with pytest.raises(Exception, match='oops'):
        main({
            'BuildRecordId': '123',
            'Sign_Type': 'MOCK_SIGN_TYPE',
            'Sign_Cert': 'MOCK_SIGN_CERT',
            'Build_Node': '234',
        })

    mock_monitoring.assert_called_once_with(
        '123', 'MOCK_SIGN_CERT-MOCK_SIGN_TYPE', 'TrellixSigningServer', None, 'MOCK_FILENAME', '234', 'Failure', 'oops'
    )
