__copyright__ = "Copyright 2020, McAfee"
__author__ = "Mayank_Mishra@McAfee.com"

from lib.radar.api.services import RadarApi
from logging.handlers import RotatingFileHandler
from test.app.radar.config.get_radar_cred import RadarCred
from utils.logger import Log
from utils.proteto_exception import ProtetoException
from test.app.radar.api.input_config.build_controller_endpoint_test_config import release_test_url, \
    component_id_value_list, tests_to_be_executed, component_name, component_name_1, component_version, \
    component_version_1, job_type_build, job_type_package, limit_1, limit_2, limit_3, milestone_id_1, milestone_id_2, \
    milestone_id_3, milestone_history_false, milestone_history_true, package_number_1, package_number_2, \
    promotion_state_1, promotion_state_2, promotion_state_3, promotion_state_4, release_number, build_number_1, \
    build_number_2, build_number_3, build_number_4, build_number_5
import os
import json
import shutil


# Get username and password, establish connection
username, password = RadarCred.get_cred()

params = {'componentName': '', 'componentVersion': '', 'limit': '', 'promotionState': '', 'job_type': '',
          'buildNumber': '', 'packageNumber': ''}
api_params = {}
test_result_dict = {}
log_path = ""


def execute_tests():
    global api_params

    if 1 in tests_to_be_executed:
        api_params.clear()
        test_result = execute_tests_1("Test-1 with componentname=Test only")
        test_result_dict.update([('Test-1 with component name only', test_result)])

    if 2 in tests_to_be_executed:
        api_params.clear()
        test_result = execute_tests_2("Test-2 with componentname=Test and componentversion=1.0.0")
        test_result_dict.update([('Test-2 with component name and component version', test_result)])

    if 3 in tests_to_be_executed:
        api_params.clear()
        test_result = execute_tests_3("Test-3 with componentname=Test and componentversion=1.0.0 and limit=3")
        test_result_dict.update([('Test-3 with component name, component version and limit', test_result)])

    if 4 in tests_to_be_executed:
        api_params.clear()
        test_result = execute_tests_4("Test-4 with componentname=Test and limit=2")
        test_result_dict.update([('Test-4 with component name and limit', test_result)])

    if 5 in tests_to_be_executed:
        api_params.clear()
        test_result = execute_tests_5("Test-5 with componentname=Test, componentversion=1.0.0, limit=3 and "
                                      "promotionstate=70")
        test_result_dict.update(
            [('Test-5 with componentname, componentversion, limit and promotionstate', test_result)])

    if 6 in tests_to_be_executed:
        api_params.clear()
        test_result = execute_tests_6("Test-6 with componentname=Test, componentversion=1.0.0 and promotionstate=20")
        test_result_dict.update([('Test-6 with componentname, componentversion and promotionstate', test_result)])

    if 7 in tests_to_be_executed:
        api_params.clear()
        test_result = execute_tests_7("Test-7 with componentname=Test, componentversion=1.0.0 and type=build")
        test_result_dict.update([('Test-7 with componentname, componentversion and type', test_result)])

    if 8 in tests_to_be_executed:
        api_params.clear()
        test_result = execute_tests_8("Test-8 with componentname=Test, componentversion=1.0.0, promotionstate=80 and "
                                      "type=Build")
        test_result_dict.update([('Test-8 with componentname, componentversion, promotionstate and type', test_result)])

    if 9 in tests_to_be_executed:
        api_params.clear()
        test_result = execute_tests_9("Test-9 with componentname=Test, componentversion=1.0.0, promotionstate=80 and "
                                      "type=Package")
        test_result_dict.update([('Test-9 with componentname, componentversion, promotionstate and type', test_result)])

    if 10 in tests_to_be_executed:
        api_params.clear()
        test_result = execute_tests_10("Test-10 with componentname=Test, componentversion=1.0.0, type=Build and "
                                       "buildnumber=101")
        test_result_dict.update([('Test-10 with componentname, componentversion, type and buildnumber', test_result)])

    if 11 in tests_to_be_executed:
        api_params.clear()
        test_result = execute_tests_11("Test-11 with componentname=Test, componentversion=1.0.0, type=Build, "
                                       "buildnumber=101 and packagenumber=1")
        test_result_dict.update(
            [('Test-11 with componentname, componentversion, type, buildnumber and packagenumber', test_result)])

    if 12 in tests_to_be_executed:
        api_params.clear()
        test_result = execute_tests_12("Test-12 with componentname=Test, componentversion=1.0.0, type=Package and "
                                       "buildnumber=101")
        test_result_dict.update([('Test-12 with componentname, componentversion, type and buildnumber', test_result)])

    if 13 in tests_to_be_executed:
        api_params.clear()
        test_result = execute_tests_13(
            "Test-13 with componentname=Test, componentversion=1.0.0, type=Package, buildnumber=105 and "
            "packagenumber=2")
        test_result_dict.update(
            [('Test-13 with componentname, componentversion, type, buildnumber and packagenumber', test_result)])

    if 14 in tests_to_be_executed:
        api_params.clear()
        test_result = execute_tests_14("Test-14 with componentname=Test, milestoneid=14(Throw away) and "
                                       "milestonehistory=False")
        test_result_dict.update([('Test-14 with componentname and milestoneId', test_result)])

    if 15 in tests_to_be_executed:
        api_params.clear()
        test_result = execute_tests_15("Test-15 with componentname=Test, limit=1, milestoneid=14(Throw away) and "
                                       "milestonehistory=True")
        test_result_dict.update([('Test-15 with componentname and milestoneId', test_result)])

    if 16 in tests_to_be_executed:
        api_params.clear()
        test_result = execute_tests_16("Test-16 with componentname=Test, milestoneid=19(FVT Passed) and "
                                       "milestonehistory=True")
        test_result_dict.update([('Test-16 with componentname, milestoneId and milestone history', test_result)])

    if 17 in tests_to_be_executed:
        api_params.clear()
        test_result = execute_tests_17(
            "Test-17 with componentname=Test, buildnumber=2, milestoneid=19(FVT Passed) and milestonehistory=False")
        test_result_dict.update([('Test-17 with component name, build number and milestone id', test_result)])

    if 18 in tests_to_be_executed:
        api_params.clear()
        test_result = execute_tests_18("Test-18 Test with componentname=Test, componentversion=1.0.0, "
                                       "promotion state=77, build number=75, milestoneid=19(Throw away) and "
                                       "milestonehistory=True")
        test_result_dict.update([('Test-18 with component name, component version, promotion state, build number and '
                                  'milestone id', test_result)])

    if 19 in tests_to_be_executed:
        api_params.clear()
        test_result = execute_tests_19("Test-19 Test with componentname=Test, componentversion=1.0.0, "
                                       "promotionstate=77,  buildnumber=75, packagenumber=1, milestoneid=19 "
                                       "(Throw away) an milestonehistort=True")
        test_result_dict.update([('Test-19 with component name, component version, promotion state, build number, '
                                  'package number and milestone id', test_result)])

    if 20 in tests_to_be_executed:
        api_params.clear()
        test_result = execute_tests_20("Test-20 Test with componentname=True, componentversion=1.0.0, limit=1, "
                                       "promotionstate=70, type=build, buildnumber=98 and milestoneid=6")
        test_result_dict.update([('Test-20 with component name, component version, limit, promotion state, type, '
                                  'build number and milestone id', test_result)])

    if 21 in tests_to_be_executed:
        api_params.clear()
        test_result = execute_tests_21("Test-21 Test with componentname=Test, componentversion=1.0.0, limit=1, "
                                       "promotionstate=70, type=Package, buildnumber=98, packagenumber=1 and "
                                       "milestoneid=6")
        test_result_dict.update([('Test-21 with component name, component version, limit, promotion state, type,'
                                  ' build number and milestone id', test_result)])

    if 22 in tests_to_be_executed:
        api_params.clear()
        test_result = execute_negative_test("Test-22 Negative Testing")
        test_result_dict.update([('Test-22 negative testing', test_result)])

    create_test_execution_report_json()


