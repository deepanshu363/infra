__copyright__ = "Copyright 2020, McAfee"
__author__ = "Abhi_SRam@McAfee.com"

from utils.logger import Log
from lib.ede.api.config import staging_url, production_url
from utils.http_connection import HttpConnection
from utils.proteto_exception import ProtetoException
from requests import Response

from lib.ede.api.endpoints.ping_server_api import PingServer
from lib.ede.api.endpoints.available_keys_api import AvailableKeys
from lib.ede.api.endpoints.get_templates_api import GetTemplates
from lib.ede.api.endpoints.get_ede_vms_api import GetEdeVMs
from lib.ede.api.endpoints.get_deployment_records_api import GetDeploymentRecords
from lib.ede.api.endpoints.get_clone_status_api import GetCloneStatus


class EdeApi:
    """
    EdeApi Class representing the interface to EDE APIs. All features and functionality available in EDE API will be
    represented as functions in this file or any other sub classes.
    """

    def __init__(self, username, password, environment="staging", url=None):
        """
        EdeApi constructor makes EDE API Http Connection ready for the use.
        Args:
            username (string): Username with which we should login to the portal
            password (string): Password of the user.
            environment (string): Environment in which test run, valid values are
                1. staging
                2. Production
            url (string): Any custom url which should be tested. When url is provided, environment argument
                will not be considered.
        """
        Log.info("-- EdeApi() --")
        if url is not None:
            self.__endpoint = url
        elif environment.lower() == 'production':
            self.__endpoint = production_url
        else:
            self.__endpoint = staging_url
        self.__username = username
        self.__password = password
        self.__http_connection = HttpConnection(endpoint=self.get_endpoint())

    def get_endpoint(self):
        return self.__endpoint

    def get_username(self):
        return self.__username

    def get_password(self):
        return self.__password

    def get_http_connection(self):
        return self.__http_connection

    def services_ping_server(self):
        """
        Pings the server to check if its reachable.
        Returns:
            If server is pingable it returns text "OK"
        """
        Log.info("-- services_ping_server() --")
        return PingServer.ping_server_api(self.__do_http_get)

    def services_available_keys(self):
        """
        Obtains the available keys.
        Returns:
            It return a list of available keys in the EDE
            For example:
            [{"key":"9D"},{"key":"D9"},{"key":"0E"}]
        """
        Log.info("-- services_available_keys() --")
        return AvailableKeys.available_keys_api(self.__do_http_get)

    def services_get_templates(self):
        """
        Obtains the available templates.
        Returns:
            It return a list of available templates in the EDE
            For example:
            ["384","387","390","393"]
        """
        Log.info("-- services_get_templates() --")
        return GetTemplates.get_templates_api(self.__do_http_get)

    def services_get_ede_vms(self, input_data):
        """
        Obtains the list of VMs.
        Args:
            input_data (dict): A dictionary of pod number or deployment key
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
        Log.info("-- services_get_ede_vms() --")
        return GetEdeVMs.get_ede_vms_api(input_data, self.__do_http_get)

    def services_get_deployment_records_vms(self, key_value):
        """
        Obtains the details of the deployment.
        Args:
            key_value (str): The deployment key for which record needs to be displayed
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
        Log.info("-- services_get_deployment_records_vms() --")
        return GetDeploymentRecords.get_deployment_records_api(key_value, self.__do_http_get)

    def services_get_clone_status(self, key_value):
        """
        Obtains the status of the clones for the given key.
        Args:
            key (str): The deployment key for which status needs to be displayed
            http_get_function: HTTP GET request function for getting deployment records API.
        Returns:
            It return a list of clones and its status
            For example:
            [{"ECBCL251A-20006":"OK"},{"ECBCV981A-20003":"OK"},{"ECBCN981A-20001":"OK"},{"ECBCM251A-20007":"OK"},{"ECBCV981A-20004":"OK"},{"ECBCN981A-20002":"OK"},{"ECBCM251A-20008":"OK"},{"ECBCL251A-20005":"OK"}]
        """
        Log.info("-- services_get_clone_status() --")
        return GetCloneStatus.get_clone_status_api(key_value, self.__do_http_get)

    def __do_http_get(self, url, params=None, headers=None, ssl_verify=True):
        Log.info("-- __do_http_get() --")
        return self.__do_http_request('get', url, params=params, headers=headers, verify_ssl=ssl_verify)

    def __do_http_post(self, url, params=None, headers=None, json=None):
        Log.info("-- __do_http_post() --")
        return self.__do_http_request('post', url, params=params, headers=headers, json=json)

    def __do_http_request(self, method, url, params=None, headers=None, json=None, verify_ssl=True):
        Log.info("-- __do_http_request() --")
        if method == 'get':
            response = self.get_http_connection().get(url, params=params, headers=headers, verify_ssl=verify_ssl)
        elif method == 'post':
            response = self.get_http_connection().post(url=url, params=params, headers=headers, json=json)
        else:
            return ProtetoException("Unknown HTTP method " + str(method) + " requested.")

        if not isinstance(response, Response):
            return ProtetoException("Error while requesting the web call.")

        return response

    def __del__(self):
        """
        destructor method, this is called when an object is garbage collected.
        Returns:
            None
        """
        if self.get_http_connection().is_active() is True:
            self.get_http_connection().close()
