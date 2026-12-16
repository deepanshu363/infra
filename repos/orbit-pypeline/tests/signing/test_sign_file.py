from orbit_pypeline.lib.signing.signers import sign_file
from orbit_pypeline.lib.signing.common.exceptions import SigningError
from tests import helpers
import pytest


def test_files_do_not_exist(mocker):
    filesExist = mocker.patch(
        'orbit_pypeline.lib.signing.common.signer.filesExist',
        side_effect=FileNotFoundError('testfile')
    )
    with pytest.raises(FileNotFoundError) as err_msg:
        sign_file.main({"BuildRecordId": 123, "Sign_Cert": "testcert",
                        "Sign_Type": "testtype", "Files": ["test1", "test2"], "Build_Node": 1})
    assert "testfile" in str(err_msg)
    filesExist.assert_called_once_with(["test1", "test2"])


def test_fast_sign_file_success(mocker, monkeypatch, mock_onprem_sign_type):
    filesExist = mocker.patch(
        'orbit_pypeline.lib.signing.common.signer.filesExist',
        return_value=True
    )
    mocker.patch(
        'orbit_pypeline.lib.common.config.get_value',
        return_value='sha2,sha2_ph'
    )
    mocker.patch(
        'orbit_pypeline.lib.signing.fs_client.sign_file.main',
        return_value=(True,"Success",{"Files": [{"File": "testfile", "Status": "Success", "Message": None}]})
    )

    payload = {"BuildRecordId": 123, "Sign_Cert": "testcert", "Sign_Type": "testtype", "Files": ["test1", "test2"], "Build_Node": 1}
    test_dict = {"Files": [{"File": "testfile", "Status": "Success",
                            "Message": None}]}

    sign_file.main(payload)

    filesExist.assert_called_once_with(["test1", "test2"])


def test_fast_sign_file_catch_and_log_exception(mocker, monkeypatch, mock_onprem_sign_type):
    filesExist = mocker.patch(
        'orbit_pypeline.lib.signing.common.signer.filesExist',
        return_value=True
    )
    mocker.patch(
        'orbit_pypeline.lib.common.config.get_value',
        side_effect=lambda x: 'sha2,sha2_ph' if x == 'AWS_SIGN_TYPES' else '3600'
    )
    mocker.patch(
        'orbit_pypeline.lib.signing.fs_client.sign_file.main',
        side_effect=Exception("Failed to sign files")
    )

    payload = {"BuildRecordId": 123, "Sign_Cert": "testcert", "Sign_Type": "testtype", "Files": ["testfile"], "Build_Node": 1}

    with pytest.raises(Exception) as err_msg:
        sign_file.main(payload)
    assert "Failed to sign files" in str(err_msg)


def test_fast_sign_file_callback(mocker):
    helpers.assert_callback(
        mocker,
        sign_file,
        'orbit_pypeline.lib.signing.signers.sign_file.main',
        [
            'sign-file',
            '-b', '123',
            '-c', 'TestCert',
            '-t', 'TestType',
            '-f', 'file1',
            '-f', 'file2',
            '-n', '123'
        ],
        {
            'BuildRecordId': 123,
            'Sign_Cert': 'TestCert',
            'Sign_Type': 'TestType',
            'Files': ['file1', 'file2'],
            'Build_Node': 123,
            "Remove_Existing_Signatures": False,
        }
    )


# Add Orbit sign_file tests

def test_orbit_sign_file_success(mocker, mock_cloud_sign_type):
    def mock_successful_status():
        return "complete", [{'id': 'test-id', 'status': 'COMPLETE', 'download_url' : 'https://s3.amazonaws.com/random/url'}]
    mocker.patch(
        'orbit_pypeline.lib.signing.common.config.get_url',
        return_value='http://example.com/'
    )
    filesExist = mocker.patch(
        'orbit_pypeline.lib.signing.common.signer.filesExist',
        return_value=True
    )
    mocker.patch(
        'orbit_pypeline.lib.common.config.get_value',
        side_effect=lambda x: 'testtype,testtype2' if x == 'AWS_SIGN_TYPES' else '3600'
    )
    mocker.patch(
        'orbit_pypeline.lib.signing.common.signer.create_signing_request',
        return_value= {
            'group' : 'test-group-id',
            'files' : [
                {
                    'filename'  : 'test-file',
                    'filepath'  : 'test-file-path',
                    'id'        : 'test-id'
                },
            ],
            'file_difference': False
        }
    )
    mocker.patch(
        'orbit_pypeline.lib.signing.common.signer.get_signing_status',
        return_value=mock_successful_status()
    )
    mocker.patch(
        'orbit_pypeline.lib.signing.common.signer.download_signed_file',
        return_value= 'test-file-path'
    )
    payload = {"BuildRecordId": 123, "Sign_Cert": "testcert", "Sign_Type": "testtype", "Files": ["test1", "test2"], "Build_Node": 1, "Remove_Existing_Signatures": False}
    sign_file.main(payload)
    filesExist.assert_called_once_with(["test1", "test2"])


