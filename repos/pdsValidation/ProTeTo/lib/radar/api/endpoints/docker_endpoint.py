__copyright__ = "Copyright 2023, McAfee"
__author__ = "deepanshu.aggarwal@trellix.com"

from utils.logger import Log
from lib.radar.api.config import post_create_docker_image ,post_update_docker_image,post_delete_docker_image
from utils.json_operation import JsonOperation


class DockerEndpoints:

    @staticmethod
    def post_create_docker_image(input_data, http_get_function):
        """
        This method creates the docker image with label

       Args:
            input_data: JSON data for creating the image
            http_get_function: http get request

        Returns:
            response status code

        Raises:
            None
        """
        Log.info("-- post_create_docker_image() --")
        Log.info("Input data for POST API: {}".format(input_data))
        if not isinstance(input_data, dict):
            input_data = JsonOperation.get_json(input_data)
        return_dict = http_get_function(url=post_create_docker_image, json=input_data)
        return return_dict
     
    @staticmethod
    def post_update_docker_image(input_data, http_get_function):
        """
           This method updates the docker image with label

       Args:
            input_data: JSON data for updating the image
            http_get_function: http get request

        Returns:
            response status code

        Raises:
            None
        """
        Log.info("-- post_update_docker_image() --")
        if not isinstance(input_data, dict):
            input_data = JsonOperation.get_json(input_data)
        return_dict = http_get_function(url=post_update_docker_image, json=input_data)
        return return_dict
    
    @staticmethod
    def post_delete_docker_image(input_data, http_get_function):
        """
            This method delete the docker image with label

       Args:
            input_data: JSON data for deleting the image
            http_get_function: http get request

        Returns:
            response status code

        Raises:
            None
        """
        Log.info("-- post_delete_docker_image() --")
        if not isinstance(input_data, dict):
            input_data = JsonOperation.get_json(input_data)
       
        return_dict = http_get_function(url=post_delete_docker_image, json=input_data)
        return return_dict
