__copyright__ = "Copyright 2023, Trellix"
__author__ = "shravn.bommu@trellix.com"


class PodUsage:
    """
    A Class that represents the return value of PodUsage API.
    """

    def __init__(self, response):
        """

        Args:
            response (dict): The dict having the content of the response (response.text) that is returned by
             the API Service Class
        """
        self.status_code = response.get('status_code', '')
        self.user_id = response.get('UserId', '')
        self.resources = response.get('Resources', '')
        self.status = response.get('status', '')
        if self.status_code == 200:
            response = response.get('response')
            self.user_id = response.get('UserId', '')
            self.resources = response.get('Resources', '')
