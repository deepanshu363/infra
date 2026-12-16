__copyright__ = "Copyright 2020, McAfee"
__author__ = "Shravan_bommu@mcafee.com"

from utils.logger import Log
from utils.url_strings import UrlStringHandling
from lib.cda.api.config import get_test_results_url
from lib.cda.api.objects.test_result import TestResult
from utils.proteto_exception import ProtetoException


class GetTestResults:

    @staticmethod
    def get_test_results(guid, http_get_function, return_object=False):
        """
        Calls getTestResults API
        Args:
            guid (string):CDA lease job id
            http_get_function (function):HTTP GET request function for getTestResults URL API.
            return_object (boolean): *Optional* If true we return a
                 lib.cda.api.objects.test_result.TestResult object. Defaults to False

        Returns:
            return_dict (dict):  A dict with response from the getTestResults CDA API.
        """
        Log.info("-- get_test_results() --")
        get_test_results_url_guid = UrlStringHandling.url_join(get_test_results_url, guid)
        return_dict = http_get_function(get_test_results_url_guid)
        if return_object:
            if isinstance(return_dict, dict) and return_dict['status_code'] == 200:
                response = return_dict['response']
                return TestResult(response)
            else:
                return ProtetoException(return_dict)
        else:
            return return_dict
