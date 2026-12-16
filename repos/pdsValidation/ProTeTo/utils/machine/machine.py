__copyright__ = "Copyright 2020, McAfee"
__author__ = "balu_thomas@mcafee.com"

from platform import system
import subprocess
import shlex

from utils.logger import Log
from utils.ssh_connection import SshConnection
from utils.power_shell_connection import PowerShellConnection


class Machine:
    """
    A class that can used to interact with different Machines. We can send commands, send files etc to remote or
    local machines using this class.
    """

    def __init__(self, ip=None, username=None, password=None, local=False, connection_type='ssh'):
        """

        Args:
            ip (string): The IP address or the hostname of the machine
            username (string): The username that should be used to connect to the machine.
            password (string): The password that should be used to connect to the machine
            local (boolean): The flag that says we need to interact with local machine. Defaults to *False*.
                If this flag is True we will not use any connection parameters like ip, username etc.
            connection_type (str): The type of connection we need to establish with the remote server.
                Defaults to *ssh*. Supported values are *ssh* and *power_shell*
        """
        Log.info("-- System() --")
        self.__ip = ip
        self.__username = username
        self.__password = password
        self.__connection = None
        self.__local_system = local
        self.__connection_type = connection_type
        self.__os = None
        if not self.get_ip():
            self.__set_local(True)
        if not local:
            self.connect()
        self.get_os()

    def get_ip(self):
        """
        Getter function that will return the IP address of the machine
        Returns:
            A String representing the machine IP address or its hostname.
            None for local machine
        """
        return self.__ip

    def get_username(self):
        """
        Getter function that will return the username with which we login to the machine
        Returns:
            A String representing the username.
            None for local machine
        """
        return self.__username

    def get_password(self):
        """
        Getter function that will return the password with which we login to the machine
        Returns:
            A String representing the password.
            None for local machine
        """
        return self.__password

    def get_os(self, force=False):
        """
        Getter function that will return the OS name of the machine
        Returns:
            A String representing the OS name. Valid values will be *Windows*, *Linux* and *Mac*.
        """
        if self.__os and not force:
            return self.__os
        if self.is_local_system():
            os_name = system()
            if os_name == 'Darwin':
                self.set_os('Mac')
            else:
                self.set_os(os_name)
        else:
            # check for Linux
            response = self.execute_cmd('uname -a')
            if response['status'] and response['response'].lower().contains('linux'):
                self.set_os('Linux')
            elif response['status']:
                self.set_os('Mac')
            else:
                # check for Windows
                response = self.execute_cmd('ver')
                if response['status'] and response['response'].lower().contains('windows'):
                    self.set_os('Windows')
                else:
                    self.set_os('Others')

        return self.__os

    def is_local_system(self):
        """
        A function to check if the machine is local system or not
        Returns:
            True for local system
            False for remote machine
        """
        if self.__local_system:
            return True
        else:
            return False

    def get_connection(self):
        """
        A getter function that will return the connection object used to connect to the machine.
        Returns:
            Either SshConnection object or PowerShellConnection object.
        """
        return self.__connection

    def get_connection_type(self):
        """
        Getter function that returns the connection type required for this machine
        Returns:
            A String representing the connection type requested by user.
            Valid values will be 'ssh', or 'power_shell' or 'None'
        """
        return self.__connection_type

    def set_connection(self, connection_object):
        """
        Setter function to set the connection object for the machine
        Args:
            connection_object (SshConnection or PowerShellConnection): The connection object required for the machine

        Returns:
            None
        """
        self.__connection = connection_object

    def set_os(self, os_name):
        """
        Setter function to set the OS name of the machine
        Args:
            os_name (string): The name of the OS of the machine

        Returns:
            None
        """
        self.__os = os_name

    def connect(self, timeout=240):
        """
        The function that can be used to initiate the connection with the remote machine.
        Args:
            timeout (int): *Optional* parameter which defines the timeout while trying to connect to the remote machine
                Defaults to *240 seconds*

        Returns:
            None
        """
        Log.info("-- connect() --")
        if self.get_connection_type() == 'ssh':
            obj = SshConnection(self.get_ip(), self.get_username(), self.get_password(), timeout)
            self.set_connection(obj)
            self.get_connection().connect()
        elif self.get_connection_type() in ['power_shell', 'powershell']:
            obj = PowerShellConnection(self.get_ip(), self.get_username(), self.get_password(), timeout)
            self.set_connection(obj)
            self.get_connection().connect()

    def execute_cmd(self, command, timeout=240):
        """
        The function that can be used to execute any command in the machine. Machine can be remote or local.
        Args:
            command (string): The command that needs to be executed in the machine
            timeout (int): *Optional* parameter for setting the timeout while executing command.

        Returns:
            A *dict* which will have the response of the command executed in the machine.
            Sample: {'status': True, 'output': 'output from command', 'error': 'error messages'}
        """
        Log.info("-- execute_cmd() --")
        if self.is_local_system():
            completed_process = subprocess.run(shlex.split(command), capture_output=True, timeout=timeout)
            response = {}
            if completed_process.returncode == 0:
                response['status'] = True
            response['output'] = completed_process.stdout
            response['error'] = completed_process.stderr
            return response
        else:
            response = self.get_connection().execute_cmd(command, timeout)
            Log.debug(response)
            return response

    def __set_local(self, param):
        """
        Internal private function that sets the flag for local machine
        Args:
            param (boolean): The flag either *True* or *False* to mention the machine is local or not.

        Returns:
            None
        """
        self.__local_system = param

    def is_connected(self):
        """
        Function to check if the connection to this machine is active or not
        Returns:
            True if connection is active
            False if connection is not active
        """
        Log.info("-- is_connected() --")
        return self.get_connection().is_connected()

    def disconnect(self):
        """
        This function can be used to disconnect from the machine
        Returns:
            0 for Pass
        """
        Log.info("-- disconnect() --")
        if self.is_connected():
            self.get_connection().disconnect()
            Log.info("Disconnected from the Host.")
        return 0
