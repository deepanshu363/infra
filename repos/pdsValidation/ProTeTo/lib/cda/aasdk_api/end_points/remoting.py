__copyright__ = "Copyright 2020, McAfee"
__author__ = "balu_thomas@mcafee.com"

from utils.logger import Log
from lib.cda.aasdk_api.config import download_directory_url, download_file_url,\
    execute_async_url, get_execute_status_url


class Remoting:

    @staticmethod
    def download_directory(hostname, source_directory, destination_directory, http_post_function):
        """
        AASDK API to download a directory from a machine in the POD to the controller
        Args:
            hostname (string): The hostname of the machine from where the directory has to be downloaded
            source_directory (string): The directory to be downloaded
            destination_directory (string): The directory to which the remote directory has to be downloaded
            http_post_function (function): HTTP POST request function

        Returns:
            response (dict): A dict with keys status, status_code and response_text(api response) to
            corresponding values
            ProtetoException in case of error

        """
        Log.info("-- download_directory() --")
        input_json = {"sourceDir": source_directory, "destinationDir": destination_directory}
        response = http_post_function(url=download_directory_url, json=input_json, params={'hostName': hostname})
        return response

    @staticmethod
    def download_file(hostname, source_file, destination_file, http_post_function):
        """
        AASDK API to download a file from a machine in the POD to the controller
        Args:
            hostname (string): The hostname of the machine from where the directory has to be downloaded
            source_file (string): The file to be downloaded
            destination_file (string): The complete file path including name to which the remote directory has
             to be downloaded
            http_post_function (function): HTTP POST request function

        Returns:
            response (dict): A dict with keys status, status_code and response_text(api response) to
            corresponding values
            ProtetoException in case of error

        """
        Log.info("-- download_directory() --")
        input_json = {"sourceFile": source_file, "destinationFile": destination_file}
        response = http_post_function(url=download_file_url, json=input_json, params={'hostName': hostname})
        return response

    @staticmethod
    def execute_async(hostname, command, timeout, prepend_command, http_post_function):
        """
        AASDK API to execute a command in a POD Machine asynchronously
        Args:
            hostname (string): The hostname of the machine where the command should be executed
            command (string): The command that needs to be executed.
            timeout (int): The max timeout to wait till the command is executed
            prepend_command (boolean): Whether to prepend cmd.exe /c in front of the command. If the machine is Linux
             or Mac, this will be ignored by AASDK
            http_post_function (function): HTTP POST request function

        Returns:
            response (dict): A dict with keys status, status_code and response_text(api response) to
            corresponding values
            ProtetoException in case of error
        """
        Log.info("-- execute_async() --")
        params = {'hostName': hostname, "timeout": timeout, "prependCmd": prepend_command}
        input_json = {"command": command}
        response = http_post_function(url=execute_async_url, json=input_json, params=params)
        return response

    @staticmethod
    def get_execute_status(hostname, pid, start_time, http_get_function):
        """
        AASDK API to get the status of the command that was executed in a POD Machine using executeAsync API
        Args:
            hostname (string): The hostname of the machine where the command should be executed
            pid (string): The Process ID that was received from execute async command
            start_time (string): The start received from execute async command
            http_get_function (function): HTTP GET request function

        Returns:
            response (dict): A dict with keys status, status_code and response_text(api response) to
            corresponding values
            ProtetoException in case of error
        """
        Log.info("-- execute_async() --")
        params = {'hostName': hostname, "PID": pid, "startTime": start_time}
        response = http_get_function(url=get_execute_status_url, params=params)
        return response
