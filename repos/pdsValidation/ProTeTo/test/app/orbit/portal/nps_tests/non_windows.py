__copyright__ = "Copyright 2020, McAfee"
__author__ = "Srinivas_Tapas@McAfee.com"

from lib.radar.portal.portal import RadarPortal
from lib.orbit.portal.portal import OrbitPortal
from utils.test_result import TestResults
from utils.proteto_thread import ProtetoThread
from utils.proteto_exception import ProtetoException
from time import sleep
from test.app.radar.config.get_radar_cred import RadarCred
from test.app.orbit.config.orbit_portal_cred import OrbitPortalCred
from test.app.orbit.portal.nps_tests.nps_tests_config import radar_portal_non_windows_vars, \
    radar_portal_non_windows_xpaths, use_config_values, jenkins_portal_non_windows_vars, non_windows_builds
from utils.logger import Log

"""
Load Test: All Non-Windows
Login to radar
create a new Jenkins Server for the product, skip if already exists
Login to newly created Jenkins MM instance
Go to the job
Trigger builds in parallel to provision all the supported Non-Windows nodes
"""

test_obj = TestResults()


def execute_radar_login_test():
    try:
        test_case_id = test_obj.add_test_case("Execute Radar Login Test")
        test_obj.update_test_case_start_time(test_case_id)
        # Get username and password, establish connection and login through SSO
        username, password = RadarCred.get_cred()
        radar_portal_object = RadarPortal(username, password, headless=True)
        sleep(5)
        test_obj.update_test_case_status(test_case_id, "Pass")
        return radar_portal_object
    except Exception as err:
        Log.error("Error: {0}".format(err))
        test_obj.update_test_case_status(test_case_id, "Fail")


def execute_radar_mm_server_test(radar_portal_object):
    try:
        test_case_id = test_obj.add_test_case("Execute Radar MM Server Test")
        test_obj.update_test_case_start_time(test_case_id)

        # Open Launchpad, Check MM Server, if exists login to the server else create a server
        product_xpath_for_manage_server_form = radar_portal_non_windows_xpaths.get('product_xpath_for_manage_server_form')
        product_name_for_manage_server = radar_portal_non_windows_vars.get("product_for_mm_server")
        product_xpath = product_xpath_for_manage_server_form.format(product_name_for_manage_server)
        radar_portal_object.open_launchpad()
        mm_server_url = radar_portal_object.get_server_status(product_xpath=product_xpath)
        print(mm_server_url)
        if "Server does not exists" in mm_server_url:
            Log.debug("MM server for Product: {0} does not exists, creating a new one".
                      format(product_name_for_manage_server))
            template_name = radar_portal_non_windows_vars.get("template_name_for_mm_server")
            template_version = radar_portal_non_windows_vars.get("template_version_for_mm_server")
            vm_size = radar_portal_non_windows_vars.get("vm_size_for_mm_server")

            template_name_xpath = radar_portal_non_windows_xpaths.get('template_name_xpath_for_manage_server_form')
            template_version_xpath = radar_portal_non_windows_xpaths.get('template_version_xpath_for_manage_server_form')
            vm_size_xpath = radar_portal_non_windows_xpaths.get('vm_size_xpath_for_manage_server_form')

            mm_server_template_name = template_name_xpath.format(template_name)
            mm_server_template_version = template_version_xpath.format(template_version)
            mm_server_vm_size = vm_size_xpath.format(vm_size)

            if use_config_values:
                Log.debug("use_config_values is set to True, creating server with provided values")
                mm_server_url = radar_portal_object.manage_server(product_xpath=product_xpath,
                                                                  template_name_xpath=mm_server_template_name,
                                                                  template_version_xpath=mm_server_template_version,
                                                                  vm_size_xpath=mm_server_vm_size, submit=True)
            # Not passing Template Name and Template Version, it will create with the default values where template
            # name is OrbitMasterLegacy and Template Version is latest released version
            else:
                Log.debug("use_config_values is set to False, creating server with default values")
                mm_server_url = radar_portal_object.manage_server(product_xpath=product_xpath, submit=True)

        test_obj.update_test_case_status(test_case_id, "Pass")
        return mm_server_url, radar_portal_object
    except Exception as err:
        Log.error("Error: {0}".format(err))
        test_obj.update_test_case_status(test_case_id, "Fail")


def execute_orbit_login_test(jenkins_server_url):
    # Login to Jenkins MM Server
    test_case_id = test_obj.add_test_case("Execute Orbit Portal Login Test")
    test_obj.update_test_case_start_time(test_case_id)
    try:
        username, password = OrbitPortalCred.get_cred()
        orbit_portal_object = OrbitPortal(username, password, headless=True, jenkins_url=jenkins_server_url)
        sleep(10)
        test_obj.update_test_case_status(test_case_id, "Pass")
        return orbit_portal_object
    except Exception as err:
        Log.error("Error: {0}".format(err))
        test_obj.update_test_case_status(test_case_id, "Fail")


def execute_build_trigger_test(orbit_portal_object):
    test_case_id = test_obj.add_test_case("Execute Build Trigger Test")
    test_obj.update_test_case_start_time(test_case_id)
    try:
        jenkins_project_name = jenkins_portal_non_windows_vars.get("jenkins_product_name")
        jenkins_component_name = jenkins_portal_non_windows_vars.get("jenkins_component_name")
        jenkins_job_name = jenkins_portal_non_windows_vars.get("jenkins_job_name")
        orbit_portal_object.manage_jenkins_job(project=jenkins_project_name, component=jenkins_component_name,
                                               job=jenkins_job_name)

        orbit_portal_object.trigger_build()
        test_obj.update_test_case_status(test_case_id, "Pass")
    except Exception as err:
        Log.error("Error: {0}".format(err))
        test_obj.update_test_case_status(test_case_id, "Fail")


def execute_threaded_build_trigger_test(jenkins_server_url):
    thread_list = []
    for i in range(non_windows_builds):
        thread = ProtetoThread(target=execute_jenkins_portal_tests, name="jenkins_build_trigger_thread_" + str(i),
                               args=(jenkins_server_url,))

        thread_list.append(thread)
        thread.start()
        sleep(5)
    Log.debug("Trigger builds using Threads Started")

    Log.debug("Waiting for all build triggers to be completed")
    for thread in thread_list:
        return_value = thread.join()
        if isinstance(return_value, ProtetoException):
            Log.error("Thread {0} failed with error: {1}".format(thread.getName(), return_value))


def execute_radar_portal_tests():
    radar_obj = execute_radar_login_test()
    mm_server_url = execute_radar_mm_server_test(radar_portal_object=radar_obj)
    return mm_server_url[0]


def execute_jenkins_portal_tests(jenkins_server_url):
    orbit_portal_obj = execute_orbit_login_test(jenkins_server_url=jenkins_server_url)
    execute_build_trigger_test(orbit_portal_object=orbit_portal_obj)
    orbit_portal_obj.close()


def non_windows_main():

    # Create Test Result Object
    test_obj.set_test_suite_name("Load Test with all Non-Windows nodes")
    test_obj.set_test_suite_id(4003001)
    assert test_obj.get_test_suite_name() == "Load Test with all Non-Windows nodes"
    test_obj.set_test_suite_status("Pass")
    assert test_obj.get_test_suite_status() == "Pass"

    # Call Tests
    server_url = execute_radar_portal_tests()
    execute_jenkins_portal_tests(jenkins_server_url=server_url)

    # Save Test Results
    test_obj.set_test_suite_exit_message("Tests Execution Successful")
    test_obj.save_test_results(publish=False)


if __name__ == '__main__':
    non_windows_main()
