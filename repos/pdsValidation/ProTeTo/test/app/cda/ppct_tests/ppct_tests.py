__copyright__ = 'Copyright 2020, McAfee'
__author__ = 'Shravan_bommu@mcafee.com'

import unittest
from datetime import datetime
from time import sleep
import copy

from test.app.cda.ppct_tests.config import *
from test.get_creds_cda_admin_db import get_cda_admin_and_db_read_only_creds
from utils.logger import Log
from utils.test_result import TestResults
from utils.proteto_thread import ProtetoThread
from lib.cda.api.services import CdaApi
from utils.proteto_exception import ProtetoException
from lib.cda.portal.portal import CdaPortal
from lib.cda.bls.services import BLSApi


class PPCTTests(unittest.TestCase):
    """
    This class can use to lease multiple configs and free the configs
    """

    def setUp(self):
        Log.info("Test Set Up")
        self.result_object = TestResults(test_suite_name=create_config['config_name'])
        setup_step_id = self.result_object.add_test_case('setup')
        self.setup_status = None
        self.bls_api_obj = BLSApi()
        try:
            self.username, self.password = get_cda_admin_and_db_read_only_creds.get_jms_admin_cred()

            if not cda_environment:
                Log.info("API URL: {}".format(cda_api_url))
                self.api_object = CdaApi(self.username, self.password)
                self.result_object.update_test_case_environment(setup_step_id, 'Specific URLs')
            else:
                Log.info("Running on specified environment: {}".format(cda_environment))
                Log.info("API URL: {}".format(cda_api_url))
                self.api_object = CdaApi(self.username, self.password)
                self.result_object.update_test_case_environment(setup_step_id, cda_environment)
            self.setup_status = True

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

        Log.info("Starting the test.")
        config_dict = []
        fail_flag = False
        try:
            Log.info("Start Creating and Leasing the Configs")
            thread_list = []
            for test_type in config_type_to_lease:
                thread = ProtetoThread(target=self.create_and_lease, name="create_"+test_type,
                                       args=(test_type,))
                thread_list.append(thread)
                thread.start()
                sleep(interval_api_call)

            Log.info("Create/Lease Threads Started")

            Log.info("Wait for all Lease/Automation Job to be completed")
            for thread in thread_list:
                return_value = thread.join()
                if isinstance(return_value, ProtetoException):
                    fail_flag = True
                    Log.error("Thread {0} failed with error: {1}".format(thread.getName(), return_value))
                else:
                    if return_value[2].lower() != 'completed_with_error':
                        config_dict.append({'config_id': return_value[0],
                                            'job_id': return_value[1]})

            Log.info("Create/Lease of Configs Completed.")

            Log.info("Start Freeing the PODs")
            thread_list = []
            for config in config_dict:
                config_id = config["config_id"]
                thread = ProtetoThread(target=self.free_pod, name="free_" + str(config_id),
                                       args=(config_id, config['job_id'],))
                thread_list.append(thread)
                thread.start()
                sleep(interval_api_call)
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

    def create_and_lease(self, type_of_tests=None):
        Log.info("-- create_and_lease() --")
        config_id = ""
        try:
            config_inputs = self.update_config_inputs(type_of_tests)
            config_name = config_inputs.get("config_name")
            config_id = self.create_config(config_inputs)
            lease_job_id = self.lease_config(config_id, config_name)

            if isinstance(lease_job_id, ProtetoException):
                return lease_job_id

            job_status_response = self.get_job_status(config_id, lease_job_id, config_name)
            if isinstance(job_status_response, ProtetoException):
                return job_status_response

            return config_id, lease_job_id, job_status_response
        except Exception as err:
            return ProtetoException("Exception in create_and_lease function for config {0}. {1}".format(config_id, err))

    def update_config_inputs(self, type_of_tests):
        Log.info("-----update_config_inputs----")

        if type_of_tests is None:
            return create_config
        else:
            updated_config = copy.deepcopy(create_config)
            new_config_name = "{} {}"
            updated_config.update({"config_name": new_config_name.format(create_config["config_name"], type_of_tests)})

            for software, version in create_config['software'].items():
                released_version = ""
                Log.info("Updated software Version".format(software))
                bls_software_name = bls_name_mappings[software] if software in bls_name_mappings.keys() else software
                if version["version"] != "*.*":
                    if type_of_tests == "RTW" or type_of_tests == "RTQA":
                        promo_state = 500 if type_of_tests == "RTW" else 100
                        response = self.bls_api_obj.get_builds(project_name=bls_software_name, attr_version=version["version"],
                                                               promo_state=promo_state)
                        if len(response.get("response")) > 0:
                            released_version = response.get("response")[0].get("Version")

                    if type_of_tests == "Latest version" or released_version == "":
                        response = self.bls_api_obj.get_builds(project_name=bls_software_name)
                        released_version = response.get("response")[0].get("Version")
                else:
                    released_version = version["version"]

                updated_config['software'].update({software: {"version": released_version}})

            Log.info("Updated Config for {0} is {1}".format(type_of_tests, updated_config))
            return updated_config

    def create_config(self, config_inputs):
        Log.info("-- create_config() --")
        portal = None
        step_id = self.result_object.add_test_case('Create Base config {}'.format(config_inputs.get('config_name')))
        try:
            portal = CdaPortal(self.username, self.password, check_browser=False, headless=True)
            portal.get_browser().refresh()
            Log.info("Create Config {}".format(config_inputs.get('config_name')))
            config_id = portal.create_config(config_inputs)
            portal.close()
            if config_id == 1 or isinstance(config_id, ProtetoException):
                self.result_object.update_test_case_status(step_id, 'Fail')
                self.result_object.update_test_case_exit_message(step_id,"Error while creating config for {}"
                                                                 .format(config_inputs.get('config_name')))
                return ProtetoException("Error while creating base config for {}".format(config_inputs.get('config_name')))
            Log.info("Config Created")
            self.result_object.update_test_case_status(step_id, 'Pass')
            return config_id
        except Exception as err:
            if portal is not None:
                portal.close()
            self.result_object.update_test_case_status(step_id, 'Fail')
            self.result_object.update_test_case_exit_message(step_id, 'Error while creating base config. {}'
                                                             .format(err))
            return ProtetoException('Error while creating base config. {}'.format(err))

    def lease_config(self, config_id, config_name, test_name=None):
        Log.info("-- lease_config() --")
        step_id = self.result_object.add_test_case('Lease config {0} {1}'.format(config_id, config_name))
        try:
            Log.info("Lease the Config {0} {1}".format(config_id, config_name))
            create_pod_payload.update({"Config_Id": config_id})
            Log.info("createPod payload: {}".format(create_pod_payload))
            lease_response = self.api_object.create_pod(create_pod_payload)
            if lease_response == 1 or not lease_response.get('status'):
                response_string = ''
                if isinstance(lease_response, dict) and 'response' in lease_response:
                    response_string = lease_response.get('response')
                self.result_object.update_test_case_status(step_id, 'Fail')
                self.result_object.update_test_case_exit_message(step_id,
                                                                 "Error while leasing the config {0}. {1}".
                                                                 format(config_id, response_string))
                return ProtetoException("Error while leasing the config {0}. {1}".format(config_id, response_string))
            lease_response = lease_response.get('response')
            create_job_id = lease_response.get('Content').get('JobGuid')
            Log.info("Lease JOB GUID: " + str(create_job_id))
            Log.info("Lease Job Started for config {}".format(config_id))
            self.result_object.update_test_case_status(step_id, 'Pass')
            return create_job_id
        except Exception as err:
            self.result_object.update_test_case_status(step_id, 'Fail')
            self.result_object.update_test_case_exit_message(step_id,
                                                             "Error while calling createPod API. {}".format(err))
            return ProtetoException("Error while calling createPod API. {}".format(err))

    def get_job_status(self, config_id, lease_job_id, config_name):
        Log.info("-- get_job_status() --")
        step_id = self.result_object.add_test_case('Get job status {} {}'.format(config_id, config_name))
        try:
            Log.info("Wait for the Lease job to Complete. Max wait period is 10 hours.")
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
                    self.result_object.update_test_case_exit_message(step_id, 'COMPLETED_WITH_ERROR')
                    break
                if job_status.lower() == 'completed':
                    self.result_object.update_test_case_status(step_id, 'Pass')
                    break
                if (datetime.now() - start_time).total_seconds() > 36000:
                    self.result_object.update_test_case_status(step_id, 'Fail')
                    self.result_object.update_test_case_exit_message(step_id, "Timeout while waiting for the"
                                                                              " job to complete.")
                    return ProtetoException("Timeout while waiting for the job to complete.")
                sleep(300)
            Log.info("Lease Job Completed for config {}".format(config_id))
            return job_status
        except Exception as err:
            self.result_object.update_test_case_status(step_id, 'Fail')
            return ProtetoException("Error while getting the job status. {}".format(err))

    def free_pod(self, config_id, job_id):
        Log.info("-- free_pod() --")
        step_id = self.result_object.add_test_case('Free pod {}'.format(config_id))
        try:
            free_response = self.api_object.free_lease(job_id)
            if free_response == 1 or not free_response['status']:
                response_string = ''
                if isinstance(free_response, dict) and 'response' in free_response:
                    response_string = free_response['response']
                self.result_object.update_test_case_status(step_id, 'Fail')
                return ProtetoException("Error while freeing the POD of Config {0}. {1}".format(config_id,
                                                                                                response_string))
            self.result_object.update_test_case_status(step_id, 'Pass')
            self.delete_config_using_ui(config_id)
            return 0
        except Exception as err:
            self.result_object.update_test_case_status(step_id, 'Fail')
            return ProtetoException("Exception while Freeing POD Or Deleting Config. {}".format(err))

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
        test_case = self.result_object.add_test_case("Test Delete Config using UI")
        cda_portal_obj = CdaPortal(username=self.username, password=self.password, check_browser=False, headless= True)
        cda_portal_obj.get_browser().refresh()
        config_name = cda_portal_obj.filter_config_id(config)
        if config_name == 1:
            self.result_object.update_test_case_status(test_case, "Fail")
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
            self.result_object.update_test_case_status(test_case, "Fail")
            return 1
        else:
            self.result_object.update_test_case_status(test_case, "Pass")
            Log.info("Config Deleted")
            return 0

    def tearDown(self):
        Log.info("-- tearDown() --")
        self.api_object.get_http_connection().close()


if __name__ == '__main__':
    unittest.main()
