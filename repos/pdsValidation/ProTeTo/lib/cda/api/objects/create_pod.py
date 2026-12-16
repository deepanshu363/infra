__copyright__ = "Copyright 2021, McAfee"
__author__ = "balu_thomas@mcafee.com"


class CreatePod:
    """
    A Class that represents the return value of createPod API.
    """

    def __init__(self, response):
        """

        Args:
            response (dict): The dict having the content of the response (response.text) that is returned by
             the API Service Class
        """
        response = response['Content']
        self.job_id = response['JobGuid']
        self.status = response['Status']
        self.config_id = response['Config_Id']
        self.config_name = response['Config_Name']