# Test with component name only
def execute_tests_1(test_name):
    global api_params
    api_params = params
    api_params.update([('componentName', component_name)])
    release_test_response = execute_api(passed_params=api_params, url=release_test_url,
                                        test_name=test_name)
    staging_test_response = execute_api(passed_params=api_params, test_name=test_name)
    release_test_record_count = get_records_count(release_test_response.get('response'))
    staging_test_record_count = get_records_count(staging_test_response.get('response'))

    if release_test_response == staging_test_response and release_test_record_count == staging_test_record_count == 115:
        return "Passed: Records matched and total record found are 115"
    elif not (release_test_record_count == staging_test_record_count):
        return "Failed: Records does not matched. Total records found are " + str(release_test_record_count) + ", " + \
               str(staging_test_record_count)
    else:
        return "Failed: Records are not returned as expected from this test case"


# Test with component name and component version
def execute_tests_2(test_name):
    global api_params
    api_params = params
    api_params.update([('componentName', component_name), ('componentVersion', component_version_1)])
    release_test_response = execute_api(passed_params=api_params, url=release_test_url,
                                        test_name=test_name)
    staging_test_response = execute_api(passed_params=api_params, test_name=test_name)
    release_test_record_count = get_records_count(release_test_response.get('response'))
    staging_test_record_count = get_records_count(staging_test_response.get('response'))

    if release_test_response == staging_test_response and release_test_record_count == staging_test_record_count == 3:
        return "Passed: Records matched and total records found are 3"
    elif not (release_test_record_count == staging_test_record_count):
        return "Failed: Records does not matched. Total records found are " + str(release_test_record_count) + ", " + \
               str(staging_test_record_count)
    else:
        return "Failed: Records are not returned as expected from this test case"


