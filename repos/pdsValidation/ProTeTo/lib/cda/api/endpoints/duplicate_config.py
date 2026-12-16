__copyright__ = "Copyright 2020, McAfee"
__author__ = "balu_thomas@mcafee.com, Shravan_bommu@mcafee.com"

from utils.logger import Log
from lib.cda.api.config import duplicate_config_url
from utils.json_operation import JsonOperation
from lib.cda.api.objects.duplicate_config import DuplicateConfig as DuC
from utils.proteto_exception import ProtetoException


class DuplicateConfig:

    @staticmethod
    def duplicate_config(input_data, http_post_function, return_object=False):
        """
        Calls duplicateConfig API
        Args:
            input_data (dict):Request json file or dict
            http_post_function (function): HTTP POST request function for createPOD URL API.
            return_object (boolean): *Optional* If true we return a
             lib.cda.api.objects.create_pod.CreatePod object. Defaults to False

        Returns:
            return_dict (dict): A dict with response from the duplicateConfig CDA API.
        """
        Log.info("-- duplicate_config() --")
        if not isinstance(input_data, dict):
            input_data = JsonOperation.get_json(input_data)
        response = http_post_function(url=duplicate_config_url, json=input_data)
        if return_object:
            if isinstance(response, dict) and response['status_code'] == 200:
                response = response['response']
                return DuC(response)
            else:
                return ProtetoException(response)
        else:
            return response
