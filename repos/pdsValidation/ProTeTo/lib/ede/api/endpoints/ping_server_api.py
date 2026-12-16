__copyright__ = "Copyright 2020, McAfee"
__author__ = "Abhi_SRam@McAfee.com"

from utils.logger import Log
from lib.ede.api.config import ping_server


class PingServer:

    @staticmethod
    def ping_server_api(http_get_function):
        """
        Pings the server to check if its reachable.
        Args:
            http_get_function (function): HTTP GET request function for checking the connectivity.
        Returns:
            If server is pingable it returns text "OK"
        """
        Log.info("-- ping_server_api() --")
        response_txt = http_get_function(ping_server, ssl_verify=False)
        return response_txt
