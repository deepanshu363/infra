import platform
import sys
import os
import re


def get_dir_path(file_name):
    file_abs_path = os.path.abspath(file_name)
    file_dir_path = os.path.dirname(file_abs_path)
    print(file_abs_path)
    dir_path = os.path.dirname(file_dir_path)
    return dir_path


def validate_requirements():
    print("Checking initial requirements...")
    assert sys.version_info >= (3, 8), 'Minimum Python 3.8 is required, please install python version >= 3.8'
    pip_version_check_command = 'pip -V > pip_version.txt'
    os.system(pip_version_check_command)
    with open('pip_version.txt', 'r') as file:
        file_data = file.read().replace('\n', '')
        search_val = file_data.find('not found')
        assert search_val == -1, 'pip not installed, please install pip and retry'


def set_up_environment():
    validate_requirements()
    root_dir = get_dir_path('setup.py')
    current_platform = platform.system()
    if current_platform == 'Windows':
        print('Found Windows System, setting up the system, this may take sometime...')
        pkg_install_cmd = 'pip install -r ' + root_dir + '\\ProTeTo\\requirements.txt'
        os.system(pkg_install_cmd)
        bat_script_path = root_dir + '\\scripts\\prepare_env.bat'
        command = bat_script_path + ' ' + root_dir + '\\ProTeTo'
        os.system(command)
        print("Please open a new terminal")
    elif current_platform == 'Linux':
        print("Found Linux System, setting up the system, this may take sometime...")
        pkg_install_cmd = 'pip install -r ' + root_dir + '/ProTeTo/requirements.txt'
        os.system(pkg_install_cmd)
        sh_script_path = root_dir + '/scripts/prepare_env.sh'
        command = 'bash ' + sh_script_path + ' ' + root_dir + '/ProTeTo'
        os.system(command)
        print("Please open a new terminal or execute => source /home/<user>/.bashrc")


if __name__ == '__main__':
    set_up_environment()
