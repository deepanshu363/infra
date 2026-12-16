__copyright__ = "Copyright 2020, McAfee"
__author__ = "abhi_sram@mcafee.com"

from utils.logger import Log
from lib.cda.api.config import execute_async_url
from utils.json_operation import JsonOperation
from lib.cda.api.objects.execute_async import ExecuteAsync as ExA
from utils.proteto_exception import ProtetoException


class ExecuteAsync:

    @staticmethod
    def execute_async(input_data, http_post_function, return_object=False):
        """
            Executes the given command on the leased POD.
            Args:
                input_data (dict): A dict with below keys for ExecuteAsync CDA API
                    POD_number: Number of the POD where the command needs to be executed
                    jobGuid: job guid for pod lease
                    commandLine: command to run
                    hostName: hostname of the VM
                http_post_function (function): HTTP POST request function for ExecuteAsync URL API.
                return_object (boolean): *Optional* If true we return a
                 lib.cda.api.objects.execute_async.ExecuteAsync object. Defaults to False
            Returns:
                A dict mapping keys response_text and status to corresponding values.
                For example:
                {
                    "message": "Operation was successful",
                    "stdOut": "null",
                    "outputFile": "/tmp/NRA/1569273229_02452.log",
                    "PID": 2452,
                    "exitCode": 0,
                    "result": null,
                    "finished": false,
                    "stdErr": "null",
                    "httpStatusCode": 200,
                    "startTime": 1569273229,
                    "success": false,
                    "resultType": "SUCCESS"
                   }
        """
        Log.info("-- execute_async() --")
        if not isinstance(input_data, dict):
            input_data = JsonOperation.get_json(input_data)
        response = http_post_function(url=execute_async_url, json=input_data)
        if return_object:
            if isinstance(response, dict) and response['status_code'] == 200:
                response = response['response']
                return ExA(response)
            else:
                return ProtetoException(response)
        else:
            return response
