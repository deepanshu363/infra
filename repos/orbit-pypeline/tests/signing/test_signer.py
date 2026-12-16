from orbit_pypeline.lib.signing.common.exceptions import SigningError
from orbit_pypeline.lib.signing.common.signer import filesExist, executeCmd, create_signing_request, get_signing_status, download_signed_file, upload_file, upload_part, finalize_upload
import os
import pytest, responses, requests


def test_file_does_not_exist(mocker):
    os_path_exists = mocker.patch(
        'os.path.exists',
        return_value=True
    )
    os_is_file = mocker.patch(
        'os.path.isfile',
        return_value=False
    )
    with pytest.raises(FileNotFoundError) as err_msg:
        filesExist(["MockLocation"])
    os_path_exists.assert_called_once_with("MockLocation")
    os_is_file.assert_called_once_with("MockLocation")


def test_file_exists(mocker):
    os_path_exists = mocker.patch(
        'os.path.exists',
        return_value=True
    )
    os_is_file = mocker.patch(
        'os.path.isfile',
        return_value=True
    )
    filesExist(["MockLocation"])
    os_path_exists.assert_called_once_with("MockLocation")
    os_is_file.assert_called_once_with("MockLocation")

    os_path_exists.assert_called_once_with("MockLocation")
    os_is_file.assert_called_once_with("MockLocation")


def test_fast_sign_execute_failed(mocker):
    mock_process = mocker.MagicMock()
    subprocess = mocker.patch(
        'subprocess.run',
        return_value=mock_process
    )
    mock_process.returncode = 1

    add_signing = mocker.patch(
        'orbit_pypeline.lib.signing.common.monitoring.add_signing'
    )

    with pytest.raises(RuntimeError) as err_msg:
        executeCmd([{"Command": "test_cmd \"test1\" \"test2\"", "BuildRecordId": 123, "CertificateIdentity": "abc123", "Tool": "TestTool", "TimestampServer": "http://testtimestamp.com", "FileName": ["file1.txt"], "BuildNode": 1}])
    assert "Failed to sign files. The process returned exit code 1" in str(err_msg)

    subprocess.assert_called_once_with("test_cmd \"test1\" \"test2\"", shell=True)
    add_signing.assert_called_once_with(123, "abc123", "TestTool", "http://testtimestamp.com", "file1.txt", 1, "Failure", "Failed to sign files. The process returned exit code 1")

def test_fast_sign_execute_success(mocker):
    mock_process = mocker.MagicMock()
    subprocess = mocker.patch(
        'subprocess.run',
        return_value=mock_process
    )
    mock_process.returncode = 0

    add_signing = mocker.patch(
        'orbit_pypeline.lib.signing.common.monitoring.add_signing'
    )

    executeCmd([{"Command": "test_cmd \"test1\" \"test2\"", "BuildRecordId": 123, "CertificateIdentity": "abc123", "Tool": "TestTool", "TimestampServer": "http://testtimestamp.com", "FileName": ["file1.txt"], "BuildNode": 1}])

    subprocess.assert_called_once_with("test_cmd \"test1\" \"test2\"", shell=True)
    add_signing.assert_called_once_with(123, "abc123", "TestTool", "http://testtimestamp.com", "file1.txt", 1, "Success")

def test_fast_sign_execute_no_timestamp_success(mocker):
    mock_process = mocker.MagicMock()
    subprocess = mocker.patch(
        'subprocess.run',
        return_value=mock_process
    )
    mock_process.returncode = 0

    add_signing = mocker.patch(
        'orbit_pypeline.lib.signing.common.monitoring.add_signing'
    )

    executeCmd([{"Command": "test_cmd \"test1\" \"test2\"", "BuildRecordId": 123, "CertificateIdentity": "abc123", "Tool": "TestTool", "TimestampServer": None, "FileName": ["file1.txt"], "BuildNode": 1}])

    subprocess.assert_called_once_with("test_cmd \"test1\" \"test2\"", shell=True)
    add_signing.assert_called_once_with(123, "abc123", "TestTool", None, "file1.txt", 1, "Success")

# Orbit Signing Service Tests
def test_create_signing_request_success(mocker):
    mocker.patch(
        'orbit_pypeline.lib.signing.common.config.get_url',
        return_value='http://example.com/'
    )
    mock_create_response = mocker.MagicMock()
    mock_create_response.status_code = 200
    mock_create_response.json.return_value = {
        'group'         : 'test-group-id',
        'id'            : 'test-file-id',
        'upload'        :   {
                                'Bucket'    : 'test-bucket',
                                'Key'       : 'test-key',
                                'UploadId'  : 'test-upload-id',
                            },
        'file_difference'      : False
    }
    mocker.patch(
        'requests.put',
        return_value=mock_create_response
    )

    mock_upload_response = mocker.MagicMock()
    mock_upload_response.status_code = 200
    mock_upload_response.content = "".encode()
    mocker.patch(
        'orbit_pypeline.lib.signing.common.signer.upload_file',
        return_value=mock_upload_response
    )
    # Read a mocked test file
    mocked_data = mocker.mock_open(read_data="The test file data to be signed")
    mocker.patch("builtins.open", mocked_data)
    resp = create_signing_request('sha2', 'trellix', ["orbit.cmd",], "buildRecord12345", "buildNode1234")
    assert resp is not None
    assert 'orbit.cmd' in resp['files'][0]['filename']
    assert 'test-file-id' in resp['files'][0]['id']
    assert 'test-group-id' in resp['group']


