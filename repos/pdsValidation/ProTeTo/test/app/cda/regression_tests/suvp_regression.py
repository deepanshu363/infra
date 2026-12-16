__copyright__ = "Copyright 2020, McAfee"
__author__ = "balu_thomas@mcafee.com"

from lib.cda.portal.portal import CdaPortal
from test.app.cda.unit_tests.input_config.cda_portal_cda_viewer import CdaPortalCred
from lib.cda.api.services import CdaApi
from utils.logger import Log
from utils.proteto_exception import ProtetoException
from utils.proteto_thread import ProtetoThread
from utils.test_result import TestResults
from lib.cda.bls.services import BLSApi
from utils.cda_utils.eportal_api_utils import EportalApiUtils
from lib.cda.aasdk_api.services import AASDKApi

from time import sleep
import re
import os

"""
A test script to create multiple configs with SUVP and lease them verify that there are no failures due to SUVP
"""

PRODUCTS = [
    {'name': 'ePOCUTool', 'id': 70070154, 'rtw': True},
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
    {'name': 'DXL_Broker', 'id': 35, 'rtw': True},
    {'name': 'mcp-win-extension', 'id': 67, 'rtw': True,
     'items': ['AIDe_catalogFramework', 'AIDe_coreCatalog', 'AIDe_MCPSRVER1000',
               'AIDe_mcp_help', 'AIDe_mcc_help']},
    {'name': 'mcp-win-client', 'id': 67, 'rtw': True, 'items': ['AIDp_MCPAGENT1000']},
    {'name': 'DLP_Host', 'id': 70070070, 'rtw': False},
    {'name': 'MAC_CCeXbld', 'id': 77, 'rtw': True},
    {'name': 'MAC_CC', 'id': 54, 'rtw': True},
    {'name': 'ProtectionWorkspace_Service', 'id': 70070091, 'rtw': True},
    {'name': 'ProtectionWorkspace_UI', 'id': 70070090, 'rtw': True},
    {'name': 'MVISION_Endpoint_Updater', 'id': 70070080, 'rtw': True},
    {'name': 'ENDP_ADR_EX', 'id': 70070110, 'rtw': True},
    {'name': 'Quarantine-Mgmt', 'id': 70070089, 'rtw': True},
    {'name': 'MVEDRAGENT', 'id': 70070096, 'rtw': True},
    {'name': 'PHOENIX-SERVER', 'id': 70070103, 'rtw': True},
    {'name': 'MDE_Extension', 'id': 70070043, 'rtw': False, 'items': ['AIDe_EEADMIN', 'AIDe_EEPC']},
    {'name': 'MDE_Client', 'id': 70070042, 'rtw': False, 'items': ['AIDp_EEADMIN_1000', 'AIDp_EEPC____1000']}
]

CLIENTS = {
    "Win 10RS5 x64": {"count": 1}, "Win 10RS5 x86": {"count": 1}, "Win 7 x64": {"count": 1},
    "Win 8.1 x64": {"count": 1}, "Win 10RS4 x64": {"count": 1}, "Win 2008R2": {"count": 1}, "Win 2012R2": {"count": 1},
    "Win 2016": {"count": 1}, "Win 2019": {"count": 1}, "Win 10-19H1 x64": {"count": 1},
    "Win 10-19H2 x64": {"count": 1}, "Win 10-20H2 x64": {"count": 1}, "Win 10-20H2 x86": {"count": 1},
    "Win 10-21H1 x64": {"count": 1}, "Win 10-21H1 x86": {"count": 1}, "Win 10-20H1 x64": {"count": 1},
    "Win 10-20H1 x86": {"count": 1}, "Win 10-19H1 x86": {"count": 1}, "Win 10RS3 x64": {"count": 1},
    "Win 10RS3 x86": {"count": 1}
}

