__copyright__ = "Copyright 2020, McAfee"
__author__ = "Mayank_Mishra@McAfee.com"

from utils.logger import Log
from lib.radar.api.config import get_radar_configuration_groups_url, get_values_for_group_url


class BuildConfigurationEndpoint:

    @staticmethod
    def get_groups(http_get_function):
        """
        This method fetches console log a provided buildRecordID
        Args:
            http_get_function: http get request
        Returns:
            response dictionary/json from the API get call

        Raises:
              None
        """
        Log.info("-- get_groups() --")
        return_dict = http_get_function(get_radar_configuration_groups_url)
        return return_dict

    @staticmethod
    def get_values_for_group(group_name, http_get_function):
        """
        This method fetches console log a provided buildRecordID
        Args:
            group_name: group name of radar configs
            http_get_function: http get request
        Returns:
            response dictionary/json from the API get call

        Raises:
              None
        """
        Log.info("-- get_values_for_group() --")
        param = {'Group': group_name}
        return_dict = http_get_function(get_values_for_group_url, params=param)
        return return_dict
