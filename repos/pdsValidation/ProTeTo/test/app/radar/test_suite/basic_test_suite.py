__copyright__ = "Copyright 2020, McAfee"
__author__ = "Mayank_Mishra@McAfee.com"

from test.app.radar.config.get_radar_cred import RadarCred
from test.app.orbit.config.orbit_portal_cred import OrbitPortalCred

from lib.orbit.portal.portal import OrbitPortal
from lib.radar.api.services import RadarApi
from lib.radar.portal.portal import RadarPortal
from utils.proteto_exception import ProtetoException
from test.app.orbit.api_test import get_build_specific_details
from utils.json_operation import JsonOperation
from utils.logger import Log
import os

from test.app.radar.portal.multimaster.functionality_check import test_radar_functionality
from test.app.radar.test_suite.config import jenkins_server_url, radar_server_url, existing_product_xpath, \
    existing_product_new_short_name, existing_product_new_long_name, email, existing_product_xpath_for_component, \
    existing_component_xpath_for_component, existing_component_new_short_name, existing_component_new_long_name, \
    existing_product_xpath_for_job, existing_component_xpath_for_job, existing_job_xpath, existing_job_new_name, \
    create_new_product, create_new_component, create_new_job, product_xpath_for_manage_component_version, \
    component_xpath_for_manage_component_version, component_version_xpath_for_manage_component_version, \
    product_name, component_name, component_version, submit_product_changes, submit_component_version_changes, \
    submit_job_changes, new_product_long_name, new_product_short_name, new_component_long_name, \
    new_component_short_name, new_job_name, new_job_scm_repo_url, new_job_jenkins_file_path, new_job_scm_branch, \
    new_product_input_email, submit_component_changes, job_xpath_for_triggering_build_from_radar, \
    product_name_for_radar_build_trigger, radar_build_trigger_name, jenkins_job_path_to_validate_radar_build_trigger
from time import sleep

global project_name, radar_component_name, radar_component_version, job_name, job_path
dir_path = os.path.dirname(os.path.realpath(__file__))
test_result = "------------------------------------------ Radar Basic Suite Execution -------------------------------" \
              "----------- \n\n\n"


# This is the basic test suite for Radar Testing. This includes :->
# 1.  Test Radar Login Logout Functionality
# 2.  Create Product -> Component -> Job from Radar UI
# 3.  Once Job is created trigger build from Jenkins UI and wait for the build to complete
# 4.  Once build is completed check the build status in radar
# 5.  Go back to launchpad again and set the next build number
# 6.  Trigger build again in orbit (Radar MultiMaster==> Using Build Now button)
# 7.  Come back to radar again and check the status of the build
# 8.  Set the Build Trigger to trigger a downstream job
# 9.  Update the Build Milestone and fetch the status using API
# 10. Check whether the downstream job is trigger or not

def radar_portal_login(environment="staging"):
    # Get username and password, establish connection, open browser and enter credential
    username, password = RadarCred.get_cred()
    radar_obj = RadarPortal(username, password, environment=environment, headless=False)
    sleep(5)
    return radar_obj


def execute_basic_test_1():
    global test_result
    Log.info("Executing Basic Test- 1 ==================================================>")
    test_result += 'Test Radar Login Logout Functionality  ===================================> \n'
    radar_portal_obj = radar_portal_login()
    radar_portal_obj.logout()
    radar_portal_obj.close()
    create_tests_execution_report()
    test_result += "Test: Login/Logout functionality check=> Passed\n"