# Test with component name, component version and limit
def execute_tests_3(test_name):
    global api_params
    api_params = params
    api_params.update([('componentName', component_name), ('componentVersion', component_version_1),
                       ('limit', limit_3)])
    release_test_response = execute_api(passed_params=api_params, url=release_test_url,
                                        test_name=test_name)
    staging_test_response = execute_api(passed_params=api_params, test_name=test_name)
    release_test_record_count = get_records_count(release_test_response.get('response'))
    staging_test_record_count = get_records_count(staging_test_response.get('response'))

    if release_test_response == staging_test_response and release_test_record_count == staging_test_record_count == 3:
        return "Passed: Records matched and total records found are 3"
    elif not (release_test_record_count == staging_test_record_count):
        return "Failed: Records does not matched. Total records found are " + str(release_test_record_count) + ", " + \
               str(staging_test_record_count)
    else:
        return "Failed: Records are not returned as expected from this test case"


# Test with component name and limit
def execute_tests_4(test_name):
    global api_params
    api_params = params
    api_params.update([('componentName', component_name), ('limit', limit_2)])
    release_test_response = execute_api(passed_params=api_params, url=release_test_url,
                                        test_name=test_name)
    staging_test_response = execute_api(passed_params=api_params, test_name=test_name)
    release_test_record_count = get_records_count(release_test_response.get('response'))
    staging_test_record_count = get_records_count(staging_test_response.get('response'))

    if release_test_response == staging_test_response and release_test_record_count == staging_test_record_count == 2:
        return "Passed: Records matched and total records found are 2"
    elif not (release_test_record_count == staging_test_record_count):
        return "Failed: Records does not matched. Total records found are " + str(release_test_record_count) + ", " + \
               str(staging_test_record_count)
    else:
        return "Failed: Records are not returned as expected from this test case"


