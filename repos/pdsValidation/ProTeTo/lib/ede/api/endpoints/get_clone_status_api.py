__copyright__ = "Copyright 2020, McAfee"
__author__ = "Abhi_SRam@McAfee.com"

from utils.logger import Log
from lib.ede.api.config import get_clone_status


class GetCloneStatus:

    @staticmethod
    def get_clone_status_api(key, http_get_function):
        """
        Obtains the status of the clones for the given key.
        Args:
            key (string): The deployment key for which status needs to be displayed
            http_get_function (function): HTTP GET request function for getting deployment records API.
        Returns:
            It return a list of clones and its status
            For example:
            [{"ECBCL251A-20006":"OK"},{"ECBCV981A-20003":"OK"},{"ECBCN981A-20001":"OK"},{"ECBCM251A-20007":"OK"},{"ECBCV981A-20004":"OK"},{"ECBCN981A-20002":"OK"},{"ECBCM251A-20008":"OK"},{"ECBCL251A-20005":"OK"}]
        """
        Log.info("-- get_clone_status_api() --")
        param = {"key": key}
        response_txt = http_get_function(get_clone_status, param, ssl_verify=False)
        return response_txt
