__copyright__ = "Copyright 2020, McAfee"
__author__ = "Abhi_SRam@McAfee.com"

from utils.logger import Log
from lib.ede.api.config import get_deployment_records


class GetDeploymentRecords:

    @staticmethod
    def get_deployment_records_api(key, http_get_function):
        """
        Obtains the details of the deployment.
        Args:
            key (string): The deployment key for which record needs to be displayed
            http_get_function (function): HTTP GET request function for getting deployment records API.
        Returns:
            It return a list of records if number of records are more than one, else it returns a dict
            For example:
            {
                "id": 2978,
                "dep_key": "C7",
                "name": "73G-19016-519-Venkatesh-EDR-ENS-NEW",
                "product": "MVEDR___3000",
                "type": "ECB",
                "deployment_type": "epo",
                "eportal_id": 1,
                "start": "2020-11-03T19:59:44.487513Z",
                "end": "2020-11-06T19:56:37Z",
                "ePO_server": "73GEPO",
                "dep_short": "73G-19016-519",
                "vm_count": 10,
                "status": "deployment_removed",
                "jira_key": "EDE-2077",
                "pod_guid": "e626e212-7e70-480c-89c1-717781a25d63",
                "pod_requestor": "vraju,akucyn",
                "pod_requestor_email": "venkatesh_kumarr@mcafee.com,amir_kucyn@mcafee.com",
                "pod_config_id": "19016",
                "prefix": "VM",
                "expected_products": "MVEDR___3000"
            }
        """
        Log.info("-- get_deployment_records_api() --")
        param = {"key": key}
        response_txt = http_get_function(get_deployment_records, param, ssl_verify=False)
        return response_txt
