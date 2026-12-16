from lib.radar.portal.portal import RadarPortal
from utils.logger import Log
from test.app.radar.config.get_radar_cred import RadarCred
import os
from time import sleep
import json

dir_path = os.path.dirname(os.path.realpath(__file__))

# Get username and password, establish connection, open browser and enter credential
username, password = RadarCred.get_cred()
radarPortalObj = RadarPortal(username, password, headless=False)
sleep(5)
test_result_dict = {}
test_result = "Radar UI Test Execution Report: \n"


def execute_ui_tests():
    radarPortalObj.open_launchpad()

    execute_test_1()
    sleep(1)

    execute_test_2()
    sleep(1)

    execute_test_3()
    sleep(1)

    execute_test_4()
    sleep(1)

    execute_test_5()
    sleep(1)

    execute_test_6()
    sleep(1)

    radarPortalObj.logout()
    radarPortalObj.close()

    create_tests_execution_report()


# This test creates a product successfully and updates a product successfully
def execute_test_1():
    global test_result
    ret_val = radarPortalObj.manage_product(product_long_name="ProTeTo-Test", product_short_name="ProTeTo-Test",
                                            input_email="Mayank_Mishra@McAfee.com", create_new_product=True,
                                            submit=False)
    if ret_val == 0:
        test_result += "Test-1 - Creating Product: Passed\n"
    else:
        test_result += "Test-1 - Creating Product: Failed\n"

    ret_val = radarPortalObj.manage_product(product_long_name="Selenium-Test", product_short_name="Selenium-Test",
                                            input_email="Mayank_Mishra@McAfee.com", update_product=True,
                                            product_xpath='//*[@id="Product-id"]/option[136]', submit=False)
    if ret_val == 0:
        test_result += "Test-2 - Updating Product: Passed\n"
    else:
        test_result += "Test-2 - Updating Product :Failed\n"


# This is a negative testing and this test fails in creating a product and updating a product successfully
def execute_test_2():
    global test_result
    ret_val = radarPortalObj.manage_product(product_long_name="ProTeTo-Test", product_short_name="ProTeTo-Test",
                                            create_new_product=True, update_product=False, submit=False)
    if ret_val == 0:
        test_result += "Negative-Test-1 - Creating Product: Failed\n"
    else:
        test_result += "Negative-Test-1 - Creating Product: Passed\n"

    ret_val = radarPortalObj.manage_product(input_email="Mayank_Mishra@McAfee.com", update_product=True, submit=False)
    if ret_val == 0:
        test_result += "Negative-Test-2 - Updating Product: Failed\n"
    else:
        test_result += "Negative-Test-2 - Updating Product: Passed\n"


# This test creates a component successfully and updates a component successfully
def execute_test_3():
    global test_result
    ret_val = radarPortalObj.manage_component(product_xpath='//*[@id="Component-product-id"]/option[136]',
                                              component_long_name='selTest_Component',
                                              component_short_name='selTest_Component',
                                              create_new_component=True, update_component=False, submit=False)
    if ret_val == 0:
        test_result += "Test-3 - Creating Component: Passed\n"
    else:
        test_result += "Test-3 - Creating Component: Failed\n"

    ret_val = radarPortalObj.manage_component(product_xpath='//*[@id="Component-product-id"]/option[136]',
                                              component_xpath='//*[@id="id"]/option[3]',
                                              component_long_name='selTest_Component',
                                              component_short_name='selTest_Component', create_new_component=False,
                                              update_component=True, submit=False)
    if ret_val == 0:
        test_result += "Test-4 - Updating Component: Passed\n"
    else:
        test_result += "Test-4 - Updating Component: Failed\n"


