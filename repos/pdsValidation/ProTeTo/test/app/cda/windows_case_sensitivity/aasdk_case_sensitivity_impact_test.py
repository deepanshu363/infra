__copyright__ = "Copyright 2020, McAfee"
__author__ = "balu_thomas@mcafee.com"

from utils.proteto_exception import ProtetoException
from utils.proteto_thread import ProtetoThread
from utils.logger import Log
from utils.power_shell_connection import PowerShellConnection
from lib.cda.api.services import CdaApi
from lib.cda.aasdk_api.services import AASDKApi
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
    '0ZZ Z.json': '0ZZ Z' * 10,
    '0zz z.JSON': '0zz z' * 10,
    '0Zz Z.jSon': '0Zz Z' * 10
}

known_bat_file_dict = {
    'a.bat': 'echo ' + 'a' * 10,
    'A.bat': 'echo ' + 'A' * 10,
    'aa.Bat': 'echo ' + 'aa' * 10,
    'aa.BAT': 'echo ' + 'aaBAT' * 10,
    '12a.bat': 'echo ' + '12a' * 10,
    '12A.bat': 'echo ' + '12A' * 10,
    'CDA123.bat': 'echo ' + 'CDA123' * 10,
    'cda123.bat': 'echo ' + 'cda123' * 10
}


def get_pod_info_dict(job_id):
    Log.info("-- get_pod_info_dict() --")
    cda_api_obj = None
    try:
        eportal_user, eportal_password = CdaPortalCred.get_cred()
        cda_api_obj = CdaApi(username=eportal_user, password=eportal_password)
        machines = cda_api_obj.get_pod_machines_info(job_id)
        machine_list = []
        for machine in machines:
            if machine['OS_Type'].lower() == 'windows':
                machine_name = machine['Machine_Name']
                if not [ex for ex in exclude_vm_list if ex.lower() in machine_name.lower()]:
                    machine_list.append(machine_name)
        pod_number = machine_list[0][:3]
        return_dict = {'machines': machine_list, 'pod_number': pod_number}
    except Exception as err:
        return_dict = ProtetoException("Error while trying to get POD Info. {0}".format(err))
    finally:
        if cda_api_obj is not None:
            cda_api_obj.get_http_connection().close()
    return return_dict


def make_client_folder_in_ctrl(pod_number, client_name):
    Log.info("-- make_client_folder_in_ctrl() --")
    ctrl = '{0}ctrl.cda.bea.lab'.format(pod_number)
    destination_folder = 'C:\\Automation\\ProTeTo_{0}'.format(client_name)
    con_obj = None
    try:
        con_obj = PowerShellConnection(ctrl, vm_username, vm_password)
        con_obj.connect()
        command = r'mkdir "{0}"'.format(destination_folder)
        output = con_obj.execute_cmd(command)
        if not output['status']:
            Log.error('{0}: {1}'.format(command, output['error']))
            if 'already exists' in str(output['error']).strip().lower():
                Log.info("The directory already exists, let us best delete it and create new one.")
                command = r'rmdir /S /Q "{0}"'.format(destination_folder)
                output = con_obj.execute_cmd(command)
                if not output['status']:
                    Log.error('{0}: {1}'.format(command, output['error']))
                    raise ProtetoException("Could not delete folder. {}".format(output['error']))
                Log.info("{0}: {1}".format(command, output['output']))
                command = r'mkdir "{0}"'.format(destination_folder)
                output = con_obj.execute_cmd(command)
                if not output['status']:
                    Log.error('{0}: {1}'.format(command, output['error']))
                    raise ProtetoException("Could not create folder. {}".format(output['error']))
                Log.info("{0}: {1}".format(command, output['output']))
            else:
                raise ProtetoException("Could not create folder. {}".format(output['error']))
        else:
            Log.info("{0}: {1}".format(command, output['output']))
        return_value = 0
    except Exception as err:
        return_value = ProtetoException(err)
    finally:
        if con_obj is not None:
            con_obj.disconnect()
    return return_value


