from orbit_pypeline.lib.common.os import is_posix
import os

temp_folder_posix = '/tmp'
temp_folder_windows = 'C:\\Windows\\TEMP'
temp_folder = temp_folder_posix if is_posix() else temp_folder_windows

# ensure netrc is unset. this stops `requests` from using the credentials
# that were used to download the pypi dependencies from artifactory.
# if the user needs to interact with artifactory they should use a different identity.
os.environ['NETRC'] = ''
