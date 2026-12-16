__copyright__ = "Copyright 2021, McAfee"
__author__ = "balu_thomas@mcafee.com"

from utils.logger import Log
from utils.test_result import TestResults
from utils.proteto_exception import ProtetoException
from utils.ssh_connection import SshConnection
from utils.power_shell_connection import PowerShellConnection

from lib.cda.bls.services import BLSApi
from lib.cda.api.services import CdaApi
from lib.cda.aasdk_api.services import AASDKApi

from test.app.cda.unit_tests.input_config.cda_portal_cda_viewer import CdaPortalCred

from time import sleep
from datetime import datetime
from copy import deepcopy
import os
import argparse

PRODUCTS = {'EPSetup_Full': {'id': 31, 'items': ['AIDe_ENDP_GS_1000', 'AIDe_ENDP_ADR', 'AIDe_ENDP_AM_1000',
                                                 'AIDe_ENDP_FW_META', 'AIDe_ENDP_WP_1000', 'AIDe_JTIClientMETA',
                                                 'AIDp_ENDP_GS_1070', 'AIDp_ENDP_AM_1070', 'AIDp_ENDP_FW_1070',
                                                 'AIDp_ENDP_WP_1070', 'AIDp_ENDPATP_1070']},
            'ENS-L-AM': {'id': 70070119, 'items': ['AIDp_ENDP_AM_1060LYNX']},
            'ENS-L-GS': {'id': 70070119, 'items': ['AIDp_ENDP_GS_1060LYNX']},
            'ENDPL_LICbld': {'id': 70070120, 'items': ['AIDe_ENDPL_LIC']},
            'MSC-Entr': {'id': 70070123, 'items': ['AIDp_ENDP_AM_1070MACX', 'AIDp_ENDP_FW_1070MACX',
                                                   'AIDp_ENDP_WP_1070MACX', 'AIDp_ENDPATP_1070MACX']},
            'ENDPM_LICbld': {'id': 70070124, 'items': ['AIDe_ENDPM_LIC']},
            'MA': {'id': 32, 'items': ['AIDe_EPOAGENTMETA', 'AIDp_EPOAGENT3000', 'AIDp_EPOAGENT3000META',
                                       'AIDp_EPOAGENT5000META', 'AIDp_EPOAGENT3700LYNX',
                                       'AIDp_EPOAGENT3700MACX', 'AIDp_EPOAGENT4600MLOS']}
            }

WINDOWS_USER = 'cdaauto'
WINDOWS_PASSWORD = 'cdaauto'
LINUX_USER = 'appsadm'
LINUX_PASSWORD = 'welcome'
MAC_USER = 'interop'
MAC_PASSWORD = 'Welcome2mcafee'

EPO_INSTALL_PATH = r'C:\Program Files (x86)\McAfee\ePolicy Orchestrator'
EPO_SERVER_LOG_LIST = [r'DB\Logs', r'Apache2\logs', r'Server\logs']
WIN_TEMP_LOGS = r'%TEMP%\McAfeeLogs'
LIN_MAC_TEMP_LOGS = r'/var/McAfee/agent/logs'
AUTOMATION_FOLDER = r'C:\\Automation\\'
WIN_AGENT_LOGS = r'C:\ProgramData\McAfee\Agent\logs'

WINDOWS_PACKAGES = ['ENDP_GS', 'ENDP_AM', 'ENDP_FW', 'ENDP_WP', 'ENDPATP']
LINUX_PACKAGES = ['ENDP_AM', 'ENDP_GS']
MAC_PACKAGES = ['ENDP_AM', 'ENDP_FW', 'ENDP_WP', 'ENDPATP']

CREATE_POD_INPUT = {
    'Config_Id': '55600',
    "Modify_Inputs": {
        "Product_Changes": [],
        "Machine_Changes": [],
    },
    'Execute_Inputs': {'Type': 'Lease'}
}


