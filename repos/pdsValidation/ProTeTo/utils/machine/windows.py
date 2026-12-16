__copyright__ = "Copyright 2020, McAfee"
__author__ = "balu_thomas@mcafee.com"

from utils.logger import Log
from utils.machine.machine import Machine


class Windows(Machine):
    """
    A class that represents a Windows Machine
    """
    def __init__(self, ip=None, username=None, password=None, local=False, connection_type='power_shell'):
        """
        Args:
            ip (string): The IP address or the hostname of the machine
            username (string): The username that should be used to connect to the machine.
            password (string): The password that should be used to connect to the machine
            local (boolean): The flag that says we need to interact with local machine. Defaults to *False*.
                If this flag is True we will not use any connection parameters like ip, username etc.
            connection_type (str): The type of connection we need to establish with the remote server.
                Defaults to *power_shell*. Supported values are *ssh* and *power_shell*
        """
        Log.info("-- Windows() --")
        super().__init__(ip=ip, username=username, password=password, local=local, connection_type=connection_type)
