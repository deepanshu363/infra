__copyright__ = "Copyright 2020, McAfee"
__author__ = "balu_thomas@mcafee.com, Shravan_bommu@mcafee.com"

import unittest
from datetime import datetime
from time import sleep
from lib.cda.portal.portal import CdaPortal
from lib.cda.api.services import CdaApi
from utils.proteto_exception import ProtetoException
from utils.logger import Log
from test.app.cda.unit_tests.input_config.cda_portal_cda_viewer import CdaPortalCred

class CDASampleTestCase(unittest.TestCase):
    """
    This test case can be use it for any test.
    modify self.config_name for your requirement
    """

    def setUP(self):
        self.username, self.password = CdaPortalCred.get_cred()
        self.config_input = {'config_name': "Proteto-Release-Config-Tests"}
        self.config_name = self.config_input.get("config_name")
        self.lease_config_input = {"Config_Id": "", "Execute_Inputs": {"Type": "LEASE"}}
        self.cda_api_obj = CdaApi(self.username, self.password)

    def test_cda(self):
        self.create_lease_config_for_test()
        self.wait_for_job_to_complete()
        self.free_lease()
        self.delete_config_using_ui()

    def free_lease(self):
        Log.info("-- free_pod() --")
        try:
            free_response = self.cda_api_obj.free_lease(self.lease_job_id)
            if free_response == 1 or not free_response['status']:
                response_string = ''
                if isinstance(free_response, dict) and 'response' in free_response:
                    response_string = free_response['response']
                return ProtetoException("Error while freeing the POD of Config {0}. {1}".format(self.config_name,
                                                                                                response_string))
            return 0
        except Exception as err:
            return ProtetoException("Exception while Freeing the POD. {}".format(err))

    def wait_for_job_to_complete(self):
        Log.info("-- get_job_status() --")
        try:
            Log.info("Wait for the Lease job to Complete. Max wait period is 2 hours.")
            sleep(5)
            start_time = datetime.now()
            while True:
                job_status_response = self.cda_api_obj.get_job_status(self.lease_job_id)
                response_string = ''
                if isinstance(job_status_response, dict) and 'response' in job_status_response:
                    response_string = job_status_response.get('response')
                if job_status_response == 1 or not job_status_response.get('status'):
                    return ProtetoException("Error while checking job status. {}".format(response_string))
                job_status_response = job_status_response.get('response')
                job_status = job_status_response.get('Content').get('Job_Status')
                pod_number = job_status_response.get('Content').get('Pod_Number')
                if job_status.lower() == 'completed_with_error':
                    return ProtetoException("The lease job failed with error. {}".format(response_string))
                if job_status.lower() == 'completed':
                    break
                if (datetime.now() - start_time).total_seconds() > 10800:
                    return ProtetoException("Timeout while waiting for the job to complete.")
                sleep(300)
            Log.info("Lease Job Completed for config {}".format(self.config_name))
            return job_status, pod_number
        except Exception as err:
            return ProtetoException("Error while getting the job status. {}".format(err))

    def create_lease_config_for_test(self):
        Log.info("-- create_config_for_test() --")
        portal = None
        self.base_config_name = self.config_input.get("config_name")
        try:
            portal = CdaPortal(self.username, self.password, check_browser=False)
            portal.get_browser().refresh()
            Log.info("Create Config {}".format(self.base_config_name))
            self.config_id = portal.create_config(self.config_input)
            Log.info("Create config response: {}".format(self.config_id))
            portal.close()
            if self.config_id == 1:
                Log.error("Error while creating config for {}".format(self.config_input))
                exit(1)
            Log.info("Config Created")
            lease_config_input = self.lease_config_input.update({"Config_Id": self.config_id})
            lease_response = self.cda_api_obj.create_pod(lease_config_input)
            Log.info("Lease response: {}".format(lease_response))
            if not lease_response.get('status'):
                Log.error("Error while leasing the config")
                Log.error(lease_response.get('response'))
                exit(1)

            create_response = lease_response.get('response')
            self.lease_job_id = create_response.get('Content').get('JobGuid')
            Log.info("Lease JOB ID: " + str(self.lease_job_id))

        except Exception as err:
            if portal is not None:
                portal.close()
            Log.error("Error while creating config for {}".format(self.config_input))
            exit(1)

    def delete_config_using_ui(self):
        Log.info("delete_config_using_ui")
        cda_portal_obj = CdaPortal(username=self.username, password=self.password, check_browser=False)
        cda_portal_obj.get_browser().refresh()
        config_name = cda_portal_obj.filter_config_id(self.config_id)
        if config_name == 1:
            Log.error("Error while filtering the config")
            return 1
        Log.info("Config to be deleted: " + str(config_name))
        cda_portal_obj.get_browser().refresh()
        delete_response = cda_portal_obj.delete_config_by_name(config_name)
        Log.info("delete_response {}".format(delete_response))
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


if __name__ == '__main__':
    unittest.main()
