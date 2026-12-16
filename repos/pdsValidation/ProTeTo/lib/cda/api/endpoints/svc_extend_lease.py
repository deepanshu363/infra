__copyright__ = "Copyright 2023, Trellix"
__author__ = "shravan.bommu@trellix.com"

from utils.logger import Log
from lib.cda.api.config import svc_extend_lease_url
from utils.proteto_exception import ProtetoException
from utils.json_operation import JsonOperation
from lib.cda.api.objects.svc_extend_lease import SVCExtendLease as Sel


class SVCExtendLease:

    @staticmethod
    def svc_extend_lease(jms_id, http_get_function):
        """
        Calls svcExtendLease API
        Args:
            jms_id (string):CDA lease job id
            http_get_function (function):HTTP GET request function for getJobStatus URL API.
        Returns:
            return_dict (dict):  A dict with response from the getJobStatus CDA API.
            or
            return_object: lib.cda.api.objects.svc_extend_lease.SVCExtendLease or
                            ProtetoException
        """
        Log.info("-- svc_extend_lease() --")
        if jms_id is None:
            return ProtetoException("jmsID is None, Provide valid jmsID")
        param = {"jmsID": jms_id}
        response = http_get_function(svc_extend_lease_url, param)
        if response:
            if isinstance(response, dict) and (response['status_code'] == 200 or response['status_code'] == 500):
                response = response['response']
                if not isinstance(response, dict):
                    response = JsonOperation.get_json(response)
                response = Sel(response)
                return response
            else:
                return ProtetoException(response)
        else:
            return response
