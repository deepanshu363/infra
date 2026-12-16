__copyright__ = "Copyright 2020, McAfee"
__author__ = "balu_thomas@mcafee.com"

from lib.cda.portal.portal import CdaPortal
from test.app.cda.unit_tests.input_config.cda_portal_cda_viewer import CdaPortalCred
from lib.cda.api.services import CdaApi
from utils.logger import Log
from utils.proteto_exception import ProtetoException
from utils.proteto_thread import ProtetoThread
from utils.test_result import TestResults
from utils.http_connection import HttpConnection
from lib.cda.aasdk_api.services import AASDKApi
from lib.cda.bls.services import BLSApi

from datetime import datetime
from time import sleep
from copy import deepcopy
from random import randint

"""
A test script to create multiple configs and lease them
"""

PRODUCTS = {
    'MA': {'id': 32, 'rtw': True, 'items': ['AIDe_EPOAGENTMETA', 'AIDp_EPOAGENT3000', 'AIDp_EPOAGENT3000META',
                                            'AIDp_EPOAGENT5000META', 'AIDp_EPOAGENT3700LYNX', 'AIDp_EPOAGENT3700MACX',
                                            'AIDp_EPOAGENT4600MLOS']},
    'MDE_Extension': {'id': 70070043, 'rtw': False, 'items': ['AIDe_EEADMIN', 'AIDe_EEPC']},
    'MDE_Client': {'id': 70070042, 'rtw': False, 'items': ['AIDp_EEADMIN_1000', 'AIDp_EEPC____1000']}
}

cda_config = {'config_name': "ProTeTo -",
              'software': {"MA": {"version": "*.*"},
                           "MDE_Client": {"version": "*.*"},
                           "MDE_Extension": {"version": "*.*"},
                           },
              'machines': {'CONTROLLER': {'count': 1}, 'EPO Server': {'count': 1}, 'SQL Server': {'count': 1},
                           'Win 10RS4 x64': {'count': 1}, 'Win 10RS4 x86': {'count': 1}
                           }
              }

total_configs = 3

username, password = CdaPortalCred.get_cred()

exclude_vm_list = ['sql']


def get_latest_builds(product_name):
    bls_obj = None
    return_value = None
    try:
        Log.info("Get latest build of {}".format(product_name))
        bls_obj = BLSApi()
        product = PRODUCTS[product_name]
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
        sleep(1)
        return_value = version_list
    except Exception as err:
        Log.error("Error while getting latest build. {}".format(err))
        return_value = ProtetoException("Error while getting latest build. {}".format(err))
    finally:
        if bls_obj is not None:
            bls_obj.close()
        return return_value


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


def get_job_status(name, lease_job_id, api_object, result_object, get_pod_config=None):
    Log.info("-- get_job_status() --")
    step_id = result_object.add_test_case('get_job_status {}'.format(name))
    try:
        Log.info("Wait for the Lease job to Complete. Max wait period is 2 hours.")
        sleep(5)
        start_time = datetime.now()
        while True:
            job_status_response = api_object.get_job_status(lease_job_id)
            response_string = ''
            if isinstance(job_status_response, dict) and 'response' in job_status_response:
                response_string = job_status_response.get('response')
            if job_status_response == 1 or not job_status_response.get('status'):
                result_object.update_test_case_status(step_id, 'Fail')
                return ProtetoException("Error while checking job status. {}".format(response_string))
            job_status_response = job_status_response.get('response')
            job_status = job_status_response.get('Content').get('Job_Status')
            pod_number = job_status_response.get('Content').get('Pod_Number')
            if job_status.lower() == 'completed_with_error':
                result_object.update_test_case_status(step_id, 'Fail')
                return ProtetoException("The lease job failed with error. {}".format(response_string))
            if job_status.lower() == 'completed':
                break
            if (datetime.now() - start_time).total_seconds() > 7200:
                result_object.update_test_case_status(step_id, 'Fail')
                return ProtetoException("Timeout while waiting for the job to complete.")
            sleep(300)
        Log.info("Lease Job Completed for config {}".format(name))
        result_object.update_test_case_status(step_id, 'Pass')
        if get_pod_config:  # and job_status_response is not None:
            return job_status_response.get('Content').get('Pod_Config')
        return job_status, pod_number
    except Exception as err:
        result_object.update_test_case_status(step_id, 'Fail')
        return ProtetoException("Error while getting the job status. {}".format(err))


