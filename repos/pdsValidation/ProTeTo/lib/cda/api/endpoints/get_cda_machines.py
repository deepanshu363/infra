__copyright__ = "Copyright 2020, McAfee"
__author__ = "Shravan_bommu@mcafee.com"

from utils.logger import Log
from lib.cda.api.config import get_cda_machines_url
from utils.proteto_exception import ProtetoException
from lib.cda.api.objects.cda_machines import CdaMachines


class GetCDAMachines:

    @staticmethod
    def get_cda_machines(http_get_function, return_object=False):
        """
        Calls getCDAMachines API
        Args:
            http_get_function (function):HTTP GET request function for createPOD URL API.
            return_object (boolean): *Optional* If true we return a
                 lib.cda.api.objects.execute_async.ExecuteAsync object. Defaults to False

        Returns:
            return_dict (dict): A dict with response from the getCDAMachines CDA API.
        """
        Log.info("-- get_config() --")
        return_dict = http_get_function(get_cda_machines_url)
        if return_object:
            if isinstance(return_dict, dict) and return_dict['status_code'] == 200:
                response = return_dict['response']
                return CdaMachines(response)
            else:
                return ProtetoException(return_dict)
        else:
            return return_dict
