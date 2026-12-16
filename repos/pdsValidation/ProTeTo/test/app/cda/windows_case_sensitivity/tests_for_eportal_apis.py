__copyright__ = "Copyright 2020, McAfee"
__author__ = "balu_thomas@mcafee.com"

from utils.proteto_exception import ProtetoException
from utils.proteto_thread import ProtetoThread
from utils.logger import Log
from utils.power_shell_connection import PowerShellConnection
from lib.cda.api.services import CdaApi
from test.app.cda.sanity_tests.input_config.cda_portal_cda_viewer import CdaPortalCred
from utils.test_result import TestResults

import argparse
from time import sleep
from datetime import datetime

exclude_vm_list = ['epo', 'ctrl', 'sql']
vm_username = "cdaauto@cda.bea.lab"
vm_password = "cdaauto"
new_directory = r'C:\Automation\ProTeTo_Test_Folder'
known_file_dict = {
    'a.txt': 'a' * 10,
    'A.txt': 'A' * 10,
    'aA_Aa.txt': 'aA_Aa' * 10,
    'aa_aa.txt': 'aa_aa' * 10,
    'a123.exe': 'a123' * 10,
    'A123.exe': 'A123' * 10,
    'A123.EXE': 'A123' * 10,
    '0ZZ_Z.json': '0ZZ Z' * 10,
    '0zz_z.JSON': '0zz z' * 10,
    '0Zz_Z.jSon': '0Zz Z' * 10
}
eportal_user, eportal_password = CdaPortalCred.get_cred()

def execute_commands_in_vms(vm_ip):
    Log.info("-- execute_commands_in_vms() --")
    con_obj = None
    return_value = None
    try:
        con_obj = PowerShellConnection(ip=vm_ip, username=vm_username, password=vm_password)
        con_obj.connect()
        command = 'hostname'
        output = con_obj.execute_cmd(command)
        Log.info("{0}: {1}".format(command, output['output'].strip()))
        Log.info('----\n\t\tEnquire Case Sensitivity\n----')
        command = r'reg query HKLM\SYSTEM\CurrentControlset\Control\FileSystem /v NtfsEnableDirCaseSensitivity'
        output = con_obj.execute_cmd(command)
        Log.info('----\n\t\tResponse of Case Sensitivity Enquire: {}\n----'.format(output))
        if not output['status']:
            Log.error("Case Sensitivity is Not Added in Registry.\n\t{0}".format(output['error']))
            Log.info("Add the registry value to enable Case Sensitivity.")
            command = r'reg add HKLM\SYSTEM\CurrentControlset\Control\FileSystem /v ' \
                      r'NtfsEnableDirCaseSensitivity /d 3'
            output = con_obj.execute_cmd(command)
            if not output['status']:
                Log.error('{0}: {1}'.format(command, output['error']))
                raise ProtetoException("Could not set NtfsEnableDirCaseSensitivity "
                                       "registry value. {}".format(output['error']))
        elif not str(output['output']).strip().endswith(r'REG_SZ    3'):
            Log.info("The registry value is not correct, setting NtfsEnableDirCaseSensitivity with value 3")
            command = r'reg add HKLM\SYSTEM\CurrentControlset\Control\FileSystem /v ' \
                      r'NtfsEnableDirCaseSensitivity /d 3 /f'
            output = con_obj.execute_cmd(command)
            if not output['status']:
                Log.error('{0}: {1}'.format(command, output['error']))
                raise ProtetoException("Could not set NtfsEnableDirCaseSensitivity "
                                       "registry value. {}".format(output['error']))
        else:
            Log.info("{0}: {1}".format(command, output['output']))
        Log.info(r"Registry Key Looks Good or We set the key. "
                 r"Now lets create a folder under {}".format(new_directory))

        command = r'mkdir "{0}"'.format(new_directory)
        output = con_obj.execute_cmd(command)
        if not output['status']:
            Log.error('{0}: {1}'.format(command, output['error']))
            if 'already exists' in str(output['error']).strip().lower():
                Log.info("The directory already exists, let us best delete it and create new one.")
                command = r'rmdir /S /Q "{0}"'.format(new_directory)
                output = con_obj.execute_cmd(command)
                if not output['status']:
                    Log.error('{0}: {1}'.format(command, output['error']))
                    raise ProtetoException("Could not delete folder. {}".format(output['error']))
                Log.info("{0}: {1}".format(command, output['output']))
                command = r'mkdir "{0}"'.format(new_directory)
                output = con_obj.execute_cmd(command)
                if not output['status']:
                    Log.error('{0}: {1}'.format(command, output['error']))
                    raise ProtetoException("Could not create folder. {}".format(output['error']))
                Log.info("{0}: {1}".format(command, output['output']))
            else:
                raise ProtetoException("Could not create folder. {}".format(output['error']))
        else:
            Log.info("{0}: {1}".format(command, output['output']))

        Log.info("Now let us enable case sensitivity in the new folder.")
        command = r'fsutil.exe file setCaseSensitiveInfo "{0}" enable'.format(new_directory)
        output = con_obj.execute_cmd(command)
        if not output['status']:
            Log.error('{0}: {1}'.format(command, output['error']))
            raise ProtetoException("Could not create folder. {}".format(output['error']))
        Log.info("{0}: {1}".format(command, output['output']))

        Log.info("Folder is enabled for case sensitivity, now lets create some files under it. (Know files)")
        for file in known_file_dict:
            command = r'echo {0} > "{1}\{2}"'.format(known_file_dict[file], new_directory, file)
            output = con_obj.execute_cmd(command)
            if not output['status']:
                Log.error('{0}: {1}'.format(command, output['error']))
                raise ProtetoException("Could not create file. {}".format(output['error']))
            Log.info("{0}: {1}".format(command, output['output']))
        Log.info("We have created all know files under the directory {0}".format(new_directory))
        Log.info("Now let us read the known files and check the contents are good as per the input.")
        for file in known_file_dict:
            command = r'type "{0}\{1}"'.format(new_directory, file)
            output = con_obj.execute_cmd(command)
            if not output['status']:
                Log.error('{0}: {1}'.format(command, output['error']))
                raise ProtetoException("Could not read file. {}".format(output['error']))
            Log.info("{0}: {1}".format(command, output['output']))
            if output['output'].strip() != known_file_dict[file]:
                Log.critical(r'Content of the file {0}\{1} is not as expected.'.format(new_directory, file))
                return_value = 1

        if return_value != 1:
            Log.info("All the known file contents looked good.")
            return_value = 0
    except Exception as err:
        return_value = ProtetoException("Error while executing commands in {0}. {1}".format(vm_ip, err))
    finally:
        if con_obj is not None:
            con_obj.disconnect()
        return return_value


