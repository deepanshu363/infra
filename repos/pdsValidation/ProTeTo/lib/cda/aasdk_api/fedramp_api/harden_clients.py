__copyright__ = "Copyright 2020, McAfee"
__author__ = "Shravan_bommu@mcafee.com"

from utils.logger import Log
from lib.cda.aasdk_api.config import harden_clients_url
from utils.json_operation import JsonOperation


class HardenClients:

    @staticmethod
    def do_harden_clients(request_input, http_post_function):
        """
        Calls HardenClients API
        Args:
            request_input (): None, {"includeServers": "true"}, {"allowUnsupported": "true"}
            http_post_function (): HTTP POST request function for createPOD URL API.

        Returns:
               Example:  {
               "success": true,
                   "details": {"0AA2K19": true, "0AAW10RS3X86": true, "0AAW10RS3X64": true },
                   "machines": "0AA2K19, 0AAW10RS3X86, 0AAW10RS3X64"}
        """
        Log.info("-- do_harden_clients() --")
        if request_input is not None:
            if not isinstance(request_input, dict):
                request_input = JsonOperation.get_json(request_input)
        response = http_post_function(url=harden_clients_url, json=request_input)
        return response
