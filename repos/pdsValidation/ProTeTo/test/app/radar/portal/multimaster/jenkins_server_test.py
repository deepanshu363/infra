__copyright__ = "Copyright 2020, McAfee"
__author__ = "Mayank_Mishra@McAfee.com"

from lib.radar.portal.portal import RadarPortal
from test.app.radar.config.get_radar_cred import RadarCred
from time import sleep
from utils.logger import Log
import os

status_test_result = "\nServer Status Test: \n"
destroy_test_result = "\nServer Destroy Test: \n"


def get_jenkins_server_instance_status(portal_obj, product_xpath="//*[@id='Servers-product']/option"
                                                                 "[text()='ProTeTo-Test']"):
    global status_test_result
    ret_val = portal_obj.get_server_status(product_xpath)
    if isinstance(ret_val, str):
        status_test_result += "Test: get_server_status: Passed :: Jenkins-URL:- " + ret_val + " \n"
    if ret_val == 2:
        status_test_result += "Test: get_server_status: Failed :: Server status is Error\n"
    if ret_val == 5:
        status_test_result += "Test: get_server_status: Unknown :: Unable to get Server status, " \
                              "exited due to timeout \n"
    create_tests_execution_report(status_test_result)
    if isinstance(ret_val, str):
        return ret_val


def destroy_jenkins_server_instance(portal_obj, product_xpath="//*[@id='Servers-product']/option"
                                                              "[text()='ProTeTo-Test']"):
    global destroy_test_result
    ret_val = portal_obj.destroy_server(product_xpath)
    if ret_val == 0:
        destroy_test_result += "Test: destroy_server: Passed :: Server destroyed successfully\n"
    if ret_val == 2:
        destroy_test_result += "Test: destroy_server: Failed :: Unable to destroy server\n"
    if ret_val == 5:
        destroy_test_result += "Test: destroy_server: Unknown :: Server does not exist, nothing to destroy\n"
    create_tests_execution_report(destroy_test_result)
    return ret_val


def create_tests_execution_report(report_str):
    log_path = Log.get_log_path()
    log_path = os.path.join(log_path, "ProTeTo-UI-Test-Execution-Log")
    tests_execution_report_file = os.path.join(log_path, "tests_execution_report.log")
    with open(tests_execution_report_file, "a+") as json_file:
        json_file.write(report_str)


if __name__ == '__main__':
    # Get username and password, establish connection, open browser and enter credential
    username, password = RadarCred.get_cred()
    radarPortalObj = RadarPortal(username, password, headless=False)
    sleep(5)
    radarPortalObj.open_launchpad()
    strr = get_jenkins_server_instance_status(radarPortalObj)
    print("Returned: {0}".format(strr))
    print("Destroying server")
    destroy_jenkins_server_instance(radarPortalObj)

    radarPortalObj.logout()
    radarPortalObj.close()
