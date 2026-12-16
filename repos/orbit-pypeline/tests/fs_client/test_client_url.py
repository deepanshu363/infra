from orbit_pypeline.lib.signing.fs_client.utils.url import get_signing_server, geturl
import pytest


@pytest.mark.parametrize("sign_type, expected_server", [
    # MacOS cases
    ("mac_osx_bin_sign", "macos"),
    ("mac_osx_pkg_sign", "macos"),
    # Linux cases
    ("linux_kernel_sign", "linux"),
    ("rpm_sign", "linux"),
    ("deb_sign", "linux"),
    ("elf_sign", "linux"),
    # Windows/Default cases
    ("windows_sign", "windows"),
    ("random_string", "windows"),
    ("", "windows"),
    (None, "windows"),
])
def test_get_signing_server(sign_type, expected_server):
    assert get_signing_server(sign_type) == expected_server


@pytest.mark.parametrize("server, var_name", [
    ("windows", "FS_WINDOWS_SIGNING_SERVER_URL"),
    ("macos", "FS_MAC_SIGNING_SERVER_URL"),
    ("linux", "FS_LINUX_SIGNING_SERVER_URL"),
])
def test_geturl_success(mocker, server, var_name):
    get_value = mocker.patch(
        'orbit_pypeline.lib.common.config.get_value',
        return_value='https://MOCK_URL'
    )
    result = geturl(server, 'MOCK_ENDPOINT')
    assert result == 'https://MOCK_URL:4567/MOCK_ENDPOINT'
    get_value.assert_called_once_with(var_name)


def test_geturl_error():
    with pytest.raises(KeyError, match="Unknown signing server type 'invalid'"):
        geturl('invalid', 'MOCK_ENDPOINT')
