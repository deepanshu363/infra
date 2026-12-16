__copyright__ = "Copyright 2020, McAfee"
__author__ = "Abhi_SRam@McAfee.com"

from utils.logger import Log
from lib.ede.api.config import available_keys


class AvailableKeys:

    @staticmethod
    def available_keys_api(http_get_function):
        """
        Obtains the available keys.
        Args:
            http_get_function (function): HTTP GET request function for getting available keys.
        Returns:
            It return a list of available keys in the EDE
            For example:
            [{"key":"9D"},{"key":"D9"},{"key":"0E"}]
        """
        Log.info("-- available_keys_api() --")
        response_txt = http_get_function(available_keys, ssl_verify=False)
        return response_txt
