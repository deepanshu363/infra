__copyright__ = "Copyright 2023, Trellix"
__author__ = "shravan.bommu@trellix.com"

from lib.cda.portal.dashboard import CdaDashboard
from test.app.cda.unit_tests.input_config.cda_portal_cda_viewer import CdaPortalCred
from lib.cda.api.services import CdaApi
from utils.logger import Log
from utils.proteto_exception import ProtetoException
from utils.proteto_thread import ProtetoThread
from utils.test_result import TestResults
from lib.cda.bls.services import BLSApi
from utils.cda_utils.eportal_api_utils import EportalApiUtils

from datetime import datetime
from time import sleep
from copy import deepcopy
import re
import unittest

"""
Create three configurations using different versions of ePOCUTool, EAU, and MA in this test suite, 
and then lease these configurations. After the pods complete,  release them and delete them."
"""

cda_config = {'config_name': "ProTeTo -",
              'software': {"MA": {"version": "*.*"},
                           "EUA": {"version": "*.*"},
                           "ePOCUTool": {"version": "*.*"},
                           },
              'machines': {'CONTROLLER': {'count': 1}, 'EPO Server': {'count': 1}, 'SQL Server (2k19)': {'count': 1},
                           'Win 10RS5 x64': {'count': 1}, 'Win 10RS5 x86': {'count': 1}
                           }
              }


