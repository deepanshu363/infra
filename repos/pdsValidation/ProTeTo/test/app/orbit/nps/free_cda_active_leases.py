__copyright__ = "Copyright 2020, McAfee"
__author__ = "Mayank_Mishra@McAfee.com"

import argparse
import json
import os
import sys

from lib.cda.api.services import CdaApi
from utils.logger import Log
from utils.proteto_exception import ProtetoException
from test.cda_portal_cred import CdaPortalCred
from test.app.radar.config.get_radar_cred import RadarCred
from time import sleep
from test.app.orbit.nps.config import windows_config_id, linux_config_id, osx_config_id, config_name, cda_environment, \
    mock_free_lease

"""
This python file helps to free multiple CDA leases.

It creates a log file (contains the details of all the GUIDs called for freeLease API and response of API call)
This script has an extra validation step to make sure that the lease which it is trying to remove the intended one.
For this first of all it call getJobStatus API and compares the GUID in response with GUID which and the Config_ID 
& Config_Name from the response to one in config.py 

This script take multiple parameters like:
    1. -f / --file_name_pattern (string) (required) => Input file path which has all the GUIDs.
        File should have GUID as dictionary.
        For example:
            {"JobGuid": "<GUID_VALUE>", "IP": "<IP_VALUE>"}
            {"JobGuid": "<GUID_VALUE>", "IP": "<IP_VALUE>"} ... so on
            or
            {"JobGuid": "<GUID_VALUE>"}
            {"JobGuid": "<GUID_VALUE>"} .... so on
    2. -o / --out_file (string) => Output file name. Defaults to free_leases_response.log    

How to execute this script:
    To see help options =>
        python fetch_guids.py -h [This will show the usage for this script]
    Sample execution
        python free_cda_active_leases.py -f "C:\\Orbit\\NPS\\GUIDS.log" -o free_leases_response.log
        python free_cda_active_leases.py -f "C:\\Orbit\\NPS\\GUIDS.log"         
"""

out_file = ""


def fetch_lease_status(job_guid, cda_api_obj):
    """
    This method fetches the job status for a given GUID by calling getJobStatus API. It is basically designed to fetch
    lease details of POD in CDA and compare GUId, Config ID and Config Name, if everything matches then
    remove the lease by calling freeLease API else skip and exit the program.

    After getting job status it compares the GUID from response with the provided GUID.
    It also compare that the Config_ID should be 28934 and Config_Name should be Orbit Base Config.

    Args:
        job_guid (string): Lease GUID to verify/compare the deails mentioned in config.py
        cda_api_obj (lib.cda.api.services.CdaApi): CDA API Object

    Returns:
        None

    """
    config_id_list = [windows_config_id, linux_config_id, osx_config_id]
    return_response = cda_api_obj.get_job_status(job_guid)
    if isinstance(return_response, (ProtetoException, int)) or not return_response['response']['Request_Ref_Id']:
        raise ProtetoException(return_response)
    response_guid = return_response['response']['Request_Ref_Id']
    response_config_id = return_response['response']['Content']['Config_ID']
    response_config_name = return_response['response']['Content']['Config_Name']
    response_pod_number = return_response['response']['Content']['Pod_Number']

    if response_guid == job_guid and response_config_id in config_id_list and \
            response_config_name in config_name:
        Log.info("\n\nGUID/Config_ID/Config_Name matches with the one provided in Config.py...")
        Log.info("\nProceeding to free the lease...")
        msg = "Will remove lease with GUID: {0} where Config ID is : {1} and " \
              "Config Name is: {2}".format(response_guid, response_config_id, response_config_name)
        msg += "\nProvided guid has returned the Orbit Config ID and Name, proceeding with freeing up " \
               "lease with guid: {0}".format(response_guid)
        msg += "\nPod Number is: {0}".format(response_pod_number)
        write_to_file(msg)
        # call free_leases() and pass the GUID
        free_lease_response = free_leases(response_guid, cda_api_obj=cda_api_obj, mock=mock_free_lease)
        write_to_file(add_separator=True)
        if isinstance(return_response, ProtetoException):
            Log.error("Free Lease failed with error {}.".format(free_lease_response))
        else:
            Log.info("Free Lease for guid: {0} is successfully Completed.".format(response_guid))
    else:
        Log.info("GUID/Config_ID/Config_Name doesn't match with the one provided in Config.py")
        Log.info("exiting...")
        sys.exit()


