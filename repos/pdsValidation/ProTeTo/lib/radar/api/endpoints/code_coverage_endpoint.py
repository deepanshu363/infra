__copyright__ = "Copyright 2020, McAfee"
__author__ = "Mayank_Mishra@McAfee.com"

from utils.logger import Log
from lib.radar.api.config import get_bullseye_record_url


class BullseyeEndpoint:

    @staticmethod
    def get_bullseye_record(build_record_id, http_get_function):
        """
        This method fetches bullseye build record for a provided buildRecordID

        Args:
            build_record_id: buildRecordID of the build
            http_get_function: http get request

        Returns:
            response dictionary/json from the API get call

        Raises:
            None
        """
        Log.info("-- get_bullseye_record() --")
        param = {'BuildRecordId': build_record_id}
        return_dict = http_get_function(get_bullseye_record_url, params=param)
        return return_dict
