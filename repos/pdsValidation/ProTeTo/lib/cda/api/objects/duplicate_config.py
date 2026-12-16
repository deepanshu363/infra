__copyright__ = "Copyright 2021, McAfee"
__author__ = "balu_thomas@mcafee.com"


class DuplicateConfig:
    """
    A Class that represents the return value of duplicateConfig API.
    """

    def __init__(self, response):
        """

        Args:
            response (dict): The dict having the content of the response (response.text) that is returned by
             the API Service Class
        """
        response = response['Content']
        self.config_id = response['ConfigId']