def create_and_lease(config, api_object, result_object):
    Log.info("-- create_and_lease() --")
    name = config['config_name']
    try:
        config_id = create_config(name, config, result_object)
        if isinstance(config_id, ProtetoException):
            return config_id
        if config_id == 1:
            return ProtetoException('Could not filter the config')

        lease_job_id = lease_config(name, config_id, api_object, result_object)
        if isinstance(lease_job_id, ProtetoException):
            return lease_job_id

        job_status = get_job_status(name, lease_job_id, api_object, result_object)
        if isinstance(job_status, ProtetoException):
            return job_status

        return config_id, lease_job_id, job_status[1]
    except Exception as err:
        return ProtetoException("Exception in create_and_lease function for config {0}. {1}".format(name, err))


def lease_config(name, config_id, api_object, result_object, lease_type='LEASE', test_name=None):
    Log.info("-- lease_config() --")
    step_id = result_object.add_test_case('lease_config {}'.format(name))
    try:
        sleep(randint(1, 5))
        Log.info("Lease the Config {0} for type {1}".format(config_id, lease_type))
        input_dict = {"Config_Id": config_id, "Execute_Inputs": {"Type": lease_type}}
        if test_name:
            input_dict["Execute_Inputs"]["Test_Name"] = test_name
        lease_response = api_object.create_pod(input_dict)
        if lease_response == 1 or not lease_response.get('status'):
            response_string = ''
            if isinstance(lease_response, dict) and 'response' in lease_response:
                response_string = lease_response.get('response')
            result_object.update_test_case_status(step_id, 'Fail')
            result_object.update_test_case_exit_message(step_id,
                                                        "Error while leasing the config {0}. {1}".
                                                        format(name, response_string))
            return ProtetoException("Error while leasing the config {0}. {1}".format(name, response_string))
        lease_response = lease_response.get('response')
        create_job_id = lease_response.get('Content').get('JobGuid')
        Log.info("Lease JOB GUID: " + str(create_job_id))
        Log.info("Lease Job Started for config {}".format(name))
        result_object.update_test_case_status(step_id, 'Pass')
        return create_job_id
    except Exception as err:
        result_object.update_test_case_status(step_id, 'Fail')
        result_object.update_test_case_exit_message(step_id,
                                                    "Error while calling createPod API. {}".format(err))
        return ProtetoException("Error while calling createPod API. {}".format(err))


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


def verify_epo_policy(epo, result_object):
    Log.info(' --verify_epo_policy() --')
    epo_url = 'https://{0}.cda.bea.lab:8443/'.format(epo)
    connection = None
    return_value = None
    step_id = result_object.add_test_case('MDE_VERIFY_EPO_POLICY_{0}'.format(epo))
    try:
        connection = HttpConnection(epo_url, 'admin', 'mcst')
        response = connection.get('remote/policy.export', params={'productId': 'EEADMIN_1000'}, verify_ssl=False)
        if response.status_code != 200:
            return_value = ProtetoException('Error file looking for MDE Policy in {0}. {1}'.format(epo, response.text))
            result_object.update_test_case_status(step_id, 'Fail')
        else:
            if '<Setting name="SkipUnusedSectors" value="true"/>' not in response.text:
                return_value = \
                    ProtetoException('The default MDE policy to skip encrypting unsed Space is not set properly.')
                result_object.update_test_case_status(step_id, 'Fail')
            else:
                Log.info('The Default MDE Policy is present as expected in the EPO {0}.'.format(epo))
                result_object.update_test_case_status(step_id, 'Pass')
                return_value = 0
    except Exception as err:
        return_value = ProtetoException('Exception while trying to get the ePO Policy. {0}'.format(err))
        result_object.update_test_case_status(step_id, 'Fail')
    finally:
        if connection is not None:
            connection.close()
        return return_value


