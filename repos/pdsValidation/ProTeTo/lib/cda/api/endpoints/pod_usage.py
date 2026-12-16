__copyright__ = "Copyright 2023, Trellix"
__author__ = "shravan.bommu@trellix.com"

from utils.logger import Log
from lib.cda.api.config import pod_usage_url
from utils.proteto_exception import ProtetoException
from lib.cda.api.objects.pod_usage import PodUsage as PU


class PodUsage:

    @staticmethod
    def pod_usage(domain, user, http_get_function):
        """
        Calls Services/CDA/Users/cda/cdaviewer/podUsage API
        Args:
            user (string):CDA user or service account
            domain (str): User Domain.
            http_get_function (function):HTTP GET request function for getJobStatus URL API.
        Returns:
            return_dict (dict):  A dict with response from the getJobStatus CDA API.
            or
            return_object: lib.cda.api.objects.pod_usage.PodUsage or
                            ProtetoException
        """
        Log.info("-- pod_usage() --")
        if user is None:
            return ProtetoException("user is None, Provide valid user")

        response = http_get_function(pod_usage_url.format(domain, user))
        if response:
            if isinstance(response, dict) and (response['status_code'] == 200 or response['status_code'] == 400):
                return PU(response)
            else:
                return ProtetoException(response)
        else:
            return response
