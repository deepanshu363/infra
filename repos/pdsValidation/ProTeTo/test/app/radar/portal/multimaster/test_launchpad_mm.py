__copyright__ = "Copyright 2020, McAfee"
__author__ = "Mayank_Mishra@McAfee.com"

from lib.radar.portal.portal import RadarPortal
from utils.logger import Log
from test.app.radar.config.get_radar_cred import RadarCred
import os
from time import sleep
from test.app.radar.portal.multimaster.ui_tests_config import launchpad_tests_to_be_executed, create_product_test, \
    update_product_test, create_product_negative_test, update_product_negative_test, create_component_test, \
    update_component_test, create_component_negative_test, update_component_negative_test, create_job_test, \
    update_job_test, create_job_negative_test, update_job_negative_test, manage_job_negative_test, create_server_test, \
    update_server_test, create_server_negative_test, create_product_submit, update_product_submit, \
    create_product_negative_submit, update_product_negative_submit, create_component_submit, update_component_submit, \
    create_component_negative_submit, update_component_negative_submit, create_job_submit, update_job_submit, \
    create_job_negative_submit, update_job_negative_submit, manage_job_negative_submit, create_server_submit, \
    update_server_submit, create_server_negative_submit

from test.app.radar.portal.multimaster.ui_tests_config import new_product_long_name, new_product_short_name, \
    new_product_input_email, existing_product_long_name, existing_product_short_name, existing_product_input_email, \
    existing_product_xpath, new_component_long_name, new_component_short_name, existing_product_xpath_for_component, \
    existing_component_long_name, existing_component_short_name, existing_component_xpath, new_job_name, \
    existing_product_xpath_for_job, existing_component_xpath_for_job, new_job_scm_repo_url, new_job_jenkins_file_path, \
    new_job_scm_branch, existing_job_xpath, existing_job_name, product_xpath_for_server, \
    jenkins_template_name_xpath_for_server, jenkins_template_version_xpath_for_server, \
    jenkins_vm_size_xpath_for_new_server, jenkins_vm_size_xpath_for_existing_server

test_result = "Radar UI Test Execution Report: \n\n"


def execute_ui_tests(portal_obj):
    portal_obj.open_launchpad()

    if 'manage_product' in launchpad_tests_to_be_executed:
        execute_test_1(portal_obj)
        sleep(1)
        execute_test_2(portal_obj)
        sleep(1)

    if 'manage_product_negative' in launchpad_tests_to_be_executed:
        execute_test_3(portal_obj)
        sleep(1)
        execute_test_4(portal_obj)
        sleep(1)

    if 'manage_component' in launchpad_tests_to_be_executed:
        execute_test_5(portal_obj)
        sleep(1)
        execute_test_6(portal_obj)
        sleep(1)

    if 'manage_component_negative' in launchpad_tests_to_be_executed:
        execute_test_7(portal_obj)
        execute_test_8(portal_obj)
        sleep(1)

    if 'manage_job' in launchpad_tests_to_be_executed:
        execute_test_9(portal_obj)
        execute_test_10(portal_obj)
        sleep(1)

    if 'manage_job_negative' in launchpad_tests_to_be_executed:
        execute_test_11(portal_obj)
        sleep(1)
        execute_test_12(portal_obj)
        sleep(1)
        execute_test_13(portal_obj)
        sleep(1)

    if 'manage_server' in launchpad_tests_to_be_executed:
        execute_test_14(portal_obj)
        sleep(1)
        execute_test_15(portal_obj)
        sleep(1)

    if 'manage_server_negative' in launchpad_tests_to_be_executed:
        execute_test_16(portal_obj)
        sleep(1)

    create_tests_execution_report()


# This test creates a product successfully and updates a product successfully
def execute_test_1(portal_obj):
    global test_result
    if create_product_test:
        ret_val = portal_obj.manage_product(product_long_name=new_product_long_name,
                                            product_short_name=new_product_short_name,
                                            input_email=new_product_input_email, create_new_product=True,
                                            submit=create_product_submit)
        if ret_val == 0:
            test_result += "Test:- Creating Product: Passed\n"
        else:
            test_result += "Test:- Creating Product: Failed\n"