def download_directory(pod_number, client_name):
    Log.info("-- download_directory() --")
    aasdk_obj = None
    try:
        aasdk_obj = AASDKApi(pod_number)
        response = aasdk_obj.download_directory(client_name, new_directory,
                                                'C:\\Automation\\ProTeTo_{0}'.format(client_name))
        if not response['status']:
            return_value = \
                ProtetoException('Error while downloading directory to {0}. {1}'.format(client_name,
                                                                                        response['response']))
        else:
            return_value = 0
    except Exception as err:
        return_value = ProtetoException(err)
    finally:
        if aasdk_obj is not None:
            aasdk_obj.get_http_connection().close()
    return return_value


def download_file(pod_number, client_name):
    Log.info("-- download_file() --")
    aasdk_obj = None
    return_value = None
    try:
        aasdk_obj = AASDKApi(pod_number)
        for file in known_file_dict:
            response = aasdk_obj.download_file(client_name, new_directory + '\\' + file,
                                               'C:\\Automation\\ProTeTo_{0}\\{1}'.format(client_name, file))
            if not response['status']:
                return_value = \
                    ProtetoException('Error while downloading file to {0}. {1}'.format(client_name,
                                                                                       response['response']))
                break
        if not return_value:
            return_value = 0
    except Exception as err:
        return_value = ProtetoException(err)
    finally:
        if aasdk_obj is not None:
            aasdk_obj.get_http_connection().close()
    return return_value


def execute_async_test(pod_number, client_name):
    Log.info("-- execute_async_test() --")
    aasdk_obj = None
    return_value = None
    try:
        aasdk_obj = AASDKApi(pod_number)
        for file in known_bat_file_dict:
            command = new_directory + "\\" + file
            response = aasdk_obj.execute_async(client_name, command, timeout=60, prepend_command=True)
            if not response['status']:
                Log.error('Error while executing file in {0}. {1}'.format(client_name, response['response']))
                return_value = 1
                continue
            pid = response['response']["PID"]
            start_time = response['response']["startTime"]
            sleep(2)
            response = aasdk_obj.get_execute_status(client_name, pid, start_time)
            if not response['status']:
                Log.error('Error while getting the status of executing file in {0}. {1}'.format(client_name,
                                                                                                response['response']))
                return_value = 1
                continue
            stdout = response['response']['stdOut'].strip().split("\n")[-1]
            expected_stdout = known_bat_file_dict[file].strip().replace("echo ", "")
            if stdout != expected_stdout:
                Log.error("The output of {0} is not as expected in {1}."
                          " Expected {2}, got {3}".format(file, client_name, expected_stdout, stdout))
                return_value = 1
            else:
                Log.info("The output of {0} is as expected in {1}."
                         " Expected {2}, got {3}".format(file, client_name, expected_stdout, stdout))

        if not return_value:
            return_value = 0
    except Exception as err:
        return_value = ProtetoException(err)
    finally:
        if aasdk_obj is not None:
            aasdk_obj.get_http_connection().close()
    return return_value


def validate_download_folder_in_ctrl(pod_number, client_name):
    Log.info("-- validate_download_folder_in_ctrl() --")
    ctrl = '{0}ctrl.cda.bea.lab'.format(pod_number)
    destination_folder = 'C:\\Automation\\ProTeTo_{0}'.format(client_name)
    con_obj = None
    return_data = []
    try:
        con_obj = PowerShellConnection(ctrl, vm_username, vm_password)
        con_obj.connect()
        for file in known_file_dict:
            file_path = r'"{0}\{1}"'.format(destination_folder, file)
            command = r'type {0}'.format(file_path)
            output = con_obj.execute_cmd(command)
            if not output['status']:
                Log.error('{0}: {1}'.format(command, output['error']))
                return_data.append(ProtetoException("Could not read the file {0}."
                                                    " {1}".format(file_path, output['error'])))
            else:
                Log.info("{0}: {1}".format(command, output['output']))
                content = output['output'].strip().split('\n')[-1]
                if content != known_file_dict[file]:
                    return_data.append(ProtetoException("Content of the file {0} not as expected."
                                                        " Got {1}, expected {2}".format(file_path, content,
                                                                                        known_file_dict[file])))
    except Exception as err:
        return_data = ProtetoException(err)
    finally:
        if con_obj is not None:
            con_obj.disconnect()
    return return_data


