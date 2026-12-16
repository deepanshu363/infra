__copyright__ = "Copyright 2020, McAfee"
__author__ = "Shravan_bommu@mcafee.com"

from utils.logger import Log
from lib.cda.nra.config import *


class Remoting:

    @staticmethod
    def nra_sync_execute(input_data, http_post_function):
        """
        Starting a process synchronously (use this for short-lived processes only as NRA will block until
        the process completes):
        Args:
            input_data (str): Payload to NRA execute API
            http_post_function (str): HTTP POST request function

        Returns:
            response(dict): A dict with keys status, status_code and response_text(api response)
            Example api response:   First line will be JSON.
                                    Blank Line
                                    StdOut + StdErr from command.
        """
        Log.info("-- nra_sync_execute() --")

        response = http_post_function(url=nra_sync_url, data=input_data)
        return response

    @staticmethod
    def nra_async_execute(input_data, http_post_function):
        """
        Starting a process asynchronously:
        the process completes):
        Args:
            input_data (str): Payload to NRA execute API
            http_post_function (str): HTTP POST request function

        Returns:
            response(dict): A dict with keys status, status_code and response_text(api response)
            Example api response:  {"PID" : 9464,"StartTime" : 1603325587,"OutputFile" :
                                    "C:/Automation/NRA/logs/1603325587_09464.log"}
        """
        Log.info("-- nra_async_execute() --")

        response = http_post_function(url=nra_async_url, data=input_data)
        return response

    @staticmethod
    def get_status_of_async_call(pid, start_time, http_get_function):
        """
        Getting the status of an asynchronous call
        the process completes):
        Args:
            pid (str): pid value in Aysnc response
            starttime (str): Start time of Aysnc call
            http_get_function (str): HTTP GET request function

        Returns:
            response(dict): A dict with keys status, status_code and response_text(api response)
            Example api response:  {"PID" : 9464,"StartTime" : 1603325587,"FinishTime" : 1603325587,"OutputFile" :
                        "C:/Automation/NRA/logs/1603325587_09464.log","Finished" : true,"ReturnCode" : 0}
        """
        Log.info("-- get_status_of_async_call() --")
        headers = {"pid":pid, "starttime": start_time}
        response = http_get_function(url=get_nra_async_status_url, headers=headers)
        return response

    @staticmethod
    def downloading_a_file(filename, http_get_function):
        """
        Getting the status of an asynchronous call
        the process completes):
        Args:
            filename (str): Headers:  filename   (From the 'OutputFile' fully-qualified path)
            http_get_function (str): HTTP GET request function

        Returns:
            response(dict): A dict with keys status, status_code and response_text( binary blob)
        """
        Log.info("-- downloading_a_file() --")
        headers = {"filename": filename}
        response = http_get_function(url=nra_copy_file_url, headers=headers)
        return response