def execute_basic_test_2(radar_portal_obj):
    # Open Launchpad
    Log.info("Executing Basic Test- 2 ==================================================>")
    global project_name, radar_component_name, radar_component_version, job_name, test_result
    test_result = 'Create Product -> Component -> Job from Radar UI ===================================> \n'
    radar_portal_obj.open_launchpad()
    # Create/Update Product
    if create_new_product:
        ret_val = radar_portal_obj.manage_product(product_long_name=new_product_long_name,
                                                  product_short_name=new_product_short_name,
                                                  input_email=new_product_input_email, create_new_product=True,
                                                  submit=submit_product_changes)
        project_name = "new_product_short_name"
    else:
        ret_val = radar_portal_obj.manage_product(product_xpath=existing_product_xpath.format(product_name),
                                                  product_long_name=existing_product_new_long_name,
                                                  product_short_name=existing_product_new_short_name,
                                                  input_email=email, update_product=True, submit=submit_product_changes)
        project_name = existing_product_new_short_name

    # Create/Update Component
    if create_new_component:
        ret_val = radar_portal_obj.manage_component(product_xpath=
                                                    existing_product_xpath_for_component.format(project_name),
                                                    component_long_name=new_component_long_name,
                                                    component_short_name=new_component_short_name,
                                                    create_new_component=True, submit=submit_component_changes)
        radar_component_name = "new_component_short_name"
    else:
        ret_val = radar_portal_obj.manage_component(product_xpath=
                                                    existing_product_xpath_for_component.format(project_name),
                                                    component_xpath=
                                                    existing_component_xpath_for_component.format(component_name),
                                                    component_long_name=existing_component_new_long_name,
                                                    component_short_name=existing_component_new_short_name,
                                                    update_component=True, submit=submit_component_changes)
        radar_component_name = existing_component_new_short_name

    # Create/Update Job
    if create_new_job:
        ret_val = radar_portal_obj.manage_job(product_xpath=
                                              existing_product_xpath_for_component.format(project_name),
                                              component_xpath=
                                              existing_component_xpath_for_component.format(radar_component_name),
                                              job_name=new_job_name, repository_url=new_job_scm_repo_url,
                                              jenkins_file_path=new_job_jenkins_file_path,
                                              branch=new_job_scm_branch, create_new_job=True,
                                              submit=submit_job_changes)
        job_name = "new_job_name"
    else:
        ret_val = radar_portal_obj.manage_job(product_xpath=existing_product_xpath_for_job.format(project_name),
                                              component_xpath=
                                              existing_component_xpath_for_job.format(radar_component_name),
                                              job_xpath=existing_job_xpath, job_name=existing_job_new_name,
                                              update_job=True, submit=submit_job_changes)
        job_name = existing_job_new_name
    test_result += 'Test: Radar Launchpad Manage Product, Component, Job Form=> Passed\n'
    create_tests_execution_report()


def execute_basic_test_3():
    Log.info("Executing Basic Test- 3 ==================================================>")
    global project_name, radar_component_name, radar_component_version, job_name, job_path, test_result
    test_result = 'Trigger Build from Jenkins UI ===================================> \n'
    job_path = 'McAfee/Corporate_Products/' + project_name + '/NA/' + radar_component_name + '/' + job_name
    # Login to the Jenkins Portal
    username, password = OrbitPortalCred.get_cred()
    orbit_portal_object = OrbitPortal(username, password, headless=False, jenkins_url=jenkins_server_url)
    sleep(3)

    # Go to the job folder for managing job
    orbit_portal_object.manage_jenkins_job(project=project_name, component=radar_component_name, job=job_name)
    sleep(2)

    # Trigger build
    orbit_portal_object.trigger_build()

    # Get the orbit build number, wait if the build is still going on
    orbit_build_number = get_build_specific_details(server_url=jenkins_server_url, job_name=job_path)
    Log.debug("Basic Test 3: Orbit Build Number of the triggered build is: {}".format(orbit_build_number))

    # Logout from the portal and close the browser window
    orbit_portal_object.logout()
    orbit_portal_object.close()
    test_result += 'Test: Trigger Build from Jenkins=> Passed\n'
    create_tests_execution_report()
    return orbit_build_number


def execute_basic_test_4(radar_portal_obj, expected_build_number):
    # Get latest build status and details from Radar
    Log.info("Executing Basic Test- 4 ==================================================>")
    global test_result
    test_result = 'Check Build Status from Radar ===================================> \n'
    build_details = radar_portal_obj.get_latest_build_details(product_name=project_name,
                                                              component_name=radar_component_name,
                                                              component_version=component_version)
    build_milestone = build_details.get('build_milestone')
    orbit_build_number = build_details.get('build_number')
    if orbit_build_number != expected_build_number:
        return ProtetoException("Basic Test 4: Expected and Actual build number doesn't match")
    if build_milestone.count('BUILD PASSED') == 1:
        Log.debug("Expected Build Milestone Found: {}".format(build_milestone))
    else:
        Log.critical("Not an expected record found, build milestone is: {}".format(build_milestone))
        return ProtetoException("Basic Test 4: Expected build milestone not found")
    test_result += 'Test: Validate build status and build number=> Passed\n'
    create_tests_execution_report()