# This is a negative testing and this test fails in creating a component and updating a component successfully
def execute_test_4():
    global test_result
    ret_val = radarPortalObj.manage_component(product_xpath='//*[@id="Component-product-id"]/option[136]',
                                              create_new_component=True, submit=False)
    if ret_val == 0:
        test_result += "Negative-Test-3 - Creating Component: Failed\n"
    else:
        test_result += "Negative-Test-3 - Creating Component: Passed\n"

    ret_val = radarPortalObj.manage_component(product_xpath='//*[@id="Component-product-id"]/option[136]',
                                              update_component=True, submit=False)
    if ret_val == 0:
        test_result += "Negative-Test-4 - Updating Component: Failed\n"
    else:
        test_result += "Negative-Test-4 - Updating Component: Passed\n"


def execute_test_5():
    global test_result
    ret_val = radarPortalObj.manage_job(product_xpath='//*[@id="job-product-id"]/option[136]',
                                        component_xpath='//*[@id="job-component-id"]/option[2]', job_xpath=None,
                                        job_name='SelTestJob',
                                        repository_url='git@github-lvs.corpzone.internalzone.com:mmishra/Test.git',
                                        jenkins_file_path='Jenkinsfile', branch='master', create_new_job=True,
                                        update_job=False, inactive=False, submit=False)
    if ret_val == 0:
        test_result += "Test-5 - Creating Job: Passed\n"
    else:
        test_result += "Test-5 - Creating Job: Failed\n"

    ret_val = radarPortalObj.manage_job(product_xpath='//*[@id="job-product-id"]/option[136]',
                                        component_xpath='//*[@id="job-component-id"]/option[2]',
                                        job_xpath='//*[@id="job-id"]/option[2]', job_name='API_Test_Job',
                                        create_new_job=False, update_job=True, inactive=True, submit=False)
    if ret_val == 0:
        test_result += "Test-6 - Updating Job: Passed\n"
    else:
        test_result += "Test-6 - Updating Job: Failed\n"


def execute_test_6():
    global test_result
    ret_val = radarPortalObj.manage_job(product_xpath='//*[@id="job-product-id"]/option[136]',
                                        component_xpath='//*[@id="job-component-id"]/option[2]',
                                        job_xpath=None, job_name='SelTestJob',
                                        repository_url='git@github-lvs.corpzone.internalzone.com:mmishra/Test.git',
                                        branch='master', create_new_job=True, update_job=False, inactive=False,
                                        submit=False)
    if ret_val == 0:
        test_result += "Negative-Test-5 - Creating Job: Failed\n"
    else:
        test_result += "Negative-Test-5 - Creating Job: Passed\n"

    ret_val = radarPortalObj.manage_job(product_xpath='//*[@id="job-product-id"]/option[136]',
                                        component_xpath='//*[@id="job-component-id"]/option[2]',
                                        job_name='API_Test_Job', create_new_job=False, update_job=True, inactive=True,
                                        submit=False)
    if ret_val == 0:
        test_result += "Negative-Test-6 - Updating Job: Failed\n"
    else:
        test_result += "Negative-Test-6 - Updating Job: Passed\n"

    ret_val = radarPortalObj.manage_job(job_xpath=None, job_name='SelTestJob',
                                        repository_url='git@github-lvs.corpzone.internalzone.com:mmishra/Test.git',
                                        jenkins_file_path='Jenkinsfile', branch='master', create_new_job=True,
                                        update_job=False, inactive=False, submit=False)
    if ret_val == 0:
        test_result += "Negative-Test-7 - Manging Job: Failed\n"
    else:
        test_result += "Negative-Test-7 - Managing Job: Passed\n"


def create_tests_execution_report():
    log_path = Log.get_log_path()
    log_path = os.path.join(log_path, "ProTeTo-UI-Test-Execution-Log")
    tests_execution_report_file = os.path.join(log_path, "tests_execution_report.log")
    # json_response = json.dumps(test_result_dict)
    with open(tests_execution_report_file, "w") as json_file:
        json_file.write(test_result)


if __name__ == '__main__':
    execute_ui_tests()
