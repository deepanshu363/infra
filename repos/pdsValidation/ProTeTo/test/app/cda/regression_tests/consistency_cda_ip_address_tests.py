"""
CDA Test Script to validate the consistency of IP address of the machines
"""
__copyright__ = "Copyright 2022, Trellix"
__author__ = "shravan.bommu@trellix.com"


import argparse

from lib.cda.api.services import CdaApi
from lib.cda.portal.portal import CdaPortal
from lib.cda.aasdk_api.services import AASDKApi
from test.app.cda.unit_tests.input_config.cda_portal_cda_viewer import CdaPortalCred
from utils.logger import Log
from utils.proteto_exception import ProtetoException
from utils.test_result import TestResults
from utils.cda_utils.eportal_api_utils import EportalApiUtils

create_pod_payload = {"Modify_Inputs": {
    "Machine_Changes": [
        {"Name": "W1019H2x64", "Action": "Add"}, {"Name": "W1019H2x86", "Action": "Add"},
        {"Name": "W1020H2X64", "Action": "Add"}, {"Name": "W1020H2X64", "Action": "Add"},
        {"Name": "W1020H1X64", "Action": "Add"}, {"Name": "W1020H1X64", "Action": "Add"},
        {"Name": "W1020H2X64", "Action": "Add"}, {"Name": "W1020H2X64", "Action": "Add"}

    ],
},
    "Execute_Inputs": {"Type": "LEASE"}
}
config_id = 23437


class TestIPConsistency:
    """
    This Test script is to validate the consistency of IP address of the machines with below API Calls
     - ePortal getConfig API
     - AASDK GetPodConfig API
     - ePortal UI Library parse the lease details
    """
    def __init__(self, environment):
        Log.info("---- Test IP Consistency ----")
        self.job_id = None
        self.pod_num = None
        self.test_result_obj = TestResults(test_suite_name='CDA Test IP Consistency')
        self.username, self.password = CdaPortalCred.get_cred()
        self.environment = environment if environment is not None else "staging"
        self.cda_api_obj = CdaApi(self.username, self.password, environment=self.environment)
        set_up_status = self.set_up()
        if isinstance(set_up_status, ProtetoException):
            Log.error("Test Failed")
        else:
            self.cda_obj = CdaPortal(username=self.username, password=self.password, check_browser=False, headless=False)
            self.run_test()

    def set_up(self):
        test_id = self.test_result_obj.add_test_case("Config {} POD Lease".format(config_id))
        job_status_response = EportalApiUtils.lease_config_and_wait_till_end(
            api_object=self.cda_api_obj,config_id=config_id, input_dict=create_pod_payload)
        if isinstance(job_status_response, ProtetoException):
            Log.error("Failed to Lease the config or complete the pod lease")
            Log.error(job_status_response)
            self.test_result_obj.update_test_case_status(test_id, "Fail")
            return ProtetoException("Failed to Lease the config or complete the pod leas")
        else:
            self.job_id = job_status_response.guid
            self.pod_num = job_status_response.pod_number
            self.test_result_obj.update_test_case_status(test_id, "Pass")
            Log.info("Job_id, pod_num: {} {}".format(self.job_id, self.pod_num))
            return True

    def run_test(self):
        test_status = None
        ip_data = dict()
        Log.step("----------------eportal_get_job_status---------")
        machines = self.eportal_get_job_status()
        Log.step("----------------aasdk_get_pod_config---------")
        aasdk_machines = self.aasdk_get_pod_config()
        test_id = self.test_result_obj.add_test_case("Compare getJobStatus and AASDK getPodConfig Response")
        for index, machine in enumerate(machines):
            machine_name = machine.get('name')
            ip = machine.get('ip')
            Log.info("CDA Machine: {}  IP: {}".format(machine_name, ip))
            ip_data.update({machine_name:ip})
            aasdk_ip = aasdk_machines[index].get('ip')
            Log.info("AASDK Machine: {}  IP: {}".format(machine_name, aasdk_ip))
            if ip == aasdk_ip:
                self.test_result_obj.update_test_case_status(test_id, "Pass")
                if test_status != "False":
                    test_status = "Pass"
            else:
                test_status = "Fail"
        Log.info("ip_data: {}".format(ip_data))
        Log.step("----------------get_lease_details_ui---------")
        response = self.get_lease_details_ui()
        Log.info(response)
        test_id = self.test_result_obj.add_test_case("Compare getJobStatus and UI Lease details")
        for line in response.splitlines():
            if "Servers" in line:
                break
            if "cda.bea.lab" in line:
                Log.info(line)
                machine_name = line.split('.', 1)[0]
                ip = ip_data.get(machine_name)
                if ip in str(line):
                    test_status = "Pass"
                else:
                    test_status = "Fail"
        self.test_result_obj.update_test_case_status(test_id, test_status)

    def eportal_get_job_status(self):
        Log.info("----------------eportal_get_job_status---------")
        response = self.cda_api_obj.get_job_status(guid = self.job_id)
        machines = response.get('response').get('Content').get('Pod_Config').get("machines")
        return machines

    def aasdk_get_pod_config(self):
        Log.info("----------------aasdk_get_pod_config---------")
        aasdk_obj = AASDKApi(pod_num=self.pod_num)
        response = aasdk_obj.get_pod_config()
        machines = response.get('response').get("machines")
        return machines

    def get_lease_details_ui(self):
        Log.info("----------------get_lease_details_ui---------")
        response = self.cda_obj.get_lease_details(config_id=config_id, pod_num=self.pod_num)
        self.cda_obj.close()
        return response

    def teardown(self):
        Log.info("-- teardown() --")
        try:
            if self.cda_api_obj is not None:
                self.cda_api_obj.get_http_connection().close()
        except Exception as err:
            Log.error("Exception while closing the CDA API Connection. {}".format(err))


def main(input_data):
    Log.info('---------------------------------------- Main() ----------------------------------------')
    test_obj = TestIPConsistency(environment=input_data.environment)
    test_obj.test_result_obj.save_test_results(publish=True)


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description='Provide Environment to run the Test')
    parser.add_argument("--environment", "-e", type=str, required=False,
                        help="The environment against which the test has to be executed. By default we use Staging",
                        default='Staging')
    if not main(parser.parse_args()):
        exit(0)
    else:
        exit(1)
    Log.info('---------------------------------------- Done ----------------------------------------')