CONFIGS_TO_TEST = {
    1: {'input_data': {'config_name': 'ProTeTo_SUVP_RGRSN_PPCT',
                       'machines': {
                           **{'CONTROLLER': {'count': 1}, 'EPO Server': {'count': 1}, 'SQL Server': {'count': 1},
                              'DXL Broker': {'count': 1}
                              }, **CLIENTS},
                       'software': {'SUVP': {'version': '*.*'}}
                       },
        'timeout': 21600
        },
    2: {'input_data': {'config_name': 'ProTeTo_SUVP_EPO_MA',
                       'machines': {
                           **{'CONTROLLER': {'count': 1}, 'EPO Server': {'count': 1}, 'SQL Server': {'count': 1}
                              }, **CLIENTS},
                       'software': {'MA': {'version': ''}, 'SUVP': {'version': '*.*'}}
                       },
        'timeout': 10000
        },
    3: {'input_data': {'config_name': 'ProTeTo_SUVP_CLIENTS_ONLY',
                       'machines': {**{'CONTROLLER': {'count': 1},
                                       }, **CLIENTS},
                       'software': {'EPO': {'delete': True}, 'SUVP': {'version': '*.*'}}
                       },
        'timeout': 5000
        }
}

username, password = CdaPortalCred.get_cred()

exclude_vm_list = ['sql']

WINDOWS_USER = 'cdaauto'
WINDOWS_PASSWORD = 'cdaauto'
SUVP_FOLDER_PATH = 'C:\\Automation\\SUVP'
WINDOWS_UPDATE_LOG_PATH = os.path.dirname(SUVP_FOLDER_PATH)


def download_file(pod_number, client_name, source, destination):
    Log.info("-- download_file() --")
    aasdk_obj = None
    try:
        aasdk_obj = AASDKApi(pod_number)
        response = aasdk_obj.download_file(client_name, source, destination)
        if not response['status']:
            return_value = ProtetoException('Error while downloading file to {0}. {1}'.format(client_name,
                                                                                              response['response']))
        else:
            return_value = 0
    except Exception as err:
        return_value = ProtetoException(err)
    finally:
        if aasdk_obj is not None:
            aasdk_obj.get_http_connection().close()
    return return_value


def execute_async(pod_number, client_name, command):
    Log.info("-- execute_async --")
    aasdk_obj = None
    try:
        aasdk_obj = AASDKApi(pod_number)
        response = aasdk_obj.execute_async(client_name, command, timeout=60, prepend_command=True)
        if not response['status']:
            raise Exception('Error while executing command in {0}. {1}'.format(client_name, response['response']))
        pid = response['response']["PID"]
        start_time = response['response']["startTime"]
        response = aasdk_obj.get_execute_status(client_name, pid, start_time)
        if not response['status']:
            raise Exception('Error while getting the status of executing command in {0}. {1}'.
                            format(client_name, response['response']))
        return_value = 0
    except Exception as err:
        return_value = ProtetoException(err)
    finally:
        if aasdk_obj is not None:
            aasdk_obj.get_http_connection().close()
    return return_value


def create_and_lease(config, result_object, timeout):
    Log.info("-- create_and_lease() --")
    name = config['config_name']
    api_object = None
    return_value = None
    try:
        config_id = create_config(name, config, result_object)
        if isinstance(config_id, ProtetoException):
            raise config_id
        if config_id == 1:
            raise ProtetoException('Could not filter the config')

        input_dict = {"Config_Id": config_id, "Execute_Inputs": {"Type": "LEASE"}}
        api_object = CdaApi(username, password)
        step_id = result_object.add_test_case("Lease_Config_{}".format(name))
        status = EportalApiUtils.lease_config_and_wait_till_end(api_object, config_id, input_dict, timeout)
        if isinstance(status, ProtetoException):
            result_object.update_test_case_status(step_id, 'Fail')
            result_object.update_test_case_exit_message(step_id, ProtetoException)
            raise status
        elif status.status.lower() != 'completed':
            result_object.update_test_case_status(step_id, 'Fail')
            result_object.update_test_case_exit_message(step_id, status.comments)
        else:
            result_object.update_test_case_status(step_id, 'Pass')
        return_value = status
    except Exception as err:
        return_value = ProtetoException("Exception in create_and_lease function for config {0}. {1}".format(name, err))
    finally:
        if api_object is not None:
            api_object.close()
        return return_value


