__copyright__ = "Copyright 2020, McAfee"
__author__ = "Mayank_Mishra@McAfee.com"

from utils.logger import Log
from lib.radar.api.config import get_protex_record_url, post_protex_record_url
from utils.json_operation import JsonOperation


class ProtexEndpoint:

    @staticmethod
    def get_protex_record(build_record_id, http_get_function):
        """
        This method fetches protex scan record for a provided buildRecordID

        Args:
            build_record_id: buildRecordID of the build
            http_get_function: http get request

        Returns:
            response dictionary/json from the API get call

        Raises:
            None
        """
        Log.info("-- get_protex_record() --")
        param = {'BuildRecordId': build_record_id}
        return_dict = http_get_function(get_protex_record_url, params=param)
        return return_dict

    @staticmethod
    def post_protex_record(input_data, http_get_function):
        """
        This method inserts protex scan record for a provided buildRecordID

        Args:
            input_data: Protex scan record json data
            http_get_function: http get request

        Returns:
            response status code with the inserted protex record for API post call

        Raises:
             None
        """
        Log.info("-- post_protex_record() --")
        if not isinstance(input_data, dict):
            input_data = JsonOperation.get_json(input_data)
        response = http_get_function(url=post_protex_record_url, json=input_data)
        return response