# Test with component name, component version, limit and promotion state
def execute_tests_5(test_name):
    global api_params
    api_params = params
    api_params.update(
        [('componentName', component_name), ('componentVersion', component_version), ('limit', limit_3),
         ('promotionState', promotion_state_2)])
    release_test_response = execute_api(passed_params=api_params, url=release_test_url,
                                        test_name=test_name)
    staging_test_response = execute_api(passed_params=api_params, test_name=test_name)
    release_test_record_count = get_records_count(release_test_response.get('response'))
    staging_test_record_count = get_records_count(staging_test_response.get('response'))

    if release_test_response == staging_test_response and release_test_record_count == staging_test_record_count == 3:
        return "Passed: Records matched and total records found are 3"
    elif not (release_test_record_count == staging_test_record_count):
        return "Failed: Records does not matched. Total records found are " + str(release_test_record_count) + ", " + \
               str(staging_test_record_count)
    else:
        return "Failed: Records are not returned as expected from this test case"


# Test with component name, component version and promotion state
def execute_tests_6(test_name):
    global api_params
    api_params = params
    api_params.update([('componentName', component_name), ('componentVersion', component_version),
                       ('promotionState', promotion_state_1)])
    release_test_response = execute_api(passed_params=api_params, url=release_test_url,
                                        test_name=test_name)
    staging_test_response = execute_api(passed_params=api_params, test_name=test_name)
    release_test_record_count = get_records_count(release_test_response.get('response'))
    staging_test_record_count = get_records_count(staging_test_response.get('response'))

    if release_test_response == staging_test_response and release_test_record_count == staging_test_record_count == 34:
        return "Passed: Records matched and total records found are 34"
    elif not (release_test_record_count == staging_test_record_count):
        return "Failed: Records does not matched. Total records found are " + str(release_test_record_count) + ", " + \
               str(staging_test_record_count)
    else:
        return "Failed: Records are not returned as expected from this test case"


# Test with component name, component version and type as Build
def execute_tests_7(test_name):
    global api_params
    api_params = params
    api_params.update([('componentName', component_name), ('componentVersion', component_version),
                       ('job_type', job_type_build)])
    release_test_response = execute_api(passed_params=api_params, url=release_test_url,
                                        test_name=test_name)
    staging_test_response = execute_api(passed_params=api_params, test_name=test_name)
    release_test_record_count = get_records_count(release_test_response.get('response'))
    staging_test_record_count = get_records_count(staging_test_response.get('response'))

    if release_test_response == staging_test_response and release_test_record_count == staging_test_record_count == 110:
        return "Passed: Records matched and total records found are 110"
    elif not (release_test_record_count == staging_test_record_count):
        return "Failed: Records does not matched. Total records found are " + str(release_test_record_count) + ", " + \
               str(staging_test_record_count)
    else:
        return "Failed: Records are not returned as expected from this test case"


# Test with component name, component version, promotion state and type as Build
def execute_tests_8(test_name):
    global api_params
    api_params = params
    api_params.update([('componentName', component_name), ('componentVersion', component_version),
                       ('promotionState', promotion_state_4), ('job_type', job_type_build)])
    release_test_response = execute_api(passed_params=api_params, url=release_test_url,
                                        test_name=test_name)
    staging_test_response = execute_api(passed_params=api_params, test_name=test_name)
    release_test_record_count = get_records_count(release_test_response.get('response'))
    staging_test_record_count = get_records_count(staging_test_response.get('response'))

    if release_test_response == staging_test_response and release_test_record_count == staging_test_record_count == 2:
        return "Passed: Records matched and total records found are 2"
    elif not (release_test_record_count == staging_test_record_count):
        return "Failed: Records does not matched. Total records found are " + str(release_test_record_count) + ", " + \
               str(staging_test_record_count)
    else:
        return "Failed: Records are not returned as expected from this test case"