def api_tests(pod_number, machines, result_object):
    Log.info("-- api_tests() --")
    aasdk_obj = None
    step_id = result_object.add_test_case('AASDK_MDE_API_TEST_{0}'.format(pod_number))
    return_value = None
    sleep_time = 420
    try:
        aasdk_obj = AASDKApi(pod_number)
        fail_flag = False
        Log.info('Test AllowOnlyUsedSectorsForEncryption - Positive')
        response = aasdk_obj.mde_allow_used_sector_encryption()
        if response == 1 or isinstance(response, ProtetoException):
            Log.error('Error while calling AllowOnlyUsedSectorsForEncryption API. {0}'.format(response))
            fail_flag = True
        elif response['status_code'] == 200 and response['response']['status']:
            Log.info('Test AllowOnlyUsedSectorsForEncryption - Positive: PASSED')
        else:
            Log.error('Test AllowOnlyUsedSectorsForEncryption - Positive: FAILED')
            fail_flag = True

        Log.info('Test AllowOnlyUsedSectorsForEncryption - Negative')
        aasdk_obj.close()
        aasdk_obj = AASDKApi(pod_number)
        response = aasdk_obj.mde_allow_used_sector_encryption(policy_name='No policy of this name')
        if response == 1 or isinstance(response, ProtetoException):
            Log.error('Error while calling AllowOnlyUsedSectorsForEncryption API. {0}'.format(response))
            fail_flag = True
        elif response['status_code'] == 200 and not response['response']['status']:
            Log.info('Test AllowOnlyUsedSectorsForEncryption - Negative: PASSED')
        else:
            Log.error('Test AllowOnlyUsedSectorsForEncryption - Negative: FAILED')
            fail_flag = True

        machine_list = []
        for machine in machines:
            if not [ex for ex in ['epo', 'ctrl', 'sql'] if ex.lower() in machine.lower()]:
                machine_list.append(machine)

        Log.info('Test EncryptClient All Clients')
        aasdk_obj.close()
        aasdk_obj = AASDKApi(pod_number)
        response = aasdk_obj.mde_encrypt_client()
        if response == 1 or isinstance(response, ProtetoException):
            Log.error('Error while calling EncryptClient API. {0}'.format(response))
            fail_flag = True
        elif response['status_code'] == 200:
            Log.info('Test EncryptClient All Clients: PASSED')
        else:
            Log.error('Test EncryptClient All Clients: FAILED')
            fail_flag = True

        Log.info('Sleep for sometime for the clients to settle. {0} secs'.format(sleep_time))
        sleep(sleep_time)

        Log.info('Test DecryptClient All Clients')
        aasdk_obj.close()
        aasdk_obj = AASDKApi(pod_number)
        response = aasdk_obj.mde_decrypt_client()
        if response == 1 or isinstance(response, ProtetoException):
            Log.error('Error while calling DecryptClient API. {0}'.format(response))
            fail_flag = True
        elif response['status_code'] == 200:
            Log.info('Test DecryptClient All Clients: PASSED')
        else:
            Log.error('Test DecryptClient All Clients: FAILED')
            fail_flag = True

        Log.info('Sleep for sometime for the clients to settle. {0} secs'.format(sleep_time))
        sleep(sleep_time)

        Log.info('Test EncryptClient with Clients')
        aasdk_obj.close()
        aasdk_obj = AASDKApi(pod_number)
        response = aasdk_obj.mde_encrypt_client(machines=machine_list)
        if response == 1 or isinstance(response, ProtetoException):
            Log.error('Error while calling EncryptClient API. {0}'.format(response))
            fail_flag = True
        elif response['status_code'] == 200:
            Log.info('Test EncryptClient with Clients: PASSED')
        else:
            Log.error('Test EncryptClient with Clients: FAILED')
            fail_flag = True

        Log.info('Sleep for sometime for the clients to settle. {0} secs'.format(sleep_time))
        sleep(sleep_time)

        Log.info('Test DecryptClient with Clients')
        aasdk_obj.close()
        aasdk_obj = AASDKApi(pod_number)
        response = aasdk_obj.mde_decrypt_client(machines=machine_list)
        if response == 1 or isinstance(response, ProtetoException):
            Log.error('Error while calling DecryptClient API. {0}'.format(response))
            fail_flag = True
        elif response['status_code'] == 200:
            Log.info('Test DecryptClient with Clients: PASSED')
        else:
            Log.error('Test DecryptClient with Clients: FAILED')
            fail_flag = True

        Log.info('Sleep for sometime for the clients to settle. {0} secs'.format(sleep_time))
        sleep(sleep_time)

        Log.info('Test DisableMDE')
        aasdk_obj.close()
        aasdk_obj = AASDKApi(pod_number)
        response = aasdk_obj.disable_mde()
        if response == 1 or isinstance(response, ProtetoException):
            Log.error('Error while calling DisableMDE API. {0}'.format(response))
            fail_flag = True
        elif response['status_code'] == 200:
            Log.info('Test DisableMDE: PASSED')
        else:
            Log.error('Test DisableMDE: FAILED')
            fail_flag = True

        Log.info('Sleep for sometime for the clients to settle. {0} secs'.format(sleep_time))
        sleep(sleep_time)

        Log.info('Test DisableMDE with clients')
        aasdk_obj.close()
        aasdk_obj = AASDKApi(pod_number)
        response = aasdk_obj.disable_mde(machines=machine_list)
        if response == 1 or isinstance(response, ProtetoException):
            Log.error('Error while calling DisableMDE API. {0}'.format(response))
            fail_flag = True
        elif response['status_code'] == 200:
            Log.info('Test DisableMDE with clients: PASSED')
        else:
            Log.error('Test DisableMDE with clients: FAILED')
            fail_flag = True

        if fail_flag:
            return_value = ProtetoException('One or more API Tests have failed. Please check logs.')
        else:
            return_value = 0

    except Exception as err:
        return_value = ProtetoException('Exception while running AASDK API tests. {0}'.format(err))
    finally:
        if aasdk_obj is not None:
            aasdk_obj.close()
        if isinstance(return_value, ProtetoException):
            result_object.update_test_case_status(step_id, 'Fail')
        else:
            result_object.update_test_case_status(step_id, 'Pass')
        return return_value


