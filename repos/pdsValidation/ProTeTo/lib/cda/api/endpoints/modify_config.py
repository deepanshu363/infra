__copyright__ = "Copyright 2020, McAfee"
__author__ = "balu_thomas@mcafee.com, Shravan_bommu@mcafee.com"

from utils.logger import Log
from lib.cda.api.config import modify_config_url
from utils.json_operation import JsonOperation
from utils.proteto_exception import ProtetoException
from lib.cda.api.objects.modify_config import ModifyConfig as MoC


class ModifyConfig:

    @staticmethod
    def modify_config(input_data, http_post_function, return_object=False):
        """
        Calls modifyConfig API
        Args:
            input_data (dict): modifyConfig Request Body.
            http_post_function (function): HTTP POST request function for modifyConfig URL API.
            return_object (boolean): *Optional* If true we return a
             lib.cda.api.objects.modify_config.ModifyConfig object. Defaults to False

        Returns:
            return_dict (dict):  A dict with response from the modifyConfig CDA API.
        """
        Log.info("-- modify_config() --")
        if not isinstance(input_data, dict):
            input_data = JsonOperation.get_json(input_data)
        response = http_post_function(url=modify_config_url, json=input_data)
        if return_object:
            if isinstance(response, dict) and response['status_code'] == 200:
                response = response['response']
                return MoC(response)
            else:
                return ProtetoException(response)
        else:
            return response
