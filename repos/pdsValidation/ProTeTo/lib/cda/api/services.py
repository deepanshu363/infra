"""
CDA API Documentation can be found with below link
https://confluence-lvs.prod.mcafee.com/pages/viewpage.action?spaceKey=PDS&title=CDA+Portal+APIs
"""
__copyright__ = "Copyright 2020, McAfee"
__author__ = "balu_thomas@mcafee.com, Shravan_bommu@mcafee.com"

from utils.logger import Log
from lib.cda.api.config import staging_url, production_url, auth_type
from utils.http_connection import HttpConnection
from lib.cda.api.endpoints.get_config import GetConfig
from lib.cda.api.endpoints.duplicate_config import DuplicateConfig
from lib.cda.api.endpoints.create_pod import CreatePod
from lib.cda.api.endpoints.validate_config import ValidateConfig
from lib.cda.api.endpoints.get_job_status import GetJobStatus
from lib.cda.api.endpoints.get_pod_ip_addresses import GetPodMachineInfo
from lib.cda.api.endpoints.modify_config import ModifyConfig
from lib.cda.api.endpoints.free_lease import FreeLease
from lib.cda.api.endpoints.execute_async import ExecuteAsync
from lib.cda.api.endpoints.get_cda_machines import GetCDAMachines
from lib.cda.api.endpoints.get_config_id_from_pod_num import GetConfigIDFromPODNumber
from lib.cda.api.endpoints.get_test_results import GetTestResults
from lib.cda.api.endpoints.wait_for_execute_status import WaitForExecuteStatus
from lib.cda.api.endpoints.get_lease_list import GetLeaseList
from lib.cda.api.endpoints.svc_extend_lease import SVCExtendLease
from lib.cda.api.endpoints.is_shareable import IsShareable
from lib.cda.api.endpoints.pod_usage import PodUsage
from requests import Response
from utils.json_operation import JsonOperation


