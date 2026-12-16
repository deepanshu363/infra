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
import re
import argparse


PRODUCTS = [
    {'name': 'ePOCUTool', 'id': 70070154, 'rtw': True, 'items': ['AIDa_ePOCUToolInstallBat']},
    {'name': 'MA', 'id': 32, 'rtw': True, 'items': ['AIDe_EPOAGENTMETA', 'AIDp_EPOAGENT3000',
                                                    'AIDp_EPOAGENT3000META', 'AIDp_EPOAGENT5000META',
                                                    'AIDp_EPOAGENT3700LYNX', 'AIDp_EPOAGENT3700MACX',
                                                    'AIDp_EPOAGENT4600MLOS']},
    {'name': 'EUA', 'id': 70070086, 'rtw': True, 'items': ['AIDe_EndpointUpgradeAssistant']},
    {'name': 'EPSetup_Full', 'id': 31, 'rtw': True,
     'items': ['AIDe_ENDP_GS_1000', 'AIDe_ENDP_ADR', 'AIDe_ENDP_AM_1000', 'AIDe_ENDP_FW_META',
               'AIDe_ENDP_WP_1000', 'AIDe_JTIClientMETA',
               'AIDp_ENDP_GS_1070', 'AIDp_ENDP_AM_1070', 'AIDp_ENDP_FW_1070',
               'AIDp_ENDP_WP_1070', 'AIDp_ENDPATP_1070']},
    {'name': 'DXL_Broker_Windows', 'id': 35, 'rtw': True,
     'items': ['AIDe_dxl_help', 'AIDe_DXLBrokerMgmt', 'AIDe_DXLCiscoPxGrid', 'AIDe_DXLClient', 'AIDe_DXLClientMgmt',
               'AIDp_DXLBROKR1000']},
    # {'name': 'JTI_Server', 'id': 49, 'rtw': False,
    #  'items': ['AIDa_TIE_RPM', 'AIDa_TIEServerIso', 'AIDe_ServerDeployment', 'AIDe_tie_help', 'AIDe_TIEServerMgmt',
    #            'AIDp_TIEPLAT_1000', 'AIDp_TIESVR__1000']},
    # {'name': 'CLOUDBRIDGE2', 'id': 70070094, 'rtw': True},
    {'name': 'mcp-win-extension', 'id': 67, 'rtw': True,
     'items': ['AIDe_catalogFramework', 'AIDe_coreCatalog', 'AIDe_MCPSRVER1000',
               'AIDe_mcp_help', 'AIDe_mcc_help']},
    {'name': 'mcp-win-client', 'id': 67, 'rtw': True, 'items': ['AIDp_MCPAGENT1000']},
    {'name': 'DLP_Host', 'id': 70070070, 'rtw': False,
     'items': ['AIDp_DLPAGENT11900', 'AIDe_commonui-core-common', 'AIDe_commonui-core-rest', 'AIDe_UDLPSRVR2013']},
    # {'name': 'EEFF', 'id': 52, 'rtw': True},
    {'name': 'MAC_CCeXbld', 'id': 77, 'rtw': True},
    {'name': 'MAC_CC', 'id': 54, 'rtw': True},
    {'name': 'ProtectionWorkspace_Service', 'id': 70070091, 'rtw': True},
    {'name': 'ProtectionWorkspace_UI', 'id': 70070090, 'rtw': True},
    {'name': 'MVISION_Endpoint_Updater', 'id': 70070080, 'rtw': True},
    {'name': 'ENDP_ADR_EX', 'id': 70070110, 'rtw': True},
    # {'name': 'Echelon_Mgmt', 'id': 70070088, 'rtw': True},
    {'name': 'Quarantine-Mgmt', 'id': 70070089, 'rtw': True},
    # {'name': 'Echelon_Endpoint', 'id': 70070087, 'rtw': True},
    {'name': 'MVEDRAGENT', 'id': 70070096, 'rtw': False,'items': ['AIDe_mvision-edr-agent'
        , "AIDe_mvision-edr-agent-package", 'AIDp_MVEDR___3000']},
    {'name': 'PHOENIX-SERVER', 'id': 70070103, 'rtw': True},
    # {'name': 'MVISION-EDR', 'id': 70070095, 'rtw': False},
]

WINDOWS_USER = 'cdaauto'
WINDOWS_PASSWORD = 'cdaauto'

EPO_INSTALL_PATH = r'C:\Program Files (x86)\McAfee\ePolicy Orchestrator'
EPO_SERVER_LOG_LIST = [r'DB\Logs', r'Apache2\logs', r'Server\logs']
WIN_TEMP_LOGS = r'%TEMP%\McAfeeLogs'
AUTOMATION_FOLDER = r'C:\\Automation\\'

