__copyright__ = "Copyright 2021, McAfee"
__author__ = "balu_thomas@mcafee.com"

from utils.logger import Log
from utils.proteto_exception import ProtetoException
from utils.proteto_thread import ProtetoThread
from utils.test_result import TestResults
from utils.power_shell_connection import PowerShellConnection
from utils.ssh_connection import SshConnection
from utils.http_connection import HttpConnection
from test.app.cda.unit_tests.input_config.cda_portal_cda_viewer import CdaPortalCred

from lib.cda.portal.portal import CdaPortal
from lib.cda.api.services import CdaApi

from datetime import datetime
from time import sleep

THREAD_SLEEP = 59

CONFIGS_TO_TEST = {
    1: {'input_data': {'config_name': 'ProTeTo-SNAPSHOT_TEST-CTRL-CLIENT',
                       'machines': {'CONTROLLER': {'count': 1},
                                    'Win 10RS5 x64': {"count": 1},
                                    "Win 10RS5 x86": {"count": 1}},
                       'software': {'EPO': {'delete': True}}
                       },
        'will_power_cycle': False,
        'timeout': 4800,
        },
    2: {'input_data': {'config_name': 'ProTeTo-SNAPSHOT_TEST-ALL',
                       'machines': {'CONTROLLER': {'count': 1},
                                    'EPO Server': {'count': 1},
                                    'SQL Server': {'count': 1},
                                    "Red Hat Enterprise Linux Server release 7.2": {"count": 1},
                                    "OSX 10.13 High Sierra": {"count": 1},
                                    "Win 10RS5 x64": {"count": 1},
                                    "CentOS 7.3": {"count": 1}},
                       'software': {'MA': {'version': '5.7.0.194.1'}}
                       },
        'will_power_cycle': True,
        'timeout': 7200
        }
}