def test_create_signing_request_server_error(mocker):
    mocker.patch(
        'orbit_pypeline.lib.signing.common.config.get_url',
        return_value='http://example.com/'
    )
    mock_response = mocker.MagicMock()
    mock_response.status_code = 500
    mock_response.content = 'Internal server error'
    mocker.patch(
        'requests.put',
        return_value=mock_response
    )
    # Read a mocked test file
    mocked_data = mocker.mock_open(read_data="The test file data to be signed")
    mocker.patch("builtins.open", mocked_data)
    with pytest.raises(SigningError) as err_msg:
        create_signing_request('sha2', 'trellix', ["orbit.cmd",], "buildRecord12345", "buildNode1234")
    assert 'Error Creating Signing Request' in str(err_msg)
    assert '500' in str(err_msg)
    assert 'Internal server error' in str(err_msg)


def test_create_signing_request_file_upload_error(mocker):
    mocker.patch(
        'orbit_pypeline.lib.signing.common.config.get_url',
        return_value='http://example.com/'
    )
    mock_response = mocker.MagicMock()
    mock_response.status_code = 200
    mock_response.json.return_value = {
        'group'         : 'test-group-id',
        'id'            : 'test-file-id',
        'upload'        : {
                                'Bucket'    : 'test-bucket',
                                'Key'       : 'test-key',
                                'UploadId'  : 'test-upload-id',
                            },
    }
    mocker.patch(
        'requests.put',
        return_value=mock_response
    )
    upload_response = mocker.MagicMock()
    upload_response.status_code = 500
    mocker.patch(
        'orbit_pypeline.lib.signing.common.signer.upload_file',
        return_value=upload_response
    )
    with pytest.raises(SigningError) as err_msg:
        create_signing_request('sha2', 'trellix', ["orbit.cmd",], "buildRecord12345", "buildNode1234")
    assert 'Failed to upload file' in str(err_msg)
    assert '500' in str(err_msg)


def test_get_signing_status_success(mocker):
    mocker.patch(
        'orbit_pypeline.lib.signing.common.config.get_url',
        return_value='http://example.com/'
    )
    mock_response = mocker.MagicMock()
    mock_response.status_code = 200
    mock_response.json.return_value = {
        'status'    : 'COMPLETE',
        'requests'  : [
                        {
                            'status' : 'COMPLETE',
                            'id'    : 'test-file-id'
                        }
                    ]
    }
    mocker.patch(
        'requests.get',
        return_value=mock_response
    )
    status, requests = get_signing_status(group='test-group-id')
    assert requests is not None
    assert status.lower() == 'complete'
    assert len(requests)>=1


def test_get_signing_status_404(mocker):
    mocker.patch(
        'orbit_pypeline.lib.signing.common.config.get_url',
        return_value='http://example.com/'
    )
    mock_response = mocker.MagicMock()
    mock_response.status_code = 404
    mock_response.content = 'File Not Found'
    mocker.patch(
        'requests.get',
        return_value=mock_response
    )
    with pytest.raises(SigningError) as err_msg:
        get_signing_status(group='test-group-id')
    assert 'Error getting Signing Request status' in str(err_msg)
    assert '404' in str(err_msg)
    assert 'File Not Found' in str(err_msg)


def test_get_signing_status_timed_out(mocker):
    mocker.patch(
        'orbit_pypeline.lib.signing.common.config.get_url',
        return_value='http://example.com/'
    )
    mocker.patch(
        'requests.get',
        side_effect=requests.exceptions.Timeout
    )
    mock_sleep = mocker.patch('time.sleep')
    with pytest.raises(requests.exceptions.Timeout) as err_msg:
        get_signing_status(group='test-group-id')
    assert 'Timeout' in str(err_msg)
    assert mock_sleep.call_count == 14


def test_get_signing_status_exception(mocker):
    mocker.patch(
        'orbit_pypeline.lib.signing.common.config.get_url',
        return_value='http://example.com/'
    )
    mocker.patch(
        'requests.get',
        side_effect=Exception("Raised an Exception")
    )
    with pytest.raises(Exception) as err_msg:
        get_signing_status(group='test-group-id')
    assert 'Raised an Exception' in str(err_msg)


@responses.activate
def test_download_signed_file_success(mocker):
    responses.add(
        responses.GET,
        "https://s3.amazonaws.com/random/url",
        status=200,
        body = b"sha2(The signed File contents)"
    )
    filepath = download_signed_file(url='https://s3.amazonaws.com/random/url', filepath='test-file-path', file_difference=False)
    with open(filepath, 'r') as f:
        assert f.read()=="sha2(The signed File contents)"
    os.remove('test-file-path')