def free_leases(lease_guid, cda_api_obj, mock=True):
    """
    This method take GUID and calls freeLease API to free the lease.
    Args:
        lease_guid (string): Job GUID to remove the lease
        cda_api_obj (lib.cda.api.services.CdaApi): CDA API Object
        mock (boolean): mock freeing of lease(s)

    Returns:
        ProtetoException when there is an error

    """
    try:
        if mock:
            Log.info("\n\n(Mocking) Freeing Lease with GUID: {0}\n".format(lease_guid))
            write_to_file(data="Free Lease API Response: \n")
            mock_msg = "(mock_free_lease) Hello...! It's a sample response from free lease API call"
            mock_msg += "\nYour lease against the provided GUID has been destroyed now"
            write_to_file(data=mock_msg)
        else:
            Log.info("\n\nFreeing Lease with GUID: {0}".format(lease_guid))
            free_lease_response = cda_api_obj.free_lease(lease_guid)
            if isinstance(free_lease_response, (ProtetoException, int)) or not free_lease_response['status']:
                raise ProtetoException(free_lease_response)
            write_to_file(data="Free Lease API Response: \n")
            write_to_file(data=free_lease_response)
            sleep(10)
    except Exception as err:
        return ProtetoException("Error while calling free_lease API. {}".format(err))


def write_to_file(data=None, add_separator=False):
    file_to_write = open(out_file, "a+")
    if data is not None:
        file_to_write.write(str(data))
        file_to_write.write("\n")
    if add_separator:
        file_to_write.write("--" * 100)
        file_to_write.write("\n\n")
    file_to_write.close()


def fetch_data_from_file(file_path):
    """
    This method fetches the GUID from the provided file and create a list of GUID.
    Args:
        file_path (string): Path to the file which has list of GUIDs stored in JSON format.

    Returns:
        List of GUIDs.
    """
    if not os.path.exists(file_path):
        Log.info("File {0} doesn't exists, please check...!".format(file_path))
        Log.info("exiting...")
        sys.exit()
    file_data = open(file_path)
    lines = file_data.readlines()
    leases_guid_list = []
    for each_line in lines:
        result = json.loads(each_line)
        leases_guid_list.append(result['JobGuid'])
    Log.info(leases_guid_list)

    write_to_file(data="List of GUIDs to be removed:")
    write_to_file(data=leases_guid_list, add_separator=True)
    return leases_guid_list


def validate_cli():
    parser = argparse.ArgumentParser(description='Inputs for freeing up leases by reading GUIDs from a log file')

    parser.add_argument("-f", "--file_path", required=True, type=str,
                        help="(string) Input file path which has all the GUIDs.")
    parser.add_argument("-o", "--out_file", required=False, type=str,
                        help="(string) Outfile name. Defaults to free_leases_response.log")
    cli_input = parser.parse_args()
    return cli_input


def free_lease_main():
    global out_file

    # Use RadarCred for freeing up lease, this service account has been added as additional author for Orbit Config
    # This cred will be able to free up the leases (Uncomment next line when needed)
    username, password = RadarCred.get_cred()
    api_object = CdaApi(username, password, environment=cda_environment)

    # Set input file name, path separator to be used later in the script
    input_file = cli_args.file_path
    path_separator = "\\"
    if sys.platform.startswith('linux'):
        path_separator = "/"

    input_file_dir_list = cli_args.file_path.split(path_separator)
    input_file_dir = cli_args.file_path.replace(input_file_dir_list[len(input_file_dir_list) - 1], "")
    out_file = cli_args.out_file if cli_args.out_file is not None else "free_leases_response.log"

    Log.info("\n********************")
    Log.info("Executing Script: free_cda_active_leases.py")

    # Check if the output file already exists in the directory, if exists: remove it
    if os.path.exists(input_file_dir + path_separator + out_file):
        Log.info("File: \"{0}\" exists in \"{1}\", removing the file...".format(out_file, input_file_dir))
        os.remove(input_file_dir + path_separator + out_file)

    os.chdir(input_file_dir)
    # Get all the GUIDs from file as a list
    job_guid_list = fetch_data_from_file(file_path=input_file)

    # Iterate over the GUIDs list and call fetch lease status for each GUIDs
    for guid in job_guid_list:
        fetch_lease_status(job_guid=guid, cda_api_obj=api_object)
    Log.info("Stored free leases output log to: \"{0}\" inside directory: \"{1}\"".format(out_file, input_file_dir))
    api_object.close()


if __name__ == '__main__':
    cli_args = validate_cli()
    free_lease_main()
