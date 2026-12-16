__copyright__ = 'Copyright 2020, McAfee'
__author__ = 'Shravan_bommu@mcafee.com'

import unittest
from time import sleep

from test.app.cda.regression_tests.config import *
from test.app.cda.sanity_tests.input_config.cda_portal_cda_viewer import CdaPortalCred
from utils.logger import Log
from utils.test_result import TestResults
from utils.proteto_thread import ProtetoThread
from utils.cda_utils.eportal_api_utils import EportalApiUtils
from lib.cda.api.services import CdaApi
from lib.cda.portal.portal import CdaPortal
from utils.proteto_exception import ProtetoException


class ImagePromotionTest(unittest.TestCase):
    """
    This class can use for Image Promotion Tests
    """

    def setUp(self):
        Log.info("Image Promotion Test Set Up")
        self.result_object = TestResults(test_suite_name='CDA - Image Promotion Test')
        setup_step_id = self.result_object.add_test_case('setup')
        self.setup_status = None
        try:
            self.username, self.password = CdaPortalCred.get_cred()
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
        fail_flag = False
        try:
            Log.info("Start Creating and Leasing the Configs")
            thread_list = []
            self.config_id = self.create_base_config_for_test()
            Log.info("Config ID: {}".format(self.config_id))
            self.config_name = create_config_input.get("config_name")
            self.test_status = True
            if isinstance(self.config_id, ProtetoException):
                Log.info("Failed to create config")
                return
            count = 0
            test_step_ids = {}
            for test_name, lease_input in tests_to_perform.items():
                count += 1
                Log.info("Test {} Started".format(test_name))
                step_id = self.result_object.add_test_case('Test {}'.format(test_name))
                test_step_ids.update({test_name: step_id})
                thread = ProtetoThread(target=EportalApiUtils.lease_config_and_wait_till_end, name=test_name,
                                       args=(self.api_object, self.config_id, lease_input, 21600))
                thread_list.append(thread)
                thread.start()
                sleep(interval_api_call)

            Log.info("Create/Lease Threads Started")

            for thread in thread_list:
                job_status_response = thread.join()
                step_id = test_step_ids.get(thread.getName())
                if isinstance(job_status_response, ProtetoException):
                    self.result_object.update_test_case_status(step_id, "Fail")
                    self.result_object.update_test_case_exit_message(step_id,
                                                                     "Error while checking lease or job status")
                    fail_flag = True
                    Log.error("Thread {0} failed with error: {1}".format(thread.getName(), job_status_response))
                else:
                    job_status = job_status_response.status
                    if job_status.lower() == "completed_with_error":
                        fail_flag = True
                        self.test_status = False
                        self.result_object.update_test_case_status(step_id, "Fail")
                    elif job_status.lower() == "completed":
                        self.result_object.update_test_case_status(step_id, "Pass")
                    self.result_object.update_test_case_exit_message(step_id, job_status)

            if self.test_status:
                Log.info("Start Freeing the PODs")
                self.delete_config_using_ui(str(self.config_id))

            Log.info("Deletion of Config {} Completed.".format(self.config_id))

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

    def create_base_config_for_test(self):
        Log.info("-- create_base_config_for_test() --")
        portal = None
        self.base_config_name = create_config_input.get("config_name")
        step_id = self.result_object.add_test_case('Create Base config {}'.format(self.base_config_name))
        try:
            portal = CdaPortal(self.username, self.password, check_browser=False, headless=True)
            portal.get_browser().refresh()
            Log.info("Create Config {}".format(self.base_config_name))
            config_id = portal.create_config(create_config_input)
            portal.close()
            if config_id == 1:
                self.result_object.update_test_case_status(step_id, 'Fail')
                self.result_object.update_test_case_exit_message(step_id,
                                                                 "Error while creating config for {}".
                                                                 format(self.base_config_name))
                return ProtetoException("Error while creating base config for {}".format(self.base_config_name))
            Log.info("Config Created")
            self.result_object.update_test_case_status(step_id, 'Pass')
            return config_id
        except Exception as err:
            if portal is not None:
                portal.close()
            self.result_object.update_test_case_status(step_id, 'Fail')
            self.result_object.update_test_case_exit_message(step_id,
                                                             'Error while creating base config. {}'.format(err))
            return ProtetoException('Error while creating base config. {}'.format(err))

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
        test_case = self.result_object.add_test_case("Test Delete Config {} using UI".format(config))
        cda_portal_obj = CdaPortal(username=self.username, password=self.password, check_browser=False, headless=True)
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
