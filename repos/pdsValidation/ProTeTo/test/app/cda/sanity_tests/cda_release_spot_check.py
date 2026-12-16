__copyright__ = 'Copyright 2022, Trellix'
__author__ = 'balu_thomas@mcafee.com,shravan.bommu@trellix.com'
from test.app.cda.sanity_tests.input_config.cda_release_spot_check_input import *
from test.app.cda.sanity_tests.input_config.cda_portal_cda_viewer import CdaPortalCred
from utils.logger import Log
from utils.test_result import TestResults
from utils.proteto_thread import ProtetoThread
from lib.cda.portal.portal import CdaPortal
from lib.cda.portal.dashboard import CdaDashboard
from lib.cda.api.services import CdaApi
from utils.proteto_exception import ProtetoException

import argparse
from datetime import datetime
from time import sleep
import re
import requests
import base64


interop_cda_prod_channel_webhook = "https://trellix365.webhook.office.com/webhookb2/2b6411a8-7220-" \
                           "4092-b7f4-3177b4d087d2@79a1372c-d71b-4c8f-a8fe-41ecd14a82b7/IncomingWebhook" \
                           "/8ea970fae92146c4a728528045ac0dfb/3168c8af-d0f1-45be-a5eb-627c7161c800"


class ReleaseSpotCheck:
    """
    CDA Release Spot Check Class that can be used to verify that existing features of CDA is Working as Expected after
     deployment.
    """
    create_delete_config_using_dashboard_no_of_tries = 0
    classic_view_duplicate_template_no_of_tries = 0
    classic_view_duplicate_config_no_of_tries = 0

    def __init__(self, msteams_channel, username=None, password=None, environment='Staging'):
        self.username = username
        self.password = password
        self.environment = environment
        self.msteams_channel = msteams_channel
        if self.environment.lower() not in ['staging', 'production']:
            self.coc_url = environment
        else:
            self.coc_url = None
        self.result_object = TestResults(test_suite_name='CDA Release Spot Check')
        self.api_object = None
        self.headless = True

    def setup(self):
        Log.step("Test Set Up")
        setup_step_id = self.result_object.add_test_case('setup')
        try:
            if self.username is None:
                self.username, self.password = CdaPortalCred.get_cred()

            Log.info("Running on specified environment: {}".format(self.environment))
            if not self.coc_url:
                self.api_object = CdaApi(self.username, self.password, environment=self.environment)
            else:
                self.api_object = CdaApi(self.username, self.password, url=self.coc_url + '/Services/')
            self.result_object.update_test_case_environment(setup_step_id, self.environment)
            self.result_object.update_test_case_status(setup_step_id, 'Pass')
            return 0
        except Exception as err:
            Log.error("Exception occurred in Setup. {}".format(err))
            self.result_object.set_test_suite_exit_message("Exception occurred in Setup. {}".format(err))
            self.result_object.update_test_case_status(setup_step_id, 'Fail')
            return ProtetoException("Exception occurred in Setup. {}".format(err))

    def test(self):
        Log.step("Starting the test.")

        fail_flag = False
        spot_tests_data = [
            {"test_target": self.lease_config_thread,
             "test_name": 'Lease Config Thread', "sleep": 1},
            {"test_target": self.dashboard_create_delete_config,
             "test_name": 'Delete Config Dashboard', "sleep": 100},
            {"test_target": self.classic_view_create_config_thread,
             "test_name": 'Create Config Thread', "sleep": 90},
            {"test_target": self.classic_view_duplicate_template_thread,
             "test_name": 'Duplicate Template Thread', "sleep": 90},
            {"test_target": self.classic_view_duplicate_config_thread,
             "test_name": 'Duplicate Config Thread', "sleep": 90},
            {"test_target": self.classic_view_mvision_create_config_thread,
             "test_name": 'MVision Create Config', "sleep": 100},
            {"test_target": self.classic_view_delete_config_thread,
             "test_name": 'Delete Config Classic View', "sleep": 15},

            ####### There are future tests need to add spot check.#######
            # {"test_target": self.test_dashboard_duplicate_template, "sleep": 90,
            #  "test_name": 'Dashboard Duplicate Config Classic View'},
            # {"test_target": self.test_dashboard_duplicate_config,
            #  "test_name": 'Dashboard Duplicate Template Classic View', "sleep": 90},
            # {"test_target": self.test_dashboard_lease_config,
            #  "test_name": 'Dashboard Duplicate Template Classic View', "sleep": 40},
            # {"test_target": self.test_dashboard_test_run,
            #  "test_name": 'Dashboard Duplicate Template Classic View', "sleep": 40},
            ###### There are future tests need to add spot check.#######

        ]

        thread_list = [None] * len(spot_tests_data)
        try:
            for index, test in enumerate(spot_tests_data, start=0):
                Log.info("Thread Started: {}".format(test))
                thread_list[index] = ProtetoThread(target=test.get("test_target"), name=test.get("test_name"))
                thread_list[index].start()
                Log.info("sleeping for {} seconds".format(test.get("sleep")))
                sleep(test.get("sleep"))

            for thread in thread_list:
                Log.info("Thread Started: {}".format(test))
                if isinstance(thread.join(), ProtetoException):
                    fail_flag = True

        except Exception as err:
            fail_flag = True
            Log.error("Exception while running the test. {}".format(err))
        finally:
            for thread in thread_list:
                if thread is not None and thread.is_alive():
                    try:
                        thread.kill()
                    except Exception as thread_error:
                        Log.error("Exception while trying to Kill {0}: {1}".format(thread.getName(), thread_error))

        if fail_flag:
            self.result_object.set_test_suite_status('Fail')
            if self.msteams_channel == "cda_prod_channel":
                self.result_object.save_test_results(publish=True, webhook=interop_cda_prod_channel_webhook)
            else:
                self.result_object.save_test_results(publish=True)
            return ProtetoException("Test Failed")
        else:
            self.result_object.set_test_suite_status('Pass')
            if self.msteams_channel == "cda_prod_channel":
                self.result_object.save_test_results(publish=True, webhook=interop_cda_prod_channel_webhook)
            else:
                self.result_object.save_test_results(publish=True)
            return 0

    def classic_view_delete_config_thread(self):
        Log.step("-- delete_config_classic_view_thread() --")
        fail_flag = False
        delete_config_classic_view_details['config_name'] += "_" + ReleaseSpotCheck.__get_name_string()
        thread = ProtetoThread(target=self.create_config, name="create_" + mvision_config_details['config_name'],
                               args=(delete_config_classic_view_details['config_name'], delete_config_classic_view_details,))
        config_dict = {'config_name': delete_config_classic_view_details['config_name']}
        thread.start()
        sleep(create_config_sleep)
        Log.info("Delete config Classic View Thread: creating config now for delete")

        return_value = thread.join()
        if isinstance(return_value, ProtetoException):
            fail_flag = True
            Log.error("Thread {0} failed with error: {1}".format(thread.getName(), return_value))
        else:
            config_dict.update({'config_id': return_value})
            Log.info("Delete config Classic View Thread: config created succssfully.")
            Log.info("Config ID:{}".format(config_dict.get('config_id')))
            delete_config_classic_view_test = self.result_object.add_test_case("ClassicView - Delete Config")
            return_value = self.delete_config_using_ui(config_dict.get('config_id'))
            if return_value == 0:
                self.result_object.update_test_case_status(delete_config_classic_view_test, "Pass")
                return 0
            else:
                self.result_object.update_test_case_status(delete_config_classic_view_test, "Fail")
                fail_flag = True
        if fail_flag:
            return ProtetoException("Creation of Configs failed")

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
        cda_portal_obj = CdaPortal(username=self.username, password=self.password, environment=self.environment,
                                   check_browser=False, headless=True)
        cda_portal_obj.get_browser().refresh()
        config_name = cda_portal_obj.filter_config_id(config)
        if config_name == 1:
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
            return 1
        else:
            Log.info("Config Deleted")
            return 0

    def lease_config(self, config_id, lease_type='LEASE', test_name=None):
        Log.info("-- lease_config() --")
        step_id = self.result_object.add_test_case('API - createPod - Config Id: {}'.format(config_id))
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

    def classic_view_mvision_create_config_thread(self):
        Log.step('classic_view_mvision_create_config_thread')
        fail_flag = False
        mvision_config_details['config_name'] += "_" + ReleaseSpotCheck.__get_name_string()
        thread = ProtetoThread(target=self.create_config, name="create_" + mvision_config_details['config_name'],
                               args=(mvision_config_details['config_name'], mvision_config_details,))
        config_dict = {'config_name': mvision_config_details['config_name']}
        thread.start()
        sleep(create_config_sleep)
        Log.info("MVision Create Config Threads Started")

        return_value = thread.join()
        if isinstance(return_value, ProtetoException):
            fail_flag = True
            Log.error("Thread {0} failed with error: {1}".format(thread.getName(), return_value))
        else:
            config_dict.update({'config_id': return_value})
        if fail_flag:
            return ProtetoException("Creation of Configs failed")
        Log.info("Creation of Configs Completed.")
        return 0

    def create_config(self, config_name, config_dict, headless=True, create_config_no_of_tries=0):
        Log.info("-- create_config() --")
        portal = None
        create_config_no_of_tries += 1
        step_id = self.result_object.add_test_case('ClassicView - Create New Config - {}'.format(config_name),
                                                   overwrite=True)
        try:
            if not self.coc_url:
                portal = CdaPortal(self.username, self.password, environment=self.environment,
                                   check_browser=False, headless=headless)
            else:
                portal = CdaPortal(self.username, self.password, url=self.coc_url + '/Provisioning/CDAConfig',
                                   check_browser=False, headless=self.headless)
            Log.info("Create Config {}".format(config_name))
            config_id = portal.create_config(config_dict)
            portal.close()
            if isinstance(config_id, ProtetoException):
                self.result_object.update_test_case_status(step_id, 'Fail')
                self.result_object.update_test_case_exit_message(step_id,
                                                                 "Error while creating config for {}".
                                                                 format(config_name))
                if create_config_no_of_tries >= 4:
                    return ProtetoException("Error while creating config for {}".format(config_name))
                else:
                    Log.info(f"Retrying to run Create Config: {create_config_no_of_tries}")
                    self.create_config(config_name, config_dict, headless=True,
                                       create_config_no_of_tries=create_config_no_of_tries)
            else:
                Log.info("Config Created")
                self.result_object.update_test_case_status(step_id, 'Pass')
                self.result_object.update_test_case_exit_message(step_id, '')
                return config_id
        except Exception as err:
            if portal is not None:
                portal.close()
            self.result_object.update_test_case_status(step_id, 'Fail')
            self.result_object.update_test_case_exit_message(step_id, 'Error while creating config. {}'.format(err))
            if create_config_no_of_tries >= 4:
                return ProtetoException('Error while creating config. {}'.format(err))
            else:
                Log.info(f"Retrying to run Create Config: {create_config_no_of_tries}")
                self.create_config(config_name, config_dict, headless=True,
                                   create_config_no_of_tries=create_config_no_of_tries)

    def get_job_status(self, config_id, lease_job_id, get_pod_config=None):
        Log.info("-- get_job_status() --")
        step_id = self.result_object.add_test_case('API - getJobStatus - Config Id: {}'.format(config_id))
        try:
            Log.info("Wait for the Lease job to Complete. Max wait period is half an hour.")
            sleep(5)
            start_time = datetime.now()
            sleep_time = 300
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
                if (datetime.now() - start_time).total_seconds() > 1900:
                    self.result_object.update_test_case_status(step_id, 'Fail')
                    return ProtetoException("Timeout while waiting for the job to complete.")
                sleep(sleep_time)
                sleep_time -= 60
                if sleep_time < 60:
                    sleep_time = 240
            Log.info("Lease Job Completed for config {}".format(config_id))
            self.result_object.update_test_case_status(step_id, 'Pass')
            if get_pod_config:  # and job_status_response is not None:
                return job_status_response.get('Content').get('Pod_Config')
            return job_status, pod_number
        except Exception as err:
            self.result_object.update_test_case_status(step_id, 'Fail')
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
        step_id = self.result_object.add_test_case('API - getConfig - Config Id: {}'.format(config))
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
        step_id = self.result_object.add_test_case('API - ExecuteAsync- Job Id: {}'.format(job_id))
        try:
            command = 'hostname'
            pod_ctrl = None
            for machine in machines:
                if machine.get('name').lower().endswith('ctrl'):
                    pod_ctrl = machine.get('name')
                    break
            if pod_ctrl.lower() != (pod_number + 'ctrl').lower():
                self.result_object.update_test_case_status(step_id, 'Fail')
                return ProtetoException('The controller name expected for the POD was {0} but got {1}'.
                                        format(pod_number + 'ctrl', pod_ctrl))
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

    def modify_config(self, config_name, config_id, first_config, second_config):
        Log.info('-- modify_config() --')
        step_id = self.result_object.add_test_case('API - modifyConfig - Config Name: {}'.format(config_name))
        try:
            first_config['Config_Name'] = config_name
            first_config['Config_Id'] = config_id
            second_config['Config_Name'] = config_name
            second_config['Config_Id'] = config_id
            response = self.api_object.modify_config(first_config)
            if response == 1 or isinstance(response, ProtetoException):
                self.result_object.update_test_case_status(step_id, 'Fail')
                return response
            if not response.get('status'):
                self.result_object.update_test_case_status(step_id, 'Fail')
                return ProtetoException('Modify Config Failed')
            response = self.api_object.modify_config(second_config)
            if response == 1 or isinstance(response, ProtetoException):
                self.result_object.update_test_case_status(step_id, 'Fail')
                return response
            if not response.get('status'):
                self.result_object.update_test_case_status(step_id, 'Fail')
                return ProtetoException('Modify Config Failed')
            self.result_object.update_test_case_status(step_id, 'Pass')
            return 0
        except Exception as err:
            self.result_object.update_test_case_status(step_id, 'Fail')
            return ProtetoException("Exception occurred while Modifying Config. {}".format(err))

    def lease_config_thread(self):
        Log.step('-- lease_config_thread() --')
        ctrl_lease_job_id = self.lease_config(controller_only_config_id)
        if isinstance(ctrl_lease_job_id, ProtetoException):
            return ProtetoException('Lease of Controller only POD Failed.')
        Log.step("Controller Only Lease Started.")

        test_lease_job_id = self.lease_config(ep_ma_config_id)
        if isinstance(test_lease_job_id, ProtetoException):
            return ProtetoException('Lease of EPO-MA POD Failed.')
        Log.step("EPO-MA Lease Started.")

        return_value = self.get_job_status(controller_only_config_id, ctrl_lease_job_id)
        if isinstance(return_value, ProtetoException):
            Log.error("Error while checking lease job status.")
            return return_value
        lease_status, pod_number = return_value

        Log.step("Start API Testing")
        api_response = self.call_api(controller_only_config_id, ctrl_lease_job_id, pod_number)
        if isinstance(api_response, ProtetoException):
            Log.error('Error while calling API against Controller Only Config')
            return api_response

        try:
            self.free_lease_test_with_token(ctrl_lease_job_id)
        except Exception as err:
            Log.error(err)
        Log.info("API Testing Completed")

        step_id = self.result_object.add_test_case('API - getJobStatus - Config Id: {}'.format(ep_ma_config_id))
        job_status_response = self.api_object.get_job_status(test_lease_job_id)
        response_string = ''
        if isinstance(job_status_response, dict) and 'response' in job_status_response:
            response_string = job_status_response.get('response')
        if job_status_response == 1 or not job_status_response.get('status'):
            self.result_object.update_test_case_status(step_id, 'Fail')
            Log.error("Error while checking job status of Test Lease. {}".format(response_string))
        else:
            job_status_response = job_status_response.get('response')
            job_status = job_status_response.get('Content').get('Job_Status')
            Log.info("Test Lease is {}".format(job_status))
            self.result_object.update_test_case_status(step_id, 'Pass')

        return 0

    def get_api_token(self):
        Log.step('--- get_api_token() ---')
        base64_bytes_token = base64_string_token.encode("ascii")
        api_token = base64.b64decode(base64_bytes_token)
        api_token = api_token.decode("ascii")
        return api_token

    def free_lease_test_with_token(self,job_id):
        Log.step("Free Lease Test")
        Log.info("Job id to free: {}".format(job_id))
        api_token = self.get_api_token()
        free_lease_test_case = self.result_object.add_test_case("API- Free Lease and existing Token Contract is intact")
        free_lease_url = self.api_object.get_endpoint() + 'Provisioning/CDAAPI/freeLease/' + job_id
        response = requests.get(free_lease_url,
                                headers={"Content-Type":"application/json", "apiToken":api_token,
                                "apiUsername":jmsadmin})
        Log.info("freeLease Response: {}".format(response))
        if response.status_code == 200 and response.text == '{"Status":"Ok","Message":"Lease freed successfully"}':
            self.result_object.update_test_case_status(free_lease_test_case, "Pass")
            return 0
        else:
            Log.error("response.status_code={}".format(response.status_code))
            self.result_object.update_test_case_status(free_lease_test_case, "Fail")
            return ProtetoException("free_lease_test_with_token failed")

    def classic_view_create_config_thread(self):
        Log.step('--classic_view_create_config_thread--')
        fail_flag = False
        main_config_details['config_name'] += "_" + ReleaseSpotCheck.__get_name_string()
        thread = ProtetoThread(target=self.create_config, name="create_" + main_config_details['config_name'],
                               args=(main_config_details['config_name'], main_config_details))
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

    def classic_view_duplicate_template_thread(self):
        Log.step("classic_view_duplicate_template_thread")
        portal = None
        step_id = self.result_object.add_test_case\
            ('ClassicView - Duplicate Template - Template: {}'.format(template_to_duplicate), overwrite=True)
        ReleaseSpotCheck.classic_view_duplicate_template_no_of_tries += 1
        try:
            if not self.coc_url:
                portal = CdaPortal(self.username, self.password, environment=self.environment,
                                   check_browser=False, headless=self.headless)
            else:
                portal = CdaPortal(self.username, self.password, url=self.coc_url + '/Provisioning/CDAConfig',
                                   check_browser=False, headless=self.headless)
            portal.show_templates(True)
            Log.info("Duplicate Template {}".format(template_to_duplicate))
            config_id = portal.duplicate_template_by_id(template_to_duplicate,
                                                        'ProTeTo_Duplicate_Template_{}'.
                                                        format(ReleaseSpotCheck.__get_name_string()))
            portal.show_templates(False)
            portal.close()
            if isinstance(config_id, ProtetoException):
                self.result_object.update_test_case_status(step_id, 'Fail')
                return ProtetoException("Error while duplicating template {}".format(template_to_duplicate))
            Log.info("Config Created")
            self.result_object.update_test_case_status(step_id, 'Pass')
            return config_id
        except Exception as err:
            if portal is not None:
                portal.close()
            self.result_object.update_test_case_status(step_id, 'Fail')
            self.result_object.update_test_case_exit_message(step_id,
                                                             'Exception while duplicating template. {}'.format(err))
            if ReleaseSpotCheck.classic_view_duplicate_template_no_of_tries >= 3:
                return ProtetoException('Exception while duplicating template. {}'.format(err))
            else:
                Log.info("Retrying to run classic_view_duplicate_template_thread: {}"
                         .format(ReleaseSpotCheck.classic_view_duplicate_template_no_of_tries))
                self.classic_view_duplicate_template_thread()

    def classic_view_duplicate_config_thread(self):
        Log.step("classic_view_duplicate_config_thread")
        portal = None
        ReleaseSpotCheck.classic_view_duplicate_config_no_of_tries += 1
        step_id = self.result_object.add_test_case\
            ('ClassicView - Duplicate config - Config Id: {}'.format(config_to_duplicate), overwrite=True)
        try:
            if not self.coc_url:
                portal = CdaPortal(self.username, self.password, environment=self.environment,
                                   check_browser=False, headless=self.headless)
            else:
                portal = CdaPortal(self.username, self.password, url=self.coc_url + '/Provisioning/CDAConfig',
                                   check_browser=False, headless=self.headless)
            portal.show_all_configs(True)
            Log.info("Duplicate Config {}".format(config_to_duplicate))
            config_id = portal.duplicate_config_by_id(config_to_duplicate,
                                                      'ProTeTo_Duplicate_Config_{}'.
                                                      format(ReleaseSpotCheck.__get_name_string()))
            portal.show_all_configs(False)
            portal.close()
            if isinstance(config_id, ProtetoException):
                self.result_object.update_test_case_status(step_id, 'Fail')
                return ProtetoException("Error while duplicating template {}".format(config_to_duplicate))
            Log.info("Config Created")
            self.result_object.update_test_case_status(step_id, 'Pass')
            return config_id
        except Exception as err:
            if portal is not None:
                portal.close()
            self.result_object.update_test_case_status(step_id, 'Fail')
            self.result_object.update_test_case_exit_message(step_id,
                                                             'Exception while duplicating template. {}'.format(err))
            if ReleaseSpotCheck.classic_view_duplicate_config_no_of_tries >= 3:
                return ProtetoException('Exception while duplicating template. {}'.format(err))
            else:
                Log.info("Retrying to run classic_view_duplicate_config_thread: {}"
                         .format(ReleaseSpotCheck.classic_view_duplicate_config_no_of_tries))
                self.classic_view_duplicate_config_thread()

    def edit_config(self, config_dict):
        Log.step("Edit Config Test")
        main_config_edit['config_id'] = config_dict['config_id']
        main_config_edit['config_name'] = config_dict['config_name']
        portal = None
        step_id = self.result_object.add_test_case('ClassicView - Edit Config - Config Name: {}'.format(config_dict['config_name']))
        try:
            if not self.coc_url:
                portal = CdaPortal(self.username, self.password, environment=self.environment,
                                   check_browser=False, headless=self.headless)
            else:
                portal = CdaPortal(self.username, self.password, url=self.coc_url + '/Provisioning/CDAConfig',
                                   check_browser=False, headless=self.headless)
            response = portal.edit_config(main_config_edit)
            portal.close()
            if response == 1:
                self.result_object.update_test_case_status(step_id, 'Fail')
                return ProtetoException("Error while editing the config.")
            else:
                self.result_object.update_test_case_status(step_id, 'Pass')
                return 0
        except Exception as err:
            if portal is not None:
                portal.close()
            self.result_object.update_test_case_status(step_id, 'Fail')
            return ProtetoException("Exception while editing the config. {}".format(err))

    def dashboard_create_delete_config(self):
        Log.step("--create_delete_config_using_dashboard--")
        test_case = self.result_object.add_test_case("Dashboard - Create And Delete Config UI Test", overwrite=True)
        ReleaseSpotCheck.create_delete_config_using_dashboard_no_of_tries += 1
        try:
            dashboard = CdaDashboard(username=self.username, password=self.password,
                                     environment=self.environment, headless=False)
            config_name = "preteto_create_delete_dashboard" + "_" + ReleaseSpotCheck.__get_name_string()
            config_details = {'config_name': config_name}
            config_id = dashboard.create_config(config_details)
            Log.info("created config for delete using dashboard: {}".format(config_id))
            dashboard.delete_config_by_name(config_name)
            Log.info("Deleted config using dashboard: {}".format(config_id))
            self.result_object.update_test_case_status(test_case, "Pass")
            dashboard.close()
            return 0
        except Exception as err:
            dashboard.close()
            self.result_object.update_test_case_status(test_case, "Fail")
            Log.error("Exception while Create/Delete the config using dash board: {}".format(err))
            if ReleaseSpotCheck.create_delete_config_using_dashboard_no_of_tries >= 3:
                return ProtetoException("Exception while Create/Delete the config using dash board: {}".format(err))
            else:
                Log.info("Retrying to run create_delete_config_using_dashboard: {}"
                         .format(ReleaseSpotCheck.create_delete_config_using_dashboard_no_of_tries))
                self.dashboard_create_delete_config()

    def test_dashboard_duplicate_template(self):
        Log.step("--test_dashboard_duplicate_template--")
        new_config_name = dashboard_template_for_duplicate_test + ReleaseSpotCheck.__get_name_string()
        test_case = self.result_object.add_test_case("Dashboard - Duplicate Template Test - {}".format(new_config_name))
        dashboard = CdaDashboard(username=self.username, password=self.password, headless=self.headless)
        dashboard.show_all_configs()
        new_config_name = dashboard_template_for_duplicate_test + ReleaseSpotCheck.__get_name_string()
        response = dashboard.duplicate_config_by_name(dashboard_template_for_duplicate_test, new_config_name,
                                                      is_template=True)
        if isinstance(response, ProtetoException):
            self.result_object.update_test_case_status(test_case_id=test_case, status="Fail")
            Log.error("Dashboard- Duplicate Template Test failed {}".format(ProtetoException))
        else:
            self.result_object.update_test_case_status(test_case_id=test_case, status="Pass")

    def test_dashboard_duplicate_config(self):
        Log.step("--test_dashboard_duplicate_config--")
        new_config_name = dashboard_config_for_duplicate_test + ReleaseSpotCheck.__get_name_string()
        test_case = self.result_object.add_test_case("Dashboard - Duplicate Config Test - {}".format(new_config_name))
        dashboard = CdaDashboard(username=self.username, password=self.password, headless=self.headless)
        dashboard.show_all_configs()
        new_config_name = dashboard_config_for_duplicate_test + ReleaseSpotCheck.__get_name_string()
        response = dashboard.duplicate_config_by_name(dashboard_config_for_duplicate_test, new_config_name)
        if isinstance(response, ProtetoException):
            self.result_object.update_test_case_status(test_case_id=test_case, status="Fail")
            Log.error("Dashboard- Duplicate Template Test failed {}".format(ProtetoException))
        else:
            self.result_object.update_test_case_status(test_case_id=test_case, status="Pass")

    def test_dashboard_lease_config(self):
        Log.step("--test_dashboard_duplicate_template--")
        test_case = self.result_object.add_test_case("Dashboard - Lease Config - {}".format(controller_only_config_id))
        dashboard = CdaDashboard(username=self.username, password=self.password, headless=self.headless)
        dashboard.show_all_configs(enable=True)
        response = dashboard.lease_config(config_name="Controller Only - Shravan", config_id=controller_only_config_id)
        if response != 0:
            self.result_object.update_test_case_status(test_case_id=test_case, status="Fail")
            Log.error("Dashboard - Lease Config Test - {}: {}".format(controller_only_config_id, response))
        else:
            self.result_object.update_test_case_status(test_case_id=test_case, status="Pass")

    def test_dashboard_test_run(self):
        Log.step("--test_dashboard_test_run--")
        test_case = self.result_object.add_test_case("Dashboard - Test Run - {}".format(controller_only_config_id))
        dashboard = CdaDashboard(username=self.username, password=self.password, headless=self.headless)
        dashboard.show_all_configs(enable=True)
        response = dashboard.test_run(config_name="Controller Only - Shravan", config_id=controller_only_config_id)
        if response != 0:
            self.result_object.update_test_case_status(test_case_id=test_case, status="Fail")
            Log.error("Dashboard - Lease Config Test - {}: {}".format(controller_only_config_id, response))
        else:
            self.result_object.update_test_case_status(test_case_id=test_case, status="Pass")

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
    test_obj = ReleaseSpotCheck(username=input_data.username, password=input_data.password,
                                environment=input_data.environment, msteams_channel=input_data.msteams)
    fail_flag = False
    setup_status = test_obj.setup()
    if setup_status:
        fail_flag = True
        Log.fatal("Test Setup Failed")
    else:
        test_status = test_obj.test()
        if test_status:
            fail_flag = True
            Log.fatal("Test Failed")
    test_obj.teardown()
    if fail_flag:
        return ProtetoException("Spot Check Have Failed.")
    else:
        Log.info("Spot Check Passed")
        return 0


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description='Provide Admin Username and Password to do Spot Check in Production')
    parser.add_argument("--username", "-u", required=False, type=str,
                        help="The admin username to be used for Spot Check."
                             " If not provided we will use CDAViewer by default", default=None)
    parser.add_argument("--password", "-p", required=False, type=str,
                        help="The password of the account to be used for the test."
                             " If not provided we will use credentials of CDA Viewer.", default=None)
    parser.add_argument("--environment", "-e", type=str, required=False,
                        help="The environment against which the test has to be executed. By default we use Staging",
                        default='staging')
    parser.add_argument("--msteams", "-m", type=str, required=False,
                        help="The environment against which the test has to be executed. By default we use Staging",
                        default='proteto_testing')
    Log.info('------------------------------ Starting CDA Spot Check ------------------------------')
    if not main(parser.parse_args()):
        exit(0)
    else:
        exit(1)
    Log.info('---------------------------------------- Done ----------------------------------------')