CREATE_POD_INPUT = {
    'Config_Id': '25333',
    "Modify_Inputs": {
        "Product_Changes": [{"Product_Name": "EPO", "Product_Version": "5.10.0.2428.18", "Action": "Add"}],
        "Machine_Changes": [{"Name": "EPO", "Action": "Add"}, {"Name": "SQL", "Action": "Add"},
                            {"Name": "W10RS5X86", "Action": "Add"}, {"Name": "W10RS5X64", "Action": "Add"},
                            {"Name": "Cent73", "Action": "Add"}, {"Name": "MAC1130", "Action": "Add"}],
    },
    'Execute_Inputs': {'Type': 'Lease'}
}


class EpoCuToolDeploymentTest:
    EPO_CU_TOOL_VERSION = []
    MA_VERSION = []

    def __init__(self):
        self.__username, self.__password = CdaPortalCred.get_cred()
        self.input_data = None
        self.config_id = None
        self.job_id = None
        self.pod_number = None
        self.job_status = None
        self.machines = None
        self.timeout = 9600
        self.freed = None

    def setup(self, large_config=False, promotion_state=None, cu_version=None):
        if promotion_state is not None:
            bls_obj = BLSApi()
            output = bls_obj.get_builds(project_name='ePOCUTool', num=1, promo_state=promotion_state)
            if isinstance(output, ProtetoException):
                raise output
            elif not output['status']:
                raise ProtetoException(output['response'])
            output = output['response']
            for build in output:
                if 'BAXRan' in build:
                    cu_version = build['Version']
        self.update_input_dict(large_config, cu_version)
        self.config_id = self.input_data['Config_Id']

    def get_username(self):
        return self.__username

    def get_password(self):
        return self.__password

    def lease_config(self):
        Log.step("Lease Config: {}".format(self.config_id))
        step_id = result_obj.add_test_case('LEASE_CONFIG_{}'.format(self.config_id))
        return_value = None
        api_object = None
        try:
            api_object = CdaApi(username=self.get_username(), password=self.get_password())
            response = api_object.create_pod(self.input_data, return_object=True)
            if isinstance(response, ProtetoException):
                raise response
            self.job_id = response.job_id
            Log.info("Lease JOB GUID: " + str(self.job_id))
            Log.info("Lease Job Started for config {}".format(self.config_id))
            result_obj.update_test_case_status(step_id, 'Pass')
            return_value = 0
        except Exception as err:
            Log.error("Exception while leasing the config {0}. {1}".format(self.config_id, err))
            result_obj.update_test_case_status(step_id, 'Fail')
            result_obj.update_test_case_exit_message(step_id, 'Exception while leasing the config. {}'.format(err))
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
            result_obj.update_test_case_exit_message(step_id, 'POD Number: ' + self.pod_number)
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
                if 'ip' in machine:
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
            epo = [machine for machine in self.machines if machine.lower().endswith('epo')][0]
            zip_path = os.path.join(Log.get_log_path(),
                                    "_" + self.pod_number + '_' + epo + '_McAfee_Logs.zip')
            response = self.__zip_and_download(WIN_TEMP_LOGS, 'McAfee_Logs.zip', zip_path,
                                               'windows', epo,
                                               WINDOWS_USER, WINDOWS_PASSWORD)
            if isinstance(response, ProtetoException):
                Log.critical('Error while copying log from {0}. {1}'.format(WIN_TEMP_LOGS, response))
                return_value = ProtetoException('Error while copying log from {0}. {1}'.format(WIN_TEMP_LOGS,
                                                                                               response))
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

    def parse_cu_tool_error(self):
        Log.info('Parse ePO CU Install Logs of {}'.format(self.pod_number))
        step_id = result_obj.add_test_case("PARSE_CU_INSTALL_LOGS_{}".format(self.pod_number))
        return_value = None
        con_obj = None
        error_log_snippet = None
        try:
            epo = [machine for machine in self.machines if machine.lower().endswith('epo')][0]
            os.environ['NO_PROXY'] += ', {}'.format(epo)
            con_obj = PowerShellConnection(epo, WINDOWS_USER, WINDOWS_PASSWORD)
            con_obj.connect()
            response = con_obj.execute_cmd("echo %TEMP%")
            temp_path = response['output'].strip()
            cmd = "powershell -command \"& {& Get-ChildItem -Path " + temp_path + \
                  " -Recurse -Filter \"*epoupdate*\"}\""
            response = con_obj.execute_cmd(cmd)
            response = response['output'].strip().split("\n")
            filename = response[-1].split(' ')[-1]
            for line in response:
                if line.startswith('Directory: '):
                    filename = os.path.join(line.replace('Directory: ', '').strip(), filename)
                    break
            cmd = "powershell -command \"& {& Get-Content \"" + filename + "\" | select -Last 5}\""
            response = con_obj.execute_cmd(cmd)
            error_log_snippet = response['output'].strip()
            cmd = "powershell -command \"& {& select-string -path \"" + filename + \
                  "\" -Pattern 'Upgrade or remove these product extensions to proceed'}\""
            response = con_obj.execute_cmd(cmd)
            error_message = response['output'].strip()
            if len(error_message) > 0:
                Log.critical("Some of the products need to be updated of removed")
            Log.step("Snippet from ePO CU TOOL")
            Log.info(error_log_snippet)
            con_obj.get_file(filename, Log.get_log_path() + '\\{}_cu_tool_log.log'.format(epo))
            return_value = 0
        except Exception as err:
            Log.error("Exception while copying McAfee Logs for {0}. {1}".format(self.pod_number, err))
            result_obj.update_test_case_exit_message(step_id, "Exception while copying McAfee Logs for {0}. "
                                                              "{1}".format(self.pod_number, err))
            result_obj.update_test_case_status(step_id, 'Fail')
            return_value = ProtetoException(err)
        finally:
            if not return_value:
                result_obj.update_test_case_status(step_id, 'Pass')
                result_obj.update_test_case_exit_message(step_id, error_log_snippet)
            else:
                result_obj.update_test_case_status(step_id, 'Fail')
                if not con_obj:
                    con_obj.disconnect()
            return return_value

    def check_epo_services(self):
        Log.info('Check status of ePO Services in {}'.format(self.pod_number))
        step_id = result_obj.add_test_case("EPO_SERVICE_STATUS_{}".format(self.pod_number))
        return_value = None
        con_obj = None
        service_status = ''
        try:
            epo = [machine for machine in self.machines if machine.lower().endswith('epo')][0]
            os.environ['NO_PROXY'] += ', {}'.format(epo)
            con_obj = PowerShellConnection(epo, WINDOWS_USER, WINDOWS_PASSWORD)
            con_obj.connect()
            epo_services = ['MCAFEETOMCATSRV5100', 'MCAFEEEVENTPARSERSRV', 'MCAFEEAPACHESRV']
            for service in epo_services:
                cmd = "sc query {}".format(service)
                output = con_obj.execute_cmd(cmd)
                output = output['output'].strip()
                match = re.search(r'STATE\s+:\s+(.*)', output)
                if match:
                    status = '{} Status: {}'.format(service, match.group(1))
                    Log.info(status)
                    service_status += status + '\n'
                else:
                    Log.critical("Could not fetch the Service Status of {}".format(service))
                    service_status += "Could not fetch the Service Status of {}".format(service) + '\n'
            return_value = 0
        except Exception as err:
            Log.error("Exception while checking ePO service status in {0}. {1}".format(self.pod_number, err))
            result_obj.update_test_case_exit_message(step_id, "Exception while checking ePO service status in {0}. "
                                                              "{1}".format(self.pod_number, err))
            result_obj.update_test_case_status(step_id, 'Fail')
            return_value = ProtetoException(err)
        finally:
            if not return_value:
                result_obj.update_test_case_status(step_id, 'Pass')
                result_obj.update_test_case_exit_message(step_id, "{} EPO Service Status:\n{}".format(self.pod_number,
                                                                                                      service_status))
            else:
                result_obj.update_test_case_status(step_id, 'Fail')
                if not con_obj:
                    con_obj.disconnect()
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

    @staticmethod
    def get_latest_builds():
        bls_obj = None
        return_value = None
        try:
            for product in PRODUCTS:
                if 'version' in product and product['version'] is not None:
                    continue
                Log.info("Get latest build of {}".format(product['name']))
                bls_obj = BLSApi()
                if product['rtw']:
                    promotion_state = 500
                else:
                    promotion_state = None
                output = bls_obj.get_builds(project_name=product['name'], num=10, promo_state=promotion_state)
                if isinstance(output, ProtetoException):
                    raise output
                elif not output['status']:
                    raise ProtetoException(output['response'])
                output = output['response']
                version_list = []
                for build in output:
                    if ('items' in product and not set(product['items']).issubset(set(build.keys()))) or \
                            ('E.ReleaseType' in build and build['E.ReleaseType'].lower() in ['branch', 'hotfix']):
                        continue
                    if 'BAXRan' in build:
                        version_list.append(build['Version'])
                product['version'] = version_list[0]
                sleep(1)
            return_value = 0
        except Exception as err:
            Log.error("Error while getting latest build. {}".format(err))
            return_value = ProtetoException("Error while getting latest build. {}".format(err))
        finally:
            if bls_obj is not None:
                bls_obj.close()
            return return_value

    def update_input_dict(self, large_config, cu_version):
        input_dict = deepcopy(CREATE_POD_INPUT)
        if large_config:
            input_dict['Modify_Inputs']['Machine_Changes'].append({"Name": "DXLBroker", "Action": "Add"})
            # input_dict['Modify_Inputs']['Machine_Changes'].append({"Name": "TIE", "Action": "Add"})
        counter = 0
        for product in PRODUCTS:
            counter += 1
            product_name = product['name']
            if cu_version is not None and product_name == 'ePOCUTool':
                product_version = cu_version
            else:
                product_version = product['version']
            input_dict['Modify_Inputs']['Product_Changes'].append({"Product_Name": product_name,
                                                                   "Product_Version": product_version,
                                                                   "Action": "Add"})
            if product_name == 'ePOCUTool' and product_version not in self.EPO_CU_TOOL_VERSION:
                self.EPO_CU_TOOL_VERSION.append(product_version)
            if product_name == 'MA' and product_version not in self.MA_VERSION:
                self.MA_VERSION.append(product_version)
            if not large_config and counter == 3:
                break
        self.input_data = input_dict