# Test with component name, component version, promotion state and type as Package
def execute_tests_9(test_name):
    global api_params
    api_params = params
    api_params.update([('componentName', component_name), ('componentVersion', component_version),
                       ('promotionState', promotion_state_4), ('job_type', job_type_package)])
    release_test_response = execute_api(passed_params=api_params, url=release_test_url,
                                        test_name=test_name)
    staging_test_response = execute_api(passed_params=api_params, test_name=test_name)
    release_test_record_count = get_records_count(release_test_response.get('response'))
    staging_test_record_count = get_records_count(staging_test_response.get('response'))

    if release_test_response == staging_test_response and release_test_record_count == staging_test_record_count == 2:
        return "Passed: Records matched and total records found are 2"
    elif not (release_test_record_count == staging_test_record_count):
        return "Failed: Records does not matched. Total records found are " + str(release_test_record_count) + ", " + \
               str(staging_test_record_count)
    else:
        return "Failed: Records are not returned as expected from this test case"


# Test with component name, component version, type as Build and build number as 101
def execute_tests_10(test_name):
    global api_params
    api_params = params
    api_params.update(
        [('componentName', component_name), ('componentVersion', component_version), ('job_type', job_type_build),
         ('buildNumber', build_number_3)])
    release_test_response = execute_api(passed_params=api_params, url=release_test_url,
                                        test_name=test_name)
    staging_test_response = execute_api(passed_params=api_params, test_name=test_name)
    release_test_record_count = get_records_count(release_test_response.get('response'))
    staging_test_record_count = get_records_count(staging_test_response.get('response'))

    if release_test_response == staging_test_response and release_test_record_count == staging_test_record_count == 1:
        return "Passed: Records matched and total records found are 1"
    elif not (release_test_record_count == staging_test_record_count):
        return "Failed: Records does not matched. Total records found are " + str(release_test_record_count) + ", " + \
               str(staging_test_record_count)
    else:
        return "Failed: Records are not returned as expected from this test case"


# Test with component name, component version, type as Build, build number as 101 and package number as 1
def execute_tests_11(test_name):
    global api_params
    api_params = params
    api_params.update([('componentName', component_name), ('componentVersion', component_version),
                       ('job_type', job_type_build), ('buildNumber', build_number_3), ('packageNumber', package_number_1)])
    release_test_response = execute_api(passed_params=api_params, url=release_test_url,
                                        test_name=test_name)
    staging_test_response = execute_api(passed_params=api_params, test_name=test_name)
    release_test_record_count = get_records_count(release_test_response.get('response'))
    staging_test_record_count = get_records_count(staging_test_response.get('response'))

    if release_test_response == staging_test_response and release_test_record_count == staging_test_record_count == 0:
        return "Passed: Records matched and total records found are 0"
    elif not (release_test_record_count == staging_test_record_count):
        return "Failed: Records does not matched. Total records found are " + str(release_test_record_count) + ", " + \
               str(staging_test_record_count)
    else:
        return "Failed: Records are not returned as expected from this test case"


# Test with component name, component version, type as Package and build number
def execute_tests_12(test_name):
    global api_params
    api_params = dict(params)
    api_params.update([('componentName', component_name), ('componentVersion', component_version),
                       ('job_type', job_type_package), ('buildNumber', build_number_2)])
    release_test_response = execute_api(passed_params=api_params, url=release_test_url,
                                        test_name=test_name)
    staging_test_response = execute_api(passed_params=api_params, test_name=test_name)
    release_test_record_count = get_records_count(release_test_response.get('response'))
    staging_test_record_count = get_records_count(staging_test_response.get('response'))

    if release_test_response == staging_test_response and release_test_record_count == staging_test_record_count == 1:
        return "Passed: Records matched and total records found are 1"
    elif not (release_test_record_count == staging_test_record_count):
        return "Failed: Records does not matched. Total records found are " + str(release_test_record_count) + ", " + \
               str(staging_test_record_count)
    else:
        return "Failed: Records are not returned as expected from this test case"


