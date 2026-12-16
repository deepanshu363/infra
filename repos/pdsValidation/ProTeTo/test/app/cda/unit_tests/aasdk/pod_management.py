__copyright__ = "Copyright 2021, McAfee"
__author__ = "balu_thomas@mcafee.com"

from lib.cda.api.services import CdaApi
from lib.cda.portal.portal import CdaPortal
from test.app.cda.unit_tests.input_config.cda_portal_cda_viewer import CdaPortalCred
from utils.logger import Log
from utils.proteto_exception import ProtetoException
from utils.test_result import TestResults
from utils.cda_utils.eportal_api_utils import EportalApiUtils
from lib.cda.aasdk_api.services import AASDKApi
from test.app.cda.unit_tests.aasdk.input_config.pod_management import *

import unittest
from time import sleep

CONFIG_NAME = 'ProTeTo-AASDK-POD-MGMT-UT'
CREATE_CONFIG_DICT = {
    'config_name': CONFIG_NAME,
    'software': {'MA': {'version': MA_VERSION},
                 'DXL': {'version': DXL_VERSION},
                 'EPSetup_Full': {'version': ENS_VERSION},
                 },
    'machines': {'CONTROLLER': {'count': 1}, 'EPO Server': {'count': 1}, 'SQL Server': {'count': 1},
                 'Win 10RS4 x86': {'count': 1}, 'DXL Broker': {'count': 1}, 'Win 10RS4 x64': {'count': 1}},
}


def make_order():
    order_list = {}

    def ordering(f):
        order_list[f.__name__] = len(order_list)
        return f

    def comparing(a, b):
        return [1, -1][order_list[a] < order_list[b]]

    return ordering, comparing


order, compare = make_order()
unittest.defaultTestLoader.sortTestMethodsUsing = compare


