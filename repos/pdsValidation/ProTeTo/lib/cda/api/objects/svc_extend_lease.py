__copyright__ = "Copyright 2023, Trellix"
__author__ = "shravn.bommu@trellix.com"


class SVCExtendLease:
    """
    A Class that represents the return value of SVCExtendLease API.
    """

    def __init__(self, response):
        """

        Args:
            response (dict): The dict having the content of the response (response.text) that is returned by
             the API Service Class
        """
        self.success = response.get('Success', '')
        self.status_code = response.get('StatusCode', '')
        self.status_message = response.get('StatusMessage', '')
        self.ret_object = response.get('retObject', '')