class EPortalSnapshotRegression:

    def __init__(self, config):
        self.__username, self.__password = CdaPortalCred.get_cred()
        self.input_data = config['input_data']
        self.will_power_cycle = config['will_power_cycle']
        self.timeout = config['timeout']
        self.config_id = None
        self.config_name = None
        self.job_id = None
        self.job_status = None
        self.pod_number = None
        self.snapshot_list = []
        self.machines = None

    def get_username(self):
        return self.__username

    def get_password(self):
        return self.__password

    def create_config(self):
        self.config_name = self.input_data['config_name']
        Log.step("Create Config: {}".format(self.config_name))
        step_id = result_obj.add_test_case('CREATE_CONFIG_{}'.format(self.config_name))

        return_value = 1
        portal_object = None
        try:
            portal_object = CdaPortal(username=self.get_username(), password=self.get_password(), headless=True)
            response = portal_object.create_config(self.input_data)
            if isinstance(response, ProtetoException) or response == 1:
                raise ProtetoException(response)
            self.config_id = response
            return_value = 0
            result_obj.update_test_case_status(step_id, 'Pass')
        except Exception as err:
            Log.error("Exception while creating config {0}. {1}".format(self.config_name, err))
            result_obj.update_test_case_status(step_id, 'Fail')
            result_obj.update_test_case_exit_message(step_id, 'Exception while creating config')
        finally:
            if portal_object is not None:
                portal_object.close()
            return return_value

    def lease_config(self):
        Log.step("Lease Config: {}".format(self.config_name))
        step_id = result_obj.add_test_case('LEASE_CONFIG_{}'.format(self.config_name))
        input_dict = {"Config_Id": self.config_id, "Execute_Inputs": {"Type": "LEASE"}}

        return_value = 1
        api_object = None
        try:
            api_object = CdaApi(username=self.get_username(), password=self.get_password())
            response = api_object.create_pod(input_dict)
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
            Log.error("Exception while leasing the config {0}. {1}".format(self.config_name, err))
            result_obj.update_test_case_status(step_id, 'Fail')
            result_obj.update_test_case_exit_message(step_id, 'Exception while leasing the config')
        finally:
            if api_object is not None:
                api_object.close()
            return return_value

    def get_job_status_and_pod_number(self):
        Log.step('Get Job Status of {}'.format(self.job_id))
        step_id = result_obj.add_test_case('GET_JOB_STATUS_{}'.format(self.job_id))
        return_value = 1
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
            else:
                return_value = 0
                self.job_status = True
                result_obj.update_test_case_status(step_id, 'Pass')
                self.machines = self.__get_machines()
            self.pod_number = job_status_response.pod_number
        except Exception as err:
            Log.error("Exception while getting job status of {0}. {1}".format(self.job_id, err))
            result_obj.update_test_case_status(step_id, 'Pass')
            result_obj.update_test_case_exit_message(step_id, 'Exception while getting job status')
        finally:
            if api_object is not None:
                api_object.close()
            return return_value

    def free_pod(self):
        Log.step('Free POD of {}'.format(self.job_id))
        step_id = result_obj.add_test_case("FREE_POD_{}".format(self.job_id))
        return_value = 1
        api_object = None
        try:
            api_object = CdaApi(username=self.get_username(), password=self.get_password())
            response = api_object.free_lease(self.job_id)
            if isinstance(response, (ProtetoException, int)) or not response['status']:
                raise ProtetoException(response)
            Log.info("POD Freed, lets sleep for sometime")
            result_obj.update_test_case_status(step_id, 'Pass')
            sleep(120)
            return_value = 0
        except Exception as err:
            Log.error("Exception while freeing the POD of {0}. {1}".format(self.job_id, err))
            result_obj.update_test_case_status(step_id, 'Fail')
            result_obj.update_test_case_exit_message(step_id, "Exception while freeing the POD of {0}")
        finally:
            if api_object is not None:
                api_object.close()
            return return_value

    def delete_config(self):
        Log.step('Delete Config {}'.format(self.config_name))
        step_id = result_obj.add_test_case('DELETE_CONFIG_{}'.format(self.config_name))
        return_value = 1
        portal_obj = None
        try:
            portal_obj = CdaPortal(username=self.get_username(), password=self.get_password(), headless=True)
            portal_obj.clear_filter_id()
            portal_obj.clear_filter_name()
            portal_obj.show_all_configs(False)
            portal_obj.get_browser().refresh()
            response = portal_obj.delete_config_by_name(config_name=self.config_name)
            if response != 0:
                raise ProtetoException('Deletion of config {0} failed. {1}'.format(self.config_name, response))
            else:
                return_value = 0
                result_obj.update_test_case_status(step_id, 'Pass')
        except Exception as err:
            Log.error("Exception while Deleting the Config {0}. {1}".format(self.config_name, err))
            result_obj.update_test_case_status(step_id, "Fail")
            result_obj.update_test_case_exit_message(step_id, "Exception while Deleting the Config")
        finally:
            if portal_obj is not None:
                portal_obj.close()
            return return_value

    def create_snapshot(self, snapshot_name):
        return self.__snapshot_action(snapshot_name, 'CREATE')

    def revert_snapshot(self, snapshot_name):
        return self.__snapshot_action(snapshot_name, 'REVERT')

    def delete_snapshot(self, snapshot_name):
        return self.__snapshot_action(snapshot_name, 'DELETE')

    def __snapshot_action(self, snapshot_name, action):
        Log.step('{0} Snapshot of POD {1}'.format(action, self.pod_number))
        step_id = result_obj.add_test_case('{0}_SNAPSHOT_{1}'.format(action, self.pod_number))
        return_value = 1
        portal_obj = None
        try:
            portal_obj = CdaPortal(username=self.get_username(), password=self.get_password(), headless=True)
            portal_obj.show_all_configs(False)
            portal_obj.clear_filter_id()
            portal_obj.clear_filter_name()
            portal_obj.get_browser().refresh()
            manage_obj = portal_obj.click_on_manage_link(self.config_id, self.job_id)
            if isinstance(manage_obj, ProtetoException):
                raise manage_obj
            response = manage_obj.open_pod_actions()
            if isinstance(response, ProtetoException):
                raise response
            if action.lower() == 'create':
                response = manage_obj.create_snapshot(snapshot_name)
            elif action.lower() == 'revert':
                response = manage_obj.revert_snapshot(snapshot_name)
            elif action.lower() == 'delete':
                response = manage_obj.delete_snapshot(snapshot_name)
            if response != 0:
                raise ProtetoException('Error in {0} snapshot of POD {1}. {2}'.format(action, self.pod_number,
                                                                                      response))
            else:
                return_value = 0
                result_obj.update_test_case_status(step_id, 'Pass')
                Log.info("Let's sleep for 4 minutes.")
                sleep(240)
            portal_obj.reopen()
            portal_obj.show_all_configs(False)
            portal_obj.clear_filter_name()
            portal_obj.clear_filter_id()
        except Exception as err:
            Log.error("Exception in {0} snapshot of POD {1}. {2}".format(action, self.pod_number, err))
            result_obj.update_test_case_status(step_id, "Fail")
            result_obj.update_test_case_exit_message(step_id, "Exception while {0} snapshot".format(action))
        finally:
            if portal_obj is not None:
                portal_obj.close()
            return return_value

    def turn_off_pod(self):
        return self.__turn_on_off_pod('OFF')

    def turn_on_pod(self):
        return self.__turn_on_off_pod('ON')

    def __turn_on_off_pod(self, action):
        Log.step('Turning {0} POD {1}'.format(action, self.pod_number))
        step_id = result_obj.add_test_case('TURN_{0}_{1}'.format(action, self.pod_number))
        return_value = 1
        portal_obj = None
        try:
            portal_obj = CdaPortal(username=self.get_username(), password=self.get_password(), headless=True)
            portal_obj.show_all_configs(False)
            portal_obj.clear_filter_id()
            portal_obj.clear_filter_name()
            portal_obj.get_browser().refresh()
            manage_obj = portal_obj.click_on_manage_link(self.config_id, self.job_id)
            if isinstance(manage_obj, ProtetoException):
                raise manage_obj
            response = manage_obj.open_pod_actions()
            if isinstance(response, ProtetoException):
                raise response
            if action.lower() == 'on':
                response = manage_obj.turn_on_pod(timeout=240)
            else:
                response = manage_obj.turn_off_pod(timeout=240)
            if response != 0:
                raise ProtetoException('Error while turning {0} POD {1}. {2}'.format(action, self.pod_number, response))
            else:
                return_value = 0
                result_obj.update_test_case_status(step_id, 'Pass')
            portal_obj.reopen()
            portal_obj.show_all_configs(False)
            portal_obj.clear_filter_name()
            portal_obj.clear_filter_id()
            Log.info("Let's sleep for sometime")
            sleep(300)
        except Exception as err:
            Log.error("Exception while turning {0} POD {1}. {2}".format(action, self.pod_number, err))
            result_obj.update_test_case_status(step_id, "Fail")
            result_obj.update_test_case_exit_message(step_id, "Exception while turning {} POD".format(action))
        finally:
            if portal_obj is not None:
                portal_obj.close()
            return return_value

    def __get_machines(self):
        cda_api_obj = None
        try:
            eportal_user, eportal_password = CdaPortalCred.get_cred()
            cda_api_obj = CdaApi(username=eportal_user, password=eportal_password)
            machines = cda_api_obj.get_pod_machines_info(self.job_id)
            return_dict = {}
            for machine in machines:
                machine_name = machine['Machine_Name'].lower()
                if machine_name.endswith('ctrl'):
                    continue
                return_dict.update({machine_name: [machine['OS_Type'].lower(), machine['IP']]})
        except Exception as err:
            return_dict = ProtetoException("Error while trying to get POD Info. {0}".format(err))
        finally:
            if cda_api_obj is not None:
                cda_api_obj.close()
        return return_dict

    def __read_write_file(self, action, file_name, content):
        try:
            for machine in self.machines:
                if self.machines[machine][0] == 'windows':
                    connection_obj = PowerShellConnection(self.machines[machine][1], 'cdaauto', 'cdaauto')
                    connection_obj.connect()
                    if action.lower() == 'read':
                        output = connection_obj.execute_cmd('type {}'.format(file_name))
                    else:
                        output = connection_obj.execute_cmd('echo {0} > {1}'.format(content, file_name))
                elif self.machines[machine][0] == 'linux':
                    connection_obj = SshConnection(self.machines[machine][1], 'appsadm', 'welcome')
                    connection_obj.connect()
                    if action.lower() == 'read':
                        output = connection_obj.execute_cmd('cat {}'.format(file_name))
                    else:
                        output = connection_obj.execute_cmd('echo {0} > {1}'.format(content, file_name))
                else:
                    connection_obj = SshConnection(self.machines[machine][1], 'interop', 'Welcome2mcafee')
                    connection_obj.connect()
                    if action.lower() == 'read':
                        output = connection_obj.execute_cmd('cat {}'.format(file_name))
                    else:
                        output = connection_obj.execute_cmd('echo {0} > {1}'.format(content, file_name))
                connection_obj.disconnect()
                Log.debug('Output in {0}: {1}'.format(machine, output))
                if output['status'] and not len(output['error']):
                    Log.info("{0} file succeeded in {1}".format(action, machine))
                else:
                    Log.error("Error in {0} file in {1}".format(action, machine))
                    raise Exception("Error in {0} file in {1}".format(action, machine))
            return 0
        except Exception as err:
            Log.error("Exception in {0} file in POD {1}. {2}".format(action, self.pod_number, err))
            return ProtetoException("Exception in {0} file in POD {1}.".format(action, self.pod_number))

    def read_file(self, file_name, verify_content):
        return self.__read_write_file('READ', file_name, verify_content)

    def write_file(self, file_name, content):
        return self.__read_write_file('WRITE', file_name, content)

    def get_epo_status(self):
        try:
            epo = [machine for machine in self.machines if machine.lower().endswith('epo')]
            if not len(epo):
                Log.warn("No ePO in the POD")
                return 0
            epo = epo[0]
            epo_url = 'https://{0}.cda.bea.lab:8443/'.format(epo)
            connection = HttpConnection(epo_url, 'admin', 'mcst')
            response = connection.get('remote/epo.getVersion', verify_ssl=False)
            if response.status_code != 200:
                raise Exception('Error file looking for MDE Policy in {0}. {1}'.format(epo, response.text))
            connection.close()
            return 0
        except Exception as err:
            Log.error("Exception while checking the epo Status. {}".format(err))
            return ProtetoException(err)


