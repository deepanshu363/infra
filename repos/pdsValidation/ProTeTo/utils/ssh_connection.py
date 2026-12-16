__copyright__ = "Copyright 2020, McAfee"
__author__ = "balu_thomas@mcafee.com"

import paramiko

from utils.logger import Log
from utils.proteto_exception import ProtetoException


class SshConnection:
    """
     A class that will provide all functionality related to SSH Connection. We use Python Paramiko library here.
    """

    def __init__(self, ip, username, password, timeout=240):
        """

        Args:
            ip (string): The ip address or the name of the remote machine (server/client/others) to which we need
                to connect
            username (string): The username
            password (string): The password
            timeout (int): *Default* is 240 seconds
        """
        Log.info("-- SshConnection() --")
        self.ip = ip
        self.username = username
        self.password = password
        self.timeout = timeout
        self.client = paramiko.SSHClient()
        self.client.set_missing_host_key_policy(paramiko.AutoAddPolicy)

    def connect(self):
        """
        Function that will initiate connection to the remote machine
        Returns:
            0 on pass
        """
        Log.info("-- connect() --")
        self.client.connect(hostname=self.ip, username=self.username,
                            password=self.password, timeout=self.timeout)
        Log.info("Connected with the remote host.")
        return 0

    def is_connected(self):
        """
        Function to check the connection to the machine is active
        Returns:
            True if connection is active
            False if connection is not active
        """
        Log.info("-- is_connected() --")
        if self.client.get_transport() is not None and self.client.get_transport().is_active():
            Log.info("Connection is Active.")
            return True
        else:
            return False

    def disconnect(self):
        """
        The function that can be used to terminate the connection with remote machine.
        Returns:
            0 on pass
        """
        Log.info("-- disconnect() --")
        if self.is_connected():
            self.client.close()
            Log.info("Disconnected from the Host.")
        return 0

    def reconnect(self):
        """
        This function can be used to refresh the connection. This will internally call disconnect and connect functions.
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

    def execute_cmd(self, cmd, timeout=None):
        """
        A function that can be used to execute commands on the remote machine.
        Args:
            cmd (string): The command that needs to be executed.
            timeout (int): *Defaults* to None

        Returns:
            A dict with status and output and error message. E.g.: {'status': True, 'output': stdout, 'error': stderr}
        """
        Log.info("-- execute_cmd() --")
        if timeout is None:
            timeout = self.timeout
        if isinstance(cmd, str):
            stdin, stdout, stderr = self.client.exec_command(command=cmd, timeout=timeout)
            stderr = "".join(stderr.readlines())
            stdout = "".join(stdout.readlines())
            if len(stderr) != 0:
                return {'status': False, 'error': stderr, 'output': stdout}
            else:
                return {'status': True, 'output': stdout, 'error': stderr}
        else:
            msg = "Provide valid string command."
            Log.error(msg)
            return {'status': False, 'error': msg, 'output': None}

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
        try:
            sftp = self.client.open_sftp()
            sftp.put(source, destination)
            sftp.close()
            Log.info("File Copied")
            return 0
        except Exception as err:
            return ProtetoException("Exception while copying file to remote server. {}".format(err))

    def get_file(self, source, destination):
        """
        A function that can be used to download a file from Remote Machine to Local Machine
        Args:
            source (string): The source file path
            destination (string): The destination file path.

        Returns:
            0 for success
            ProtetoException for failure

        """
        Log.info("-- get_file() --")
        try:
            sftp = self.client.open_sftp()
            sftp.get(source, destination)
            sftp.close()
            Log.debug("File Downloaded")
            return 0
        except Exception as err:
            return ProtetoException("Exception while downloading file from remote machine. {}".format(err))

    def __del__(self):
        """
        Destructor, it will try to disconnect the session is the session is active.
        Returns:
            None
        """
        Log.info("-- __del__() --")
        if self.is_connected():
            self.disconnect()
