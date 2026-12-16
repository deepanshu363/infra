"""
CDA API regression unit test file
"""
__copyright__ = "Copyright 2020, McAfee"
__author__ = "shravan_bommu@mcafee.com"

import re
from time import sleep
from datetime import datetime
import argparse

from lib.cda.api.services import CdaApi
from lib.cda.portal.portal import CdaPortal
from utils.logger import Log
from utils.proteto_exception import ProtetoException
from utils.proteto_thread import ProtetoThread
from utils.json_operation import JsonOperation
from utils.test_result import TestResults
from test.app.cda.unit_tests.input_config.cda_portal_cda_viewer import CdaPortalCred
from test.app.cda.cda_eportal_api_regression.config import *


class CDAEPortalAPIRegressionTest:
    """
    This Test script is used to test below cda APIs
    'getConfig', 'duplicateConfig', createPod', getJobStatus, 'freeLease', 'getTestResults',
    'getCDAMachines', 'ExecuteAsync', 'getConfigIDFromPodNumber'
    """
    def __init__(self, environment=None):
        Log.info("---- CDAEPortalAPIRegressionTest ----")
        self.test_result_obj = TestResults(test_suite_name='CDA ePortal API Regression')
        self.username, self.password = CdaPortalCred.get_cred()
        self.environment = environment if environment is not None else "staging"
        self.cda_api_obj = CdaApi(self.username, self.password, environment=self.environment)
        self.thread_count = 1
        self.thread_list = []
        self.configs_list_for_api_regression = []
        self.base_config_name = None

    def set_up(self):
        """
        Set up test environment
        """
        """
                Create test result and cda api objects.
                initialize thread_count, thread_list variables
                """
        Log.info("-- set_up() --")
        self.base_config_name = base_config_for_test.get("config_name")
        self.base_config_name = self.base_config_name + CDAEPortalAPIRegressionTest.__get_name_string()
        step_id = self.test_result_obj.add_test_case(
            'Create Base config for the test: Config name {}'.format(self.base_config_name))

        portal = CdaPortal(self.username, self.password, environment=self.environment, check_browser=False, headless=True)
        portal.get_browser().refresh()
        base_config_for_test.update({'config_name': self.base_config_name})
        config_id = portal.create_config(base_config_for_test)
        portal.close()

        if config_id == 1:
            Log.error("Failed to create base config")
            Log.info("Aborting......")
            self.test_result_obj.save_test_results(publish=True)
            self.test_result_obj.update_test_case_status(step_id, 'Fail')
            self.test_result_obj.update_test_case_exit_message(step_id,
                                                               "Error while creating config for {}".
                                                               format(self.base_config_name))
            self.test_result_obj.save_test_results(publish=True)
            return ProtetoException("Failed to create base config")
        else:
            self.base_config_id = config_id
            self.test_result_obj.update_test_case_status(step_id, 'Pass')
            self.configs_list_for_api_regression.append(self.base_config_id)
            Log.info("List of Configs for test: {}".format(self.configs_list_for_api_regression))
            return 0

    def test_cda_api_regression(self):
        """Below all APIs tests starts from this method.
        'getConfig', 'duplicateConfig', createPod', getJobStatus, 'freeLease', 'getTestResults',
        'getCDAMachines', 'ExecuteAsync', 'getConfigIDFromPodNumber'
        # """
        Log.info("-- test_cda_api_regression() --")
        for _ in range(4):
            self.verify_get_cda_machines()
            sleep(5)

        for i in range(len(self.configs_list_for_api_regression)):
            thread = ProtetoThread(target=self.run_test, args=(self.configs_list_for_api_regression[i], i),
                                   name="CDA API REGRESSION " + str(i))
            self.thread_list.append(thread)
            thread.start()
            sleep(5)

        return_value = self.wait_for_all_tests_to_finish()
        self.delete_config_using_ui(self.base_config_id)
        Log.info("Test Results Data: {}".format(self.test_result_obj.
                                                save_test_results(publish=True)))

        if self.test_result_obj.get_test_suite_status().lower() == "fail" or return_value != 0:
            return ProtetoException("'CDA API Regression Failed")
        return 0

    @staticmethod
    def __get_name_string():
        return '_'.join(re.sub(r'[-\s:.]+', '_', str(datetime.now())).split('_')[:-1])

    def run_test(self, config, index):
        """
        Below APIs tests runs from this method
        'getConfig', 'duplicateConfig', 'modifyConfig', createPod', getJobStatus, 'freeLease', 'getTestResults',
        'getCDAMachines', 'ExecuteAsync', 'getConfigIDFromPodNumber'
        Args:
            config (str): Original config to use for the test
            index (int): Loop count

        Returns:
            0: Success
            1: Fail

        """
        Log.info("-- run_test() --")
        self.verify_pod_usage()
        self.verify_validate_config(config)
        get_config_response = self.verify_get_config_api(config)
        if get_config_response == 1:
            return 1
        new_config = self.verify_duplicate_config_api(config, index)
        if new_config == 1:
            return 1
        self.verify_is_shareable(new_config)
        self.verify_modify_config(new_config)
        self.verify_create_pod_api_tests(new_config)
        job_guid = self.verify_create_pod_api(new_config)
        if job_guid == 1:
            return 1
        sleep(15 + index)
        get_lease_list_response = self.verify_get_lease_list(config_id=new_config, job_guid=job_guid)
        job_status_response = self.verify_job_running_apis(index, job_guid)
        svc_extend_lease_response = self.verify_svc_extend_lease(jms_id=job_guid)
        free_lease_response = self.verify_free_lease_api(job_guid)

        if job_status_response or free_lease_response or svc_extend_lease_response or get_lease_list_response:
            return 1
        return 0

    def verify_pod_usage(self):
        """
        Test <ePortal_host>/Services/CDA/Users/<domain>/<user>/podUsage with valid and invalid domain and users.
        Args:
        Returns:
            Return 0
        """
        Log.step("-- verify_pod_usage --")
        domain_list = ["cda", "invalid_domain"]
        users_list = ["cdaviewer", "invalid_user"]
        for user in users_list:
            for domain in domain_list:
                Log.info(f"podUsage Test for domain:{domain} user:{user}")
                test_case = self.test_result_obj.add_test_case(f"podUsage API Test for domain:{domain} user:{user}")
                response = self.cda_api_obj.pod_usage(domain=domain, user=user)
                if (user == "invalid_user" or domain == "invalid_domain") and response.status_code == 400:
                    self.test_result_obj.update_test_case_status(test_case, "Pass")
                elif response.status_code == 200 and response.user_id == 2204 and isinstance(response.resources, list):
                    self.test_result_obj.update_test_case_status(test_case, "Pass")
                else:
                    self.test_result_obj.update_test_case_status(test_case, "Fail")
                    Log.error(f"response.status_code: {response.status_code}")
                    Log.error(f"response.user_id: {response.user_id}")
                    Log.error(f"response.resources: {response.resources}")
                    Log.error(f"response.status: {response.status}")

        return 0

    def verify_is_shareable(self, config_id):
        """
        <ePortal_host>/Services/CDA/Configs/<config_id>/isShareable/<true or false> API Test
        Args:
            config_id (str): Original config to use for the test
        Returns:
            Return 0
        """
        Log.step("-- verify_is_shareable --")
        invalid_config = "123"
        shareable = ['true', 'false']
        for cid in [config_id, invalid_config]:
            expected_response_code = (404, 403) if cid == invalid_config else (200, 202)
            for test in shareable:
                Log.info(f"isShareable Test for config_id:{cid} shareable:{test}")
                test_case = self.test_result_obj.add_test_case(f"isShareable API with config_ID {cid} and {test}")
                response = self.cda_api_obj.is_shareable(config_id=cid, shareable=test)
                self.test_result_obj.update_test_case_status\
                    (test_case, "Pass" if response.get("status_code") in expected_response_code else "Fail")
        return 0

    def verify_get_lease_list(self, config_id, job_guid):
        """
        'Provisioning/CDAAPI/getLeaseListForConfig/' API Test
        Args:
            config_id (str): Original config to use for the test
            job_guid (str): expected Jobid in lease list
        Returns:
            0: Success
            1: Fail
        """
        Log.step("-- verify_get_lease_list with valid config_id --")
        test_status = "Pass"
        test_case = self.test_result_obj.add_test_case("getLeaseListForConfig API with valid config_ID")
        response = self.cda_api_obj.get_lease_list(config_id=config_id)
        if response.get("status_code") == 200 and response.get("response").get("Status") == 'Ok':
            for lease in response.get("response", {}).get("Content", []):
                if len(lease.get("podNumber")) == 3 and lease.get("jmsID") == job_guid and \
                        lease.get("Solution_ID") == config_id:
                    self.test_result_obj.update_test_case_status(test_case, "Pass")
        else:
            self.test_result_obj.update_test_case_status(test_case, "Fail")
            Log.error(f"verify_get_lease_list status_code: {response.get('status_code')}")
            Log.error(f"verify_get_lease_list Status: {response.response.get('response').get('Status')}")
            Log.error(f"verify_get_lease_list Lease List: {response.get('response', {}).get('Content', [])}")
            test_status = "Fail"

        Log.step("-- verify_get_lease_list with invalid config_id --")
        test_case = self.test_result_obj.add_test_case("getLeaseListForConfig API with invalid config_ID")
        invalid_config_id = "123"
        response = self.cda_api_obj.get_lease_list(config_id=invalid_config_id)
        if response.get("status_code") == 404 and response.get("response").get("Status") == 'Error' \
                and response.get("response").get("Message") == 'Config not found! Id:{} or Name:'.format(
            invalid_config_id):
            self.test_result_obj.update_test_case_status(test_case, "Pass")
        else:
            self.test_result_obj.update_test_case_status(test_case, "Fail")
            Log.error(f"verify_get_lease_list status_code: {response.get('status_code')}")
            Log.error(f"verify_get_lease_list Status: {response.response.get('response').get('Status')}")
            Log.error(f"verify_get_lease_list Message: {response.response.get('response').get('Message')}")
            test_status = "Fail"
        return 0 if test_status == "Pass" else 1

    def verify_svc_extend_lease(self, jms_id):
        Log.step("-- verify_svc_extend_lease with valid jmsID --")
        test_status = "Pass"
        test_case = self.test_result_obj.add_test_case("svcExtendLease API with valid jmsID")
        response = self.cda_api_obj.svc_extend_lease(jms_id=jms_id)
        if response.success is True and response.status_code == 0\
                and "was extended, and will now end at" in response.status_message:
            self.test_result_obj.update_test_case_status(test_case, "Pass")
        else:
            self.test_result_obj.update_test_case_status(test_case, "Fail")
            Log.error(f"verify_svc_extend_lease Success: {response.success}")
            Log.error(f"verify_svc_extend_lease StatusCode: {response.status_code}")
            Log.error(f"verify_svc_extend_lease StatusMessage: {response.status_message}")
            Log.error(f"verify_svc_extend_lease retObject: {response.ret_object}")
            test_status = "Fail"

        Log.step("-- verify_svc_extend_lease with valid jmsID --")
        test_case = self.test_result_obj.add_test_case("svcExtendLease API with invalid jmsID")
        response = self.cda_api_obj.svc_extend_lease(jms_id="12345")
        if response.success is False and response.status_code == -255 \
                and "An exception occurred while trying to extend the Lease on your Job" in response.status_message:
            self.test_result_obj.update_test_case_status(test_case, "Pass")
        else:
            self.test_result_obj.update_test_case_status(test_case, "Fail")
            Log.error(f"verify_svc_extend_lease Success: {response.success}")
            Log.error(f"verify_svc_extend_lease StatusCode: {response.status_code}")
            Log.error(f"verify_svc_extend_lease StatusMessage: {response.status_message}")
            Log.error(f"verify_svc_extend_lease retObject: {response.ret_object}")
            test_status = "Fail"
        return 0 if test_status == "Pass" else 1

    def verify_validate_config(self, config):
        Log.step("-- verify_validate_config() --")
        test_case = self.test_result_obj.add_test_case("validateConfig API with error input")
        validate_config_payload_with_error.update({"Config_Id": config})
        response = self.cda_api_obj.validate_config(validate_config_payload_with_error)
        if response.status == "Error" and response.message == validate_config_error_message:
            self.test_result_obj.update_test_case_status(test_case, "Pass")
        else:
            self.test_result_obj.update_test_case_status(test_case, "Fail")
            Log.error(f"verify_validate_config status: {response.status}")
            Log.error(f"verify_validate_config message: {response.message}")

        test_case = self.test_result_obj.add_test_case("validateConfig API without errors")
        validate_config_payload.update({"Config_Id": config})
        response = self.cda_api_obj.validate_config(validate_config_payload)
        if response.status_message is None and response.message == "" and response.status == 200 \
                and response.user_errors == [] and response.user_errors == []:
            self.test_result_obj.update_test_case_status(test_case, "Pass")
        else:
            self.test_result_obj.update_test_case_status(test_case, "Fail")
            Log.error(f"verify_validate_config message: {response.message}")
            Log.error(f"verify_validate_config status: {response.status}")
            Log.error(f"verify_validate_config status_message: {response.status_message}")
            Log.error(f"verify_validate_config user_errors: {response.user_errors}")
            Log.error(f"verify_validate_config user_warnings: {response.user_warnings}")

    def verify_modify_config(self, new_config):
        """
        This method used to test the modifyConfig API with valid and invalid inputs
        Args:
            new_config: Newly created config using duplicateConfig API

        Returns:
            None
        """
        Log.step("-- verify_modify_config() --")
        for test in modify_config_tests:
            test_name = test["Test Case"]
            request = test["payload"]
            expected_code = test["expected_code"]
            Log.info("-- Test Name: {} --".format(test_name))
            test_case = self.test_result_obj.add_test_case("modifyConfig API with " + test_name)
            request.update({"Config_Id": str(new_config)})
            Log.info("-- modifyConfig Request: {} --".format(request))
            status_response = self.cda_api_obj.modify_config(request)
            if test_name.startswith("Valid") is True:
                if status_response.get("status") is True:
                    self.test_result_obj.update_test_case_status(test_case, "Pass")
                else:
                    self.test_result_obj.update_test_case_status(test_case, "Fail")
            else:
                if status_response.get("status") is False:
                    self.test_result_obj.update_test_case_status(test_case, "Pass")
                else:
                    self.test_result_obj.update_test_case_status(test_case, "Fail")
            if expected_code != status_response['status_code']:
                self.test_result_obj.update_test_case_status(test_case, "Fail")

    def verify_create_pod_api_tests(self, new_config=None):
        Log.step("-- verify_create_pod_api_tests() --")
        for test in create_pod_tests:
            test_name = test["Test Case"]
            request = test["payload"]
            expected_code = test["expected_code"]
            Log.info("-- Test Name: {} --".format(test_name))
            test_case = self.test_result_obj.add_test_case("createPod API with " + test_name)
            request.update({"Config_Id": str(new_config)})
            Log.info("-- createPod Request: {} --".format(request))
            status_response = self.cda_api_obj.create_pod(request)
            Log.info("Test Name:{}, Response: {}".format(test_name, status_response))
            if test_name.startswith("Valid") is True:
                if status_response.get("status") is True:
                    self.test_result_obj.update_test_case_status(test_case, "Pass")
                else:
                    self.test_result_obj.update_test_case_status(test_case, "Fail")
            else:
                if status_response.get("status") is False:
                    self.test_result_obj.update_test_case_status(test_case, "Pass")
                else:
                    self.test_result_obj.update_test_case_status(test_case, "Fail")
            if expected_code != status_response['status_code']:
                self.test_result_obj.update_test_case_status(test_case, "Fail")

    def verify_get_cda_machines(self):
        """
        Test getCDAMachines API
        This method runs individually and called in test_cda_api_regression.
        Returns:
            1: Fail
            0: Pass
        """
        Log.info("-- verify_get_cda_machines() --")

        test_case = self.test_result_obj.add_test_case("getCDAMachines API")
        status_response = self.cda_api_obj.get_cda_machines()
        if status_response.get('status_code') == 404:
            self.test_result_obj.update_test_case_status(test_case, "Fail")
            Log.error("Status code is wrong")
            return 1
        if not status_response.get('status'):
            self.test_result_obj.update_test_case_status(test_case, "Fail")
            Log.error("Error while checking job status")
            return 1
        if status_response.get('status_code') == 200:
            self.test_result_obj.update_test_case_status(test_case, "Pass")
            return 0

    def verify_execute_async(self, pod_num, job_guid):
        """
        Test ExecuteAsync API
        Args:
            pod_num (str): getting from response of verify_get_job_status
            job_guid (str):getting from response of verify_create_pod

        Returns:
            1: Fail
            0: Pass
        """
        Log.info("-- verify_execute_async() --")
        test_case = self.test_result_obj.add_test_case("ExecuteAsync API")
        hostname = pod_num + "CTRL"
        input_json = {"podNumber": pod_num, "jobGuid": job_guid,
                      "commandLine": "ipconfig", "hostName": hostname}
        status_response = self.cda_api_obj.execute_async(input_json)

        if status_response.get('status_code') == 200:
            self.test_result_obj.update_test_case_status(test_case, "Pass")
            Log.info("Test ExecuteAsync is Pass")
            Log.info("Test ExecuteAsync response of status code is 200")
            start_time = status_response['response']['startTime']
            pid = status_response['response']['PID']
            self.verify_wait_for_execute_status(pod_num, job_guid, start_time, pid)
            return 0
        else:
            self.test_result_obj.update_test_case_status(test_case, "Fail")
            Log.info("Test ExecuteAsync is Fail")
            Log.info("Test ExecuteAsync response of status code is " + str(status_response.get('status_code')))
            return 1

    def verify_wait_for_execute_status(self, pod_num, job_guid, start_time, pid):
        """
        Test WaitForExecuteStatus API
        Args:
            pod_num (str): getting from response of verify_get_job_status
            job_guid (str):getting from response of verify_create_pod
            start_time (str):getting from response of ExecuteAsync API
            pid (str):getting from response of ExecuteAsync

        Returns:
            1: Fail
            0: Pass
        """
        hostname = pod_num + "CTRL"
        test_case = self.test_result_obj.add_test_case("WaitForExecuteStatus API")
        input_wait_for_execute_status = {"podNumber": pod_num, "jobGuid": job_guid,
                                         "startTime": start_time, "pid": pid,
                                         "timeOut": 60, "hostName": hostname}
        status_response = self.cda_api_obj.wait_for_execute_status(input_wait_for_execute_status)
        if status_response.get('status_code') == 200:
            self.test_result_obj.update_test_case_status(test_case, "Pass")
            Log.info("Test WaitForExecuteStatus is Pass")
            Log.info("Test WaitForExecuteStatus response of status code is 200")
            return 0
        else:
            self.test_result_obj.update_test_case_status(test_case, "Fail")
            Log.info("Test WaitForExecuteStatus is Fail")
            Log.info("Test WaitForExecuteStatus response of status code is " + str(status_response.get('status_code')))
            return 1

    def verify_job_running_apis(self, index, job_guid):
        """
        From this method calling verify_get_job_status, verify_get_test_results,
        verify_execute_async, verify_get_config_id_from_pod_num
        Args:
            index (int): for loop index (test_cda_api_regression)
            job_guid (str): getting from response of verify_job_running_apis

        Returns:
            1: Fail
            0: Pass
        """
        Log.info("-- verify_job_running_apis() --")

        start_time = datetime.now()
        sleep_counter = 0
        test_case = self.test_result_obj.add_test_case("getJobStatus with valid Guid")
        while True:
            status_response = self.verify_get_job_status(job_guid)
            status = status_response.get('Content').get('Job_Status')
            pod_number = status_response.get('Content').get('Pod_Number')
            config_id = status_response.get('Content').get('Config_ID')
            if status == 404 or status == 1:
                sleep_counter += 1
                if sleep_counter > 4:
                    self.test_result_obj.update_test_case_status(test_case, "Fail")
                    return 1
                Log.info("Sleeping for some time")
                sleep(20)
                continue
            if str(status).lower() == 'completed':
                sleep(10 + index)
                self.test_result_obj.update_test_case_status(test_case, "Pass")
                self.verify_get_test_results(job_guid)
                self.verify_execute_async(pod_number, job_guid)
                break
            elif str(status).lower() == 'completed_with_error':
                self.test_result_obj.update_test_case_status(test_case, "Fail")
                return 1
            else:
                self.test_result_obj.update_test_case_status(test_case, "Pass")
                Log.info("Waiting for job " + str(job_guid) + " to complete")
                sleep(300)
            if (datetime.now() - start_time).total_seconds() >= 5400:
                self.test_result_obj.update_test_case_status(test_case, "Fail")
                return 1
            status_response = self.cda_api_obj.get_job_status(job_guid)
            status_response = status_response.get('response')
            status = status_response.get('Content').get('Job_Status')
            pod_number = status_response.get('Content').get('Pod_Number')
            config_id = status_response.get('Content').get('Config_ID')
            self.verify_get_config_id_from_pod_num(pod_number, config_id)
            self.verify_get_job_status_with_invalid_guid()
        sleep(5 + index)
        return 0

    def verify_get_test_results(self, guid):
        """
        Test getTestResults API
        Args:
            guid (str): getting from response of verify_get_test_results

        Returns:
            1: Fail
            0: Pass
        """
        Log.info("-- verify_get_test_results() --")

        test_case = self.test_result_obj.add_test_case("getTestResults API")
        status_response = self.cda_api_obj.get_test_results(guid)
        response = status_response.get('response')

        if response.get('Status') == "Error":
            self.test_result_obj.update_test_case_status(test_case, "Pass")
            Log.error("Test Results not available for this guid " + str(guid))
            return 0

        if response.get('Status') == "Ok":
            self.test_result_obj.update_test_case_status(test_case, "Pass")
            Log.error("Test Results available for this guid " + str(guid))
            return 0

        if status_response.get('status_code') == 404:
            self.test_result_obj.update_test_case_status(test_case, "Fail")
            Log.error("Job GUID not found")
            return 1

        if not status_response.get('status'):
            self.test_result_obj.update_test_case_status(test_case, "Fail")
            Log.error("Error while checking job status")
            return 1

        return 0

    def verify_get_job_status(self, job_id):
        """
        Test getJobStatus API
        Args:
            job_id (str): getting from response of verify_get_job_status
        Returns:
            1: Fail
            0: Pass
        """
        Log.info("-- verify_get_job_status() --")

        status_response = self.cda_api_obj.get_job_status(job_id)
        if status_response.get('status_code') == 404:
            Log.error("Job GUID not found")
            return 404
        if not status_response.get('status'):
            Log.error("Error while checking job status")
            return 1
        status_response = status_response.get('response')

        return status_response

    def verify_get_job_status_with_invalid_guid(self):
        """
        Test getJobStatus API with input of invalid Guid
        Args:
        Returns:
            None
        """
        Log.info("-- verify_get_job_status_with_invalid_guid() --")
        test_case = self.test_result_obj.add_test_case("getJobStatus with Invalid Guid")
        status_response = self.cda_api_obj.get_job_status("Invalid job id")
        if status_response.get('status') is False:
            self.test_result_obj.update_test_case_status(test_case, "Pass")
        else:
            Log.error("Error while checking job status for invalid Guid")
            self.test_result_obj.update_test_case_status(test_case, "Fail")

    def verify_get_config_id_from_pod_num(self, pod_number, config_id):
        """
        Test getConfigIdFromPodNumber API with Valid and Invalid Pod number
        Args:
            pod_number (str): getting from verify_get_job_status response
            config_id (str): Expected config number from the response

        Returns:
            None
        """
        Log.info("verify_get_config_id_from_pod_num")
        Log.info("Input POD Number: {},  Config_ID: {}".format(pod_number, config_id))
        for test in config_id_from_pod_number_tests:
            test_case = self.test_result_obj.add_test_case("getConfigIDFromPodNumber with " + test)
            if test.startswith("Valid") is True:
                status_response = self.cda_api_obj.get_config_id_from_pod_num(pod_number)
                if status_response.get('status_code') == 404 and status_response.get('status') is False:
                    Log.error("Error: Config {} not found POD number {}".format(config_id, pod_number))
                    Log.error("get_config_id_from_pod_num response: {}".format(status_response))
                    self.test_result_obj.update_test_case_status(test_case, "Fail")
                else:
                    self.test_result_obj.update_test_case_status(test_case, "Pass")
                    response = status_response.get('response')
                    if config_id == config_id:
                        Log.error("Verified Config ID")
                    else:
                        Log.error("Config ID" + str(config_id) + "Not matching with" + str(response))
                        self.test_result_obj.update_test_case_status(test_case, "Fail")
            else:
                status_response = self.cda_api_obj.get_config_id_from_pod_num("1")
                if status_response.get('status') is False:
                    self.test_result_obj.update_test_case_status(test_case, "Pass")
                else:
                    self.test_result_obj.update_test_case_status(test_case, "Fail")
                    Log.error("Response with Invalid POD: {}".format(status_response))

    def delete_config_using_ui(self, config):
        """
        This method used to delete the duplicated configs using UI
        Args:
            config (str): Config id  (which returns from verify_duplicate_config_api)

        Returns:
            0: Successfully deleted the config
            1: Failure to delete the config
        """
        Log.info("delete_config_using_ui")
        test_case = self.test_result_obj.add_test_case("Delete Config using UI")
        cda_portal_obj = CdaPortal(username=self.username, password=self.password, environment=self.environment,
                                   check_browser=False, headless=True)
        cda_portal_obj.get_browser().refresh()
        config_name = cda_portal_obj.filter_config_id(config)
        if config_name == 1:
            self.test_result_obj.update_test_case_status(test_case, "Fail")
            Log.error("Error while filtering the config")
            return 1
        Log.info("Config to be deleted: " + str(config_name))
        cda_portal_obj.get_browser().refresh()
        delete_response = cda_portal_obj.delete_config_by_name(config_name)
        cda_portal_obj.close()
        if isinstance(delete_response, ProtetoException):
            Log.error(str(delete_response))
            return 1
        elif delete_response == 1:
            Log.error("Error while deleting the config")
            self.test_result_obj.update_test_case_status(test_case, "Fail")
            return 1
        else:
            self.test_result_obj.update_test_case_status(test_case, "Pass")
            Log.info("Config Deleted")
            return 0

    def verify_get_config_api(self, config):
        """
        Test getConfig API valid and invalid config
        Args:
            config (str): getting from config file configs_list_for_api_regression list

        Returns:
            0 : if config exists in cda database
            1: is config doesn't exist in cda database
        """
        status = True
        Log.info("verify_get_config_api")
        for test_name in get_config_tests:
            test_case = self.test_result_obj.add_test_case("getConfig API with " + test_name)
            if test_name.startswith("Valid") is True:
                get_config_response = self.cda_api_obj.get_config(config)
                if get_config_response.get("status_code") == 200:
                    self.test_result_obj.update_test_case_status(test_case, "Pass")
                    Log.info(get_config_response)
                else:
                    Log.error(get_config_response)
                    self.test_result_obj.update_test_case_status(test_case, "Fail")
                    status = False
            else:
                get_config_response = self.cda_api_obj.get_config("1")
                if get_config_response.get("status") is False:
                    self.test_result_obj.update_test_case_status(test_case, "Pass")
                    Log.info(get_config_response)
                else:
                    Log.error(get_config_response)
                    self.test_result_obj.update_test_case_status(test_case, "Fail")
        return 0 if status is True else 1

    def verify_duplicate_config_api(self, config, index):
        """
        Test duplicateConfig API with valid and invalid inputs
        Args:
            config (str): getting from config file configs_list_for_api_regression list
            index (int): for loop index value

        Returns:
            new_config_id : if successfully duplicated the config
            1: Failed to duplicate the config
        """
        Log.info("verify_duplicate_config_api")
        test_case = self.test_result_obj.add_test_case("duplicateConfig API")
        new_config_name = "ProTeTo_Duplicate_of_" + str(config) + "_" + str(index)
        duplicate_config_response = self.cda_api_obj.duplicate_config({"fromConfigId": config,
                                                                       "newConfigName": new_config_name})

        if duplicate_config_response.get('status_code') == 400:
            message = (JsonOperation.get_json(duplicate_config_response.get('response'))).get('Message')
            if message.endswith("already in use : ") is True:
                get_config_response = self.cda_api_obj.get_config(new_config_name)
                config = get_config_response['response']['Config']["ID"]
                del_response = self.delete_config_using_ui(config)
                if del_response == 1:
                    return 1
                sleep(10)
                duplicate_config_response = self.cda_api_obj.duplicate_config({"fromConfigId": config,
                                                                               "newConfigName": new_config_name})
        if duplicate_config_response.get('status_code') == 200:
            new_config_id = duplicate_config_response.get('response').get('Content').get("ConfigId")
            self.test_result_obj.update_test_case_status(test_case, "Pass")
            Log.info("New Config ID: " + str(new_config_id))
            sleep(5 + index)
            return new_config_id
        else:
            self.test_result_obj.update_test_case_status(test_case, "Fail")
            Log.error(duplicate_config_response)
            sleep(5 + index)
            return 1

    def verify_create_pod_api(self, config):
        """
        Test createPOD API
        Args:
            config (str): Config id  (which returns from verify_duplicate_config_api)

        Returns:
            create_job_id : if POD created successfully
            1: Failed to create POD
        """
        Log.info("-- verify_create_pod_api() --")
        test_case = self.test_result_obj.add_test_case("createPod API")
        create_pod_input.update({"Config_Id": config})
        create_response = self.cda_api_obj.create_pod(create_pod_input)
        sleep(5)
        if not create_response.get('status'):
            Log.error("Error while leasing the config")
            Log.error(create_response.get('response'))
            self.test_result_obj.update_test_case_status(test_case, "Fail")
            return 1
        create_response = create_response.get('response')
        create_job_id = create_response.get('Content').get('JobGuid')
        Log.info("Lease JOB ID: " + str(create_job_id))
        self.test_result_obj.update_test_case_status(test_case, "Pass")
        return create_job_id

    def verify_free_lease_api(self, job_id):
        """
        THis method verifies valid and invalid Guid
        Args:
            job_id (str): job id  (which returns from verify_free_lease_api

        Returns:
            1: Fail (Failed to free a POD)
            0: Pass (Successfully freed a POD)

        """
        status = True
        Log.info("-- verify_free_lease_api() --")
        for test in free_lease_tests:
            test_case = self.test_result_obj.add_test_case("freeLease with " + test)
            if test.startswith("Valid"):
                free_response = self.cda_api_obj.free_lease(job_id)
                Log.info("freeLease response for Valid POD: ".format(free_response))
                if free_response.get('status') is False:
                    Log.error("Error while freeing the POD")
                    status = False
                    self.test_result_obj.update_test_case_status(test_case, "Fail")
                else:
                    self.test_result_obj.update_test_case_status(test_case, "Pass")
            else:
                free_response = self.cda_api_obj.free_lease("invalid_job_id")
                Log.info("freeLease response for Invalid POD: ".format(free_response))
                if free_response.get('status') is False:
                    self.test_result_obj.update_test_case_status(test_case, "Pass")
                else:
                    Log.error("Error while freeing the invalid POD")
                    status = False
                    self.test_result_obj.update_test_case_status(test_case, "Fail")
        return 0 if status is True else 1

    def wait_for_all_tests_to_finish(self):
        """
        Waiting for all threads to join
        """
        Log.info("-- wait_for_all_tests_to_finish() --")
        return_value = 0
        for thread in self.thread_list:
            return_value += thread.join()
        return return_value

    def teardown(self):
        Log.info("-- teardown() --")
        try:
            if self.cda_api_obj is not None:
                self.cda_api_obj.get_http_connection().close()
        except Exception as err:
            Log.error("Exception while closing the CDA API Connection. {}".format(err))


def main(input_data):
    Log.info('---------------------------------------- Main() ----------------------------------------')
    test_obj = CDAEPortalAPIRegressionTest(environment=input_data.environment)
    fail_flag = False
    setup_status = test_obj.set_up()
    if isinstance(setup_status, ProtetoException):
        fail_flag = True
        Log.fatal("Test Setup Failed")
    else:
        test_status = test_obj.test_cda_api_regression()
        if isinstance(test_status, ProtetoException):
            fail_flag = True
            Log.fatal("Test Failed")
    test_obj.teardown()
    if fail_flag:
        return ProtetoException("CDA ePortal API Regression Tests Have Failed.")
    else:
        Log.info("CDA ePortal API Regression Tests Passed")
        return 0


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description='Provide Environment to run  Test')
    parser.add_argument("--environment", "-e", type=str, required=False,
                        help="The environment against which the test has to be executed. By default we use Staging",
                        default='Staging')
    if not main(parser.parse_args()):
        exit(0)
    else:
        exit(1)
    Log.info('---------------------------------------- Done ----------------------------------------')