def execute_basic_test_5(radar_portal_obj, last_build_number):
    # Set the next build number
    Log.info("Executing Basic Test- 5 ==================================================>")
    global test_result
    test_result = 'Manage Component Version and set next build number ===================================> \n'
    build_number = last_build_number.split('.')[0]
    Log.debug("Current Build Number is: {}".format(build_number))
    next_build_number = int(build_number) + 3
    radar_portal_obj.manage_component_version(product_xpath=
                                              product_xpath_for_manage_component_version.format(project_name),
                                              component_xpath=
                                              component_xpath_for_manage_component_version.format(radar_component_name),
                                              component_version_xpath=
                                              component_version_xpath_for_manage_component_version.format
                                              (component_version),
                                              next_build_number=next_build_number,
                                              submit=submit_component_version_changes)
    Log.debug("Next Build Number is set to: {}".format(next_build_number))
    test_result += 'Test: Manage Component Version=> Passed\n'
    create_tests_execution_report()
    return str(next_build_number)


def execute_basic_test_6(radar_portal_obj, expected_build_number):
    Log.info("Executing Basic Test- 6 ==================================================>")
    global test_result
    test_result = 'Trigger build from Radar, fetch build details from jenkins ===================================> \n'
    radar_portal_obj.trigger_build_from_radar(product_name=project_name, component_name=radar_component_name,
                                              component_version=component_version,
                                              job_xpath=job_xpath_for_triggering_build_from_radar)

    # Get the orbit build number, wait if the build is still going on
    orbit_build_number = get_build_specific_details(server_url=jenkins_server_url, job_name=job_path)
    build_number = orbit_build_number.split('.')[0]
    if expected_build_number != build_number:
        return ProtetoException("Basic Test 6: Expected and Current build number doesn't match")
    else:
        Log.debug("Basic Test 6: Expected and Current build number matched")
    test_result += 'Test: Validate Build Now Button in Radar=> Passed\n'
    create_tests_execution_report()
    return build_number


def execute_basic_test_7(radar_portal_obj, expected_build_number):
    Log.info("Executing Basic Test- 7 ==================================================>")
    global test_result
    test_result = 'Validate Build Triggered from Radar ===================================> \n'
    build_details = radar_portal_obj.get_latest_build_details(product_name=project_name,
                                                              component_name=radar_component_name,
                                                              component_version=component_version)

    orbit_build_number = build_details.get('build_number')
    build_record_id = build_details.get('build_record_id')
    if expected_build_number != orbit_build_number:
        return ProtetoException("Basic Test 7: Expected and Current build number doesn't match")
    else:
        Log.debug("Basic Test 7: Expected and Current build number matched and Build Record ID is: {}"
                  .format(build_record_id))
    test_result += 'Test: Validate Build in Radar=> Passed\n'
    create_tests_execution_report()
    return build_record_id


def execute_basic_test_8(radar_portal_obj):
    Log.info("Executing Basic Test- 8 ==================================================>")
    global test_result
    test_result = 'Create Build Trigger in Radar ===================================> \n'
    radar_portal_obj.set_build_triggers(product_name=product_name_for_radar_build_trigger,
                                        build_trigger_name=radar_build_trigger_name)
    test_result += 'Test: Create build trigger=> Passed\n'
    create_tests_execution_report()


