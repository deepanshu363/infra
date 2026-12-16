__copyright__ = "Copyright 2021, McAfee"
__author__ = "balu_thomas@mcafee.com"

from utils.logger import Log
from utils.test_result import TestResults
from utils.proteto_exception import ProtetoException
from utils.http_connection import HttpConnection
from utils.proteto_thread import ProtetoThread

from lib.cda.bls.services import BLSApi
from lib.cda.api.services import CdaApi
from lib.cda.aasdk_api.services import AASDKApi

from test.app.cda.unit_tests.input_config.cda_portal_cda_viewer import CdaPortalCred

from time import sleep
from datetime import datetime
from copy import deepcopy
import re

PRODUCTS = [
    {'name': 'MA', 'id': 32, 'search_version': '5.7',
     'items': ['AIDe_EPOAGENTMETA', 'AIDp_EPOAGENT3000',
               'AIDp_EPOAGENT3000META', 'AIDp_EPOAGENT5000META',
               'AIDp_EPOAGENT3700LYNX', 'AIDp_EPOAGENT3700MACX',
               'AIDp_EPOAGENT4600MLOS']},
    {'name': 'EPSetup_Full', 'id': 31, 'search_version': '10.7',
     'items': ['AIDe_ENDP_GS_1000', 'AIDe_ENDP_ADR', 'AIDe_ENDP_AM_1000', 'AIDe_ENDP_FW_META',
               'AIDe_ENDP_WP_1000', 'AIDe_JTIClientMETA',
               'AIDp_ENDP_GS_1070', 'AIDp_ENDP_AM_1070', 'AIDp_ENDP_FW_1070',
               'AIDp_ENDP_WP_1070', 'AIDp_ENDPATP_1070']},
    {'name': 'ENS-L-GS', 'id': 70070119, 'search_version': '10.6',
     'items': ['AIDp_ENDP_GS_1060LYNX']},
    {'name': 'ENS-L-AM', 'id': 70070119, 'search_version': '10.6',
     'items': ['AIDp_ENDP_AM_1060LYNX']},
    {'name': 'MSC-Entr', 'id': 70070123, 'search_version': '10.7',
     'items': ['AIDp_ENDP_AM_1070MACX', 'AIDp_ENDP_FW_1070MACX',
               'AIDp_ENDP_WP_1070MACX', 'AIDp_ENDPATP_1070MACX']},
    {'name': 'mcp-win-extension', 'id': 67, 'search_version': '4.1',
     'items': ['AIDe_catalogFramework', 'AIDe_coreCatalog', 'AIDe_MCPSRVER1000',
               'AIDe_mcp_help', 'AIDe_mcc_help']},
    {'name': 'mcp-win-client', 'id': 67, 'search_version': '4.1',
     'items': ['AIDp_MCPAGENT1000']},
    {'name': 'ENDPL_LICbld', 'id': 70070120, 'search_version': '10.7', 'items': ['AIDe_ENDPL_LIC']},
    {'name': 'ENDPM_LICbld', 'id': 70070124, 'search_version': '10.6', 'rtw': False,
     'items': ['AIDe_ENDPM_LIC']},
    {'name': 'HIPeX', 'id': 53, 'search_version': '8.0',
     'items': ['AIDe_HOSTIPS_8000', 'AIDe_HostIpsAdv',
               'AIDe_HostIPSLicense', 'AIDe_hip_800_help']},
    {'name': 'HIP_ClientWin', 'id': 30, 'search_version': '8.0',
     'items': ['AIDp_HOSTIPS_8000']},
    {'name': 'DLP_Host', 'id': 70070070, 'rtw': False, 'search_version': '11.6',
     'items': ['AIDe_commonui-core-common', 'AIDe_commonui-core-rest',
               'AIDe_UDLPSRVR2013', 'AIDp_DLPAGENT11600']},
    {'name': 'MDE_Extension', 'id': 70070043, 'rtw': False, 'items': ['AIDe_EEADMIN', 'AIDe_EEPC']},
    {'name': 'MDE_Client', 'id': 70070042, 'rtw': False,
     'items': ['AIDp_EEADMIN_1000', 'AIDp_EEPC____1000']},
    # {'name': 'mcp_mac', 'id': 70070186, 'items': ['AIDp_MCPAGENT2000MACX']}
]

