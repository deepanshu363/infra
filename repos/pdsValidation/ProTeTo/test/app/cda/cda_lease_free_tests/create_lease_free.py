__copyright__ = 'Copyright 2020, McAfee'
__author__ = 'Shravan_bommu@mcafee.com'

from test.app.cda.cda_lease_free_tests.config import *
from test.app.cda.sanity_tests.input_config.cda_portal_cda_viewer import CdaPortalCred
from utils.logger import Log
from utils.test_result import TestResults
from utils.proteto_thread import ProtetoThread
from lib.cda.api.services import CdaApi
from utils.proteto_exception import ProtetoException

import unittest
from datetime import datetime
from time import sleep


class LeaseAndFreeTest(unittest.TestCase):
    """
    This class can use to lease multiple configs and free the configs
    """

    def setUp(self):
        Log.info("Test Set Up")
        self.result_object = TestResults(test_suite_name='CDA Lease And Free Test')
        setup_step_id = self.result_object.add_test_case('setup')
        self.setup_status = None
        try:
            self.username, self.password = CdaPortalCred.get_cred()
            if not cda_environment:
                Log.info("API URL: {}".format(cda_api_url))
                if cda_on_cda_pod_number == "":
                    Log.info("API URL: {}".format(cda_api_url))
                    self.api_object = CdaApi(self.username, self.password)
                else:
                    Log.info("API URL: {}".format(cda_on_cda_url))
                    self.api_object = CdaApi(username=self.username, password=self.password, url=cda_on_cda_url)
                self.result_object.update_test_case_environment(setup_step_id, 'Specific URLs')
            else:
                Log.info("Running on specified environment: {}".format(cda_environment))
                if cda_on_cda_pod_number == "":
                    Log.info("API URL: {}".format(cda_api_url))
                    self.api_object = CdaApi(self.username, self.password)
                else:
                    Log.info("API URL: {}".format(cda_on_cda_url))
                    self.api_object = CdaApi(username=self.username, password=self.password, url=cda_on_cda_url)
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
            self.result_object.save_test_results()
            self.fail("Setup Failed")

        Log.info("Starting the test.")
        config_dict = []
        fail_flag = False
        try:
            Log.info("Start Creating and Leasing the Configs")
            thread_list = []
            for config_id in config_to_lease:
                thread = ProtetoThread(target=self.create_and_lease, name="create_"+config_id,
                                       args=(config_id,))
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
                    config_dict.append({'config_id': return_value[0],
                                        'job_id': return_value[1], 'pod_number': return_value[2]})

            if fail_flag:
                raise ProtetoException("Create/Lease failed")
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
            self.result_object.save_test_results()
            self.fail("Test Failed")
        else:
            self.result_object.set_test_suite_status('Pass')
            self.result_object.save_test_results()

    def create_and_lease(self, config_id):
        Log.info("-- create_and_lease() --")

        try:
            lease_job_id = self.lease_config(config_id)
            if isinstance(lease_job_id, ProtetoException):
                return lease_job_id

            job_status_response = self.get_job_status(config_id, lease_job_id)
            if isinstance(job_status_response, ProtetoException):
                return job_status_response
            job_status, pod_num = job_status_response
            return config_id, lease_job_id, job_status[1]
        except Exception as err:
            return ProtetoException("Exception in create_and_lease function for config {0}. {1}".format(config_id, err))

    def lease_config(self, config_id, lease_type='LEASE', test_name=None):
        Log.info("-- lease_config() --")
        step_id = self.result_object.add_test_case('Lease config {}'.format(config_id))
        try:
            Log.info("Lease the Config {0} for type {1}".format(config_id, lease_type))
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

    def get_job_status(self, config_id, lease_job_id):
        Log.info("-- get_job_status() --")
        step_id = self.result_object.add_test_case('Get job status {}'.format(config_id))
        try:
            Log.info("Wait for the Lease job to Complete. Max wait period is 6 hours.")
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
                    self.result_object.update_test_case_exit_message(step_id, "Timeout while waiting for the"
                                                                              " job to complete.")
                    return ProtetoException("Timeout while waiting for the job to complete.")
                sleep(300)
            Log.info("Lease Job Completed for config {}".format(config_id))
            self.result_object.update_test_case_status(step_id, 'Pass')
            return job_status, pod_number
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
            return 0
        except Exception as err:
            self.result_object.update_test_case_status(step_id, 'Fail')
            return ProtetoException("Exception while Freeing the POD. {}".format(err))

    def tearDown(self):
        Log.info("-- tearDown() --")
        self.api_object.get_http_connection().close()


if __name__ == '__main__':
    unittest.main()
