__copyright__ = "Copyright 2020, McAfee"
__author__ = "Shravan_bommu@mcafee.com"

from utils.logger import Log
from lib.cda.api.config import get_config_id_from_pod_num_url
from lib.cda.api.objects.config_id_from_pod_number import ConfigIdFromPodNumber
from utils.proteto_exception import ProtetoException


class GetConfigIDFromPODNumber:

    @staticmethod
    def get_config_id_from_pod_num(pod_num, http_get_function, return_object=False):
        """
        Calls getConfigIdFromPodNumber API
        Args:
            pod_num (string): CDA POD Number
            http_get_function (function):HTTP GET request function for getConfigIDFromPodNumber URL API.
            return_object (boolean): *Optional* If true we return a
                 lib.cda.api.objects.config_id_from_pod_number.ConfigIdFromPodNumber object. Defaults to False

        Returns:
            return_dict (dict): A dict with response from the getConfigIDFromPodNumber CDA API.
        """
        Log.info("-- get_config_id_from_pod_num() --")
        param = {"podNum": pod_num}
        return_dict = http_get_function(get_config_id_from_pod_num_url, param)
        if return_object:
            if isinstance(return_dict, dict) and return_dict['status_code'] == 200:
                response = return_dict['response']
                return ConfigIdFromPodNumber(response)
            else:
                return ProtetoException(return_dict)
        else:
            return return_dict
