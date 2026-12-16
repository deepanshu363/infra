__copyright__ = "Copyright 2022, Trellix"
__author__ = "shravan.bommu@trellix.com"

from utils.logger import Log
from utils.power_shell_connection import PowerShellConnection
from utils.ssh_connection import SshConnection
from utils.proteto_exception import ProtetoException
from utils.helper_util.config import *


class HelperUtility:
    """
    HelperUtility class helpful to reduce the effort in  the repeat tasks like copy the same file to multiple machines.
    Update config file with the details and then run file.
    Features supported: copy of file multiple machine of any OS.
    """
    def __init__(self):
        self.process_input_data()

    def process_input_data(self):
        """ this method reads the config file and calls the right helper method based on the command"""
        for data in input_data:
                if data["os"] == "win" and data["command"] == "send_file":
                    self.send_file_to_windows(data["ip_list"], data["username"], data["password"])
                elif (data["os"] == "mac" or data["os"] == "linux") and data["command"] == "send_file":
                    destination_file = mac_destination if data["os"] == "mac" else linux_destination
                    self.send_file_linux(data["ip_list"],  data["username"], data["password"], destination_file)

    @staticmethod
    def send_file_linux(ip_list, username, password, destination_file):
        """
        A function that can be used to send a file to linux and mac remote machine
        Source file location picked from config.py
        Args:
            ip_list (string): List of Ip addresses.
            destination_file (string): The destination path.
            username (string): Username of the machine.
            password (string): Password of the machine.
        Returns:
            0 on pass
            ProtetoException on failure
        """
        source = source_file
        destination = destination_file
        for ip in ip_list:
            try:
                con_obj = SshConnection(ip, username, password)
                con_obj.connect()
                output = con_obj.send_file(source, destination)
                con_obj.disconnect()
                if output == 0:
                    Log.info("File copied successfully to {} location {}".format(ip, destination_file))
                else:
                    Log.error("File Copy failed to {} location {}".format(ip, destination_file))
            except Exception as err:
                Log.error('Exception while sending file {}'.format(err))

    @staticmethod
    def send_file_to_windows(ip_list, username, password):
        """
            A function that can be used to send a file to linux remote machine
            Source file location picked from config.py
            win_destination picked from config.py
            Args:
                ip_list (list): List of Ip addresses.
                username (string): Username of the machine.
                password (string): Password of the machine.
            Returns:
                0 on pass
                ProtetoException on failure
        """
        for ip in ip_list:
            try:
                con_obj = PowerShellConnection(ip, username, password)
                con_obj.connect()
                source = source_file
                output = con_obj.send_file(source, win_destination)
                con_obj.disconnect()
                if output == 0:
                    Log.info("File copied successfully to {} location {}".format(ip, win_destination))
                else:
                    Log.error("File Copy failed to {} location {}".format(ip, win_destination))
            except Exception as err:
                Log.error('Exception while sending file {}'.format(err))



def main():
    Log.info('------------------------------ Main() ------------------------------')
    HelperUtility()


if __name__ == '__main__':
    main()