def execute_test_2(portal_obj):
    global test_result
    print("execute_test_2")
    if update_product_test:
        ret_val = portal_obj.manage_product(product_long_name=existing_product_long_name,
                                            product_short_name=existing_product_short_name,
                                            input_email=existing_product_input_email, update_product=True,
                                            product_xpath=existing_product_xpath, submit=update_product_submit)
        if ret_val == 0:
            test_result += "Test:- Updating Product: Passed\n"
        else:
            test_result += "Test:- Updating Product :Failed\n"


# This is a negative testing and this test fails in creating a product and updating a product
def execute_test_3(portal_obj):
    global test_result
    if create_product_negative_test:
        ret_val = portal_obj.manage_product(product_long_name=new_product_long_name,
                                            product_short_name=new_product_short_name, create_new_product=True,
                                            update_product=False, submit=create_product_negative_submit)
        if ret_val == 0:
            test_result += "Negative-Test:- Creating Product: Failed\n"
        else:
            test_result += "Negative-Test:- Creating Product: Passed\n"


def execute_test_4(portal_obj):
    global test_result
    if update_product_negative_test:
        ret_val = portal_obj.manage_product(input_email=existing_product_input_email, update_product=True,
                                            submit=update_product_negative_submit)
        if ret_val == 0:
            test_result += "Negative-Test:- Updating Product: Failed\n"
        else:
            test_result += "Negative-Test:- Updating Product: Passed\n"


# This test creates a component successfully and updates a component successfully
def execute_test_5(portal_obj):
    global test_result
    if create_component_test:
        ret_val = portal_obj.manage_component(product_xpath=existing_product_xpath_for_component,
                                              component_long_name=new_component_long_name,
                                              component_short_name=new_component_short_name,
                                              create_new_component=True, update_component=False,
                                              submit=create_component_submit)
        if ret_val == 0:
            test_result += "Test:- Creating Component: Passed\n"
        else:
            test_result += "Test:- Creating Component: Failed\n"


def execute_test_6(portal_obj):
    global test_result
    if update_component_test:
        ret_val = portal_obj.manage_component(product_xpath=existing_product_xpath_for_component,
                                              component_xpath=existing_component_xpath,
                                              component_long_name=existing_component_long_name,
                                              component_short_name=existing_component_short_name,
                                              create_new_component=False, update_component=True,
                                              submit=update_component_submit)
        if ret_val == 0:
            test_result += "Test:- Updating Component: Passed\n"
        else:
            test_result += "Test:- Updating Component: Failed\n"


# This is a negative testing and this test fails in creating a component and updating a component
def execute_test_7(portal_obj):
    global test_result
    if create_component_negative_test:
        ret_val = portal_obj.manage_component(product_xpath=existing_product_xpath_for_component,
                                              create_new_component=True, submit=create_component_negative_submit)
        if ret_val == 0:
            test_result += "Negative-Test:- Creating Component: Failed\n"
        else:
            test_result += "Negative-Test:- Creating Component: Passed\n"


def execute_test_8(portal_obj):
    global test_result
    if update_component_negative_test:
        ret_val = portal_obj.manage_component(product_xpath=existing_product_xpath_for_component,
                                              update_component=True, submit=update_component_negative_submit)
        if ret_val == 0:
            test_result += "Negative-Test:- Updating Component: Failed\n"
        else:
            test_result += "Negative-Test:- Updating Component: Passed\n"


# This test creates a job successfully and updates a component successfully
def execute_test_9(portal_obj):
    global test_result
    if create_job_test:
        ret_val = portal_obj.manage_job(product_xpath=existing_product_xpath_for_job,
                                        component_xpath=existing_component_xpath_for_job,
                                        job_name=new_job_name,
                                        repository_url=new_job_scm_repo_url,
                                        jenkins_file_path=new_job_jenkins_file_path, branch=new_job_scm_branch,
                                        create_new_job=True, submit=create_job_submit)
        if ret_val == 0:
            test_result += "Test:- Creating Job: Passed\n"
        else:
            test_result += "Test:- Creating Job: Failed\n"


def execute_test_10(portal_obj):
    global test_result
    if update_job_test:
        ret_val = portal_obj.manage_job(product_xpath=existing_product_xpath_for_job,
                                        component_xpath=existing_component_xpath_for_job,
                                        job_xpath=existing_job_xpath, job_name=existing_job_name,
                                        update_job=True, submit=update_job_submit)
        if ret_val == 0:
            test_result += "Test:- Updating Job: Passed\n"
        else:
            test_result += "Test:- Updating Job: Failed\n"


