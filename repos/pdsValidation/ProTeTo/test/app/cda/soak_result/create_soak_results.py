__copyright__ = 'Copyright 2020, McAfee'
__author__ = 'balu_thomas@mcafee.com, Shravan_bommu@mcafee.com'

import os
import re
import shutil
import socket
import subprocess
import sys
import tarfile
from time import sleep

import openpyxl
from lib.cda.api.services import CdaApi
from openpyxl.styles import Alignment
from test.app.cda.unit_tests.input_config.cda_portal_cda_viewer import CdaPortalCred
from utils.excel_operation import ExcelOperation
from utils.json_operation import JsonOperation
from utils.logger import Log
from utils.power_shell_connection import PowerShellConnection
from utils.proteto_exception import ProtetoException
from utils.proteto_thread import ProtetoThread

# --------------------------------------------------------
CDA_DOMAIN = 'cda.bea.lab'

CONTROLLER_USERNAME = 'cdaauto'
CONTROLLER_PASSWORD = 'cdaauto'

AASDK_LOG_PATH = 'C:\\Automation\\AASDK\\logs'
NRA_LOG_PATH = 'C:\\Automation\\NRA\\Logs'
SOAK_LOG_FOLDER = 'C:\\Automation\\soak_log'

NRA_TAR_NAME = 'nra.tar'
AASDK_TAR_NAME = 'aasdk.tar'

JOB_TAR_NAME = 'job.tar'
NPS_JOB_TAR_NAME = 'npsjobs.tar'


# --------------------------------------------------------