class PodManagementTestClass(unittest.TestCase):
    result_object = TestResults(test_suite_name='AASDK_POD_MGMT_UNIT_TESTS')
    username = None
    password = None
    job_details = None
    config_id = None

    @classmethod
    def setUpClass(cls):
        Log.step("Master Setup")
        api_object = None
        portal_object = None
        step_id = cls.result_object.add_test_case('Setup')
        fail_flag = False
        try:
            cls.username, cls.password = CdaPortalCred().get_cred()
            portal_object = CdaPortal(username=cls.username, password=cls.password, headless=True)
            cls.config_id = portal_object.create_config(CREATE_CONFIG_DICT)
            if isinstance(cls.config_id, ProtetoException) or cls.config_id == 1:
                Log.fatal("Error while creating the config. {}".format(cls.config_id))
                raise ProtetoException("Error while creating the config.")
            Log.step("New Config Created: {}".format(cls.config_id))
            api_object = CdaApi(username=cls.username, password=cls.password)
            job_details = EportalApiUtils.lease_config_and_wait_till_end(api_object, cls.config_id, timeout=8000)
            if isinstance(job_details, ProtetoException):
                Log.fatal(
                    "Lease of the Config failed or fetching details of lease status failed. {}".format(job_details))
                raise ProtetoException("Lease of the Config failed or fetching details of lease status failed.")
            if job_details.status.lower() != 'completed':
                Log.fatal("The lease Failed with error {}".format(job_details.comments))
                raise ProtetoException("The lease Failed with error {}".format(job_details.comments))
            cls.job_details = job_details
            cls.pod_number = cls.job_details.pod_number
            cls.result_object.update_test_case_status(step_id, 'Pass')
        except Exception as err:
            Log.fatal("There was an error/exception while setting up the test. {}".format(err))
            cls.result_object.update_test_case_status(step_id, 'Fail')
            cls.result_object.update_test_case_exit_message(step_id, '{}'.format(err))
            fail_flag = True
        finally:
            if api_object is not None:
                api_object.close()
            if portal_object is not None:
                portal_object.close()
            if fail_flag:
                cls.tearDownClass()
                cls.fail(PodManagementTestClass())

    def setUp(self):
        Log.info("-- setUp() --")
        self.aasdk_object = AASDKApi(self.pod_number)

    @order
    def test_get_extension(self):
        Log.step("GetExtensions Test - Positive")
        step_id = self.result_object.add_test_case('GetExtensions Test - Positive')
        extensions = self.__get_extension()
        if isinstance(extensions, ProtetoException):
            Log.fatal("Error while fetching extension details. {}".format(extensions))
            self.result_object.update_test_case_status(step_id, 'Fail')
            self.result_object.update_test_case_exit_message(step_id, 'Error while fetching extension details')
            self.fail()
        else:
            Log.info("Extension Details Fetched")
            self.result_object.update_test_case_status(step_id, 'Pass')

    @order
    def test_check_in_extension(self):
        Log.step("CheckInExtension Test - Positive")
        step_id = self.result_object.add_test_case('CheckInExtension Test - Positive')
        extension = self.__get_extension()
        if isinstance(extension, ProtetoException):
            Log.fatal("Error while fetching extension details. {}".format(extension))
            self.result_object.update_test_case_status(step_id, 'Fail')
            self.result_object.update_test_case_exit_message(step_id, 'Error while fetching extension details')
            self.fail()
        else:
            extension_name = extension['artifactId']
            extension_version = extension['artifactVersion']
            epo = [machine for machine in self.job_details.machines if machine['role'].lower() == 'epo'][0]['name']
            response = self.aasdk_object.check_in_extension(epo_hostname=epo,
                                                            data={"name": ENS_PRODUCT_NAME, "version": ENS_VERSION,
                                                                  "extensionName": extension_name,
                                                                  "extensionVersion": extension_version})
            if isinstance(response, ProtetoException):
                Log.fatal("Exception while checking in Extension. {}".format(response))
                self.result_object.update_test_case_status(step_id, 'Fail')
                self.result_object.update_test_case_exit_message(step_id, 'Exception while Checking in Extension')
                self.fail()
            elif not response['response'] or response['status_code'] != 200:
                Log.fatal("Error while Checking in Extension.")
                self.result_object.update_test_case_status(step_id, 'Fail')
                self.result_object.update_test_case_exit_message(step_id, 'Error while Checking in Extension')
                self.fail()
            else:
                Log.info("Extension Successfully Checked-In")
                self.result_object.update_test_case_status(step_id, 'Pass')

    @order
    def test_get_packages(self):
        Log.step("GetPackages Test - Positive")
        step_id = self.result_object.add_test_case('GetPackages Test - Positive')
        package = self.__get_package()
        if isinstance(package, ProtetoException):
            Log.fatal("Error while fetching package details. {}".format(package))
            self.result_object.update_test_case_status(step_id, 'Fail')
            self.result_object.update_test_case_exit_message(step_id, 'Error while fetching package details')
            self.fail()
        else:
            Log.info("Package Details Fetched")
            self.result_object.update_test_case_status(step_id, 'Pass')

    @order
    def test_check_in_package(self):
        Log.step("CheckInPackage Test - Positive")
        step_id = self.result_object.add_test_case('CheckInPackage Test - Positive')
        package = self.__get_package()
        if isinstance(package, ProtetoException):
            Log.fatal("Error while fetching package details. {}".format(package))
            self.result_object.update_test_case_status(step_id, 'Fail')
            self.result_object.update_test_case_exit_message(step_id, 'Error while fetching package details')
            self.fail()
        else:
            Log.info("Package Details Fetched")
            package_name = package['artifactId']
            package_version = package['artifactVersion']
            epo = [machine for machine in self.job_details.machines if machine['role'].lower() == 'epo'][0]['name']
            response = self.aasdk_object.check_in_package(epo_hostname=epo, data={"name": ENS_PRODUCT_NAME,
                                                                                  "version": package_version,
                                                                                  "packageName": package_name,
                                                                                  "packageVersion": ENS_VERSION})
            if isinstance(response, ProtetoException):
                Log.fatal("Exception while checking in Package. {}".format(response))
                self.result_object.update_test_case_status(step_id, 'Fail')
                self.result_object.update_test_case_exit_message(step_id, 'Exception while Checking in Package')
                self.fail()
            elif not response['response'] or response['status_code'] != 200:
                Log.fatal("Error while Checking in Package.")
                self.result_object.update_test_case_status(step_id, 'Fail')
                self.result_object.update_test_case_exit_message(step_id, 'Error while Checking in Package')
                self.fail()
            else:
                Log.info("Package Successfully Checked-In")
                self.result_object.update_test_case_status(step_id, 'Pass')

    @order
    def test_get_current_snapshot(self):
        Log.step("GetCurrentSnapshot Test - Positive")
        step_id = self.result_object.add_test_case('GetCurrentSnapshot Test - Positive')
        hostname = [machine for machine in self.job_details.machines if machine['role'].lower() == 'client'][0]['name']
        snapshots = self.aasdk_object.get_current_snapshot(hostname=hostname)
        if isinstance(snapshots, ProtetoException):
            Log.fatal("Exception while fetching current Snapshot of {0}. {1}".format(hostname, snapshots))
            self.result_object.update_test_case_status(step_id, 'Fail')
            self.result_object.update_test_case_exit_message(step_id, 'Exception while fetching current Snapshot')
            self.fail()
        response = snapshots['response']
        if not response or snapshots['status_code'] != 200:
            Log.fatal("Error while fetching Current Snapshot. {}".format(response))
            self.result_object.update_test_case_status(step_id, 'Fail')
            self.result_object.update_test_case_exit_message(step_id, 'Error while fetching Current Snapshot details')
            self.fail()
        else:
            Log.info("Current Snapshot Name Fetched for {0}: {1}".format(hostname, response))
            self.result_object.update_test_case_status(step_id, 'Pass')

    @order
    def test_get_pod_snapshots(self):
        Log.step("GetPodSnapshots Test - Positive")
        step_id = self.result_object.add_test_case('GetPodSnapshots Test - Positive')
        snapshots = self.aasdk_object.get_pod_snapshots()
        if isinstance(snapshots, ProtetoException):
            Log.fatal("Exception while fetching POD Snapshots. {}".format(snapshots))
            self.result_object.update_test_case_status(step_id, 'Fail')
            self.result_object.update_test_case_exit_message(step_id, 'Exception while fetching POD Snapshots')
            self.fail()
        response = snapshots['response']
        if not response or snapshots['status_code'] != 200:
            Log.fatal("Error while fetching POD Snapshots. {}".format(response))
            self.result_object.update_test_case_status(step_id, 'Fail')
            self.result_object.update_test_case_exit_message(step_id, 'Error while fetching POD Snapshots')
            self.fail()
        else:
            Log.info("POD Snapshot Names Fetched: {0}".format(response))
            self.result_object.update_test_case_status(step_id, 'Pass')

    @order
    def test_get_vm_snapshots(self):
        Log.step("GetVMSnapshots Test - Positive")
        step_id = self.result_object.add_test_case('GetVMSnapshots Test - Positive')
        snapshots = self.aasdk_object.get_vm_snapshots()
        if isinstance(snapshots, ProtetoException):
            Log.fatal("Exception while fetching VM Snapshots. {}".format(snapshots))
            self.result_object.update_test_case_status(step_id, 'Fail')
            self.result_object.update_test_case_exit_message(step_id, 'Exception while fetching VM Snapshots')
            self.fail()
        response = snapshots['response']
        if not isinstance(response, list) or snapshots['status_code'] != 200:
            Log.fatal("Error while fetching VM Snapshots. {}".format(response))
            self.result_object.update_test_case_status(step_id, 'Fail')
            self.result_object.update_test_case_exit_message(step_id, 'Error while fetching VM Snapshots')
            self.fail()
        else:
            Log.info("VM Snapshot Names Fetched: {0}".format(response))
            self.result_object.update_test_case_status(step_id, 'Pass')

    @order
    def test_pod_stop(self):
        Log.step("PodStop Test - Positive")
        step_id = self.result_object.add_test_case('PodStop Test - Positive')
        response = self.aasdk_object.pod_stop()
        if isinstance(response, ProtetoException):
            Log.fatal("Exception while Stopping POD. {}".format(response))
            self.result_object.update_test_case_status(step_id, 'Fail')
            self.result_object.update_test_case_exit_message(step_id, 'Exception while Stopping POD')
            self.fail()
        if response['response'] and response['status_code'] == 200:
            Log.info("POD Powered Off")
            Log.info("Let's sleep for sometime")
            sleep(5)
            self.result_object.update_test_case_status(step_id, 'Pass')
        else:
            Log.fatal("Error while Stopping POD. {}".format(response))
            self.result_object.update_test_case_status(step_id, 'Fail')
            self.result_object.update_test_case_exit_message(step_id, 'Error while Stopping POD')
            self.fail()

    @order
    def test_pod_start(self):
        Log.step("PodStart Test - Positive")
        step_id = self.result_object.add_test_case('PodStart Test - Positive')
        response = self.aasdk_object.pod_start()
        if isinstance(response, ProtetoException):
            Log.fatal("Exception while Starting POD. {}".format(response))
            self.result_object.update_test_case_status(step_id, 'Fail')
            self.result_object.update_test_case_exit_message(step_id, 'Exception while Starting POD')
            self.fail()
        if response['response'] and response['status_code'] == 200:
            Log.info("POD Powered On")
            Log.info("Let's sleep for sometime")
            sleep(5)
            self.result_object.update_test_case_status(step_id, 'Pass')
        else:
            Log.fatal("Error while Stopping POD. {}".format(response))
            self.result_object.update_test_case_status(step_id, 'Fail')
            self.result_object.update_test_case_exit_message(step_id, 'Error while Starting POD')
            self.fail()

    @order
    def test_open_port_on_windows_clients(self):
        Log.step("OpenPortOnWindowsClients Test - Positive")
        step_id = self.result_object.add_test_case('OpenPortOnWindowsClients Test - Positive')
        response = self.aasdk_object.open_port_on_windows_clients(80)
        if isinstance(response, ProtetoException):
            Log.fatal("Exception while Opening Port. {}".format(response))
            self.result_object.update_test_case_status(step_id, 'Fail')
            self.result_object.update_test_case_exit_message(step_id, 'Exception while Opening Port')
            self.fail()
        if response['response'] and response['status_code'] == 200:
            Log.info("Port Opened")
            self.result_object.update_test_case_status(step_id, 'Pass')
        else:
            Log.fatal("Error while Opening Port. {}".format(response))
            self.result_object.update_test_case_status(step_id, 'Fail')
            self.result_object.update_test_case_exit_message(step_id, 'Error while Opening Port.')
            self.fail()

    @order
    def test_deploy_package_to_endpoints(self):
        Log.step("DeployPackageToEndPoints Test - Positive")
        step_id = self.result_object.add_test_case('DeployPackageToEndPoints Test - Positive')
        package = self.__get_package()
        if isinstance(package, ProtetoException):
            Log.fatal("Error while fetching package details. {}".format(package))
            self.result_object.update_test_case_status(step_id, 'Fail')
            self.result_object.update_test_case_exit_message(step_id, 'Error while fetching package details')
            self.fail()
        else:
            Log.info("Package Details Fetched")
            package_name = package['artifactId']
            package_version = package['artifactVersion']
            epo = [machine for machine in self.job_details.machines if machine['role'].lower() == 'epo'][0]['name']
            response = self.aasdk_object.deploy_packages_to_endpoints(epo_hostname=epo,
                                                                      data={"name": ENS_PRODUCT_NAME,
                                                                            "version": package_version,
                                                                            "packageName": package_name,
                                                                            "packageVersion": ENS_VERSION})
            if isinstance(response, ProtetoException):
                Log.fatal("Exception while Deploying Package. {}".format(response))
                self.result_object.update_test_case_status(step_id, 'Fail')
                self.result_object.update_test_case_exit_message(step_id, 'Exception while Deploying Package')
                self.fail()
            elif not response['response'] or response['status_code'] != 200:
                Log.fatal("Error while Deploying Package.")
                self.result_object.update_test_case_status(step_id, 'Fail')
                self.result_object.update_test_case_exit_message(step_id, 'Error while Deploying Package')
                self.fail()
            else:
                Log.info("Package Successfully Deployed")
                self.result_object.update_test_case_status(step_id, 'Pass')

    @order
    def test_deploy_sql_server_management_studio(self):
        Log.step("DeploySQLServerMgmtStudio Test - Positive")
        step_id = self.result_object.add_test_case('DeploySQLServerMgmtStudio Test - Positive')
        hostname = \
            [machine for machine in self.job_details.machines if machine['role'].lower() == 'database'][0]['name']
        response = self.aasdk_object.deploy_sql_server_mgmt_studio(hostname=hostname)
        if isinstance(response, ProtetoException):
            Log.fatal("Exception while Deploying SSMS. {}".format(response))
            self.result_object.update_test_case_status(step_id, 'Fail')
            self.result_object.update_test_case_exit_message(step_id, 'Exception while Deploying SSMS')
            self.fail()
        elif not response['response'] or response['status_code'] != 200:
            Log.fatal("Error while Deploying SSMS.")
            self.result_object.update_test_case_status(step_id, 'Fail')
            self.result_object.update_test_case_exit_message(step_id, 'Error while Deploying SSMS')
            self.fail()
        else:
            Log.info("SSMS Successfully Deployed")
            self.result_object.update_test_case_status(step_id, 'Pass')

    @order
    def test_deploy_update_to_endpoints(self):
        Log.step("DeployUpdateToEndPoints Test - Positive")
        step_id = self.result_object.add_test_case('DeployUpdateToEndPoints Test - Positive')
        package = self.__get_package()
        if isinstance(package, ProtetoException):
            Log.fatal("Error while fetching package details. {}".format(package))
            self.result_object.update_test_case_status(step_id, 'Fail')
            self.result_object.update_test_case_exit_message(step_id, 'Error while fetching package details')
            self.fail()
        else:
            Log.info("Package Details Fetched")
            package_name = package['artifactId']
            package_version = package['artifactVersion']
            epo = [machine for machine in self.job_details.machines if machine['role'].lower() == 'epo'][0]['name']
            response = self.aasdk_object.deploy_updates_to_endpoints(epo_hostname=epo,
                                                                     data={"name": ENS_PRODUCT_NAME,
                                                                           "version": package_version,
                                                                           "packageName": package_name,
                                                                           "packageVersion": ENS_VERSION})
            if isinstance(response, ProtetoException):
                Log.fatal("Exception while Deploying Update. {}".format(response))
                self.result_object.update_test_case_status(step_id, 'Fail')
                self.result_object.update_test_case_exit_message(step_id, 'Exception while Deploying Update')
                self.fail()
            elif not response['response'] or response['status_code'] != 200:
                Log.fatal("Error while Deploying Update.")
                self.result_object.update_test_case_status(step_id, 'Fail')
                self.result_object.update_test_case_exit_message(step_id, 'Error while Deploying Update')
                self.fail()
            else:
                Log.info("Update Successfully Deployed")
                self.result_object.update_test_case_status(step_id, 'Pass')

    # @order
    # def test_deploy_upgrade_to_app_server(self):
    #     Log.step("DeployUpgradeToAppServer Test - Positive")
    #     step_id = self.result_object.add_test_case('DeployUpgradeToAppServer Test - Positive')
    #     epo = [machine for machine in self.job_details.machines if machine['role'].lower() == 'epo'][0]['name']
    #     dxl_server = \
    #         [machine for machine in self.job_details.machines if machine['role'].lower() == 'dxlbroker'][0]['name']
    #
    #     extensions = self.aasdk_object.get_extensions(product_name='DXL')
    #     if isinstance(extensions, ProtetoException):
    #         Log.fatal("Exception while fetching extension details of DXL. {}".format(extensions))
    #         self.result_object.update_test_case_status(step_id, 'Fail')
    #         self.result_object.update_test_case_exit_message(step_id,
    #                                                          'Exception while fetching extension details of DXL')
    #         self.fail()
    #     response = extensions['response']
    #     if extensions['status']:
    #         Log.info("Extension Details Fetched")
    #         extension = response[0]
    #         version = extension['artifactVersion']
    #         response = self.aasdk_object.deploy_upgrade_to_app_server(epo_hostname=epo,
    #                                                                   data={"servers": [dxl_server],
    #                                                                         "productName": "DXL",
    #                                                                         "productVersion": version,
    #                                                                         "packages": DXL_PACKAGES,
    #                                                                         "extensions": DXL_EXTENSIONS})
    #         if isinstance(response, ProtetoException):
    #             Log.fatal("Exception while Deploying Upgrade. {}".format(response))
    #             self.result_object.update_test_case_status(step_id, 'Fail')
    #             self.result_object.update_test_case_exit_message(step_id, 'Exception while Deploying Upgrade')
    #             self.fail()
    #         elif not response['response'] or response['status_code'] != 200:
    #             Log.fatal("Error while Deploying Update.")
    #             self.result_object.update_test_case_status(step_id, 'Fail')
    #             self.result_object.update_test_case_exit_message(step_id, 'Error while Deploying Upgrade')
    #             self.fail()
    #         else:
    #             Log.info("Upgrade Successfully Deployed")
    #             self.result_object.update_test_case_status(step_id, 'Pass')
    #     else:
    #         Log.warn("Skipping DeployUpgradeToAppServer Test")
    #         self.result_object.update_test_case_status(step_id, 'None')
    #         self.result_object.update_test_case_exit_message(step_id, 'DXL Version Details not found, Test Skipped')
    #         self.skipTest("DXL Version Details not found")

    @order
    def test_pod_snapshot_create(self):
        Log.step("PodSnapshotCreate Test - Positive")
        step_id = self.result_object.add_test_case('PodSnapshotCreate Test - Positive')
        response = self.aasdk_object.pod_snapshot_create(name=SNAPSHOT_NAME)
        Log.info("Snapshot Create Request sent. Lets sleep for sometime.")
        sleep(10)
        self.aasdk_object.pod_start()
        if isinstance(response, ProtetoException):
            Log.fatal("Exception while Creating POD Snapshot. {}".format(response))
            self.result_object.update_test_case_status(step_id, 'Fail')
            self.result_object.update_test_case_exit_message(step_id, 'Exception while Creating POD Snapshot')
            self.fail()
        elif str(response['response']).lower().replace("'", '').replace('"', '') != 'true':
            Log.fatal("Error while Creating POD Snapshot.")
            self.result_object.update_test_case_status(step_id, 'Fail')
            self.result_object.update_test_case_exit_message(step_id, 'Error while Creating POD Snapshot')
            self.fail()
        else:
            Log.info("POD Snapshot Created")
            self.result_object.update_test_case_status(step_id, 'Pass')

    @order
    def test_pod_snapshot_revert(self):
        Log.step("PodSnapshotRevert Test - Positive")
        step_id = self.result_object.add_test_case('PodSnapshotRevert Test - Positive')
        response = self.aasdk_object.pod_snapshot_revert(name=SNAPSHOT_NAME)
        Log.info("Snapshot Revert Request sent. Lets sleep for sometime.")
        sleep(10)
        self.aasdk_object.pod_start()
        if isinstance(response, ProtetoException):
            Log.fatal("Exception while Reverting POD Snapshot. {}".format(response))
            self.result_object.update_test_case_status(step_id, 'Fail')
            self.result_object.update_test_case_exit_message(step_id, 'Exception while Reverting POD Snapshot')
            self.fail()
        elif str(response['response']).lower().replace("'", '').replace('"', '') != 'true':
            Log.fatal("Error while Reverting POD Snapshot.")
            self.result_object.update_test_case_status(step_id, 'Fail')
            self.result_object.update_test_case_exit_message(step_id, 'Error while Reverting POD Snapshot')
            self.fail()
        else:
            Log.info("POD Snapshot Reverted")
            self.result_object.update_test_case_status(step_id, 'Pass')

    @order
    def test_pod_snapshot_delete(self):
        Log.step("PodSnapshotDelete Test - Positive")
        step_id = self.result_object.add_test_case('PodSnapshotDelete Test - Positive')
        response = self.aasdk_object.pod_snapshot_delete(name=SNAPSHOT_NAME)
        if isinstance(response, ProtetoException):
            Log.fatal("Exception while Deleting POD Snapshot. {}".format(response))
            self.result_object.update_test_case_status(step_id, 'Fail')
            self.result_object.update_test_case_exit_message(step_id, 'Exception while Deleting POD Snapshot')
            self.fail()
        elif str(response['response']).lower().replace("'", '').replace('"', '') != 'true':
            Log.fatal("Error while Deleting POD Snapshot.")
            self.result_object.update_test_case_status(step_id, 'Fail')
            self.result_object.update_test_case_exit_message(step_id, 'Error while Deleting POD Snapshot')
            self.fail()
        else:
            Log.info("POD Snapshot Deleted")
            self.result_object.update_test_case_status(step_id, 'Pass')

    @order
    def test_set_efi_boot(self):
        Log.step("SetEFIBoot Test - Positive")
        step_id = self.result_object.add_test_case('SetEFIBoot Test - Positive')
        clients = [machine['name'] for machine in self.job_details.machines if machine['role'].lower() == 'client']
        response = self.aasdk_object.set_efi_boot(host_names=clients)
        if isinstance(response, ProtetoException):
            Log.fatal("Exception while Setting EFI Boot. {}".format(response))
            self.result_object.update_test_case_status(step_id, 'Fail')
            self.result_object.update_test_case_exit_message(step_id, 'Exception while Setting EFI Boot')
            self.fail()
        elif 'successfully changed boot option to efi' not in str(response['response']).lower():
            Log.fatal("Error while Setting EFI Boot.")
            self.result_object.update_test_case_status(step_id, 'Fail')
            self.result_object.update_test_case_exit_message(step_id, 'Error while Setting EFI Boot')
            self.fail()
        else:
            Log.info("EFI Boot Set")
            self.result_object.update_test_case_status(step_id, 'Pass')

    @order
    def test_uninstall_products_from_end_points(self):
        Log.step("UninstallProductsFromEndPoints Test - Positive")
        step_id = self.result_object.add_test_case('UninstallProductsFromEndPoints Test - Positive')
        package = self.__get_package()
        if isinstance(package, ProtetoException):
            Log.fatal("Error while fetching package details. {}".format(package))
            self.result_object.update_test_case_status(step_id, 'Fail')
            self.result_object.update_test_case_exit_message(step_id, 'Error while fetching package details')
            self.fail()
        else:
            Log.info("Package Details Fetched")
            package_name = package['artifactId']
            package_version = package['version']
            epo = [machine for machine in self.job_details.machines if machine['role'].lower() == 'epo'][0]['name']
            response = self.aasdk_object.uninstall_products_from_end_points(epo_hostname=epo,
                                                                            data={"version": package_version,
                                                                                  "packageName": package_name})
            if isinstance(response, ProtetoException):
                Log.fatal("Exception while Uninstalling Product. {}".format(response))
                self.result_object.update_test_case_status(step_id, 'Fail')
                self.result_object.update_test_case_exit_message(step_id, 'Exception while Uninstalling Product')
                self.fail()
            elif not response['response'] or response['status_code'] != 200:
                Log.fatal("Error while Uninstalling Product.")
                self.result_object.update_test_case_status(step_id, 'Fail')
                self.result_object.update_test_case_exit_message(step_id, 'Error while Uninstalling Product')
                self.fail()
            else:
                Log.info("Uninstalling Product Successful")
                self.result_object.update_test_case_status(step_id, 'Pass')

    def tearDown(self):
        Log.info("-- tearDown() --")
        self.aasdk_object.close()

    @classmethod
    def tearDownClass(cls):
        Log.step("Master Teardown")
        cls.result_object.save_test_results(publish=True)
        Log.step("Free Lease")
        api_object = CdaApi(username=cls.username, password=cls.password)
        api_object.free_lease(cls.job_details.guid)
        api_object.close()
        Log.step("Delete Config")
        portal_object = CdaPortal(username=cls.username, password=cls.password, headless=True)
        portal_object.delete_config_by_name(CONFIG_NAME)
        portal_object.close()

    def __get_extension(self):
        extensions = self.aasdk_object.get_extensions(product_name=ENS_PRODUCT_NAME)
        if isinstance(extensions, ProtetoException):
            Log.fatal("Exception while fetching extension details. {}".format(extensions))
            return extensions
        response = extensions['response']
        if extensions['status']:
            Log.info("Extension Details Fetched")
            extension = response[0]
            return extension
        else:
            return ProtetoException(str(response))

    def __get_package(self):
        packages = self.aasdk_object.get_packages(product_name=ENS_PRODUCT_NAME)
        if isinstance(packages, ProtetoException):
            Log.fatal("Exception while fetching package details. {}".format(packages))
            return packages
        response = packages['response']
        if packages['status']:
            Log.info("Package Details Fetched")
            package = response[0]
            return package
        else:
            return ProtetoException(str(response))


if __name__ == '__main__':
    Log.info("Starting the AASDK POD Management Unit Tests")
    unittest.main()
    Log.info("AASDK POD Management Unit Tests Complete")