def free_lease(job_id, api_object, result_object):
    Log.info('--free_lease() --')
    return_value = None
    step_id = result_object.add_test_case('FREE_MDE_LEASES {0}'.format(job_id))
    try:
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


def main():
    result_object = TestResults(test_suite_name='CDA_MDE_REGRESSION')
    api_object = None
    return_value = None
    mde_client_versions = None
    mde_extension_versions = None
    ma_version = None
    try:
        mde_extension_versions = get_latest_builds('MDE_Extension')
        mde_client_versions = get_latest_builds('MDE_Client')
        ma_version = get_latest_builds('MA')[0]
        api_object = CdaApi(username, password)
        thread_list = []
        config_dict = {}
        for i in range(0, total_configs):
            config_name = 'Proteto-mde_test-{}'.format(i)
            config_copy = deepcopy(cda_config)
            config_copy['config_name'] = config_name
            config_copy['software']['MDE_Client']['version'] = mde_client_versions[i]
            config_copy['software']['MDE_Extension']['version'] = mde_extension_versions[i]
            config_copy['software']['MA']['version'] = ma_version
            thread = ProtetoThread(target=create_and_lease, name="create_" + config_name,
                                   args=(config_copy, api_object, result_object))
            thread_list.append(thread)
            config_dict[thread] = {'config_name': config_name}
            thread.start()
            sleep(30)
        Log.info("Create/Lease Threads Started")

        fail_flag = False
        for thread in thread_list:
            return_value = thread.join()
            if isinstance(return_value, ProtetoException):
                fail_flag = True
                Log.error("Thread {0} failed with error: {1}".format(thread.getName(), return_value))
            else:
                config_dict[thread].update({'config_id': return_value[0], 'job_id': return_value[1],
                                            'pod_number': return_value[2]})

        if fail_flag:
            raise ProtetoException('One or more Lease have failed.')
        Log.info("Create/Lease of Configs Completed.")

        Log.step('Verify ePO MDE Policy')
        for config in config_dict:
            config = config_dict[config]
            pod_dict = get_pod_info_dict(config['job_id'])
            machines = pod_dict['machines']
            epo = [x for x in machines if x.lower()[-3:] == 'epo'][0]
            policy_response = verify_epo_policy(epo, result_object)
            if isinstance(policy_response, ProtetoException):
                fail_flag = True

        if fail_flag:
            raise ProtetoException('ePO Policy for MDE was not set properly somewhere.')

        Log.info('Sleep for a minute for PODs to settle')
        sleep(60)

        Log.step('Test AASDK APIs for MDE')
        thread_list = []
        for config in config_dict:
            config = config_dict[config]
            pod_dict = get_pod_info_dict(config['job_id'])
            machines = pod_dict['machines']
            pod_number = pod_dict['pod_number']
            thread = ProtetoThread(target=api_tests, name="api_test_{0}".format(pod_number),
                                   args=(pod_number, machines, result_object))
            thread_list.append(thread)
            thread.start()
            sleep(10)
        Log.info("API Tests Threads Started")

        for thread in thread_list:
            return_value = thread.join()
            if isinstance(return_value, ProtetoException):
                fail_flag = True
                Log.error("Thread {0} failed with error: {1}".format(thread.getName(), return_value))

        if fail_flag:
            raise ProtetoException('API test failed somewhere.')

        Log.step('Free Leases')
        for config in config_dict:
            config = config_dict[config]
            job_id = config['job_id']
            api_test_result = free_lease(job_id, api_object, result_object)
            if isinstance(api_test_result, ProtetoException):
                fail_flag = True

        if fail_flag:
            raise ProtetoException('Freeing Lease failed somewhere.')

        Log.step('Delete Configs')
        thread_list = []
        for config in config_dict:
            config = config_dict[config]
            config_name = config['config_name']
            thread = ProtetoThread(target=delete_config, name="delete_" + config_name,
                                   args=(config_name, result_object))
            thread_list.append(thread)
            thread.start()
            sleep(10)
        Log.info("Delete Threads Started")

        for thread in thread_list:
            return_value = thread.join()
            if isinstance(return_value, ProtetoException):
                fail_flag = True
                Log.error("Thread {0} failed with error: {1}".format(thread.getName(), return_value))

        if fail_flag:
            raise ProtetoException('One or more Delete Thread have failed.')

        Log.info("MDE Test Steps Completed.")
        return_value = 0

    except Exception as error:
        Log.error("Exception: {}".format(error))
        return_value = ProtetoException('{}'.format(error))
    finally:
        if api_object is not None:
            api_object.get_http_connection().close()
        result_object.set_test_suite_exit_message("MDE Client: {0}, MDE Extension: {1}, MA: {2}".
                                                  format(mde_client_versions, mde_extension_versions, ma_version))
        result_object.save_test_results(publish=True)
        return return_value


if __name__ == '__main__':
    Log.info('------------------------------- Starting MDE Lease Test -------------------------------')
    final_value = main()
    Log.info('---------------------------------------- Done ----------------------------------------')
    if not final_value:
        exit(0)
    else:
        exit(1)
