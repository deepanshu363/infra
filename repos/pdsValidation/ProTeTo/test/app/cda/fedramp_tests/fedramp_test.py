__copyright__ = 'Copyright 2020, McAfee'
__author__ = 'Shravan_bommu@mcafee.com'

from utils.ssh_connection import SshConnection
from utils.power_shell_connection import PowerShellConnection

from test.app.cda.fedramp_tests.config import *
from test.app.cda.sanity_tests.input_config.cda_portal_cda_viewer import CdaPortalCred
from utils.logger import Log
from lib.cda.aasdk_api.services import AASDKApi
from utils.test_result import TestResults
from utils.proteto_thread import ProtetoThread
from lib.cda.portal.portal import CdaPortal
from lib.cda.api.services import CdaApi
from utils.proteto_exception import ProtetoException
from utils.browser.chrome import Chrome

import unittest
from datetime import datetime
from time import sleep
from lib.cda.nra.services import NRAApi
import os


class FedRampTest(unittest.TestCase):
    """
    Fed Ramp Test Class that can be used to verify that Fed ramp feature.
    """

    def setUp(self):
        Log.info("Test Set Up")
        self.result_object = TestResults(test_suite_name='Fedramp Test')
        setup_step_id = self.result_object.add_test_case('setup')
        self.setup_status = None
        try:
            self.username, self.password = CdaPortalCred.get_cred()
            if not cda_environment:
                Log.info("Running on specified URLs")
                Log.info("Portal URL: {}".format(cda_eportal_url))
                Log.info("API URL: {}".format(cda_api_url))
                self.api_object = CdaApi(self.username, self.password)
                self.result_object.update_test_case_environment(setup_step_id, 'Specific URLs')
            else:
                Log.info("Running on specified environment: {}".format(cda_environment))
                self.api_object = CdaApi(self.username, self.password)
                self.result_object.update_test_case_environment(setup_step_id, cda_environment)
            self.setup_status = True
            chrome_object = Chrome(check_browser=True)
            if not chrome_object:
                raise ProtetoException('Chrome Validation Failed.')
            chrome_object.close()
        except Exception as err:
            self.setup_status = False
            Log.error("Exception occurred in Setup. {}".format(err))
            self.result_object.set_test_suite_exit_message("Exception occurred in Setup. {}".format(err))

        if self.setup_status:
            self.result_object.update_test_case_status(setup_step_id, 'Pass')
        else:
            self.result_object.update_test_case_status(setup_step_id, 'Fail')

    def test(self):
        if not self.setup_status:
            self.result_object.set_test_suite_status('Fail')
            self.result_object.save_test_results(publish=True)
            self.fail("Setup Failed")

        cleanup_response = self.cleanup()
        if isinstance(cleanup_response, ProtetoException):
            self.result_object.set_test_suite_status('Fail')
            self.result_object.save_test_results(publish=True)
            self.fail("Cleanup Failed")

        Log.info("Starting the test.")
        config_dict = {}
        fail_flag = False
        try:
            Log.info("Start Creating and Leasing the Configs")
            thread_list = []
            for config in config_details:
                thread = ProtetoThread(target=self.create_and_lease, name="create_"+config['config_name'],
                                       args=(config,))
                thread_list.append(thread)
                config_dict[thread] = {'config_name': config['config_name']}
                thread.start()
                sleep(120)

            Log.info("Create/Lease Threads Started")

            Log.info("Wait for all Lease/Automation Job to be completed")
            for thread in thread_list:
                return_value = thread.join()
                if isinstance(return_value, ProtetoException):
                    fail_flag = True
                    Log.error("Thread {0} failed with error: {1}".format(thread.getName(), return_value))
                else:
                    config_dict[thread].update({'config_id': return_value[0], 'job_id': return_value[1],
                                                'pod_number': return_value[2]})

            if fail_flag:
                raise ProtetoException("Create/Lease failed")
            Log.info("Create/Lease of Configs Completed.")

            Log.info("Start Freeing the PODs and Deleting the Configs")
            thread_list = []
            for config in config_dict:
                config = config_dict[config]
                thread = ProtetoThread(target=self.free_and_delete, name="delete_"+config['config_name'],
                                       args=(config['config_name'], config['job_id'],))
                thread_list.append(thread)
                thread.start()
                sleep(30)
            Log.info("Free POD and Delete Config Threads Started")

            Log.info("Wait for all Free/Delete to be completed")
            for thread in thread_list:
                return_value = thread.join()
                if isinstance(return_value, ProtetoException):
                    fail_flag = True
                    Log.error("Thread {0} failed with error: {1}".format(thread.getName(), return_value))

            if fail_flag:
                raise ProtetoException("Free/Delete of Configs failed")

            Log.info("Freeing of PODs and Deletion of Configs Completed.")

        except Exception as err:
            fail_flag = True
            Log.error("Exception while running the test. {}".format(err))

        if fail_flag:
            self.result_object.set_test_suite_status('Fail')
            self.result_object.save_test_results(publish=True)
            self.fail("Test Failed")
        else:
            self.result_object.set_test_suite_status('Pass')
            self.result_object.save_test_results(publish=True)

    def create_and_lease(self, config):
        Log.info("-- create_and_lease() --")
        config_name = config['config_name']
        try:
            config_id = self.create_config(config_name, config)
            if isinstance(config_id, ProtetoException):
                return config_id

            lease_job_id = self.lease_config(config_name, config_id)
            if isinstance(lease_job_id, ProtetoException):
                return lease_job_id

            job_status_response = self.get_job_status(config_name, lease_job_id)
            if isinstance(job_status_response, ProtetoException):
                return job_status_response
            job_status, pod_num = job_status_response
            sleep(500)
            self.epo_reachability_test(lease_job_id, pod_num)
            self.domain_name_test(lease_job_id, pod_num)
            self.do_harden_clients(pod_num)
            self.do_audit_clients(pod_num)
            return config_id, lease_job_id, job_status[1]

        except Exception as err:
            return ProtetoException("Exception in create_and_lease function for config {0}. {1}".format(config_name,
                                                                                                       err))

    def epo_reachability_test(self, lease_job_id, pod_num):
        Log.info("-- epo_reachability_test() --")
        commands_to_execute = [ping_epo_fqdn.format(pod_num, pod_num, pod_num), ping_epo_machine_name.format(pod_num)]
        tests = ["ePO Rechability test using FQDN", "ePO Rechability test using Mcahine name"]

        for cmd, test in zip(commands_to_execute, tests):
            Log.info("--Test {}--".format(test))
            step_id = self.result_object.add_test_case(test)
            input_execute_async = {"podNumber": pod_num, "jobGuid": lease_job_id,
                                   "commandLine": cmd,
                                   "hostName": ctrl_machine_name.format(pod_num)}
            Log.info("input_execute_async: {}".format(input_execute_async))
            result = self.api_object.execute_async(input_execute_async)
            Log.info("executeAsync Response: {}".format(result))
            input_wait_for_execute_status = {"podNumber": pod_num, "jobGuid": lease_job_id,
                                             "startTime": result['response']['startTime'], "pid": result['response']['PID'],
                                             "timeOut": 60, "hostName": ctrl_machine_name.format(pod_num)}
            Log.info("input_wait_for_execute_status: {}".format(input_wait_for_execute_status))
            result = self.api_object.wait_for_execute_status(input_wait_for_execute_status)
            response = result['response']['result']
            Log.info("wait_for_execute_status result: {}".format(response))
            if response.__contains__("Lost = 0 (0% loss"):
                self.result_object.update_test_case_status(step_id, 'Pass')
            else:
                self.result_object.update_test_case_status(step_id, 'Fail')

    def domain_name_test(self, lease_job_id, pod_num):
        Log.info("-- domain_name_test() --")
        domain_step_id = self.result_object.add_test_case('Domain name test POD {}'.format(pod_num))
        pod_machines_info = self.api_object.get_pod_machines_info(lease_job_id)
        status = True

        for machine in pod_machines_info:
            if "AppCreate" in machine['Machine_Name']:
                continue
            vm = machine.get('IP')
            os.environ["NO_PROXY"] = vm
            os_type = machine.get('OS_Type')
            if os_type == "windows":
                command = 'c:\\windows\\system32\\cmd.exe /c "systeminfo | findstr /B /C:\"Domain\" /C:\"Host Name:\""'
            else:
                command = "domainname -d"

            Log.info("Testing {}".format(vm))

            try:
                nra_obj = NRAApi(vm)
                response = nra_obj.nra_sync_execute(command)

                expected_domain_name = pod_num + 'int.' + pod_num + '.local'
                if response['status_code'] == 200:
                    if (expected_domain_name.lower() in response["response"].lower()) is True:
                        Log.info("Domain Name is as expected: {}".format(expected_domain_name))
                        if status is not False:
                            self.result_object.update_test_case_status(domain_step_id, 'Pass')
                    else:
                        status = False
                        Log.info("Domain Name Not as expected: {}".format(expected_domain_name))
                        self.result_object.update_test_case_status(domain_step_id, 'Fail')
                else:
                    status = False
                    Log.info("Vm {0} response code is {1}".format(vm, response["status_code"]))
                    self.result_object.update_test_case_status(domain_step_id, 'Fail')

            except Exception as err:
                Log.error("Exception while connecting to {0}. {1}".format(vm, err))

            Log.info("----------------------------------------------------------------------------")

    def do_harden_clients(self, pod_num):
        Log.info("-- do_harden_clients() --")
        harden_step_id = self.result_object.add_test_case('Harden Clients Test POD {}'.format(pod_num))
        self.fedramp_api_obj = AASDKApi(pod_num=pod_num)
        response = self.fedramp_api_obj.do_harden_clients(request_input)
        if response.get('status_code') == 200:
            Log.info(response)
            response = response.get('response')
            pod_machines_list = []
            details = response.get("details")
            for key, val in details.items():
                if val is True:
                    pod_machines_list.append(key)
            Log.info("True status Machines List: " + str(pod_machines_list))
            machines_list = []
            for i in pod_machines_list:
                machines_list.append(i[3:])
            if machines_list.sort() == expected_res_machine_list.sort() and (response.get("success") is True):
                self.result_object.update_test_case_status(harden_step_id, 'Pass')
            else:
                self.result_object.update_test_case_status(harden_step_id, 'Fail')
        else:
            Log.info("Status Code:" + response.get('status_code'))

    def do_audit_clients(self, pod_num):
        Log.info("-- do_harden_clients() --")
        audit_step_id = self.result_object.add_test_case('Audit Clients Test POD {}'.format(pod_num))
        response = self.fedramp_api_obj.do_audit_clients(request_input)
        if response.get('status_code') == 200:
            response = response.get('response')
            Log.info(response)
            pod_machines_list = []
            details = response.get("details")
            for machine, result in details.items():
                audit_status = result.get("audit")
                pod_machines_list.append(machine)
            Log.info("True status Machines List: " + str(pod_machines_list))
            machines_list = []
            for i in pod_machines_list:
                machines_list.append(i[3:])
            if machines_list.sort() == expected_res_machine_list.sort() and (response.get("success") is True):
                self.result_object.update_test_case_status(audit_step_id, 'Pass')
            else:
                self.result_object.update_test_case_status(audit_step_id, 'Fail')
        else:
            Log.info("Status Code:" + response.get('status_code'))

    def lease_config(self, config_name, config_id, lease_type='LEASE', test_name=None):
        Log.info("-- lease_config() --")
        step_id = self.result_object.add_test_case('Lease config {}'.format(config_name))
        try:
            Log.info("Lease the Config {0} for type {1}".format(config_id, lease_type))
            input_dict = {"Config_Id": config_id, "Execute_Inputs": {"Type": lease_type}}
            if test_name:
                input_dict["Execute_Inputs"]["Test_Name"] = test_name
            lease_response = self.api_object.create_pod(input_dict)
            if lease_response == 1 or not lease_response.get('status'):
                response_string = ''
                if isinstance(lease_response, dict) and 'response' in lease_response:
                    response_string = lease_response.get('response')
                self.result_object.update_test_case_status(step_id, 'Fail')
                self.result_object.update_test_case_exit_message(step_id,
                                                                 "Error while leasing the config {0}. {1}".
                                                                 format(config_name, response_string))
                return ProtetoException("Error while leasing the config {0}. {1}".format(config_name, response_string))
            lease_response = lease_response.get('response')
            create_job_id = lease_response.get('Content').get('JobGuid')
            Log.info("Lease JOB GUID: " + str(create_job_id))
            Log.info("Lease Job Started for config {}".format(config_name))
            self.result_object.update_test_case_status(step_id, 'Pass')
            return create_job_id
        except Exception as err:
            self.result_object.update_test_case_status(step_id, 'Fail')
            self.result_object.update_test_case_exit_message(step_id,
                                                             "Error while calling createPod API. {}".format(err))
            return ProtetoException("Error while calling createPod API. {}".format(err))

    def create_config(self, config_name, config_dict):
        Log.info("-- create_config() --")
        portal = None
        step_id = self.result_object.add_test_case('Create config {}'.format(config_name))
        try:
            if not cda_environment:
                portal = CdaPortal(self.username, self.password, url=cda_eportal_url, check_browser=False, headless =True)
            else:
                portal = CdaPortal(self.username, self.password, environment=cda_environment, check_browser=False, headless =True)
            Log.info("Create Config {}".format(config_name))
            config_id = portal.create_config(config_dict)
            portal.close()
            if config_id == 1:
                self.result_object.update_test_case_status(step_id, 'Fail')
                self.result_object.update_test_case_exit_message(step_id,
                                                                 "Error while creating config for {}".
                                                                 format(config_name))
                return ProtetoException("Error while creating config for {}".format(config_name))
            Log.info("Config Created")
            self.result_object.update_test_case_status(step_id, 'Pass')
            return config_id
        except Exception as err:
            if portal is not None:
                portal.close()
            self.result_object.update_test_case_status(step_id, 'Fail')
            self.result_object.update_test_case_exit_message(step_id, 'Error while creating config. {}'.format(err))
            return ProtetoException('Error while creating config. {}'.format(err))

    def get_job_status(self, config_name, lease_job_id):
        Log.info("-- get_job_status() --")
        step_id = self.result_object.add_test_case('Get job status {}'.format(config_name))
        try:
            Log.info("Wait for the Lease job to Complete. Max wait period is 2 hours.")
            sleep(5)
            start_time = datetime.now()
            while True:
                job_status_response = self.api_object.get_job_status(lease_job_id)
                response_string = ''
                if isinstance(job_status_response, dict) and 'response' in job_status_response:
                    response_string = job_status_response.get('response')
                if job_status_response == 1 or not job_status_response.get('status'):
                    self.result_object.update_test_case_status(step_id, 'Fail')
                    return ProtetoException("Error while checking job status. {}".format(response_string))
                job_status_response = job_status_response.get('response')
                job_status = job_status_response.get('Content').get('Job_Status')
                pod_number = job_status_response.get('Content').get('Pod_Number')
                if job_status.lower() == 'completed_with_error':
                    self.result_object.update_test_case_status(step_id, 'Fail')
                    return ProtetoException("The lease job failed with error. {}".format(response_string))
                if job_status.lower() == 'completed':
                    break
                if (datetime.now() - start_time).total_seconds() > 21600:
                    self.result_object.update_test_case_status(step_id, 'Fail')
                    self.result_object.update_test_case_exit_message(step_id,
                                                                     "Timeout while waiting for the job to complete.")
                    return ProtetoException("Timeout while waiting for the job to complete.")
                sleep(300)
            Log.info("Lease Job Completed for config {}".format(config_name))
            self.result_object.update_test_case_status(step_id, 'Pass')
            return job_status, pod_number
        except Exception as err:
            self.result_object.update_test_case_status(step_id, 'Fail')
            return ProtetoException("Error while getting the job status. {}".format(err))

    def free_pod(self, config_name, job_id):
        Log.info("-- free_pod() --")
        step_id = self.result_object.add_test_case('Free pod {}'.format(config_name))
        try:
            free_response = self.api_object.free_lease(job_id)
            if free_response == 1 or not free_response['status']:
                response_string = ''
                if isinstance(free_response, dict) and 'response' in free_response:
                    response_string = free_response['response']
                self.result_object.update_test_case_status(step_id, 'Fail')
                return ProtetoException("Error while freeing the POD of Config {0}. {1}".format(config_name,
                                                                                                response_string))
            self.result_object.update_test_case_status(step_id, 'Pass')
            return 0
        except Exception as err:
            self.result_object.update_test_case_status(step_id, 'Fail')
            return ProtetoException("Exception while Freeing the POD. {}".format(err))

    def delete_config(self, config_name):
        Log.info("-- delete_config() --")
        portal = None
        step_id = self.result_object.add_test_case('Delete config {}'.format(config_name))
        try:
            if not cda_environment:
                portal = CdaPortal(self.username, self.password, url=cda_eportal_url, check_browser=False, headless=True)
            else:
                portal = CdaPortal(self.username, self.password, environment=cda_environment, check_browser=False, headless=True)
            response = portal.delete_config_by_name(config_name)
            portal.close()
            if response == 1:
                self.result_object.update_test_case_status(step_id, 'Fail')
                return ProtetoException("Error while deleting the config.")
            else:
                self.result_object.update_test_case_status(step_id, 'Pass')
                return 0
        except Exception as err:
            if portal is not None:
                portal.close()
            self.result_object.update_test_case_status(step_id, 'Fail')
            return ProtetoException("Exception while deleting the config. {}".format(err))

    def filter_config(self, config_name):
        Log.info("-- filter_config() --")
        portal = None
        try:
            if not cda_environment:
                portal = CdaPortal(self.username, self.password, url=cda_eportal_url, check_browser=False, headless=True)
            else:
                portal = CdaPortal(self.username, self.password, environment=cda_environment, check_browser=False, headless=True)
            response = portal.filter_config_name(config_name)
            portal.close()
            if response == 1:
                Log.warn("Could not find the config {} after filtering or there was an error".format(config_name))
                return 1
            else:
                return 0
        except Exception as err:
            if portal is not None:
                portal.close()
            return ProtetoException("Exception while filtering the config. {}".format(err))

    def free_and_delete(self, config_name, job_id):
        Log.info("-- free_and_delete() --")
        try:
            free_response = self.free_pod(config_name, job_id)
            if isinstance(free_response, ProtetoException):
                return free_response

            delete_response = self.delete_config(config_name)
            if isinstance(delete_response, ProtetoException):
                return delete_response
            return 0
        except Exception as err:
            return ProtetoException("Exception while freeing and deleting the Config. {}".format(err))

    def cleanup(self):
        Log.info("-- cleanup() --")
        fail_flag = False
        step_id = self.result_object.add_test_case('cleanup')
        try:
            thread_list = []
            for config in config_details:
                config_name = config['config_name']
                if self.filter_config(config_name) != 0:
                    continue
                thread = ProtetoThread(target=self.delete_config, name="create_"+config_name,
                                       args=(config_name,))
                thread_list.append(thread)
                thread.start()
                sleep(30)
            for thread in thread_list:
                if isinstance(thread.join(), ProtetoException):
                    Log.error("Error in cleanup thread {}".format(thread.getName()))
                    fail_flag = True
            if fail_flag:
                self.result_object.update_test_case_status(step_id, 'Fail')
                return ProtetoException('Cleanup Failed')

            self.result_object.update_test_case_status(step_id, 'Pass')
            return 0
        except Exception as err:
            self.result_object.update_test_case_status(step_id, 'Fail')
            return ProtetoException('Exception while cleaning up the configs. {}'.format(err))

    def get_config(self, config):
        Log.info("-- get_config() --")
        step_id = self.result_object.add_test_case('get_config {}'.format(config))
        try:
            response = self.api_object.get_config(config)
            if response == 1 or not response['status']:
                response_string = ''
                if isinstance(response, dict) and 'response' in response:
                    response_string = response['response']
                self.result_object.update_test_case_status(step_id, 'Fail')
                return ProtetoException("Error while getting the config by Name. {}".format(config, response_string))
            self.result_object.update_test_case_status(step_id, 'Pass')
            return response['response']
        except Exception as err:
            self.result_object.update_test_case_status(step_id, 'Fail')
            return ProtetoException('Exception while getting the config. {}'.format(err))

    def execute_async(self, job_id, pod_number, machines):
        Log.info("-- execute_async() --")
        step_id = self.result_object.add_test_case('execute_async {}'.format(job_id))
        try:
            command = 'hostname'
            pod_ctrl = None
            for machine in machines:
                if machine.get('name').lower().endswith('ctrl'):
                    pod_ctrl = machine.get('name')
                    break
            if pod_ctrl.lower() != (pod_number+'ctrl').lower():
                self.result_object.update_test_case_status(step_id, 'Fail')
                return ProtetoException('The controller name expected for the POD was {0} but got {1}'.
                                        format(pod_number+'ctrl', pod_ctrl))
            response = self.api_object.execute_async({"podNumber": pod_number, "jobGuid": job_id,
                                                      "commandLine": command, "hostName": pod_ctrl})
            if response == 1 or isinstance(response, ProtetoException):
                self.result_object.update_test_case_status(step_id, 'Fail')
                return response
            if not response.get('status'):
                self.result_object.update_test_case_status(step_id, 'Fail')
                return ProtetoException('Execute Async Failed')
            self.result_object.update_test_case_status(step_id, 'Pass')
            return 0
        except Exception as err:
            self.result_object.update_test_case_status(step_id, 'Fail')
            return ProtetoException("Exception occurred while running execute_async. {}".format(err))

    def tearDown(self):
        Log.info("-- tearDown() --")
        self.api_object.get_http_connection().close()


if __name__ == '__main__':
    unittest.main()