class CdaApi:
    """
    CdaApi Class representing the interface to CDA APIs. All features and functionality available in cda API will be
    represented as functions in this file or any other sub classes.
    """

    def __init__(self, username, password, environment="Staging", url=None):
        """
        CdaApi constructor makes CDA API Http Connection ready for the use.
        Args:
            username (string): Username with which we should login to the e-portal
            password (string): Password of the user.
            environment (string): Environment in which test run, valid values are
                1. Staging
                2. Production
            url (string): Any custom url which should be tested. When url is provided, environment argument
                will not be considered. (like cda on cda)
        """
        Log.info("-- CdaApi() --")
        if url is not None:
            self.__endpoint = url
        elif environment.lower() == 'production':
            self.__endpoint = production_url
        else:
            self.__endpoint = staging_url
        self.__username = username
        self.__password = password
        self.__http_connection = HttpConnection(endpoint=self.get_endpoint(), username=self.get_username(),
                                                password=self.get_password(), auth_type=auth_type)

        if url is not None:
            self.__http_connection.set_trust_environment(state=False)

    def get_endpoint(self):
        return self.__endpoint

    def get_username(self):
        return self.__username

    def get_password(self):
        return self.__password

    def get_http_connection(self):
        return self.__http_connection

    def get_config(self, config, return_object=False):
        """
        Get config provides the information about config.

        Args:
            config (string):  CDA config id
            return_object (boolean): *Optional* If true we return a
             lib.cda.api.objects.cda_config.CdaConfig object. Defaults to False

        Returns:
              A dict mapping keys status_code and response_text to corresponding values.
                For example:
                {'status_code': 200(Example),
                'response': {Status: "Ok",Content: {Config_Details: {Id: 12334,Name: "12214-Bug5958",
                             Author: "_b2509@McAfee.com",LastModified: "/Date(1568422731240)/"},Pod_Structure: {
                             schemaVersion: 3,allowPerMachineOverride: true,...}
        """
        Log.info("-- get_config() --")
        return GetConfig.get_config(config, self.__do_http_get, return_object)

    def get_job_status(self, guid, return_object=False):
        """
        Gets the CDA Job status.
        Args:
            guid (string): CDA POD lease job id.
            return_object (boolean): *Optional* If true we return a
             lib.cda.api.objects.job_status.JobStatus object. Defaults to False

        Returns:
             A dict mapping keys status_code and response_text to corresponding values.
                For example:
                {'status_code': 200(Example),
                'response': testResult API response.text
                }
                or
            lib.cda.api.objects.job_status.JobStatus object
            ProTeToException in case of error.
        """
        Log.info("-- get_job_status() --")
        return GetJobStatus.get_job_status(guid, self.__do_http_get, return_object)

    def get_ip_addresses(self, guid, include_ctrl=False):
        """
        Gets the CDA POD ip addresses.
        Args:
            guid (string): CDA POD lease job id.
            include_ctrl (boolean): if user wants to ip address of ctrl, then provide include_ctrl = True
        Returns:
             return_dict (list): List of ip addresses of pod machines
                For example: ["10.21.34.56", "10.99.88.77"]
        """
        Log.info("-- get_ip_addresses() --")
        return GetPodMachineInfo.get_ip_addresses(guid, include_ctrl, self.__do_http_get)

    def get_lease_list(self, config_id):
        """
        Get lease(s) list for a given config.

        Args:
            config_id (string):  CDA config id

        Returns:
              A dict mapping keys status_code and response_text to corresponding values.
                For example:
                {'status_code': 200(Example),
                'response': {Status: "Ok",Content: {"ID": 152099,"leaseType": 0,
                "jmsID": "12b63cef-398a-402d-b86b-c582e1073eba","podNumber": "957","podResource": null,
                "podVSphere": null,"podGeo": "BEA","Created": "Date(1613586749587)","Start": "Date(1613586749587)",
                "End": "Date(1614022348587)","lastWarned": null,
                "Completed": false,,...}
        """
        Log.info("-- get_lease_list() --")
        return GetLeaseList.get_lease_list(config_id, self.__do_http_get)

    def get_pod_machines_info(self, guid, include_ctrl=False, return_object=False):
        """
            Calls get_pod_machines_info API
            Args:
                guid (string):CDA lease job id
                include_ctrl (boolean): if user wants to ip address of ctrl, then provide include_ctrl = True
                return_object (boolean): *Optional* If true we return a
                 lib.cda.api.objects.config_id_from_pod_number.ConfigIdFromPodNumber object. Defaults to False

            Returns:
                return_dict (list):  List of dicts
                Example:[{'IP': '10.26.44.171', 'OS_Type': 'mac', 'Machine_Name': '0DAEPO', 'EPortal_Name': 'EPO'},
                 {'IP': '10.26.44.170', 'OS_Type': 'linux', 'Machine_Name': '0DAW10RS4X64',
                  'EPortal_Name': 'W10RS4X64'}]
        """
        Log.info("-- get_pod_machines_info() --")
        return GetPodMachineInfo.get_pod_machines_info(guid, include_ctrl, self.__do_http_get, return_object)

    def get_test_results(self, guid, return_object=False):
        """
        Gets the test results of lease or test, once lease is completed.
        Args:
            guid (string): CDA POD lease job id.
            return_object (boolean): *Optional* If true we return a
                 lib.cda.api.objects.test_result.TestResult object. Defaults to False

        Returns:
            A dict mapping keys status_code and response_text to corresponding values.
                For example:
                {'status_code': 200(Example),
                'response': testResult API response.text
                }
        """
        Log.info("-- get_test_results() --")
        return GetTestResults.get_test_results(guid, self.__do_http_get, return_object)

    def duplicate_config(self, json_path, return_object=False):
        """
        Duplicate the config if config exist in CDA DB.
        Args:
            json_path (dict/json file): {"fromConfigId": "13438", "fromConfigName": "config_name",
            "newConfigName": "12asd44_Dupe1"}
            return_object (boolean): *Optional* If true we return a
             lib.cda.api.objects.duplicate_config.DuplicateConfig object. Defaults to False
        Returns:
            A dict mapping keys status_code and response_text to corresponding values.
                For example:
                {'status_code': 200(Example),
                'response': testResult API response.text (Example:{"Status":"Ok","Content":{"ConfigId":13569}})
                }
        """
        Log.info("-- duplicate_config() --")
        return DuplicateConfig.duplicate_config(json_path, self.__do_http_post, return_object)

    def create_pod(self, json_path, return_object=False):
        """
        createPOD api lease the config with provided input modifications.
        Args:
            json_path (dict/json file): config id with required machines and software components changes.
            (these changes will not modify the existing config, it will only use it for the leased POD.
            return_object (boolean): *Optional* If true we return a
             lib.cda.api.objects.create_pod.CreatePod object. Defaults to False

        Returns:
            A dict mapping keys status_code and response_text to corresponding values.
                For example:
                {'status_code': 200(Example),
                'response': testResult API response.text ( example:"Status":"Ok | Error","Content":
                                                            {"JobGuid":"" -- If response isn't error},
                                                            "Error_Message":"",
                                                            "Request_Referrence_Id":""})
                }
        """
        Log.info("-- create_pod() --")
        return CreatePod.create_pod(json_path, self.__do_http_post, return_object)

    def validate_config(self, json_path):
        """
        validateConfig api lease the config with provided input modifications.
        Args:
            json_path (dict/json file): config id with required machines and software components changes.
            (these changes will not modify the existing config, it will only use it for the leased POD.
            return_object (boolean): *Optional* If true we return a
             lib.cda.api.objects.create_pod.CreatePod object. Defaults to False

        Returns:
            A dict mapping keys status_code and response_text to corresponding values.
                For example:
                {'status_code': 200(Example),
                'response': testResult API response.text ( example:"Status":"Ok | Error","Content":
                                                            {"JobGuid":"" -- If response isn't error},
                                                            "Error_Message":"",
                                                            "Request_Referrence_Id":""})
                }
        """
        return ValidateConfig.validate_config(json_path, self.__do_http_post)

    def modify_config(self, json_path, return_object=False):
        """
        Modify the CDA config if config exists CDA DB.
        Args:
            json_path (dict/json file): config id with required machines and software components changes.
            return_object (boolean): *Optional* If true we return a
             lib.cda.api.objects.modify_config.ModifyConfig object. Defaults to False
        Returns:
            A dict mapping keys status_code and response_text to corresponding values.
                For example:
                {'status_code': 200(Example),
                'response': testResult API response.text ( example:{"Message":"Config change... done."},
                          {"Error":"Software assignment not found! productName=EPO, productFromVersion=5.10.0.1655.*"}})
                }

        """
        Log.info("-- modify_config() --")
        return ModifyConfig.modify_config(json_path, self.__do_http_post, return_object)

    def free_lease(self, guid, return_object=False):
        """
            Free the POD  leased with guid.
            Args:
                guid: A string representing leased Job GUID.
                return_object (boolean): *Optional* If true we return a
                 lib.cda.api.objects.free_lease.FreeLease object. Defaults to False
            Returns:
                A dict mapping keys status_code,response_text and status to corresponding values.
                For example:
                {'status_code': 200,
                'response': {'Status': 'Ok', 'Message': 'Lease freed successfully'},
                'status': True}
        """
        Log.info("-- freeLease() --")
        return FreeLease.free_lease(guid, self.__do_http_get, return_object)

    def execute_async(self, input_data, return_object=False):
        """
            Executes the given command on the leased POD.
            Args:
                input_data (dict): A dict with below keys for ExecuteAsync CDA API
                    POD_number: Number of the POD where the command needs to be executed
                    jobGuid: job guid for pod lease
                    commandLine: command to run
                    hostName: hostname of the VM
                return_object (boolean): *Optional* If true we return a
                 lib.cda.api.objects.execute_async.ExecuteAsync object. Defaults to False
            Returns:
                A dict mapping keys response_text and status to corresponding values.
                For example:
                {
                    "message": "Operation was successful",
                    "stdOut": "null",
                    "outputFile": "/tmp/NRA/1569273229_02452.log",
                    "PID": 2452,
                    "exitCode": 0,
                    "result": null,
                    "finished": false,
                    "stdErr": "null",
                    "httpStatusCode": 200,
                    "startTime": 1569273229,
                    "success": false,
                    "resultType": "SUCCESS"
                }
        """
        Log.info("-- execute_async() --")
        return ExecuteAsync.execute_async(input_data, self.__do_http_post, return_object)

    def wait_for_execute_status(self, input_data, return_object=False):
        """
            Executes the given command on the after the ExecuteAsync call.
            Args:
                input_data (dict): A dict with below keys for ExecuteAsync CDA API
                    POD_number: Number of the POD where the command needs to be executed
                    jobGuid: job guid for pod lease
                    "startTime" : "enter start time from response of ExecuteAsync",
                    "pid": "enter pid from response of ExecuteAsync",
                    "timeOut": 60,
                    "hostName" : "hostname"}
                return_object (boolean): *Optional* If true we return a
                 lib.cda.api.objects.execute_status.ExecuteStatus object. Defaults to False
            Returns:
                A dict mapping keys response_text and status to corresponding values.
                For example:
                {
                    "message": "Operation was successful",
                    "stdOut": response of the executed cmd,
                    "outputFile": "C:/Automation/NRA/Logs/1605693468_06664.log",
                    "PID": 6664,
                    "exitCode": 0,
                    "result": response of the executed cmd,
                    "finished": true,
                    "stdErr": response of the executed cmd,
                    "httpStatusCode": 200,
                    "startTime": 1605693468,
                    "success": true,
                    "resultType": "SUCCESS"
                }
        """
        Log.info("-- wait_for_execute_status() --")
        return WaitForExecuteStatus.wait_for_execute_status(input_data, self.__do_http_post, return_object)

    def get_cda_machines(self, return_object=False):
        """
        TO get ALl CDA machines
        Args:
            return_object (boolean): *Optional* If true we return a
                 lib.cda.api.objects.cda_machines.CdaMachines object. Defaults to False
        Returns:
            Returns:
                A dict mapping keys status_code,response_text and status to corresponding values.
                For example:
                {'status_code': 200,
                'response': getCDAMachines API response.text
                }
        """
        Log.info("-- get_cda_machine() --")
        return GetCDAMachines.get_cda_machines(self.__do_http_get, return_object)

    def get_config_id_from_pod_num(self, pod_num, return_object=False):
        """
        Get config id from the pod number (getConfigIdFromPodNumber)
        Args:
            pod_num (string): CDA POD Number (Ex: '2NB')
            return_object (boolean): *Optional* If true we return a
                 lib.cda.api.objects.config_id_from_pod_number.ConfigIdFromPodNumber object. Defaults to False

        Returns:
            A dict mapping keys status_code,response_text and status to corresponding values.
                For example:
                {'status_code': 200,
                'response': Expired Pod  {"Status":"Error","Message":"Pod Number does not match a lease: XXX"}
                            Valid Pod  {"Status":"Ok","Content":{ "Solution_ID":"XXXX" }}
                }
        """
        Log.info("-- get_cda_machine() --")
        return GetConfigIDFromPODNumber.get_config_id_from_pod_num(pod_num, self.__do_http_get, return_object)

    def svc_extend_lease(self, jms_id):
        """
        Calls svcExtendLease API
        Args:
            jms_id (string):CDA lease job id
        Returns:
            return_object: lib.cda.api.objects.svc_extend_lease.SVCExtendLease or
                            ProtetoException
        """
        return SVCExtendLease.svc_extend_lease(jms_id, self.__do_http_get)

    def is_shareable(self, config_id, shareable):
        """
        Calls validateConfig API
        Args:
            config_id (str, int): Config_id
            shareable: 'true', 'false'

        Returns:
            return_dict (dict): A dict with response from the is_shareable CDA API.
        """
        return IsShareable.is_shareable(config_id, shareable, self.__do_http_post)

    def pod_usage(self, domain, user):
        """
        Calls Services/CDA/Users/cda/cdaviewer/podUsage API
        Args:
            user (string):CDA user or service account
            domain (str): User Domain.
        Returns:
            return_dict (dict):  A dict with response from the getJobStatus CDA API.
            or
            return_object: lib.cda.api.objects.svc_extend_lease.SVCExtendLease or
                            ProtetoException
        """
        return PodUsage.pod_usage(domain, user, self.__do_http_get)

    def __do_http_get(self, url, params=None, headers=None):
        Log.info("-- __do_http_get() --")
        return self.__do_http_request('get', url, params=params, headers=headers)

    def __do_http_post(self, url, params=None, headers=None, json=None):
        Log.info("-- __do_http_post() --")
        return self.__do_http_request('post', url, params=params, headers=headers, json=json)

    def __do_http_request(self, method, url, params=None, headers=None, json=None):
        Log.info("-- __do_http_request() --")
        if method == 'get':
            response = self.get_http_connection().get(url, params=params, headers=headers)
        elif method == 'post':
            response = self.get_http_connection().post(url=url, params=params, headers=headers, json=json)
        else:
            Log.error("Unknown HTTP method " + str(method) + " requested.")
            return 1

        if not isinstance(response, Response):
            Log.error("Error while requesting the web call.")
            return 1

        status_code = response.status_code
        if status_code != 404 and status_code != 200 and status_code != 202:
            return {'status_code': response.status_code, 'status': False, 'response': response.text}
        json = JsonOperation.get_json(response.text)
        return_dict = {
            'status_code': status_code,
            'response': json
        }
        if status_code == 404:
            return_dict['status'] = False
        else:
            return_dict['status'] = True

        return return_dict

    def close(self):
        """
        Function to close the connection with the CDA ePortal API endpoint
        Returns:
            None
        """
        try:
            self.get_http_connection().close()
        except Exception as err:
            Log.error("Exception while closing CDA ePortal API. {}".format(err))

    def __del__(self):
        """
        destructor method, this is called when an object is garbage collected.
        Returns:
            None
        """
        if self.get_http_connection().is_active() is True:
            self.get_http_connection().close()
