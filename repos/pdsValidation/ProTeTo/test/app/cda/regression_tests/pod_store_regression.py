__copyright__ = "Copyright 2021, McAfee"
__author__ = "balu_thomas@mcafee.com"

from utils.logger import Log
from utils.proteto_exception import ProtetoException
from utils.proteto_thread import ProtetoThread
from utils.test_result import TestResults
from utils.http_connection import HttpConnection
from utils.json_operation import JsonOperation

from lib.cda.portal.portal import CdaPortal
from lib.cda.api.services import CdaApi

import argparse
from datetime import datetime
from time import sleep

RM_URL = 'http://cdaappstage001.beaeng.mfeeng.org:9096/RM/v1.0'
GET_STORED_POD_URL = '/PODReuse/Config/{0}/pods'
RELEASE_STORED_POD_URL = '/PODReuse/Config/{0}/pods/{1}'
RM_PROXY = {'http': None, 'https': None}
THREAD_SLEEP = 59

CONFIGS_TO_TEST = {1: {'input_data': {'config_name': 'ProTeTo-POD_STORE-ENS-DXL',
                                      "pod_re_use": True, "stored_pods_count": 1,
                                      'machines': {'CONTROLLER': {'count': 1}, "Win 10RS5 x64": {"count": 1},
                                                   'EPO Server': {'count': 1}, 'SQL Server': {'count': 1},
                                                   "Win 10RS5 x86": {"count": 1}, 'DXL Broker': {'count': 1}
                                                   },
                                      'software': {'MA': {'version': '5.7.0.194.1'},
                                                   'EPSetup_Full': {'version': '10.7.0.926.6'},
                                                   'DXL': {'version': '6.0.3.230.1'}
                                                   }
                                      },
                       'will_store': True,
                       'loop': 2,
                       'timeout': 10800
                       },
                   2: {'input_data': {'config_name': 'ProTeTo-POD_STORE-ENS',
                                      "pod_re_use": True, "stored_pods_count": 1,
                                      'machines': {'CONTROLLER': {'count': 1}, "Win 10RS5 x64": {"count": 1},
                                                   'EPO Server': {'count': 1}, 'SQL Server': {'count': 1},
                                                   "Win 10RS5 x86": {"count": 1}
                                                   },
                                      'software': {'MA': {'version': '5.7.0.194.1'},
                                                   'EPSetup_Full': {'version': '10.7.0.926.6'}
                                                   }
                                      },
                       'will_store': True,
                       'loop': 2,
                       'timeout': 7500
                       },
                   3: {'input_data': {'config_name': 'ProTeTo-POD_STORE-ePO-MA-WIN-LIN',
                                      "pod_re_use": True, "stored_pods_count": 1,
                                      'machines': {'CONTROLLER': {'count': 1}, "Win 10RS5 x64": {"count": 1},
                                                   'EPO Server': {'count': 1}, 'SQL Server': {'count': 1},
                                                   "Win 10RS5 x86": {"count": 1}, "CentOS 7.3": {"count": 1}
                                                   },
                                      'software': {'MA': {'version': '5.7.0.194.1'}}
                                      },
                       'will_store': True,
                       'loop': 1,
                       'timeout': 7200
                       },
                   4: {'input_data': {'config_name': 'ProTeTo-POD_STORE-CTRL-CLIENTS',
                                      "pod_re_use": True, "stored_pods_count": 1,
                                      'machines': {'CONTROLLER': {'count': 1}, "Win 10RS5 x64": {"count": 1},
                                                   "Win 10RS5 x86": {"count": 1}
                                                   },
                                      'software': {'EPO': {'delete': True}}
                                      },
                       'will_store': True,
                       'loop': 1,
                       'timeout': 5000
                       },
                   5: {'input_data': {'config_name': 'ProTeTo-POD_STORE-CTRL-Only',
                                      "pod_re_use": True, "stored_pods_count": 1,
                                      'machines': {'CONTROLLER': {'count': 1}},
                                      'software': {'EPO': {'delete': True}}
                                      },
                       'will_store': True,
                       'loop': 1,
                       'timeout': 3600
                       },
                   6: {'input_data': {'config_name': 'ProTeTo-POD_STORE-ePO-MA-MAC',
                                      "pod_re_use": True, "stored_pods_count": 1,
                                      'machines': {'CONTROLLER': {'count': 1}, "OSX 11.6 BigSur": {"count": 1},
                                                   'EPO Server': {'count': 1}, 'SQL Server': {'count': 1},
                                                   "OSX 12.0.1 Monterey": {"count": 1}
                                                   },
                                      'software': {'MA': {'version': '5.7.0.194.1'}}
                                      },
                       'will_store': False,
                       'loop': 1,
                       'timeout': 5000
                       },
                   7: {'input_data': {'config_name': 'ProTeTo-POD_STORE-ePO-MA-RHEL',
                                      "pod_re_use": True, "stored_pods_count": 1,
                                      'machines': {'CONTROLLER': {'count': 1},
                                                   'EPO Server': {'count': 1}, 'SQL Server': {'count': 1},
                                                   "Red Hat Enterprise Linux Server release 7.2": {"count": 1},
                                                   "Red Hat Enterprise Linux Server release 7.6": {"count": 1}
                                                   },
                                      'software': {'MA': {'version': '5.7.0.194.1'}}
                                      },
                       'will_store': False,
                       'loop': 1,
                       'timeout': 5500
                       },
                   8: {'input_data': {'config_name': 'ProTeTo-POD_STORE-ePO-MA-ALL',
                                      "pod_re_use": True, "stored_pods_count": 1,
                                      'machines': {'CONTROLLER': {'count': 1},
                                                   'EPO Server': {'count': 1}, 'SQL Server': {'count': 1},
                                                   "Red Hat Enterprise Linux Server release 7.2": {"count": 1},
                                                   "OSX 12.0.1 Monterey": {"count": 1}, "Win 10RS5 x64": {"count": 1},
                                                   "CentOS 7.3": {"count": 1}
                                                   },
                                      'software': {'MA': {'version': '5.7.0.194.1'}}
                                      },
                       'will_store': False,
                       'loop': 1,
                       'timeout': 7000
                       },
                   }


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

    def __init__(self, arguments, config):
        self.__username = arguments.username
        self.__password = arguments.password
        self.input_data = config['input_data']
        self.will_store = config['will_store']
        self.loop = config['loop']
        self.timeout = config['timeout']
        self.previous_pod = None

    def get_username(self):
        return self.__username

    def get_password(self):
        return self.__password

    def create_config(self, input_dict, job_details_object):
        config_name = input_dict['config_name']
        Log.step("Create Config: {}".format(config_name))
        step_id = result_obj.add_test_case('CREATE_CONFIG_{}'.format(config_name))
        return_value = False
        portal_object = None
        try:
            portal_object = CdaPortal(username=self.get_username(), password=self.get_password(), headless=True)
            response = portal_object.create_config(input_dict)
            if isinstance(response, ProtetoException) or response == 1:
                raise ProtetoException(response)
            job_details_object.config_id = response
            job_details_object.config_name = config_name
            return_value = True
            result_obj.update_test_case_status(step_id, 'Pass')
        except Exception as err:
            Log.error("Exception while creating config {0}. {1}".format(config_name, err))
            result_obj.update_test_case_status(step_id, 'Fail')
            result_obj.update_test_case_exit_message(step_id, 'Exception while creating config')
        finally:
            if portal_object is not None:
                portal_object.close()
            return return_value

    def lease_config(self, job_details_object):
        Log.step("Lease Config: {}".format(job_details_object.config_name))
        step_id = result_obj.add_test_case('LEASE_CONFIG_{}'.format(job_details_object.config_name))
        input_dict = {"Config_Id": job_details_object.config_id, "Execute_Inputs": {"Type": "LEASE"}}
        return_value = False
        api_object = None
        try:
            api_object = CdaApi(username=self.get_username(), password=self.get_password())
            response = api_object.create_pod(input_dict)
            if isinstance(response, (ProtetoException, int)) or not response['status']:
                raise ProtetoException(response)
            response = response['response']
            lease_job_id = response.get('Content').get('JobGuid')
            Log.info("Lease JOB GUID: " + str(lease_job_id))
            Log.info("Lease Job Started for config {}".format(job_details_object.config_id))
            result_obj.update_test_case_status(step_id, 'Pass')
            job_details_object.job_id = lease_job_id
            return_value = True
        except Exception as err:
            Log.error("Exception while leasing the config {0}. {1}".format(job_details_object.config_name, err))
            result_obj.update_test_case_status(step_id, 'Fail')
            result_obj.update_test_case_exit_message(step_id, 'Exception while leasing the config')
        finally:
            if api_object is not None:
                api_object.close()
            return return_value

    def get_job_status_and_pod_number(self, job_details_object, timeout=10800):
        Log.step('Get Job Status of {}'.format(job_details_object.job_id))
        step_id = result_obj.add_test_case('GET_JOB_STATUS_{}'.format(job_details_object.job_id))
        return_value = False
        api_object = None
        try:
            api_object = CdaApi(username=self.get_username(), password=self.get_password())
            Log.info(
                "Wait for the Lease job to Complete. Max wait period is {} hours.".format(round(timeout / 3600), 2))
            start_time = datetime.now()
            sleep_time = 420
            while True:
                job_status_response = api_object.get_job_status(job_details_object.job_id, return_object=True)
                if isinstance(job_status_response, ProtetoException):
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
                result_obj.update_test_case_status(step_id, 'Fail')
                result_obj.update_test_case_exit_message(step_id,
                                                         'Lease Job Failed. {}'.format(job_status_response.comments))
            else:
                return_value = True
                job_details_object.job_status = True
                result_obj.update_test_case_status(step_id, 'Pass')
            job_details_object.pod_number = job_status_response.pod_number
        except Exception as err:
            Log.error("Exception while getting job status of {0}. {1}".format(job_details_object.job_id, err))
            result_obj.update_test_case_status(step_id, 'Pass')
            result_obj.update_test_case_exit_message(step_id, 'Exception while getting job status')
        finally:
            if api_object is not None:
                api_object.close()
            return return_value

    def free_pod(self, job_details_object):
        Log.step('Free POD of {}'.format(job_details_object.job_id))
        step_id = result_obj.add_test_case("FREE_POD_{}".format(job_details_object.job_id))
        return_value = False
        api_object = None
        try:
            api_object = CdaApi(username=self.get_username(), password=self.get_password())
            response = api_object.free_lease(job_details_object.job_id)
            if isinstance(response, (ProtetoException, int)) or not response['status']:
                raise ProtetoException(response)
            job_details_object.freed = True
            Log.info("POD Freed, lets sleep for sometime")
            result_obj.update_test_case_status(step_id, 'Pass')
            sleep(120)
            return_value = True
        except Exception as err:
            Log.error("Exception while freeing the POD of {0}. {1}".format(job_details_object.job_id, err))
            result_obj.update_test_case_status(step_id, 'Fail')
            result_obj.update_test_case_exit_message(step_id, "Exception while freeing the POD of {0}")
        finally:
            if api_object is not None:
                api_object.close()
            return return_value

    def get_stored_pod(self, job_details_object):
        Log.step("Get Stored POD of {}".format(job_details_object.job_id))
        step_id = result_obj.add_test_case("GET_STORED_POD_{}".format(job_details_object.job_id))
        return_value = False
        con_object = None
        start_time = datetime.now()
        timeout = 1800
        sleep_time = 60
        try:
            con_object = HttpConnection(endpoint=RM_URL, proxy_dict=RM_PROXY)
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
                result_obj.update_test_case_status(step_id, 'Pass')
                return_value = True
            elif job_details_object.stored_pod is None and not self.will_store:
                result_obj.update_test_case_status(step_id, "Pass")
                return_value = True
            elif job_details_object.stored_pod is not None and not self.will_store:
                result_obj.update_test_case_status(step_id, 'Fail')
                result_obj.update_test_case_exit_message(step_id, 'POD was not Supposed to be stored')
            else:
                result_obj.update_test_case_status(step_id, 'Fail')
        except Exception as err:
            Log.error("Exception while getting the store POD of {0}. {1}".format(job_details_object.job_id, err))
            result_obj.update_test_case_status(step_id, 'Fail')
            result_obj.update_test_case_exit_message(step_id, "Exception while getting the store POD")
        finally:
            if con_object is not None:
                con_object.close()
            return return_value

    @staticmethod
    def release_pod(job_details_object):
        Log.step('Release Stored POD of {}'.format(job_details_object.job_id))
        step_id = result_obj.add_test_case('RELEASE_POD_{}'.format(job_details_object.job_id))
        return_value = False
        con_obj = None
        try:
            con_obj = HttpConnection(endpoint=RM_URL, proxy_dict=RM_PROXY)
            response = con_obj.delete(url=RELEASE_STORED_POD_URL.format(job_details_object.config_id,
                                                                        job_details_object.job_id))
            if response.status_code != 200:
                raise ProtetoException('Release of Stored POD Failed.')
            else:
                return_value = True
                result_obj.update_test_case_status(step_id, 'Pass')
                job_details_object.released = True
                Log.info("POD Released, lets sleep for sometime")
                sleep(120)
        except Exception as err:
            Log.error("Exception while Releasing the Stored POD of {0}. {1}".format(job_details_object.job_id, err))
            result_obj.update_test_case_status(step_id, "Fail")
            result_obj.update_test_case_exit_message(step_id, "Exception while release the stored pod")
        finally:
            if con_obj is not None:
                con_obj.close()
            return return_value

    def delete_config(self, job_details_object):
        Log.step('Delete Config {}'.format(job_details_object.config_name))
        step_id = result_obj.add_test_case('DELETE_CONFIG_{}'.format(job_details_object.config_name))
        return_value = False
        portal_obj = None
        try:
            portal_obj = CdaPortal(username=self.get_username(), password=self.get_password(), headless=True)
            response = portal_obj.delete_config_by_name(config_name=job_details_object.config_name)
            if response != 0:
                raise ProtetoException('Deletion of config {0} failed. {1}'.format(job_details_object.config_name,
                                                                                   response))
            else:
                return_value = True
                result_obj.update_test_case_status(step_id, 'Pass')
                job_details_object.config_deleted = True
        except Exception as err:
            Log.error("Exception while Deleting the Config {0}. {1}".format(job_details_object.job_id, err))
            result_obj.update_test_case_status(step_id, "Fail")
            result_obj.update_test_case_exit_message(step_id, "Exception while Deleting the Config")
        finally:
            if portal_obj is not None:
                portal_obj.close()
            return return_value


