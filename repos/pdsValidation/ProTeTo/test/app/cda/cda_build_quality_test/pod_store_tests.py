__copyright__ = "Copyright 2021, McAfee"
__author__ = "Shravan_Bommu@mcafee.com"

from utils.logger import Log
from utils.proteto_exception import ProtetoException
from utils.http_connection import HttpConnection
from utils.json_operation import JsonOperation

from lib.cda.portal.portal import CdaPortal
from lib.cda.api.services import CdaApi

from datetime import datetime
from time import sleep

# COC_URL = "http://{0}cdajmsv2.cda.bea.lab"
RM_URL = '{}:9096/RM/v1.0'
GET_STORED_POD_URL = '/PODReuse/Config/{0}/pods'
RELEASE_STORED_POD_URL = '/PODReuse/Config/{0}/pods/{1}'
RM_PROXY = {'http': None, 'https': None}
THREAD_SLEEP = 59


class JobDetails:

    def __init__(self):
        self.config_id = None
        self.config_name = None
        self.job_id = None
        self.job_status = None
        self.pod_number = None
        self.freed = None
        self.stored_pod = None
        self.released = None
        self.config_deleted = None


class PodStoreRegression:

    def __init__(self, arguments, config, result_obj, environment='Staging', url=None):
        self.__username = arguments.username
        self.__password = arguments.password
        self.input_data = config['input_data']
        self.will_store = config['will_store']
        self.loop = config['loop']
        self.timeout = config['timeout']
        self.previous_pod = None
        self.environment = environment
        self.headless = True
        self.result_obj = result_obj
        if url is not None:
            self.url = url
            self.rm_url = RM_URL.format(self.url)
        else:
            self.url = None
            if self.environment.lower() == 'staging':
                self.rm_url = 'http://cdaappstage001.beaeng.mfeeng.org:9096/RM/v1.0'
            elif self.environment.lower() == 'production':
                self.rm_url = 'http://cdaappprod001.beaeng.mfeeng.org:9096/RM/v1.0'

    def get_username(self):
        return self.__username

    def get_password(self):
        return self.__password

    def create_config(self, input_dict, job_details_object):
        config_name = input_dict['config_name']
        Log.step("Create Config: {}".format(config_name))
        create_config_step = self.result_obj.add_test_case('ePortal UI: Create Config (POD Reuse Test)')
        return_value = False
        portal_object = None
        try:
            if not self.url:
                portal_object = CdaPortal(username=self.get_username(), password=self.get_password(), environment=self.environment,
                                   check_browser=False, headless=self.headless)
            else:
                portal_object = CdaPortal(username=self.get_username(), password=self.get_password(), url=self.url + '/Provisioning/CDAConfig',
                                          check_browser=False, headless=self.headless)
            portal_object.show_all_configs(enable=True)
            response = portal_object.filter_config_name(config_name)
            if response == 1:
                response = portal_object.create_config(input_dict)
                if isinstance(response, ProtetoException) or response == 1:
                    self.result_obj.update_test_case_status(create_config_step, 'Fail')
                    self.result_obj.update_test_case_exit_message(create_config_step, response)
                    return ProtetoException(response)
                job_details_object.config_id = response
                job_details_object.config_name = config_name
                return_value = True
                self.result_obj.update_test_case_status(create_config_step, 'Pass')
            else:
                return_value = True
                Log.info("Config Name: {} Already exists".format(config_name))
                job_details_object.config_id = response
                job_details_object.config_name = config_name
                self.result_obj.update_test_case_status(create_config_step, 'Pass')
                self.result_obj.update_test_case_exit_message(create_config_step,
                                                              "Config Name: {} Already exists".format(config_name))
        except Exception as err:
            Log.error("Exception while creating config {0}. {1}".format(config_name, err))
            self.result_obj.update_test_case_status(create_config_step, 'Fail')
            self.result_obj.update_test_case_exit_message(create_config_step, err)
        finally:
            if portal_object is not None:
                portal_object.close()
            return return_value

    def lease_config(self, job_details_object):
        Log.step("Lease Config: {}".format(job_details_object.config_name))
        lease_config_step = self.result_obj.add_test_case('ePortal API: createPod (POD Reuse Test)')
        input_dict = {"Config_Id": job_details_object.config_id, "Execute_Inputs": {"Type": "LEASE"}}
        return_value = False
        api_object = None
        try:
            if not self.url:
                api_object = CdaApi(username=self.get_username(), password=self.get_password(), environment=self.environment)
            else:
                api_object = CdaApi(username=self.get_username(), password=self.get_password(), url=self.url + '/Services/')
            response = api_object.create_pod(input_dict)
            if isinstance(response, (ProtetoException, int)) or not response['status']:
                self.result_obj.update_test_case_status(lease_config_step, 'Fail')
                self.result_obj.update_test_case_exit_message(lease_config_step, response)
                return ProtetoException(response)
            response = response['response']
            lease_job_id = response.get('Content').get('JobGuid')
            Log.info("Lease JOB GUID: " + str(lease_job_id))
            Log.info("Lease Job Started for config {}".format(job_details_object.config_id))
            self.result_obj.update_test_case_status(lease_config_step, 'Pass')
            job_details_object.job_id = lease_job_id
            return_value = True
        except Exception as err:
            Log.error("Exception while leasing the config {0}. {1}".format(job_details_object.config_name, err))
            self.result_obj.update_test_case_status(lease_config_step, 'Fail')
            self.result_obj.update_test_case_exit_message(lease_config_step, err)
        finally:
            if api_object is not None:
                api_object.close()
            return return_value

    def get_job_status_and_pod_number(self, job_details_object, timeout=10800):
        Log.step('Get Job Status of {}'.format(job_details_object.job_id))
        job_status_step = self.result_obj.add_test_case('ePortal API: getJobStatus (POD Reuse Test)')
        return_value = False
        api_object = None
        try:
            if not self.url:
                api_object = CdaApi(username=self.get_username(), password=self.get_password(),
                                    environment=self.environment)
            else:
                api_object = CdaApi(username=self.get_username(), password=self.get_password(),
                                    url=self.url + '/Services/')
            Log.info(
                "Wait for the Lease job to Complete. Max wait period is {} hours.".format(round(timeout / 3600), 2))
            start_time = datetime.now()
            sleep_time = 420
            while True:
                job_status_response = api_object.get_job_status(job_details_object.job_id, return_object=True)
                if isinstance(job_status_response, ProtetoException):
                    self.result_obj.update_test_case_status(job_status_step, 'Fail')
                    self.result_obj.update_test_case_exit_message(job_status_step,job_status_response)
                    return ProtetoException(job_status_response)
                job_status = job_status_response.status
                if job_status.lower() == 'completed_with_error' or job_status.lower() == 'completed':
                    break
                if (datetime.now() - start_time).total_seconds() > timeout:
                    Log.fatal("Timeout while waiting for the job to complete.")
                    break
                sleep(sleep_time)
                sleep_time -= 30
                if sleep_time < 60:
                    sleep_time = 240
            Log.info("Lease Job Completed for config {}".format(job_details_object.job_id))
            if job_status_response.status.lower() != 'completed':
                job_details_object.job_status = False
                self.result_obj.update_test_case_status(job_status_step, 'Fail')
                self.result_obj.update_test_case_exit_message(job_status_step,
                                                         'Lease Job Failed. {}'.format(job_status_response.comments))
            else:
                return_value = True
                job_details_object.job_status = True
                self.result_obj.update_test_case_status(job_status_step, 'Pass')
            job_details_object.pod_number = job_status_response.pod_number
        except Exception as err:
            Log.error("Exception while getting job status of {0}. {1}".format(job_details_object.job_id, err))
            self.result_obj.update_test_case_status(job_status_step, 'Pass')
            self.result_obj.update_test_case_exit_message(job_status_step, err)
        finally:
            if api_object is not None:
                api_object.close()
            return return_value

    def free_pod(self, job_details_object):
        Log.step('Free POD of {}'.format(job_details_object.job_id))
        free_lease_step = self.result_obj.add_test_case('ePortal API: freeLease (POD Reuse Test)')
        return_value = False
        api_object = None
        try:
            if not self.url:
                api_object = CdaApi(username=self.get_username(), password=self.get_password(),
                                    environment=self.environment)
            else:
                api_object = CdaApi(username=self.get_username(), password=self.get_password(),
                                    url=self.url + '/Services/')
            response = api_object.free_lease(job_details_object.job_id)
            if isinstance(response, (ProtetoException, int)) or not response['status']:
                self.result_obj.update_test_case_status(free_lease_step, 'Pass')
                self.result_obj.update_test_case_exit_message(free_lease_step, response)
                return ProtetoException(response)
            job_details_object.freed = True
            Log.info("POD Freed, lets sleep for sometime")
            self.result_obj.update_test_case_status(free_lease_step, 'Pass')
            sleep(120)
            return_value = True
        except Exception as err:
            Log.error("Exception while freeing the POD of {0}. {1}".format(job_details_object.job_id, err))
            self.result_obj.update_test_case_status(free_lease_step, 'Fail')
            self.result_obj.update_test_case_exit_message(free_lease_step, err)
        finally:
            if api_object is not None:
                api_object.close()
            return return_value

    def get_stored_pod(self, job_details_object):
        Log.step("Get Stored POD of {}".format(job_details_object.job_id))
        get_stored_pod_step = self.result_obj.add_test_case("RM: Get Stored POD (POD Reuse Test) (POD Guid: {})".format(job_details_object.job_id))
        return_value = False
        con_object = None
        start_time = datetime.now()
        timeout = 1800
        sleep_time = 60
        try:

            con_object = HttpConnection(endpoint=self.rm_url, proxy_dict=RM_PROXY)
            while True:
                response = con_object.get(url=GET_STORED_POD_URL.format(job_details_object.config_id))
                pod_stored = False
                if response.status_code == 200:
                    response = JsonOperation.get_json(response.text)
                    for pod in response:
                        if pod["Guid"] == job_details_object.job_id:
                            job_details_object.stored_pod = pod["PodNumber"]
                            self.previous_pod = pod["PodNumber"]
                            pod_stored = True
                            break
                if pod_stored:
                    break
                if (datetime.now() - start_time).total_seconds() > timeout:
                    Log.fatal("Timeout while waiting to fetch Stored POD Details.")
                    break
                sleep(sleep_time)
                sleep_time -= 5
                if sleep_time < 15:
                    sleep_time = 60

            if job_details_object.stored_pod is not None and self.will_store:
                self.result_obj.update_test_case_status(get_stored_pod_step, 'Pass')
                return_value = True
            elif job_details_object.stored_pod is None and not self.will_store:
                self.result_obj.update_test_case_status(get_stored_pod_step, "Pass")
                return_value = True
            elif job_details_object.stored_pod is not None and not self.will_store:
                self.result_obj.update_test_case_status(get_stored_pod_step, 'Fail')
                self.result_obj.update_test_case_exit_message(get_stored_pod_step, 'POD was not Supposed to be stored')
            else:
                self.result_obj.update_test_case_status(get_stored_pod_step, 'Fail')
        except Exception as err:
            Log.error("Exception while getting the store POD of {0}. {1}".format(job_details_object.job_id, err))
            self.result_obj.update_test_case_status(get_stored_pod_step, 'Fail')
            self.result_obj.update_test_case_exit_message(get_stored_pod_step, "Exception while getting the store POD: {}".format(err))
        finally:
            if con_object is not None:
                con_object.close()
            return return_value

    def release_pod(self, job_details_object):
        Log.step('Release Stored POD of {}'.format(job_details_object.job_id))
        release_pod_step = self.result_obj.add_test_case("RM: Release POD (POD Reuse Test) (POD Guid: {})".format(job_details_object.job_id))
        return_value = False
        con_obj = None
        try:
            con_obj = HttpConnection(endpoint=self.rm_url, proxy_dict=RM_PROXY)
            response = con_obj.delete(url=RELEASE_STORED_POD_URL.format(job_details_object.config_id,
                                                                        job_details_object.job_id))
            if response.status_code != 200:
                raise ProtetoException('Release of Stored POD Failed.')
            else:
                return_value = True
                self.result_obj.update_test_case_status(release_pod_step, 'Pass')
                job_details_object.released = True
                Log.info("POD Released, lets sleep for sometime")
                sleep(120)
        except Exception as err:
            Log.error("Exception while Releasing the Stored POD of {0}. {1}".format(job_details_object.job_id, err))
            self.result_obj.update_test_case_status(release_pod_step, "Fail")
            self.result_obj.update_test_case_exit_message(release_pod_step, "Exception while release the stored pod: {}".format(err))
        finally:
            if con_obj is not None:
                con_obj.close()
            return return_value

    def delete_config(self, job_details_object):
        Log.step('Delete Config {}'.format(job_details_object.config_name))
        del_config_step = self.result_obj.add_test_case('ePortal UI: Delete Config (Config_ID: {})'.format(job_details_object.config_name))
        return_value = False
        portal_obj = None
        try:
            if not self.url:
                portal_obj = CdaPortal(username=self.get_username(), password=self.get_password(),
                                          environment=self.environment,
                                          check_browser=False, headless=self.headless)
            else:
                portal_obj = CdaPortal(username=self.get_username(), password=self.get_password(),
                                       url=self.url + '/Provisioning/CDAConfig',
                                       check_browser=False, headless=self.headless)
            response = portal_obj.delete_config_by_name(config_name=job_details_object.config_name)
            if response != 0:
                raise ProtetoException('Deletion of config {0} failed. {1}'.format(job_details_object.config_name,
                                                                                   response))
            else:
                return_value = True
                self.result_obj.update_test_case_status(del_config_step, 'Pass')
                job_details_object.config_deleted = True
        except Exception as err:
            Log.error("Exception while Deleting the Config {0}. {1}".format(job_details_object.job_id, err))
            self.result_obj.update_test_case_status(del_config_step, "Fail")
            self.result_obj.update_test_case_exit_message(del_config_step, "Exception while Deleting the Config: {}".format(err))
        finally:
            if portal_obj is not None:
                portal_obj.close()
            return return_value