MACHINES = ['Cent73', 'W10RS5X86', '2K19', 'ORL7X', 'W1021H1X64', 'Mac1015', 'EPO', 'SQL']
WINDOWS_USER = 'cdaauto'
WINDOWS_PASSWORD = 'cdaauto'
AUTOMATION_FOLDER = r'C:\\Automation\\'
CTRL_ONLY_CONFIG = '20765'
NEW_CONFIG_NAME = 'ProTeTo_AASDK_INSTALL_UPGRADE_TEST'
MODIFY_CONFIG_INPUT = {
    'Config_Id': '',
    "Product_Changes": [{"Product_Name": "EPO", "Product_Version": "5.10.0.2428.18", "Action": "Add"}],
    "Machine_Changes": [],
}


class AasdkInstallUpgradeTest:

    def __init__(self):
        self.__username, self.__password = CdaPortalCred.get_cred()
        self.input_dict = None
        self.config_id = None
        self.job_id = None
        self.pod_number = None
        self.job_status = None
        self.machines = None
        self.timeout = 9600
        self.freed = None

    def get_username(self):
        return self.__username

    def get_password(self):
        return self.__password

    def setup(self):
        api_object = None
        return_value = None
        global NEW_CONFIG_NAME
        try:
            output = self.get_latest_builds()
            if isinstance(output, ProtetoException):
                raise output
            NEW_CONFIG_NAME += '_'.join(re.sub(r'[-\s:.]+', '_', str(datetime.now())).split('_')[:-1])
            api_object = CdaApi(username=self.get_username(), password=self.get_password())
            response = api_object.duplicate_config({"fromConfigId": CTRL_ONLY_CONFIG,
                                                    "newConfigName": NEW_CONFIG_NAME}, return_object=True)
            if isinstance(response, ProtetoException):
                raise response
            self.config_id = response.config_id
            output = self.update_input_dict()
            if isinstance(output, ProtetoException):
                raise output
            response = api_object.modify_config(self.input_dict, return_object=True)
            if isinstance(response, ProtetoException):
                raise response
        except Exception as err:
            Log.error("Error while Duplicating Config/Modifying new Config. {}".format(err))
            return_value = ProtetoException("Error while Duplicating Config/Modifying new Config.")
        finally:
            if api_object is not None:
                api_object.close()
            return return_value

    def lease_config(self):
        Log.step("Lease Config: {}".format(self.config_id))
        step_id = result_obj.add_test_case('LEASE_CONFIG_{}'.format(self.config_id))
        return_value = None
        api_object = None
        try:
            api_object = CdaApi(username=self.get_username(), password=self.get_password())
            response = api_object.create_pod({'Execute_Inputs': {'Type': 'Lease'}, 'Config_Id': self.config_id})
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
                self.machines = self.__get_machines()
            self.pod_number = job_status_response.pod_number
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
        api_obj = None
        try:
            api_obj = CdaApi(username=self.get_username(), password=self.get_password())
            response = api_obj.get_pod_machines_info(self.job_id, return_object=True)
            if isinstance(response, ProtetoException):
                return response
            return_value = response.machines
        except Exception as err:
            return_value = ProtetoException("Error while trying to get POD Info. {0}".format(err))
        finally:
            if api_obj is not None:
                api_obj.close()
        return return_value

    @staticmethod
    def get_latest_builds():
        bls_obj = None
        return_value = None
        try:
            max_build_count = 10
            bls_obj = BLSApi()
            for product in PRODUCTS:
                product_name = product['name']
                Log.step("Get latest RTW build of {}".format(product_name))
                step_id = result_obj.add_test_case('GET_LATEST_{}_RTW_VERSIONS'.format(product_name))
                if 'rtw' in product and not product['rtw']:
                    promotion_state = None
                else:
                    promotion_state = 500
                if 'search_version' in product:
                    version = product['search_version']
                else:
                    version = None

                output = bls_obj.get_builds(project_name=product['name'], num=max_build_count,
                                            promo_state=promotion_state, attr_version=version)
                if isinstance(output, ProtetoException) or not output['status']:
                    Log.error("Exception while getting latest RTW versions of {}".format(product_name))
                    result_obj.update_test_case_exit_message(step_id, "Exception while getting latest versions of {}".
                                                             format(product_name))
                    result_obj.update_test_case_status(step_id, 'Fail')
                    raise ProtetoException(output)

                output = output['response']
                version_list = []
                for build in output:
                    if not set(product['items']).issubset(set(build.keys())) or \
                            ("E.ReleaseType" in build and build["E.ReleaseType"].lower() == "hotfix"):
                        continue
                    if 'BAXRan' in build:
                        version_list.append(build['Version'])

                if not len(version_list):
                    Log.critical("Could not find enough versions of the {0}".format(product_name))
                    raise ProtetoException("Could not find enough versions of the {0}".format(product_name))
                result_obj.update_test_case_status(step_id, 'Pass')
                if len(version_list) > 2:
                    version_list = version_list[:2]
                version_list = version_list[::-1]
                product.update({'versions': version_list})
                sleep(1)
            return_value = 0
        except Exception as err:
            Log.error("Error while getting latest builds of products. {}".format(err))
            return_value = ProtetoException("Error while getting latest builds of products {}".format(err))
        finally:
            if bls_obj is not None:
                bls_obj.close()
            return return_value

    def update_input_dict(self):
        try:
            input_dict = deepcopy(MODIFY_CONFIG_INPUT)
            input_dict['Config_Id'] = self.config_id
            for machine in MACHINES:
                input_dict['Machine_Changes'].append({"Name": machine, "Action": "Add"})
            for product in PRODUCTS:
                product_name = product['name']
                for i in range(len(product['versions'])):
                    product_version = product['versions'][i]
                    modify_dict = {"Product_Name": product_name, "Product_Version": product_version, "Action": "Add"}
                    assignment_dict = {}
                    for item in product['items']:
                        if item.startswith('AIDe_'):
                            assignment_dict.update({"Extension: {}".format(item.replace('AIDe_', '')): []})
                        elif item.startswith('AIDp_'):
                            assignment_dict.update({"Package: {}".format(item.replace('AIDp_', '')): []})
                    modify_dict.update({"Artifact_Assignments": assignment_dict})
                    input_dict['Product_Changes'].append(modify_dict)
            self.input_dict = input_dict
            return 0
        except Exception as err:
            return ProtetoException(err)

    def check_in_extension(self, index):
        Log.step("Check In Extensions to EPO")
        aasdk_obj = None
        return_value = None
        fail_flag = False
        try:
            aasdk_obj = AASDKApi(self.pod_number)
            epo = [machine.name for machine in self.machines if machine.name.lower().endswith('epo')][0]
            for product in PRODUCTS:
                product_fail_flag = False
                product_name = product['name']
                if len(product['versions']) < index + 1:
                    continue
                product_version = product['versions'][index]
                step_id = result_obj.add_test_case('CHECK_IN_{}_EXTENSIONS'.format(product_name))
                extensions = aasdk_obj.get_extensions(product_name=product_name, product_version=product_version)
                if isinstance(extensions, ProtetoException):
                    result_obj.update_test_case_status(step_id, 'Fail')
                    fail_flag = True
                    continue
                extensions = self.__order_extensions(product, extensions['response'])
                for extension in extensions:
                    response = self.__do_check_in_extension(aasdk_obj, epo, product_name, product_version,
                                                            extension['artifactId'], extension['artifactVersion'])
                    if isinstance(response, ProtetoException):
                        fail_flag = True
                        product_fail_flag = True
                if product_fail_flag:
                    result_obj.update_test_case_status(step_id, 'Fail')
                    result_obj.update_test_case_exit_message(step_id, 'Exception while Checking in Extension')
                else:
                    result_obj.update_test_case_status(step_id, 'Pass')
            if fail_flag:
                return_value = ProtetoException('')
            else:
                return_value = 0
        except Exception as err:
            Log.critical("Exception while Installing Products. {}".format(err))
            return_value = ProtetoException("Exception while Installing Products. {}".format(err))
        finally:
            if aasdk_obj is not None:
                aasdk_obj.close()
            return return_value

    @staticmethod
    def __do_check_in_extension(aasdk_obj, epo, product_name, product_version, extension_name, extension_version):
        step_id = result_obj.add_test_case("EXTENSION_CHECK_IN_{}".format(extension_name))
        Log.info("EXTENSION_CHECK_IN_{}. Version: {}".format(extension_name, extension_version))
        try:
            response = aasdk_obj.check_in_extension(epo, {"name": product_name, "version": product_version,
                                                          "extensionName": extension_name,
                                                          "extensionVersion": extension_version})
            if isinstance(response, ProtetoException) or not response['response'] or response['status_code'] != 200:
                raise ProtetoException(response)
            else:
                Log.info("Extension Successfully Checked-In")
                result_obj.update_test_case_status(step_id, 'Pass')
            return 0
        except Exception as err:
            Log.fatal("Exception while checking in Extension. {}".format(err))
            result_obj.update_test_case_status(step_id, 'Fail')
            result_obj.update_test_case_exit_message(step_id, 'Exception while Checking in Extension')
            return ProtetoException(err)

    @staticmethod
    def __order_extensions(product, extensions):
        temp_list = []
        for item in product['items']:
            for extension in extensions:
                if extension['artifactId'] == item.replace("AIDe_", ''):
                    temp_list.append(extension)
                    break
        return temp_list

    def check_in_package(self, index):
        Log.step("Check In Packages to EPO")
        aasdk_obj = None
        return_value = None
        fail_flag = False
        try:
            aasdk_obj = AASDKApi(self.pod_number)
            epo = [machine.name for machine in self.machines if machine.name.lower().endswith('epo')][0]
            for product in PRODUCTS:
                product_fail_flag = False
                product_name = product['name']
                if len(product['versions']) < index + 1:
                    continue
                product_version = product['versions'][index]
                step_id = result_obj.add_test_case('CHECK_IN_{}_PACKAGES'.format(product_name))
                packages = aasdk_obj.get_packages(product_name=product_name)
                if isinstance(packages, ProtetoException):
                    result_obj.update_test_case_status(step_id, 'Fail')
                    fail_flag = True
                    continue
                packages = self.__get_current_packages(packages['response'], product_version)
                packages = self.__order_packages(product, packages)
                for package in packages:
                    package_product_name = package['name']
                    package_product_version = package['version']
                    package_name = package['artifactId']
                    package_version = package['artifactVersion']

                    response = self.__do_check_in_package(aasdk_obj, epo, package_product_name, package_product_version,
                                                          package_name, package_version)
                    if isinstance(response, ProtetoException):
                        fail_flag = True
                        product_fail_flag = True
                        continue
                if product_fail_flag:
                    result_obj.update_test_case_status(step_id, 'Fail')
                    result_obj.update_test_case_exit_message(step_id, 'Exception while Checking in Package')
                else:
                    result_obj.update_test_case_status(step_id, 'Pass')
            if fail_flag:
                return_value = ProtetoException('')
            else:
                return_value = 0
        except Exception as err:
            Log.critical("Exception while Installing Products. {}".format(err))
            return_value = ProtetoException("Exception while Installing Products. {}".format(err))
        finally:
            if aasdk_obj is not None:
                aasdk_obj.close()
            return return_value

    @staticmethod
    def __do_check_in_package(aasdk_obj, epo, product_name, product_version, package_name, package_version):
        step_id = result_obj.add_test_case("PACKAGE_CHECK_IN_{}".format(package_name))
        Log.info("PACKAGE_CHECK_IN_{}. Package Version: {}".format(package_name, package_version))
        try:
            response = aasdk_obj.check_in_package(epo, {"name": product_name, "version": product_version,
                                                        "packageName": package_name,
                                                        "packageVersion": package_version})
            if isinstance(response, ProtetoException) or not response['response'] or response['status_code'] != 200:
                raise ProtetoException(response)
            else:
                Log.info("Package Successfully Checked-In")
                result_obj.update_test_case_status(step_id, 'Pass')
            return 0
        except Exception as err:
            Log.fatal("Exception while checking in Package. {}".format(err))
            result_obj.update_test_case_status(step_id, 'Fail')
            result_obj.update_test_case_exit_message(step_id, 'Exception while Checking in Package')
            return ProtetoException(err)

    @staticmethod
    def __get_current_packages(packages, product_version):
        return_list = []
        for package in packages:
            if package['outerVersion'] == product_version:
                return_list.append(package)
        return return_list

    @staticmethod
    def __order_packages(product, packages):
        temp_list = []
        for item in product['items']:
            for extension in packages:
                if extension['artifactId'] == item.replace("AIDp_", ''):
                    temp_list.append(extension)
                    break
        return temp_list

    def deploy_package(self):
        Log.step("Deploy Packages to Endpoints")
        aasdk_obj = None
        return_value = None
        fail_flag = False
        try:
            aasdk_obj = AASDKApi(self.pod_number)
            epo = [machine.name for machine in self.machines if machine.name.lower().endswith('epo')][0]
            for product in PRODUCTS:
                product_fail_flag = False
                product_name = product['name']
                product_version = product['versions'][0]
                step_id = result_obj.add_test_case('DEPLOY_{}_PACKAGES'.format(product_name))
                packages = aasdk_obj.get_packages(product_name=product_name)
                if isinstance(packages, ProtetoException):
                    result_obj.update_test_case_status(step_id, 'Fail')
                    fail_flag = True
                    continue
                packages = self.__get_current_packages(packages['response'], product_version)
                packages = self.__order_packages(product, packages)
                for package in packages:
                    package_product_name = package['name']
                    package_product_version = package['version']
                    package_name = package['artifactId']
                    package_version = package['artifactVersion']
                    if len(package['attrs']) < 2:
                        continue
                    os_type = package['attrs'][1]
                    response = self.__do_deploy_package(aasdk_obj, epo, package_product_name, package_product_version,
                                                        package_name, package_version, os_type, self.machines)
                    if isinstance(response, ProtetoException):
                        fail_flag = True
                        product_fail_flag = True
                        continue
                if product_fail_flag:
                    result_obj.update_test_case_status(step_id, 'Fail')
                    result_obj.update_test_case_exit_message(step_id, 'Exception while Checking in Package')
                else:
                    result_obj.update_test_case_status(step_id, 'Pass')
            if fail_flag:
                return_value = ProtetoException('')
            else:
                return_value = 0
        except Exception as err:
            Log.critical("Exception while Installing Products. {}".format(err))
            return_value = ProtetoException("Exception while Installing Products. {}".format(err))
        finally:
            if aasdk_obj is not None:
                aasdk_obj.close()
            return return_value

    @staticmethod
    def __do_deploy_package(aasdk_obj, epo, product_name, product_version, package_name, package_version,
                            os_type, machines):
        step_id = result_obj.add_test_case("PACKAGE_DEPLOY_{}".format(package_name))
        Log.info("PACKAGE_DEPLOY_{}. Package Version: {}".format(package_name, package_version))
        return_value = None
        try:
            machines = [machine.name for machine in machines if machine.role == 'client' and
                        os_type.lower() == machine.os_type.lower()]
            if len(machines) > 0:
                for i in range(2):
                    AasdkInstallUpgradeTest.wake_up_agent(epo, machines)
                    thread = ProtetoThread(target=aasdk_obj.deploy_packages_to_endpoints,
                                           name="PACKAGE_DEPLOY_{}".format(package_name),
                                           args=(epo, {"name": product_name,
                                                       "version": product_version,
                                                       "packageName": package_name,
                                                       "packageVersion": package_version,
                                                       "machines": machines}))
                    thread.start()
                    response = thread.join(timeout=1200)
                    if response is None:
                        thread.kill()
                        continue
                    if isinstance(response, ProtetoException) or \
                            not response['response'] or response['status_code'] != 200:
                        return_value = ProtetoException(response)
                    else:
                        Log.info("Package Successfully Deployed")
                        result_obj.update_test_case_status(step_id, 'Pass')
                        return_value = 0
                        break
            else:
                Log.info("Package Deployment Skipped")
                result_obj.update_test_case_status(step_id, 'Pass')
                result_obj.update_test_case_exit_message(step_id,
                                                         "Package Deployment of {0} skipped.".format(package_name))
                return_value = 0
        except Exception as err:
            Log.fatal("Exception while Deploying Package. {}".format(err))
            result_obj.update_test_case_status(step_id, 'Fail')
            result_obj.update_test_case_exit_message(step_id, 'Exception while Deploying Package')
            return_value = ProtetoException(err)
        finally:
            return return_value

    def deploy_update(self):
        Log.step("Deploy Update to Endpoints")
        aasdk_obj = None
        return_value = None
        fail_flag = False
        try:
            aasdk_obj = AASDKApi(self.pod_number)
            epo = [machine.name for machine in self.machines if machine.name.lower().endswith('epo')][0]
            for product in PRODUCTS:
                product_fail_flag = False
                product_name = product['name']
                if len(product['versions']) < 2:
                    continue
                product_version = product['versions'][1]
                step_id = result_obj.add_test_case('DEPLOY_{}_UPDATE'.format(product_name))
                packages = aasdk_obj.get_packages(product_name=product_name)
                if isinstance(packages, ProtetoException):
                    result_obj.update_test_case_status(step_id, 'Fail')
                    fail_flag = True
                    continue
                packages = self.__get_current_packages(packages['response'], product_version)
                for package in packages:
                    package_product_name = package['name']
                    package_product_version = package['version']
                    package_name = package['artifactId']
                    package_version = package['artifactVersion']
                    if len(package['attrs']) < 2:
                        continue
                    os_type = package['attrs'][1]
                    response = self.__do_update_package(aasdk_obj, epo, package_product_name, package_product_version,
                                                        package_name, package_version, os_type, self.machines)
                    if isinstance(response, ProtetoException):
                        product_fail_flag = True
                        fail_flag = True
                        continue
                if product_fail_flag:
                    result_obj.update_test_case_status(step_id, 'Fail')
                    result_obj.update_test_case_exit_message(step_id, 'Exception while Updating Package')
                else:
                    result_obj.update_test_case_status(step_id, 'Pass')
            if fail_flag:
                return_value = ProtetoException('')
            else:
                return_value = 0
        except Exception as err:
            Log.critical("Exception while Updating Products. {}".format(err))
            return_value = ProtetoException("Exception while Updating Products. {}".format(err))
        finally:
            if aasdk_obj is not None:
                aasdk_obj.close()
            return return_value

    @staticmethod
    def __do_update_package(aasdk_obj, epo, product_name, product_version, package_name, package_version,
                            os_type, machines):
        step_id = result_obj.add_test_case("PACKAGE_UPDATE_{}".format(package_name))
        Log.info("PACKAGE_UPDATE_{}. Package Version {}".format(package_name, package_version))
        return_value = None
        try:
            machines = [machine.name for machine in machines if machine.role == 'client' and
                        os_type.lower() == machine.os_type.lower()]
            if len(machines) > 0:
                for i in range(2):
                    AasdkInstallUpgradeTest.wake_up_agent(epo, machines)
                    response = aasdk_obj.deploy_updates_to_endpoints(epo, {"name": product_name,
                                                                           "version": product_version,
                                                                           "packageName": package_name,
                                                                           "packageVersion": package_version,
                                                                           "machines": machines})
                    if isinstance(response, ProtetoException) or \
                            not response['response'] or response['status_code'] != 200:
                        return_value = ProtetoException(response)
                    else:
                        Log.info("Package Successfully Updated")
                        result_obj.update_test_case_status(step_id, 'Pass')
                        return_value = 0
                        break
            else:
                Log.info("Package Update Skipped")
                result_obj.update_test_case_status(step_id, 'Pass')
                result_obj.update_test_case_exit_message(step_id,
                                                         "Package Update of {0} skipped.".format(package_name))
                return_value = 0
        except Exception as err:
            Log.fatal("Exception while Updating Package. {}".format(err))
            result_obj.update_test_case_status(step_id, 'Fail')
            result_obj.update_test_case_exit_message(step_id, 'Exception while Updating Package')
            return_value = ProtetoException(err)
        finally:
            return return_value

    @staticmethod
    def wake_up_agent(epo, machines):
        epo_url = 'https://{0}.cda.bea.lab:8443/'.format(epo)
        connection = None
        try:
            param_dict = {'names': ','.join(machines), 'fullProps': True, 'forceFullPolicyUpdate': True,
                          'abortAfterMinutes': 5, 'useAllHandlers': True}
            connection = HttpConnection(epo_url, 'admin', 'mcst')
            response = connection.get('remote/system.wakeupAgent', params=param_dict, verify_ssl=False)
            if response.status_code != 200:
                Log.error('Error while waking up agents in {0}'.format(machines, response.text))
        except Exception as err:
            Log.critical("There was an exception while waking up agents on {0}. {1}".format(machines, err))
        finally:
            if connection is not None:
                connection.close()