class EPOCUToolRegression(unittest.TestCase):

    def setUp(self):
        self.username, self.password = CdaPortalCred.get_cred()
        self.no_of_versions_for_test = 2  # Three configs will create and lease and free and delete.
        self.result_object = TestResults(test_suite_name='CDA_ePOCUTool_REGRESSION')
        self.api_object = CdaApi(self.username, self.password)
        self.bls_obj = BLSApi()

    @staticmethod
    def get_name_string():
        return '_'.join(re.sub(r'[-\s:.]+', '_', str(datetime.now())).split('_')[:-1])

    def get_latest_builds(self, product_name, promotion_state=None, required_package=None, count=1):
        return_value = None
        try:
            Log.info("Get latest build of {}".format(product_name))
            output = self.bls_obj.get_builds(project_name=product_name, num=count, promo_state=promotion_state)
            if isinstance(output, ProtetoException):
                raise output
            elif not output['status']:
                raise ProtetoException(output['response'])
            output = output['response']
            version_list = []
            for build in output:
                if all(item in build.keys() for item in required_package):
                    version_list.append(build['Version'])
            sleep(1)
            return_value = version_list
        except Exception as err:
            Log.error("Error while getting latest build. {}".format(err))
            return_value = ProtetoException("Error while getting latest build. {}".format(err))
        finally:
            if self.bls_obj is not None:
                self.bls_obj.close()
            return return_value

    def create_config(self, name, in_dict):
        Log.info("-- create_config() --")
        dashboard = None
        step_id = self.result_object.add_test_case('create_config {}'.format(name))
        try:
            dashboard = CdaDashboard(self.username, self.password, check_browser=False, headless=True)
            Log.info("Create Config {}".format(name))
            config_id = dashboard.create_config(in_dict)
            dashboard.close()
            if isinstance(config_id, ProtetoException):
                self.result_object.update_test_case_status(step_id, 'Fail')
                self.result_object.update_test_case_exit_message(step_id,
                                                                 "Error while creating config for {}".format(name))
                return ProtetoException("Error while creating config for {}".format(name))
            Log.info("Config Created")
            self.result_object.update_test_case_status(step_id, 'Pass')
            return config_id
        except Exception as err:
            if dashboard is not None:
                dashboard.close()
            self.result_object.update_test_case_status(step_id, 'Fail')
            self.result_object.update_test_case_exit_message(step_id, 'Error while creating config. {}'.format(err))
            return ProtetoException('Error while creating config. {}'.format(err))

    def create_and_lease(self, config):
        Log.info("-- create_and_lease() --")
        name = config['config_name']
        try:
            config_id = self.create_config(name, config)
            if isinstance(config_id, ProtetoException):
                return config_id
            if config_id == 1:
                return ProtetoException('Could not filter the config')
            test_case = self.result_object.add_test_case("POD Lease Completed: {}".format(config_id))
            job_status_response = EportalApiUtils.lease_config_and_wait_till_end(api_object=self.api_object,
                                                                                 config_id=config_id,
                                                                                 timeout=14400)
            if job_status_response.status.lower() == "completed":
                self.result_object.update_test_case_status(test_case_id=test_case, status="Pass")
            else:
                self.result_object.update_test_case_status(test_case_id=test_case, status="Fail")

            if isinstance(job_status_response, ProtetoException):
                return job_status_response

            return job_status_response.config_id, job_status_response.guid, job_status_response.pod_number
        except Exception as err:
            return ProtetoException("Exception in create or lease function for config {0}. {1}".format(name, err))

    def free_lease(self, job_id):
        Log.info('--free_lease() --')
        return_value = None
        step_id = self.result_object.add_test_case('FREE_epo_cu_tool_LEASES {0}'.format(job_id))
        try:
            response = self.api_object.free_lease(job_id)
            if response == 1 or isinstance(response, ProtetoException):
                raise ProtetoException('Error while freeing the POD for {0}. {1}'.format(job_id, response))
            return_value = 0
        except Exception as err:
            return_value = ProtetoException('Exception while freeing the POD. {0}'.format(err))
        finally:
            if isinstance(return_value, ProtetoException):
                self.result_object.update_test_case_status(step_id, 'Fail')
            else:
                self.result_object.update_test_case_status(step_id, 'Pass')
            return return_value

    def delete_config(self, config_name):
        Log.info('-- delete_config() --')
        return_value = None
        dashboard = None
        step_id = self.result_object.add_test_case('DELETE_CONFIG {0}'.format(config_name))
        try:
            dashboard = CdaDashboard(self.username, self.password, check_browser=False, headless=True)
            Log.info("Delete Config {}".format(config_name))
            response = dashboard.delete_config_by_name(config_name)
            if response == 1 or isinstance(response, ProtetoException):
                return_value = ProtetoException(
                    'Error while deleting the config {0}. {1}'.format(config_name, response))
            else:
                return_value = 0
        except Exception as err:
            return_value = ProtetoException('Exception while deleting config. {0}'.format(err))
        finally:
            if isinstance(return_value, ProtetoException):
                self.result_object.update_test_case_status(step_id, 'Fail')
            else:
                self.result_object.update_test_case_status(step_id, 'Pass')
            if dashboard is not None:
                dashboard.close()
            return return_value

    def test(self):
        return_value = None
        epo_cu_tool_versions = ma_version = eua_version = None
        try:

            thread_list = []
            config_dict = {}
            epo_cu_tool_versions = self.get_latest_builds(product_name='ePOCUTool', promotion_state=500,
                                                          required_package=["AIDa_ePOCUToolInstallBat"], count=5)
            ma_version = self.get_latest_builds(product_name='MA', promotion_state=500,
                                                required_package=["AIDe_EPOAGENTMETA", "AIDp_EPOAGENT3000",
                                                                  "AIDp_EPOAGENT3000META",
                                                                  "AIDp_EPOAGENT3700LYNX", "AIDp_EPOAGENT3700MACX",
                                                                  "AIDp_EPOAGENT4600MLOS",
                                                                  "AIDp_EPOAGENT5000META"], count=10)[0]

            eua_version = self.get_latest_builds(product_name='EUA', promotion_state=500,
                                                 required_package=["AIDe_EndpointUpgradeAssistant"], count=5)[0]
            if isinstance(epo_cu_tool_versions, ProtetoException):
                raise epo_cu_tool_versions
            for i in range(0, self.no_of_versions_for_test):
                config_name = 'Proteto-epo_cu_tool-Test-' + self.get_name_string()
                config_copy = deepcopy(cda_config)
                config_copy['config_name'] = config_name
                config_copy['software']['ePOCUTool']['version'] = epo_cu_tool_versions[i]
                config_copy['software']['MA']['version'] = ma_version
                config_copy['software']['EUA']['version'] = eua_version
                # Create a config with AD
                if i == 0:
                    config_copy['software'].update({'ActiveDirectory': {'version': '0.2.0.*'}})
                    config_copy['machines'].update({'Active Directory': {'count': 1}})
                thread = ProtetoThread(target=self.create_and_lease, name="create_" + config_name, args=(config_copy, ))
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

            Log.step('Free Leases')
            for config in config_dict:
                config = config_dict[config]
                job_id = config['job_id']
                api_test_result = self.free_lease(job_id)
                if isinstance(api_test_result, ProtetoException):
                    fail_flag = True

            if fail_flag:
                raise ProtetoException('Freeing Lease failed somewhere.')
            Log.info("waiting for 30 Secs after freeLease.....")
            sleep(30)

            Log.step('Delete Configs')
            thread_list = []
            for config in config_dict:
                config = config_dict[config]
                config_name = config['config_name']
                thread = ProtetoThread(target=self.delete_config, name="delete_" + config_name,
                                       args=(config_name,))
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

            Log.info("ePO CU Tool Test Steps Completed.")
            return_value = 0

        except Exception as error:
            Log.error("Exception: {}".format(error))
            return_value = ProtetoException('{}'.format(error))
        finally:
            if self.api_object is not None:
                self.api_object.get_http_connection().close()
            self.result_object.set_test_suite_exit_message(
                'CU Tool: {0}, MA: {1}, EUA: {2}'.format(epo_cu_tool_versions,
                                                         ma_version, eua_version))
            self.result_object.save_test_results(publish=True)
            return return_value


if __name__ == '__main__':
    unittest.main()

