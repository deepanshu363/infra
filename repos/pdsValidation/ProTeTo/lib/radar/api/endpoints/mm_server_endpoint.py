__copyright__ = "Copyright 2023, Trellix"
__author__ = "deepanshu.aggarwal@trellix.com"

from utils.logger import Log
from lib.radar.api.config import post_reconfigure_server
from utils.json_operation import JsonOperation


class MMserverEndpoints:

    @staticmethod
    def post_reconfigure_server(input_data, http_get_function):
        """
        This method reconfigure the MM server

       Args:
            input_data: JSON data for creating the image
            http_get_function: http get request

        Returns:
            response status code

        Raises:
            None
        """
        Log.info("-- post_reconfigure_server() --")
        Log.info("Input data for POST API: {}".format(input_data))
        
        return_dict = http_get_function(url=post_reconfigure_server, json=input_data)
        return return_dict