def test(pod_class_object, result_obj):
    loop_counter = 0
    pass_flag = False
    job_details_obj = JobDetails()
    while loop_counter < pod_class_object.loop:
        loop_counter += 1
        if loop_counter == 1:
            out = pod_class_object.create_config(pod_class_object.input_data, job_details_obj)
            if not out:
                break
        out = pod_class_object.lease_config(job_details_obj)
        if not out:
            break
        out = pod_class_object.get_job_status_and_pod_number(job_details_obj, pod_class_object.timeout)
        if not out:
            break
        out = pod_class_object.free_pod(job_details_obj)
        if not out:
            break
        out = pod_class_object.get_stored_pod(job_details_obj)
        if out and not pod_class_object.will_store:
            Log.info("POD was not supposed to be stored and it wasn't Stored. Deleting the Config")
            out = pod_class_object.delete_config(job_details_obj)
            if out:
                pass_flag = True
            break
        if not out:
            break

        # re-use starts here
        out = pod_class_object.lease_config(job_details_obj)
        if not out:
            break
        out = pod_class_object.get_job_status_and_pod_number(job_details_obj)
        if not out:
            break
        out = pod_class_object.free_pod(job_details_obj)
        if not out:
            break

        step_id = result_obj.add_test_case('POD Re-Use of {0} - {1}'.format(job_details_obj.config_name, loop_counter))
        if job_details_obj.pod_number != pod_class_object.previous_pod:
            Log.fatal("POD Not Re-used in Config: {0}. Current POD is {1}  and Previous POD is {2}".
                      format(job_details_obj.config_name, job_details_obj.pod_number, pod_class_object.previous_pod))
            result_obj.update_test_case_status(step_id, 'Fail')
            break
        else:
            result_obj.update_test_case_status(step_id, 'Pass')

        out = pod_class_object.get_stored_pod(job_details_obj)
        if not out:
            break
        if loop_counter == pod_class_object.loop:
            out = pod_class_object.release_pod(job_details_obj)
            if not out:
                break
            out = pod_class_object.delete_config(job_details_obj)
            if not out:
                break
            pass_flag = True

    return pass_flag
