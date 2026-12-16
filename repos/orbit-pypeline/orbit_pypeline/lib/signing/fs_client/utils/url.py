from orbit_pypeline.lib.common import config
from orbit_pypeline.lib.signing.fs_client.utils import port

# This dictionary maps the name of the signing servers
# to the radar build configuration variables that are
# expected to contain their corresponding url.
servers = {
    'windows': 'FS_WINDOWS_SIGNING_SERVER_URL',
    'macos': 'FS_MAC_SIGNING_SERVER_URL',
    'linux': 'FS_LINUX_SIGNING_SERVER_URL',
}


def geturl(server, endpoint):
    var_name = servers.get(server, None)
    if var_name is None:
        raise KeyError(f"Unknown signing server type '{server}'.")
    server_url = config.get_value(var_name)
    return server_url + ":" + port + '/' + endpoint


def get_signing_server(sign_type):
    server = 'windows'
    if sign_type in ['mac_osx_bin_sign', 'mac_osx_pkg_sign']:
        server = 'macos'
    elif sign_type in ['linux_kernel_sign', 'rpm_sign', 'deb_sign', 'elf_sign']:
        server = 'linux'
    return server