# This is a negative testing and this test fails in creating a job, updating a job and managing a job
def execute_test_11(portal_obj):
    global test_result
    if create_job_negative_test:
        ret_val = portal_obj.manage_job(product_xpath=existing_product_xpath_for_job,
                                        component_xpath=existing_component_xpath_for_job,
                                        job_name=new_job_name,
                                        repository_url=new_job_scm_repo_url,
                                        branch=new_job_scm_branch, create_new_job=True,
                                        submit=create_job_negative_submit)
        if ret_val == 0:
            test_result += "Negative-Test:- Creating Job: Failed\n"
        else:
            test_result += "Negative-Test:- Creating Job: Passed\n"


def execute_test_12(portal_obj):
    global test_result
    if update_job_negative_test:
        ret_val = portal_obj.manage_job(product_xpath=existing_product_xpath_for_job,
                                        component_xpath=existing_component_xpath_for_job,
                                        job_name=existing_job_name, update_job=True, submit=update_job_negative_submit)
        if ret_val == 0:
            test_result += "Negative-Test:- Updating Job: Failed\n"
        else:
            test_result += "Negative-Test:- Updating Job: Passed\n"


def execute_test_13(portal_obj):
    global test_result
    if manage_job_negative_test:
        ret_val = portal_obj.manage_job(job_xpath=None, job_name='SelTestJob',
                                        repository_url='git@github-lvs.corpzone.internalzone.com:mmishra/Test.git',
                                        jenkins_file_path='Jenkinsfile', branch='master', create_new_job=True,
                                        update_job=False, inactive=False, submit=manage_job_negative_submit)
        if ret_val == 0:
            test_result += "Negative-Test:- Manging Job: Failed\n"
        else:
            test_result += "Negative-Test:- Managing Job: Passed\n"


# This test creates a server successfully and updates a server successfully
def execute_test_14(portal_obj):
    global test_result
    if create_server_test:
        ret_val = portal_obj.manage_server(product_xpath=product_xpath_for_server,
                                           template_name_xpath=jenkins_template_name_xpath_for_server,
                                           template_version_xpath=jenkins_template_version_xpath_for_server,
                                           vm_size_xpath=jenkins_vm_size_xpath_for_new_server,
                                           submit=create_server_submit)
        if ret_val == 0:
            test_result += "Test:- Creating Server: Passed\n"
        else:
            test_result += "Test:- Creating Server: Failed\n"


def execute_test_15(portal_obj):
    global test_result
    if update_server_test:
        ret_val = portal_obj.manage_server(product_xpath=product_xpath_for_server,
                                           template_name_xpath=jenkins_template_name_xpath_for_server,
                                           template_version_xpath=jenkins_template_version_xpath_for_server,
                                           vm_size_xpath=jenkins_vm_size_xpath_for_existing_server,
                                           submit=update_server_submit)
        if ret_val == 0:
            test_result += "Test:- Updating Server: Passed\n"
        else:
            test_result += "Test:- Updating Server: Failed\n"


# This is a negative testing and this test fails in creating a server
def execute_test_16(portal_obj):
    global test_result
    if create_server_negative_test:
        ret_val = portal_obj.manage_server(template_name_xpath='//*[@id="TemplateName-id"]/option[2]',
                                           template_version_xpath='//*[@id="TemplateVersion-id"]/optgroup[1]/option',
                                           vm_size_xpath='//*[@id="VMSize-id"]/option[2]',
                                           submit=create_server_negative_submit)
        if ret_val == 0:
            test_result += "Negative-Test:- Creating Server: Failed\n"
        else:
            test_result += "Negative-Test:- Creating Server: Passed\n"


def create_tests_execution_report():
    log_path = Log.get_log_path()
    log_path = os.path.join(log_path, "ProTeTo-UI-Test-Execution-Log")
    tests_execution_report_file = os.path.join(log_path, "tests_execution_report.log")
    with open(tests_execution_report_file, "a+") as json_file:
        json_file.write(test_result)


def radar_portal_login():
    # Get username and password, establish connection, open browser and enter credential
    username, password = RadarCred.get_cred()
    portal_obj = RadarPortal(username, password, headless=False)
    sleep(5)
    return portal_obj


if __name__ == '__main__':
    radar_portal_obj = radar_portal_login()
    sleep(1)
    execute_ui_tests(radar_portal_obj)
    sleep(2)
    radar_portal_obj.logout()
    sleep(1)
    radar_portal_obj.close()
