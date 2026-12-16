__copyright__ = "Copyright 2020, McAfee"
__author__ = "Abhi_SRam@McAfee.com"

from utils.logger import Log
from lib.ede.api.config import get_ede_vms


class GetEdeVMs:

    @staticmethod
    def get_ede_vms_api(input_data, http_get_function):
        """
        Obtains the list of VMs.
        Args:
            input_data (dict): A dictionary of pod number or deployment key
            http_get_function (function): HTTP GET request function for getting ede VMs API.
            For example:
            {"key":"D5"}
            {"pod_number":"7V1"}
        Returns:
            It return a list of available templates in the EDE
            For example:
            [
                {
                    "name": "ECBCLE3D5-30183",
                    "fqdn": "ECBCLE3D5-30183.ede.bea.lab",
                    "ip": "10.27.60.117",
                    "user": "ede.bea.lab\\edeauto",
                    "password": "edeauto",
                    "os": "Microsoft Windows 10 (32-bit)",
                    "os_short": "windows9Guest",
                    "nra": "not_checked"
                },
                {
                    "name": "ECBKFE3D5-30104",
                    "fqdn": "ECBKFE3D5-30104.ede.bea.lab",
                    "ip": "10.27.59.204",
                    "user": "ede.bea.lab\\edeauto",
                    "password": "edeauto",
                    "os": "Microsoft Windows 10 (32-bit)",
                    "os_short": "windows9Guest",
                    "nra": "not_checked"
                }
            ]
        """
        Log.info("-- get_ede_vms_api() --")
        response_txt = http_get_function(get_ede_vms, input_data, ssl_verify=False)
        return response_txt
