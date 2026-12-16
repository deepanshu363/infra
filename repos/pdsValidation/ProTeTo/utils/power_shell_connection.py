__copyright__ = "Copyright 2020, McAfee"
__author__ = "balu_thomas@mcafee.com"

from pypsrp.client import Client
from pypsrp.powershell import RunspacePool
from pypsrp.complex_objects import RunspacePoolState

from utils.logger import Log
from utils.proteto_exception import ProtetoException


class PowerShellConnection:
    """
     A class that will provide all functionality related to PowerShell Connection. We use Python Pypsrp library here.
    """
    def __init__(self, ip, username, password, timeout=240, no_proxy=True, use_ssl=False):
        """

        Args:
            ip (string): The ip address or the hostname of the remote machine
            username (string): The username
            password (string): The password
            timeout (int): *Optional* Timeout, defaults to *240 seconds*
            no_proxy (boolean): *Optional* Whether to use system proxy or not while connecting to remote server.
                Defaults to *True*.
            use_ssl (boolean): *Optional* Whether to connect over http or https. Defaults to *True*
        """
        Log.info("-- PowerShellConnection() --")
        self.ip = ip
        self.username = username
        self.password = password
        self.timeout = timeout
        self.use_proxy = no_proxy
        self.use_ssl = use_ssl
        self.client = None

    def connect(self):
        """
        Function to connect to a machine using PowerShell
        Returns:
            0 on pass
        """
        Log.info("-- connect() --")
        self.client = Client(self.ip, username=self.username, password=self.password, no_proxy=self.use_proxy,
                             ssl=self.use_ssl, connection_timeout=self.timeout)
        return 0

    def execute_cmd(self, command):
        """
        Function to execute command on a remote machine using PowerShell
        Args:
            command (string): The command to be executed

        Returns:
            A dict with status and output and error message. E.g.: {'status': True, 'output': stdout, 'error': stderr}
            ProtetoException for error
        """
        Log.info("-- execute_cmd() --")
        if self.client:
            output = {}
            stdout, stderr, rc = self.client.execute_cmd(command)
            if len(stderr):
                output['status'] = False
            else:
                output['status'] = True
            output['output'] = "{}".format(stdout)
            output['error'] = "{}".format(stderr)
            return output
        else:
            ProtetoException("Please Connect to the machine first")

    def send_file(self, source, destination):
        """
        A function that can be used to send a file to remote machine
        Args:
            source (string): The source file location path
            destination (string): The destination path

        Returns:
            0 on pass
            ProtetoException on failure
        """
        Log.info("-- send_file() --")
        if self.client:
            self.client.copy(source, destination)
            Log.info("File Copied")
        else:
            return ProtetoException("Please Connect to the machine first")
        return 0

    def disconnect(self):
        """
        The function can be used to disconnect from the remote server. This is just a placeholder as the underlying
        library does not need explicit disconnection.
        Returns:
            0 on pass
        """
        Log.info("-- disconnect() --")
        Log.debug(RunspacePool(self.client.wsman).state)
        return 0

    def is_connected(self):
        """
       Function to check the connection to the machine is active
       Returns:
           True if connection is active
           False if connection is not active
       """
        Log.info("-- is_connected() --")
        if RunspacePool(self.client.wsman).state != RunspacePoolState.DISCONNECTED:
            Log.info("Connection is Active.")
            return True
        else:
            return False

    def reconnect(self):
        """
        This function can be used to refresh the connection. This will internally call connect and disconnect functions.
        Returns:
            0 on pass
            1 on fail
        """
        Log.info("-- reconnect() --")
        if self.is_connected():
            self.disconnect()
        if self.connect() == 0:
            Log.info("Reconnected to the server.")
            return 0
        else:
            Log.error("Error while reconnecting.")
            return 1

    def get_file(self, source, destination):
        """
        Function to download a file from the remote machine to the local system.
        Args:
            source (string): The source file location in the remote machine.
            destination (string): The destination path in the local system.

        Returns:
            0 on pass
            ProtetoException on failure.
        """
        Log.info("-- get_file() --")
        if self.client:
            self.client.fetch(source, destination)
            Log.info("File Downloaded")
        else:
            return ProtetoException("Please Connect to the machine first")
        return 0
