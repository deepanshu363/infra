__copyright__ = "Copyright 2020, McAfee"
__author__ = "Shravan_bommu@mcafee.com"

from utils.logger import Log
from lib.cda.aasdk_api.config import audit_clients_url
from utils.json_operation import JsonOperation


class AuditClients:

    @staticmethod
    def do_audit_clients(request_input, http_post_function):
        """
        Calls AuditClients API
        Args:
            request_input (): None, {"includeServers": "true"}, {"allowUnsupported": "true"}
            http_post_function (): HTTP POST request function for createPOD URL API.

        Returns:
           Example:  {"success": true,
                      "details":
                        {  "0AAW10RS3X86": {"audit": true, "result": false  },
                           "0AAW10RS3X64": {"audit": true,  "result": false }
                        },
                      "validate": false}
        """
        Log.info("-- do_audit_clients() --")
        if request_input is not None:
            if not isinstance(request_input, dict):
                request_input = JsonOperation.get_json(request_input)
        response = http_post_function(url=audit_clients_url, json=request_input)
        return response
