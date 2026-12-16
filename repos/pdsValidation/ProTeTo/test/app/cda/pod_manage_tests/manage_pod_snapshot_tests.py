"""
CDA POD Manage Snapshot Tests
"""
__copyright__ = "Copyright 2022, Trellix"
__author__ = "shravan.bommu@trellix.com"

import re
from time import sleep
from datetime import datetime
import argparse

from lib.cda.api.services import CdaApi
from lib.cda.portal.portal import CdaPortal
from utils.logger import Log
from utils.proteto_exception import ProtetoException
from lib.cda.api.objects.job_status import JobStatus
from utils.test_result import TestResults
from test.get_creds_cda_admin_db import get_cda_admin_and_db_read_only_creds

config_id = 59720


class CDAManagePodTests:
    """
    This Test script is used to test snapshot creation and deletion.
    """
    def __init__(self, environment=None):
        Log.info("---- CDAManagePodTests ----")
        self.test_result_obj = TestResults(test_suite_name='CDA ePortal POD Manage Tests')
        self.jms_admin_username, self.jms_admin_password = get_cda_admin_and_db_read_only_creds.get_jms_admin_cred()
        self.environment = environment if environment is not None else "staging"
        self.cda_api_obj = CdaApi(self.jms_admin_username, self.jms_admin_password, environment=self.environment)
        self.snapshot_name = "ProTeTo_Tests_" + CDAManagePodTests.__get_name_string()

    @staticmethod
    def __get_name_string():
        return '_'.join(re.sub(r'[-\s:.]+', '_', str(datetime.now())).split('_')[:-1])

    def run_test(self):
        wait_time = 300
        job_id, job_status = self.lease_config_and_wait_till_end()
        if job_status.status.lower() == 'completed':
            portal_obj = CdaPortal(username=self.jms_admin_username, password=self.jms_admin_password, headless=False)
            manage_obj = portal_obj.click_on_manage_link(config_id=config_id, job_id=job_id)
            manage_obj.open_pod_actions()
            manage_obj.reload_snapshots()
            response = manage_obj.view_snapshot('POSTPROVISION')
            self.response_validate("POSTPROVISION", response)
            response = manage_obj.view_snapshot('POSTDEPLOY')
            self.response_validate("POSTDEPLOY", response)
            response = manage_obj.create_snapshot(self.snapshot_name, include_memory=True)
            self.response_validate("Snapshot Create", response)
            sleep(wait_time)
            portal_obj.get_browser().refresh()
            manage_obj.reload_snapshots()
            response = manage_obj.revert_snapshot(self.snapshot_name)
            self.response_validate("Snapshot Revert", response)
            sleep(wait_time)
            portal_obj.get_browser().refresh()
            response = manage_obj.delete_snapshot(self.snapshot_name)
            self.response_validate("Snapshot Delete", response)
            sleep(wait_time)
            manage_obj.reload_snapshots()
            response = manage_obj.view_snapshot(self.snapshot_name)
            test_case = self.test_result_obj.add_test_case("View Deleted Snapshot ")
            if response == 0:
                self.test_result_obj.update_test_case_status(test_case, "Fail")
            else:
                self.test_result_obj.update_test_case_status(test_case, "Pass")
            portal_obj.close()
        else:
            self.test_result_obj.set_test_suite_status(status='')
            Log.info("Lease Job Failed, Config:{} jobid:{}".format(config_id, job_id))
            Log.info("Snapshot Tests Skipped...")

    def response_validate(self,test_case_name, response):
        """
        A Helper function to add test case and update tests result
        """
        test_case = self.test_result_obj.add_test_case(test_case_name)
        if response == 0:
            self.test_result_obj.update_test_case_status(test_case, "Pass")
        else:
            self.test_result_obj.update_test_case_status(test_case, "Fail")

    def lease_config_and_wait_till_end(self):
        """
        A helper function that can lease a config and wait till the job ends or reached a timeout
        Args:
        Returns:
            A lib.cda.api.services.objects.job_status.JobStatus object
            lease job id
            ProtetoException in case of error
        """
        Log.info("-- lease_config_and_wait_till_end() --")
        timeout = 7200
        input_dict = {'Config_Id': config_id, "Execute_Inputs": {"Type": "LEASE"}}
        Log.info("createPod Input : {}".format(input_dict))
        lease_response = self.cda_api_obj.create_pod(input_dict)
        if lease_response == 1 or not lease_response.get('status'):
            response_string = ''
            if isinstance(lease_response, dict) and 'response' in lease_response:
                response_string = lease_response.get('response')
            return ProtetoException("Error while leasing the config {0}. {1}".format(config_id, response_string))
        lease_response = lease_response.get('response')
        lease_job_id = lease_response.get('Content').get('JobGuid')
        Log.info("Lease JOB GUID: " + str(lease_job_id))
        Log.info("Lease Job Started for config {}".format(config_id))

        Log.info("Wait for the Lease job to Complete. Max wait period is {} hours.".format(round(timeout / 3600), 2))
        start_time = datetime.now()
        sleep_time = 360
        while True:
            job_status_response = self.cda_api_obj.get_job_status(lease_job_id)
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
            sleep_time -= 30
            if sleep_time < 60:
                sleep_time = 120
        Log.info("Lease Job Completed for config {}".format(config_id))
        return lease_job_id, job_status_response

    def teardown(self):
        Log.info("-- teardown() --")
        try:
            if self.cda_api_obj is not None:
                self.cda_api_obj.get_http_connection().close()
        except Exception as err:
            Log.error("Exception while closing the CDA POD Manage Tests. {}".format(err))


def main(input_data):
    Log.info('---------------------------------------- Main() ----------------------------------------')
    test_obj = CDAManagePodTests(environment=input_data.environment)
    test_obj.run_test()
    test_obj.test_result_obj.save_test_results(publish=True)
    if test_obj.test_result_obj.get_test_suite_status() == "Fail":
        return 1
    else:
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