def create_config(name, in_dict, result_object):
    Log.info("-- create_config() --")
    portal = None
    step_id = result_object.add_test_case('create_config {}'.format(name))
    try:
        portal = CdaPortal(username, password, check_browser=False, headless=True)
        Log.info("Create Config {}".format(name))
        config_id = portal.create_config(in_dict)
        portal.close()
        if isinstance(config_id, ProtetoException):
            result_object.update_test_case_status(step_id, 'Fail')
            result_object.update_test_case_exit_message(step_id,
                                                        "Error while creating config for {}".format(name))
            return ProtetoException("Error while creating config for {}".format(name))
        Log.info("Config Created")
        result_object.update_test_case_status(step_id, 'Pass')
        return config_id
    except Exception as err:
        if portal is not None:
            portal.close()
        result_object.update_test_case_status(step_id, 'Fail')
        result_object.update_test_case_exit_message(step_id, 'Error while creating config. {}'.format(err))
        return ProtetoException('Error while creating config. {}'.format(err))


def free_lease(job_id, result_object):
    Log.info('--free_lease() --')
    return_value = None
    api_object = None
    step_id = result_object.add_test_case('FREE_SUVP_LEASES {0}'.format(job_id))
    try:
        api_object = CdaApi(username, password)
        response = api_object.free_lease(job_id)
        if response == 1 or isinstance(response, ProtetoException):
            raise ProtetoException('Error while freeing the POD for {0}. {1}'.format(job_id, response))
        return_value = 0
    except Exception as err:
        return_value = ProtetoException('Exception while freeing the POD. {0}'.format(err))
    finally:
        if isinstance(return_value, ProtetoException):
            result_object.update_test_case_status(step_id, 'Fail')
        else:
            result_object.update_test_case_status(step_id, 'Pass')
        if api_object is not None:
            api_object.close()
        return return_value


def delete_config(config_name, result_object):
    Log.info('-- delete_config() --')
    return_value = None
    portal = None
    step_id = result_object.add_test_case('DELETE_CONFIG {0}'.format(config_name))
    try:
        portal = CdaPortal(username, password, check_browser=False, headless=True)
        Log.info("Delete Config {}".format(config_name))
        response = portal.delete_config_by_name(config_name)
        if response == 1 or isinstance(response, ProtetoException):
            return_value = ProtetoException('Error while deleting the config {0}. {1}'.format(config_name, response))
        else:
            return_value = 0
    except Exception as err:
        return_value = ProtetoException('Exception while deleting config. {0}'.format(err))
    finally:
        if isinstance(return_value, ProtetoException):
            result_object.update_test_case_status(step_id, 'Fail')
        else:
            result_object.update_test_case_status(step_id, 'Pass')
        if portal is not None:
            portal.close()
        return return_value


def update_config_data():
    Log.info("-- update_config_data() --")
    ma_version = None
    for product in PRODUCTS:
        if product['name'] == 'MA':
            ma_version = product['version']
        CONFIGS_TO_TEST[1]['input_data']['software'].update({product['name']: {'version': product['version']}})
    CONFIGS_TO_TEST[2]['input_data']['software']['MA']['version'] = ma_version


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


def get_windows_update_log(job_object, result_object):
    """

    Args:
        result_object:
        job_object (lib.cda.api.objects.job_status.JobStatus):

    Returns:

    """
    Log.info('-- get_windows_update_log() --')
    step_id = result_object.add_test_case('COPY_WINDOWS_UPDATE_LOG_{}'.format(job_object.pod_number))
    try:
        match = re.search(r'\[([\w,\s]+)\]', job_object.comments)
        machines = []
        if match:
            machines = match.group(1).strip().replace(' ', '').split(',')

        machines = list(set(machines))
        fail_flag = False
        for machine in machines:
            cmd = "powershell -command \"& {& Get-WindowsUpdateLog -ETLPath " + SUVP_FOLDER_PATH + " -LogPath " + \
                  WINDOWS_UPDATE_LOG_PATH + " }\""
            response = execute_async(job_object.pod_number, machine, cmd)
            if isinstance(response, ProtetoException):
                fail_flag = True
                continue
            zip_name = machine + '_windows_update_log.zip'
            cmd = "powershell -command \"& {& 'Compress-Archive' -LiteralPath '" + WINDOWS_UPDATE_LOG_PATH + \
                  "\\WindowsUpdate.log' -DestinationPath " + zip_name + " }\""
            response = execute_async(job_object.pod_number, machine, cmd)
            if isinstance(response, ProtetoException):
                fail_flag = True
                continue
            destination = os.path.join(Log.get_log_path(), "_" + machine + '_windows_update_log.zip')
            response = download_file(job_object.pod_number, machine,
                                     WINDOWS_UPDATE_LOG_PATH + '\\' + zip_name, destination)
            if response:
                fail_flag = True
                Log.critical("Windows Update Log Copy Failed")

        if fail_flag:
            raise ProtetoException("Copying Windows Update log failed somewhere. CHeck the logs.")

    except Exception as err:
        Log.error("Exception while getting the windows Update log. {}".format(err))
        result_object.update_test_case_status(step_id, 'Fail')
        result_object.update_test_case_exit_message(step_id,
                                                    "Exception while getting the windows Update log. {}".format(err))
    else:
        result_object.update_test_case_status(step_id, "Pass")


