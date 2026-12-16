__copyright__ = "Copyright 2020, McAfee"
__author__ = "Mayank_Mishra@McAfee.com"

from utils.logger import Log
from lib.cda.api.config import get_lease_list_url


class GetLeaseList:

    @staticmethod
    def get_lease_list(config_id, http_get_function):
        """
        Calls getLeaseListForConfig API
        Args:
            config_id (string): CDA Config id
            http_get_function (function):HTTP GET request function for getLeaseListForConfig URL API.

        Returns:
            return_dict (dict): A dict with response from the getLeaseListForConfig CDA API.
        """
        Log.info("-- get_lease_list() --")
        param = {'configId': config_id}
        return_dict = http_get_function(get_lease_list_url, params=param)
        return return_dict
