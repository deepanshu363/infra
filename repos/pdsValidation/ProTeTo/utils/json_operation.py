__copyright__ = "Copyright 2020, McAfee"
__author__ = "balu_thomas@mcafee.com"

import json
import os

from utils.logger import Log
from utils.proteto_exception import ProtetoException


class JsonOperation:
    """
    A class that will host all functionality related to json (string or file)
    """

    @staticmethod
    def get_json(input_data):
        """
        This function converts a json data from a file or string to dict.
        Args:
            input_data (string or file handler): The input json data.
                It can be json formatted string, or file path or file handler.

        Returns:
            A json dict
            1 on failure

        """
        Log.info("-- get_json() --")
        try:
            if isinstance(input_data, str) and os.path.exists(input_data):
                with open(input_data) as fh:
                    lines = "".join(fh.readlines())
                return json.loads(lines)
            elif isinstance(input_data, str):
                return json.loads(input_data)
            elif hasattr(input_data, 'read') or hasattr(input_data, 'write'):
                return json.load(input_data)
            else:
                return 1
        except Exception as err:
            Log.error("Error while trying to create Json Dict. " + str(err))
            return ProtetoException("Error while trying to create Json Dict. " + str(err))

    @staticmethod
    def put_json(file_handler, input_data, mode='w'):
        """
        A function that will create a json file. By default the indent of the json data is 4.
        Args:
            file_handler (string or file handler): The handler of the file to which json data have to be saved.
            input_data (dict): The json dict that needs to be saved in to the file.
            mode: If file_handler is path to the file(string), then open the file in provided mode, create the file
            handler and dump the data to the file. Mode defaults to 'w'

        Returns:
            None.
        """
        if isinstance(file_handler, str):
            with open(file_handler, mode) as fh:
                fh.write(json.dumps(input_data, indent=4))
        else:
            file_handler.write(json.dumps(input_data, indent=4))