# Test with component name, component version, type as Package, build number as 105 and package number as 2
def execute_tests_13(test_name):
    global api_params
    api_params = params
    api_params.update([('componentName', component_name), ('componentVersion', component_version),
                       ('job_type', job_type_package), ('buildNumber', build_number_4),
                       ('packageNumber', package_number_2)])
    release_test_response = execute_api(passed_params=api_params, url=release_test_url,
                                        test_name=test_name)
    staging_test_response = execute_api(passed_params=api_params, test_name=test_name)
    release_test_record_count = get_records_count(release_test_response.get('response'))
    staging_test_record_count = get_records_count(staging_test_response.get('response'))

    if release_test_response == staging_test_response and release_test_record_count == staging_test_record_count == 0:
        return "Passed: Records matched and total records found are 0"
    elif not (release_test_record_count == staging_test_record_count):
        return "Failed: Records does not matched. Total records found are " + str(release_test_record_count) + ", " + \
               str(staging_test_record_count)
    else:
        return "Failed: Records are not returned as expected from this test case"


# Test with component name, milestone id as 14 (Throw Away) and milestone history as False
def execute_tests_14(test_name):
    global api_params
    api_params = params
    api_params.update([('componentName', component_name), ('milestone_id', milestone_id_2),
                       ('milestone_history', milestone_history_false)])
    release_test_response = execute_api(passed_params=api_params, url=release_test_url,
                                        test_name=test_name)
    release_test_record_count = get_records_count(release_test_response.get('response'))
    print("release_test_record_count: {}".format(release_test_record_count))

    if release_test_record_count == 36:
        return "Passed: Number of records returned is as expected from this test case. Total records returned: " \
               + str(release_test_record_count)
    else:
        return "Failed: Records are not returned as expected from this test case"


# Test with component name, limit, milestone id as 14 (Throw away) and milestone history as True
def execute_tests_15(test_name):
    global api_params
    api_params = params
    api_params.update([('componentName', component_name), ('limit', limit_1), ('milestone_id', milestone_id_2),
                       ('milestone_history', milestone_history_true)])
    release_test_response = execute_api(passed_params=api_params, url=release_test_url,
                                        test_name=test_name)
    release_test_record_count = get_records_count(release_test_response.get('response'))

    if release_test_record_count == 1:
        return "Passed: Number of records returned is as expected from this test case. Total records returned: " \
               + str(release_test_record_count)
    else:
        return "Failed: Records are not returned as expected from this test case"


# Test with component name, milestone id as 19 (FVT Passed) and milestone history as true
def execute_tests_16(test_name):
    global api_params
    api_params = params
    api_params.update([('componentName', component_name), ('milestone_id', milestone_id_3),
                       ('milestone_history', milestone_history_true)])
    release_test_response = execute_api(passed_params=api_params, url=release_test_url,
                                        test_name=test_name)
    release_test_record_count = get_records_count(release_test_response.get('response'))
    print("release_test_record_count: {}".format(release_test_record_count))

    if release_test_record_count == 2:
        return "Passed: Number of records returned is as expected from this test case. Total records returned: " \
               + str(release_test_record_count)
    else:
        return "Failed: Records are not returned as expected from this test case"


# Test with component name, build number as 2, milestone id as 19 (FVT Passed) and milestone history as False
def execute_tests_17(test_name):
    global api_params
    api_params = params
    api_params.update([('componentName', component_name), ('buildNumber', build_number_5),
                       ('milestone_id', milestone_id_3), ('milestone_history', milestone_history_false)])
    release_test_response = execute_api(passed_params=api_params, url=release_test_url,
                                        test_name=test_name)
    release_test_record_count = get_records_count(release_test_response.get('response'))

    if release_test_record_count == 0:
        return "Passed: Number of records returned is as expected from this test case. Total records returned: " \
               + str(release_test_record_count)
    else:
        return "Failed: Records are not returned as expected from this test case"


# Test with component name, component version, promotion state as 77, build number as 75, milestone id as 19
# (FVT passed) and milestone history as True
def execute_tests_18(test_name):
    global api_params
    api_params = params
    api_params.update([('componentName', component_name), ('componentVersion', component_version),
                       ('promotionState', promotion_state_3), ('milestone_id', milestone_id_3),
                       ('buildNumber', build_number_2), ('milestone_history', milestone_history_true)])
    release_test_response = execute_api(passed_params=api_params, url=release_test_url,
                                        test_name=test_name)
    release_test_record_count = get_records_count(release_test_response.get('response'))

    if release_test_record_count == 1:
        return "Passed: Number of records returned is as expected from this test case. Total records returned: " \
               + str(release_test_record_count)
    else:
        return "Failed: Records are not returned as expected from this test case"