def split_data_for_threads(thread_count, input_list):
    return_dict = {}
    step_count = 0
    for i in range(0, len(input_list), thread_count):
        return_dict[step_count] = input_list[i:i + thread_count]
        step_count += 1
    return return_dict


def get_vm_ip_list(job_id):
    Log.info("-- get_vm_ip_list() --")
    cda_api_obj = None
    return_value = ''
    try:

        cda_api_obj = CdaApi(username=eportal_user, password=eportal_password)
        machines = cda_api_obj.get_pod_machines_info(job_id)
        vm_ip_list = []
        for machine in machines:
            if machine['OS_Type'].lower() == 'windows':
                machine_name = machine['Machine_Name']
                if not [ex for ex in exclude_vm_list if ex.lower() in machine_name.lower()]:
                    vm_ip_list.append(machine['IP'])
        return_value = vm_ip_list
    except Exception as err:
        return_value = ProtetoException(err)
    finally:
        if cda_api_obj is not None:
            cda_api_obj.get_http_connection().close()
        return return_value


def wait_till_lease_job_completes(job_id):
    Log.info("-- wait_till_lease_job_completes() --")
    cda_api_obj = None
    return_value = ''
    try:
        Log.info("Wait for the Lease job to Complete. Max wait period is 2 hours.")
        sleep(5)
        start_time = datetime.now()
        eportal_user, eportal_password = CdaPortalCred.get_cred()
        cda_api_obj = CdaApi(username=eportal_user, password=eportal_password)
        while True:
            job_status_response = cda_api_obj.get_job_status(job_id)
            response_string = ''
            if isinstance(job_status_response, dict) and 'response' in job_status_response:
                response_string = job_status_response.get('response')
            if job_status_response == 1 or not job_status_response.get('status'):
                raise ProtetoException("Error while checking job status. {}".format(response_string))
            job_status_response = job_status_response.get('response')
            job_status = job_status_response.get('Content').get('Job_Status')
            if job_status.lower() == 'completed_with_error':
                raise ProtetoException("The lease job failed with error. {}".format(response_string))
            if job_status.lower() == 'completed':
                break
            if (datetime.now() - start_time).total_seconds() > 7200:
                raise ProtetoException("Timeout while waiting for the job to complete.")
            sleep(300)
        Log.info("Lease Job Completed")
        return_value = 0
    except Exception as err:
        return_value = ProtetoException("Error while getting the job status. {}".format(err))
    finally:
        if cda_api_obj is not None:
            cda_api_obj.get_http_connection().close()
        return return_value


def lease_config(config_id):
    Log.info("-- lease_config() --")
    cda_api_obj = None
    return_value = ''
    try:
        input_dict = {"Config_Id": config_id, "Execute_Inputs": {"Type": "LEASE"}}
        eportal_user, eportal_password = CdaPortalCred.get_cred()
        cda_api_obj = CdaApi(username=eportal_user, password=eportal_password)
        lease_response = cda_api_obj.create_pod(input_dict)
        if lease_response == 1 or not lease_response.get('status'):
            response_string = ''
            if isinstance(lease_response, dict) and 'response' in lease_response:
                response_string = lease_response.get('response')
            raise ProtetoException("Error while leasing the config {0}. {1}".format(config_id, response_string))
        lease_response = lease_response.get('response')
        create_job_id = lease_response.get('Content').get('JobGuid')
        Log.info("Lease JOB GUID: " + str(create_job_id))
        status = wait_till_lease_job_completes(create_job_id)
        if isinstance(status, ProtetoException):
            raise status
        return_value = create_job_id
    except Exception as err:
        return_value = ProtetoException("Error while calling createPod API. {}".format(err))
    finally:
        if cda_api_obj is not None:
            cda_api_obj.get_http_connection().close()
        return return_value


