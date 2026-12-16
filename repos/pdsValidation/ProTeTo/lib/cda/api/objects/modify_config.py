__copyright__ = "Copyright 2021, McAfee"
__author__ = "balu_thomas@mcafee.com"


class ModifyConfig:
    """
    A Class that represents the return value of modifyConfig API.
    """

    def __init__(self, response):
        """

        Args:
            response (dict): The dict having the content of the response (response.text) that is returned by
             the API Service Class
        """
        if response['Status'].lower() == 'ok':
            self.status = True
        else:
            self.status = False