def test(pod_class_object):
    out = pod_class_object.create_config()
    if out:
        return False
    out = pod_class_object.lease_config()
    if out:
        return False
    out = pod_class_object.get_job_status_and_pod_number()
    if out:
        return False

    snapshot_name = 'ProTeTo_Snapshot_1'
    out = pod_class_object.create_snapshot(snapshot_name)
    if out:
        return False
    pod_class_object.snapshot_list.append(snapshot_name)

    out = pod_class_object.write_file('Snaphshot_1.txt', 'aaaaaaa')
    if out:
        return False

    snapshot_name = 'ProTeTo_Snapshot_2'
    out = pod_class_object.create_snapshot(snapshot_name)
    if out:
        return False
    pod_class_object.snapshot_list.append(snapshot_name)

    out = pod_class_object.revert_snapshot(pod_class_object.snapshot_list[0])
    if out:
        return False

    step_id = result_obj.add_test_case('CHECK_EPO_AFTER_SNAPSHOT_REVERT')
    out = pod_class_object.get_epo_status()
    if out:
        result_obj.update_test_case_status(step_id, 'Fail')
        return False
    result_obj.update_test_case_status(step_id, 'Pass')

    step_id = result_obj.add_test_case('CHECK_FILES_AFTER_SNAPSHOT_REVERT')
    out = pod_class_object.read_file('Snaphshot_1.txt', 'aaaaaaa')
    # File will not present after reverting first Snapshot
    if not out:
        result_obj.update_test_case_status(step_id, 'Fail')
        return False
    result_obj.update_test_case_status(step_id, 'Pass')

    out = pod_class_object.revert_snapshot(pod_class_object.snapshot_list[1])
    if out:
        return False

    step_id = result_obj.add_test_case('CHECK_EPO_AFTER_SNAPSHOT_REVERT')
    out = pod_class_object.get_epo_status()
    if out:
        result_obj.update_test_case_status(step_id, 'Fail')
        return False
    result_obj.update_test_case_status(step_id, 'Pass')

    step_id = result_obj.add_test_case('CHECK_FILES_AFTER_SNAPSHOT_REVERT')
    out = pod_class_object.read_file('Snaphshot_1.txt', 'aaaaaaa')
    if out:
        result_obj.update_test_case_status(step_id, 'Fail')
        return False
    result_obj.update_test_case_status(step_id, 'Pass')

    if pod_class_object.will_power_cycle:
        out = pod_class_object.turn_off_pod()
        if out:
            return False
        out = pod_class_object.turn_on_pod()
        if out:
            return False

    step_id = result_obj.add_test_case('CHECK_EPO_AFTER_REBOOT')
    out = pod_class_object.get_epo_status()
    if out:
        result_obj.update_test_case_status(step_id, 'Fail')
        return False
    result_obj.update_test_case_status(step_id, 'Pass')

    step_id = result_obj.add_test_case('CHECK_FILES_AFTER_REBOOT')
    out = pod_class_object.read_file('Snaphshot_1.txt', 'aaaaaaa')
    if out:
        result_obj.update_test_case_status(step_id, 'Fail')
        return False
    result_obj.update_test_case_status(step_id, 'Pass')

    out = pod_class_object.delete_snapshot(pod_class_object.snapshot_list[1])
    if out:
        return False

    out = pod_class_object.revert_snapshot(pod_class_object.snapshot_list[0])
    if out:
        return False

    step_id = result_obj.add_test_case('CHECK_EPO_AFTER_SNAPSHOT_REVERT')
    out = pod_class_object.get_epo_status()
    if out:
        result_obj.update_test_case_status(step_id, 'Fail')
        return False
    result_obj.update_test_case_status(step_id, 'Pass')

    step_id = result_obj.add_test_case('CHECK_FILES_AFTER_SNAPSHOT_REVERT')
    out = pod_class_object.read_file('Snaphshot_1.txt', 'aaaaaaa')
    if not out:
        result_obj.update_test_case_status(step_id, 'Fail')
        return False
    result_obj.update_test_case_status(step_id, 'Pass')

    out = pod_class_object.free_pod()
    if out:
        return False
    out = pod_class_object.delete_config()
    if out:
        return False

    return True


