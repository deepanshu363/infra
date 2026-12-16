from orbit_pypeline.lib.artifactory import artifactory_request
from unittest.mock import MagicMock
import pytest, responses, requests, os

@responses.activate
def test_file_upload_success(mocker):
    mocker.patch(
        'os.path.basename',
        return_value="testfile.txt"
    )
    openMock = mocker.patch('builtins.open', return_value=1)
    responses.add(
        responses.PUT,
        "https://testlocation/artifactory/reponame/testfile.txt",
        status=200
    )
    artifactory_request.upload("https://testlocation/artifactory/reponame", "/some/file/location/testfile.txt", {"Test1": ("test", "test")})
    openMock.assert_called_once_with("/some/file/location/testfile.txt", "rb")


@responses.activate
def test_file_upload_5xx_failure(mocker):
    mocker.patch(
        'os.path.basename',
        return_value="testfile.txt"
    )
    openMock = mocker.patch('builtins.open', return_value=1)
    sleepMock = mocker.patch('time.sleep')
    responses.add(
        responses.PUT,
        "https://testlocation/artifactory/reponame/testfile.txt",
        status=500
    )
    with pytest.raises(requests.exceptions.HTTPError) as err_msg:
        artifactory_request.upload("https://testlocation/artifactory/reponame", "/some/file/location/testfile.txt", {"Test1": ("test", "test")})
    assert "Internal Server Error" in str(err_msg)
    openMock.assert_called_once_with("/some/file/location/testfile.txt", "rb")


@responses.activate
def test_file_upload_non_5xx_failure(mocker):
    mocker.patch(
        'os.path.basename',
        return_value="testfile.txt"
    )
    openMock = mocker.patch('builtins.open', return_value=1)
    sleepMock = mocker.patch('time.sleep')
    responses.add(
        responses.PUT,
        "https://testlocation/artifactory/reponame/testfile.txt",
        status=400
    )
    with pytest.raises(requests.exceptions.HTTPError) as err_msg:
        artifactory_request.upload("https://testlocation/artifactory/reponame", "/some/file/location/testfile.txt", {"Test1": ("test", "test")})
    assert "400 Client Error" in str(err_msg)
    sleepMock.assert_not_called()
    openMock.assert_called_once_with("/some/file/location/testfile.txt", "rb")


@responses.activate
def test_file_download_success(mocker):
    mocker.patch(
        'os.path.basename',
        return_value="testfile.txt"
    )
    openMock = mocker.patch('builtins.open', return_value=MagicMock())
    sleepMock = mocker.patch('time.sleep')
    responses.add(
        responses.GET,
        "https://testlocation/artifactory/reponame/some/file/location/test%20file.txt",
        status=200
    )
    artifactory_request.download(
        "https://testlocation/artifactory/reponame//////",
        "///////some/file/location/test file.txt",
        "/tmp",
        {"Test1": ("username","password")}
    )
    sleepMock.assert_not_called()
    file_path = os.path.abspath(os.path.join('/tmp', 'test file.txt'))
    openMock.assert_called_once_with(file_path, "wb")


@responses.activate
def test_file_download_5xx_failures(mocker):
    mocker.patch(
        'os.path.basename',
        return_value="testfile.txt"
    )
    sleepMock = mocker.patch('time.sleep')
    responses.add(
        responses.GET,
        "https://testlocation/artifactory/reponame/some/file/location/test%20file.txt",
        status=500
    )
    with pytest.raises(requests.exceptions.HTTPError) as err_msg:
        artifactory_request.download(
            "https://testlocation/artifactory/reponame",
            "/some/file/location/test file.txt",
            "/tmp",
            {"Test1": ("username","password")}
        )
    assert sleepMock.called, "sleep should be called for 5xx Errors"
    assert "Internal Server Error" in str(err_msg)


@responses.activate
def test_file_download_non_5xx_failures(mocker):
    mocker.patch(
        'os.path.basename',
        return_value="testfile.txt"
    )
    sleepMock = mocker.patch('time.sleep')
    responses.add(
        responses.GET,
        "https://testlocation/artifactory/reponame/some/file/location/test%20file.txt",
        status=400
    )
    with pytest.raises(requests.exceptions.HTTPError) as err_msg:
        artifactory_request.download(
            "https://testlocation/artifactory/reponame",
            "/some/file/location/test file.txt",
            "/tmp",
            {"Test1": ("username","password")}
        )
    sleepMock.assert_not_called()
    assert "400 Client Error" in str(err_msg)
