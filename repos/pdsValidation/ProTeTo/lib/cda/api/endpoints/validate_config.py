__copyright__ = "Copyright 2023, Trellix"
__author__ = "shravan.bommu@trellix.com"

from utils.logger import Log
from lib.cda.api.config import validate_config_url
from utils.json_operation import JsonOperation
from utils.proteto_exception import ProtetoException
from lib.cda.api.objects.validate_config import ValidateConfig as Vlp


class ValidateConfig:

    @staticmethod
    def validate_config(input_data, http_post_function):
        """
        Calls validateConfig API
        Args:
            input_data (file/dict): Request json file or dict
            http_post_function (function): HTTP POST request function for createPOD URL API.
             lib.cda.api.objects.validate_config.validateConfig object. Defaults to False

        Returns:
            return_dict (dict): A dict with response from the validateConfig CDA API.
        """

        Log.info("-- validate_config() --")
        if not isinstance(input_data, dict):
            input_data = JsonOperation.get_json(input_data)
        response = http_post_function(url=validate_config_url, json=input_data)
        if response:
            if isinstance(response, dict) and (response['status_code'] == 202 or response['status_code'] == 500):
                response = response['response']
                if not isinstance(response, dict):
                    response = JsonOperation.get_json(response)
                response = Vlp(response)
                return response
            else:
                return ProtetoException(response)
        else:
            return response
