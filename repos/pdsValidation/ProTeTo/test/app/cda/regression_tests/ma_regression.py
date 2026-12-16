__copyright__ = "Copyright 2021, McAfee"
__author__ = "shravan_bommu@mcafee.com"

from time import sleep
from copy import deepcopy
import argparse

from test.app.cda.unit_tests.input_config.cda_portal_cda_viewer import CdaPortalCred
from lib.cda.api.services import CdaApi
from utils.logger import Log
from utils.proteto_exception import ProtetoException
from utils.proteto_thread import ProtetoThread
from utils.test_result import TestResults
from lib.cda.bls.services import BLSApi
from utils.cda_utils.eportal_api_utils import EportalApiUtils


CONFIG_ID = '54272'

INPUT_DICT = {"Modify_Inputs": {
    "Product_Changes": [
        {
            "Product_Name": "MA",
            "Product_To_Version": "",
            "Action": "Update",
            "Artifact_Required": {
                    "Package: EPOAGENT3000": "false",
                    "Package: EPOAGENT3700MACX": "false",
                    "Package: EPOAGENT3700LYNX": "false",
                    "Package: EPOAGENT4600MLOS": "false"
                                }
        }
    ],
},
    "Execute_Inputs": {"Type": "AUTOMATION", "Test_Name": "Interop internal: CDA sanity test"}
}

MA_PACKAGES = ["EPOAGENT3000", "EPOAGENT3700LYNX", "EPOAGENT3700MACX", "EPOAGENT4600MLOS"]

"""
A test script to lease a pods with latest three MA builds.
"""


class MARegression:

    def __init__(self, input_data):
        Log.info("-- MARegression --")
        self.username, self.password = CdaPortalCred.get_cred()
        self.result_obj = TestResults("MA Regression")
        self.cda_api_obj = CdaApi(username=self.username, password=self.password, environment=input_data.environment)

    def get_latest_builds(self, num):
        Log.step("-- get_latest_builds --")
        create_pod_input_list = []
        bls_api_object = BLSApi()
        response = bls_api_object.get_builds(project_name="MA", num=num)
        response = response["response"] if response['status_code'] == 200 else ProtetoException("Get Builds failed")
        Log.info("Get Builds Response: {}".format(response))
        if not isinstance(response, ProtetoException):
            for index, build in enumerate(response):
                out = self.get_pay_load(build)
                Log.info("get_pay_load response: {}".format(out))
                create_pod_input_list.insert(index, out)
            for index, input_dict in enumerate(create_pod_input_list):
                Log.info("Create POD Input Dict {} : {}".format(index, input_dict))
            return create_pod_input_list
        else:
            return response

    @staticmethod
    def get_pay_load(build):
        Log.info("-- get_pay_load --")
        pay_load = deepcopy(INPUT_DICT)
        for package in MA_PACKAGES:
            if "AIDp_" + package in build.keys():
                pay_load["Modify_Inputs"]["Product_Changes"][0]["Artifact_Required"].update(
                    {"Package: {}".format(package): "true"})

        pay_load["Modify_Inputs"]["Product_Changes"][0]["Product_To_Version"] = build["Version"]
        return pay_load

    def test(self, create_pod_input_list):
        thread_list = []
        test_step_ids = {}
        fail_flag = False
        for index, payload in enumerate(create_pod_input_list):
            version = payload['Modify_Inputs']['Product_Changes'][0]['Product_To_Version']
            Log.info("Index: {}, Version: {} ".format(index, version))
            test_case = self.result_obj.add_test_case("Lease with {}".format(version))
            test_name = "Lease with {}".format(version)
            test_step_ids.update({test_name: test_case})
            lease_thread = ProtetoThread(target=EportalApiUtils.lease_config_and_wait_till_end,
                                         name=test_name,
                                         args=(self.cda_api_obj, CONFIG_ID, payload, 21600))
            thread_list.append(lease_thread)
            lease_thread.start()
            sleep(2)

        for thread in thread_list:
            job_status_response = thread.join()
            step_id = test_step_ids.get(thread.getName())
            Log.info("{} Response: {}".format(step_id, job_status_response))
            if isinstance(job_status_response, ProtetoException):
                self.result_obj.update_test_case_status(step_id, "Fail")
                self.result_obj.update_test_case_exit_message(step_id,
                                                              "Error while checking lease or job status")
                fail_flag = True
                Log.error("Thread {0} failed with error: {1}".format(thread.getName(), job_status_response))
            else:
                job_status = job_status_response.status
                if job_status.lower() == "completed_with_error":
                    fail_flag = True

                    self.result_obj.update_test_case_status(step_id, "Fail")
                elif job_status.lower() == "completed":
                    self.result_obj.update_test_case_status(step_id, "Pass")
                self.result_obj.update_test_case_exit_message(step_id, job_status)
        if fail_flag:
            self.result_obj.set_test_suite_status('Fail')
            self.result_obj.save_test_results(publish=True)
            return ProtetoException("Test Failed")
        else:
            self.result_obj.set_test_suite_status('Pass')
            self.result_obj.save_test_results(publish=True)
            return 0

    def tear_down(self):
        Log.info("-- tear_down() --")
        try:
            if self.cda_api_obj is not None:
                self.cda_api_obj.get_http_connection().close()
        except Exception as err:
            Log.error("Exception while closing the CDA API Connection. {}".format(err))


def main(input_data):
    test_obj = MARegression(input_data)
    out = test_obj.get_latest_builds(num=2)
    fail_flag = False
    if isinstance(out, ProtetoException):
        Log.error("Failed to get the latest builds of MA")
        return 0

    test_status = test_obj.test(out)
    if isinstance(test_status, ProtetoException):
        fail_flag = True
        Log.fatal("Test Failed")
    test_obj.tear_down()
    if fail_flag:
        return ProtetoException("MA Regression  Have Failed.")
    else:
        Log.info("MA Regression Passed")
        return 0


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description='Provide Environment to run Test')
    parser.add_argument("--environment", "-e", type=str, required=False,
                        help="The environment against which the test has to be executed. By default we use Staging",
                        default='Staging')
    Log.info('------------------------------ Starting  MA Regression ------------------------------')

    if not main(parser.parse_args()):
        exit(0)
    else:
        exit(1)
    Log.info('---------------------------------------- Done ----------------------------------------')
