__copyright__ = 'Copyright 2021, McAfee'
__author__ = 'shravan_bommu@mcafee.com'

import subprocess
from datetime import datetime
from time import sleep
import re
import argparse

from utils.test_result import TestResults
from utils.proteto_thread import ProtetoThread
from utils.proteto_exception import ProtetoException
from lib.cda.portal.portal import CdaPortal
from lib.cda.api.services import CdaApi
from lib.cda.aasdk_api.services import AASDKApi
from test.app.cda.cda_build_quality_test.config import *
from test.get_creds_cda_admin_db import get_cda_admin_and_db_read_only_creds
from test.app.cda.cda_build_quality_test.pod_store_tests import test as pod_store_test
from test.app.cda.cda_build_quality_test.pod_store_tests import PodStoreRegression
from test.app.cda.cda_build_quality_test.promote_builds import promote_build
from test.app.cda.regression_tests.orbit_pod_regression import ORBITPodRegression
from test.app.cda.cda_build_quality_test.config_orbit_coc import *

from lib.cda.api.config import production_url as production_api_url
from lib.cda.api.config import staging_url as staging_api_url

from lib.cda.portal.config import production_url as production_ui_url
from lib.cda.portal.config import staging_url as staging_ui_url

try:
    from pythonping import ping
except Exception as err:
    Log.info("Need to install requests module. {}".format(err))
    subprocess.check_call('pip install pythonping')
    from pythonping import ping
    sleep(1)

COC_JMS_STRING = 'cdajmsv2.cda.bea.lab'