def main():
    result_object = TestResults(test_suite_name='CDA_SUVP_REGRESSION')
    return_value = None
    try:
        status = get_latest_builds()
        if isinstance(status, ProtetoException):
            raise status
        update_config_data()
        config_dict = {}
        for config in CONFIGS_TO_TEST:
            config_name = CONFIGS_TO_TEST[config]['input_data']['config_name']
            thread = ProtetoThread(target=create_and_lease, name="create_" + config_name,
                                   args=(CONFIGS_TO_TEST[config]['input_data'], result_object,
                                         CONFIGS_TO_TEST[config]['timeout']))
            config_dict[thread] = ''
            thread.start()
            sleep(60)
        Log.info("Create/Lease Threads Started")

        fail_flag = False
        for thread in config_dict:
            return_value = thread.join()
            if isinstance(return_value, ProtetoException):
                fail_flag = True
                Log.error("Thread {0} failed with error: {1}".format(thread.getName(), return_value))
            else:
                config_dict[thread] = return_value

        if fail_flag:
            Log.critical('One or more Lease have failed.')
        Log.info("Create/Lease of Configs Completed.")

        exit_message = ''
        for config in config_dict:
            job_object = config_dict[config]
            if job_object.status.lower() != 'completed':
                if 'suvp' in job_object.comments.lower():
                    exit_message += 'SUVP Error in POD #{}. {}'.format(job_object.pod_number,
                                                                       job_object.comments.lower()) + "\n"
                    get_windows_update_log(job_object, result_object)

        Log.step('Free Leases')
        for config in config_dict:
            job_object = config_dict[config]
            if job_object.status.lower() == 'completed':
                api_test_result = free_lease(job_object.guid, result_object)
                if isinstance(api_test_result, ProtetoException):
                    fail_flag = True

        if fail_flag:
            Log.critical('Freeing Lease failed somewhere.')

        Log.step('Delete Configs')
        thread_list = []
        for config in config_dict:
            job_object = config_dict[config]
            if job_object.status.lower() == 'completed':
                thread = ProtetoThread(target=delete_config, name="delete_" + job_object.config_name,
                                       args=(job_object.config_name, result_object))
                thread_list.append(thread)
                thread.start()
                sleep(30)
        Log.info("Delete Threads Started")

        for thread in thread_list:
            return_value = thread.join()
            if isinstance(return_value, ProtetoException):
                fail_flag = True
                Log.error("Thread {0} failed with error: {1}".format(thread.getName(), return_value))

        if fail_flag:
            Log.critical('One or more Delete Thread have failed.')

        Log.info("SUVP Test Steps Completed.")
        if exit_message != '':
            result_object.set_test_suite_exit_message(exit_message)
            return_value = 1
        else:
            result_object.set_test_suite_exit_message('No SUVP Errors found')
            result_object.set_test_suite_status('Pass')
            return_value = 0

    except Exception as error:
        Log.error("Exception: {}".format(error))
        return_value = ProtetoException('{}'.format(error))
    finally:
        result_object.save_test_results(publish=True)
        return return_value


if __name__ == '__main__':
    Log.info('------------------------------- Starting SUVP Lease Test -------------------------------')
    final_value = main()
    Log.info('---------------------------------------- Done ----------------------------------------')
    if not final_value:
        exit(0)
    else:
        exit(1)