class CreateSoakResult:

    def __init__(self, job_id, loop_index):
        Log.info(" CreateSoak Result Init")
        self.username, self.password = CdaPortalCred.get_cred()
        self.prod_cda_obj = CdaApi(username=self.username, password=self.password, environment='production')
        self.stage_cda_obj = CdaApi(username=self.username, password=self.password)
        self.job_id = job_id
        self.loop_index = loop_index + 1

    def get_soak_result(self):
        Log.info("Get soak results from production")
        response = self.prod_cda_obj.get_test_results(self.job_id)
        if response == 1 or isinstance(response, ProtetoException) or not isinstance(response, dict):
            return ProtetoException("Error while fetching Soak Results")
        if not response['status']:
            return ProtetoException('Error while fetching Soak Results. {}'.format(response['response']))
        soak_response = response.get('response').get('Results')[-1]['testSuites'][0]['testCases'][0]
        result = soak_response['systemOut']
        name = soak_response['name']
        last_test_status = (response.get("response").get("Results"))[-1]
        job_list = JsonOperation.get_json(result)
        if job_list == 1:
            soak_response = response.get('response').get('Results')[-2]['testSuites'][0]['testCases'][0]
            result = soak_response['systemOut']
            name = soak_response['name']
            job_list = JsonOperation.get_json(result)
        failed_configs = []
        for job in job_list:
            if job['Status'].lower() == 'running':
                Log.warn("Soak is still running")
                continue
            if job['Status'].lower() != 'completed':
                failed_configs.append(job)

        return name, failed_configs, last_test_status

    def get_stage_job_status(self, job_id):
        Log.info("Getting Job status from stage")
        response = self.stage_cda_obj.get_job_status(job_id)
        response_string = ''
        if isinstance(response, dict) and 'response' in response:
            response_string = response.get('response')
        if response == 1 or not response.get('status'):
            return ProtetoException("Error while checking job status. {}".format(response_string))
        response = response.get('response')
        message = response.get('Content').get('Comments')
        pod_number = response.get('Content').get('Pod_Number')
        return message, pod_number

    def close(self):
        self.prod_cda_obj.get_http_connection().close()
        self.stage_cda_obj.get_http_connection().close()

    def parse_result(self):
        try:
            return_data = self.get_soak_result()

            excel_dict = {}

            soak_results_file = os.path.join(Log.get_log_path(), 'soak_result_{}.log'.format(self.job_id))
            fh = open(soak_results_file, 'a')
            fh.write('Soak Job: {}\n'.format(self.job_id))
            fh.write('-' * 50 + '\n')
            if isinstance(return_data, ProtetoException):
                Log.error("Error: {}".format(return_data))

            match = re.search(r'The soak test has finished and the results are ([\d.%]+) completed '
                              r'successfully \(([\d]+) of ([\d]+)\)', return_data[0])
            pass_data = None

            job_list = []
            if match:
                pass_percentage = match.group(1)
                pass_count = match.group(2)
                total_count = match.group(3)
            else:
                test_sum = return_data[2]
                print(return_data[2])
                test_summary = (test_sum.get("testSuites"))[0]
                total_count = test_summary.get("tests")
                pass_count = int(total_count - test_summary.get("failures"))
                pass_percentage = round(((pass_count / total_count) * 100), 2)

            Log.info("Pass Percentage: {}".format(pass_percentage))
            fh.write("Pass Percentage: {}\n".format(pass_percentage))
            Log.info("Number of Passed Configs: {}".format(pass_count))
            fh.write("Number of Passed Configs: {}\n".format(pass_count))
            Log.info("Number of Failed Configs: {}".format(int(total_count) - int(pass_count)))
            fh.write("Number of Failed Configs: {}\n".format(int(total_count) - int(pass_count)))
            Log.info("Total Number of Configs: {}".format(total_count))
            fh.write("Total Number of Configs: {}\n".format(total_count))
            pass_data = "Pass Percentage: {}".format(pass_percentage) + "\n" + \
                        "Number of Passed Configs: {}".format(pass_count) + "\n" + \
                        "Number of Failed Configs: {}".format(int(total_count) - int(pass_count)) + "\n" + \
                        "Total Number of Configs: {}".format(total_count)
            fh.write('-' * 30 + '\n')

            for config in return_data[1]:
                config_id = config['Configuration'].split(':')[0]
                job_id = None
                status = None
                error_message = None
                pod_number = None
                excel_dict[config_id] = ['=HYPERLINK("https://eportalstage.corp.entsec.com/Provisioning/'
                                         'CDAConfig?configId={0}&tabId=3", "{1}")\r\n'.format(config_id, config_id)]
                if 'JobGUID' in config:
                    job_id = config['JobGUID']
                    error_message = self.get_stage_job_status(job_id)
                    if isinstance(error_message, ProtetoException):
                        Log.error("Error getting status from stage. {}".format(error_message))
                    error_message, pod_number = error_message
                else:
                    status = config['Status']

                Log.info("Failed Config: {}".format(config_id))
                fh.write("Failed Config: {}\n".format(config_id))
                Log.info("Config Link: https://eportalstage.corp.entsec.com/Provisioning/CDAConfig?configId"
                         "={}&tabId=3".format(config_id))
                fh.write("Config Link: https://eportalstage.corp.entsec.com/Provisioning/CDAConfig?configId"
                         "={}&tabId=3\n".format(config_id))
                if status:
                    Log.info(status)
                    fh.write(status + "\n")
                    excel_dict[config_id].append(status)
                else:
                    Log.info("Job ID: {}".format(job_id))
                    fh.write("Job ID: {}\n".format(job_id))
                    Log.info("Error: {}".format(error_message))
                    fh.write("Error: {}\n".format(error_message))
                    Log.info("POD: {}".format(pod_number))
                    fh.write("POD: {}\n".format(pod_number))
                    excel_dict[config_id].append(error_message)

                job_list.append({"Pod": pod_number, "Job_id": job_id})
                excel_dict[config_id].append(pod_number)
                excel_dict[config_id].append('{}'.format(job_id))
                fh.write('-' * 30 + '\n')
            fh.close()
            soak_results_xls = os.path.join(Log.get_log_path(), 'soak_result.xlsx')
            mode = 'a' if os.path.exists(soak_results_xls) is True else None
            ExcelOperation.write_excel(excel_dict, soak_results_xls, columns=['Config ID', 'Error',
                                                                              'POD Number', 'Job ID'],
                                       sheet_name="Job_{}".format(self.loop_index), mode=mode)
            writer = openpyxl.load_workbook(soak_results_xls)
            sheet = writer["Job_{}".format(self.loop_index)]
            sheet.insert_rows(1)
            sheet.merge_cells('A1:D1')
            sheet.insert_rows(2)
            sheet.merge_cells('A2:D2')
            sheet.cell(row=2, column=1).value = '{}'.format(self.job_id)
            sheet.insert_rows(3)
            sheet.merge_cells('A3:D3')
            max_row = sheet.max_row + 1
            if pass_data:
                sheet.merge_cells(('A{0}:D{1}'.format(max_row, max_row)))
                sheet.cell(row=max_row, column=1).value = pass_data
                sheet.cell(row=max_row, column=1).alignment = Alignment(horizontal='left',
                                                                        vertical='top', wrapText=True)
                sheet.row_dimensions[max_row].height = 60
            writer.save(soak_results_xls)
            writer.close()

            if CreateSoakResult.check_clean_lab():
                for job in job_list:
                    pod = job.get("Pod")
                    job_id = job.get("Job_id")
                    CreateSoakResult.get_controller_logs(pod)
                    CreateSoakResult.get_jma_npsjob_logs(controller=pod, guid=job_id)

        except Exception as err:
            Log.error('Exception: {}'.format(err))

    @staticmethod
    def get_controller_logs(controller):
        global NRA_TAR_NAME, AASDK_TAR_NAME

        log_path = Log.get_log_path()
        log_path = os.path.join(log_path, '{}_log'.format(controller))
        if not os.path.exists(log_path):
            os.mkdir(log_path)
        controller = controller + 'ctrl'
        try:
            connection_object = PowerShellConnection(controller, CONTROLLER_USERNAME, CONTROLLER_PASSWORD)
            connection_object.connect()

            Log.info("Create Log Collecting Folder")
            connection_object.execute_cmd('mkdir {}'.format(SOAK_LOG_FOLDER))
            Log.info('Copy NRA Logs')
            copied_nra_log_path = os.path.join(SOAK_LOG_FOLDER, 'nra')
            connection_object.execute_cmd('mkdir {}'.format(copied_nra_log_path))
            connection_object.execute_cmd('copy {0} {1}'.format(NRA_LOG_PATH, copied_nra_log_path))
            NRA_TAR_NAME = os.path.join(SOAK_LOG_FOLDER, NRA_TAR_NAME)
            Log.info('Create Tar for NRA Logs')
            connection_object.execute_cmd('tar -cvzf {0} {1}'.format(NRA_TAR_NAME, copied_nra_log_path))

            Log.info('Copy AASDK Logs')
            copied_aasdk_log_path = os.path.join(SOAK_LOG_FOLDER, 'aasdk')
            connection_object.execute_cmd('mkdir {}'.format(copied_aasdk_log_path))
            connection_object.execute_cmd('copy {0} {1}'.format(AASDK_LOG_PATH, copied_aasdk_log_path))
            AASDK_TAR_NAME = os.path.join(SOAK_LOG_FOLDER, AASDK_TAR_NAME)
            Log.info('Create Tar for AASDK Logs')
            connection_object.execute_cmd('tar -cvzf {0} {1}'.format(AASDK_TAR_NAME, copied_aasdk_log_path))

            download_nra_log_path = os.path.join(log_path, os.path.basename(NRA_TAR_NAME))
            download_aasdk_log_path = os.path.join(log_path, os.path.basename(AASDK_TAR_NAME))
            Log.info('Copy NRA Logs')
            connection_object.get_file(NRA_TAR_NAME, download_nra_log_path)
            Log.info('Copy AASDK Logs')
            connection_object.get_file(AASDK_TAR_NAME, download_aasdk_log_path)
        except Exception as err:
            return ProtetoException(err)

    # @staticmethod
    # def map_jma_network_drives():
    #     Log.info('map_jma_network_drives')
    #     bat_file_path = os.path.join(os.path.dirname(__file__), 'map_jma_network_drives.bat')
    #     subprocess.call([bat_file_path])

    @staticmethod
    def get_jma_npsjob_logs(controller, guid, environment='stage'):
        Log.info('Started copying jobs and jpsjobs logs for POD {0} and guid {1}'.format(controller, guid))
        # CreateSoakResult.map_jma_network_drives()

        log_path = Log.get_log_path()
        log_path = os.path.join(log_path, '{}_log'.format(controller))
        if not os.path.exists(log_path):
            os.mkdir(log_path)

        drives = [r"K:\npsjobs", r"K:\jobs", r"L:\npsjobs", r"L:\jobs", r"M:\npsjobs", r":\jobs"]
        try:
            loop_counter = 0
            folders_list = []
            for source_path in drives:

                source_path = os.path.join(source_path, guid)
                if os.path.isdir(source_path):
                    loop_counter += 1
                    copy_log_path = os.path.join(log_path, 'job_{}'.format(loop_counter))
                    source_path = os.path.join(source_path, "logs")
                    shutil.copytree(source_path, copy_log_path)
                    Log.info('Copied {0} to {1}'.format(source_path, copy_log_path))
                    folders_list.append(copy_log_path)
            tar_file_path = os.path.join(log_path, "jobs_log.tar")
            with tarfile.open(tar_file_path, 'w') as tar:
                for folder in folders_list:
                    tar.add(folder)
            CreateSoakResult.delete_folders(folders_list)
        except Exception as err:
            return ProtetoException(err)

    @staticmethod
    def delete_folders(folders_list):
        Log.info('delete_folders')
        for folder in folders_list:
            shutil.rmtree(folder)
            Log.info('{} folder deleted'.format(folder))

    @staticmethod
    def check_clean_lab():
        if socket.getfqdn().endswith(CDA_DOMAIN):
            return True
        else:
            return False


