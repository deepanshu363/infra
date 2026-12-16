__copyright__ = "Copyright 2020, McAfee"
__author__ = "Mayank_Mishra@McAfee.com"

from utils.logger import Log
from lib.radar.api.config import get_coverity_record_url


class CoverityEndpoint:

    @staticmethod
    def get_coverity_record(build_record_id, http_get_function):
        """
        This method fetches coverity scan record for a provided buildRecordID

        Args:
            build_record_id: buildRecordID of the build
            http_get_function: http get request

        Returns:
            response dictionary/json from the API get call

        Raises:
            None
        """
        Log.info("-- get_coverity_record() --")
        param = {'BuildRecordId': build_record_id}
        return_dict = http_get_function(get_coverity_record_url, params=param)
        return return_dict
