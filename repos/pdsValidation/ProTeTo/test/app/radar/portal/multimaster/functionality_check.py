__copyright__ = "Copyright 2020, McAfee"
__author__ = "Mayank_Mishra@McAfee.com"

from lib.radar.portal.portal import RadarPortal
from test.app.radar.config.get_radar_cred import RadarCred
from time import sleep
from utils.logger import Log
import os

global test_result


def test_radar_functionality():
    global test_result
    # Get username and password, establish connection, open browser and enter credential
    username, password = RadarCred.get_cred()
    radar_portal_obj = RadarPortal(username, password, headless=False)
    sleep(5)
    radar_portal_obj.logout()
    radar_portal_obj.close()
    test_result += "Test: Login/Logout functionality check=> Passed\n"
    create_tests_execution_report()


def create_tests_execution_report():
    log_path = Log.get_log_path()
    log_path = os.path.join(log_path, "ProTeTo-UI-Test-Execution-Log")
    tests_execution_report_file = os.path.join(log_path, "tests_execution_report.log")
    with open(tests_execution_report_file, "a+") as json_file:
        json_file.write(test_result)


if __name__ == '__main__':
    test_radar_functionality()
