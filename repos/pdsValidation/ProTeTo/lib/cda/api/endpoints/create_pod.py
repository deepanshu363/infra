__copyright__ = "Copyright 2020, McAfee"
__author__ = "balu_thomas@mcafee.com, Shravan_bommu@mcafee.com"

from utils.logger import Log
from lib.cda.api.config import create_config_url
from utils.json_operation import JsonOperation
from utils.proteto_exception import ProtetoException
from lib.cda.api.objects.create_pod import CreatePod as CrP


class CreatePod:

    @staticmethod
    def create_pod(input_data, http_post_function, return_object=False):
        """
        Calls createPOD API
        Args:
            input_data (file/dict): Request json file or dict
            http_post_function (function): HTTP POST request function for createPOD URL API.
            return_object (boolean): *Optional* If true we return a
             lib.cda.api.objects.create_pod.CreatePod object. Defaults to False

        Returns:
            return_dict (dict): A dict with response from the createPod CDA API.
        """

        Log.info("-- create_pod() --")
        if not isinstance(input_data, dict):
            input_data = JsonOperation.get_json(input_data)
        response = http_post_function(url=create_config_url, json=input_data)
        if return_object:
            if isinstance(response, dict) and response['status_code'] == 202:
                response = response['response']
                return CrP(response)
            else:
                return ProtetoException(response)
        else:
            return response
