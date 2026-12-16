__copyright__ = 'Copyright 2021, McAfee'
__author__ = 'shravan_bommu@mcafee.com'

from datetime import datetime
from time import sleep
import re
import argparse

from utils.logger import Log
from utils.test_result import TestResults
from utils.proteto_exception import ProtetoException
from lib.cda.portal.portal import CdaPortal
from lib.cda.api.services import CdaApi
from test.app.cda.cda_build_quality_test.config import *
from test.get_creds_cda_admin_db import get_cda_admin_and_db_read_only_creds
from lib.cda.api.objects.job_status import JobStatus
from test.app.cda.utils.eportal_test_utils import EportalUtils

cda_config = {'config_name': "Proteto-ORBIT Type Config",
              'pod_location': 'ORB',
              'pod_type': 'ORBIT_NODE'
              }
COC_JMS_STRING = 'cdajmsv2.cda.bea.lab'


class ORBITPodRegression:
    """
    This class can use for ORBITPodRegression
    """

    def __init__(self, result_obj=None, environment='Staging', url=None, pod_num=None):
        Log.info("ORBITPodRegression")
        if pod_num is not None:
            pod_num = pod_num.lower()
        self.username, self.password = get_cda_admin_and_db_read_only_creds.get_jms_admin_cred()
        if url is not None:
            self.api_url = url + "/Services/"
            self.ui_url = url + "/Provisioning/CDAConfig"
        elif environment.lower() in ['staging', 'production']:
            if environment.lower() not in ['staging']:
                self.api_url = production_api_url
                self.ui_url = production_url
            else:
                self.api_url = staging_api_url
                self.ui_url = staging_url
        elif environment.lower() in ['cda_on_cda']:
            self.coc_url = "http://" + pod_num + "cdajmsv2.cda.bea.lab"
            self.api_url = self.coc_url + "/Services/"
            self.ui_url = self.coc_url + "/Provisioning/CDAConfig"
        elif COC_JMS_STRING in environment:
            self.coc_url = "http://" + environment
            self.api_url = self.coc_url + "/Services/"
            self.ui_url = self.coc_url + "/Provisioning/CDAConfig"
        else:
            Log.info("Environment is not in ['staging', 'production', 'cda_on_cda']")

        Log.info("API Url: {}".format(self.api_url))
        Log.info("UI Url: {}".format(self.ui_url))
        self.result_object = TestResults(test_suite_name='ORBIT Pod Regression Against {}'.format(environment)) \
            if result_obj is None else result_obj
        self.save_results = True if result_obj is None else False
        self.base_config_name = cda_config.get("config_name") + "_" + ORBITPodRegression.__get_name_string()
        self.api_object = None
        self.headless = True
        self.lease_job_id = None

    def setup(self):
        Log.step("Test Set Up")
        try:
            Log.info("Running on specified environment: {}".format(self.api_url))
            self.api_object = CdaApi(self.username, self.password, url=self.api_url)
            return 0
        except Exception as err:
            Log.error("Exception occurred in Setup. {}".format(err))
            return ProtetoException("Exception occurred in Setup. {}".format(err))

    def test(self):
        Log.info("Starting the test.")
        fail_flag = False
        try:
            Log.info("Start Creating Config")

            config_id = self.create_base_config_for_test()
            Log.info("Config ID: {}".format(config_id))

            if isinstance(config_id, ProtetoException):
                Log.info("Failed to create config")
                return ProtetoException("Error while creating base config")
            Log.step("lease_config_and_wait_till_end")
            lease_step = self.result_object.add_test_case('ORBIT: Lease and Job status')
            job_status_response = self.lease_config_and_wait_till_end(config_id=config_id)

            if isinstance(job_status_response, ProtetoException):
                self.result_object.update_test_case_status(lease_step, "Fail")
                self.result_object.update_test_case_exit_message(lease_step,
                                                                 "Error while checking lease or job status")
                fail_flag = True
                Log.error("Failed with error: {}".format(job_status_response))
            else:
                job_status = job_status_response.status
                extend_lease_response = None
                extend_lease_test_case = self.result_object.add_test_case("ORBIT: Extend Lease")
                if job_status.lower() == "completed_with_error":
                    fail_flag = True
                    self.result_object.update_test_case_status(lease_step, "Fail")
                    extend_lease_response = EportalUtils.test_extend_lease(url=self.ui_url, username=self.username,
                                                                           password=self.password,
                                                                           job_id=job_status_response.guid,
                                                                           config_id=config_id,
                                                                           pod_num=job_status_response.pod_number,
                                                                           expected_extend_time=1)
                elif job_status.lower() == "completed":
                    self.result_object.update_test_case_status(lease_step, "Pass")
                    extend_lease_response = EportalUtils.test_extend_lease(url=self.ui_url, username=self.username,
                                                                           password=self.password,
                                                                           job_id=job_status_response.guid,
                                                                           config_id=config_id,
                                                                           pod_num=job_status_response.pod_number,
                                                                           expected_extend_time=1)
                if isinstance(extend_lease_response, ProtetoException):
                    self.result_object.update_test_case_exit_message(extend_lease_test_case, "{}".
                                                                     format(extend_lease_response))
                    self.result_object.update_test_case_status(extend_lease_test_case, "Fail")
                    fail_flag = True
                else:
                    self.result_object.update_test_case_status(extend_lease_test_case, "Pass")

                self.result_object.update_test_case_exit_message(lease_step, job_status)

            if not fail_flag:
                Log.info("Free and Deleting the POD")

                self.free_lease_delete(job_id=self.lease_job_id)
                Log.info("End of Free and Deleting the Config: {} ".format(config_id))

        except Exception as err:
            fail_flag = True
            Log.error("Exception while running the test. {}".format(err))

        if fail_flag:
            self.result_object.set_test_suite_status('Fail')
            if self.save_results:
                self.result_object.save_test_results(publish=True)
            return ProtetoException("Tests Failed")
        else:
            self.result_object.set_test_suite_status('Pass')
            if self.save_results:
                self.result_object.save_test_results(publish=True)
            return 0

    def free_lease_delete(self, job_id):
        Log.step('-- free_lease_tests_using_api() --')
        free_lease_api_step = None
        try:
            free_lease_api_step = self.result_object.add_test_case('ORBIT: ePortal API freeLease (Job_ID: {}'.
                                                                   format(job_id))
            return_value = self.api_object.free_lease(guid=job_id)
            Log.info("freeLease response: {}".format(return_value))
            status = "Pass" if return_value.get('response').get('Status') == 'Ok' else "Fail"
            self.result_object.update_test_case_status(free_lease_api_step, status)
            if status == "Fail":
                self.result_object.update_test_case_exit_message(free_lease_api_step,
                                                                 "Failed to free the lease error: ".format(
                                                                     return_value))

        except Exception as err:
            self.result_object.update_test_case_status(free_lease_api_step, 'Fail')
            self.result_object.update_test_case_exit_message(
                free_lease_api_step, "Exception occurred while Freeing the GUID {} Error {}".format(job_id, err))
            return ProtetoException("Exception occurred while Freeing the GUID {}".format(job_id))

    def create_base_config_for_test(self):
        Log.info("-- create_base_config_for_test() --")
        portal_object = None
        return_value = None
        step_id = self.result_object.add_test_case('ORBIT: Create Base config {}'.format(self.base_config_name))
        try:
            portal_object = CdaPortal(username=self.username, password=self.password,
                                      url=self.ui_url, check_browser=False, headless=self.headless)
            portal_object.get_browser().refresh()
            cda_config.update({'config_name': self.base_config_name})
            Log.info("Create Config {}".format(self.base_config_name))
            config_id = portal_object.create_config(cda_config)
            if config_id == 1:
                self.result_object.update_test_case_status(step_id, 'Fail')
                self.result_object.update_test_case_exit_message(step_id,
                                                                 "Error while creating config for {}".
                                                                 format(self.base_config_name))
                return_value = ProtetoException("Error while creating base config for {}".format(self.base_config_name))
            Log.info("Config Created")
            self.result_object.update_test_case_status(step_id, 'Pass')
            return_value = config_id
        except Exception as err:
            self.result_object.update_test_case_status(step_id, 'Fail')
            self.result_object.update_test_case_exit_message(step_id,
                                                             'Error while creating base config. {}'.format(err))
            return_value = ProtetoException('Error while creating base config. {}'.format(err))
        finally:
            if portal_object is not None:
                portal_object.close()
            return return_value

    def lease_config_and_wait_till_end(self, config_id, input_dict=None, timeout=3600):
        Log.info("-- lease_config_and_wait_till_end() --")
        if input_dict is not None:
            input_dict['Config_Id'] = config_id
        else:
            input_dict = {'Config_Id': config_id, "Execute_Inputs": {"Type": "LEASE"}}
        Log.info("createPod Input : {}".format(input_dict))
        lease_response = self.api_object.create_pod(input_dict)
        if lease_response == 1 or not lease_response.get('status'):
            response_string = ''
            if isinstance(lease_response, dict) and 'response' in lease_response:
                response_string = lease_response.get('response')
            return ProtetoException("Error while leasing the config {0}. {1}".format(config_id, response_string))
        lease_response = lease_response.get('response')
        self.lease_job_id = lease_response.get('Content').get('JobGuid')
        Log.info("Lease JOB GUID: " + str(self.lease_job_id))
        Log.info("Lease Job Started for config {}".format(config_id))

        Log.info("Wait for the Lease job to Complete. Max wait period is {} hours.".format(round(timeout/3600), 2))
        start_time = datetime.now()
        sleep_time = 30
        while True:
            job_status_response = self.api_object.get_job_status(self.lease_job_id)
            response_string = ''
            if isinstance(job_status_response, dict) and 'response' in job_status_response:
                response_string = job_status_response.get('response')
            if job_status_response == 1 or not job_status_response.get('status'):
                return ProtetoException("Error while checking job status. {}".format(response_string))
            job_status_response = JobStatus(job_status_response.get('response'))
            job_status = job_status_response.status
            if job_status.lower() == 'completed_with_error' or job_status.lower() == 'completed':
                break
            if (datetime.now() - start_time).total_seconds() > timeout:
                Log.fatal("Timeout while waiting for the job to complete.")
                break
            sleep(sleep_time)
        Log.info("Lease Job Completed for config {}".format(config_id))
        return job_status_response

    @staticmethod
    def __get_name_string():
        return '_'.join(re.sub(r'[-\s:.]+', '_', str(datetime.now())).split('_')[:-1])

    def tear_down(self):
        Log.info("-- tear_down() --")
        self.api_object.get_http_connection().close()


def main(input_data):
    test_obj = ORBITPodRegression(environment=input_data.environment)
    fail_flag = False
    setup_status = test_obj.setup()
    if isinstance(setup_status, ProtetoException):
        fail_flag = True
        Log.fatal("Test Setup Failed")
    else:
        test_status = test_obj.test()
        if isinstance(test_status, ProtetoException):
            fail_flag = True
            Log.fatal("Test Failed")
    test_obj.tear_down()
    if fail_flag:
        return ProtetoException("ORBITPodRegression Have Failed.")
    else:
        Log.info("ORBITPodRegression Passed")
        return 0


if __name__ == '__main__':
    Log.info('------------------------------ Starting CDA Build Quality Test ------------------------------')
    parser = argparse.ArgumentParser(description='Provide Environment to run Test')
    parser.add_argument("--environment", "-e", type=str, required=False,
                        help="The environment against which the test has to be executed. By default we use Staging",
                        default='Staging')
    Log.info('------------------------------ Starting CDA Build Quality Test ------------------------------')
    if not main(parser.parse_args()):
        exit(0)
    else:
        exit(1)
    Log.info('---------------------------------------- Done ----------------------------------------')
