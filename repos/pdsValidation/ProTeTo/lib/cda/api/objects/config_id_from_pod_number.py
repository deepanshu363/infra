__copyright__ = "Copyright 2021, McAfee"
__author__ = "balu_thomas@mcafee.com"


class ConfigIdFromPodNumber:
    """
    A Class that represents the return value of getConfigIDFromPodNumber API.
    """

    def __init__(self, config_id):
        """

        Args:
            config_id (str): The string having the content of the response (response.text) that is returned by
             the API Service Class
        """
        self.config_id = str(config_id).strip()