def main():
    thread_list = []
    for index in CONFIGS_TO_TEST.keys():
        config = CONFIGS_TO_TEST[index]
        pod_class_object = EPortalSnapshotRegression(config)
        thread = ProtetoThread(target=test, name='ePortal_SNAPSHOT_RGRSN_{}'.format(index), args=(pod_class_object,))
        thread_list.append(thread)
        thread.start()
        sleep(THREAD_SLEEP)

    fail_flag = False
    for thread in thread_list:
        return_value = thread.join()
        if isinstance(return_value, ProtetoException) or not return_value:
            Log.fatal("Error in thread {0}. {1}".format(thread.name, return_value))
            fail_flag = True
        else:
            Log.info("Thread {0} passed. {1}".format(thread.name, return_value))

    if fail_flag:
        return ProtetoException('One or more Test Thread Failed. Please check the logs.')
    else:
        return 0


if __name__ == '__main__':
    Log.info('------------------------------ Starting ePortal Snapshot Regression Test ------------------------------')
    result_obj = TestResults(test_suite_name='CDA_ePortal_Snapshot_Regression')
    if isinstance(main(), ProtetoException):
        result_obj.set_test_suite_status('Fail')
        result_obj.save_test_results(publish=True)
        exit(1)
    else:
        result_obj.set_test_suite_status('Pass')
        result_obj.save_test_results(publish=True)
        exit(0)
    Log.info('---------------------------------------- Done ----------------------------------------')
