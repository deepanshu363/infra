__copyright__ = "Copyright 2020, McAfee"
__author__ = "balu_thomas@mcafee.com, Shravan_bommu@mcafee.com"

from utils.logger import Log
from utils.url_strings import UrlStringHandling
from lib.cda.api.config import get_job_status_url
from utils.proteto_exception import ProtetoException
from lib.cda.api.objects.job_status import JobStatus


class GetJobStatus:

    @staticmethod
    def get_job_status(guid, http_get_function, return_object=False):
        """
        Calls getJobStatus API
        Args:
            guid (string):CDA lease job id
            http_get_function (function):HTTP GET request function for getJobStatus URL API.
            return_object (boolean): *Optional* If true we return a
             lib.cda.api.objects.job_status.JobStatus object. Defaults to False

        Returns:
            return_dict (dict):  A dict with response from the getJobStatus CDA API.
            or
            return_object (boolean): *Optional* If true we return response an
             lib.cda.api.objects.job_status.JobStatus object. Defaults to False
        """
        Log.info("-- get_job_status() --")
        get_job_status_url_guid = UrlStringHandling.url_join(get_job_status_url, guid)
        return_dict = http_get_function(get_job_status_url_guid)
        if not return_object or isinstance(return_dict, ProtetoException):
            return return_dict
        elif return_dict == 1:
            return ProtetoException('Error while fetching JobStatus of {0}'.format(guid))
        else:
            response = return_dict['response']
            if return_dict['status_code'] == 200:
                return JobStatus(response)
            else:
                return ProtetoException(response)