class CDABuildQualityTest:
    """
    CDA ON CDA Regression Class that can be used to verify that existing features of CDA is Working as Expected.
    """

    def __init__(self, environment):
        self.coc_url = None
        self.username, self.password = get_cda_admin_and_db_read_only_creds.get_jms_admin_cred()
        self.environment = environment
        self.environment = environment
        if environment.lower() in ['staging', 'production']:
            if environment.lower() not in ['staging']:
                self.api_url = production_api_url
                self.ui_url = production_ui_url
            else:
                self.api_url = staging_api_url
                self.ui_url = staging_ui_url
        elif environment.lower() in ['cda_on_cda']:
            aasdk_api = AASDKApi()
            res = aasdk_api.get_pod_number()
            pod_num = res["response"].lower()
            self.coc_url = "http://" + pod_num + "cdajmsv2.cda.bea.lab"
            self.api_url = self.coc_url + "/Services/"
            self.ui_url = self.coc_url + "/Provisioning/CDAConfig"
            update_db_for_run_orbit_type_pods(pod_num=pod_num)
            self.coc_pod_num = pod_num
        elif COC_JMS_STRING in environment:
            self.coc_url = "http://" + environment
            self.api_url = self.coc_url + "/Services/"
            self.ui_url = self.coc_url + "/Provisioning/CDAConfig"
            pod_num = environment[0:3]
            update_db_for_run_orbit_type_pods(pod_num=pod_num)
            self.coc_pod_num = pod_num
        else:
            Log.info("Environment is not in ['staging', 'production', 'cda_on_cda']")

        Log.info("API Url: {}".format(self.api_url))
        Log.info("UI Url: {}".format(self.ui_url))
        self.result_object = TestResults(test_suite_name='CDA Build Quality Test')
        self.api_object = None
        self.headless = True

    def setup(self):
        Log.step("Test Set Up")
        setup_step_id = self.result_object.add_test_case('setup')
        try:
            Log.info("Running on specified environment: {}".format(self.api_url))
            self.api_object = CdaApi(self.username, self.password, url=self.api_url)
            self.result_object.update_test_case_environment(setup_step_id, self.api_url)
            self.result_object.update_test_case_status(setup_step_id, 'Pass')
            return 0
        except Exception as err:
            Log.error("Exception occurred in Setup. {}".format(err))
            self.result_object.set_test_suite_exit_message("Exception occurred in Setup. {}".format(err))
            self.result_object.update_test_case_status(setup_step_id, 'Fail')
            return ProtetoException("Exception occurred in Setup. {}".format(err))

    def pod_reuse_tests_thread(self):
        class Input:
            username = self.username
            password = self.password
            result_obj = self.result_object

        test_case = self.result_object.add_test_case("POD Reuse Test: (Config Name: {})".
                                                     format(pod_store_tests_config['input_data']['config_name']))
        if self.coc_url is not None:
            pod_class_object = PodStoreRegression(Input, pod_store_tests_config, self.result_object, url=self.coc_url)
        else:
            pod_class_object = PodStoreRegression(Input, pod_store_tests_config, self.result_object, environment=self.environment)

        status = pod_store_test(pod_class_object, self.result_object)
        status = "Pass" if status is True else "Fail"
        self.result_object.update_test_case_status(test_case, status)
        if status == "Fail":
            self.result_object.update_test_case_exit_message(test_case, "Overall POD Reuse Tests failed, Look for specific failures")

    def orbit_tests_thread(self):
        Log.step("---- orbit_tests_thread ----")
        test_obj = ORBITPodRegression(result_obj=self.result_object, environment=self.environment,
                                      pod_num=self.coc_pod_num)
        fail_flag = False
        setup_status = test_obj.setup()
        if isinstance(setup_status, ProtetoException):
            fail_flag = True
            Log.fatal("ORBIT Test Setup Failed")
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

    def test(self):
        Log.step("Starting the test.")
        lease_thread = None
        create_thread = None
        test_results_thread = None
        pod_reuse_thread = None
        orbit_thread = None
        fail_flag = False
        try:
            pod_reuse_thread = ProtetoThread(target=self.pod_reuse_tests_thread, name='POD Reuse Tests Thread')
            pod_reuse_thread.start()
            sleep(30)

            test_results_thread = ProtetoThread(target=self.verify_test_results_link, name='Test Results Thread')
            test_results_thread.start()
            sleep(30)

            lease_thread = ProtetoThread(target=self.lease_config_thread, name='Lease Config Thread')
            lease_thread.start()
            sleep(200)

            duplicate_template_thread = ProtetoThread(target=self.duplicate_template_thread,
                                                      name='Duplicate Template Thread')
            duplicate_template_thread.start()
            sleep(100)

            duplicate_config_thread = ProtetoThread(target=self.duplicate_config_thread, name='Duplicate Config Thread')
            duplicate_config_thread.start()
            sleep(100)

            create_thread = ProtetoThread(target=self.create_config_thread, name='Create Config Thread')
            create_thread.start()
            sleep(100)

            orbit_thread = ProtetoThread(target=self.orbit_tests_thread, name='Create Config Thread')
            orbit_thread.start()

            if isinstance(orbit_thread.join(), ProtetoException):
                fail_flag = True
            if isinstance(create_thread.join(), ProtetoException):
                fail_flag = True
            if isinstance(test_results_thread.join(), ProtetoException):
                fail_flag = True
            if isinstance(lease_thread.join(), ProtetoException):
                fail_flag = True
            if isinstance(duplicate_template_thread.join(), ProtetoException):
                fail_flag = True
            if isinstance(duplicate_config_thread.join(), ProtetoException):
                fail_flag = True
            if isinstance(pod_reuse_thread.join(), ProtetoException):
                fail_flag = True

        except Exception as err:
            fail_flag = True
            Log.error("Exception while running the test. {}".format(err))
        finally:
            if orbit_thread is not None and orbit_thread.is_alive():
                try:
                    orbit_thread.kill()
                except Exception as thread_error:
                    Log.error("Exception while trying to Kill Lease Thread. {}".format(thread_error))

            if lease_thread is not None and lease_thread.is_alive():
                try:
                    lease_thread.kill()
                except Exception as thread_error:
                    Log.error("Exception while trying to Kill Lease Thread. {}".format(thread_error))
            if create_thread is not None and create_thread.is_alive():
                try:
                    create_thread.kill()
                except Exception as thread_error:
                    Log.error("Exception while trying to Kill Create Thread. {}".format(thread_error))
            if test_results_thread is not None and test_results_thread.is_alive():
                try:
                    test_results_thread.kill()
                except Exception as thread_error:
                    Log.error("Exception while trying to Kill Lease Thread. {}".format(thread_error))
            if pod_reuse_thread is not None and pod_reuse_thread.is_alive():
                try:
                    pod_reuse_thread.kill()
                except Exception as thread_error:
                    Log.error("Exception while trying to Kill Lease Thread. {}".format(thread_error))

        if fail_flag or self.result_object.get_test_suite_status().lower() == "fail":
            self.result_object.set_test_suite_status('Fail')
            self.result_object.save_test_results(publish=True)
            Log.info("Some POD builds or tests failed to pass.")
            promote_build("BVT FAILED" , pod_num=self.coc_pod_num)
            return ProtetoException("BVT FAILED")
        else:
            self.result_object.set_test_suite_status('Pass')
            self.result_object.save_test_results(publish=True)
            Log.info("All PODs built successfully and all tests passed")
            ret = promote_build("BVT PASSED", pod_num=self.coc_pod_num)
            return ret

    def lease_config(self, config_id, lease_type='LEASE', test_name=None):
        Log.info("-- lease_config() --")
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
                return ProtetoException("Error while leasing the config {0}. {1}".format(config_id, response_string))
            lease_response = lease_response.get('response')
            create_job_id = lease_response.get('Content').get('JobGuid')
            Log.info("Lease JOB GUID: " + str(create_job_id))
            Log.info("Lease Job Started for config {}".format(config_id))
            return create_job_id
        except Exception as err:
            return ProtetoException("Error while calling createPod API. {}".format(err))

    def create_config(self, config_name, config_dict):
        Log.info("-- create_config() --")
        portal = None
        create_config_step = self.result_object.add_test_case('ePortal<->Bstar: Create config {}'.format(config_name))
        try:
            portal = CdaPortal(self.username, self.password, url=self.ui_url,
                               check_browser=False, headless=self.headless)
            Log.info("Create Config {}".format(config_name))
            config_id = portal.create_config(config_dict)
            portal.close()
            if isinstance(config_id, ProtetoException):
                self.result_object.update_test_case_status(create_config_step, 'Fail')
                self.result_object.update_test_case_exit_message(create_config_step,
                                                                 "Error while creating config for {}".
                                                                 format(config_name))
                return ProtetoException("Error while creating config for {}".format(config_name))
            Log.info("Config Created")
            self.result_object.update_test_case_status(create_config_step, 'Pass')
            return config_id
        except Exception as err:
            if portal is not None:
                portal.close()
            self.result_object.update_test_case_status(create_config_step, 'Fail')
            self.result_object.update_test_case_exit_message(create_config_step, 'Error while creating config. {}'.format(err))
            return ProtetoException('Error while creating config. {}'.format(err))

    def get_job_status(self, config_id, lease_job_id, get_pod_config=None):
        Log.info("-- get_job_status() --")
        get_job_status_step_id = self.result_object.add_test_case('ePortal API: getJobStatus (Config_ID: {})'.format(config_id))
        try:
            Log.info("Wait for the Lease job to Complete. Max wait period is half an hour.")
            sleep(5)
            start_time = datetime.now()
            while True:
                job_status_response = self.api_object.get_job_status(lease_job_id)
                response_string = ''
                if isinstance(job_status_response, dict) and 'response' in job_status_response:
                    response_string = job_status_response.get('response')
                if job_status_response == 1 or not job_status_response.get('status'):
                    self.result_object.update_test_case_status(get_job_status_step_id, 'Fail')
                    return ProtetoException("Error while checking job status. {}".format(response_string))
                job_status_response = job_status_response.get('response')
                job_status = job_status_response.get('Content').get('Job_Status')
                pod_number = job_status_response.get('Content').get('Pod_Number')
                if job_status.lower() == 'completed_with_error':
                    self.result_object.update_test_case_status(get_job_status_step_id, 'Fail')
                    return ProtetoException("The lease job failed with error. {}".format(response_string))
                if job_status.lower() == 'completed':
                    break
                if (datetime.now() - start_time).total_seconds() > 1900:
                    self.result_object.update_test_case_status(get_job_status_step_id, 'Fail')
                    return ProtetoException("Timeout while waiting for the job to complete.")
                sleep(240)
            Log.info("Lease Job Completed for config {}".format(config_id))
            self.result_object.update_test_case_status(get_job_status_step_id, 'Pass')
            if get_pod_config:  # and job_status_response is not None:
                return job_status_response.get('Content').get('Pod_Config')
            return job_status, pod_number
        except Exception as err:
            self.result_object.update_test_case_status(get_job_status_step_id, 'Fail')
            return ProtetoException("Error while getting the job status. {}".format(err))

    def call_api(self, config_id, job_id, pod_number):
        Log.info("-- call_api() --")
        try:
            Log.info("Calling getConfig using ID")
            id_response = self.get_config(config_id)
            if isinstance(id_response, ProtetoException):
                return id_response
            Log.info("Get POD Details using getJobStatus")
            job_response = self.get_job_status(config_id, job_id, get_pod_config=True)
            if isinstance(job_response, ProtetoException):
                return job_response
            machines = dict(job_response).get('machines')
            Log.info("Call Execute Async")
            execute_response = self.execute_async(job_id, pod_number, machines)
            if isinstance(execute_response, ProtetoException):
                return execute_response
            return 0
        except Exception as err:
            return ProtetoException("Exception while calling APIs. {}".format(err))

    def get_config(self, config):
        Log.info("-- get_config() --")
        get_config_step_id = self.result_object.add_test_case('ePortal API: getConfig (Config_ID: {})'.format(config))
        try:
            response = self.api_object.get_config(config)
            if response == 1 or not response['status']:
                response_string = ''
                if isinstance(response, dict) and 'response' in response:
                    response_string = response['response']
                self.result_object.update_test_case_status(get_config_step_id, 'Fail')
                self.result_object.update_test_case_exit_message(get_config_step_id, "{}".format(response))
                return ProtetoException("Error while getting the config by Name. {}".format(config, response_string))
            self.result_object.update_test_case_status(get_config_step_id, 'Pass')
            return response['response']
        except Exception as err:
            self.result_object.update_test_case_status(get_config_step_id, 'Fail')
            self.result_object.update_test_case_exit_message(get_config_step_id, "{}".format(err))
            return ProtetoException('Exception while getting the config. {}'.format(err))

    def execute_async(self, job_id, pod_number, machines):
        Log.info("-- execute_async() --")
        exce_async_step_id = self.result_object.add_test_case('ePortal API: ExecuteAsync (Guid: {})'.format(job_id))
        try:
            command = 'hostname'
            pod_ctrl = None
            for machine in machines:
                if machine.get('name').lower().endswith('ctrl'):
                    pod_ctrl = machine.get('name')
                    break
            if pod_ctrl.lower() != (pod_number + 'ctrl').lower():
                self.result_object.update_test_case_status(exce_async_step_id, 'Fail')
                self.result_object.update_test_case_exit_message(exce_async_step_id, 'The controller name expected for the POD was {0} but got {1}'.
                                        format(pod_number + 'ctrl', pod_ctrl))
                return ProtetoException('The controller name expected for the POD was {0} but got {1}'.
                                        format(pod_number + 'ctrl', pod_ctrl))
            response = self.api_object.execute_async({"podNumber": pod_number, "jobGuid": job_id,
                                                      "commandLine": command, "hostName": pod_ctrl})
            if response == 1 or isinstance(response, ProtetoException):
                self.result_object.update_test_case_status(exce_async_step_id, 'Fail')
                self.result_object.update_test_case_exit_message(exce_async_step_id, "{}".format(response))
                return response
            if not response.get('status'):
                self.result_object.update_test_case_status(exce_async_step_id, 'Fail')
                self.result_object.update_test_case_exit_message(exce_async_step_id, "{}".format(response))
                return ProtetoException('Execute Async Failed')
            self.result_object.update_test_case_status(exce_async_step_id, 'Pass')
            return 0
        except Exception as err:
            self.result_object.update_test_case_status(exce_async_step_id, 'Fail')
            self.result_object.update_test_case_exit_message(exce_async_step_id, "{}".format(err))
            return ProtetoException("Exception occurred while running execute_async. {}".format(err))

    def modify_config(self, config_name, config_id, first_config, second_config):
        Log.info('-- modify_config() --')
        modify_config_step = self.result_object.add_test_case('ePortal API: modifyConfig (Config_ID: {})'.format(config_name))
        try:
            first_config['Config_Name'] = config_name
            first_config['Config_Id'] = config_id
            second_config['Config_Name'] = config_name
            second_config['Config_Id'] = config_id
            response = self.api_object.modify_config(first_config)
            if response == 1 or isinstance(response, ProtetoException):
                self.result_object.update_test_case_status(modify_config_step, 'Fail')
                self.result_object.update_test_case_exit_message(modify_config_step,"{}".format( response))
                return response
            if not response.get('status'):
                self.result_object.update_test_case_status(modify_config_step, 'Fail')
                self.result_object.update_test_case_exit_message(modify_config_step, "{}".format(response))
                return ProtetoException('Modify Config Failed')

            response = self.api_object.modify_config(second_config)
            if response == 1 or isinstance(response, ProtetoException):
                self.result_object.update_test_case_status(modify_config_step, 'Fail')
                self.result_object.update_test_case_exit_message(modify_config_step, "{}".format(response))
                return response
            if not response.get('status'):
                self.result_object.update_test_case_status(modify_config_step, 'Fail')
                self.result_object.update_test_case_exit_message(modify_config_step, "{}".format(response))
                return ProtetoException('Modify Config Failed')
            self.result_object.update_test_case_status(modify_config_step, 'Pass')
            return 0
        except Exception as err:
            self.result_object.update_test_case_status(modify_config_step, 'Fail')
            self.result_object.update_test_case_exit_message(modify_config_step, "{}".format(err))
            return ProtetoException("Exception occurred while Modifying Config. {}".format(err))

    def lease_config_thread(self):
        Log.step('-- ePortal API: CTRL Only Lease with createPod (Config_ID: {})--'.format(controller_only_config_id))
        ctrl_only_lease_step = self.result_object.add_test_case("ePortal API: CTRL Only Lease with createPod (Config_ID: {})".
                                                   format(controller_only_config_id))
        ctrl_lease_job_id = self.lease_config(controller_only_config_id)
        if isinstance(ctrl_lease_job_id, ProtetoException):
            self.result_object.update_test_case_status(ctrl_only_lease_step, 'Fail')
            self.result_object.update_test_case_exit_message(ctrl_only_lease_step, "{}".format(ctrl_lease_job_id))
            return ProtetoException('Lease of Controller only POD Failed.')
        self.result_object.update_test_case_status(ctrl_only_lease_step, 'Pass')
        Log.step("Controller Only Lease Started.")

        Log.step('-- ePortal API: ePO + MA Lease with createPod (Config_ID: {})--'.format(ep_ma_config_id))
        epo_ma_lease_step = self.result_object.add_test_case(
            "ePortal API: ePO + MA  Lease with createPod (Config_ID: {})".
            format(ep_ma_config_id))
        ma_lease_job_id = self.lease_config(ep_ma_config_id)
        if isinstance(ma_lease_job_id, ProtetoException):
            self.result_object.update_test_case_status(epo_ma_lease_step, 'Fail')
            self.result_object.update_test_case_exit_message(epo_ma_lease_step, "{}".format(ma_lease_job_id))
            return ProtetoException('Lease of EPO-MA POD Failed.')
        self.result_object.update_test_case_status(epo_ma_lease_step, 'Pass')
        Log.step("EPO-MA Lease Started.")

        return_value = self.get_job_status(controller_only_config_id, ctrl_lease_job_id)
        if isinstance(return_value, ProtetoException):
            Log.error(
                "Error while checking lease job status Config: {} Guid: {}".format(controller_only_config_id,
                                                                                   ctrl_lease_job_id))
        lease_status, pod_number = return_value

        return_value = self.get_job_status(ep_ma_config_id, ma_lease_job_id)
        _, ma_pod_number = return_value

        if isinstance(return_value, ProtetoException):
            Log.error("Error while checking lease job status Config: {} Guid: {}".format(ep_ma_config_id,
                                                                                         ma_lease_job_id))

        Log.step("Start API Testing")
        api_response = self.call_api(controller_only_config_id, ctrl_lease_job_id, pod_number)
        if isinstance(api_response, ProtetoException):
            Log.error('Error while calling API against Controller Only Config')
            return api_response
        Log.info("API Testing Completed")

        self.verify_free_lease_using_eportal_api(job_id=ma_lease_job_id, pod_num=ma_pod_number)
        sleep(2)
        self.verify_lease_details(config_id=controller_only_config_id, pod_num=pod_number)
        sleep(2)
        self.verify_extend_lease(config_id=controller_only_config_id, pod_num=pod_number, job_id=ctrl_lease_job_id)
        sleep(2)
        self.verify_free_lease_using_eportal(config_id=controller_only_config_id, pod_num=pod_number, guid=ctrl_lease_job_id)
        sleep(2)

    def verify_test_results_link(self):
        Log.step('-- verify_test_results_link() --')
        ############################################LEASE#####################################
        test_res_link_step = self.result_object.add_test_case(
            "ePortal UI: Test Results link (Config_ID: {})".
            format(controller_only_config_id))
        job_id = self.lease_config(config_id=controller_only_config_id, lease_type="AUTOMATION", test_name="EMPTY_TEST.py")
        if isinstance(job_id, ProtetoException):
            self.result_object.update_test_case_status(test_res_link_step, 'Fail')
            self.result_object.update_test_case_exit_message(test_res_link_step, "{}".format(job_id))
            return ProtetoException('Lease of Controller only POD Failed.')
        Log.info("Controller Only Lease AUTOMATION Started.")

        ############################################GetJobStatus#####################################
        return_value = self.get_job_status(controller_only_config_id, job_id)
        if isinstance(return_value, ProtetoException):
            Log.error(
                "Error while checking lease job status Config: {} Guid: {}".format(controller_only_config_id,
                                                                                   job_id))
            self.result_object.update_test_case_status(test_res_link_step, 'Fail')
            self.result_object.update_test_case_exit_message(test_res_link_step, "{}".format(return_value))
            return ProtetoException(return_value)
        lease_status, pod_number = return_value
        try:
            portal = CdaPortal(self.username, self.password, url=self.ui_url,
                               check_browser=False, headless=self.headless)
            return_value = portal.click_on_test_results(config_id=controller_only_config_id, job_id=job_id)
            Log.info("click_on_test_results return value: {}".format(return_value))
            if return_value == 0:
                status = "Pass"
            else:
                status = "Fail"
                Log.error(
                    "Exception occurred while clicking on the test result link POD {0} using UI Config {1} error {2}".
                    format(pod_number, controller_only_config_id, return_value))
                self.result_object.update_test_case_exit_message(test_res_link_step,
                                                                 "click_on_test_results return value: {}".format(return_value))
            self.result_object.update_test_case_status(test_res_link_step, status)
            portal.close()
            sleep(5)
        except Exception as err:
            self.result_object.update_test_case_status(test_res_link_step, 'Fail')
            self.result_object.update_test_case_exit_message(test_res_link_step,
                                                             "click_on_test_results return value: {}".format(
                                                                 return_value))
            Log.error("Exception occurred while clicking on the test result link POD {0} using UI Config {1} error {2}".
                format(pod_number, controller_only_config_id, err))
            return ProtetoException(
                "Exception occurred while clicking on the test result link POD {0} using UI Config {1} error {2}".
                format(pod_number, controller_only_config_id, err))

    def verify_lease_details(self, config_id, pod_num):
        Log.step('-- verifiy_lease_details_() --')
        try:
            lease_details_step = self.result_object.add_test_case('ePortal UI: Get Lease Details (Config_ID: {}, '
                                                                  'POD: {}'.format(config_id, pod_num))
            portal = CdaPortal(self.username, self.password, url=self.ui_url,
                               check_browser=False, headless=self.headless)
            return_value = portal.get_lease_details(config_id=config_id, pod_num=pod_num)
            Log.info("Lease details of POD {}: {}".format(pod_num, return_value))
            if isinstance(return_value, ProtetoException):
                self.result_object.update_test_case_status(lease_details_step, 'Fail')
                self.result_object.update_test_case_exit_message(lease_details_step, "{}".format(return_value))
                Log.error("get_lease_details response: {}".format(return_value))
            else:
                status = "Pass" if "Controller Only - Balu" in return_value else "Fail"
                status = "Pass" if pod_num in return_value and status == "Pass" else "Fail"
                status = "Pass" if "{}CTRL.cda.bea.lab".format(pod_num) in return_value and status == "Pass" else "Fail"
                portal.close()
                sleep(5)
                self.result_object.update_test_case_status(lease_details_step, status)
                if status == "Fail":
                    self.result_object.update_test_case_exit_message(lease_details_step, "{}".format(return_value))
        except Exception as err:
            self.result_object.update_test_case_status(lease_details_step, 'Fail')
            self.result_object.update_test_case_exit_message(lease_details_step, err)
            return ProtetoException("Exception occurred while Getting the lease details of a POD {0} using"
                                    " UI Config {1} error {2}".format(pod_num, config_id, err))

    def verify_extend_lease(self, config_id, pod_num, job_id):
        Log.step('-- extend_lease_test() --')
        try:
            extend_lease_step = self.result_object.add_test_case\
                ('ePortal UI: Extend Lease (Config_ID: {} POD: {}) '.format(config_id, pod_num))
            portal = CdaPortal(self.username, self.password, url=self.ui_url,
                               check_browser=False, headless=self.headless)
            days_before_extend = portal.get_remaining_lease_time(config_id=config_id, pod_num=pod_num)
            if isinstance(days_before_extend,ProtetoException):
                self.result_object.update_test_case_status(extend_lease_step, 'Fail')
                self.result_object.update_test_case_exit_message (extend_lease_step, "{}".format(days_before_extend))
                Log.error("get_remaining_lease_time Return val: {}".format(days_before_extend))
                return ProtetoException("Exception occurred while Extending the POD {0} using UI Config {1}".
                                        format(pod_num, config_id))
            Log.info('Remaining lease time before extend: {}'.format(days_before_extend))
            portal.close()
            sleep(5)

            portal = CdaPortal(self.username, self.password, url=self.ui_url,
                               check_browser=False, headless=self.headless)
            return_val = portal.extend_the_lease(config_id=config_id, job_id=job_id)
            if isinstance(return_val,ProtetoException):
                self.result_object.update_test_case_status(extend_lease_step, 'Fail')
                self.result_object.update_test_case_exit_message \
                    (extend_lease_step, "Failed to the lease time Error: {}".format(return_val))
                self.result_object.update_test_case_exit_message(extend_lease_step, "{}".format(return_val))
                return ProtetoException("Exception occurred while Extending the POD {0} using UI Config {1}".
                                        format(pod_num, config_id))
            portal.close()
            sleep(5)


            portal = CdaPortal(self.username, self.password, url=self.ui_url,
                               check_browser=False, headless=self.headless)
            days_after_extend = portal.get_remaining_lease_time(config_id=config_id, pod_num=pod_num)
            if isinstance(days_before_extend,ProtetoException):
                self.result_object.update_test_case_status(extend_lease_step, 'Fail')
                self.result_object.update_test_case_exit_message (extend_lease_step, "{}".format(days_after_extend))
                Log.error('get_remaining_lease_time Return: {}'.format(days_after_extend))
                return ProtetoException("Exception occurred while Extending the POD {0} using UI Config {1}".
                                        format(pod_num, config_id))
            Log.info('Remaining lease time After extend: {}'.format(days_after_extend))
            portal.close()
            sleep(5)


            status = "Pass" if days_after_extend.split()[0][:-1] > days_before_extend.split()[0][:-1] else "Fail"
            self.result_object.update_test_case_status(extend_lease_step, status)
            if status == "Fail":
                self.result_object.update_test_case_exit_message\
                    (extend_lease_step, "lease time before extend: {}, lease time after extend: {}".
                     format(days_before_extend, days_after_extend))
        except Exception as err:
            self.result_object.update_test_case_status(extend_lease_step, 'Fail')
            self.result_object.update_test_case_exit_message \
                (extend_lease_step, "Exception occurred while testing lease extend Error: {}".format(err))
            Log.error("Exception occurred while testing lease extend, POD {0} using UI Config {1} error {2}".
                                    format(pod_num, config_id, err))
            return ProtetoException("Exception occurred while testing lease extend, POD {0} using UI Config {1} error {2}".
                                    format(pod_num, config_id, err))

    def verify_free_lease_using_eportal(self, config_id, pod_num, guid):
        Log.step('-- free_lease_tests_using_UI() --')
        try:
            free_lease_step = self.result_object.add_test_case('ePortal UI: Free Lease (Config_ID: {} POD: {}) '.format(config_id, pod_num))
            portal = CdaPortal(self.username, self.password, url=self.ui_url,
                               check_browser=False, headless=self.headless)

            return_value = portal.free_the_lease(config_id=config_id, job_id=guid)
            Log.info("Free Lease return value: {}".format(return_value))
            status = "Fail" if isinstance(return_value,ProtetoException) else "Pass"
            self.result_object.update_test_case_status(free_lease_step, status)
            if status == "Fail":
                self.result_object.update_test_case_exit_message \
                    (free_lease_step, "Failed to free the POD Error: {}".format(return_value))
            portal.close()
            sleep(5)
        except Exception as err:
            exit_msg = "Exception occurred while Freeing the POD {0} using UI Config {1} err {2}".format(
                pod_num, config_id, err)
            self.result_object.update_test_case_status(free_lease_step, 'Fail')
            self.result_object.update_test_case_exit_message \
                (free_lease_step, exit_msg)
            Log.error(exit_msg)
            return ProtetoException(exit_msg)
        self.verify_destroy_job(pod_num=pod_num, guid=guid)

    def verify_destroy_job(self, pod_num, guid):
        Log.step('-- verify_destroy_job() --')
        destroy_step = self.result_object.add_test_case('Reaper: Destroy (Job_ID: {} and POD: {})'.format(guid, pod_num))
        start_time = datetime.now()
        while True:
            status_response = self.api_object.get_job_status(guid=guid)
            Log.info("GetjobStatus Response: {}".format(status_response))
            status = status_response.get("response").get('Content').get("Comments")
            if "NPS_DESTROY completed successfully" in status:
                self.result_object.update_test_case_status(destroy_step, "Pass")
                Log.info("NPS_DESTROY completed successfully")
                break
            sleep(100)
            if (datetime.now() - start_time).total_seconds() >= 1200:
                self.result_object.update_test_case_status(destroy_step, "Fail")
                self.result_object.update_test_case_exit_message(destroy_step, "Waited for 20 minutes destroy not yet completed "
                                                                 "Test case marking it as Fail")
                Log.error("Waited for 20 minutes destroy not yet completed Test case marking it as Fail")
                break
        ping_response = ping('{}CTRL'.format(pod_num), verbose=True)
        Log.info("{}CTRL PING Response: {}".format(pod_num, ping_response))
        if "Request timed out" not in ping_response:
            self.result_object.update_test_case_status(destroy_step, "Pass")
            return 0
        else:
            self.result_object.update_test_case_status(destroy_step, "Fail")
            self.result_object.update_test_case_exit_message(destroy_step, "Able to ping the {}CTRL Ping response: {}".format(
                pod_num, ping_response))
            Log.error("Able to ping the {}CTRL Ping response: {}".format(
                pod_num, ping_response))
            return 1

    def verify_free_lease_using_eportal_api(self, job_id , pod_num):
        Log.step('-- free_lease_tests_using_api() --')
        try:
            free_lease_api_step = self.result_object.add_test_case('ePortal API: freeLease (Job_ID: {}'.format(job_id))
            return_value = self.api_object.free_lease(guid=job_id)
            Log.info("freeLease response: {}".format(return_value))
            status = "Pass" if return_value.get('response').get('Status') == 'Ok' else "Fail"
            self.result_object.update_test_case_status(free_lease_api_step, status)
            if status == "Fail":
                self.result_object.update_test_case_exit_message(free_lease_api_step,
                                                                 "Failed to free the lease error: ".format(return_value))

        except Exception as err:
            self.result_object.update_test_case_status(free_lease_api_step, 'Fail')
            self.result_object.update_test_case_exit_message(
                free_lease_api_step, "Exception occurred while Freeing the GUID {} Error {}".format(job_id, err))
            return ProtetoException("Exception occurred while Freeing the GUID {}".format(job_id))
        self.verify_destroy_job(pod_num=pod_num, guid=job_id)

    def create_config_thread(self):
        fail_flag = False

        Log.step('Start Creation of Configs')
        main_config_details['config_name'] += "_" + CDABuildQualityTest.__get_name_string()
        thread = ProtetoThread(target=self.create_config, name="create_" + main_config_details['config_name'],
                               args=(main_config_details['config_name'], main_config_details,))
        config_dict = {'config_name': main_config_details['config_name']}
        thread.start()
        sleep(create_config_sleep)
        Log.info("Create Config Threads Started")

        return_value = thread.join()
        if isinstance(return_value, ProtetoException):
            fail_flag = True
            Log.error("Thread {0} failed with error: {1}".format(thread.getName(), return_value))
        else:
            config_dict.update({'config_id': return_value})
        if fail_flag:
            return ProtetoException("Creation of Configs failed")
        Log.info("Creation of Configs Completed.")

        Log.step('Start Modify Config Test (API)')
        modify_counter = 0
        thread = ProtetoThread(target=self.modify_config, name='modify_' + config_dict['config_name'],
                               args=(config_dict['config_name'], config_dict['config_id'],
                                     config_modify_list[modify_counter], config_modify_list[modify_counter + 1]))
        modify_counter += 2
        thread.start()
        sleep(3)
        return_value = thread.join()
        if isinstance(return_value, ProtetoException):
            fail_flag = True
            Log.error("Thread {0} failed with error: {1}".format(thread.getName(), return_value))
        if fail_flag:
            return ProtetoException("Modification of Configs failed")
        Log.info("Modification (API) of Config Completed.")

        Log.step("Edit Config")
        edit_response = self.edit_config(config_dict)
        if isinstance(edit_response, ProtetoException):
            return ProtetoException("Editing Config failed")
        Log.info('Editing Config Completed')
        return 0

    def duplicate_template_thread(self):
        Log.step("Duplicate Template Test")
        portal = None
        dup_temp_step = self.result_object.add_test_case('ePortal UI: Duplicate Template (Config_ID: {})'.format(template_to_duplicate))
        try:
            portal = CdaPortal(self.username, self.password, url=self.ui_url,
                               check_browser=False, headless=self.headless)
            portal.show_templates(True)
            Log.info("Duplicate Template {}".format(template_to_duplicate))
            config_id = portal.duplicate_template_by_id(template_to_duplicate,
                                                        'ProTeTo_Duplicate_Template_{}'.
                                                        format(CDABuildQualityTest.__get_name_string()))
            portal.show_templates(False)
            portal.close()
            if isinstance(config_id, ProtetoException):
                self.result_object.update_test_case_status(dup_temp_step, 'Fail')
                self.result_object.update_test_case_exit_message\
                    (dup_temp_step, 'Got an Error while duplicating template Config_ID: {}'.format(
                                                                     config_id))
                return ProtetoException("Error while duplicating template {}".format(template_to_duplicate))
            Log.info("Config Created")
            self.result_object.update_test_case_status(dup_temp_step, 'Pass')
            return config_id
        except Exception as err:
            if portal is not None:
                portal.close()
            self.result_object.update_test_case_status(dup_temp_step, 'Fail')
            self.result_object.update_test_case_exit_message(dup_temp_step,
                                                             'Exception while duplicating template. {}'.format(err))
            return ProtetoException('Exception while duplicating template. {}'.format(err))

    def duplicate_config_thread(self):
        Log.step("Duplicate Config Test")
        portal = None
        dup_config_step = self.result_object.add_test_case('ePortal UI: Duplicate Config (Config_ID: {})'.format(config_to_duplicate))
        try:
            portal = CdaPortal(self.username, self.password, url=self.ui_url,
                               check_browser=False, headless=self.headless)
            portal.show_all_configs(True)
            Log.info("Duplicate Config {}".format(config_to_duplicate))
            config_id = portal.duplicate_config_by_id(config_to_duplicate,
                                                      'ProTeTo_Duplicate_Config_{}'.
                                                      format(CDABuildQualityTest.__get_name_string()))
            portal.show_all_configs(False)
            portal.close()
            if isinstance(config_id, ProtetoException):
                self.result_object.update_test_case_status(dup_config_step, 'Fail')
                self.result_object.update_test_case_exit_message(dup_config_step,
                                                                 'Got an Error while duplicating Config Config_ID: {}'.format(config_id))
                return ProtetoException("Error while duplicating template {}".format(config_to_duplicate))
            Log.info("Config Created")
            self.result_object.update_test_case_status(dup_config_step, 'Pass')
            return config_id
        except Exception as err:
            if portal is not None:
                portal.close()
            self.result_object.update_test_case_status(dup_config_step, 'Fail')
            self.result_object.update_test_case_exit_message(dup_config_step,
                                                             'Exception while duplicating template. {}'.format(err))
            return ProtetoException('Exception while duplicating template. {}'.format(err))

    def edit_config(self, config_dict):
        Log.step("Edit Config Test")
        main_config_edit['config_id'] = config_dict['config_id']
        main_config_edit['config_name'] = config_dict['config_name']
        portal = None
        edit_config_step = self.result_object.add_test_case('ePortal<->Bstar: Edit Config (Config Name: {})'.format(config_dict['config_name']))
        try:
            portal = CdaPortal(self.username, self.password, url=self.ui_url,
                               check_browser=False, headless=self.headless)
            response = portal.edit_config(main_config_edit)
            portal.close()
            if response == 1:
                self.result_object.update_test_case_status(edit_config_step, 'Fail')
                self.result_object.update_test_case_exit_message\
                    (edit_config_step,'Failed to edit the config. Error: {}'.format(response))
                return ProtetoException("Error while editing the config.")
            else:
                self.result_object.update_test_case_status(edit_config_step, 'Pass')
                return 0
        except Exception as err:
            if portal is not None:
                portal.close()
            self.result_object.update_test_case_status(edit_config_step, 'Fail')
            self.result_object.update_test_case_exit_message(edit_config_step,
                                                             "Exception while editing the config. {}".format(err))
            return ProtetoException("Exception while editing the config. {}".format(err))

    def teardown(self):
        Log.info("-- teardown() --")
        try:
            if self.api_object is not None:
                self.api_object.get_http_connection().close()
        except Exception as err:
            Log.error("Exception while closing the CDA API Connection. {}".format(err))

    @staticmethod
    def __get_name_string():
        return '_'.join(re.sub(r'[-\s:.]+', '_', str(datetime.now())).split('_')[:-1])


def main(input_data):
    test_obj = CDABuildQualityTest(environment=input_data.environment)
    fail_flag = False
    setup_status = test_obj.setup()
    if setup_status:
        fail_flag = True
        Log.fatal("Test Setup Failed")
    else:
        test_status = test_obj.test()
        if isinstance(test_status, ProtetoException):
            fail_flag = True
            Log.fatal("Test Failed")
    test_obj.teardown()
    if fail_flag:
        Log.error("CDA Build Quality Tests Failed.")
        return 1
    else:
        Log.info("CDA Build Quality Tests Passed")
        return 0


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description='Provide Environment to run Test')
    parser.add_argument("--environment", "-e", type=str, required=False,
                        help="The environment against which the test has to be executed. By default we use Staging",
                        default='Staging')
    Log.info('------------------------------ Starting CDA Build Quality Test ------------------------------')

    if not main(parser.parse_args()):
        Log.info('---------------------------------------- Done ----------------------------------------')
        exit(0)
    else:
        Log.info('---------------------------------------- Done ----------------------------------------')
        exit(1)