# Test with component name, component version, promotion state as 77, build number as 75 and package number as 1,
# milestone id as 19 (FVT Passed) and milestone history as False
def execute_tests_19(test_name):
    global api_params
    api_params = params
    api_params.update([('componentName', component_name), ('componentVersion', component_version),
                       ('promotionState', promotion_state_3), ('buildNumber', build_number_1),
                       ('packageNumber', package_number_1), ('milestone_id', milestone_id_3),
                       ('milestone_history', milestone_history_true)])
    release_test_response = execute_api(passed_params=api_params, url=release_test_url,
                                        test_name=test_name)
    release_test_record_count = get_records_count(release_test_response.get('response'))

    if release_test_record_count == 0:
        return "Passed: Number of records returned is as expected from this test case. Total records returned: " \
               + str(release_test_record_count)
    else:
        return "Failed: Records are not returned as expected from this test case"


# Test with component name, component version, limit as 1, promotion state as 70, type as build, build number as 98,
# milestone id as 6 and milestone history as True
def execute_tests_20(test_name):
    global api_params
    api_params = params
    api_params.update(
        [('componentName', component_name), ('componentVersion', component_version), ('limit', limit_1),
         ('promotionState', promotion_state_2), ('job_type', job_type_build), ('buildNumber', build_number_3),
         ('milestone_id', milestone_id_1)])
    release_test_response = execute_api(passed_params=api_params, url=release_test_url,
                                        test_name=test_name)
    release_test_record_count = get_records_count(release_test_response.get('response'))

    if release_test_record_count == 1:
        return "Passed: Number of records returned is as expected from this test case. Total records returned: " \
               + str(release_test_record_count)
    else:
        return "Failed: Records are not returned as expected from this test case"


# Test with component name, component version, limit as 1, promotion state as 70, type as Package, build number as 98
# package number as 1, milestone id as 6 and milestone history as True
def execute_tests_21(test_name):
    global api_params
    api_params = params
    api_params.update(
        [('componentName', component_name), ('componentVersion', component_version), ('limit', limit_1),
         ('promotionState', promotion_state_2), ('job_type', job_type_package), ('buildNumber', build_number_2),
         ('packageNumber', package_number_1), ('milestone_id', milestone_id_1)])
    release_test_response = execute_api(passed_params=api_params, url=release_test_url,
                                        test_name=test_name)
    release_test_record_count = get_records_count(release_test_response.get('response'))

    if release_test_record_count == 0:
        return "Passed: Number of records returned is as expected from this test case. Total records returned: " \
               + str(release_test_record_count)
    else:
        return "Failed: Records are not returned as expected from this test case"


# Test where response should not match i.e., testing response of two different components
def execute_negative_test(test_name):
    global api_params
    api_params = params
    api_params.update([('componentName', component_name)])
    release_test_response_1 = execute_api(passed_params=api_params, url=release_test_url,
                                        test_name=test_name)
    params.update([('componentName', component_name_1)])
    staging_test_response_2 = execute_api(passed_params=api_params, url=release_test_url,
                                        test_name=test_name)

    if release_test_response_1 == staging_test_response_2:
        return "Failed: Records should not match"
    else:
        return "Passed: Records are not matching(Negative Testing)"


