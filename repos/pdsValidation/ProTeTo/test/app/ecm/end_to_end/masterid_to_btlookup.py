from lib.ecm.api.services import EcmApi
from utils.logger import Log
from utils.file_comparison import CompareFiles
from test.app.ecm.test_config import *

from re import findall
from time import sleep


def run_get_bt_status_test(masterid):
    ecmApiObj = EcmApi(user_name, password, setup)
    resp = ecmApiObj.services_get_status(masterid)
    Log.info(resp)
    return resp


def run_bt_look_up_test(param):
    ecmApiObj = EcmApi(user_name, password, setup)
    response = ecmApiObj.services_bt_look_up(param)
    return response


def run_build_request_save_test(param):
    ecmApiObj = EcmApi(user_name, password, setup)
    response = ecmApiObj.services_build_request_save(param)
    return response


def extract_data_to_dict(text):
    attribute_list = text.split("\r\n")
    att_dict = dict()
    for attribute in attribute_list:
        t = []
        t = attribute.split("=", 1)
        try:
            att_dict[t[0]] = t[1]
        except IndexError:
            continue
    return att_dict


def verify_status(status_code):
    if status_code == 200:
        return True
    else:
        return False


if __name__ == "__main__":
    # Below code is for getting response from get status API
    getstatus_src_response = run_get_bt_status_test(masterid_src)
    if not verify_status(getstatus_src_response.status_code):
        Log.info("Get request failed. Exiting")
        exit(-1)

    # Below code is for getting response from bt look up API
    getstatus_src_attribute_dict = extract_data_to_dict(
        getstatus_src_response.text)  # extracting the response into a dictionary
    btlookup_src_input_dict = {"noauth": 1, "BuildsCount": 1, "Type": "JOBTYPE",
                               "ProjectName": "PROJECT", "BuildVersion": "VERSION", "BuildNumber": "BUILDNUMBER"}
    for item in btlookup_src_input_dict:
        try:
            btlookup_src_input_dict[item] = getstatus_src_attribute_dict[btlookup_src_input_dict[item]]
        except KeyError:
            continue
    Log.info(btlookup_src_input_dict)
    btlookup_src_resp = run_bt_look_up_test(btlookup_src_input_dict)
    if not verify_status(btlookup_src_resp.status_code):
        Log.info("Request failed. Exiting")
        exit(-1)

    # Below code is for getting response from build request save API
    btlookup_src_output_attribute_dict = extract_data_to_dict(btlookup_src_resp.text)

    compare_path_src = btlookup_src_output_attribute_dict['SOURCE_PATH']

    removal_list = ['MASTERID', 'JOBCREATEDDATE', 'JOBCREATORNAME', 'CURRENTSTATUS', 'CURRENTSTATUSTIME',
                    'PROMOTIONSTATE',
                    'MASTERSTATUS', 'SOURCE_PATH', 'OBJECT_PATH', 'EXPIRED', 'BUILDNUMBER', 'AUTOBVT']

    # Remove empty values
    for item in btlookup_src_output_attribute_dict:
        if not btlookup_src_output_attribute_dict[item]:
            removal_list.append(item)

    # Remove values that are not required for build request save
    for item in removal_list:
        try:
            del btlookup_src_output_attribute_dict[item]
        except KeyError:
            continue

    # Initial dictionary to hold build request save parameters
    buildrequestsave_src_input_dict = {"noauth": 1, "Remote": 1, "BuildType": "JOBTYPE", "AddRecord": 1,
                                       "R_ProjectName": "PROJECT", "R_Version": "VERSION",
                                       "R_ConfigurationType": "CONFIGTYPE",
                                       "R_ReleaseType": "RELEASETYPE", "R_Language": "LANGUAGE",
                                       "R_BuildMachine": server_machine}

    if btlookup_src_output_attribute_dict["BUILDTYPE"] == 'BUILD':
        buildrequestsave_src_input_dict["BuildType"] = 0
    else:
        buildrequestsave_src_input_dict["BuildType"] = 1
    del btlookup_src_output_attribute_dict["BUILDTYPE"]

    # Copy values from bt look up response to build request save dictionary
    for item in buildrequestsave_src_input_dict:
        try:
            temp = buildrequestsave_src_input_dict[item]
            buildrequestsave_src_input_dict[item] = btlookup_src_output_attribute_dict[
                buildrequestsave_src_input_dict[item]]
            del btlookup_src_output_attribute_dict[temp]
        except KeyError:
            continue

    # Copy the remaining attributes to build request save input dictionary
    buildrequestsave_src_input_dict.update(btlookup_src_output_attribute_dict)
    Log.info(buildrequestsave_src_input_dict)

    # Call the build request save API
    build_request_save_src_resp = run_build_request_save_test(buildrequestsave_src_input_dict)
    Log.info(build_request_save_src_resp)
    if not verify_status(build_request_save_src_resp.status_code):
        Log.info("Request failed. Exiting")
        exit(-1)

    # Extract Master ID from the response
    build_request_save_src_output_dic = extract_data_to_dict(build_request_save_src_resp.text)
    exp = "MASTERID=\d*"
    output = findall(exp, build_request_save_src_resp.text)
    t = output[0].split("=")
    masterid_dst = t[1]

    # Call the get status API
    getstatus_dst_response = run_get_bt_status_test(masterid_dst)
    if not verify_status(getstatus_dst_response.status_code):
        Log.info("Request failed. Exiting")
        exit(-1)

    # Extract data to dictionary
    getstatus_dst_attribute_dict = extract_data_to_dict(getstatus_dst_response.text)

    # Wait till the Build has passed or for max 5 hours
    counter = 0
    max_count = 300
    while (getstatus_dst_attribute_dict['CURRENTSTATUS'] != 'Build Passed') and (counter <= max_count):
        getstatus_dst_response = run_get_bt_status_test(masterid_dst)
        if not verify_status(getstatus_dst_response.status_code):
            Log.info("Request failed. Exiting")
            exit(-1)
        getstatus_dst_attribute_dict = extract_data_to_dict(getstatus_dst_response.text)
        Log.info("Waiting for the Build to pass")
        sleep(60)
        counter += 1

    # extracting the response into a dictionary
    btlookup_dst_input_dict = {"noauth": 1, "BuildsCount": 1, "Type": "JOBTYPE",
                               "ProjectName": "PROJECT", "BuildVersion": "VERSION", "BuildNumber": "BUILDNUMBER"}
    for item in btlookup_dst_input_dict:
        try:
            btlookup_dst_input_dict[item] = getstatus_dst_attribute_dict[btlookup_dst_input_dict[item]]
        except KeyError:
            continue
    Log.info(btlookup_dst_input_dict)

    # Extract source path
    btlookup_dst_resp = run_bt_look_up_test(btlookup_dst_input_dict)
    btlookup_dst_output_attribute_dict = extract_data_to_dict(btlookup_dst_resp.text)
    compare_path_dst = btlookup_dst_output_attribute_dict['SOURCE_PATH']

    comparepath_source = compare_path_src.rsplit('\\', 1)[0]
    comparepath_dest = compare_path_dst.rsplit('\\', 1)[0]
    Log.info(comparepath_source)
    Log.info(comparepath_dest)

    # Compare Files
    exp = ["[Ll][oO][gG]"]
    obj1 = CompareFiles()
    status = obj1.compare_directories(comparepath_source, comparepath_dest, exp, exp)
    Log.info(status)