class Test:

    def __init__(self, input_dict, ens_version, timeout=3600):
        self.__username, self.__password = CdaPortalCred.get_cred()
        self.input_data = input_dict
        self.config_id = input_dict['Config_Id']
        self.job_id = None
        self.pod_number = None
        self.job_status = None
        self.machines = None
        self.ens_version = ens_version
        self.timeout = timeout
        self.freed = None

    def get_username(self):
        return self.__username

    def get_password(self):
        return self.__password

    def get_ens_version(self):
        return self.ens_version

    def lease_config(self):
        Log.step("Lease Config: {}".format(self.config_id))
        step_id = result_obj.add_test_case('LEASE_CONFIG_{}'.format(self.config_id))
        return_value = None
        api_object = None
        try:
            api_object = CdaApi(username=self.get_username(), password=self.get_password())
            response = api_object.create_pod(self.input_data)
            if isinstance(response, (ProtetoException, int)) or not response['status']:
                raise ProtetoException(response)
            response = response['response']
            lease_job_id = response.get('Content').get('JobGuid')
            Log.info("Lease JOB GUID: " + str(lease_job_id))
            Log.info("Lease Job Started for config {}".format(self.config_id))
            result_obj.update_test_case_status(step_id, 'Pass')
            self.job_id = lease_job_id
            return_value = 0
        except Exception as err:
            Log.error("Exception while leasing the config {0}. {1}".format(self.config_id, err))
            result_obj.update_test_case_status(step_id, 'Fail')
            result_obj.update_test_case_exit_message(step_id, 'Exception while leasing the config')
            return_value = ProtetoException("Exception while leasing the config {0}. {1}".format(self.config_id, err))
        finally:
            if api_object is not None:
                api_object.close()
            return return_value

    def get_job_status_and_pod_number(self):
        Log.step('Get Job Status of {}'.format(self.job_id))
        step_id = result_obj.add_test_case('GET_JOB_STATUS_{}'.format(self.job_id))
        return_value = None
        api_object = None
        try:
            api_object = CdaApi(username=self.get_username(), password=self.get_password())
            Log.info("Wait for the Lease job to Complete. Max wait period is {} hours.".
                     format(round(self.timeout / 3600), 2))
            start_time = datetime.now()
            sleep_time = 420
            while True:
                job_status_response = api_object.get_job_status(self.job_id, return_object=True)
                if isinstance(job_status_response, ProtetoException):
                    return ProtetoException(job_status_response)
                job_status = job_status_response.status
                if job_status.lower() == 'completed_with_error' or job_status.lower() == 'completed':
                    break
                if (datetime.now() - start_time).total_seconds() > self.timeout:
                    Log.fatal("Timeout while waiting for the job to complete.")
                    break
                sleep(sleep_time)
                sleep_time -= 30
                if sleep_time < 60:
                    sleep_time = 240
            Log.info("Lease Job Completed for config {}".format(self.job_id))
            if job_status_response.status.lower() != 'completed':
                self.job_status = False
                result_obj.update_test_case_status(step_id, 'Fail')
                result_obj.update_test_case_exit_message(step_id,
                                                         'Lease Job Failed. {}'.format(job_status_response.comments))
                return_value = ProtetoException('Lease Job Failed. {}'.format(job_status_response.comments))
            else:
                return_value = 0
                self.job_status = True
                result_obj.update_test_case_status(step_id, 'Pass')
            self.pod_number = job_status_response.pod_number
            self.machines = self.__get_machines()
        except Exception as err:
            Log.error("Exception while getting job status of {0}. {1}".format(self.job_id, err))
            result_obj.update_test_case_status(step_id, 'Pass')
            result_obj.update_test_case_exit_message(step_id, 'Exception while getting job status')
            return_value = ProtetoException("Exception while getting job status of {0}. {1}".format(self.job_id, err))
        finally:
            if api_object is not None:
                api_object.close()
            return return_value

    def free_pod(self):
        Log.step('Free POD of {}'.format(self.job_id))
        step_id = result_obj.add_test_case("FREE_POD_{}".format(self.job_id))
        return_value = None
        api_object = None
        try:
            api_object = CdaApi(username=self.get_username(), password=self.get_password())
            response = api_object.free_lease(self.job_id)
            if isinstance(response, (ProtetoException, int)) or not response['status']:
                raise ProtetoException(response)
            Log.info("POD Freed, lets sleep for sometime")
            result_obj.update_test_case_status(step_id, 'Pass')
            sleep(120)
            self.freed = True
            return_value = 0
        except Exception as err:
            Log.error("Exception while freeing the POD of {0}. {1}".format(self.job_id, err))
            result_obj.update_test_case_status(step_id, 'Fail')
            result_obj.update_test_case_exit_message(step_id, "Exception while freeing the POD of {0}")
            return_value = ProtetoException("Exception while freeing the POD of {0}. {1}".format(self.job_id, err))
        finally:
            if api_object is not None:
                api_object.close()
            return return_value

    def __get_machines(self):
        aasdk_api_obj = None
        try:
            aasdk_api_obj = AASDKApi(self.pod_number)
            response = aasdk_api_obj.get_pod_config()
            if not isinstance(response, dict) or not response['status']:
                raise Exception("Could not get the POD Machines.")
            response = response['response']
            machines = response['machines']
            return_dict = {}
            for machine in machines:
                machine_name = machine['name'].lower()
                return_dict.update({machine_name: [machine['os_type'].lower(), machine['ip']]})

        except Exception as err:
            return_dict = ProtetoException("Error while trying to get POD Info. {0}".format(err))
        finally:
            if aasdk_api_obj is not None:
                aasdk_api_obj.close()
        return return_dict

    def copy_epo_logs(self):
        Log.info('Copy ePO Logs of {}'.format(self.pod_number))
        step_id = result_obj.add_test_case("COPY_EPO_LOGS_{}".format(self.pod_number))
        return_value = None
        try:
            epo = [machine for machine in self.machines if machine.lower().endswith('epo')][0]
            for folder in EPO_SERVER_LOG_LIST:
                folder_path = EPO_INSTALL_PATH + '\\' + folder
                zip_path = os.path.join(Log.get_log_path(),
                                        "_" + self.pod_number + '_' + folder.replace('\\', '_') + '.zip')
                zip_name = 'EPO_' + folder.replace('\\', '_') + ".zip"
                response = self.__zip_and_download(folder_path, zip_name, zip_path,
                                                   'windows', epo, WINDOWS_USER, WINDOWS_PASSWORD)
                if isinstance(response, ProtetoException):
                    Log.critical('Error while copying log from {0}. {1}'.format(folder, response))
                    return_value = ProtetoException('Error while copying log from {0}. {1}'.format(folder, response))
        except Exception as err:
            Log.error("Exception while copying ePO Logs for {0}. {1}".format(self.pod_number, err))
            result_obj.update_test_case_exit_message(step_id, "Exception while copying ePO Logs for {0}. "
                                                              "{1}".format(self.pod_number, err))
            result_obj.update_test_case_status(step_id, 'Fail')
            return_value = ProtetoException(err)
        finally:
            if not return_value:
                result_obj.update_test_case_status(step_id, 'Pass')
            else:
                result_obj.update_test_case_status(step_id, 'Fail')
            return return_value

    def copy_mcafee_logs(self):
        Log.info('Copy McAfee Logs of {}'.format(self.pod_number))
        step_id = result_obj.add_test_case("COPY_McAfee_LOGS_{}".format(self.pod_number))
        return_value = None
        try:
            for machine in self.machines:
                if self.machines[machine][0].lower() == 'windows' and machine[-3:].lower() != 'sql' and \
                        machine[-4:].lower() != 'ctrl':
                    zip_path = os.path.join(Log.get_log_path(),
                                            self.pod_number + '_' + machine + '_McAfee_Logs.zip')
                    response = self.__zip_and_download(WIN_TEMP_LOGS, 'McAfee_Logs.zip', zip_path,
                                                       'windows', self.machines[machine][1],
                                                       WINDOWS_USER, WINDOWS_PASSWORD)
                    if isinstance(response, ProtetoException):
                        Log.critical('Error while copying log from {0}. {1}'.format(WIN_TEMP_LOGS, response))
                        return_value = ProtetoException('Error while copying log from {0}. {1}'.format(WIN_TEMP_LOGS,
                                                                                                       response))
                    if machine[-3:].lower() == 'epo':
                        continue
                    zip_path = os.path.join(Log.get_log_path(),
                                            self.pod_number + '_' + machine + '_McAfee_AGENT_Logs.zip')
                    response = self.__zip_and_download(WIN_AGENT_LOGS, 'McAfee_AGENT_Logs.zip', zip_path,
                                                       'windows', self.machines[machine][1],
                                                       WINDOWS_USER, WINDOWS_PASSWORD)
                    if isinstance(response, ProtetoException):
                        Log.critical('Error while copying log from {0}. {1}'.format(WIN_AGENT_LOGS, response))
                        return_value = ProtetoException('Error while copying log from {0}. {1}'.format(WIN_AGENT_LOGS,
                                                                                                       response))
                elif self.machines[machine][0].lower() == 'linux':
                    zip_path = os.path.join(Log.get_log_path(), machine + '_McAfee_Logs.zip')
                    response = self.__zip_and_download(LIN_MAC_TEMP_LOGS, 'McAfee_Logs.zip', zip_path,
                                                       'linux', self.machines[machine][1],
                                                       LINUX_USER, LINUX_PASSWORD)
                    if isinstance(response, ProtetoException):
                        Log.critical('Error while copying log from {0}. {1}'.format(LIN_MAC_TEMP_LOGS, response))
                        return_value = ProtetoException('Error while copying log from {0}. {1}'.
                                                        format(LIN_MAC_TEMP_LOGS, response))
                elif self.machines[machine][0].lower() != 'windows':
                    zip_path = os.path.join(Log.get_log_path(), machine + '_McAfee_Logs.zip')
                    response = self.__zip_and_download(LIN_MAC_TEMP_LOGS, 'McAfee_Logs.zip', zip_path,
                                                       'linux', self.machines[machine][1],
                                                       MAC_USER, MAC_PASSWORD)
                    if isinstance(response, ProtetoException):
                        Log.critical('Error while copying log from {0}. {1}'.format(LIN_MAC_TEMP_LOGS, response))
                        return_value = ProtetoException('Error while copying log from {0}. {1}'.
                                                        format(LIN_MAC_TEMP_LOGS, response))
        except Exception as err:
            Log.error("Exception while copying McAfee Logs for {0}. {1}".format(self.pod_number, err))
            result_obj.update_test_case_exit_message(step_id, "Exception while copying McAfee Logs for {0}. "
                                                              "{1}".format(self.pod_number, err))
            result_obj.update_test_case_status(step_id, 'Fail')
            return_value = ProtetoException(err)
        finally:
            if not return_value:
                result_obj.update_test_case_status(step_id, 'Pass')
            else:
                result_obj.update_test_case_status(step_id, 'Fail')
            return return_value

    def copy_job_logs(self):
        Log.info('Copy Job Logs of {} from controller'.format(self.pod_number))
        step_id = result_obj.add_test_case("COPY_JOB_LOGS_{}".format(self.pod_number))
        return_value = None
        connection_object = None
        try:
            aasdk_log_path = 'C:\\Automation\\AASDK\\logs'
            nra_log_path = 'C:\\Automation\\NRA\\Logs'
            soak_log_folder = 'C:\\Automation\\proteto_log'
            nra_tar_name = 'nra.tar'
            aasdk_tar_name = 'aasdk.tar'

            ctrl = [machine for machine in self.machines if machine.lower().endswith('ctrl')][0]
            os.environ['NO_PROXY'] += ', {}'.format(ctrl)
            connection_object = PowerShellConnection(ctrl, WINDOWS_USER, WINDOWS_PASSWORD)
            connection_object.connect()

            Log.info("Create Log Collecting Folder")
            connection_object.execute_cmd('mkdir {}'.format(soak_log_folder))
            Log.info('Copy NRA Logs')
            copied_nra_log_path = os.path.join(soak_log_folder, 'nra')
            connection_object.execute_cmd('mkdir {}'.format(copied_nra_log_path))
            connection_object.execute_cmd('copy {0} {1}'.format(nra_log_path, copied_nra_log_path))
            nra_tar_name = os.path.join(soak_log_folder, nra_tar_name)
            Log.info('Create Tar for NRA Logs')
            connection_object.execute_cmd('tar -cvzf {0} {1}'.format(nra_tar_name, copied_nra_log_path))

            Log.info('Copy AASDK Logs')
            copied_aasdk_log_path = os.path.join(soak_log_folder, 'aasdk')
            connection_object.execute_cmd('mkdir {}'.format(copied_aasdk_log_path))
            connection_object.execute_cmd('copy {0} {1}'.format(aasdk_log_path, copied_aasdk_log_path))
            aasdk_tar_name = os.path.join(soak_log_folder, aasdk_tar_name)
            Log.info('Create Tar for AASDK Logs')
            connection_object.execute_cmd('tar -cvzf {0} {1}'.format(aasdk_tar_name, copied_aasdk_log_path))

            log_path = Log.get_log_path()
            log_path = os.path.join(log_path, '{}_log'.format(ctrl))
            if not os.path.exists(log_path):
                os.mkdir(log_path)
            download_nra_log_path = os.path.join(log_path, os.path.basename(nra_tar_name))
            download_aasdk_log_path = os.path.join(log_path, os.path.basename(aasdk_tar_name))
            Log.info('Copy NRA Logs')
            connection_object.get_file(nra_tar_name, download_nra_log_path)
            Log.info('Copy AASDK Logs')
            connection_object.get_file(aasdk_tar_name, download_aasdk_log_path)
            return_value = 0
        except Exception as err:
            Log.error("Exception while copying Controller Logs for {0}. {1}".format(self.pod_number, err))
            result_obj.update_test_case_exit_message(step_id, "Exception while copying controller Logs for {0}. "
                                                              "{1}".format(self.pod_number, err))
            result_obj.update_test_case_status(step_id, 'Fail')
            return_value = ProtetoException(err)
        finally:
            if not return_value:
                result_obj.update_test_case_status(step_id, 'Pass')
            if not connection_object:
                connection_object.disconnect()
            return return_value

    def __zip_and_download(self, source, zip_name, destination, os_type, ip, username, password):
        connection_obj = None
        try:
            copy_folder_path = zip_name.replace(".", "_")
            if os_type == 'windows':
                zip_name = AUTOMATION_FOLDER + "\\" + zip_name
                os.environ['NO_PROXY'] += ', {}'.format(ip)
                connection_obj = PowerShellConnection(ip, username, password)
                copy_cmd = "copy \"{0}\" {1}".format(source, copy_folder_path)
                zip_cmd = "powershell -command \"& {& 'Compress-Archive' -LiteralPath '" + copy_folder_path + \
                          "' -DestinationPath " + zip_name + " }\""
            else:
                connection_obj = SshConnection(ip, username, password)
                copy_cmd = "cp -r \"{0}\" {1}".format(source, copy_folder_path)
                zip_cmd = r'zip -r {0} {1}'.format(zip_name, source)

            connection_obj.connect()
            connection_obj.execute_cmd("mkdir {}".format(copy_folder_path))
            connection_obj.execute_cmd(copy_cmd)
            if os_type != 'windows':
                output = connection_obj.execute_cmd('cd ~;pwd')
                zip_name = output['output'].strip() + "/" + zip_name
            output = connection_obj.execute_cmd(zip_cmd)
            if not output['status'] or output['error'] != '':
                raise Exception('Error while executing zip command')
            output = connection_obj.get_file(zip_name, destination)
            if output:
                raise Exception('Error while downloading the epo log zip file.')
            os.environ['NO_PROXY'] += ', {}'.format(self.pod_number + 'ctrl')
            ctrl_connection = PowerShellConnection(self.pod_number + 'ctrl', WINDOWS_USER, WINDOWS_PASSWORD)
            ctrl_connection.connect()
            ctrl_connection.send_file(destination, AUTOMATION_FOLDER + '\\' + destination.split('\\')[-1])
            ctrl_connection.disconnect()
        except Exception as err:
            Log.error("Exception while zipping and downloading folder. {}".format(err))
            return ProtetoException("Exception while zipping and downloading folder. {}".format(err))
        finally:
            if connection_obj is not None:
                connection_obj.disconnect()

    def parse_agent_log(self):
        Log.info('Parse Agent Logs of {}'.format(self.pod_number))
        return_value = None
        try:
            for machine in self.machines:
                if self.machines[machine][0].lower() == 'windows' and \
                        machine[-3:].lower() not in ['sql', 'trl', 'epo']:
                    self.__do_parse_agent_logs(machine.upper(), self.machines[machine][1], 'windows',
                                               WINDOWS_USER, WINDOWS_PASSWORD)
                elif self.machines[machine][0].lower() == 'linux':
                    self.__do_parse_agent_logs(machine.upper(), self.machines[machine][1], 'linux',
                                               LINUX_USER, LINUX_PASSWORD)
                elif self.machines[machine][0].lower() != 'windows':
                    self.__do_parse_agent_logs(machine.upper(), self.machines[machine][1], 'mac',
                                               MAC_USER, MAC_PASSWORD)
        except Exception as err:
            Log.error("Exception while Parsing McAfee Agent Logs for {0}. {1}".format(self.pod_number, err))
            return_value = ProtetoException(err)
        finally:
            return return_value

    @staticmethod
    def __do_parse_agent_logs(machine_name, machine_ip, os_type, username, password):
        exit_message = ''
        return_value = None
        con_obj = None
        step_id = result_obj.add_test_case("PARSE_AGENT_LOGS_{}".format(machine_name))
        try:
            if os_type == 'windows':
                os.environ['NO_PROXY'] += ', {}'.format(machine_ip)
                con_obj = PowerShellConnection(machine_ip, username, password)
                con_obj.connect()
                for package in WINDOWS_PACKAGES:
                    cmd = \
                        'powershell -command "& {& \'Get-ChildItem\' ' + WIN_AGENT_LOGS + \
                        ' -Recurse | Select-String -pattern \'error .+ ' + package + '\'}"'
                    response = con_obj.execute_cmd(cmd)
                    if isinstance(response, ProtetoException):
                        Log.critical('Error while Parsing Agent log from {0}. {1}'.format(WIN_AGENT_LOGS, response))
                        continue
                    response = response['output'].strip()
                    if len(response) != 0:
                        Log.critical("{0} Package Deploy Failed. {1}".format(package, response))
                        exit_message += response + '\n'
            else:
                con_obj = SshConnection(machine_ip, username, password)
                con_obj.connect()
                for package in WINDOWS_PACKAGES:
                    response = con_obj.execute_cmd('grep -rnwi {} -e \'error.*{}.*\''.
                                                   format(LIN_MAC_TEMP_LOGS, package))
                    if isinstance(response, ProtetoException):
                        Log.critical('Error while Parsing Agent log from {0}. {1}'.format(LIN_MAC_TEMP_LOGS, response))
                        continue
                    response = response['output'].strip()
                    if len(response) != 0:
                        Log.critical("{0} Package Deploy Failed. {1}".format(package, response))
                        exit_message += response
            return_value = 0
        except Exception as err:
            Log.error("Exception while parsing Agent logs in {}. {}".format(machine_ip, err))
            return_value = ProtetoException("Exception while parsing Agent logs in {}. {}".format(machine_ip, err))
        finally:
            result_obj.update_test_case_exit_message(step_id, exit_message)
            if con_obj is not None:
                con_obj.disconnect()
            if isinstance(return_value, ProtetoException):
                result_obj.update_test_case_status(step_id, 'Fail')
                raise return_value
            else:
                result_obj.update_test_case_status(step_id, 'Pass')
                return return_value