def execute_basic_test_9(buildrecordid_to_fetch_build_record):
    Log.info("Executing Basic Test- 9 ==================================================>")
    global test_result
    test_result = 'Update and Fetch Build Milestone details using Radar API ===================================> \n'
    username, password = RadarCred.get_cred()
    radar_api_portal_obj = RadarApi(username, password)
    # Update Build Record using post api for a provided buildRecordID (ID provided in JSON file)
    build_milestone_update_json = dir_path + '\\request_json\\post_build_milestone.json'
    post_build_milestone_response = radar_api_portal_obj.post_build_milestone(build_milestone_update_json)
    # Log.info Response(s)
    Log.debug(post_build_milestone_response['status_code'])

    # Fetch the milestone of the build
    build_record = radar_api_portal_obj.get_build_record(buildrecordid_to_fetch_build_record)
    Log.debug('Build Record for BuildRecordID: {}'.format(buildrecordid_to_fetch_build_record))
    # Parse response JSON and get the BuildMilestone value
    milestone = build_record['response'].get('BuildMilestone')
    if milestone.count('SMOKE-TEST: IN-PROGRESS') > 0:
        Log.debug("Basic Test 9: Got the expected milestone: {}".format(milestone))
        test_result += 'Test: Build Milestone Update=> Passed\n'
        create_tests_execution_report()
    else:
        test_result += 'Test: Build Milestone Update=> Failed\n'
        create_tests_execution_report()
        return ProtetoException("Basic Test 9: Milestone value does not matched ")


def execute_basic_test_10():
    Log.info("Executing Basic Test- 10 ==================================================>")
    global test_result
    test_result = 'Automated Downstream Job Trigger ===================================> \n'
    jenkins_job_path = jenkins_job_path_to_validate_radar_build_trigger
    build_status = get_build_specific_details(server_url=jenkins_server_url, job_name=jenkins_job_path,
                                              check_job_status=True)
    if build_status:
        Log.debug('Job has been triggered successfully by the Radar Build Trigger')
        test_result += 'Test: Validate Downstream Job Trigger=> Passed\n'
        create_tests_execution_report()
    else:
        return ProtetoException('Basic Test 10: The job has not been triggered, please investigate')


def update_json_file(build_record_id, revert_changes=False):
    file_path = dir_path + '\\request_json\\post_build_milestone.json'
    json_file_data = JsonOperation.get_json(file_path)
    # If revert_changes is set to True, revert the buildrecordID and create it as a template,
    # so that it can be used again
    if revert_changes:
        for key in json_file_data.keys():
            if json_file_data[key] == build_record_id:
                json_file_data[key] = '_BUILDRECORDID_'
    else:
        for key in json_file_data.keys():
            if json_file_data[key] == '_BUILDRECORDID_':
                json_file_data[key] = build_record_id

    JsonOperation.put_json(file_path, json_file_data)
    json_file_data = JsonOperation.get_json(file_path)
    Log.debug("json file data after updating: {}".format(json_file_data))


def create_tests_execution_report():
    log_path = Log.get_log_path()
    log_path = os.path.join(log_path, "ProTeTo-UI-Test-Execution-Log")
    tests_execution_report_file = os.path.join(log_path, "tests_execution_report.log")
    with open(tests_execution_report_file, "a+") as log_file_path:
        log_file_path.write(test_result)
        log_file_path.write("-------------------------------------------------------------------------------"
                            "-----------------------------------")
        log_file_path.write("\n\n")


if __name__ == '__main__':
    # Test 1 ==========================================================================================================>
    execute_basic_test_1()

    radar_portal_object = radar_portal_login()
    # Test 2 ==========================================================================================================>
    execute_basic_test_2(radar_portal_object)

    # Test 3 ==========================================================================================================>
    orbit_build_num = execute_basic_test_3()
    build_number_only = orbit_build_num.split('.')[0]

    # Test 4 ==========================================================================================================>
    execute_basic_test_4(radar_portal_object, expected_build_number=build_number_only)

    # Test 5 ==========================================================================================================>
    next_build_num = execute_basic_test_5(radar_portal_object, last_build_number=orbit_build_num)
    next_build_num = next_build_num.split('.')[0]

    # Test 6 ==========================================================================================================>
    orbit_build_num = execute_basic_test_6(radar_portal_object, next_build_num)

    # Test 7 ==========================================================================================================>
    orbit_build_record_id = execute_basic_test_7(radar_portal_object, next_build_num)

    # Test 8 ==========================================================================================================>
    execute_basic_test_8(radar_portal_object)

    # Test 9 ==========================================================================================================>
    update_json_file(orbit_build_record_id)
    execute_basic_test_9(orbit_build_record_id)
    # Revert to changes in JSON file, so that it can be re-used again
    update_json_file(orbit_build_record_id, revert_changes=True)

    # Test 10 =========================================================================================================>
    execute_basic_test_10()

    radar_portal_object.logout()
    radar_portal_object.close()