def execute_aasdk_test(job_id, thread_count):
    Log.info("-- execute_aasdk_test() --")
    pod_info_dict = get_pod_info_dict(job_id)
    if isinstance(pod_info_dict, ProtetoException):
        return pod_info_dict

    return_value = 0
    try:
        pod_number = pod_info_dict['pod_number']

        for machine in pod_info_dict['machines']:
            response = make_client_folder_in_ctrl(pod_number, machine)
            if isinstance(response, ProtetoException):
                raise response
        thread_dict = split_data_for_threads(thread_count, pod_info_dict['machines'])
        flag = True
        tc_id = result_obj.add_test_case("AASDK_DOWNLOAD_DIR")
        for loop in thread_dict.keys():
            thread_list = []
            for vm in thread_dict[loop]:
                thread = ProtetoThread(target=download_directory, name='download_dir_{0}'.format(vm),
                                       args=(pod_number, vm))
                thread_list.append(thread)
                thread.start()
            for thread in thread_list:
                value = thread.join()
                if isinstance(value, ProtetoException):
                    flag = False
                    Log.error("Error in thread {0}. {1}".format(thread.getName(), value))
        if not flag:
            Log.critical("Download Directory API Call Failed in some thread")
            result_obj.update_test_case_status(tc_id, 'Fail')
            return_value = 1
        else:
            result_obj.update_test_case_status(tc_id, 'Pass')

        tc_id = result_obj.add_test_case('VERIFY_AASDK_DOWNLOAD_DIR')
        for machine in pod_info_dict['machines']:
            return_data = validate_download_folder_in_ctrl(pod_number, machine)
            if isinstance(return_data, ProtetoException):
                Log.critical("Error in validating download folder in {0}. {1}".format(machine, return_data))
                result_obj.update_test_case_status(tc_id, "Fail")
                return_value = 1
            elif not return_data:
                Log.info("Verified Download Folder API")
                result_obj.update_test_case_status(tc_id, "Pass")
            else:
                Log.error("There were errors in Verification of Download Folder API")
                result_obj.update_test_case_status(tc_id, "Fail")
                return_value = 1

        for machine in pod_info_dict['machines']:
            response = make_client_folder_in_ctrl(pod_number, machine)
            if isinstance(response, ProtetoException):
                raise response
        thread_dict = split_data_for_threads(thread_count, pod_info_dict['machines'])
        flag = True
        tc_id = result_obj.add_test_case("AASDK_DOWNLOAD_FILE")
        for loop in thread_dict.keys():
            thread_list = []
            for vm in thread_dict[loop]:
                thread = ProtetoThread(target=download_file, name='download_file_{0}'.format(vm),
                                       args=(pod_number, vm))
                thread_list.append(thread)
                thread.start()
            for thread in thread_list:
                value = thread.join()
                if isinstance(value, ProtetoException):
                    flag = False
                    Log.error("Error in thread {0}. {1}".format(thread.getName(), value))
        if not flag:
            Log.critical("Download File API Call Failed in some thread")
            result_obj.update_test_case_status(tc_id, "Fail")
            return_value = 1
        else:
            result_obj.update_test_case_status(tc_id, "Pass")

        tc_id = result_obj.add_test_case("VERIFY_AASDK_DOWNLOAD_FILE")
        for machine in pod_info_dict['machines']:
            return_data = validate_download_folder_in_ctrl(pod_number, machine)
            if isinstance(return_data, ProtetoException):
                Log.critical("Error in validating download file in {0}. {1}".format(machine, return_data))
                result_obj.update_test_case_status(tc_id, "Fail")
                return_value = 1
            elif not return_data:
                Log.info("Verified Download File API")
                result_obj.update_test_case_status(tc_id, "Pass")
            else:
                Log.error("There were errors in Verification of Download File API")
                result_obj.update_test_case_status(tc_id, "Fail")
                return_value = 1

        thread_dict = split_data_for_threads(thread_count, pod_info_dict['machines'])
        flag = True
        tc_id = result_obj.add_test_case("AASDK_EXECUTE_ASYNC")
        for loop in thread_dict.keys():
            thread_list = []
            for vm in thread_dict[loop]:
                thread = ProtetoThread(target=execute_async_test, name='execute_file_{0}'.format(vm),
                                       args=(pod_number, vm))
                thread_list.append(thread)
                thread.start()
            for thread in thread_list:
                value = thread.join()
                if isinstance(value, ProtetoException):
                    flag = False
                    Log.error("Error in thread {0}. {1}".format(thread.getName(), value))
        if not flag:
            Log.critical("Execute Async Test Failed in some thread")
            result_obj.update_test_case_status(tc_id, "Fail")
            return_value = 1
        else:
            Log.info("Execute Async Test Passed")
            result_obj.update_test_case_status(tc_id, "Pass")

    except Exception as err:
        return_value = ProtetoException("Exception  while executing AASDK Tests. {0}".format(err))
    finally:
        return return_value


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
        for file in known_bat_file_dict:
            command = r'echo {0} > "{1}\{2}"'.format(known_bat_file_dict[file], new_directory, file)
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
        Log.info("Now let us execute some of the known files and check the contents are good as per the input.")
        for file in known_bat_file_dict:
            command = r'"{0}\{1}"'.format(new_directory, file)
            output = con_obj.execute_cmd(command)
            if not output['status']:
                Log.error('{0}: {1}'.format(command, output['error']))
                raise ProtetoException("Could not execute file. {}".format(output['error']))
            Log.info("{0}: {1}".format(command, output['output']))
            content = output['output'].strip().split("\n")[-1]
            expected = known_bat_file_dict[file].replace('echo ', '')
            if content != expected:
                Log.critical(r'Return value of the file {0}\{1} is not'
                             r' as expected. Got {2}, expected {3}'.format(new_directory, file, content, expected))
                return_value = 1

        if return_value != 1:
            Log.info("All the known file contents/return value looked good.")
            return_value = 0
        else:
            return_value = ProtetoException("There were some error while executing command in {0)".format(vm_ip))
    except Exception as err:
        return_value = ProtetoException("Exception while executing commands in {0}. {1}".format(vm_ip, err))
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
        eportal_user, eportal_password = CdaPortalCred.get_cred()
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