def test_download_signed_file_success_difference(mocker):
    mocker.patch(
        'bsdiff4.file_patch_inplace',
        return_value='test-file-path'
    )
    mock_response = mocker.MagicMock()
    mock_response.status_code = 200
    mock_response.content = b"sha2(The signed File contents)"
    mocker.patch(
        'requests.get',
        return_value=mock_response
    )
    filepath = download_signed_file(url='https://s3.amazonaws.com/random/url', filepath='test-file-path', file_difference=True)
    assert filepath == 'test-file-path'


def test_download_signed_file_error(mocker):
    mock_response = mocker.MagicMock()
    mock_response.status_code = 404
    mock_response.content = b"""
    <?xml version="1.0" encoding="UTF-8"?>
    <Error>
        <Code>AccessDenied</Code>
        <Message>Access Denied</Message>
        <RequestId>EYHMRT5N5K6XY8C2</RequestId>
        <HostId>SkZoX+1gPmLPwYo/ZxKwxMdxMFkUm3MxUsEYpdhvEqBNmbuDXPI1/jmeIrou3fUh/0dvRgLcqI8=</HostId>
    </Error>
    """
    mock_request = mocker.patch(
        'requests.get',
    )
    mock_request.side_effect = mock_response
    with pytest.raises(SigningError) as err:
        download_signed_file(url='https://s3.amazonaws.com/random/url', filepath='test-file-path', file_difference=True)
    assert "Error Downloading Signed File" in str(err)


def test_upload_part_success(mocker):
    mock_response = mocker.MagicMock()
    mock_response.status_code = 200
    mock_response.headers = {
        'ETag' : 'random-etag'
    }
    mocker.patch(
        'requests.put',
        return_value=mock_response
    )
    upload_part_response = upload_part(url='https://test-presigned-url.com/', data='Test-data'.encode())
    assert upload_part_response.headers['ETag'] == 'random-etag'


def test_upload_part_failed(mocker):
    mock_response = mocker.MagicMock()
    mock_response.status_code = 500
    mocker.patch(
        'requests.put',
        return_value=mock_response
    )
    with pytest.raises(SigningError) as err:
        upload_part(url='https://test-presigned-url.com/', data='Test-data'.encode())
    assert "Error Uploading File Part" in str(err)


def test_finalize_upload_success(mocker):
    mocker.patch(
        'orbit_pypeline.lib.signing.common.config.get_url',
        return_value='http://example.com/'
    )
    mock_response = mocker.MagicMock()
    mock_response.status_code = 200
    mocker.patch(
        'requests.post',
        return_value=mock_response
    )
    finalize_response = finalize_upload(upload_id='test-upload-id', key='test-key', parts_info={"Parts":[{"PartNumber":1,"ETag":"random-etag"}]})
    assert finalize_response.status_code == 200


def test_finalize_upload_failed(mocker):
    mocker.patch(
        'orbit_pypeline.lib.signing.common.config.get_url',
        return_value='http://example.com/'
    )
    mock_response = mocker.MagicMock()
    mock_response.status_code = 500

    mocker.patch(
        'requests.post',
        return_value=mock_response
    )
    finalize_response = finalize_upload(upload_id='test-upload-id', key='test-key', parts_info={"Parts":[{"PartNumber":1,"ETag":"random-etag"}]})
    assert finalize_response.status_code == 500


def test_upload_file_success(mocker):
    mock_response = mocker.MagicMock()
    mock_response.status_code = 200
    mocker.patch(
        'orbit_pypeline.lib.signing.common.signer.upload_part',
        return_value=mock_response
    )
    mocker.patch(
        'orbit_pypeline.lib.signing.common.signer.finalize_upload',
        return_value=mock_response
    )
    mocked_data = mocker.mock_open(read_data="Test data in the file")
    mocker.patch("builtins.open", mocked_data)
    upload_response = upload_file(file='fake_file', upload_dict={"UploadId": 'random-uploadid', "Key": 'random-key',"Parts":[{"partNumber":1,"signedUrl":"random-url"}]})
    assert upload_response.status_code == 200


def test_upload_file_failed(mocker):
    mock_response = mocker.MagicMock()
    mock_response.status_code = 500
    mocker.patch(
        'orbit_pypeline.lib.signing.common.signer.upload_part',
        return_value=mock_response
    )
    mocker.patch(
        'orbit_pypeline.lib.signing.common.signer.finalize_upload',
        return_value=mock_response
    )
    mocked_data = mocker.mock_open(read_data="Test data in the file")
    mocker.patch("builtins.open", mocked_data)
    upload_response = upload_file(file='fake_file', upload_dict={"UploadId": 'random-uploadid', "Key": 'random-key',"Parts":[{"partNumber":1,"signedUrl":"random-url"}]})
    assert upload_response.status_code == 500