def test(pod_class_object):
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


def main(input_data):
    thread_list = []
    for index in CONFIGS_TO_TEST.keys():
        config = CONFIGS_TO_TEST[index]
        pod_class_object = PodStoreRegression(input_data, config)
        thread = ProtetoThread(target=test, name='POD_STORE_RGRSN_{}'.format(index), args=(pod_class_object,))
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
    parser = argparse.ArgumentParser(description='Admin Username and Password to run the test.'
                                                 ' This test will run against staging only')
    parser.add_argument("--username", "-u", type=str, required=True,
                        help="The username of the account that has admin privilege in CDA Stage")
    parser.add_argument("--password", "-p", type=str, required=True,
                        help="The password of the account that has admin privilege in CDA Stage")
    args = parser.parse_args()

    Log.info('------------------------------ Starting POD Store Regression Test ------------------------------')
    result_obj = TestResults(test_suite_name='CDA_POD_Store_Regression')
    if isinstance(main(args), ProtetoException):
        result_obj.set_test_suite_status('Fail')
        result_obj.save_test_results(publish=True)
        exit(1)
    else:
        result_obj.set_test_suite_status('Pass')
        result_obj.save_test_results(publish=True)
        exit(0)
    Log.info('---------------------------------------- Done ----------------------------------------')