def execute_api(passed_params, test_name="None", url=None):
    if url is not None:
        file_path = create_test_reports_json(test_name=test_name, is_release_test=True)
    else:
        file_path = create_test_reports_json(test_name=test_name, is_release_test=False)
    radar_portal_obj = RadarApi(username, password, url=url)
    Log.info("File Path: {}".format(file_path))

    with open(file_path, "a") as json_file:
        json_file.write("Test Name : {}".format(test_name))
        json_file.write("\n")

    if not (isinstance(passed_params, dict)):
        ProtetoException("Provide params for test is not instance of dictionary, please provide it correctly...")

    expected_parameters = {'componentName', 'componentVersion', 'limit', 'promotionState', 'job_type', 'buildNumber',
                           'packageNumber', }
    if not (expected_parameters.issubset(passed_params.keys())):
        ProtetoException("Required parameters not provided")

    component_name_value = passed_params.get('componentName')
    component_version_value = passed_params.get('componentVersion')
    limit_value = passed_params.get('limit')
    promotion_state_value = passed_params.get('promotionState')
    job_type_value = passed_params.get('job_type')
    build_number_value = passed_params.get('buildNumber')
    package_number_value = passed_params.get('packageNumber')
    if "milestone_id" in passed_params.keys():
        milestone_id_value = passed_params.get('milestone_id')
    else:
        milestone_id_value = None
    if "milestone_history" in passed_params.keys():
        milestone_history_value = passed_params.get('milestone_history')
    else:
        milestone_history_value = None

    response = radar_portal_obj.get_build_records(component_name=component_name_value,
                                                  component_version=component_version_value,
                                                  limit=limit_value, promotion_state=promotion_state_value,
                                                  job_type=job_type_value, build_number=build_number_value,
                                                  package_number=package_number_value, milestone_id=milestone_id_value,
                                                  milestone_history=milestone_history_value)
    json_response = json.dumps(response)
    with open(file_path, "a") as json_file:
        json_file.write(json_response)
        json_file.write("\n\n")
    return response


# Clean the content of files
def create_test_reports_json(test_name, is_release_test):
    global log_path
    file_path = log_path
    test_val = str(test_name.split("-")[1]).split(" ")[0]

    if is_release_test:
        file_path = os.path.join(file_path, "release_tests-Test-" + test_val + ".json")
        RotatingFileHandler(filename=file_path, mode='a', maxBytes=10000000, backupCount=10)

    else:
        file_path = os.path.join(file_path, "staging_tests_Test-" + test_val + ".json")
        RotatingFileHandler(filename=file_path, mode='a', maxBytes=10000000, backupCount=10)

    return file_path


def create_test_execution_report_json():
    json_response = json.dumps(test_result_dict)
    ud = os.path.expanduser("~")
    result_path = Log.get_log_path()
    result_path = os.path.join(result_path, "Radar_Release-"+release_number)
    if not os.path.exists(result_path):
        os.makedirs(result_path)
    result_path = os.path.join(result_path, "Tests_Execution_Result.json")
    RotatingFileHandler(filename=result_path, mode='a', maxBytes=10000000, backupCount=10)
    with open(result_path, "w") as json_file:
        json_file.write(json_response)

    final_result = open(result_path, "r")
    file_data = final_result.read()
    number_of_test_cases_executed = file_data.count("Test-")
    number_of_test_cases_passed = file_data.count("Passed:")
    number_of_test_cases_failed = file_data.count("Failed:")

    print("Test Execution Result: ")
    print("Total number of test cases executed: {}".format(number_of_test_cases_executed))
    print("Total number of test cases passed: {}".format(number_of_test_cases_passed))
    print("Total number of test cases failed: {}".format(number_of_test_cases_failed))


def get_records_count(records_dict):
    counter = 0
    for each_record in records_dict:
        if 'BuildRecordID' in each_record:
            for (key, value) in each_record.items():
                if key == "ComponentID" and value in component_id_value_list:
                    counter += 1
    return counter


if __name__ == "__main__":
    Log.info("Tests execution started...")
    log_path = Log.get_log_path()
    log_path = os.path.join(log_path, "Radar_Release-"+release_number, "Test_Logs")

    if os.path.exists(log_path):
        shutil.rmtree(log_path)
        os.makedirs(log_path)
    else:
        os.makedirs(log_path)

    execute_tests()
    Log.info("Tests execution complete...")
