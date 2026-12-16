__copyright__ = "Copyright 2023, Trellix"
__author__ = "shravn.bommu@trellix.com"


class ValidateConfig:
    """
    A Class that represents the return value of ValidateConfig API.
    """

    def __init__(self, response):
        """

        Args:
            response (dict): The dict having the content of the response (response.text) that is returned by
             the API Service Class
        """
        self.status = response['Status']
        self.message = response.get('Message', '')
        self.status_message = response.get('StatusMessage', '')
        self.user_warnings = response.get('userWarnings', '')
        self.user_errors = response.get('userErrors', '')

