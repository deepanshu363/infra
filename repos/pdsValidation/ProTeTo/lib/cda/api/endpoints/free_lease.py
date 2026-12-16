__copyright__ = "Copyright 2020, McAfee"
__author__ = "Srinivas_Tapas@McAfee.com"

from utils.logger import Log
from lib.cda.api.config import free_lease_url
from utils.url_strings import UrlStringHandling
from utils.proteto_exception import ProtetoException
from lib.cda.api.objects.free_lease import FreeLease as FrL


class FreeLease:

    @staticmethod
    def free_lease(guid, http_get_function, return_object=False):
        """
            Deletes the POD leased with guid.
            Args:
                guid: A string representing leased Job GUID.
                http_get_function: HTTP GET request function for freeLease URL API.
                return_object (boolean): *Optional* If true we return a
                 lib.cda.api.objects.free_lease.FreeLease object. Defaults to False
            Returns:
                A dict mapping keys status_code,response_text and status to corresponding values.
                For example:
                {'status_code': 200,
                'response': {'Status': 'Ok', 'Message': 'Lease freed successfully'},
                'status': True}
        """
        Log.info("-- freeLease() --")
        get_free_lease_url_guid = UrlStringHandling.url_join(free_lease_url, guid)
        return_dict = http_get_function(get_free_lease_url_guid)
        if return_object:
            if isinstance(return_dict, dict) and return_dict['status_code'] == 200:
                response = return_dict['response']
                return FrL(response)
            else:
                return ProtetoException(return_dict)
        else:
            return return_dict
