__copyright__ = "Copyright 2020, McAfee"
__author__ = "balu_thomas@mcafee.com, Shravan_bommu@mcafee.com"

from utils.logger import Log
from lib.cda.api.config import get_config_url
from lib.cda.api.objects.cda_config import CdaConfig
from utils.proteto_exception import ProtetoException


class GetConfig:

    @staticmethod
    def get_config(config, http_get_function, return_object=False):
        """
        Calls getConfig API
        Args:
            config (string): CDA Config id
            http_get_function (function):HTTP GET request function for createPOD URL API.
            return_object (boolean): *Optional* If true we return a
             lib.cda.api.objects.cda_config.CdaConfig object. Defaults to False

        Returns:
            return_dict (dict): A dict with response from the getConfig CDA API.
        """
        Log.info("-- get_config() --")
        if str(config).isdigit():
            param = {"configId": config}
        else:
            param = {"configName": config}
        return_dict = http_get_function(get_config_url, param)
        if return_object:
            if isinstance(return_dict, dict) and return_dict['status_code'] == 200:
                response = return_dict['response']
                return CdaConfig(response)
            else:
                return ProtetoException(return_dict)
        else:
            return return_dict