def main():
    arg = sys.argv
    if len(arg) < 2:
        Log.info('You need to provide the Soak Job ID.\nUSAGE\n\tpython create_soak_results.py <soak_job_id>\n'
                 'Example\n\tpython create_soak_results.py 01010101-1111')
        exit(1)
    Log.info("You have provided {} JOB IDs to get the results".format(len(arg) - 1))

    try:
        Log.info("Start Collecting Soak Results")
        thread_list = []
        for loop_index in range(len(arg) - 1):
            input_job_id = arg[loop_index + 1]
            thread = ProtetoThread(target=collect_results, name="Result Collection for {}".format(input_job_id),
                                   args=(input_job_id, loop_index,))
            thread_list.append(thread)
            thread.start()
            sleep(1)

        Log.info("Wait for all Jobs to be completed")
        for thread in thread_list:
            thread.join()
    except Exception as err:
        Log.error("Exception while collecting the soak results. {}".format(err))


def collect_results(input_job_id, loop_index):
    Log.info("collect_results")
    soak_result_object = CreateSoakResult(input_job_id, loop_index)
    soak_result_object.parse_result()
    soak_result_object.close()


Log.info('------------------------------ Starting the Tool ------------------------------')
if __name__ == '__main__':
    main()
Log.info('------------------------------------ Done ------------------------------------')