def get_latest_builds(project_name, project, promotion_state=None):
    bls_obj = None
    return_value = None
    try:
        Log.info("Get latest build of {}".format(project_name))
        bls_obj = BLSApi()
        output = bls_obj.get_builds(project_name=project_name, num=5, promo_state=promotion_state)
        if isinstance(output, ProtetoException):
            raise output
        elif not output['status']:
            raise ProtetoException(output['response'])
        output = output['response']
        version_list = []
        for build in output:
            if (not set(project['items']).issubset(set(build.keys()))) or \
                    ('E.ReleaseType' in build and build['E.ReleaseType'].lower() in ['branch', 'hotfix']):
                continue
            if 'BAXRan' in build:
                version_list.append(build['Version'])
        return_value = version_list
    except Exception as err:
        Log.error("Error while getting latest build. {}".format(err))
        return_value = ProtetoException("Error while getting latest build. {}".format(err))
    finally:
        if bls_obj is not None:
            bls_obj.close()
        return return_value


def update_input_dict(ma_version, ens_version, machines=None, other_products=None):
    input_dict = deepcopy(CREATE_POD_INPUT)
    input_dict['Modify_Inputs']['Product_Changes'].append({"Product_Name": "MA",
                                                           "Product_To_Version": ma_version,
                                                           "Product_From_Version": "5.6.6.232.2",
                                                           "Action": "Update"})
    input_dict['Modify_Inputs']['Product_Changes'].append({"Product_Name": "EPSetup_Full",
                                                           "Product_Version": ens_version,
                                                           "Action": "Add"})
    for machine in machines:
        input_dict['Modify_Inputs']['Machine_Changes'].append({"Name": machine, "Action": "Add"})
    for product_dict in other_products:
        product = list(product_dict.keys())[0]
        input_dict['Modify_Inputs']['Product_Changes'].append({"Product_Name": product,
                                                               "Product_Version": product_dict[product],
                                                               "Action": "Add"})
    return input_dict