def verify_execute_async_api(vm_ip_list, job_id):
    hostnames = []
    con_obj = None
    return_value = None
    test_result_obj = TestResults(test_suite_name='Test for ePortal ExecuteASync API')
    try:
        for machine in vm_ip_list:
            con_obj = PowerShellConnection(ip=machine, username=vm_username, password=vm_password)
            con_obj.connect()
            command = 'hostname'
            output = con_obj.execute_cmd(command)
            Log.info("{0}: {1}".format(command, output['output'].strip()))
            hostnames.append(output['output'][0:-2])
            pod_num = output['output'][:3]
            ctrl_name = pod_num + "CTRL"
            Log.info("POD NUM: {0}, CTRL HOSTNAME: {1}".format(pod_num, ctrl_name))
            Log.info("List of hostnames for excute async api tests{}".format(hostnames))

        for host in hostnames:
            for file_name, content in known_file_dict.items():
                step_id = test_result_obj.add_test_case('Read the data from the file {}'.format(file_name))
                input_execute_async = {"podNumber": pod_num, "jobGuid":job_id, "commandLine": r"type C:\Automation\ProTeTo_Test_Folder\{}".format(file_name),
                 "hostName": host}
                cda_api_object = CdaApi(eportal_user, eportal_password)
                result = cda_api_object.execute_async(input_execute_async)
                input_wait_for_execute_status = { "podNumber": pod_num, "jobGuid": job_id,
                                                  "startTime": result['response']['startTime'], "pid": result['response']['PID'], "timeOut": 60, "hostName" : host}
                result = cda_api_object.wait_for_execute_status(input_wait_for_execute_status)
                if result['response']['result'][:-1] == content:
                    test_result_obj.update_test_case_status(step_id, 'Pass')
                    Log.info("Response matching with the expected {}".format(content))
                else:
                    test_result_obj.update_test_case_status(step_id, 'Fail')
                    Log.error("Response {0} not matching with the expected {1}".format( result['response']['result'], content))
        Log.info("Test Results Data: {}".format(test_result_obj.save_test_results()))
        if test_result_obj.get_final_test_suite_result() == "Fail":
            return_value = 1

    except Exception as err:
        test_result_obj.update_test_case_status(step_id, 'Fail')
        Log.info("Test Results Data: {}".format(test_result_obj.save_test_results()))
        return_value = ProtetoException("Error while running ExecuteAsync Tests {}".format(err))
    finally:
        if con_obj is not None:
            con_obj.disconnect()
        return return_value


def main(input_data):
    if input_data.configId:
        Log.info("Lets Lease the config {0}".format(input_data.configId))
        job_id = lease_config(input_data.configId)
        if isinstance(job_id, ProtetoException):
            Log.error("Leasing the config failed. {}".format(job_id))
            return 1
        input_data.jobId = job_id
    vm_ip_list = get_vm_ip_list(input_data.jobId)
    if isinstance(vm_ip_list, ProtetoException):
        Log.error("Exception while getting the list of VM IPs in the POD. {}".format(vm_ip_list))
        return 1
    thread_dict = split_data_for_threads(input_data.threadCount, vm_ip_list)
    for loop in thread_dict.keys():
        thread_list = []
        for vm in thread_dict[loop]:
            thread = ProtetoThread(target=execute_commands_in_vms, name='{0}'.format(vm), args=(vm,))
            thread_list.append(thread)
            thread.start()
        for thread in thread_list:
            thread_status = thread.join()
            thread_name = thread.getName()
            if isinstance(thread_status, ProtetoException) or thread_status is None:
                Log.error("Error in thread {0}. {1}".format(thread_name, thread_status))
            else:
                Log.info("Test in {0} passed".format(thread_name))

    response = verify_execute_async_api(vm_ip_list, job_id)
    if response == 1 or response is isinstance(ProtetoException):
        return 1
    return 0


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description='Provide either a Config ID to create lease or'
                                                 ' JOB ID of an active lease')
    group = parser.add_mutually_exclusive_group(required=True)
    group.add_argument("--configId", "-c", required=False, type=int,
                       help="The Config that needs to be leased and test should be executed.")
    group.add_argument("--jobId", "-j", required=False, type=str,
                       help="The Lease JOB GUID of the POD against which the tool should run.")
    parser.add_argument("--threadCount", "-t", type=int, required=False,
                        help="Maximum Number of threads to be used in the execution. Default will be 5",
                        default=5)
    args = parser.parse_args()

    Log.info('------------------------------ Starting Tool ------------------------------')
    main(args)
    Log.info('---------------------------------------- Done ----------------------------------------')