def main():
    try:
        test_obj = AasdkInstallUpgradeTest()
        response = test_obj.setup()
        if isinstance(response, ProtetoException):
            return response
        response = test_obj.lease_config()
        if isinstance(response, ProtetoException):
            return response
        response = test_obj.get_job_status_and_pod_number()
        if isinstance(response, ProtetoException):
            return response

        Log.step("Deploy the products.")
        response = test_obj.check_in_extension(0)
        if isinstance(response, ProtetoException):
            return response
        response = test_obj.check_in_package(0)
        if isinstance(response, ProtetoException):
            return response
        response = test_obj.deploy_package()
        if isinstance(response, ProtetoException):
            return response

        Log.step("Update the products.")
        response = test_obj.check_in_extension(1)
        if isinstance(response, ProtetoException):
            return response
        response = test_obj.check_in_package(1)
        if isinstance(response, ProtetoException):
            return response
        response = test_obj.deploy_update()
        if isinstance(response, ProtetoException):
            return response

        response = test_obj.free_pod()
        if isinstance(response, ProtetoException):
            return response

    except Exception as err:
        return ProtetoException(err)


if __name__ == '__main__':
    Log.info('------------------------------ Starting INSTALL-UPGRADE Products Test ------------------------------')
    result_obj = TestResults(test_suite_name='CDA_INSTALL_UPGRADE_PRODUCT_TEST')
    if isinstance(main(), ProtetoException):
        result_obj.set_test_suite_status('Fail')
        result_obj.save_test_results(publish=True)
        exit(1)
    else:
        result_obj.set_test_suite_status('Pass')
        result_obj.save_test_results(publish=True)
        exit(0)
    Log.info('---------------------------------------- Done ----------------------------------------')