def main(ens_version=None):
    try:
        if ens_version is None:
            Log.step("Get latest build of ENS")
            step_id = result_obj.add_test_case('GET_LATEST_ENS_VERSION')
            ens_version = get_latest_builds('EPSetup_Full', PRODUCTS['EPSetup_Full'])[0]
            if isinstance(ens_version, ProtetoException) or not len(ens_version):
                Log.error("Exception while getting latest version of ENS")
                result_obj.update_test_case_exit_message(step_id, "Exception while getting latest version of ENS")
                result_obj.update_test_case_status(step_id, 'Fail')
                return ens_version
            else:
                result_obj.update_test_case_status(step_id, 'Pass')
            sleep(1)

        Log.step("Get Latest RTW version of MA")
        step_id = result_obj.add_test_case('GET_LATEST_MA_RTW_VERSION')
        ma_version = get_latest_builds('MA', PRODUCTS['MA'], promotion_state=500)[0]
        if isinstance(ma_version, ProtetoException) or not len(ma_version):
            Log.error("Exception while getting latest version of MA")
            result_obj.update_test_case_exit_message(step_id, "Exception while getting latest version of MA")
            result_obj.update_test_case_status(step_id, 'Fail')
            return ma_version
        else:
            result_obj.update_test_case_status(step_id, 'Pass')
        sleep(1)

        Log.step("Get Latest version of ENS-L-AM")
        step_id = result_obj.add_test_case('GET_LATEST_ENS_L_AM_VERSION')
        ens_l_am_version = get_latest_builds('ENS-L-AM', PRODUCTS['ENS-L-AM'])[0]
        if isinstance(ens_l_am_version, ProtetoException) or not len(ens_l_am_version):
            Log.error("Exception while getting latest version of ENS-L-AM")
            result_obj.update_test_case_exit_message(step_id, "Exception while getting latest version of ENS-L-AM")
            result_obj.update_test_case_status(step_id, 'Fail')
            return ens_l_am_version
        else:
            result_obj.update_test_case_status(step_id, 'Pass')
        sleep(1)

        Log.step("Get Latest version of ENS-L-GS")
        step_id = result_obj.add_test_case('GET_LATEST_ENS_L_GS_VERSION')
        ens_l_gs_version = get_latest_builds('ENS-L-GS', PRODUCTS['ENS-L-GS'])[0]
        if isinstance(ens_l_gs_version, ProtetoException) or not len(ens_l_gs_version):
            Log.error("Exception while getting latest version of ENS-L-GS")
            result_obj.update_test_case_exit_message(step_id, "Exception while getting latest version of ENS-L-GS")
            result_obj.update_test_case_status(step_id, 'Fail')
            return ens_l_gs_version
        else:
            result_obj.update_test_case_status(step_id, 'Pass')
        sleep(1)

        Log.step("Get Latest version of ENS-MAC")
        step_id = result_obj.add_test_case('GET_LATEST_ENS_MAC_VERSION')
        ens_mac_version = get_latest_builds('MSC-Entr', PRODUCTS['MSC-Entr'], "500")[0]
        if isinstance(ens_mac_version, ProtetoException) or not len(ens_mac_version):
            Log.error("Exception while getting latest version of ENS-MAC")
            result_obj.update_test_case_exit_message(step_id, "Exception while getting latest version of ENS-MAC")
            result_obj.update_test_case_status(step_id, 'Fail')
            return ens_mac_version
        else:
            result_obj.update_test_case_status(step_id, 'Pass')
        sleep(1)

        Log.step("Get Latest version of ENS-L-LICENSE-BLD")
        step_id = result_obj.add_test_case('GET_LATEST_ENS-L-LICENSE-BLD_VERSION')
        ens_l_licbld = get_latest_builds('ENDPL_LICbld', PRODUCTS['ENDPL_LICbld'])[0]
        if isinstance(ens_l_licbld, ProtetoException) or not len(ens_l_licbld):
            Log.error("Exception while getting latest version of ENS-L-LICENSE-BLD")
            result_obj.update_test_case_exit_message(step_id,
                                                     "Exception while getting latest version of ENS-L-LICENSE-BLD")
            result_obj.update_test_case_status(step_id, 'Fail')
            return ens_l_licbld
        else:
            result_obj.update_test_case_status(step_id, 'Pass')
        sleep(1)

        Log.step("Get Latest version of ENS-MAC-LICENSE-BLD")
        step_id = result_obj.add_test_case('GET_LATEST_ENS-MAC-LICENSE-BLD_VERSION')
        ens_m_licbld = get_latest_builds('ENDPM_LICbld', PRODUCTS['ENDPM_LICbld'])[0]
        if isinstance(ens_m_licbld, ProtetoException) or not len(ens_m_licbld):
            Log.error("Exception while getting latest version of ENS-MAC-LICENSE-BLD")
            result_obj.update_test_case_exit_message(step_id,
                                                     "Exception while getting latest version of ENS-MAC-LICENSE-BLD")
            result_obj.update_test_case_status(step_id, 'Fail')
            return ens_m_licbld
        else:
            result_obj.update_test_case_status(step_id, 'Pass')

        counter = 0
        test_obj_list = []
        return_value = 0
        Log.step("Loop {0}".format(counter))
        products = [{'ENS-L-AM': ens_l_am_version}, {'ENS-L-GS': ens_l_gs_version}, {'ENDPL_LICbld': ens_l_licbld},
                    {'MSC-Entr': ens_mac_version}, {'ENDPM_LICbld': ens_m_licbld}]
        machines = ['Cent73', 'W10RS5X86', '2K19', 'ORL7X', 'W1020H2X64', 'W1021H1X64', 'Mac1015']
        input_dict = update_input_dict(ma_version, ens_version, machines, products)
        test_obj = Test(input_dict, ens_version, 9000)
        test_obj_list.append(test_obj)
        response = test_obj.lease_config()
        if response:
            Log.error("Error while leasing Config: {}".format(response))
            return response
        response = test_obj.get_job_status_and_pod_number()
        if response:
            Log.error("The Lease Job failed: {}".format(response))
            return_value = ProtetoException("The Lease Job failed")

        Log.step("Free the successful POD(s)")
        for job in test_obj_list:
            if job.job_status:
                if job.free_pod():
                    Log.critical("Error while freeing POD: {}".format(job.pod_number))

        for job in test_obj_list:
            if not job.freed:
                Log.step("Copy the available EPO Logs from known paths.")
                if job.copy_epo_logs():
                    Log.critical("Error while copying Log files from EPO of POD: {}".format(job.pod_number))
                    return_value = 1
                Log.step("Copy the available McAfee Logs from known paths.")
                if job.copy_mcafee_logs():
                    Log.critical("Error while copying McAfee Logs file from POD: {}".format(job.pod_number))
                    return_value = 1
                Log.step("Copy the Job logs from Controller")
                if job.copy_job_logs():
                    Log.critical("Error while copying Job Logs from the Controller of POD: {}".format(job.pod_number))
                    return_value = 1
                Log.step("Parse Agent Logs")
                if job.parse_agent_log():
                    Log.critical("Error while parsing Agent Logs of POD: {}".format(job.pod_number))
                    return_value = 1

        result_obj.set_test_suite_exit_message('ENS: {0}, MA: {1}, ENS-L-AM: {2}, ENS-L-GS: {3}, ENS-M: {4} '.
                                               format(ens_version, ma_version, ens_l_am_version,
                                                      ens_l_gs_version, ens_mac_version))

        if not return_value:
            return 0
        else:
            return ProtetoException("Test Failed, check the logs.")

    except Exception as err:
        return ProtetoException(err)


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description='Provide Specific version of ENS required (EPSetup_Full)')
    parser.add_argument("--ens_version", required=False, type=str,
                        help="The version of ENS (EPSetup_Full)to be used in the test", default=None)
    parser.add_argument("-e", required=False, type=str,
                        help="Environment on which the test should", default='staging')
    Log.info('------------------------------ Starting ENS DEPLOYMENT Test ------------------------------')
    result_obj = TestResults(test_suite_name='CDA_ENS_DEPLOYMENT_TEST')
    test_return = main(parser.parse_args().ens_version)
    if isinstance(test_return, ProtetoException):
        result_obj.set_test_suite_status('Fail')
        result_obj.save_test_results(publish=True)
        exit(1)
    else:
        result_obj.set_test_suite_status('Pass')
        result_obj.save_test_results(publish=True)
        exit(0)
    Log.info('---------------------------------------- Done ----------------------------------------')
