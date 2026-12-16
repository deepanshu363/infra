__copyright__ = "Copyright 2020, McAfee"
__author__ = "shravan_bommu@mcafee.com"

from utils.logger import Log
from lib.cda.api.config import wait_for_execute_status_url
from utils.json_operation import JsonOperation
from lib.cda.api.objects.execute_status import ExecuteStatus
from utils.proteto_exception import ProtetoException


class WaitForExecuteStatus:

    @staticmethod
    def wait_for_execute_status(input_data, http_post_function, return_object=False):
        """
            Executes the given command on the after the ExecuteAsync call.
            Args:
                input_data (dict): A dict with below keys for ExecuteAsync CDA API
                    POD_number: Number of the POD where the command needs to be executed
                    jobGuid: job guid for pod lease
                    "startTime" : "enter start time from response of ExecuteAsync",
                    "pid": "enter pid from response of ExecuteAsync",
                    "timeOut": 60,
                    "hostName" : "hostname"}
                http_post_function (function): HTTP POST request function for WaitForExecuteStatus URL API.
                return_object (boolean): *Optional* If true we return a
                 lib.cda.api.objects.execute_status.ExecuteStatus object. Defaults to False
            Returns:
                A dict mapping keys response_text and status to corresponding values.
                For example:
                {
                    "message": "Operation was successful",
                    "stdOut": response of the executed cmd,
                    "outputFile": "C:/Automation/NRA/Logs/1605693468_06664.log",
                    "PID": 6664,
                    "exitCode": 0,
                    "result": response of the executed cmd,
                    "finished": true,
                    "stdErr": response of the executed cmd,
                    "httpStatusCode": 200,
                    "startTime": 1605693468,
                    "success": true,
                    "resultType": "SUCCESS"
                }
        """
        Log.info("-- wait_for_execute_status() --")
        if not isinstance(input_data, dict):
            input_data = JsonOperation.get_json(input_data)
        response = http_post_function(url=wait_for_execute_status_url, json=input_data)
        if return_object:
            if isinstance(response, dict) and response['status_code'] == 200:
                response = response['response']
                return ExecuteStatus(response)
            else:
                return ProtetoException(response)
        else:
            return response