def test_orbit_sign_file_catch_and_log_signingerror(mocker, mock_cloud_sign_type):
    mocker.patch(
        'orbit_pypeline.lib.signing.common.signer.filesExist',
        return_value=True
    )
    mocker.patch(
        'orbit_pypeline.lib.common.env.getenv',
        return_value='dev'
    )
    mocker.patch(
        'orbit_pypeline.lib.common.config.get_value',
        side_effect=lambda x: 'testtype,testtype2' if x == 'AWS_SIGN_TYPES' else '3600'
    )
    mocker.patch(
        'orbit_pypeline.lib.signing.common.signer.create_signing_request',
        side_effect = SigningError("Error creating signing request")
    )
    payload = {"BuildRecordId": 123, "Sign_Cert": "testcert", "Sign_Type": "testtype", "Files": ["testfile"], "Build_Node": 1, "Remove_Existing_Signatures": False}
    with pytest.raises(SigningError) as err_msg:
        sign_file.main(payload)
    assert "Error creating signing request" in str(err_msg)


def test_orbit_sign_file_catch_and_log_exception(mocker, mock_cloud_sign_type):
    mocker.patch(
        'orbit_pypeline.lib.signing.common.signer.filesExist',
        return_value=True
    )
    mocker.patch(
        'orbit_pypeline.lib.common.config.get_value',
        side_effect=lambda x: 'testtype,testtype2' if x == 'AWS_SIGN_TYPES' else '3600'
    )
    mocker.patch(
        'orbit_pypeline.lib.signing.common.signer.create_signing_request',
        return_value= {
            'files' : [
                {
                    'filename'  : 'test-file',
                    'filepath'  : 'test-file-path',
                    'id'        : 'test-id'
                },
            ]
        }
    )
    payload = {"BuildRecordId": 123, "Sign_Cert": "testcert", "Sign_Type": "testtype", "Files": ["testfile"], "Build_Node": 1}
    with pytest.raises(Exception) as err_msg:
        sign_file.main(payload)
    assert "KeyError" in str(err_msg)


def test_orbit_sign_file_catch_and_log_error_in_signing_status(mocker, mock_cloud_sign_type):
    def mock_error_status():
        return "error", [{'id': 'test-id', 'status': 'ERROR'}]

    mocker.patch(
        'orbit_pypeline.lib.signing.common.signer.filesExist',
        return_value=True
    )
    mocker.patch(
        'orbit_pypeline.lib.common.config.get_value',
        side_effect=lambda x: 'testtype,testtype2' if x == 'AWS_SIGN_TYPES' else '3600'
    )
    mocker.patch(
        'orbit_pypeline.lib.signing.common.signer.create_signing_request',
        return_value= {
            'group' : 'test-group-id',
            'files' : [
                {
                    'filename'  : 'test-file',
                    'filepath'  : 'test-file-path',
                    'id'        : 'test-id'
                },
            ],
            'file_difference': False
        }
    )
    mocker.patch(
        'orbit_pypeline.lib.signing.common.signer.get_signing_status',
        return_value=mock_error_status()
    )
    payload = {"BuildRecordId": 123, "Sign_Cert": "testcert", "Sign_Type": "testtype", "Files": ["testfile"], "Build_Node": 1, "Remove_Existing_Signatures" : False}
    with pytest.raises(Exception) as err_msg:
        sign_file.main(payload)
    assert "Error with ids : test-id" in str(err_msg)


def test_orbit_sign_file_callback(mocker):
    helpers.assert_callback(
        mocker,
        sign_file,
        'orbit_pypeline.lib.signing.signers.sign_file.main',
        [
            'sign-file',
            '-b', '123',
            '-c', 'TestCert',
            '-t', 'TestType',
            '-f', 'file1',
            '-f', 'file2',
            '-n', '123',
        ],
        {
            'BuildRecordId': 123,
            'Sign_Cert': 'TestCert',
            'Sign_Type': 'TestType',
            'Files': ['file1', 'file2'],
            'Build_Node': 123,
            "Remove_Existing_Signatures": False,
        }
    )


def test_orbit_sign_file_callback_with_remove_signatures(mocker):
    helpers.assert_callback(
        mocker,
        sign_file,
        'orbit_pypeline.lib.signing.signers.sign_file.main',
        [
            'sign-file',
            '-b', '123',
            '-c', 'TestCert',
            '-t', 'TestType',
            '-f', 'file1',
            '-f', 'file2',
            '-n', '123',
            '-r'
        ],
        {
            'BuildRecordId': 123,
            'Sign_Cert': 'TestCert',
            'Sign_Type': 'TestType',
            'Files': ['file1', 'file2'],
            'Build_Node': 123,
            "Remove_Existing_Signatures": True,
        }
    )