def main(input_data):
    if input_data.configId:
        Log.info("Lets Lease the config {0}".format(input_data.configId))
        tc_id = result_obj.add_test_case("LEASE_CONFIG")
        job_id = lease_config(input_data.configId)
        if isinstance(job_id, ProtetoException):
            result_obj.update_test_case_status(tc_id, 'Fail')
            Log.error("Leasing the config failed. {}".format(job_id))
            return 1
        result_obj.update_test_case_status(tc_id, 'Pass')
        input_data.jobId = job_id
    tc_id = result_obj.add_test_case("GET_VM_IP_LIST")
    vm_ip_list = get_vm_ip_list(input_data.jobId)
    if isinstance(vm_ip_list, ProtetoException):
        result_obj.update_test_case_status(tc_id, 'Fail')
        Log.error("Exception while getting the list of VM IPs in the POD. {}".format(vm_ip_list))
        return 1
    result_obj.update_test_case_status(tc_id, 'Pass')
    thread_dict = split_data_for_threads(input_data.threadCount, vm_ip_list)
    flag = True
    tc_id = result_obj.add_test_case('EXECUTE_VM_COMMANDS')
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
                flag = False
            else:
                Log.info("Test in {0} passed".format(thread_name))
    if not flag:
        result_obj.update_test_case_status(tc_id, 'Fail')
        Log.critical("Setting up Case Sensitivity in the clients failed, we will not continue.")
        return 1
    result_obj.update_test_case_status(tc_id, "Pass")

    aasdk_test_status = execute_aasdk_test(input_data.jobId, input_data.threadCount)
    if isinstance(aasdk_test_status, ProtetoException):
        Log.critical("There was an Exception while executing the AASDK tests. {0}".format(aasdk_test_status))
        return 1
    elif aasdk_test_status == 1:
        Log.critical("There were some errors in few clients. Please check the log for the errors.")
        return 1
    else:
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
    result_obj = TestResults(test_suite_name='AASDK_Win_CS_Impact_test')
    if main(args):
        result_obj.set_test_suite_status('Fail')
        result_obj.save_test_results(publish=True)
        exit(1)
    else:
        result_obj.set_test_suite_status('Pass')
        result_obj.save_test_results(publish=True)
        exit(0)
    Log.info('---------------------------------------- Done ----------------------------------------')