def main(cu_version=None):
    try:
        test_obj_list = []
        return_value = 0
        response = EpoCuToolDeploymentTest.get_latest_builds()
        if isinstance(response, ProtetoException):
            return response
        for i in range(3):
            test_obj = EpoCuToolDeploymentTest()
            if i == 0:
                test_obj.setup(large_config=True, promotion_state=500)
            elif i == 1:
                test_obj.setup(large_config=True, cu_version=cu_version)
            else:
                test_obj.setup(cu_version=cu_version)
            response = test_obj.lease_config()
            if response:
                Log.error("Error while leasing Config: {}".format(response))
                return response
            test_obj_list.append(test_obj)

        for test_obj in test_obj_list:
            response = test_obj.get_job_status_and_pod_number()
            if response:
                Log.error("The Lease Job failed: {}".format(response))
                return_value = ProtetoException("The Lease Job failed")

        for test_obj in test_obj_list:
            if test_obj.job_status and test_obj.free_pod():
                Log.critical("Error while freeing POD: {}".format(test_obj.pod_number))

        for test_obj in test_obj_list:
            if not test_obj.freed:
                Log.step("Copy the available EPO Logs from known paths.")
                if test_obj.copy_epo_logs():
                    Log.critical("Error while copying Log files from EPO of POD: {}".format(test_obj.pod_number))
                    return_value = 1
                Log.step("Copy the available McAfee Logs from known paths.")
                if test_obj.copy_mcafee_logs():
                    Log.critical("Error while copying McAfee Logs file from POD: {}".format(test_obj.pod_number))
                    return_value = 1
                Log.step("Copy the Job logs from Controller")
                if test_obj.copy_job_logs():
                    Log.critical("Error while copying Job Logs from the Controller of POD: {}".
                                 format(test_obj.pod_number))
                    return_value = 1
                if test_obj.parse_cu_tool_error():
                    Log.critical("Error while Parsing CU Tool Logs.")
                    return_value = 1
                if test_obj.check_epo_services():
                    Log.critical("Error while Checking ePO Service Status ")
                    return_value = 1

        result_obj.set_test_suite_exit_message('EPO CU Version: {0}, MA Version: {1}'.
                                               format(EpoCuToolDeploymentTest.EPO_CU_TOOL_VERSION,
                                                      EpoCuToolDeploymentTest.MA_VERSION))
        if not return_value:
            return 0
        else:
            return ProtetoException("Test Failed, check the logs.")

    except Exception as err:
        return ProtetoException(err)


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description='Provide Specific version of CU Tool if required')
    parser.add_argument("--cu_version", "-c", required=False, type=str,
                        help="The version of CU Tool to be used in the test", default=None)
    parser.add_argument("-e", required=False, type=str,
                        help="Environment on which the test should", default='staging')
    Log.info('------------------------------ Starting EPO CU Tool DEPLOYMENT Test ------------------------------')
    result_obj = TestResults(test_suite_name='CDA_EPO_CU_TOOL_DEPLOYMENT_TEST')
    test_return = main(parser.parse_args().cu_version)
    if isinstance(test_return, ProtetoException):
        result_obj.set_test_suite_status('Fail')
        result_obj.save_test_results(publish=True)
        exit(1)
    else:
        result_obj.set_test_suite_status('Pass')
        result_obj.save_test_results(publish=True)
        exit(0)
    Log.info('---------------------------------------- Done ----------------------------------------')
