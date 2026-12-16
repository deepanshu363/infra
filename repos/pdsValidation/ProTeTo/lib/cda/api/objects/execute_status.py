__copyright__ = "Copyright 2021, McAfee"
__author__ = "balu_thomas@mcafee.com"


class ExecuteStatus:
    """
    A Class that represents the return value of WaitForExecuteStatus API.
    """

    def __init__(self, response):
        """

        Args:
            response (dict): The dict having the content of the response (response.text) that is returned by
             the API Service Class
        """
        self.status = response['success']
        self.start_time = response['startTime']
        self.pid = response['PID']
        self.output = response['stdOut']
        self.http_status_code = response['httpStatusCode']
        self.exit_code = response['exitCode']
        self.finished = response['finished']
        self.result_type = response['resultType']
        self.result = response['result']
        self.error = response['stdErr']
